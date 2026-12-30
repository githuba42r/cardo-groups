package com.a42r.cardogroups

/** One line of the member list shown on the main screen. */
data class RosterRow(val name: String?, val address: String, val isLeader: Boolean, val isYou: Boolean)

/** The member list as the headset reported it, plus how many members it has not reported yet. */
data class Roster(val rows: List<RosterRow>, val unreported: Int)

object GroupRoster {
    /**
     * Builds the list from the headset's member list. Names come from the user's own labels, then what the headset has pushed (and the cache of
     * earlier names); the headset's own name is [ownName]. The leader is the group creator.
     */
    fun build(
        state: GroupState,
        ownAddress: String?,
        ownName: String?,
        customName: (String) -> String? = { null },
        cachedName: (String) -> String?,
    ): Roster {
        val size = state.groupSize ?: 0
        if (size <= 1) return Roster(emptyList(), 0)
        val rows = state.members.map { member ->
            val you = ownAddress != null && member.address.equals(ownAddress, ignoreCase = true)
            val name = if (you) {
                ownName ?: state.names[member.address]
            } else {
                customName(member.address) ?: state.names[member.address] ?: cachedName(member.address)
            }
            RosterRow(
                name = name,
                address = member.address,
                isLeader = state.creatorAddress.equals(member.address, ignoreCase = true),
                isYou = you,
            )
        }.sortedWith(compareByDescending<RosterRow> { it.isYou }.thenByDescending { it.isLeader }.thenBy { it.name ?: it.address })
        return Roster(rows, (size - rows.size).coerceAtLeast(0))
    }
}
