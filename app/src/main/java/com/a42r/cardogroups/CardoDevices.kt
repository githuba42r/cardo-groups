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

    private const val KEY_MEMBER_NAME = "member_name_"

    /** Names of group members the headset has reported, kept so they still show when a rider is out of range. */
    fun memberName(context: Context, address: String): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_MEMBER_NAME + address.uppercase(), null)

    fun saveMemberNames(context: Context, names: Map<String, String>) {
        if (names.isEmpty()) return
        val edit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        names.forEach { (address, name) -> edit.putString(KEY_MEMBER_NAME + address.uppercase(), name) }
        edit.apply()
    }

    private const val KEY_AUTO_RECONNECT = "auto_reconnect"

    fun autoReconnect(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_AUTO_RECONNECT, true)

    fun setAutoReconnect(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_AUTO_RECONNECT, enabled).apply()
    }
}
