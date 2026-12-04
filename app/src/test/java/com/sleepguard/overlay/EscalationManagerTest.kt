package com.sleepguard.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EscalationManagerTest {

    @Test
    fun `levels escalate from 1 to 4 as user keeps dismissing`() {
        val mgr = EscalationManager()
        assertEquals(1, mgr.currentLevel)

        mgr.onPopupDismissed(1_000L)
        assertEquals(1, mgr.currentLevel)

        mgr.onPopupDismissed(20_000L)
        assertEquals(2, mgr.currentLevel)

        repeat(3) { mgr.onPopupDismissed(100_000L + it * 10_000L) }
        assertEquals(3, mgr.currentLevel)

        repeat(3) { mgr.onPopupDismissed(200_000L + it * 10_000L) }
        assertEquals(4, mgr.currentLevel)
    }

    @Test
    fun `short screen off retains difficulty while long screen off resets`() {
        val mgr = EscalationManager()
        repeat(5) { mgr.onPopupDismissed(10_000L + it * 10_000L) }
        assertEquals(3, mgr.currentLevel)

        // 息屏 30 秒后秒亮屏：不重置难度
        mgr.onScreenOff(100_000L)
        mgr.onScreenUnlocked(130_000L, cooldownResetMinutes = 5)
        assertEquals(3, mgr.currentLevel)

        // 息屏满 5 分钟后亮屏：重置回 Lv.1
        mgr.onScreenOff(200_000L)
        mgr.onScreenUnlocked(200_000L + 5 * 60_000L, cooldownResetMinutes = 5)
        assertEquals(1, mgr.currentLevel)
        assertEquals(0, mgr.dismissCount)
    }

    @Test
    fun `reopen delay is respected`() {
        val mgr = EscalationManager()
        assertTrue(mgr.canShowPopup(1_000L))
        mgr.onPopupDismissed(1_000L)
        assertFalse(mgr.canShowPopup(5_000L))
        assertTrue(mgr.canShowPopup(13_000L))
    }
}
