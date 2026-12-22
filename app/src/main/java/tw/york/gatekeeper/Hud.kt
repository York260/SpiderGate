package tw.york.gatekeeper

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/** 追蹤器風格的配色與元件。所有畫面共用。 */
object Hud {
    val BG = Color.parseColor("#0B0F1A")
    val BG_DEEP = Color.parseColor("#070A12")
    val PANEL = Color.parseColor("#121826")
    val PANEL_2 = Color.parseColor("#1B2438")
    val LINE = Color.parseColor("#24304A")
    val TEXT = Color.parseColor("#E8ECF4")
    val TEXT_2 = Color.parseColor("#C9D1E0")
    val MUTED = Color.parseColor("#8A96AD")
    val RED = Color.parseColor("#E23B3B")
    val RED_DARK = Color.parseColor("#3A1518")
    val RED_LINE = Color.parseColor("#5C2226")
    val BLUE = Color.parseColor("#3FA9F5")
    val AMBER = Color.parseColor("#F5A524")

    val MONO: Typeface = Typeface.MONOSPACE
    val BOLD: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

    fun dp(ctx: Context, v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

    /** 深色狀態列與導覽列。 */
    fun window(a: Activity) {
        a.window.statusBarColor = BG
        a.window.navigationBarColor = BG
    }

    fun box(ctx: Context, fill: Int = PANEL, stroke: Int = LINE, radius: Int = 14, dashed: Boolean = false) =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(ctx, radius).toFloat()
            if (dashed) setStroke(dp(ctx, 1), stroke, dp(ctx, 5).toFloat(), dp(ctx, 4).toFloat())
            else setStroke(dp(ctx, 1), stroke)
        }

    fun card(ctx: Context, padH: Int = 14, padV: Int = 12, gap: Int = 10) = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = box(ctx)
        setPadding(dp(ctx, padH), dp(ctx, padV), dp(ctx, padH), dp(ctx, padV))
        dividerDrawable = spacer(ctx, gap)
        showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
    }

    /** 用透明分隔線當 gap。 */
    fun spacer(ctx: Context, gap: Int) = GradientDrawable().apply {
        setSize(dp(ctx, gap), dp(ctx, gap))
        setColor(Color.TRANSPARENT)
    }

    fun label(ctx: Context, s: String, color: Int = MUTED, size: Float = 11f) = TextView(ctx).apply {
        text = s
        typeface = MONO
        textSize = size
        letterSpacing = 0.1f
        setTextColor(color)
    }

    fun text(ctx: Context, s: String, size: Float = 14f, color: Int = TEXT, bold: Boolean = false) = TextView(ctx).apply {
        text = s
        textSize = size
        setTextColor(color)
        if (bold) typeface = BOLD
        setLineSpacing(0f, 1.25f)
    }

    fun primary(ctx: Context, s: String, onClick: () -> Unit) = Button(ctx).apply {
        text = s
        isAllCaps = false
        textSize = 16f
        typeface = BOLD
        letterSpacing = 0.05f
        setTextColor(Color.WHITE)
        background = box(ctx, RED, RED, 12)
        stateListAnimator = null
        minHeight = dp(ctx, 52)
        setOnClickListener { onClick() }
    }

    fun secondary(ctx: Context, s: String, onClick: () -> Unit) = Button(ctx).apply {
        text = s
        isAllCaps = false
        textSize = 13f
        setTextColor(TEXT)
        background = box(ctx, PANEL, LINE, 10)
        stateListAnimator = null
        minHeight = dp(ctx, 46)
        setOnClickListener { onClick() }
    }

    fun ghost(ctx: Context, s: String, onClick: () -> Unit) = Button(ctx).apply {
        text = s
        isAllCaps = false
        textSize = 14f
        setTextColor(MUTED)
        background = box(ctx, Color.TRANSPARENT, LINE, 10)
        stateListAnimator = null
        minHeight = dp(ctx, 46)
        setOnClickListener { onClick() }
    }

    fun input(ctx: Context, hintText: String) = EditText(ctx).apply {
        hint = hintText
        textSize = 14f
        setTextColor(TEXT)
        setHintTextColor(MUTED)
        background = box(ctx, PANEL, LINE, 10)
        setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10))
        minHeight = dp(ctx, 48)
        backgroundTintList = null
        highlightColor = RED_LINE
    }

    /** 外框小標籤，例如「鎖定」「封鎖」。 */
    fun chip(ctx: Context, s: String, color: Int) = TextView(ctx).apply {
        text = s
        typeface = MONO
        textSize = 11f
        setTextColor(color)
        background = box(ctx, Color.TRANSPARENT, color, 6)
        setPadding(dp(ctx, 8), dp(ctx, 4), dp(ctx, 8), dp(ctx, 4))
        gravity = Gravity.CENTER
    }

    /** 「● 監控中」這種狀態膠囊。 */
    fun pill(ctx: Context, s: String, color: Int) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = box(ctx, Color.TRANSPARENT, LINE, 999)
        setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
        addView(View(ctx).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
        }, LinearLayout.LayoutParams(dp(ctx, 7), dp(ctx, 7)).apply { rightMargin = dp(ctx, 6) })
        addView(label(ctx, s, color))
    }

    fun row(ctx: Context, gap: Int = 8) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        dividerDrawable = spacer(ctx, gap)
        showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
    }

    fun weight() = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

    fun a11yOn(ctx: Context): Boolean {
        val enabled = Settings.Secure.getString(
            ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val cn = ComponentName(ctx, GatekeeperService::class.java)
        val names = setOf(cn.flattenToString(), cn.flattenToShortString())
        return enabled.split(':').any { s -> names.any { it.equals(s, ignoreCase = true) } }
    }

    fun tint(v: Button, color: Int) { v.backgroundTintList = ColorStateList.valueOf(color) }
}
