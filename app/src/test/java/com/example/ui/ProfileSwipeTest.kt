package com.example.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileSwipeTest {

    @Test
    fun resolveAdjacentProfileKey_wrapsForwardAndBackwardAcrossProfiles() {
        val keys = listOf("u1_p1", "u1_p2", "u2_p3")

        assertEquals("u1_p2", resolveAdjacentProfileKey(keys, "u1_p1", step = 1))
        assertEquals("u2_p3", resolveAdjacentProfileKey(keys, "u1_p2", step = 1))
        assertEquals("u1_p1", resolveAdjacentProfileKey(keys, "u2_p3", step = 1))

        assertEquals("u2_p3", resolveAdjacentProfileKey(keys, "u1_p1", step = -1))
        assertEquals("u1_p1", resolveAdjacentProfileKey(keys, "u1_p2", step = -1))
        assertEquals("u1_p2", resolveAdjacentProfileKey(keys, "u2_p3", step = -1))
    }

    @Test
    fun resolveAdjacentProfileKey_returnsNullWhenSingleEmptyOrZeroStep() {
        assertNull(resolveAdjacentProfileKey(emptyList(), null, step = 1))
        assertNull(resolveAdjacentProfileKey(listOf("u1_p1"), "u1_p1", step = 1))
        assertNull(resolveAdjacentProfileKey(listOf("u1_p1", "u1_p2"), "u1_p1", step = 0))
        assertEquals("u1_p2", resolveAdjacentProfileKey(listOf("u1_p1", "u1_p2"), null, step = 1))
    }
}
