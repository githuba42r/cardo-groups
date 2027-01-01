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
    private const val KEY_GROUP_DEFAULTED = "group_defaulted_"
    private const val KEY_GROUP_COUNTER = "group_counter"
    private const val KEY_COMPANION_DECLINED = "companion_declined"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_MEDIA_CONTROLS = "media_controls"
    private const val KEY_KEEP_PHONE_MEDIA = "keep_phone_media"
    private const val KEY_VOICE_PROMPTS = "voice_prompts"
    private const val KEY_MUTE_CHIME = "mute_chime"

    /** 0 follows the system, 1 light, 2 dark. */
    fun themeMode(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_THEME, 0)

    fun setThemeMode(context: Context, mode: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_THEME, mode).apply()
    }

    /** Show previous / play-pause / next buttons on the main screen. Off by default. */
    fun showMediaControls(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_MEDIA_CONTROLS, false)

    fun setShowMediaControls(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_MEDIA_CONTROLS, enabled).apply()
    }

    /** Switch the headset back to phone media whenever it goes to the radio. Off by default. */
    fun keepPhoneMedia(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_KEEP_PHONE_MEDIA, false)

    fun setKeepPhoneMedia(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_KEEP_PHONE_MEDIA, enabled).apply()
    }

    /** Speak "Microphone muted" and similar when a mute changes. On by default. */
    fun voicePrompts(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_VOICE_PROMPTS, true)

    fun setVoicePrompts(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_VOICE_PROMPTS, enabled).apply()
    }

    /** Beep every so often while the microphone or the group is muted. Off by default. */
    fun muteChime(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_MUTE_CHIME, false)

    fun setMuteChime(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_MUTE_CHIME, enabled).apply()
    }

    fun autoReconnect(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_AUTO_RECONNECT, true)

    fun setAutoReconnect(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_AUTO_RECONNECT, enabled).apply()
    }

    private const val KEY_MODEL = "model_"

    fun model(context: Context, address: String): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_MODEL + address.uppercase(), null)

    fun clearModel(context: Context, address: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_MODEL + address.uppercase()).apply()
    }

    fun saveModel(context: Context, address: String, model: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_MODEL + address.uppercase(), model).apply()
    }

    private const val KEY_CUSTOM_NAME = "custom_name_"

    /** A name the user gave a rider, kept against the rider's Bluetooth address. It wins over anything the headset reports. */
    fun customMemberName(context: Context, address: String): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_CUSTOM_NAME + address.uppercase(), null)

    fun saveCustomMemberName(context: Context, address: String, name: String) {
        val edit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (name.isBlank()) edit.remove(KEY_CUSTOM_NAME + address.uppercase()) else edit.putString(KEY_CUSTOM_NAME + address.uppercase(), name.trim())
        edit.apply()
    }

    private const val KEY_GROUP_NAME = "group_name_"

    /** A name the user gave a group, kept against the group's call id (the headset has no group names). */
    fun groupName(context: Context, callId: String): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_GROUP_NAME + callId, null)

    /** Names of the other stored groups, lower case. */
    private fun otherGroupNames(context: Context, callId: String): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all
            .filter { it.key.startsWith(KEY_GROUP_NAME) && it.key != KEY_GROUP_NAME + callId }
            .mapNotNull { (it.value as? String)?.lowercase() }
            .toSet()

    /** Saves a group's name. Names are unique: a name another group has gets " 2", " 3" and so on added. */
    fun saveGroupName(context: Context, callId: String, name: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val edit = prefs.edit()
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            edit.remove(KEY_GROUP_NAME + callId)
        } else {
            val taken = otherGroupNames(context, callId)
            var unique = trimmed
            var n = 2
            while (unique.lowercase() in taken) unique = "$trimmed ${n++}"
            edit.putString(KEY_GROUP_NAME + callId, unique)
            // Keep "Group N" suggestions ahead of any number already used.
            Regex("Group (\\d+)", RegexOption.IGNORE_CASE).matchEntire(unique)?.groupValues?.get(1)?.toIntOrNull()?.let {
                if (it > prefs.getInt(KEY_GROUP_COUNTER, 0)) edit.putInt(KEY_GROUP_COUNTER, it)
            }
        }
        edit.apply()
    }

    /** The next unused "Group N" name, for a group that is being started or joined. */
    fun nextGroupName(context: Context): String {
        val taken = otherGroupNames(context, "")
        var number = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_GROUP_COUNTER, 0) + 1
        while ("group $number" in taken) number++
        return "Group $number"
    }

    /**
     * Gives a group that has no name a default one, "Group 1", "Group 2" and so on, once per group. Returns the name, or
     * null if the group is named already or was given a default before (so a name you cleared stays cleared).
     */
    fun defaultGroupName(context: Context, callId: String): String? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_GROUP_NAME + callId, null) != null || prefs.getBoolean(KEY_GROUP_DEFAULTED + callId, false)) return null
        prefs.edit().putBoolean(KEY_GROUP_DEFAULTED + callId, true).apply()
        return nextGroupName(context)
    }

    /** True once the rider has said "not now" to linking the headset with Android, so the app does not keep asking. */
    fun companionDeclined(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_COMPANION_DECLINED, false)

    fun setCompanionDeclined(context: Context, declined: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_COMPANION_DECLINED, declined).apply()
    }
}
