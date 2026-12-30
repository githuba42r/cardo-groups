package com.a42r.cardogroups

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupRosterTest {
    private val me = "00:0A:9B:99:54:33"
    private val leader = "00:0A:9B:99:59:99"
    private val other = "00:0A:9B:11:22:33"

    private fun state(vararg names: Pair<String, String>) = GroupState(
        groupSize = 3,
        nodeId = 1,
        creatorAddress = leader,
        members = listOf(GroupMember(other, 2), GroupMember(me, 1), GroupMember(leader, 0)),
        names = mapOf(*names),
    )

    @Test
    fun youFirstThenLeaderThenOthers() {
        val roster = GroupRoster.build(state(), me, "PT EDGE", cachedName = { null })
        assertEquals(listOf(me, leader, other), roster.rows.map { it.address })
        assertEquals(listOf(true, false, false), roster.rows.map { it.isYou })
        assertTrue(roster.rows[1].isLeader)
    }

    @Test
    fun namesComeFromTheHeadsetThenTheCache() {
        val roster = GroupRoster.build(state(leader to "Phil"), me, "PT EDGE", cachedName = { if (it == other) "Sam" else null })
        assertEquals(listOf("PT EDGE", "Phil", "Sam"), roster.rows.map { it.name })
    }

    @Test
    fun unknownNamesStayNull() {
        assertEquals(null, GroupRoster.build(state(), me, null, cachedName = { null }).rows.last().name)
    }

    @Test
    fun countsMembersTheHeadsetHasNotReported() {
        val s = state().copy(groupSize = 9)
        assertEquals(6, GroupRoster.build(s, me, null, cachedName = { null }).unreported)
    }

    @Test
    fun noRosterWithoutAGroup() {
        val roster = GroupRoster.build(state().copy(groupSize = 1), me, null, cachedName = { null })
        assertTrue(roster.rows.isEmpty())
    }

    @Test
    fun aNameYouGaveARiderWinsOverTheHeadset() {
        val roster = GroupRoster.build(state(leader to "Phil"), me, "PT EDGE", customName = { if (it == leader) "Boss" else null }, cachedName = { null })
        assertEquals("Boss", roster.rows.first { it.address == leader }.name)
    }
}
