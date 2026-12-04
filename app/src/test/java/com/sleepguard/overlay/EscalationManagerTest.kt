package com.sleepguard.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EscalationManagerTest {

    @Test
    fun `levels escalate rapidly from 1 to 4 as user keeps dismissing`() {
        val mgr = EscalationManager()
        assertEquals(1, mgr.currentLevel)

        // 关掉 1 次直接升到 Lv.2
        mgr.onPopupDismissed(1_000L)
        assertEquals(2, mgr.currentLevel)

        // 关掉 2 次仍在 Lv.2
        mgr.onPopupDismissed(10_000L)
        assertEquals(2, mgr.currentLevel)

        // 关掉 3 次升到 Lv.3
        mgr.onPopupDismissed(20_000L)
        assertEquals(3, mgr.currentLevel)

        // 关掉 5 次升到 Lv.4
        mgr.onPopupDismissed(30_000L)
        mgr.onPopupDismissed(40_000L)
        assertEquals(4, mgr.currentLevel)
    }

    @Test
    fun `short screen off retains difficulty while long screen off resets`() {
        val mgr = EscalationManager()
        repeat(3) { mgr.onPopupDismissed(10_000L + it * 10_000L) }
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
    fun `tight reopen delay is respected`() {
        val mgr = EscalationManager()
        assertTrue(mgr.canShowPopup(1_000L))
        // 第 1 次关闭后升到 Lv.2，间隔 3 秒
        mgr.onPopupDismissed(1_000L)
        assertFalse(mgr.canShowPopup(3_500L))
        assertTrue(mgr.canShowPopup(4_100L))
    }
}
