package com.a42r.cardogroups

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * A group this headset has been in, with the exact frames the headset reported for it. The headset holds only one
 * group at a time, so these are kept on the phone and replayed to switch back.
 */
data class RememberedGroup(
    val callId: String,
    val creatorAddress: String,
    val size: Int,
    val groupInfoHex: String,
    val memberFrames: List<String>,
    /** Member address to name, as far as the headset has reported them. */
    val names: Map<String, String>,
    val memberAddresses: List<String>,
    val lastSeenMs: Long,
)

object GroupStore {
    private const val PREFS = "cardo"
    private const val KEY = "remembered_groups"
    private const val MAX_GROUPS = 10

    fun fromState(state: GroupState, now: Long = System.currentTimeMillis()): RememberedGroup? {
        val callId = state.callId ?: return null
        if (!state.isComplete) return null
        return RememberedGroup(
            callId = callId,
            creatorAddress = state.creatorAddress ?: return null,
            size = state.groupSize ?: return null,
            groupInfoHex = state.groupInfoHex ?: return null,
            memberFrames = state.memberFrames.toSortedMap().values.toList(),
            names = state.names,
            memberAddresses = state.members.map { it.address },
            lastSeenMs = now,
        )
    }

    fun load(context: Context): List<RememberedGroup> {
        val text = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return runCatching { decode(text) }.getOrDefault(emptyList())
    }

    /** Adds or refreshes [group], keeping names learned earlier, newest first. */
    fun remember(context: Context, group: RememberedGroup) = save(context, merge(load(context), group))

    fun forget(context: Context, callId: String) = save(context, load(context).filterNot { it.callId == callId })

    fun merge(existing: List<RememberedGroup>, group: RememberedGroup): List<RememberedGroup> {
        val old = existing.firstOrNull { it.callId == group.callId }
        val merged = group.copy(names = (old?.names.orEmpty()) + group.names)
        return (listOf(merged) + existing.filterNot { it.callId == group.callId }).take(MAX_GROUPS)
    }

    private fun save(context: Context, groups: List<RememberedGroup>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, encode(groups)).apply()
    }

    fun encode(groups: List<RememberedGroup>): String = JSONArray().apply {
        groups.forEach { g ->
            put(JSONObject().apply {
                put("callId", g.callId)
                put("creator", g.creatorAddress)
                put("size", g.size)
                put("info", g.groupInfoHex)
                put("frames", JSONArray(g.memberFrames))
                put("members", JSONArray(g.memberAddresses))
                put("names", JSONObject(g.names))
                put("seen", g.lastSeenMs)
            })
        }
    }.toString()

    fun decode(text: String): List<RememberedGroup> {
        val array = JSONArray(text)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            val names = o.getJSONObject("names")
            RememberedGroup(
                callId = o.getString("callId"),
                creatorAddress = o.getString("creator"),
                size = o.getInt("size"),
                groupInfoHex = o.getString("info"),
                memberFrames = o.getJSONArray("frames").let { a -> (0 until a.length()).map(a::getString) },
                memberAddresses = o.getJSONArray("members").let { a -> (0 until a.length()).map(a::getString) },
                names = names.keys().asSequence().associateWith { names.getString(it) },
                lastSeenMs = o.getLong("seen"),
            )
        }
    }
}
