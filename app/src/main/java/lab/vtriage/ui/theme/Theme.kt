package lab.vtriage.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lab.vtriage.core.LText
import lab.vtriage.data.Appearance
import lab.vtriage.data.Lang

val LocalLang = staticCompositionLocalOf { Lang.AR }
val LocalPalette = staticCompositionLocalOf { Presets.palette(Appearance(), true) }
val LocalType = staticCompositionLocalOf { TypeScale(FontFamily.Default) }
val LocalAppearance = staticCompositionLocalOf { Appearance() }
val LocalMotion = staticCompositionLocalOf { MotionSpec(true, 1f) }

/** enabled = element motion on; speed multiplies durations (admin setting). */
@Immutable
data class MotionSpec(val enabled: Boolean, val speed: Float) {
    fun ms(base: Int): Int = if (!enabled) 0 else (base / speed.coerceIn(0.5f, 2f)).toInt()
}

val Lang.ar get() = this == Lang.AR
val Lang.dir get() = if (this == Lang.AR) LayoutDirection.Rtl else LayoutDirection.Ltr

@Composable
@ReadOnlyComposable
fun tr(ar: String, en: String): String = if (LocalLang.current == Lang.AR) ar else en

@Composable
@ReadOnlyComposable
fun LText.t(): String = of(LocalLang.current == Lang.AR)

/** UI text that the administrator can rename (Admin → Texts). */
@Composable
@ReadOnlyComposable
fun ui(key: UiText): String {
    val o = LocalAppearance.current.texts[key.name]
    return (o?.takeUnless { it.isBlank } ?: key.default).of(LocalLang.current == Lang.AR)
}

object VT {
    val p: Palette @Composable @ReadOnlyComposable get() = LocalPalette.current
    val type: TypeScale @Composable @ReadOnlyComposable get() = LocalType.current
    val lang: Lang @Composable @ReadOnlyComposable get() = LocalLang.current
    val ar: Boolean @Composable @ReadOnlyComposable get() = LocalLang.current == Lang.AR
    val motion: MotionSpec @Composable @ReadOnlyComposable get() = LocalMotion.current
    val look: Appearance @Composable @ReadOnlyComposable get() = LocalAppearance.current
    val shape: RoundedCornerShape @Composable @ReadOnlyComposable get() = RoundedCornerShape(LocalAppearance.current.corner.dp)
    val shapeSm: RoundedCornerShape @Composable @ReadOnlyComposable get() = RoundedCornerShape((LocalAppearance.current.corner * 0.6f).dp)
    val compact: Boolean @Composable @ReadOnlyComposable get() = LocalAppearance.current.density == lab.vtriage.data.Density.COMPACT
    /** Landscape phones (height < 560dp): layouts switch to their short variants. */
    val short: Boolean @Composable @ReadOnlyComposable get() = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 560
}

@Immutable
class TypeScale(val family: FontFamily) {
    private val trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
    private fun s(size: TextUnit, w: FontWeight, lh: Float) = TextStyle(
        fontFamily = family, fontSize = size, fontWeight = w, lineHeight = (size.value * lh).sp, lineHeightStyle = trim,
    )
    val hero = s(44.sp, FontWeight.Bold, 1.2f)
    val display = s(34.sp, FontWeight.Bold, 1.25f)
    val question = s(30.sp, FontWeight.Bold, 1.35f)
    val title = s(22.sp, FontWeight.Bold, 1.35f)
    val heading = s(18.sp, FontWeight.Bold, 1.4f)
    val option = s(19.sp, FontWeight.Bold, 1.35f)
    val body = s(16.sp, FontWeight.Normal, 1.5f)
    val bodyStrong = s(16.sp, FontWeight.Bold, 1.5f)
    val label = s(14.sp, FontWeight.Bold, 1.4f)
    val caption = s(13.sp, FontWeight.Normal, 1.45f)
    val micro = s(12.sp, FontWeight.Bold, 1.3f)
    val number = s(40.sp, FontWeight.Bold, 1.1f)
}

object Fonts {
    /** Janna LT is used only if the owner-provided licensed files are present in assets (never committed). */
    fun load(context: Context): Pair<FontFamily, Boolean> {
        val files = runCatching { context.assets.list("licensed-fonts")?.toSet() }.getOrNull().orEmpty()
        val reg = "JannaLT-Regular.ttf"; val bold = "JannaLT-Bold.ttf"
        return if (reg in files && bold in files) {
            FontFamily(Font("licensed-fonts/$reg", context.assets, FontWeight.Normal), Font("licensed-fonts/$bold", context.assets, FontWeight.Bold)) to true
        } else FontFamily.SansSerif to false
    }
}

fun systemAnimationsOff(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

@Composable
fun VTheme(
    appearance: Appearance,
    lang: Lang,
    systemDark: Boolean,
    motion: MotionSpec,
    family: FontFamily,
    content: @Composable () -> Unit,
) {
    val palette = remember(appearance, systemDark) { Presets.palette(appearance, systemDark) }
    val type = remember(family) { TypeScale(family) }
    val d = LocalDensity.current
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalLang provides lang,
        LocalLayoutDirection provides lang.dir,
        LocalType provides type,
        LocalAppearance provides appearance,
        LocalMotion provides motion,
        LocalDensity provides Density(d.density, d.fontScale * appearance.fontScale.coerceIn(0.85f, 1.4f)),
        LocalTextSelectionColors provides TextSelectionColors(palette.primary, palette.primarySoft),
        content = content,
    )
}

/** Renameable UI strings. Keys are stable; admin overrides are stored by key name. */
enum class UiText(val default: LText) {
    START(LText("ابدأ فرز مريض", "Start triage")),
    START_HINT(LText("أسئلة ذكية تتغير حسب الإجابة", "Smart questions that adapt to each answer")),
    CRITICAL_NOW(LText("حالة حرجة الآن", "Critical now")),
    TODAY(LText("اليوم", "Today")),
    RECENT(LText("آخر الحالات", "Recent cases")),
    ROUTES(LText("المسارات", "Routes")),
    PROPOSED(LText("المسار المقترح", "Proposed route")),
    CONFIRM(LText("تأكيد التوجيه", "Confirm route")),
    CHANGE_ROUTE(LText("تغيير المسار", "Change route")),
    NEW_TRIAGE(LText("فرز جديد", "New triage")),
    CONTINUE(LText("متابعة", "Continue")),
    BACK(LText("رجوع", "Back")),
    CANCEL_TRIAGE(LText("إلغاء الفرز", "Cancel triage")),
    INSTRUCTIONS(LText("التعليمات", "Instructions")),
    PRECAUTIONS(LText("الاحتياطات", "Precautions")),
    WHY(LText("سبب التوجيه", "Why this route")),
    ANSWERS(LText("الإجابات", "Answers")),
    HISTORY(LText("السجل", "History")),
    REPORTS(LText("التقارير", "Reports")),
    ADMIN(LText("الإدارة", "Admin")),
    SETTINGS(LText("الإعدادات", "Settings")),
    NOT_APPROVED(LText("البروتوكول لم يُعتمد بعد من المنشأة — راجعه واعتمده من الإدارة", "Protocol not yet approved by the facility — review and approve in Admin")),
    SUPPORT_NOTE(LText("أداة مساندة لقرار ممرض الفرز ولا تغني عن تقديره السريري", "Supports the triage nurse's decision; never replaces clinical judgement")),
    EMPTY_RECENT(LText("لا توجد حالات اليوم بعد", "No cases yet today")),
}
