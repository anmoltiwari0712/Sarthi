package `in`.sarthi.guide

import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*

internal class TrialOverlay(private val context: Context, callbacks: List<Pair<String, () -> Unit>>,
                            private val compact: Boolean = false, private val labels: Context = context) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private val ink = Color.rgb(35, 62, 44)
    private fun dp(value: Int) = (value * context.resources.displayMetrics.density).toInt()
    private val ring = object : View(context) {
        var badges: List<Rect> = emptyList()
        var box: Rect? = null
        val location = IntArray(2)
        val rect = RectF()
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        override fun onDraw(canvas: Canvas) {
            getLocationOnScreen(location)
            for ((index, bounds) in badges.withIndex()) {
                val x = (bounds.left + dp(13) - location[0]).toFloat()
                val y = (bounds.centerY() - location[1]).toFloat()
                stroke.style = Paint.Style.FILL; stroke.color = ink
                canvas.drawCircle(x, y, dp(12).toFloat(), stroke)
                stroke.color = Color.WHITE; stroke.textAlign = Paint.Align.CENTER; stroke.textSize = dp(15).toFloat()
                canvas.drawText((index + 1).toString(), x, y - (stroke.ascent() + stroke.descent()) / 2, stroke)
            }
            stroke.style = Paint.Style.STROKE
            val target = box ?: return
            rect.set(target)
            rect.offset(-location[0].toFloat(), -location[1].toFloat())
            rect.inset(dp(4).toFloat(), dp(4).toFloat())
            for ((width, tint) in listOf(6 to ink, 3 to Color.rgb(206, 239, 137))) {
                stroke.strokeWidth = dp(width).toFloat()
                stroke.color = tint
                canvas.drawRoundRect(rect, dp(10).toFloat(), dp(10).toFloat(), stroke)
            }
        }
    }
    private val caption = TextView(context).apply {
        setTextColor(Color.WHITE); textSize = 20f
        setPadding(dp(10), dp(6), dp(10), 0)
    }
    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply { setColor(ink); cornerRadius = dp(14).toFloat() }
        addView(caption)
        val columns = if (resources.configuration.fontScale >= 1.5f) 2 else 3
        for (actions in callbacks.chunked(columns)) {
          val row = LinearLayout(context)
          for ((label, action) in actions) row.addView(Button(context, null, android.R.attr.borderlessButtonStyle).apply {
            text = label; isAllCaps = false; textSize = 14f
            minimumHeight = dp(48)
            setTextColor(Color.rgb(218, 239, 178)); minWidth = 0; minimumWidth = 0
            setPadding(dp(7), 0, dp(7), 0); setOnClickListener { action() }
        }, LinearLayout.LayoutParams(0, -2, 1f))
          addView(row)
        }
    }
    private var expanded = !compact
    private var activeStatus = 0
    private val bubble = ImageButton(context).apply {
        setImageResource(android.R.drawable.ic_btn_speak_now)
        scaleType = ImageView.ScaleType.FIT_CENTER
        setPadding(dp(13), dp(13), dp(13), dp(13))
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
        if (compact) {
            addView(bubble, dp(52), dp(52))
            panel.visibility = View.GONE
        }
        addView(panel)
    }
    private fun updateBubble() {
        if (!compact) return
        val hearing = activeStatus == R.string.voice_hearing
        bubble.setColorFilter(if (hearing) ink else Color.WHITE)
        bubble.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (hearing) Color.rgb(206, 239, 137) else ink)
            setStroke(dp(2), Color.WHITE)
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
    private val panelParams = params(minOf(dp(400), windows.currentWindowMetrics.bounds.width() - dp(20)), -2, 0).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; y = dp(12) }
    private var atTop = false
    private fun positionPanel() {
        val width = if (expanded) minOf(dp(400), windows.currentWindowMetrics.bounds.width() - dp(20)) else dp(52)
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
        if (container.isAttachedToWindow) windows.removeViewImmediate(container)
        if (ring.isAttachedToWindow) windows.removeViewImmediate(ring)
    }
}
