package com.sleepguard.monitor

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.sleepguard.MainActivity
import com.sleepguard.data.ConfigRepository
import com.sleepguard.data.GuardConfig
import com.sleepguard.overlay.EscalationManager
import com.sleepguard.overlay.PopupController
import com.sleepguard.util.TimeWindowUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GuardForegroundService : Service() {

    companion object {
        const val ACTION_START = "com.sleepguard.action.START"
        const val ACTION_STOP = "com.sleepguard.action.STOP"
        const val ACTION_PREVIEW_START = "com.sleepguard.action.PREVIEW_START"
        const val ACTION_PREVIEW_STOP = "com.sleepguard.action.PREVIEW_STOP"

        private const val CHANNEL_ID = "sleep_guard_channel"
        private const val NOTIFICATION_ID = 1001

        fun startService(context: Context) {
            val intent = Intent(context, GuardForegroundService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, GuardForegroundService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }

        fun startPreview(context: Context) {
            val intent = Intent(context, GuardForegroundService::class.java).setAction(ACTION_PREVIEW_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopPreview(context: Context) {
            val intent = Intent(context, GuardForegroundService::class.java).setAction(ACTION_PREVIEW_STOP)
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var configRepository: ConfigRepository
    private lateinit var appDetector: ForegroundAppDetector
    private lateinit var callChecker: CallStateChecker
    private lateinit var popupController: PopupController
    private val escalationManager = EscalationManager()

    @Volatile
    private var currentConfig: GuardConfig = GuardConfig()

    @Volatile
    private var isScreenUnlocked: Boolean = true

    @Volatile
    private var isPreviewMode: Boolean = false

    private var monitorJob: Job? = null
    private var receiverRegistered = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val now = System.currentTimeMillis()
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenUnlocked = false
                    appDetector.clearState()
                    escalationManager.onScreenOff(now)
                    serviceScope.launch {
                        popupController.clearAll()
                        publishSnapshot(
                            isInTriggerWindow = false,
                            isInCall = false,
                            currentPkg = null,
                            isTargetActive = false
                        )
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    isScreenUnlocked = true
                    escalationManager.onScreenUnlocked(now, currentConfig.cooldownResetMinutes)
                    appDetector.resetAndSync(now)
                }
                Intent.ACTION_SCREEN_ON -> {
                    // 仅当设备无锁屏密码时，亮屏即已解锁
                    if (checkScreenUnlockedNow()) {
                        isScreenUnlocked = true
                        escalationManager.onScreenUnlocked(now, currentConfig.cooldownResetMinutes)
                        appDetector.resetAndSync(now)
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        configRepository = ConfigRepository(applicationContext)
        appDetector = ForegroundAppDetector(applicationContext)
        callChecker = CallStateChecker(applicationContext)
        popupController = PopupController(applicationContext)
        isScreenUnlocked = checkScreenUnlockedNow()

        createNotificationChannel()
        registerScreenReceiver()

        serviceScope.launch {
            configRepository.configFlow.collect { cfg ->
                currentConfig = cfg
                updateNotification()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat()

        when (intent?.action) {
            ACTION_STOP -> {
                isPreviewMode = false
                serviceScope.launch {
                    popupController.clearAll()
                    escalationManager.resetAll()
                    GuardRuntimeState.resetStopped()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_PREVIEW_START -> {
                isPreviewMode = true
                escalationManager.resetAll()
                updateNotification()
                ensureMonitorLoopRunning()
            }
            ACTION_PREVIEW_STOP -> {
                isPreviewMode = false
                escalationManager.resetAll()
                serviceScope.launch {
                    popupController.clearAll()
                    if (!currentConfig.isEnabled) {
                        GuardRuntimeState.resetStopped()
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        updateNotification()
                    }
                }
            }
            else -> {
                appDetector.resetAndSync()
                updateNotification()
                ensureMonitorLoopRunning()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        if (receiverRegistered) {
            runCatching { unregisterReceiver(screenReceiver) }
            receiverRegistered = false
        }
        popupController.clearAllAsync()
        GuardRuntimeState.resetStopped()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureMonitorLoopRunning() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            while (isActive) {
                val cfg = currentConfig
                val nowMs = System.currentTimeMillis()

                // 1. 息屏/锁屏状态：完全暂停轮询并确保零弹窗
                if (!isScreenUnlocked) {
                    if (popupController.activeCount > 0) popupController.clearAll()
                    publishSnapshot(false, false, null, false)
                    delay(2_000L)
                    continue
                }

                // 2. 白天预览模式：直接体验 Lv.1 → Lv.4 递增弹窗
                if (isPreviewMode) {
                    val inCall = callChecker.isInCallOrVoiceCommunication()
                    if (inCall) {
                        popupController.clearAll()
                    } else if (!popupController.hasMainPopup && escalationManager.canShowPopup(nowMs)) {
                        popupController.showMainPopup(
                            level = escalationManager.currentLevel,
                            dismissCount = escalationManager.dismissCount,
                            maxPopupCount = cfg.maxPopupCount,
                            isPreviewMode = true,
                            onRealDismiss = {
                                escalationManager.onPopupDismissed(
                                    nowMs = System.currentTimeMillis(),
                                    previewMode = true
                                )
                            },
                            onExitPreview = {
                                stopPreview(applicationContext)
                            }
                        )
                    }
                    publishSnapshot(true, inCall, "preview", !inCall)
                    delay(800L)
                    continue
                }

                // 3. 常规守护模式：检查是否在生效时间段内
                val nowMinute = TimeWindowUtil.currentMinuteOfDay()
                val inTriggerWindow = TimeWindowUtil.isInTimeWindow(
                    nowMinute,
                    cfg.triggerStartMinute,
                    cfg.triggerEndMinute
                )

                if (!cfg.isEnabled || !inTriggerWindow) {
                    if (popupController.activeCount > 0) popupController.clearAll()
                    publishSnapshot(inTriggerWindow, false, null, false)
                    // 非弹窗时段低频休眠，极大降低白天电量消耗
                    delay(15_000L)
                    continue
                }

                // 4. 生效时段内：检查通话避让 & 前台应用
                val inCall = callChecker.isInCallOrVoiceCommunication()
                val foregroundPkg = appDetector.pollCurrentForeground(nowMs)
                val isTargetActive = !inCall &&
                    foregroundPkg != null &&
                    cfg.targetPackages.contains(foregroundPkg)

                if (isTargetActive) {
                    if (!popupController.hasMainPopup && escalationManager.canShowPopup(nowMs)) {
                        popupController.showMainPopup(
                            level = escalationManager.currentLevel,
                            dismissCount = escalationManager.dismissCount,
                            maxPopupCount = cfg.maxPopupCount,
                            isPreviewMode = false,
                            onRealDismiss = {
                                escalationManager.onPopupDismissed(
                                    nowMs = System.currentTimeMillis(),
                                    previewMode = false
                                )
                            },
                            onExitPreview = {}
                        )
                    }
                } else {
                    // 切回桌面、微信、电话或其他非监控软件 → 立刻清空弹窗
                    if (popupController.activeCount > 0) {
                        popupController.clearAll()
                    }
                }

                publishSnapshot(
                    isInTriggerWindow = true,
                    isInCall = inCall,
                    currentPkg = foregroundPkg,
                    isTargetActive = isTargetActive
                )
                delay(1_500L)
            }
        }
    }

    private fun publishSnapshot(
        isInTriggerWindow: Boolean,
        isInCall: Boolean,
        currentPkg: String?,
        isTargetActive: Boolean
    ) {
        GuardRuntimeState.update {
            it.copy(
                isServiceRunning = true,
                isPreviewMode = isPreviewMode,
                isScreenUnlocked = isScreenUnlocked,
                isInTriggerWindow = isInTriggerWindow,
                isInCall = isInCall,
                currentForegroundPackage = currentPkg,
                isTargetAppActive = isTargetActive,
                activePopupCount = popupController.activeCount,
                currentLevel = escalationManager.currentLevel,
                dismissCount = escalationManager.dismissCount
            )
        }
    }

    private fun checkScreenUnlockedNow(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val interactive = pm?.isInteractive ?: true
        val locked = km?.isKeyguardLocked ?: false
        return interactive && !locked
    }

    private fun registerScreenReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "睡眠守护运行状态",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "保持夜间前台应用监测稳定运行"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val startStr = TimeWindowUtil.formatMinuteOfDay(currentConfig.triggerStartMinute)
        val endStr = TimeWindowUtil.formatMinuteOfDay(currentConfig.triggerEndMinute)
        val contentText = if (isPreviewMode) {
            "白天预览模式运行中 · 点此返回停止"
        } else {
            "监控 ${currentConfig.targetPackages.size} 个应用 · 生效时段 $startStr - $endStr"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("SleepGuard 睡眠守护中")
            .setContentText(contentText)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (isPreviewMode) {
            val stopPreviewPending = PendingIntent.getService(
                this,
                1,
                Intent(this, GuardForegroundService::class.java).setAction(ACTION_PREVIEW_STOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(0, "停止预览", stopPreviewPending)
        }

        return builder.build()
    }
}
