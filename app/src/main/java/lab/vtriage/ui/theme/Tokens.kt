package lab.vtriage.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import lab.vtriage.data.Appearance
import lab.vtriage.data.Mode

@Immutable
data class Palette(
    val isDark: Boolean,
    val ground: Color,
    val panel: Color,
    val raised: Color,
    val sunk: Color,
    val rule: Color,
    val ruleStrong: Color,
    val ink: Color,
    val inkMuted: Color,
    val inkFaint: Color,
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val onDanger: Color,
    val warn: Color,
    val ok: Color,
    val shadow: Color,
    val bgA: Color,
    val bgB: Color,
)

/** A preset is a complete visual identity, not a tint: surfaces, ink and the default background are authored together. */
data class Preset(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val dark: Boolean,
    val ground: Long, val panel: Long, val raised: Long, val sunk: Long, val rule: Long, val ruleStrong: Long,
    val ink: Long, val inkMuted: Long, val inkFaint: Long,
    val primary: Long, val accent: Long, val danger: Long, val warn: Long, val ok: Long,
    val bgA: Long, val bgB: Long,
)

object Presets {
    val all = listOf(
        Preset("nightward", "ليل الطوارئ", "Night ward", true,
            0xFF0A1018, 0xFF121B26, 0xFF1A2633, 0xFF070B11, 0xFF243243, 0xFF5E7186,
            0xFFF1F5F9, 0xFFAFBDCB, 0xFF8394A6, 0xFF35B6F0, 0xFF9ECC3B, 0xFFFF5A5F, 0xFFF5C451, 0xFF3CCB9B,
            0xFF0B1A2A, 0xFF0A2E3A),
        Preset("daylight", "نهار سريري", "Clinical day", false,
            0xFFEEF2F6, 0xFFFFFFFF, 0xFFF7F9FB, 0xFFE3E8EE, 0xFFD5DCE4, 0xFF7C8794,
            0xFF0F1720, 0xFF46525F, 0xFF5D6874, 0xFF0B5CAD, 0xFF2E8B57, 0xFFC62832, 0xFF8A5A00, 0xFF0A7559,
            0xFFE4EDF6, 0xFFF3F6EA),
        Preset("emerald", "زمرّد", "Emerald", true,
            0xFF071512, 0xFF0F211D, 0xFF163029, 0xFF050E0C, 0xFF1F3B34, 0xFF5B7F75,
            0xFFEEF7F3, 0xFFA9C6BC, 0xFF7E9C92, 0xFF2FD3A0, 0xFFF2C14E, 0xFFFF6B6B, 0xFFF2C14E, 0xFF2FD3A0,
            0xFF06211B, 0xFF0B2F33),
        Preset("sand", "رمل", "Sand", false,
            0xFFF1ECE3, 0xFFFFFCF6, 0xFFFAF5EC, 0xFFE7E0D3, 0xFFDCD3C3, 0xFF857A69,
            0xFF1D1912, 0xFF51493C, 0xFF675E50, 0xFF8C4A12, 0xFF0F6E6E, 0xFFB3261E, 0xFF8A5A00, 0xFF2F6B3A,
            0xFFF3E7D3, 0xFFE9EFE9),
        Preset("graphite", "غرافيت عالي التباين", "Graphite contrast", true,
            0xFF000000, 0xFF111111, 0xFF1C1C1C, 0xFF000000, 0xFF2E2E2E, 0xFF8A8A8A,
            0xFFFFFFFF, 0xFFD0D0D0, 0xFFA8A8A8, 0xFFB7E34A, 0xFF4FC3F7, 0xFFFF5252, 0xFFFFD54F, 0xFF69F0AE,
            0xFF000000, 0xFF101010),
        Preset("indigo", "نيلي", "Indigo", true,
            0xFF0D0B1E, 0xFF17142E, 0xFF211D3D, 0xFF080713, 0xFF2D2850, 0xFF6C6796,
            0xFFF3F1FF, 0xFFB9B4DE, 0xFF8E89B8, 0xFF8B7CFF, 0xFF4DD4C6, 0xFFFF5F7A, 0xFFFFC857, 0xFF4DD4C6,
            0xFF151036, 0xFF0B1E33),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all.first()

    /** A light/dark counterpart for "follow system" mode. */
    private fun counterpart(p: Preset, wantDark: Boolean): Preset = when {
        p.dark == wantDark -> p
        wantDark -> byId("nightward")
        else -> if (p.id == "emerald" || p.id == "sand") byId("sand") else byId("daylight")
    }

    fun palette(a: Appearance, systemDark: Boolean): Palette {
        val base0 = byId(a.preset)
        val p = when (a.mode) { Mode.DARK -> counterpart(base0, true); Mode.LIGHT -> counterpart(base0, false); Mode.SYSTEM -> counterpart(base0, systemDark) }
        val panel = Color(p.panel)
        val primary = Color(a.primary ?: p.primary)
        val accent = Color(a.accent ?: p.accent)
        val danger = Color(p.danger)
        return Palette(
            isDark = p.dark, ground = Color(p.ground), panel = panel, raised = Color(p.raised), sunk = Color(p.sunk),
            rule = Color(p.rule), ruleStrong = Color(p.ruleStrong), ink = Color(p.ink), inkMuted = Color(p.inkMuted), inkFaint = Color(p.inkFaint),
            primary = primary, onPrimary = onColor(primary), primarySoft = lerp(panel, primary, if (p.dark) 0.22f else 0.12f),
            accent = accent, onAccent = onColor(accent), danger = danger, onDanger = onColor(danger), warn = Color(p.warn), ok = Color(p.ok),
            shadow = if (p.dark) Color(0x99000000) else Color(0x2A1A2230), bgA = Color(p.bgA), bgB = Color(p.bgB),
        )
    }
}

fun onColor(c: Color): Color = if (c.luminance() > 0.42f) Color(0xFF0B0F14) else Color.White

/** Route colour adjusted so text in that colour stays readable on the panel. */
fun readable(c: Color, p: Palette): Color = if (p.isDark) (if (c.luminance() < 0.18f) lerp(c, Color.White, 0.35f) else c)
else (if (c.luminance() > 0.35f) lerp(c, Color.Black, 0.38f) else c)
