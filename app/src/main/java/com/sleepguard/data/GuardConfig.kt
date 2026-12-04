package com.sleepguard.data

data class GuardConfig(
    val isEnabled: Boolean = false,
    val triggerStartMinute: Int = 2 * 60,      // 默认 02:00 开始弹窗
    val triggerEndMinute: Int = 7 * 60,        // 默认 07:00 停止弹窗
    val lockStartMinute: Int = 0,              // 默认 00:00 锁定设置
    val lockEndMinute: Int = 9 * 60,           // 默认 09:00 解锁设置
    val targetPackages: Set<String> = emptySet(),
    val cooldownResetMinutes: Int = 5,         // 息屏满 5 分钟后重置弹窗难度
    val maxPopupCount: Int = 6                 // 同屏最大弹窗上限，防止卡顿
)
