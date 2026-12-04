package com.sleepguard.overlay

/**
 * “越关越难”阶梯难度状态机（纯逻辑，支持单元测试）。
 *
 * - Lv.1 (0~1 次关闭)：偏小关闭按钮 + 3 秒倒计时
 * - Lv.2 (2~4 次关闭)：真假关闭按钮混排，点假按钮抖动嘲讽 + 分裂小窗
 * - Lv.3 (5~7 次关闭)：关闭按钮点击逃逸瞬移 3 次且变小
 * - Lv.4 (8 次及以上)：75% 大屏遮罩 + 长按 5 秒或两位数算术验证
 */
class EscalationManager {

    var dismissCount: Int = 0
        private set

    var lastScreenOffAtMs: Long = 0L
        private set

    var nextAllowedShowAtMs: Long = 0L
        private set

    val currentLevel: Int
        get() = when {
            dismissCount < 2 -> 1
            dismissCount < 5 -> 2
            dismissCount < 8 -> 3
            else -> 4
        }

    fun canShowPopup(nowMs: Long): Boolean = nowMs >= nextAllowedShowAtMs

    fun onPopupDismissed(nowMs: Long, previewMode: Boolean = false) {
        dismissCount++
        val delayMs = if (previewMode) {
            1_500L
        } else {
            reopenDelayMs(currentLevel)
        }
        nextAllowedShowAtMs = nowMs + delayMs
    }

    fun onScreenOff(nowMs: Long) {
        lastScreenOffAtMs = nowMs
        nextAllowedShowAtMs = 0L
    }

    fun onScreenUnlocked(nowMs: Long, cooldownResetMinutes: Int) {
        if (lastScreenOffAtMs > 0L) {
            val elapsedMs = nowMs - lastScreenOffAtMs
            val thresholdMs = cooldownResetMinutes.coerceAtLeast(1) * 60_000L
            if (elapsedMs >= thresholdMs) {
                dismissCount = 0
            }
        }
        nextAllowedShowAtMs = 0L
    }

    fun resetAll() {
        dismissCount = 0
        lastScreenOffAtMs = 0L
        nextAllowedShowAtMs = 0L
    }

    fun reopenDelayMs(level: Int): Long = when (level) {
        1 -> 12_000L
        2 -> 8_000L
        3 -> 5_000L
        else -> 4_000L
    }
}
