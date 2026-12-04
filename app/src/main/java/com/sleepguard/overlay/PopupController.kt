package com.sleepguard.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.sleepguard.util.PermissionUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * 统一管理全屏拦截遮罩 + 分裂干扰小窗的生命周期、数量上限与瞬间清除。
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

        lateinit var viewRef: View
        viewRef = AdPopupViewFactory.createMainPopup(
            context = context,
            level = level,
            dismissCount = dismissCount,
            isPreviewMode = isPreviewMode,
            onRealDismiss = {
                // 真实通过本轮关卡通关时，移除主拦截层（若此前分裂出小窗也保留压迫感或一并交给用户清理）
                clearAllInternal()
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

        // 全屏拦截遮罩（吃掉底层点击，无法边看视频边忽略弹窗；仍保留系统手势与电源键）
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        val added = runCatching {
            windowManager.addView(viewRef, params)
            true
        }.getOrDefault(false)

        if (added) {
            activeViews.add(viewRef)
            mainPopupView = viewRef

            // Lv.2 及以上自动叠加伴随干扰广告小窗，拉满视觉压迫感
            val autoDecoys = when (level) {
                2 -> 2
                3 -> 2
                4 -> 3
                else -> 0
            }
            repeat(autoDecoys) {
                spawnDecoyPopupInternal(maxPopupCount)
            }
        }
    }

    private fun spawnDecoyPopupInternal(maxPopupCount: Int) {
        if (!PermissionUtil.hasOverlayPermission(context)) return
        if (activeViews.size >= maxPopupCount) return

        val dm = context.resources.displayMetrics
        val view = AdPopupViewFactory.createDecoyMiniPopup(context) { self ->
            removeViewSafely(self)
        }

        // 优先放在屏幕上下边缘区域，避免挡住主弹窗里的数字键盘，但牢牢占满视野
        val putOnTop = Random.nextBoolean()
        val yPos = if (putOnTop) {
            Random.nextInt((dm.heightPixels * 0.06f).toInt(), (dm.heightPixels * 0.16f).toInt())
        } else {
            Random.nextInt((dm.heightPixels * 0.80f).toInt(), (dm.heightPixels * 0.90f).toInt())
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
            x = Random.nextInt((dm.widthPixels * 0.05f).toInt(), (dm.widthPixels * 0.42f).toInt())
            y = yPos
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
        Handler(Looper.getMainLooper()).post {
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
