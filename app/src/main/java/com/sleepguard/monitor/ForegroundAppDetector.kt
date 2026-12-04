package com.sleepguard.monitor

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build

/**
 * 基于 UsageStatsManager.queryEvents() 的前台应用识别器。
 * 只依据真正切换到前台的 ACTIVITY_RESUMED 事件更新当前应用：
 * 1. 严格排除后台挂起应用；
 * 2. 避免同一应用内部多 Activity 切换时旧 Activity 触发 ACTIVITY_STOPPED 导致误判退出、弹窗莫名消失；
 * 3. 过滤输入法、系统状态栏等瞬态系统组件，防止弹出键盘或下拉状态栏时误清弹窗。
 */
class ForegroundAppDetector(context: Context) {

    private val usageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    private var currentForegroundPackage: String? = null
    private var lastProcessedEventTimeMs: Long = 0L

    private val ignoredTransientPackages = setOf(
        "com.android.systemui",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.google.android.inputmethod.latin",
        "com.sohu.inputmethod.sogou",
        "com.baidu.input",
        "com.iflytek.inputmethod"
    )

    fun resetAndSync(nowMs: Long = System.currentTimeMillis(), lookbackMs: Long = 30 * 60_000L): String? {
        currentForegroundPackage = null
        lastProcessedEventTimeMs = (nowMs - lookbackMs).coerceAtLeast(0L)
        return pollCurrentForeground(nowMs)
    }

    fun pollCurrentForeground(nowMs: Long = System.currentTimeMillis()): String? {
        val manager = usageStatsManager ?: return null
        val queryStart = if (lastProcessedEventTimeMs > 0L && lastProcessedEventTimeMs <= nowMs) {
            (lastProcessedEventTimeMs - 500L).coerceAtLeast(0L)
        } else {
            (nowMs - 10 * 60_000L).coerceAtLeast(0L)
        }

        val events = runCatching { manager.queryEvents(queryStart, nowMs) }.getOrNull()
            ?: return currentForegroundPackage
        val event = UsageEvents.Event()
        var maxSeenTs = lastProcessedEventTimeMs

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.timeStamp <= lastProcessedEventTimeMs) continue
            if (event.timeStamp > maxSeenTs) {
                maxSeenTs = event.timeStamp
            }
            val pkg = event.packageName ?: continue
            if (ignoredTransientPackages.contains(pkg)) continue

            if (isResumedEvent(event.eventType)) {
                currentForegroundPackage = pkg
            }
        }

        lastProcessedEventTimeMs = maxSeenTs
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
}
