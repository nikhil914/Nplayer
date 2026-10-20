package com.audio.nplayer.feature.player

import android.content.Context
import android.content.Intent
import android.media.MediaRouter2
import android.os.Build
import android.provider.Settings

/** Opens the system media output picker (Android 14+), falling back to Bluetooth settings. */
internal object OutputSwitcher {
    fun show(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (MediaRouter2.getInstance(context).showSystemOutputSwitcher()) return
        }
        runCatching {
            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
