package com.a42r.cardogroups

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restarts the background service after a reboot, if a headset has been chosen before and auto reconnect is on. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (
            intent.action == Intent.ACTION_BOOT_COMPLETED && CardoDevices.lastAddress(context) != null &&
            CardoDevices.autoReconnect(context)
        ) {
            runCatching { CardoService.start(context) }
        }
    }
}
