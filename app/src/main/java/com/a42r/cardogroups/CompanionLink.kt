package com.a42r.cardogroups

import android.app.Activity
import android.bluetooth.le.ScanFilter
import android.companion.AssociationRequest
import android.companion.BluetoothLeDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.Context
import android.content.IntentSender
import android.os.Build
import android.os.ParcelUuid

/**
 * Links the headset with Android's Companion Device feature. Once linked, Android tells the app when the headset comes
 * into range and lets it start its foreground service from the background, so the notification (with the mute buttons)
 * comes back when the headset reconnects while the app is closed. Without the link Android refuses that.
 */
object CompanionLink {
    fun supported(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_COMPANION_DEVICE_SETUP)

    private fun manager(context: Context) = context.getSystemService(CompanionDeviceManager::class.java)

    @Suppress("DEPRECATION")
    fun addresses(context: Context): List<String> = runCatching {
        val cdm = manager(context) ?: return emptyList()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            cdm.myAssociations.mapNotNull { it.deviceMacAddress?.toString()?.uppercase() }
        } else {
            cdm.associations.map { it.uppercase() }
        }
    }.getOrDefault(emptyList())

    fun isLinked(context: Context): Boolean = supported(context) && addresses(context).isNotEmpty()

    /** Asks Android to watch for the linked headset, so the app is woken and allowed to run when it appears. Safe to repeat. */
    @Suppress("DEPRECATION")
    fun observe(context: Context) {
        if (!supported(context)) return
        val cdm = manager(context) ?: return
        addresses(context).forEach { address -> runCatching { cdm.startObservingDevicePresence(address) } }
    }

    /**
     * Starts Android's own "link this device" picker, listing nearby headsets that advertise Cardo's service. [onPick]
     * gets the picker to show; [onFailure] says why nothing was found.
     */
    @Suppress("DEPRECATION")
    fun associate(activity: Activity, onPick: (IntentSender) -> Unit, onFailure: (CharSequence?) -> Unit) {
        val cdm = manager(activity) ?: return onFailure(null)
        val filter = BluetoothLeDeviceFilter.Builder()
            .setScanFilter(ScanFilter.Builder().setServiceUuid(ParcelUuid(BleTransport.CAIP_BLE_SERVICE)).build())
            .build()
        val request = AssociationRequest.Builder().addDeviceFilter(filter).setSingleDevice(false).build()
        cdm.associate(
            request,
            object : CompanionDeviceManager.Callback() {
                override fun onDeviceFound(chooserLauncher: IntentSender) = onPick(chooserLauncher)
                override fun onAssociationPending(intentSender: IntentSender) = onPick(intentSender)
                override fun onFailure(error: CharSequence?) = onFailure(error)
            },
            null,
        )
    }
}
