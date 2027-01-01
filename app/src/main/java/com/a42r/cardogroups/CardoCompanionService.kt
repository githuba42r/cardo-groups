package com.a42r.cardogroups

import android.companion.CompanionDeviceService

/**
 * Android starts this when a linked headset comes into range. Having it gives the app the right to start its foreground
 * service from the background, and it makes sure the connection service is running if the system had stopped it.
 */
class CardoCompanionService : CompanionDeviceService() {
    @Deprecated("Replaced by the AssociationInfo version on Android 13 and later")
    override fun onDeviceAppeared(address: String) {
        ensureRunning()
    }

    @Deprecated("Replaced by the AssociationInfo version on Android 13 and later")
    override fun onDeviceDisappeared(address: String) = Unit

    override fun onDeviceAppeared(associationInfo: android.companion.AssociationInfo) {
        ensureRunning()
    }

    private fun ensureRunning() {
        // A service that is already running keeps itself going; only start it if the system had stopped it.
        if (CardoService.running == null) runCatching { CardoService.start(this) }
    }
}
