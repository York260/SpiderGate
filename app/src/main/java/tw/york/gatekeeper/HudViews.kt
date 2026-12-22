package tw.york.gatekeeper

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.animation.LinearInterpolator

/** 會轉的雷達。紅點＝被鎖的目標，數量由 blips 決定。系統關掉動畫時就停住。 */
class RadarView(ctx: Context) : View(ctx) {
    var blips = 3
        set(v) { field = v; invalidate() }

    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Hud.LINE; strokeWidth = Hud.dp(ctx, 1).toFloat()
    }
    private val axis = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = Hud.PANEL_2; strokeWidth = Hud.dp(ctx, 1).toFloat()
    }
    private val sweepFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Hud.BLUE; alpha = 40 }
    private val sweepLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Hud.BLUE; strokeWidth = Hud.dp(ctx, 2).toFloat()
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private var angle = 0f
    private val oval = RectF()

    // 每個紅點固定的位置（角度、半徑比例）
    private val spots = listOf(40f to 0.7f, 205f to 0.6f, 130f to 0.45f, 300f to 0.8f, 255f to 0.35f, 80f to 0.4f)

    private val anim = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 4000
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { angle = it.animatedValue as Float; invalidate() }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (ValueAnimator.areAnimatorsEnabled()) anim.start()
    }

    override fun onDetachedFromWindow() {
        anim.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(cx, cy) - Hud.dp(context, 2)
        c.drawCircle(cx, cy, r, ring)
        c.drawCircle(cx, cy, r * 0.69f, ring)
        c.drawCircle(cx, cy, r * 0.38f, ring)
        c.drawLine(cx - r, cy, cx + r, cy, axis)
        c.drawLine(cx, cy - r, cx, cy + r, axis)

        oval.set(cx - r, cy - r, cx + r, cy + r)
        c.drawArc(oval, angle - 90f, 60f, true, sweepFill)
        val rad = Math.toRadians((angle - 90.0 + 60.0))
        c.drawLine(cx, cy, cx + (r * Math.cos(rad)).toFloat(), cy + (r * Math.sin(rad)).toFloat(), sweepLine)

        for (i in 0 until minOf(blips, spots.size)) {
            val (deg, k) = spots[i]
            val a = Math.toRadians(deg.toDouble())
            dot.color = if (i % 3 == 2) Hud.AMBER else Hud.RED
            c.drawCircle(cx + (r * k * Math.cos(a)).toFloat(), cy + (r * k * Math.sin(a)).toFloat(), Hud.dp(context, 4).toFloat(), dot)
        }
        dot.color = Hud.TEXT
        c.drawCircle(cx, cy, Hud.dp(context, 4).toFloat(), dot)
    }
}

/** 細長的用量條。 */
class BarView(ctx: Context, private val color: Int) : View(ctx) {
    var fraction = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Hud.PANEL_2 }
    private val fg = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private val rect = RectF()

    override fun onDraw(c: Canvas) {
        val h = height.toFloat()
        rect.set(0f, 0f, width.toFloat(), h)
        c.drawRoundRect(rect, h / 2, h / 2, bg)
        if (fraction > 0f) {
            rect.set(0f, 0f, width * fraction, h)
            c.drawRoundRect(rect, h / 2, h / 2, fg)
        }
    }
}
