package lab.vtriage.legacy

import android.graphics.Color

/** Same six presets as the main app (ui/theme/Tokens.kt), as ARGB ints for framework Views. */
class Preset(
    val id: String, val nameAr: String, val nameEn: String, val dark: Boolean,
    val ground: Long, val panel: Long, val raised: Long, val sunk: Long, val rule: Long, val ruleStrong: Long,
    val ink: Long, val inkMuted: Long, val inkFaint: Long,
    val primary: Long, val accent: Long, val danger: Long, val warn: Long, val ok: Long, val bgA: Long, val bgB: Long,
)

class Pal(
    val dark: Boolean, val ground: Int, val panel: Int, val raised: Int, val sunk: Int, val rule: Int, val ruleStrong: Int,
    val ink: Int, val inkMuted: Int, val inkFaint: Int, val primary: Int, val onPrimary: Int, val accent: Int,
    val danger: Int, val onDanger: Int, val warn: Int, val ok: Int, val bgA: Int, val bgB: Int,
)

object Presets {
    val all = listOf(
        Preset("nightward", "ليل الطوارئ", "Night ward", true,
            0xFF0A1018, 0xFF121B26, 0xFF1A2633, 0xFF070B11, 0xFF243243, 0xFF5E7186,
            0xFFF1F5F9, 0xFFAFBDCB, 0xFF8394A6, 0xFF35B6F0, 0xFF9ECC3B, 0xFFFF5A5F, 0xFFF5C451, 0xFF3CCB9B, 0xFF0B1A2A, 0xFF0A2E3A),
        Preset("daylight", "نهار سريري", "Clinical day", false,
            0xFFEEF2F6, 0xFFFFFFFF, 0xFFF7F9FB, 0xFFE3E8EE, 0xFFD5DCE4, 0xFF7C8794,
            0xFF0F1720, 0xFF46525F, 0xFF5D6874, 0xFF0B5CAD, 0xFF2E8B57, 0xFFC62832, 0xFF8A5A00, 0xFF0A7559, 0xFFE4EDF6, 0xFFF3F6EA),
        Preset("emerald", "زمرّد", "Emerald", true,
            0xFF071512, 0xFF0F211D, 0xFF163029, 0xFF050E0C, 0xFF1F3B34, 0xFF5B7F75,
            0xFFEEF7F3, 0xFFA9C6BC, 0xFF7E9C92, 0xFF2FD3A0, 0xFFF2C14E, 0xFFFF6B6B, 0xFFF2C14E, 0xFF2FD3A0, 0xFF06211B, 0xFF0B2F33),
        Preset("sand", "رمل", "Sand", false,
            0xFFF1ECE3, 0xFFFFFCF6, 0xFFFAF5EC, 0xFFE7E0D3, 0xFFDCD3C3, 0xFF857A69,
            0xFF1D1912, 0xFF51493C, 0xFF675E50, 0xFF8C4A12, 0xFF0F6E6E, 0xFFB3261E, 0xFF8A5A00, 0xFF2F6B3A, 0xFFF3E7D3, 0xFFE9EFE9),
        Preset("graphite", "غرافيت عالي التباين", "Graphite contrast", true,
            0xFF000000, 0xFF111111, 0xFF1C1C1C, 0xFF000000, 0xFF2E2E2E, 0xFF8A8A8A,
            0xFFFFFFFF, 0xFFD0D0D0, 0xFFA8A8A8, 0xFFB7E34A, 0xFF4FC3F7, 0xFFFF5252, 0xFFFFD54F, 0xFF69F0AE, 0xFF000000, 0xFF101010),
        Preset("indigo", "نيلي", "Indigo", true,
            0xFF0D0B1E, 0xFF17142E, 0xFF211D3D, 0xFF080713, 0xFF2D2850, 0xFF6C6796,
            0xFFF3F1FF, 0xFFB9B4DE, 0xFF8E89B8, 0xFF8B7CFF, 0xFF4DD4C6, 0xFFFF5F7A, 0xFFFFC857, 0xFF4DD4C6, 0xFF151036, 0xFF0B1E33),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all.first()

    fun pal(presetId: String, primary: Long?): Pal {
        val p = byId(presetId)
        val pr = (primary ?: p.primary).toInt()
        return Pal(
            p.dark, p.ground.toInt(), p.panel.toInt(), p.raised.toInt(), p.sunk.toInt(), p.rule.toInt(), p.ruleStrong.toInt(),
            p.ink.toInt(), p.inkMuted.toInt(), p.inkFaint.toInt(), pr, onColor(pr), p.accent.toInt(),
            p.danger.toInt(), onColor(p.danger.toInt()), p.warn.toInt(), p.ok.toInt(), p.bgA.toInt(), p.bgB.toInt(),
        )
    }
}

fun luminance(c: Int): Double {
    fun ch(v: Int): Double { val s = v / 255.0; return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4) }
    return 0.2126 * ch(Color.red(c)) + 0.7152 * ch(Color.green(c)) + 0.0722 * ch(Color.blue(c))
}

fun onColor(c: Int): Int = if (luminance(c) > 0.42) 0xFF0B0F14.toInt() else Color.WHITE

fun mix(a: Int, b: Int, t: Float): Int = Color.argb(
    (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t).toInt(),
    (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
    (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
    (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt(),
)

fun alpha(c: Int, a: Float): Int = Color.argb((a * 255).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))

/** Route colour adjusted so text in that colour stays readable on the panel. */
fun readable(c: Int, p: Pal): Int = if (p.dark) (if (luminance(c) < 0.18) mix(c, Color.WHITE, 0.35f) else c)
else (if (luminance(c) > 0.35) mix(c, Color.BLACK, 0.38f) else c)
