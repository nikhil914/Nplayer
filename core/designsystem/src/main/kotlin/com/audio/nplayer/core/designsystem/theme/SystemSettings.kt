package com.audio.nplayer.core.designsystem.theme

import android.app.UiModeManager
import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * True when the system asks for no animations ("Remove animations", or animator duration /
 * transition scale set to 0). Follows the setting live.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    val resolver = context.contentResolver
    var reduced by remember { mutableStateOf(readReducedMotion(resolver)) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced = readReducedMotion(resolver)
            }
        }
        val uris = listOf(Settings.Global.ANIMATOR_DURATION_SCALE, Settings.Global.TRANSITION_ANIMATION_SCALE)
            .map(Settings.Global::getUriFor)
        uris.forEach { resolver.registerContentObserver(it, false, observer) }
        reduced = readReducedMotion(resolver)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return reduced
}

internal fun readReducedMotion(resolver: ContentResolver): Boolean {
    fun scale(name: String) = runCatching { Settings.Global.getFloat(resolver, name, 1f) }.getOrDefault(1f)
    return scale(Settings.Global.ANIMATOR_DURATION_SCALE) == 0f ||
        scale(Settings.Global.TRANSITION_ANIMATION_SCALE) == 0f
}

/**
 * The system contrast setting (Android 14+, −1…1) as a [ContrastLevel]:
 * below 0.33 standard, 0.33–0.66 medium, above 0.66 high. Always standard below Android 14.
 */
@Composable
fun rememberContrastLevel(): ContrastLevel {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return ContrastLevel.Standard
    return rememberSystemContrastLevel()
}

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@Composable
private fun rememberSystemContrastLevel(): ContrastLevel {
    val context = LocalContext.current
    var level by remember { mutableStateOf(readContrastLevel(context)) }
    DisposableEffect(context) {
        val manager = context.getSystemService(UiModeManager::class.java)
        val listener = UiModeManager.ContrastChangeListener { level = contrastLevelOf(it) }
        manager?.addContrastChangeListener(context.mainExecutor, listener)
        level = readContrastLevel(context)
        onDispose { manager?.removeContrastChangeListener(listener) }
    }
    return level
}

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
private fun readContrastLevel(context: Context): ContrastLevel =
    context.getSystemService(UiModeManager::class.java)?.contrast?.let(::contrastLevelOf) ?: ContrastLevel.Standard

internal fun contrastLevelOf(contrast: Float): ContrastLevel = when {
    contrast > 0.66f -> ContrastLevel.High
    contrast >= 0.33f -> ContrastLevel.Medium
    else -> ContrastLevel.Standard
}
