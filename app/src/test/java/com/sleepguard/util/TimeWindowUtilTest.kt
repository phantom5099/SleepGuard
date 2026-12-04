package com.sleepguard.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeWindowUtilTest {

    @Test
    fun `standard night trigger window 02_00 to 07_00`() {
        val start = 2 * 60
        val end = 7 * 60
        assertFalse(TimeWindowUtil.isInTimeWindow(1 * 60 + 59, start, end))
        assertTrue(TimeWindowUtil.isInTimeWindow(2 * 60, start, end))
        assertTrue(TimeWindowUtil.isInTimeWindow(3 * 60 + 30, start, end))
        assertTrue(TimeWindowUtil.isInTimeWindow(6 * 60 + 59, start, end))
        assertFalse(TimeWindowUtil.isInTimeWindow(7 * 60, start, end))
    }

    @Test
    fun `lock window 00_00 to 09_00 and countdown`() {
        val start = 0
        val end = 9 * 60
        assertFalse(TimeWindowUtil.isInTimeWindow(23 * 60 + 59, start, end))
        assertTrue(TimeWindowUtil.isInTimeWindow(0, start, end))
        assertTrue(TimeWindowUtil.isInTimeWindow(2 * 60 + 15, start, end))
        assertFalse(TimeWindowUtil.isInTimeWindow(9 * 60, start, end))

        assertEquals(6 * 60 + 45, TimeWindowUtil.minutesRemainingUntilEnd(2 * 60 + 15, start, end))
        assertEquals(0, TimeWindowUtil.minutesRemainingUntilEnd(10 * 60, start, end))
    }

    @Test
    fun `cross midnight window 23_30 to 07_00`() {
        val start = 23 * 60 + 30
        val end = 7 * 60
        assertFalse(TimeWindowUtil.isInTimeWindow(23 * 60 + 29, start, end))
        assertTrue(TimeWindowUtil.isInTimeWindow(23 * 60 + 30, start, end))
        assertTrue(TimeWindowUtil.isInTimeWindow(0, start, end))
        assertTrue(TimeWindowUtil.isInTimeWindow(6 * 60 + 59, start, end))
        assertFalse(TimeWindowUtil.isInTimeWindow(7 * 60, start, end))

        assertEquals(7 * 60 + 30, TimeWindowUtil.minutesRemainingUntilEnd(23 * 60 + 30, start, end))
        assertEquals(5 * 60, TimeWindowUtil.minutesRemainingUntilEnd(2 * 60, start, end))
    }
}
