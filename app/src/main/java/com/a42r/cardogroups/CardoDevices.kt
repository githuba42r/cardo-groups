package com.a42r.cardogroups

import android.content.Context

object CardoDevices {
    /** Cardo's Bluetooth OUI address prefixes; Cardo Connect identifies headsets the same way. */
    private val CARDO_ADDRESS_PREFIXES = listOf("00:0A:9B", "00:02:5B", "F8:23:87")

    private const val PREFS = "cardo"
    private const val KEY_LAST_ADDRESS = "last_address"
    private const val KEY_LAST_NAME = "last_name"

    fun isCardoAddress(address: String?): Boolean =
        address != null && CARDO_ADDRESS_PREFIXES.any { address.startsWith(it, ignoreCase = true) }

    fun lastAddress(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LAST_ADDRESS, null)

    fun lastName(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LAST_NAME, null)

    fun saveLast(context: Context, address: String, name: String?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST_ADDRESS, address)
            .putString(KEY_LAST_NAME, name)
            .apply()
    }
}
