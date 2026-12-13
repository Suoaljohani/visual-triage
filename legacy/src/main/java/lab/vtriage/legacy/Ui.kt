package lab.vtriage.legacy

import android.animation.ObjectAnimator
import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import lab.vtriage.core.LText

/** Small View toolkit: the whole legacy UI is built in code with these helpers (no AndroidX, works on API 19). */
class Ui(val a: Activity, val app: LegacyApp) {
    val s get() = app.settings
    val ar get() = s.arabic
    val pal: Pal get() = Presets.pal(s.preset, s.primary)
    val motion get() = s.motion
    private val density = a.resources.displayMetrics.density

    fun dp(v: Number): Int = (v.toFloat() * density + 0.5f).toInt()
    fun t(arText: String, en: String) = if (ar) arText else en
    fun L(l: LText) = l.of(ar)

    val regular: Typeface by lazy { font("licensed-fonts/JannaLT-Regular.ttf", Typeface.DEFAULT) }
    val bold: Typeface by lazy { font("licensed-fonts/JannaLT-Bold.ttf", Typeface.DEFAULT_BOLD) }
    private fun font(path: String, fallback: Typeface) = runCatching { Typeface.createFromAsset(a.assets, path) }.getOrDefault(fallback)

    // ------------------------------------------------------------------ views
    fun text(s: CharSequence, size: Float = 16f, color: Int = pal.ink, bold: Boolean = false, lines: Int = 0, center: Boolean = false): TextView =
        TextView(a).apply {
            text = s
            setTextSize(TypedValue.COMPLEX_UNIT_SP, size * this@Ui.s.textScale)
            setTextColor(color)
            typeface = if (bold) this@Ui.bold else regular
            includeFontPadding = true
            setLineSpacing(0f, 1.08f)
            if (lines > 0) { maxLines = lines; ellipsize = TextUtils.TruncateAt.END }
            gravity = if (center) Gravity.CENTER else Gravity.START or Gravity.CENTER_VERTICAL
            textAlignment = if (center) View.TEXT_ALIGNMENT_CENTER else View.TEXT_ALIGNMENT_VIEW_START
        }

    fun iconRes(key: String): Int = a.resources.getIdentifier("g_$key", "drawable", a.packageName)

    /** A tinted glyph from the shared icon vocabulary. Directional system arrows mirror in RTL; medical marks never do. */
    fun icon(key: String?, size: Int = 24, tint: Int = pal.ink): ImageView = ImageView(a).apply {
        val id = iconRes(key ?: "").takeIf { it != 0 } ?: iconRes("more")
        setImageResource(id)
        setColorFilter(tint)
        scaleType = ImageView.ScaleType.FIT_CENTER
        layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
        if (ar && key in mirrored) scaleX = -1f
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val mirrored = setOf("sys_back", "sys_forward", "sys_undo", "walk", "fast_track", "sys_list")

    fun round(color: Int, radius: Number = 14, stroke: Int = 0, strokeColor: Int = Color.TRANSPARENT): GradientDrawable = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
        if (stroke > 0) setStroke(dp(stroke), strokeColor)
    }

    fun gradient(a1: Int, a2: Int, radius: Number = 0, orientation: GradientDrawable.Orientation = GradientDrawable.Orientation.TL_BR) =
        GradientDrawable(orientation, intArrayOf(a1, a2)).apply { cornerRadius = dp(radius).toFloat() }

