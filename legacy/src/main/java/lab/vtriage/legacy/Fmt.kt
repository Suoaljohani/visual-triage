package lab.vtriage.legacy

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Western digits everywhere (as in the main app), local time zone. */
object Fmt {
    private val hm = SimpleDateFormat("HH:mm", Locale.ENGLISH)
    private val dayHm = SimpleDateFormat("dd/MM HH:mm", Locale.ENGLISH)
    private val full = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ENGLISH)
    private val file = SimpleDateFormat("yyyyMMdd-HHmm", Locale.ENGLISH)
    fun time(t: Long): String = hm.format(Date(t))
    fun dayTime(t: Long): String = dayHm.format(Date(t))
    fun stamp(t: Long): String = full.format(Date(t))
    fun fileStamp(t: Long): String = file.format(Date(t))
    fun dur(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return String.format(Locale.ENGLISH, "%d:%02d", s / 60, s % 60) }
    fun dateLong(t: Long, ar: Boolean): String = SimpleDateFormat("EEEE d MMMM", if (ar) Locale("ar") else Locale.ENGLISH).format(Date(t))
        .let { if (ar) it.map { c -> if (c in '٠'..'٩') '0' + (c - '٠') else c }.joinToString("") else it }
}
