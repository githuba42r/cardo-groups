package com.a42r.cardogroups

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** A copy of the headset's configuration blocks, each exactly as the headset reported it, so they can be written back. */
data class SettingsBackup(
    val createdMs: Long,
    val headsetName: String?,
    val model: String?,
    val address: String,
    /** Config type to payload, as hex. */
    val params: Map<Int, String>,
)

object SettingsBackups {
    /** User-changeable blocks: user config 1 and 2, volumes, ASR threshold, accessories and equalizer profiles. */
    val RESTORABLE_TYPES = listOf(0x00, 0x02, 0x06, 0x81, 0x83, 0x84)

    // Not requested: the Edge answers a request for 0x85 (PackTalk mode) with an empty reply and then keeps sending empty
    // parameter updates until the link is dropped.

    /** Recorded for reference only, never written back: headset type and software version. */
    val INFO_TYPES = listOf(0x03, 0x04)

    private const val PREFS = "cardo"
    private const val KEY = "settings_backups"
    private const val MAX_BACKUPS = 5

    fun load(context: Context): List<SettingsBackup> {
        val text = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching { decode(text) }.getOrDefault(emptyList())
    }

    fun add(context: Context, backup: SettingsBackup) {
        val all = (listOf(backup) + load(context)).take(MAX_BACKUPS)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, encode(all)).apply()
    }

    fun encode(backups: List<SettingsBackup>): String = JSONArray().apply {
        backups.forEach { b ->
            put(JSONObject().apply {
                put("created", b.createdMs)
                put("name", b.headsetName ?: JSONObject.NULL)
                put("model", b.model ?: JSONObject.NULL)
                put("address", b.address)
                put("params", JSONObject().apply { b.params.forEach { (type, hex) -> put(type.toString(), hex) } })
            })
        }
    }.toString()

    fun decode(text: String): List<SettingsBackup> {
        val array = JSONArray(text)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            val params = o.getJSONObject("params")
            SettingsBackup(
                createdMs = o.getLong("created"),
                headsetName = o.optString("name").takeIf { !o.isNull("name") && it.isNotEmpty() },
                model = o.optString("model").takeIf { !o.isNull("model") && it.isNotEmpty() },
                address = o.getString("address"),
                params = params.keys().asSequence().associate { it.toInt() to params.getString(it) },
            )
        }
    }
}
