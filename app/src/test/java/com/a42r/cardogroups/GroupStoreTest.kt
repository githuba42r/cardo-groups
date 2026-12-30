package com.a42r.cardogroups

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GroupStoreTest {
    private fun group(id: String, seen: Long, names: Map<String, String> = emptyMap()) =
        RememberedGroup(id, "00:0A:9B:99:59:99", 3, "D5", listOf("D7"), names, listOf("A"), seen)

    @Test
    fun newestFirstAndNoDuplicates() {
        val list = GroupStore.merge(GroupStore.merge(emptyList(), group("a", 1)), group("b", 2))
        assertEquals(listOf("b", "a"), list.map { it.callId })
        assertEquals(listOf("a", "b"), GroupStore.merge(list, group("a", 3)).map { it.callId })
    }

    @Test
    fun keepsNamesLearnedEarlier() {
        val first = GroupStore.merge(emptyList(), group("a", 1, mapOf("X" to "Sam")))
        val second = GroupStore.merge(first, group("a", 2, mapOf("Y" to "Alex")))
        assertEquals(mapOf("X" to "Sam", "Y" to "Alex"), second.single().names)
    }

    @Test
    fun keepsAtMostTenGroups() {
        val list = (1..12).fold(emptyList<RememberedGroup>()) { acc, i -> GroupStore.merge(acc, group("g$i", i.toLong())) }
        assertEquals(10, list.size)
        assertEquals("g12", list.first().callId)
    }

    @Test
    fun incompleteStateIsNotRemembered() {
        assertNull(GroupStore.fromState(GroupState(groupSize = 9, groupInfoHex = "D5 52 21 00 00")))
    }
}
