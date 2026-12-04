package com.sleepguard.overlay

import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import kotlin.random.Random

/**
 * 仿网页流氓广告风格弹窗构建器（纯原生 View，轻量不占内存，不抢焦点）。
 */
object AdPopupViewFactory {

    private val lateNightQuotes = listOf(
        "已经很晚了，明天起来你会后悔现在的决定。",
        "再刷一条？你 20 分钟前也是这么说的。",
        "放下手机息屏，这个弹窗就会立刻消失。",
        "熬夜赚不到任何东西，只会消耗明天的精力。",
        "你的头发、黑眼圈和明早的闹钟都在看着你。",
        "真正重要的事不会在凌晨娱乐软件里发生。"
    )

    private val fakeClickTaunts = listOf(
        "哈哈！那是假关闭按钮 😜 真正的藏在角落里~",
        "点错啦！越急着关，广告越多哦，不如直接息屏睡觉？",
        "又上当了！这是经典网页广告套路，去睡觉吧！",
        "假按钮 +1 弹窗！按电源键息屏即可瞬间清净。"
    )

    fun createMainPopup(
        context: Context,
        level: Int,
        dismissCount: Int,
        isPreviewMode: Boolean,
        onRealDismiss: () -> Unit,
        onFakeCloseTriggered: () -> Unit,
        onExitPreview: () -> Unit
    ): View {
        val handler = Handler(Looper.getMainLooper())
        val density = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val root = FrameLayout(context).apply {
            background = roundedBg(
                fillColor = Color.parseColor("#F2141829"),
                strokeColor = when (level) {
                    1 -> Color.parseColor("#FF64748B")
                    2 -> Color.parseColor("#FFF59E0B")
                    3 -> Color.parseColor("#FFF97316")
                    else -> Color.parseColor("#FFEF4444")
                },
                strokePx = dp(2),
                radiusPx = dp(18).toFloat()
            )
            setPadding(dp(18), dp(14), dp(18), dp(16))
        }

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        root.addView(content)

        // 顶部标签栏：仿广告标识 + 难度等级
        val topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val adBadge = TextView(context).apply {
            text = if (isPreviewMode) "广告 · 预览模式 · Lv.$level" else "广告 · 睡眠强制提醒 · Lv.$level"
            setTextColor(Color.parseColor("#FFE2E8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            background = roundedBg(Color.parseColor("#33FFFFFF"), Color.TRANSPARENT, 0, dp(6).toFloat())
            setPadding(dp(8), dp(3), dp(8), dp(3))
        }
        topBar.addView(adBadge)

        val spacer = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        }
        topBar.addView(spacer)

        val attemptBadge = TextView(context).apply {
            text = "已挣扎 ${dismissCount} 次"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        }
        topBar.addView(attemptBadge)
        content.addView(topBar)

        // 主标题
        val titleView = TextView(context).apply {
            text = when (level) {
                1 -> "🌙 该休息了，别再熬夜啦"
                2 -> "⚠️ 还不睡？启动防沉迷干扰"
                3 -> "🔥 深夜警报：关闭按钮开始逃跑"
                else -> "🛑 极度熬夜警告：请立即放下手机"
            }
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (level >= 4) 20f else 18f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(14), 0, dp(6))
        }
        content.addView(titleView)

        // 动态副标题（点假按钮或逃逸时会变化）
        val subtitleView = TextView(context).apply {
            text = lateNightQuotes.random()
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(0, 0, 0, dp(14))
        }
        content.addView(subtitleView)

        // 分级交互区域
        when (level) {
            1 -> buildLevel1Controls(context, content, handler, ::dp, onRealDismiss)
            2 -> buildLevel2Controls(
                context = context,
                root = root,
                content = content,
                subtitleView = subtitleView,
                dp = ::dp,
                onRealDismiss = onRealDismiss,
                onFakeClick = onFakeCloseTriggered
            )
            3 -> buildLevel3Controls(
                context = context,
                content = content,
                subtitleView = subtitleView,
                dp = ::dp,
                onRealDismiss = onRealDismiss
            )
            else -> {
                val useMath = (dismissCount % 2 == 1)
                if (useMath) {
                    buildLevel4MathControls(context, content, subtitleView, ::dp, onRealDismiss)
                } else {
                    buildLevel4HoldControls(context, content, subtitleView, handler, ::dp, onRealDismiss)
                }
            }
        }

        // 底部安全提示
        val footerHint = TextView(context).apply {
            text = "💡 息屏或切回桌面/聊天应用，弹窗将立即全部清除"
            setTextColor(Color.parseColor("#64748B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        }
        content.addView(footerHint)

        if (isPreviewMode) {
            val exitPreviewBtn = TextView(context).apply {
                text = "退出白天预览模式"
                setTextColor(Color.parseColor("#93C5FD"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(8), dp(12), dp(4))
                setOnClickListener { onExitPreview() }
            }
            content.addView(exitPreviewBtn)
        }

        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                handler.removeCallbacksAndMessages(null)
            }
        })

        return root
    }

    /**
     * Lv.2 点到假按钮后额外弹出的干扰小窗（可被息屏/切应用瞬间清空）
     */
    fun createDecoyMiniPopup(
        context: Context,
        onDismissSelf: (View) -> Unit
    ): View {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg(
                fillColor = Color.parseColor("#EB1E293B"),
                strokeColor = Color.parseColor("#FFF59E0B"),
                strokePx = dp(1),
                radiusPx = dp(12).toFloat()
            )
            setPadding(dp(12), dp(8), dp(10), dp(8))
        }

        val label = TextView(context).apply {
            text = listOf(
                "😴 快去睡觉！",
                "⏰ 已经凌晨啦！",
                "🛌 放下手机吧",
                "👀 还在点假按钮？"
            ).random()
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, 0, dp(10), 0)
        }
        card.addView(label)

