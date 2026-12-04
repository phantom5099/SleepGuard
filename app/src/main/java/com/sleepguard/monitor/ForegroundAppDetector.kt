package com.sleepguard.monitor

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build

/**
 * 基于 UsageStatsManager.queryEvents() 的前台应用识别器。
 * 只追踪真正处于前台屏幕交互中的应用（ACTIVITY_RESUMED），严格排除后台挂起应用。
 */
class ForegroundAppDetector(context: Context) {

    private val usageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    private var currentForegroundPackage: String? = null
    private var lastEventTimeMs: Long = 0L

    /**
     * 服务启动或屏幕解锁时调用：回溯最近 [lookbackMs] 找到最后一条前台活动事件，避免“刚解锁但未切换 App”时查不到事件。
     */
    fun resetAndSync(nowMs: Long = System.currentTimeMillis(), lookbackMs: Long = 30 * 60_000L): String? {
        currentForegroundPackage = null
        lastEventTimeMs = (nowMs - lookbackMs).coerceAtLeast(0L)
        return pollCurrentForeground(nowMs)
    }

    /**
     * 增量查询 [lastEventTimeMs, nowMs] 之间的前台切换事件。
     * 若期间用户停留在同一个 App 未切换，则保持上次记录的前台包名不变。
     */
    fun pollCurrentForeground(nowMs: Long = System.currentTimeMillis()): String? {
        val manager = usageStatsManager ?: return null
        val start = if (lastEventTimeMs > 0L && lastEventTimeMs <= nowMs) {
            lastEventTimeMs
        } else {
            (nowMs - 10 * 60_000L).coerceAtLeast(0L)
        }

        val events = runCatching { manager.queryEvents(start, nowMs) }.getOrNull() ?: return currentForegroundPackage
        val event = UsageEvents.Event()
        var latestTimestamp = lastEventTimeMs

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.timeStamp > latestTimestamp) {
                latestTimestamp = event.timeStamp
            }
            val pkg = event.packageName ?: continue
            if (isResumedEvent(event.eventType)) {
                currentForegroundPackage = pkg
            } else if (isStoppedEvent(event.eventType) && currentForegroundPackage == pkg) {
                // 当前记录的应用已经明确停止/退到后台，若后续无新的 RESUMED 则清空，绝不误判后台应用
                currentForegroundPackage = null
            }
        }

        // 向前推进游标（保留 1ms 避免边界丢事件）
        lastEventTimeMs = maxOf(latestTimestamp, nowMs - 2_000L)
        return currentForegroundPackage
    }

    fun clearState() {
        currentForegroundPackage = null
    }

    private fun isResumedEvent(eventType: Int): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            eventType == UsageEvents.Event.ACTIVITY_RESUMED
        } else {
            @Suppress("DEPRECATION")
            eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
        }
    }

    private fun isStoppedEvent(eventType: Int): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            eventType == UsageEvents.Event.ACTIVITY_STOPPED
        } else {
            false
        }
    }
}
