package com.sleepguard.overlay

import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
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
 * 强力“仿网页流氓广告”全屏拦截弹窗构建器：
 * - 外层全屏深色半透明遮罩（MATCH_PARENT）吃掉所有底层点击，无法绕过弹窗继续刷视频；
 * - 仍保持 FLAG_NOT_FOCUSABLE，系统 Home 手势、息屏电源键与来电接听不受任何阻碍；
 * - Lv.1 → Lv.4 递增阻力：假按钮分裂 + 极小角落倒计时 + 5 次瞬移逃跑 + 连续算术 + 算术解锁并长按 10 秒。
 */
object AdPopupViewFactory {

    private val lateNightQuotes = listOf(
        "已经深夜了，再刷下去明天一整天都会头昏脑胀。",
        "“再看最后一条”——你半小时前也是这么骗自己的。",
        "别跟弹窗较劲了，按一下电源键息屏，所有弹窗瞬间消失。",
        "深夜的多巴胺都是高利贷，明天早上加倍连本带利还。",
        "你的头发、眼睛和明天的状态都在求你现在睡觉。"
    )

    private val fakeClickTaunts = listOf(
        "上当啦！那是假关闭按钮 😜 已额外投放 1 条干扰广告！",
        "点错咯！经典网页广告套路——真按钮小到你得仔细找！",
        "越急着关，广告越多！不如直接息屏睡觉？",
        "哈哈又点假 × 了！+1 牛皮癣弹窗，息屏即可一键解脱。"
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

        // 全屏深色遮罩：等级越高越不透明，彻底遮挡娱乐界面且拦截所有点击
        val backdropColor = when (level) {
            1 -> Color.parseColor("#CC070A14") // 80%
            2 -> Color.parseColor("#DB070A14") // 86%
            3 -> Color.parseColor("#EB060810") // 92%
            else -> Color.parseColor("#F504050B") // 96% 近乎全黑
        }

        val backdrop = FrameLayout(context).apply {
            setBackgroundColor(backdropColor)
            isClickable = true
            isFocusable = false
        }

        val card = FrameLayout(context).apply {
            background = roundedBg(
                fillColor = Color.parseColor("#FA13182B"),
                strokeColor = when (level) {
                    1 -> Color.parseColor("#FFF59E0B")
                    2 -> Color.parseColor("#FFF97316")
                    3 -> Color.parseColor("#FFEF4444")
                    else -> Color.parseColor("#FFDC2626")
                },
                strokePx = dp(2),
                radiusPx = dp(18).toFloat()
            )
            setPadding(dp(18), dp(16), dp(18), dp(16))
            layoutParams = FrameLayout.LayoutParams(
                (context.resources.displayMetrics.widthPixels * if (level >= 4) 0.90f else 0.86f).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
            isClickable = true
        }

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        card.addView(content)
        backdrop.addView(card)

        // 顶部广告标识栏 + 极逼真的右上角假 × 按钮（Lv.1 & Lv.2）
        val topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val adBadge = TextView(context).apply {
            text = if (isPreviewMode) "广告 · 预览模式 · Lv.$level" else "广告 · 强制休息拦截 · Lv.$level"
            setTextColor(Color.parseColor("#FFFDE68A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            background = roundedBg(Color.parseColor("#33F59E0B"), Color.TRANSPARENT, 0, dp(6).toFloat())
            setPadding(dp(8), dp(3), dp(8), dp(3))
        }
        topBar.addView(adBadge)

        topBar.addView(View(context).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })

        val attemptBadge = TextView(context).apply {
            text = "已强行关闭 $dismissCount 次"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(0, 0, dp(8), 0)
        }
        topBar.addView(attemptBadge)

        // 主标题 & 副标题先声明，方便假按钮回调修改文案
        val titleView = TextView(context).apply {
            text = when (level) {
                1 -> "🌙 凌晨已到！强制休息拦截"
                2 -> "⚠️ 警告：你还在熬夜！升级干扰"
                3 -> "🔥 深度熬夜警报：必须通过清醒测试"
                else -> "🛑 终极劝退：请立刻放下手机睡觉"
            }
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (level >= 4) 20f else 18f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(12), 0, dp(6))
        }

        val subtitleView = TextView(context).apply {
            text = lateNightQuotes.random()
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(0, 0, 0, dp(14))
        }

        // 点击遮罩空白处想绕过弹窗时：抖动卡片 + 震动 + 提醒
        backdrop.setOnClickListener {
            vibrateShort(context, 45L)
            shake(card)
            subtitleView.text = "别想绕过弹窗继续刷手机！按电源键息屏或切回桌面即可立刻消除。"
        }

        // 右上角经典逼真假 × 按钮（点它反而震动 + 嘲讽 + 分裂小窗）
        if (level <= 2) {
            val fakeCornerX = TextView(context).apply {
                text = "×"
                setTextColor(Color.parseColor("#E2E8F0"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                gravity = Gravity.CENTER
                background = roundedBg(Color.parseColor("#33FFFFFF"), Color.parseColor("#55FFFFFF"), dp(1), dp(14).toFloat())
                layoutParams = LinearLayout.LayoutParams(dp(26), dp(26))
                setOnClickListener {
                    vibrateShort(context, 80L)
                    shake(card)
                    subtitleView.text = fakeClickTaunts.random()
                    onFakeCloseTriggered()
                }
            }
            topBar.addView(fakeCornerX)
        }

        content.addView(topBar)
        content.addView(titleView)
        content.addView(subtitleView)

        when (level) {
            1 -> buildLevel1Controls(
                context = context,
                card = card,
                content = content,
                subtitleView = subtitleView,
                handler = handler,
                dp = ::dp,
                onRealDismiss = onRealDismiss,
                onFakeClick = {
                    vibrateShort(context, 80L)
                    onFakeCloseTriggered()
                }
            )
            2 -> buildLevel2EvadeControls(
                context = context,
                card = card,
                content = content,
                subtitleView = subtitleView,
                dp = ::dp,
                onRealDismiss = onRealDismiss,
                onFakeClick = {
                    vibrateShort(context, 80L)
                    onFakeCloseTriggered()
                }
            )
            3 -> buildLevel3MultiMathControls(
                context = context,
                card = card,
                content = content,
                subtitleView = subtitleView,
                requiredStreak = 2,
                dp = ::dp,
                onRealDismiss = onRealDismiss
            )
            else -> buildLevel4UltimateControls(
                context = context,
                card = card,
                content = content,
                subtitleView = subtitleView,
                handler = handler,
                dp = ::dp,
                onRealDismiss = onRealDismiss
            )
        }

        val footerHint = TextView(context).apply {
            text = "🛡️ 安全保障：按电源键息屏、回桌面或接听电话/微信聊天，弹窗将瞬间全清"
            setTextColor(Color.parseColor("#64748B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        }
        content.addView(footerHint)

        if (isPreviewMode) {
            val exitPreviewBtn = TextView(context).apply {
                text = "[ 退出白天预览模式 ]"
                setTextColor(Color.parseColor("#93C5FD"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(8), dp(12), dp(2))
                setOnClickListener { onExitPreview() }
            }
            content.addView(exitPreviewBtn)
        }

        backdrop.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                vibrateShort(context, if (level >= 3) 90L else 50L)
            }
            override fun onViewDetachedFromWindow(v: View) {
                handler.removeCallbacksAndMessages(null)
            }
        })

        return backdrop
    }

    /**
     * 点假按钮或 Lv.2+ 自动投放的牛皮癣小广告窗（不挡死系统手势，但极其烦人，息屏秒清）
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
                fillColor = Color.parseColor("#F51E1B4B"),
                strokeColor = Color.parseColor("#FFF59E0B"),
                strokePx = dp(2),
                radiusPx = dp(12).toFloat()
            )
            setPadding(dp(12), dp(10), dp(10), dp(10))
        }

        val label = TextView(context).apply {
            text = listOf(
                "😴 别刷了，立刻睡觉！",
                "⏰ 已经凌晨了还在玩手机？",
                "🛌 息屏即可清除全部广告",
                "👀 假关闭触发：广告 +1",
                "🚫 停止报复性熬夜！"
            ).random()
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, dp(10), 0)
        }
        card.addView(label)

        // 小窗的关闭按钮也做成超小热区
        val tinyClose = TextView(context).apply {
            text = "×"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            gravity = Gravity.CENTER
            background = roundedBg(Color.parseColor("#26FFFFFF"), Color.TRANSPARENT, 0, dp(8).toFloat())
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
            setOnClickListener { onDismissSelf(card) }
        }
        card.addView(tinyClose)

        return card
    }

    // Lv.1：醒目假大按钮 + 右上角假 × + 角落超小浅灰 5 秒倒计时真关闭按钮
    private fun buildLevel1Controls(
        context: Context,
        card: View,
        content: LinearLayout,
        subtitleView: TextView,
        handler: Handler,
        dp: (Int) -> Int,
        onRealDismiss: () -> Unit,
        onFakeClick: () -> Unit
    ) {
        val fakeBigBtn = TextView(context).apply {
            text = "× 立即关闭提醒，继续玩手机"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = roundedBg(Color.parseColor("#FFDC2626"), Color.TRANSPARENT, 0, dp(10).toFloat())
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener {
                shake(card)
                subtitleView.text = fakeClickTaunts.random()
                onFakeClick()
            }
        }
        content.addView(fakeBigBtn)

        // 真正可用的极小浅灰按钮（随机放左下或右下 + 5 秒倒计时）
        val realRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = if (Random.nextBoolean()) Gravity.START else Gravity.END
            setPadding(0, dp(14), 0, 0)
        }

        var secondsLeft = 5
        val realTinyBtn = TextView(context).apply {
            text = "${secondsLeft}s"
            setTextColor(Color.parseColor("#475569"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            background = roundedBg(Color.parseColor("#12FFFFFF"), Color.parseColor("#2264748B"), dp(1), dp(4).toFloat())
            setPadding(dp(6), dp(2), dp(6), dp(2))
            isEnabled = false
            setOnClickListener { onRealDismiss() }
        }
        realRow.addView(realTinyBtn)
        content.addView(realRow)

        val tick = object : Runnable {
            override fun run() {
                secondsLeft--
                if (secondsLeft <= 0) {
                    realTinyBtn.text = "跳过 ×"
                    realTinyBtn.setTextColor(Color.parseColor("#64748B"))
                    realTinyBtn.isEnabled = true
                } else {
                    realTinyBtn.text = "${secondsLeft}s"
                    handler.postDelayed(this, 1000L)
                }
            }
        }
        handler.postDelayed(tick, 1000L)
    }

    // Lv.2：假按钮陷阱 + 真实关闭按钮在画布内瞬移逃跑 5 次且越变越小
    private fun buildLevel2EvadeControls(
        context: Context,
        card: View,
        content: LinearLayout,
        subtitleView: TextView,
        dp: (Int) -> Int,
        onRealDismiss: () -> Unit,
        onFakeClick: () -> Unit
    ) {
        val fakeBanner = TextView(context).apply {
            text = "点此直接跳过本次休息提醒"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = roundedBg(Color.parseColor("#FFB91C1C"), Color.TRANSPARENT, 0, dp(8).toFloat())
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
            setOnClickListener {
                shake(card)
                subtitleView.text = fakeClickTaunts.random()
                onFakeClick()
            }
        }
        content.addView(fakeBanner)

        val arena = FrameLayout(context).apply {
            background = roundedBg(Color.parseColor("#18FFFFFF"), Color.parseColor("#44F97316"), dp(1), dp(12).toFloat())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(155)
            )
            // 点歪了（点到空白区域）也触发轻微惩罚提示
            setOnClickListener {
                vibrateShort(context, 40L)
                subtitleView.text = "没点中！按钮太小了？那就别点了，赶紧息屏睡觉吧！"
            }
        }

        var remainingJumps = 5
        val evadingBtn = TextView(context).apply {
            text = "× 追我 ($remainingJumps)"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            gravity = Gravity.CENTER
            background = roundedBg(Color.parseColor("#FFEA580C"), Color.TRANSPARENT, 0, dp(12).toFloat())
            setPadding(dp(8), dp(5), dp(8), dp(5))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.START
            ).apply {
                leftMargin = dp(18)
                topMargin = dp(18)
            }
        }

        evadingBtn.setOnClickListener { btn ->
            if (remainingJumps <= 0) {
                onRealDismiss()
                return@setOnClickListener
            }
            vibrateShort(context, 35L)
            remainingJumps--
            val maxX = (arena.width - btn.width - dp(10)).coerceAtLeast(dp(10))
            val maxY = (arena.height - btn.height - dp(10)).coerceAtLeast(dp(10))
            val lp = btn.layoutParams as FrameLayout.LayoutParams
            lp.leftMargin = Random.nextInt(dp(6), maxX + 1)
            lp.topMargin = Random.nextInt(dp(6), maxY + 1)
            btn.layoutParams = lp

            val shrinkSp = (11.5f - (5 - remainingJumps) * 0.7f).coerceAtLeast(8.5f)
            (btn as TextView).setTextSize(TypedValue.COMPLEX_UNIT_SP, shrinkSp)
            val padH = (8 - (5 - remainingJumps)).coerceAtLeast(4)
            val padV = (5 - (5 - remainingJumps) / 2).coerceAtLeast(2)
            btn.setPadding(dp(padH), dp(padV), dp(padH), dp(padV))

            if (remainingJumps == 0) {
                btn.text = "× 最后一下"
                subtitleView.text = "追到了！再点一下就能临时关闭（3 秒后马上回来！）"
            } else {
                btn.text = "× 跑了 ($remainingJumps)"
                subtitleView.text = "按钮缩水逃跑！还差 $remainingJumps 次，真的不睡吗？"
            }
        }

        arena.addView(evadingBtn)
        content.addView(arena)
    }

    // Lv.3：连续答对 N 道两位数加减题，错 1 次立刻清零重来
    private fun buildLevel3MultiMathControls(
        context: Context,
        card: View,
        content: LinearLayout,
        subtitleView: TextView,
        requiredStreak: Int,
        dp: (Int) -> Int,
        onRealDismiss: () -> Unit
    ) {
        var solved = 0
        var a = 0
        var b = 0
        var isAdd = true
        var expected = 0
        var input = ""

        val progressView = TextView(context).apply {
            setTextColor(Color.parseColor("#FFFCA5A5"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
        }
        val equationView = TextView(context).apply {
            setTextColor(Color.parseColor("#FFFDE047"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(10))
        }

        fun generateQuestion() {
            isAdd = Random.nextBoolean()
            if (isAdd) {
                a = Random.nextInt(27, 94)
                b = Random.nextInt(19, 88)
                expected = a + b
            } else {
                a = Random.nextInt(55, 99)
                b = Random.nextInt(17, a - 12)
                expected = a - b
            }
            input = ""
        }

        fun refreshUI(errMsg: String? = null) {
            val op = if (isAdd) "+" else "-"
            progressView.text = "连续答对进度：$solved / $requiredStreak（答错 1 题清零重来）"
            equationView.text = if (errMsg != null) {
                "$a $op $b = ?  [$errMsg]"
            } else {
                "$a $op $b = ${input.ifEmpty { "?" }}"
            }
        }

        subtitleView.text = "清醒度核验：连续算对 $requiredStreak 道题才给临时关闭 2.5 秒！"
        generateQuestion()
        refreshUI()
        content.addView(progressView)
        content.addView(equationView)

        content.addView(
            buildNumericKeypad(context, dp) { key ->
                when (key) {
                    "⌫" -> {
                        if (input.isNotEmpty()) input = input.dropLast(1)
                        refreshUI()
                    }
                    "确认" -> {
                        if (input.toIntOrNull() == expected) {
                            solved++
                            if (solved >= requiredStreak) {
                                onRealDismiss()
                            } else {
                                vibrateShort(context, 40L)
                                generateQuestion()
                                refreshUI()
                            }
                        } else {
                            solved = 0
                            vibrateShort(context, 120L)
                            shake(card)
                            generateQuestion()
                            refreshUI("错了! 已清零")
                        }
                    }
                    else -> {
                        if (input.length < 4) {
                            input += key
                            refreshUI()
                        }
                    }
                }
            }
        )
    }

    // Lv.4 终极劝退：第 1 关算术解锁 + 第 2 关连续按住 10 秒清醒宣誓（松手即归零）
    @SuppressLint("ClickableViewAccessibility")
    private fun buildLevel4UltimateControls(
        context: Context,
        card: View,
        content: LinearLayout,
        subtitleView: TextView,
        handler: Handler,
        dp: (Int) -> Int,
        onRealDismiss: () -> Unit
    ) {
        subtitleView.text = "终极劝退（两道关卡）：先算对题目解锁按钮，再连续按住 10 秒才放行 2 秒！"

        val stageContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        content.addView(stageContainer)

        fun showStage2Hold() {
            stageContainer.removeAllViews()
            subtitleView.text = "第 2 关 / 共 2 关：请连续按住下方按钮满 10 秒不松手，松手进度直接清零！"

            val progressBar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = 0
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(12)
                ).apply { bottomMargin = dp(12) }
            }
            stageContainer.addView(progressBar)

            val holdBtn = TextView(context).apply {
                text = "死磕长按 10 秒：我承认熬夜毁身体但我偏要玩"
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                background = roundedBg(Color.parseColor("#FFDC2626"), Color.parseColor("#FFFCA5A5"), dp(1), dp(12).toFloat())
                setPadding(dp(14), dp(18), dp(14), dp(18))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }

            var isHolding = false
            var elapsedMs = 0L
            val targetMs = 10_000L
            val stepMs = 50L

            val holdTicker = object : Runnable {
                override fun run() {
                    if (!isHolding) return
                    elapsedMs += stepMs
                    val pct = ((elapsedMs * 100) / targetMs).toInt().coerceIn(0, 100)
                    progressBar.progress = pct
                    val remainSec = ((targetMs - elapsedMs).coerceAtLeast(0L) + 999L) / 1000L
                    holdBtn.text = "不要松手！还剩 ${remainSec} 秒 ($pct%) · 现在息屏还来得及"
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
                            vibrateShort(context, 100L)
                            shake(card)
                            holdBtn.text = "松手归零！请重新连续长按满 10 秒"
                        }
                        true
                    }
                    else -> false
                }
            }
            stageContainer.addView(holdBtn)
        }

        // 先显示第 1 关算术题
        buildLevel3MultiMathControls(
            context = context,
            card = card,
            content = stageContainer,
            subtitleView = subtitleView,
            requiredStreak = 1,
            dp = dp,
            onRealDismiss = {
                vibrateShort(context, 60L)
                showStage2Hold()
            }
        )
    }

    private fun buildNumericKeypad(
        context: Context,
        dp: (Int) -> Int,
        onKey: (String) -> Unit
    ): GridLayout {
        val grid = GridLayout(context).apply {
            columnCount = 3
            rowCount = 4
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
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
                setOnClickListener { onKey(key) }
            }
            grid.addView(btn)
        }
        return grid
    }

    @Suppress("DEPRECATION")
    private fun vibrateShort(context: Context, durationMs: Long) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                vibrator.vibrate(durationMs)
            }
        }
    }

    private fun shake(target: View) {
        ObjectAnimator.ofFloat(target, "translationX", 0f, -22f, 22f, -16f, 16f, -8f, 8f, 0f).apply {
            duration = 340L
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