        val tinyClose = TextView(context).apply {
            text = "×"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            background = roundedBg(Color.parseColor("#26FFFFFF"), Color.TRANSPARENT, 0, dp(9).toFloat())
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
            setOnClickListener { onDismissSelf(card) }
        }
        card.addView(tinyClose)

        return card
    }

    // Lv.1：3 秒倒计时 + 偏小的关闭按钮
    private fun buildLevel1Controls(
        context: Context,
        content: LinearLayout,
        handler: Handler,
        dp: (Int) -> Int,
        onRealDismiss: () -> Unit
    ) {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
        }

        var secondsLeft = 3
        val closeBtn = TextView(context).apply {
            text = "${secondsLeft}s 后可关闭"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            background = roundedBg(Color.parseColor("#22FFFFFF"), Color.parseColor("#4494A3B8"), dp(1), dp(8).toFloat())
            setPadding(dp(8), dp(4), dp(8), dp(4))
            isEnabled = false
            setOnClickListener { onRealDismiss() }
        }
        row.addView(closeBtn)
        content.addView(row)

        val tick = object : Runnable {
            override fun run() {
                secondsLeft--
                if (secondsLeft <= 0) {
                    closeBtn.text = "× 关闭"
                    closeBtn.setTextColor(Color.parseColor("#CBD5E1"))
                    closeBtn.isEnabled = true
                } else {
                    closeBtn.text = "${secondsLeft}s 后可关闭"
                    handler.postDelayed(this, 1000L)
                }
            }
        }
        handler.postDelayed(tick, 1000L)
    }

    // Lv.2：真假按钮混排，醒目的都是假的，角落浅灰色小字才是真的
    private fun buildLevel2Controls(
        context: Context,
        root: View,
        content: LinearLayout,
        subtitleView: TextView,
        dp: (Int) -> Int,
        onRealDismiss: () -> Unit,
        onFakeClick: () -> Unit
    ) {
        val fakeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        fun makeFakeButton(label: String): TextView = TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = roundedBg(Color.parseColor("#FFDC2626"), Color.TRANSPARENT, 0, dp(10).toFloat())
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
            setOnClickListener {
                shake(root)
                subtitleView.text = fakeClickTaunts.random()
                onFakeClick()
            }
        }

        fakeRow.addView(makeFakeButton("× 立即关闭"))
        fakeRow.addView(makeFakeButton("跳过提醒"))
        content.addView(fakeRow)

        // 真正可用的隐蔽小关闭按钮（随机放在左下或右下）
        val realRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = if (Random.nextBoolean()) Gravity.START else Gravity.END
            setPadding(0, dp(14), 0, 0)
        }
        val realTinyClose = TextView(context).apply {
            text = "真·跳过 ×"
            setTextColor(Color.parseColor("#64748B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            background = roundedBg(Color.parseColor("#18FFFFFF"), Color.parseColor("#3364748B"), dp(1), dp(6).toFloat())
            setPadding(dp(6), dp(3), dp(6), dp(3))
            setOnClickListener { onRealDismiss() }
        }
        realRow.addView(realTinyClose)
        content.addView(realRow)
    }

    // Lv.3：关闭按钮点击后在画布内随机瞬移 3 次且越来越小
    private fun buildLevel3Controls(
        context: Context,
        content: LinearLayout,
        subtitleView: TextView,
        dp: (Int) -> Int,
        onRealDismiss: () -> Unit
    ) {
        val arenaHeight = dp(130)
        val arena = FrameLayout(context).apply {
            background = roundedBg(Color.parseColor("#14FFFFFF"), Color.parseColor("#33F97316"), dp(1), dp(12).toFloat())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                arenaHeight
            )
        }

        var remainingJumps = 3
        val evadingBtn = TextView(context).apply {
            text = "× 关我 ($remainingJumps)"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            background = roundedBg(Color.parseColor("#FFEA580C"), Color.TRANSPARENT, 0, dp(14).toFloat())
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.START
            ).apply {
                leftMargin = dp(16)
                topMargin = dp(16)
            }
        }

        evadingBtn.setOnClickListener { btn ->
            if (remainingJumps <= 0) {
                onRealDismiss()
                return@setOnClickListener
            }
            remainingJumps--
            val maxX = (arena.width - btn.width - dp(12)).coerceAtLeast(dp(12))
            val maxY = (arena.height - btn.height - dp(12)).coerceAtLeast(dp(12))
            val lp = btn.layoutParams as FrameLayout.LayoutParams
            lp.leftMargin = Random.nextInt(dp(8), maxX + 1)
            lp.topMargin = Random.nextInt(dp(8), maxY + 1)
            btn.layoutParams = lp

            val nextSizeSp = (12f - (3 - remainingJumps) * 1.1f).coerceAtLeast(9f)
            (btn as TextView).setTextSize(TypedValue.COMPLEX_UNIT_SP, nextSizeSp)

            if (remainingJumps == 0) {
                btn.text = "× 最后一下"
                subtitleView.text = "追上了！再点一次就放过你（5 秒后还会回来哦）"
            } else {
                btn.text = "× 跑了 ($remainingJumps)"
                subtitleView.text = "差一点！再追点 $remainingJumps 次才能关，不如直接去睡？"
            }
        }

        arena.addView(evadingBtn)
        content.addView(arena)
    }

    // Lv.4 模式 A：长按 5 秒“我选择继续熬夜”，中途松手归零
    @SuppressLint("ClickableViewAccessibility")
    private fun buildLevel4HoldControls(
        context: Context,
        content: LinearLayout,
        subtitleView: TextView,
        handler: Handler,
        dp: (Int) -> Int,
        onRealDismiss: () -> Unit
    ) {
        subtitleView.text = "高强度防熬夜模式：必须连续按住下方按钮满 5 秒才能临时关闭，松手即重置！"

        val progressBar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(10)
            ).apply {
                bottomMargin = dp(12)
            }
        }
        content.addView(progressBar)

        val holdBtn = TextView(context).apply {
            text = "长按 5 秒：我承认我在伤身体并继续熬夜"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = roundedBg(Color.parseColor("#FFDC2626"), Color.parseColor("#FFFCA5A5"), dp(1), dp(12).toFloat())
            setPadding(dp(14), dp(16), dp(14), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        var isHolding = false
        var elapsedMs = 0L
        val targetMs = 5_000L
        val stepMs = 50L

        val holdTicker = object : Runnable {
            override fun run() {
                if (!isHolding) return
                elapsedMs += stepMs
                val pct = ((elapsedMs * 100) / targetMs).toInt().coerceIn(0, 100)
                progressBar.progress = pct
                val remainSec = ((targetMs - elapsedMs).coerceAtLeast(0L) + 999L) / 1000L
                holdBtn.text = "请不要松手... 还需 ${remainSec} 秒 ($pct%)"
                if (elapsedMs >= targetMs) {
                    isHolding = false
                    onRealDismiss()
                } else {
                    handler.postDelayed(this, stepMs)
                }
            }
        }

        holdBtn.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    isHolding = true
                    elapsedMs = 0L
                    progressBar.progress = 0
                    handler.removeCallbacks(holdTicker)
                    handler.post(holdTicker)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isHolding) {
                        isHolding = false
                        elapsedMs = 0L
                        progressBar.progress = 0
                        handler.removeCallbacks(holdTicker)
                        holdBtn.text = "松手归零！请重新长按满 5 秒"
                    }
                    true
                }
                else -> false
            }
        }

        content.addView(holdBtn)
    }

    // Lv.4 模式 B：内置数字键盘的两位数加法验证（无需系统软键盘，零焦点冲突）
    private fun buildLevel4MathControls(
        context: Context,
        content: LinearLayout,
        subtitleView: TextView,
        dp: (Int) -> Int,
        onRealDismiss: () -> Unit
    ) {
        val a = Random.nextInt(23, 89)
        val b = Random.nextInt(17, 79)
        val expected = a + b
        var input = ""

        subtitleView.text = "清醒度验证：算出结果才能临时关闭（或者现在就息屏睡觉）"

        val equationView = TextView(context).apply {
            text = "$a + $b = ?"
            setTextColor(Color.parseColor("#FFFDE047"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(10))
        }
        content.addView(equationView)

        val grid = GridLayout(context).apply {
            columnCount = 3
            rowCount = 4
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        fun updateDisplay(errorMsg: String? = null) {
            equationView.text = if (errorMsg != null) {
                "$a + $b = ?  ($errorMsg)"
            } else {
                "$a + $b = ${input.ifEmpty { "?" }}"
            }
        }

        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "确认")
        for (key in keys) {
            val btn = TextView(context).apply {
                text = key
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                val fill = when (key) {
                    "确认" -> Color.parseColor("#FF2563EB")
                    "⌫" -> Color.parseColor("#FF475569")
                    else -> Color.parseColor("#26FFFFFF")
                }
                background = roundedBg(fill, Color.TRANSPARENT, 0, dp(8).toFloat())
                setPadding(0, dp(10), 0, dp(10))
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = ViewGroup.LayoutParams.WRAP_CONTENT
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
                setOnClickListener {
                    when (key) {
                        "⌫" -> {
                            if (input.isNotEmpty()) input = input.dropLast(1)
                            updateDisplay()
                        }
                        "确认" -> {
                            if (input.toIntOrNull() == expected) {
                                onRealDismiss()
                            } else {
                                input = ""
                                updateDisplay("算错了，清醒一点")
                                shake(equationView)
                            }
                        }
                        else -> {
                            if (input.length < 4) {
                                input += key
                                updateDisplay()
                            }
                        }
                    }
                }
            }
            grid.addView(btn)
        }
        content.addView(grid)
    }

    private fun shake(target: View) {
        ObjectAnimator.ofFloat(target, "translationX", 0f, -18f, 18f, -12f, 12f, -6f, 6f, 0f).apply {
            duration = 320L
            start()
        }
    }

    private fun roundedBg(
        fillColor: Int,
        strokeColor: Int,
        strokePx: Int,
        radiusPx: Float
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(fillColor)
        if (strokePx > 0) setStroke(strokePx, strokeColor)
        cornerRadius = radiusPx
    }
}
