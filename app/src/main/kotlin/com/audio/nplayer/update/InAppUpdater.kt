package com.audio.nplayer.update

import android.app.Activity
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.audio.nplayer.BuildConfig
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Google Play in-app updates for [activity].
 *
 * A release with in-app update priority [IMMEDIATE_PRIORITY] or higher blocks the app with Play's
 * full-screen update. Anything lower is offered as a flexible update that downloads in the
 * background; [readyToInstall] then turns true and the UI offers a restart ([completeUpdate]).
 * A declined flexible update is offered again after [REASK_AFTER_MS].
 *
 * Does nothing on debug builds. On installs Play does not manage (sideloaded, no Play Store) the
 * update check fails and is ignored.
 */
class InAppUpdater(private val activity: ComponentActivity) : DefaultLifecycleObserver {

    private val manager: AppUpdateManager by lazy { AppUpdateManagerFactory.create(activity) }
    private val prefs by lazy { activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    private val _readyToInstall = MutableStateFlow(false)
    val readyToInstall: StateFlow<Boolean> = _readyToInstall.asStateFlow()

    private var offeredVersion = 0

    private val installListener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED) _readyToInstall.value = true
    }

    private val launcher = activity.registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK && offeredVersion != 0) {
            prefs.edit()
                .putInt(KEY_DECLINED_VERSION, offeredVersion)
                .putLong(KEY_DECLINED_AT, System.currentTimeMillis())
                .apply()
        }
    }

    private val enabled = !BuildConfig.DEBUG
    private var checked = false

    init {
        if (enabled) activity.lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        manager.registerListener(installListener)
    }

    override fun onResume(owner: LifecycleOwner) {
        val first = !checked
        checked = true
        manager.appUpdateInfo
            .addOnSuccessListener { info -> onInfo(info, first) }
            .addOnFailureListener { }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        manager.unregisterListener(installListener)
    }

    fun completeUpdate() {
        if (enabled) manager.completeUpdate()
    }

    private fun onInfo(info: AppUpdateInfo, firstCheck: Boolean) {
        if (info.installStatus() == InstallStatus.DOWNLOADED) {
            _readyToInstall.value = true
            return
        }
        when (info.updateAvailability()) {
            // An immediate update left mid-way (app sent to background) must be resumed.
            UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS ->
                if (info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) start(info, AppUpdateType.IMMEDIATE)

            UpdateAvailability.UPDATE_AVAILABLE -> when {
                info.updatePriority() >= IMMEDIATE_PRIORITY && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) ->
                    start(info, AppUpdateType.IMMEDIATE)
                // Flexible offers only once per app start, not on every return to the app.
                firstCheck && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) && !recentlyDeclined(info) ->
                    start(info, AppUpdateType.FLEXIBLE)
            }
        }
    }

    private fun recentlyDeclined(info: AppUpdateInfo): Boolean =
        prefs.getInt(KEY_DECLINED_VERSION, 0) == info.availableVersionCode() &&
            System.currentTimeMillis() - prefs.getLong(KEY_DECLINED_AT, 0) < REASK_AFTER_MS

    private fun start(info: AppUpdateInfo, type: Int) {
        offeredVersion = if (type == AppUpdateType.FLEXIBLE) info.availableVersionCode() else 0
        runCatching {
            manager.startUpdateFlowForResult(info, launcher, AppUpdateOptions.defaultOptions(type))
        }
    }

    private companion object {
        const val PREFS = "in_app_update"
        const val KEY_DECLINED_VERSION = "declined_version"
        const val KEY_DECLINED_AT = "declined_at"
        const val IMMEDIATE_PRIORITY = 4
        const val REASK_AFTER_MS = 3L * 24 * 60 * 60 * 1000
    }
}
