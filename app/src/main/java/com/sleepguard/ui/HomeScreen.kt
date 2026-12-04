package com.sleepguard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sleepguard.data.GuardConfig
import com.sleepguard.monitor.GuardRuntimeSnapshot
import com.sleepguard.util.PermissionStatus
import com.sleepguard.util.PermissionUtil
import com.sleepguard.util.TimeWindowUtil

@Composable
fun HomeScreen(
    config: GuardConfig,
    runtime: GuardRuntimeSnapshot,
    permissions: PermissionStatus,
    isSettingsLocked: Boolean,
    minutesUntilUnlock: Int,
    onToggleGuard: (Boolean) -> Unit,
    onTogglePreview: () -> Unit,
    onOpenOverlayPerm: () -> Unit,
    onOpenUsagePerm: () -> Unit,
    onRequestNotificationPerm: () -> Unit,
    onOpenBatteryPerm: () -> Unit,
    onOpenVendorSettings: () -> Unit
) {
    val triggerText = "${TimeWindowUtil.formatMinuteOfDay(config.triggerStartMinute)} - ${
        TimeWindowUtil.formatMinuteOfDay(config.triggerEndMinute)
    }"
    val lockText = "${TimeWindowUtil.formatMinuteOfDay(config.lockStartMinute)} - ${
        TimeWindowUtil.formatMinuteOfDay(config.lockEndMinute)
    }"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. 守护总控卡片
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (config.isEnabled && runtime.isServiceRunning) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (config.isEnabled) "🌙 睡眠守护已开启" else "睡眠守护未开启",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "生效时段 $triggerText · 已选 ${config.targetPackages.size} 个应用",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val disableBlocked = isSettingsLocked && config.isEnabled && config.targetPackages.isNotEmpty()
                    val canTurnOn = permissions.allCoreGranted && config.targetPackages.isNotEmpty()
                    Switch(
                        checked = config.isEnabled,
                        enabled = if (config.isEnabled) !disableBlocked else canTurnOn,
                        onCheckedChange = onToggleGuard
                    )
                }

                if (isSettingsLocked && config.isEnabled && config.targetPackages.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "锁定时段（$lockText），还剩 ${
                                TimeWindowUtil.formatDurationMinutes(minutesUntilUnlock)
                            } 解锁关闭与修改权限",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else if (!permissions.allCoreGranted) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "请先在下方授予「悬浮窗」和「使用情况访问」两项核心权限后再开启守护。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (config.targetPackages.isEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "请先点击底部「应用名单」勾选至少 1 个需要拦截的应用（如 Chrome / 抖音），再开启守护。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 2. 白天一键预览测试卡片
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "交互效果调试（白天可用）",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "无需等到凌晨 2 点，直接体验 Lv.1 → Lv.4 仿网页广告弹窗递增难度、假关闭分裂小窗与息屏清空。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onTogglePreview,
                    enabled = permissions.overlayGranted,
                    colors = if (runtime.isPreviewMode) {
                        ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (runtime.isPreviewMode) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (runtime.isPreviewMode) "停止预览测试" else "立即预览防熬夜弹窗"
                    )
                }
            }
        }

        // 3. 实时监测诊断卡片
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "实时运行状态",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                StatusRow("后台守护服务", if (runtime.isServiceRunning) "运行中" else "未运行")
                StatusRow("是否处于弹窗时段", if (runtime.isInTriggerWindow) "是（已激活监测）" else "否（省电休眠）")
                StatusRow("当前通话/语音避让", if (runtime.isInCall) "通话中（自动静默）" else "无通话")
                StatusRow("当前前台应用", runtime.currentForegroundPackage ?: "—")
                StatusRow("当前弹窗难度", "Lv.${runtime.currentLevel}（已关闭 ${runtime.dismissCount} 次）")
                StatusRow("同屏活跃弹窗数", "${runtime.activePopupCount} / ${config.maxPopupCount}")
            }
        }

        // 4. 权限与机型自检面板
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "权限与机型自检",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                PermissionItem(
                    title = "悬浮窗权限（必填）",
                    subtitle = "允许在监控应用上层弹出防熬夜提醒",
                    granted = permissions.overlayGranted,
                    onClick = onOpenOverlayPerm
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                PermissionItem(
                    title = "使用情况访问权限（必填）",
                    subtitle = "仅识别正在前台使用的应用，后台不算",
                    granted = permissions.usageStatsGranted,
                    onClick = onOpenUsagePerm
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                PermissionItem(
                    title = "通知权限（建议开启）",
                    subtitle = "保持前台守护服务常驻，避免系统杀后台",
                    granted = permissions.notificationGranted,
                    onClick = onRequestNotificationPerm
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                PermissionItem(
                    title = "忽略电池优化（建议开启）",
                    subtitle = "防止红米 HyperOS / 华为鸿蒙半夜冻结服务",
                    granted = permissions.ignoringBatteryOptimizations,
                    onClick = onOpenBatteryPerm
                )

                val vendorHint = PermissionUtil.vendorHint()
                if (vendorHint != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "国产系统保活提示",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = vendorHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(onClick = onOpenVendorSettings) {
                                Text("前往机型权限/启动管理")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun PermissionItem(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (granted) Color(0xFF4ADE80) else MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onClick) {
            Text(text = if (granted) "已授权" else "去开启")
        }
    }
}