    fun pressed(normal: Drawable, down: Drawable): StateListDrawable = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), down)
        addState(intArrayOf(), normal)
    }

    fun row(gravity: Int = Gravity.CENTER_VERTICAL) = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; this.gravity = gravity }
    fun col(gravity: Int = Gravity.START) = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; this.gravity = gravity }
    fun space(w: Int = 0, h: Int = 0) = View(a).apply { layoutParams = LinearLayout.LayoutParams(dp(w), dp(h)) }
    fun grow() = View(a).apply { layoutParams = LinearLayout.LayoutParams(0, 0, 1f) }
    fun rule(color: Int = pal.rule) = View(a).apply { setBackgroundColor(color); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)) }

    fun lp(w: Int = WRAP, h: Int = WRAP, weight: Float = 0f, m: Int = 0) = LinearLayout.LayoutParams(w, h, weight).apply { setMargins(dp(m), dp(m), dp(m), dp(m)) }
    fun flp(w: Int = MATCH, h: Int = MATCH, gravity: Int = Gravity.NO_GRAVITY) = FrameLayout.LayoutParams(w, h, gravity)
    fun LinearLayout.LayoutParams.margins(start: Int = 0, top: Int = 0, end: Int = 0, bottom: Int = 0) = apply {
        marginStart = dp(start); topMargin = dp(top); marginEnd = dp(end); bottomMargin = dp(bottom)
    }

    /** Press feedback: scale to 0.96 and a light haptic tick, then the action. Works without animation when motion is off. */
    fun tap(v: View, label: String? = null, action: () -> Unit) {
        v.isClickable = true
        v.isFocusable = true
        if (label != null) v.contentDescription = label
        v.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> if (motion) view.animate().scaleX(0.965f * sign(view)).scaleY(0.965f).setDuration(90).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (motion) view.animate().scaleX(1f * sign(view)).scaleY(1f).setDuration(140).start()
            }
            false
        }
        v.setOnClickListener {
            if (s.haptics) it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            action()
        }
    }
    private fun sign(v: View) = if (v.scaleX < 0) -1f else 1f

    /** Standard button: icon + label, min 48 dp high. */
    fun button(label: String, icon: String? = null, bg: Int = pal.raised, fg: Int = pal.ink, stroke: Int = pal.rule, big: Boolean = false,
               action: () -> Unit): LinearLayout = row(Gravity.CENTER).apply {
        minimumHeight = dp(if (big) 64 else 48)
        setPadding(dp(if (big) 20 else 14), dp(6), dp(if (big) 20 else 14), dp(6))
        background = pressed(round(bg, 12, 1, stroke), round(mix(bg, fg, 0.14f), 12, 1, stroke))
        if (icon != null) { addView(icon(icon, if (big) 28 else 20, fg)); addView(space(w = 8)) }
        addView(text(label, if (big) 19f else 15f, fg, bold = true, lines = 2))
        tap(this, label, action)
    }

    /** Square icon-only button with an accessible label. */
    fun iconButton(icon: String, label: String, fg: Int = pal.ink, bg: Int = pal.raised, action: () -> Unit) = FrameLayout(a).apply {
        layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
        background = pressed(round(bg, 12, 1, pal.rule), round(mix(bg, fg, 0.14f), 12, 1, pal.rule))
        addView(icon(icon, 24, fg), flp(dp(24), dp(24), Gravity.CENTER))
        tap(this, label, action)
    }

    fun chip(label: String, color: Int, filled: Boolean = false, icon: String? = null): LinearLayout = row().apply {
        setPadding(dp(10), dp(4), dp(10), dp(4))
        background = round(if (filled) color else alpha(color, 0.16f), 20, 1, alpha(color, 0.55f))
        val fg = if (filled) onColor(color) else readable(color, pal)
        if (icon != null) { addView(icon(icon, 16, fg)); addView(space(w = 6)) }
        addView(text(label, 13f, fg, bold = true, lines = 1))
    }

    /** Text field (EditText) styled for the current palette. */
    fun field(hint: String, value: String = "", password: Boolean = false, numeric: Boolean = false, lines: Int = 1, rtl: Boolean? = null): android.widget.EditText =
        android.widget.EditText(a).apply {
            setText(value)
            this.hint = hint
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f * s.textScale)
            typeface = regular
            minHeight = dp(48)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            val dlg = pal.dark
            setTextColor(if (dlg) 0xFFF2F2F2.toInt() else 0xFF111111.toInt())
            setHintTextColor(if (dlg) 0xFF9AA4AE.toInt() else 0xFF6B7480.toInt())
            background = round(if (dlg) 0x22FFFFFF else 0x10000000, 10, 1, if (dlg) 0x55FFFFFF else 0x44000000)
            inputType = when {
                numeric && password -> android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
                numeric -> android.text.InputType.TYPE_CLASS_NUMBER
                lines > 1 -> android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                else -> android.text.InputType.TYPE_CLASS_TEXT
            }
            if (lines > 1) { minLines = 2; maxLines = lines; gravity = Gravity.TOP or Gravity.START } else setSingleLine(true)
            if (rtl != null) { layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR; textDirection = if (rtl) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR }
            layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(6); bottomMargin = dp(6) }
        }

    /** Label for dialog bodies (dialog surfaces follow the palette's light/dark). */
    fun dtext(s: String, size: Float = 15f, bold: Boolean = false) = text(s, size, if (pal.dark) 0xFFE8ECEF.toInt() else 0xFF1A1E22.toInt(), bold)

    fun panel(radius: Int = 18, color: Int = pal.panel) = round(color, radius, 1, pal.rule)

    // ------------------------------------------------------------------ motion
    fun enter(v: View, dx: Int = 0, dy: Int = 16, delay: Long = 0, dur: Long = 260) {
        if (!motion) return
        v.alpha = 0f; v.translationX = dp(dx).toFloat(); v.translationY = dp(dy).toFloat()
        v.animate().alpha(1f).translationX(0f).translationY(0f).setStartDelay(delay).setDuration(dur).setInterpolator(DecelerateInterpolator(1.6f)).start()
    }

    /** One soft breath of light on a view (used once, never looping). */
    fun glow(v: View) {
        if (!motion) return
        ObjectAnimator.ofFloat(v, "alpha", 0.55f, 1f).setDuration(420).start()
    }

    companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    }
}
