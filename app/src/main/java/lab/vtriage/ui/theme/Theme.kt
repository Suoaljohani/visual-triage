package lab.vtriage.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

enum class Lang(val tag: String) {
    AR("ar"), EN("en");

    fun pick(ar: String, en: String) = if (this == AR) ar else en
    val dir get() = if (this == AR) LayoutDirection.Rtl else LayoutDirection.Ltr
}

val LocalLang = staticCompositionLocalOf { Lang.AR }
val LocalPalette = staticCompositionLocalOf { NightWard }
val LocalType = staticCompositionLocalOf { TypeScale(FontFamily.Default) }

/** true = static end states, no transforms (system animator scale 0 OR in-app setting). */
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
@ReadOnlyComposable
fun tr(ar: String, en: String): String = LocalLang.current.pick(ar, en)

object VT {
    val p: Palette @Composable @ReadOnlyComposable get() = LocalPalette.current
    val type: TypeScale @Composable @ReadOnlyComposable get() = LocalType.current
    val lang: Lang @Composable @ReadOnlyComposable get() = LocalLang.current
    val reduced: Boolean @Composable @ReadOnlyComposable get() = LocalReducedMotion.current
}

/**
 * Type scale. Reading content is never animated in size (design-motion contract).
 * Line heights are generous for Arabic ascenders/descenders (1.35–1.5).
 */
@Immutable
class TypeScale(val family: FontFamily) {
    private val trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
    private fun s(size: TextUnit, w: FontWeight, lh: Float, track: Float = 0f) = TextStyle(
        fontFamily = family, fontSize = size, fontWeight = w,
        lineHeight = (size.value * lh).sp, letterSpacing = track.em, lineHeightStyle = trim,
    )
    val display = s(36.sp, FontWeight.Bold, 1.25f)       // result destination name
    val prompt = s(27.sp, FontWeight.Bold, 1.4f)         // active question
    val title = s(21.sp, FontWeight.Bold, 1.35f)
    val heading = s(17.sp, FontWeight.Bold, 1.4f)
    val body = s(16.sp, FontWeight.Normal, 1.5f)
    val bodyStrong = s(16.sp, FontWeight.Bold, 1.5f)
    val label = s(14.sp, FontWeight.Bold, 1.4f)
    val caption = s(13.sp, FontWeight.Normal, 1.45f)
    val micro = s(12.sp, FontWeight.Bold, 1.3f, 0.06f)   // latin micro labels (tracked)
    val numeral = s(44.sp, FontWeight.Bold, 1.1f)        // real values only, never counted up
    val key = s(19.sp, FontWeight.Bold, 1.3f)            // answer key labels
}

object Fonts {
    /** Janna LT is used only if the owner-provided licensed files are present in assets (never committed). */
    fun load(context: Context): Pair<FontFamily, Boolean> {
        val files = runCatching { context.assets.list("licensed-fonts")?.toSet() }.getOrNull().orEmpty()
        val reg = "JannaLT-Regular.ttf"; val bold = "JannaLT-Bold.ttf"
        return if (reg in files && bold in files) {
            FontFamily(
                Font("licensed-fonts/$reg", context.assets, FontWeight.Normal),
                Font("licensed-fonts/$bold", context.assets, FontWeight.Bold),
            ) to true
        } else FontFamily.SansSerif to false
    }
}

fun systemAnimationsOff(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

@Composable
fun VTheme(
    dark: Boolean,
    lang: Lang,
    reducedMotion: Boolean,
    family: FontFamily,
    content: @Composable () -> Unit,
) {
    val palette = if (dark) NightWard else DayWard
    val type = androidx.compose.runtime.remember(family) { TypeScale(family) }
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalLang provides lang,
        LocalLayoutDirection provides lang.dir,
        LocalType provides type,
        LocalReducedMotion provides reducedMotion,
        LocalTextSelectionColors provides TextSelectionColors(palette.brand, palette.brandSoft),
        content = content,
    )
}
