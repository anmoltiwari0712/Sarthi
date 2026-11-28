package `in`.sarthi.guide

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.provider.Settings
import android.text.TextUtils
import android.view.*
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.*

internal class TrialOverlay(
    private val context: Context,
    callbacks: List<Pair<String, () -> Unit>>,
    private val compact: Boolean = false,
    private val initialExpanded: Boolean = !compact,
    private val labels: Context = context,
) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private val ink = Color.rgb(35, 62, 44)
    private val paper = Color.rgb(250, 248, 242)
    private val lime = Color.rgb(211, 237, 149)
    private fun dp(value: Int) = (value * context.resources.displayMetrics.density).toInt()
    private fun dpf(value: Float) = value * context.resources.displayMetrics.density
    private val animationsEnabled = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }.getOrDefault(true)
    private val ring = object : View(context) {
        var badges: List<Rect> = emptyList()
        var box: Rect? = null
            set(value) {
                field = value
                if (value != null && animationsEnabled) {
                    if (!pulseAnimator.isRunning) pulseAnimator.start()
                } else {
                    pulseAnimator.cancel()
                    pulseProgress = 0f
                }
            }
        private var pulseProgress = 0f
        private val pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1250L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                pulseProgress = it.animatedValue as Float
                invalidate()
            }
        }
        val location = IntArray(2)
        val rect = RectF()
        val pulseRect = RectF()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun stopAnimation() {
            pulseAnimator.cancel()
        }
        override fun onDraw(canvas: Canvas) {
            getLocationOnScreen(location)
            for ((index, bounds) in badges.withIndex()) {
                val x = (bounds.left + dp(14) - location[0]).toFloat()
                val y = (bounds.centerY() - location[1]).toFloat()
                paint.style = Paint.Style.FILL
                paint.color = ink
                canvas.drawCircle(x, y, dpf(13f), paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = dpf(2f)
                paint.color = lime
                canvas.drawCircle(x, y, dpf(13f), paint)
                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                paint.textAlign = Paint.Align.CENTER
                paint.textSize = dpf(14f)
                paint.typeface = Typeface.DEFAULT_BOLD
                canvas.drawText((index + 1).toString(), x, y - (paint.ascent() + paint.descent()) / 2f, paint)
            }
            val target = box ?: return
            rect.set(target)
            rect.offset(-location[0].toFloat(), -location[1].toFloat())
            val smallTarget = rect.width() < dpf(72f) || rect.height() < dpf(72f)

            // Dynamic padding and corner radius based on target geometry
            val pad = if (smallTarget) dpf(4f) else dpf(4f)
            rect.inset(-pad, -pad)

            val margin = dpf(6f)
            if (width > margin * 2 && height > margin * 2) {
                rect.left = rect.left.coerceAtLeast(margin)
                rect.top = rect.top.coerceAtLeast(margin)
                rect.right = rect.right.coerceAtMost(width - margin)
                rect.bottom = rect.bottom.coerceAtMost(height - margin)
            }

            // Match modern Material 3 rounded rects (e.g. 20-22dp for buttons/tiles)
            val corner = if (smallTarget) dpf(20f) else dpf(18f)

            // 1. Subtle luminous spotlight fill (very soft, clean emerald-lime tint)
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(22, 170, 225, 100)
            canvas.drawRoundRect(rect, corner, corner, paint)

            // 2. Smooth breathing glow / pulse halo
            if (animationsEnabled) {
                val glowExpand = dpf(2f) + dpf(5f) * pulseProgress
                pulseRect.set(rect)
                pulseRect.inset(-glowExpand, -glowExpand)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = dpf(2.5f)
                val glowAlpha = ((1f - pulseProgress) * 75).toInt().coerceIn(15, 75)
                paint.color = Color.argb(glowAlpha, 160, 220, 85)
                canvas.drawRoundRect(pulseRect, corner + glowExpand, corner + glowExpand, paint)
            }

            // 3. Polished outer shadow/drop contrast line for high readability on any background
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dpf(3.5f)
            paint.color = Color.argb(160, 25, 45, 30)
            canvas.drawRoundRect(rect, corner, corner, paint)

            // 4. Vibrant, crisp modern focal border
            paint.strokeWidth = dpf(2.2f)
            paint.color = Color.rgb(198, 238, 120)
            canvas.drawRoundRect(rect, corner, corner, paint)
        }
    }
    private val headerStatus = TextView(context).apply {
        textSize = 11f
        setTextColor(ink)
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setPadding(dp(9), dp(3), dp(9), dp(3))
        background = GradientDrawable().apply {
            setColor(lime)
            cornerRadius = dp(99).toFloat()
        }
        visibility = View.GONE
    }
    private val headerRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val brandIcon = ImageView(context).apply {
            setImageResource(R.drawable.ic_sarthi_wave)
            setColorFilter(lime)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        addView(brandIcon, LinearLayout.LayoutParams(dp(16), dp(16)))
        val brandTitle = TextView(context).apply {
            text = runCatching { labels.getString(R.string.live_title) }.getOrDefault("Sarthi Guide").uppercase()
            textSize = 11f
            letterSpacing = 0.08f
            setTextColor(lime)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setPadding(dp(7), 0, dp(8), 0)
        }
        addView(brandTitle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(headerStatus)
    }
    private val caption = TextView(context).apply {
        setTextColor(paper)
        textSize = 19f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setLineSpacing(dp(3).toFloat(), 1f)
        setPadding(0, dp(10), 0, dp(14))
    }
    private val stopLabel = runCatching { labels.getString(R.string.live_stop) }.getOrDefault("Stop")
    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        elevation = dp(10).toFloat()
        setPadding(dp(16), dp(14), dp(16), dp(14))
        background = GradientDrawable().apply {
            setColor(Color.rgb(28, 51, 36))
            cornerRadius = dp(20).toFloat()
            setStroke(dp(1), Color.argb(95, 211, 237, 149))
        }
        addView(headerRow)
        addView(caption)
        if (callbacks.isNotEmpty()) {
            val divider = View(context).apply {
                setBackgroundColor(Color.argb(38, 255, 255, 255))
            }
            addView(divider, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                bottomMargin = dp(10)
            })
        }
        val columns = if (resources.configuration.fontScale >= 1.5f) 2 else 3
        val rows = callbacks.chunked(columns)
        for ((rowIndex, actions) in rows.withIndex()) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            for ((colIndex, pair) in actions.withIndex()) {
                val (label, action) = pair
                val isStop = label.equals(stopLabel, ignoreCase = true)
                val pillBg = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    if (isStop) {
                        setColor(Color.argb(42, 255, 160, 142))
                        setStroke(dp(1), Color.argb(110, 255, 180, 162))
                    } else {
                        setColor(Color.argb(36, 211, 237, 149))
                        setStroke(dp(1), Color.argb(80, 211, 237, 149))
                    }
                }
                val button = Button(context, null, android.R.attr.borderlessButtonStyle).apply {
                    text = label
                    isAllCaps = false
                    textSize = 13.5f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    minimumHeight = dp(44)
                    minHeight = dp(44)
                    minWidth = 0
                    minimumWidth = 0
                    setTextColor(if (isStop) Color.rgb(255, 210, 199) else lime)
                    background = pillBg
                    setPadding(dp(10), dp(6), dp(10), dp(6))
                    setOnClickListener { action() }
                }
                val btnParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (colIndex > 0) marginStart = dp(7)
                }
                row.addView(button, btnParams)
            }
            val rowParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                if (rowIndex > 0) topMargin = dp(8)
            }
            addView(row, rowParams)
        }
    }
    private var expanded = initialExpanded
    private var activeStatus = 0
    private val bubble = ImageButton(context).apply {
        setImageResource(R.drawable.ic_sarthi_wave)
        scaleType = ImageView.ScaleType.FIT_CENTER
        elevation = 0f
        outlineProvider = null
        stateListAnimator = null
        setPadding(dp(16), dp(16), dp(16), dp(16))
        setOnClickListener {
            expanded = !expanded
            panel.visibility = if (expanded) View.VISIBLE else View.GONE
            updateBubble()
            positionPanel()
        }
    }
    private val container = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.END
        setBackgroundColor(Color.TRANSPARENT)
        if (compact) {
            addView(bubble, dp(58), dp(58))
            panel.visibility = if (expanded) View.VISIBLE else View.GONE
        }
        addView(panel, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            if (compact) topMargin = dp(8)
        })
        updateBubble()
    }
    private fun updateBubble() {
        if (!compact) return
        val hearing = activeStatus == R.string.voice_hearing
        bubble.setColorFilter(if (hearing) ink else lime)
        val halo = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.TRANSPARENT)
            setStroke(dp(2), Color.argb(55, 35, 62, 44))
        }
        val circle = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (hearing) lime else ink)
            setStroke(dp(2), if (hearing) paper else lime)
        }
        bubble.background = LayerDrawable(arrayOf(halo, circle)).apply {
            val inset = dp(2)
            setLayerInset(1, inset, inset, inset, inset)
        }
        if (activeStatus != 0) {
            headerStatus.text = labels.getString(activeStatus)
            headerStatus.visibility = View.VISIBLE
        } else {
            headerStatus.visibility = View.GONE
        }
        bubble.contentDescription = listOfNotNull(if (activeStatus != 0) labels.getString(activeStatus) else null,
            labels.getString(if (expanded) R.string.voice_hide else R.string.voice_show)).joinToString(". ")
    }
    fun voiceStatus(value: Int) {
        activeStatus = value
        updateBubble()
    }
    private fun params(width: Int, height: Int, extra: Int) = WindowManager.LayoutParams(
        width, height, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or extra, PixelFormat.TRANSLUCENT)
    private val panelParams = params(minOf(dp(400), windows.currentWindowMetrics.bounds.width() - dp(24)), -2, 0).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; y = dp(12) }
    private var atTop = false
    private fun positionPanel() {
        val width = if (expanded) minOf(dp(400), windows.currentWindowMetrics.bounds.width() - dp(24)) else dp(58)
        val gravity = (if (atTop) Gravity.TOP else Gravity.BOTTOM) or
            (if (compact) Gravity.END else Gravity.CENTER_HORIZONTAL)
        if (panelParams.gravity == gravity && panelParams.width == width) return
        panelParams.gravity = gravity
        panelParams.y = dp(if (compact && !atTop) 52 else 12)
        panelParams.x = if (compact) dp(8) else 0
        panelParams.width = width
        if (container.isAttachedToWindow) windows.updateViewLayout(container, panelParams)
    }
    val imeVisible get() = container.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true
    fun show(box: Rect?, text: String, badges: List<Rect> = emptyList()) {
        if (badges != ring.badges) { ring.badges = badges; ring.invalidate() }
        if (!ring.isAttachedToWindow) windows.addView(ring, params(-1, -1,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN))
        val height = windows.currentWindowMetrics.bounds.height()
        val focus = box ?: badges.maxByOrNull { it.bottom }
        if (focus != null) atTop = focus.centerY() > height / 2
        positionPanel()
        if (caption.text.toString() != text) caption.text = text
        if (!container.isAttachedToWindow) windows.addView(container, panelParams)
        if (box != ring.box) { ring.box = box?.let(::Rect); ring.invalidate() }
    }
    fun hideRing() { ring.box = null; ring.invalidate() }
    fun close() {
        ring.stopAnimation()
        if (container.isAttachedToWindow) windows.removeViewImmediate(container)
        if (ring.isAttachedToWindow) windows.removeViewImmediate(ring)
    }
}
