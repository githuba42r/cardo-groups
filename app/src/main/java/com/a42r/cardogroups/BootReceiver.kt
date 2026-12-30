package com.a42r.cardogroups

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restarts the background service after a reboot, if a headset has been chosen before. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && CardoDevices.lastAddress(context) != null) {
            runCatching { CardoService.start(context) }
        }
    }
}
