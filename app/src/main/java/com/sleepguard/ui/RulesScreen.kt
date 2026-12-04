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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sleepguard.data.GuardConfig
import com.sleepguard.util.TimeWindowUtil
import kotlin.math.roundToInt

private enum class EditingTimeTarget {
    TRIGGER_START, TRIGGER_END, LOCK_START, LOCK_END
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesScreen(
    config: GuardConfig,
    isSettingsLocked: Boolean,
    minutesUntilUnlock: Int,
    onUpdateTriggerWindow: (Int, Int) -> Unit,
    onUpdateLockWindow: (Int, Int) -> Unit,
    onUpdateCooldownMinutes: (Int) -> Unit,
    onUpdateMaxPopupCount: (Int) -> Unit
) {
    var editingTarget by remember { mutableStateOf<EditingTimeTarget?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "作息与锁定规则",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        if (isSettingsLocked) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "设置当前已锁定",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "预计 ${TimeWindowUtil.formatMinuteOfDay(config.lockEndMinute)} 解锁（还剩 ${
                                TimeWindowUtil.formatDurationMinutes(minutesUntilUnlock)
                            }），此时不可放宽弹窗规则。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // 1. 弹窗生效时段
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "夜间弹窗生效时段",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "在此时间段内使用监控名单中的应用时，触发递增难度休息弹窗（支持跨午夜，如 23:30 - 07:00）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TimePickButton(
                        label = "开始时间",
                        minute = config.triggerStartMinute,
                        enabled = !isSettingsLocked,
                        modifier = Modifier.weight(1f),
                        onClick = { editingTarget = EditingTimeTarget.TRIGGER_START }
                    )
                    TimePickButton(
                        label = "结束时间",
                        minute = config.triggerEndMinute,
                        enabled = !isSettingsLocked,
                        modifier = Modifier.weight(1f),
                        onClick = { editingTarget = EditingTimeTarget.TRIGGER_END }
                    )
                }
            }
        }

        // 2. 设置锁定时段
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "设置锁定时段",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "进入此时段后禁止修改弹窗时间、关闭守护或移除已监控应用，直到次日解锁时间后恢复可编辑。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TimePickButton(
                        label = "锁定开始",
                        minute = config.lockStartMinute,
                        enabled = !isSettingsLocked,
                        modifier = Modifier.weight(1f),
                        onClick = { editingTarget = EditingTimeTarget.LOCK_START }
                    )
                    TimePickButton(
                        label = "解锁时间",
                        minute = config.lockEndMinute,
                        enabled = !isSettingsLocked,
                        modifier = Modifier.weight(1f),
                        onClick = { editingTarget = EditingTimeTarget.LOCK_END }
                    )
                }
            }
        }

        // 3. 弹窗策略参数
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "弹窗与安全参数",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("息屏难度重置冷却", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "${config.cooldownResetMinutes} 分钟",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "息屏后会立刻清空弹窗；持续息屏超过该时长后，下次亮屏难度才重置回 Lv.1。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = config.cooldownResetMinutes.toFloat(),
                        onValueChange = { onUpdateCooldownMinutes(it.roundToInt()) },
                        valueRange = 1f..15f,
                        steps = 13,
                        enabled = !isSettingsLocked
                    )
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("同屏最大弹窗上限", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "${config.maxPopupCount} 个",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "防止点到假关闭按钮分裂弹窗过多导致手机卡顿。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = config.maxPopupCount.toFloat(),
                        onValueChange = { onUpdateMaxPopupCount(it.roundToInt()) },
                        valueRange = 2f..10f,
                        steps = 7,
                        enabled = !isSettingsLocked
                    )
                }
            }
        }
    }

    val target = editingTarget
    if (target != null) {
        val initialMinute = when (target) {
            EditingTimeTarget.TRIGGER_START -> config.triggerStartMinute
            EditingTimeTarget.TRIGGER_END -> config.triggerEndMinute
            EditingTimeTarget.LOCK_START -> config.lockStartMinute
            EditingTimeTarget.LOCK_END -> config.lockEndMinute
        }
        val pickerState = rememberTimePickerState(
            initialHour = initialMinute / 60,
            initialMinute = initialMinute % 60,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { editingTarget = null },
            title = {
                Text(
                    when (target) {
                        EditingTimeTarget.TRIGGER_START -> "选择弹窗开始时间"
                        EditingTimeTarget.TRIGGER_END -> "选择弹窗结束时间"
                        EditingTimeTarget.LOCK_START -> "选择设置锁定开始时间"
                        EditingTimeTarget.LOCK_END -> "选择设置解锁时间"
                    }
                )
            },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selected = pickerState.hour * 60 + pickerState.minute
                        when (target) {
                            EditingTimeTarget.TRIGGER_START ->
                                onUpdateTriggerWindow(selected, config.triggerEndMinute)
                            EditingTimeTarget.TRIGGER_END ->
                                onUpdateTriggerWindow(config.triggerStartMinute, selected)
                            EditingTimeTarget.LOCK_START ->
                                onUpdateLockWindow(selected, config.lockEndMinute)
                            EditingTimeTarget.LOCK_END ->
                                onUpdateLockWindow(config.lockStartMinute, selected)
                        }
                        editingTarget = null
                    }
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTarget = null }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun TimePickButton(
    label: String,
    minute: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = label, style = MaterialTheme.typography.labelSmall)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = TimeWindowUtil.formatMinuteOfDay(minute),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
