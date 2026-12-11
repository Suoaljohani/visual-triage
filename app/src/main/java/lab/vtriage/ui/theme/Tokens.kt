package lab.vtriage.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * THRESHOLD visual grammar — colour tokens.
 * Dark ("Night ward") and light ("Day ward") are authored separately, not inverted.
 * All ink/surface pairs are contrast-checked in [lab.vtriage.ui.theme.ContrastAudit] unit test.
 * Route colours are PROVISIONAL design labels, not clinical standards (docs/CLINICAL-AND-POLICY.md).
 */
@Immutable
data class Palette(
    val isDark: Boolean,
    val ground: Color,      // window background
    val plane: Color,       // primary working plane
    val raised: Color,      // keys / raised controls
    val sunk: Color,        // recessed wells (gauges, inputs)
    val rule: Color,        // hairlines, dividers (decorative ≥1.5:1)
    val ruleStrong: Color,  // essential non-text boundaries (≥3:1 against plane)
    val ink: Color,
    val inkMuted: Color,
    val inkFaint: Color,
    val brand: Color,       // hospital-derived interactive accent
    val onBrand: Color,
    val brandSoft: Color,   // selected wash
    val edgeLight: Color,   // upper-logical-start edge illumination
    val shadow: Color,
    val routes: RouteColors,
    val demo: Color,        // demo/training hatch ink
    val demoGround: Color,
    val training: Color,    // training-module signature (separate from routes)
    val warn: Color,        // policy/locked state signal (not a route)
    val ok: Color,
)

@Immutable
data class RouteColors(
    val general: Color,
    val respiratory: Color,
    val isolation: Color,
    val fastTrack: Color,
    val critical: Color,
    val minorTrauma: Color,
)

val NightWard = Palette(
    isDark = true,
    ground = Color(0xFF0C0F12),
    plane = Color(0xFF13181D),
    raised = Color(0xFF1B2229),
    sunk = Color(0xFF090B0E),
    rule = Color(0xFF263039),
    ruleStrong = Color(0xFF66747F),
    ink = Color(0xFFEEF1F3),
    inkMuted = Color(0xFFA7B2BC),
    inkFaint = Color(0xFF7D8995),
    brand = Color(0xFF2BAAE2),
    onBrand = Color(0xFF03131C),
    brandSoft = Color(0xFF12303F),
    edgeLight = Color(0x1FFFFFFF),
    shadow = Color(0x66000000),
    routes = RouteColors(
        general = Color(0xFF66C9AD),
        respiratory = Color(0xFFE4BC72),
        isolation = Color(0xFFE5A17D),
        fastTrack = Color(0xFF75AEEB),
        critical = Color(0xFFF2787D),
        minorTrauma = Color(0xFFB49BE8),
    ),
    demo = Color(0xFFEEF1F3),
    demoGround = Color(0xFF2A2F35),
    training = Color(0xFF9ECC3B), // hospital logo lime — training signature only
    warn = Color(0xFFE8C26A),
    ok = Color(0xFF66C9AD),
)

val DayWard = Palette(
    isDark = false,
    ground = Color(0xFFEDEBE6),
    plane = Color(0xFFF8F7F4),
    raised = Color(0xFFFFFFFF),
    sunk = Color(0xFFE3E0D9),
    rule = Color(0xFFD5D0C6),
    ruleStrong = Color(0xFF7D7A73),
    ink = Color(0xFF14181C),
    inkMuted = Color(0xFF4A525A),
    inkFaint = Color(0xFF5F676F),
    brand = Color(0xFF0751A0),
    onBrand = Color(0xFFFFFFFF),
    brandSoft = Color(0xFFDCE7F3),
    edgeLight = Color(0xB3FFFFFF),
    shadow = Color(0x24221A10),
    routes = RouteColors(
        general = Color(0xFF0A7559),
        respiratory = Color(0xFF8A5A00),
        isolation = Color(0xFFA4461A),
        fastTrack = Color(0xFF1C5CA6),
        critical = Color(0xFFB3202A),
        minorTrauma = Color(0xFF6747B5),
    ),
    demo = Color(0xFF14181C),
    demoGround = Color(0xFFD9D5CC),
    training = Color(0xFF46700B),
    warn = Color(0xFF8A5A00),
    ok = Color(0xFF0A7559),
)

/** Geometry grammar. Values are design hypotheses refined from reference-v0.5 tokens (DECISIONS.md D-004). */
object Geo {
    val unit: Dp = 4.dp
    val hair: Dp = 1.dp
    val stroke: Dp = 1.5.dp
    val strokeActive: Dp = 2.5.dp
    val chamfer: Dp = 14.dp          // signage cut corner (route gates, start gate)
    val chamferSmall: Dp = 8.dp
    val keyRadius: Dp = 8.dp         // answer keys / controls
    val touch: Dp = 48.dp
    val keyHeight: Dp = 64.dp        // primary answer key height (above 48dp minimum)
    val headerHeight: Dp = 52.dp
    val headerCompact: Dp = 44.dp
    val inset: Dp = 20.dp
    val insetCompact: Dp = 14.dp
    val railHeight: Dp = 40.dp       // passage rail (screening lineage)
}
