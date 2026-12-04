package com.sleepguard.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.sleepguard.util.PermissionUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * 统一管理 WindowManager 悬浮弹窗的添加、数量上限控制与安全清除。
 * 所有 UI 操作均切回主线程执行，保证息屏/切换应用时可毫秒级彻底清空。
 */
class PopupController(private val context: Context) {

    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private val activeViews = mutableListOf<View>()
    private var mainPopupView: View? = null

    val activeCount: Int
        get() = activeViews.size

    val hasMainPopup: Boolean
        get() = mainPopupView != null

    suspend fun showMainPopup(
        level: Int,
        dismissCount: Int,
        maxPopupCount: Int,
        isPreviewMode: Boolean,
        onRealDismiss: () -> Unit,
        onExitPreview: () -> Unit
    ) = withContext(Dispatchers.Main.immediate) {
        if (!PermissionUtil.hasOverlayPermission(context)) return@withContext
        if (mainPopupView != null) return@withContext
        if (activeViews.size >= maxPopupCount) return@withContext

        val dm = context.resources.displayMetrics
        val widthRatio = if (level >= 4) 0.88f else 0.82f
        val popupWidth = (dm.widthPixels * widthRatio).toInt()

        lateinit var viewRef: View
        viewRef = AdPopupViewFactory.createMainPopup(
            context = context,
            level = level,
            dismissCount = dismissCount,
            isPreviewMode = isPreviewMode,
            onRealDismiss = {
                removeViewSafely(viewRef)
                if (mainPopupView === viewRef) mainPopupView = null
                onRealDismiss()
            },
            onFakeCloseTriggered = {
                spawnDecoyPopupInternal(maxPopupCount)
            },
            onExitPreview = {
                clearAllInternal()
                onExitPreview()
            }
        )

        val params = WindowManager.LayoutParams(
            popupWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            // Lv.2~Lv.3 略微随机偏移位置，模拟流氓弹窗乱飘感
            if (level in 2..3) {
                x = Random.nextInt(-dm.widthPixels / 14, dm.widthPixels / 14 + 1)
                y = Random.nextInt(-dm.heightPixels / 8, dm.heightPixels / 8 + 1)
            }
        }

        val added = runCatching {
            windowManager.addView(viewRef, params)
            true
        }.getOrDefault(false)

        if (added) {
            activeViews.add(viewRef)
            mainPopupView = viewRef
        }
    }

    private fun spawnDecoyPopupInternal(maxPopupCount: Int) {
        if (!PermissionUtil.hasOverlayPermission(context)) return
        if (activeViews.size >= maxPopupCount) return

        val dm = context.resources.displayMetrics
        val view = AdPopupViewFactory.createDecoyMiniPopup(context) { self ->
            removeViewSafely(self)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = Random.nextInt((dm.widthPixels * 0.08f).toInt(), (dm.widthPixels * 0.55f).toInt())
            y = Random.nextInt((dm.heightPixels * 0.12f).toInt(), (dm.heightPixels * 0.78f).toInt())
        }

        val added = runCatching {
            windowManager.addView(view, params)
            true
        }.getOrDefault(false)

        if (added) {
            activeViews.add(view)
        }
    }

    suspend fun clearAll() = withContext(Dispatchers.Main.immediate) {
        clearAllInternal()
    }

    fun clearAllAsync() {
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            clearAllInternal()
        }
    }

    private fun clearAllInternal() {
        val snapshot = activeViews.toList()
        activeViews.clear()
        mainPopupView = null
        for (v in snapshot) {
            runCatching { windowManager.removeViewImmediate(v) }
        }
    }

    private fun removeViewSafely(view: View) {
        activeViews.remove(view)
        runCatching { windowManager.removeViewImmediate(view) }
    }
}
