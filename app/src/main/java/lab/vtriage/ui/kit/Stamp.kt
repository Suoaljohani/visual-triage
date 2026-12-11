package lab.vtriage.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import lab.vtriage.ui.theme.Lang
import lab.vtriage.ui.theme.LocalLang
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import java.util.Locale

/**
 * One timestamp voice for every scene. Follows the in-app language (not the device locale), keeps
 * Western digits in both languages (DECISIONS: digits), and the device's local zone.
 */
object Stamp {
    fun formatter(lang: Lang, date: FormatStyle? = FormatStyle.MEDIUM, time: FormatStyle? = FormatStyle.SHORT): DateTimeFormatter {
        val base = when {
            date != null && time != null -> DateTimeFormatter.ofLocalizedDateTime(date, time)
            date != null -> DateTimeFormatter.ofLocalizedDate(date)
            else -> DateTimeFormatter.ofLocalizedTime(time ?: FormatStyle.SHORT)
        }
        val loc = if (lang == Lang.AR) Locale.forLanguageTag("ar") else Locale.UK
        return base.withLocale(loc).withDecimalStyle(DecimalStyle.STANDARD).withZone(ZoneId.systemDefault())
    }
    fun format(ms: Long, f: DateTimeFormatter): String = f.format(Instant.ofEpochMilli(ms))
}

@Composable
fun rememberStamp(date: FormatStyle? = FormatStyle.MEDIUM, time: FormatStyle? = FormatStyle.SHORT): (Long) -> String {
    val lang = LocalLang.current
    return remember(lang, date, time) { val f = Stamp.formatter(lang, date, time); { ms: Long -> Stamp.format(ms, f) } }
}
