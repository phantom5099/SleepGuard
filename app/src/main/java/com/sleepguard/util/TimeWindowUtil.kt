package com.sleepguard.util

import java.util.Calendar
import java.util.Locale

object TimeWindowUtil {
    const val MINUTES_PER_DAY = 24 * 60

    fun currentMinuteOfDay(calendar: Calendar = Calendar.getInstance()): Int {
        return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    }

    /**
     * 判断 [nowMinute] 是否处于 [startMinute, endMinute) 区间内，支持跨午夜区间（例如 23:30 ~ 07:00）。
     * 若 startMinute == endMinute，则视为关闭（返回 false）。
     */
    fun isInTimeWindow(nowMinute: Int, startMinute: Int, endMinute: Int): Boolean {
        val now = normalize(nowMinute)
        val start = normalize(startMinute)
        val end = normalize(endMinute)
        if (start == end) return false
        return if (start < end) {
            now in start until end
        } else {
            // 跨午夜，例如 23:30 (1410) ~ 07:00 (420)
            now >= start || now < end
        }
    }

    /**
     * 若当前处于区间内，返回距离 [endMinute] 还剩多少分钟；不在区间内则返回 0。
     */
    fun minutesRemainingUntilEnd(nowMinute: Int, startMinute: Int, endMinute: Int): Int {
        if (!isInTimeWindow(nowMinute, startMinute, endMinute)) return 0
        val now = normalize(nowMinute)
        val end = normalize(endMinute)
        return if (end > now) {
            end - now
        } else {
            (MINUTES_PER_DAY - now) + end
        }
    }

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val m = normalize(minuteOfDay)
        val hour = m / 60
        val minute = m % 60
        return String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
    }

    fun formatDurationMinutes(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val hours = safe / 60
        val minutes = safe % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}小时${minutes}分钟"
            hours > 0 -> "${hours}小时"
            else -> "${minutes}分钟"
        }
    }

    private fun normalize(minute: Int): Int {
        val mod = minute % MINUTES_PER_DAY
        return if (mod < 0) mod + MINUTES_PER_DAY else mod
    }
}
