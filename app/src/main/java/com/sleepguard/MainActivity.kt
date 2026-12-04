package com.sleepguard

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sleepguard.data.ConfigRepository
import com.sleepguard.data.GuardConfig
import com.sleepguard.monitor.GuardForegroundService
import com.sleepguard.monitor.GuardRuntimeState
import com.sleepguard.ui.AppPickerScreen
import com.sleepguard.ui.HomeScreen
import com.sleepguard.ui.RulesScreen
import com.sleepguard.ui.theme.SleepGuardTheme
import com.sleepguard.util.InstalledAppsLoader
import com.sleepguard.util.LaunchableAppInfo
import com.sleepguard.util.PermissionUtil
import com.sleepguard.util.TimeWindowUtil
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SleepGuardTheme {
                SleepGuardApp()
            }
        }
    }
}

@Composable
private fun SleepGuardApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val repository = remember { ConfigRepository(context.applicationContext) }

    val config by repository.configFlow.collectAsState(initial = GuardConfig())
    val runtime by GuardRuntimeState.snapshot.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var permissionStatus by remember { mutableStateOf(PermissionUtil.checkAll(context)) }
    var nowMinute by remember { mutableIntStateOf(TimeWindowUtil.currentMinuteOfDay()) }

    var installedApps by remember { mutableStateOf<List<LaunchableAppInfo>>(emptyList()) }
    var isLoadingApps by remember { mutableStateOf(true) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        permissionStatus = PermissionUtil.checkAll(context)
    }

    // 回到页面时自动刷新权限状态与当前时间
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionStatus = PermissionUtil.checkAll(context)
                nowMinute = TimeWindowUtil.currentMinuteOfDay()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 每 20 秒刷新一次当前分钟，保证锁定时段准点切换
    LaunchedEffect(Unit) {
        while (true) {
            nowMinute = TimeWindowUtil.currentMinuteOfDay()
            delay(20_000L)
        }
    }

    // 异步加载可启动应用列表
    LaunchedEffect(Unit) {
        isLoadingApps = true
        installedApps = InstalledAppsLoader.loadLaunchableApps(context)
        isLoadingApps = false
    }

    // 若已启用但服务未运行且核心权限就绪，自动拉起前台服务
    LaunchedEffect(config.isEnabled, permissionStatus.allCoreGranted) {
        if (config.isEnabled && permissionStatus.allCoreGranted && !runtime.isServiceRunning) {
            GuardForegroundService.startService(context)
        }
    }

    val isSettingsLocked = TimeWindowUtil.isInTimeWindow(
        nowMinute = nowMinute,
        startMinute = config.lockStartMinute,
        endMinute = config.lockEndMinute
    )
    val minutesUntilUnlock = TimeWindowUtil.minutesRemainingUntilEnd(
        nowMinute = nowMinute,
        startMinute = config.lockStartMinute,
        endMinute = config.lockEndMinute
    )

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Bedtime, contentDescription = null) },
                    label = { Text("守护") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Apps, contentDescription = null) },
                    label = { Text("应用名单") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Schedule, contentDescription = null) },
                    label = { Text("规则") }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> HomeScreen(
                    config = config,
                    runtime = runtime,
                    permissions = permissionStatus,
                    isSettingsLocked = isSettingsLocked,
                    minutesUntilUnlock = minutesUntilUnlock,
                    onToggleGuard = { enabled ->
                        if (!enabled && isSettingsLocked && config.targetPackages.isNotEmpty()) return@HomeScreen
                        scope.launch {
                            repository.setEnabled(enabled)
                            if (enabled) {
                                GuardForegroundService.startService(context)
                            } else {
                                GuardForegroundService.stopService(context)
                            }
                        }
                    },
                    onTogglePreview = {
                        if (runtime.isPreviewMode) {
                            GuardForegroundService.stopPreview(context)
                        } else {
                            GuardForegroundService.startPreview(context)
                        }
                    },
                    onOpenOverlayPerm = { PermissionUtil.openOverlaySettings(context) },
                    onOpenUsagePerm = { PermissionUtil.openUsageStatsSettings(context) },
                    onRequestNotificationPerm = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            PermissionUtil.openAppDetailsSettings(context)
                        }
                    },
                    onOpenBatteryPerm = { PermissionUtil.openBatteryOptimizationSettings(context) },
                    onOpenVendorSettings = { PermissionUtil.openVendorSpecificSettings(context) }
                )

                1 -> AppPickerScreen(
                    apps = installedApps,
                    isLoading = isLoadingApps,
                    selectedPackages = config.targetPackages,
                    isSettingsLocked = isSettingsLocked,
                    lockEndMinute = config.lockEndMinute,
                    onTogglePackage = { pkg, monitored ->
                        if (!monitored && isSettingsLocked) return@AppPickerScreen
                        scope.launch { repository.setPackageMonitored(pkg, monitored) }
                    }
                )

                2 -> RulesScreen(
                    config = config,
                    isSettingsLocked = isSettingsLocked,
                    minutesUntilUnlock = minutesUntilUnlock,
                    onUpdateTriggerWindow = { start, end ->
                        if (isSettingsLocked) return@RulesScreen
                        scope.launch { repository.updateTriggerWindow(start, end) }
                    },
                    onUpdateLockWindow = { start, end ->
                        if (isSettingsLocked) return@RulesScreen
                        scope.launch { repository.updateLockWindow(start, end) }
                    },
                    onUpdateCooldownMinutes = { mins ->
                        if (isSettingsLocked) return@RulesScreen
                        scope.launch { repository.updateCooldownResetMinutes(mins) }
                    },
                    onUpdateMaxPopupCount = { count ->
                        if (isSettingsLocked) return@RulesScreen
                        scope.launch { repository.updateMaxPopupCount(count) }
                    }
                )
            }
        }
    }
}
