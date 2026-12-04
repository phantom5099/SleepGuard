package com.sleepguard.overlay

/**
 * 强力“越关越难”阶梯难度状态机（纯逻辑，支持单元测试）。
 *
 * - Lv.1 (0 次关闭)：全屏 80% 拦截遮罩 + 假关闭按钮（点假按钮震动+分裂小窗）+ 5秒倒计时角落极小跳过键
 * - Lv.2 (1~2 次关闭)：全屏 86% 遮罩 + 伴随干扰贴片广告 + 真实关闭按钮随机瞬移缩水 5 次
 * - Lv.3 (3~4 次关闭)：全屏 92% 遮罩 + 连续答对 2 道两位数加减题（错 1 次清零重来）
 * - Lv.4 (5 次及以上)：全屏 96% 近黑遮罩 + 算术解锁 + 连续长按 10 秒清醒宣言（松手归零）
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
            dismissCount == 0 -> 1
            dismissCount <= 2 -> 2
            dismissCount <= 4 -> 3
            else -> 4
        }

    fun canShowPopup(nowMs: Long): Boolean = nowMs >= nextAllowedShowAtMs

    fun onPopupDismissed(nowMs: Long, previewMode: Boolean = false) {
        dismissCount++
        val delayMs = if (previewMode) {
            1_000L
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
        1 -> 5_000L
        2 -> 3_000L
        3 -> 2_500L
        else -> 2_000L
    }
}
