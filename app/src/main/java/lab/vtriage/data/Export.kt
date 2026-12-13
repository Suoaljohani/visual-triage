package lab.vtriage.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Summary numbers for a set of records (reports screen and exports). */
data class Stats(
    val total: Int,
    val byRoute: Map<String, Int>,
    val overridden: Int,
    val immediate: Int,
    val medianDurationMs: Long?,
    val byHour: IntArray,
) {
    companion object {
        fun of(rows: List<TriageEntity>): Stats {
            val d = rows.map { it.durationMs }.filter { it > 0 }.sorted()
            val hours = IntArray(24)
            rows.forEach { r ->
                val h = Instant.ofEpochMilli(r.startedUtc).atOffset(ZoneOffset.ofTotalSeconds(r.zoneOffsetMin * 60)).hour
                hours[h]++
            }
            return Stats(
                rows.size, rows.groupingBy { it.routeId }.eachCount(), rows.count { it.overridden }, rows.count { it.immediate },
                if (d.isEmpty()) null else if (d.size % 2 == 1) d[d.size / 2] else (d[d.size / 2 - 1] + d[d.size / 2]) / 2, hours,
            )
        }
    }
}

object Exporter {
    private val stamp: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    fun local(utc: Long, offsetMin: Int): String = Instant.ofEpochMilli(utc).atOffset(ZoneOffset.ofTotalSeconds(offsetMin * 60)).format(stamp)

    fun headers(ar: Boolean) = if (ar) listOf("رقم", "الوقت", "المدة (ث)", "المسار", "المقترح", "تم التغيير", "سبب التغيير", "فوري", "الاحتياطات", "ملاحظات", "إصدار البروتوكول", "الإجابات")
    else listOf("No.", "Time", "Duration (s)", "Route", "Proposed", "Changed", "Change reason", "Immediate", "Precautions", "Notes", "Protocol v", "Answers")

    fun cells(r: TriageEntity, ar: Boolean, answers: List<AnswerSnap>): List<Any?> = listOf(
        r.sequence, local(r.startedUtc, r.zoneOffsetMin), r.durationMs / 1000, if (ar) r.routeNameAr else r.routeNameEn, r.proposedRouteId,
        if (r.overridden) (if (ar) "نعم" else "yes") else "", r.overrideReason.orEmpty(), if (r.immediate) (if (ar) "نعم" else "yes") else "",
        r.precautions, r.flags.split("|").filter { it.isNotBlank() }.joinToString("; ") { it.split("~").let { p -> if (ar) p[0] else p.getOrElse(1) { p[0] } } },
        r.protocolVersion, answers.joinToString(" | ") { a -> (if (ar) a.qAr else a.qEn) + ": " + (if (ar) a.oAr else a.oEn).joinToString(", ") },
    )

    // ------------------------------------------------------------------ XLSX (minimal OOXML, inline strings)
    fun writeXlsx(out: OutputStream, rows: List<TriageEntity>, ar: Boolean, answers: (TriageEntity) -> List<AnswerSnap>, info: List<Pair<String, String>>) {
        ZipOutputStream(out).use { z ->
            fun put(name: String, body: String) { z.putNextEntry(ZipEntry(name)); z.write(body.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            put("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/></Types>""")
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            put("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Records" sheetId="1" r:id="rId1"/><sheet name="Summary" sheetId="2" r:id="rId2"/></sheets></workbook>""")
            put("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/><Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
            put("xl/styles.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts><fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border/></borders><cellStyleXfs count="1"><xf/></cellStyleXfs><cellXfs count="2"><xf fontId="0"/><xf fontId="1" applyFont="1"/></cellXfs></styleSheet>""")
            put("xl/worksheets/sheet1.xml", sheet(listOf(headers(ar)) + rows.map { cells(it, ar, answers(it)) }, headerRow = true, rtl = ar))
            put("xl/worksheets/sheet2.xml", sheet(info.map { listOf(it.first, it.second) }, headerRow = false, rtl = ar))
        }
    }

    private fun col(i: Int): String { var n = i + 1; val sb = StringBuilder(); while (n > 0) { val m = (n - 1) % 26; sb.insert(0, ('A' + m)); n = (n - 1) / 26 }; return sb.toString() }
    fun xml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        .filter { it == '\t' || it == '\n' || it == '\r' || it >= ' ' }

    private fun sheet(rows: List<List<Any?>>, headerRow: Boolean, rtl: Boolean): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        if (rtl) append("""<sheetViews><sheetView rightToLeft="1" workbookViewId="0"/></sheetViews>""")
        append("<sheetData>")
        rows.forEachIndexed { ri, r ->
            append("<row r=\"${ri + 1}\">")
            r.forEachIndexed { ci, v ->
                val ref = "${col(ci)}${ri + 1}"; val st = if (headerRow && ri == 0) " s=\"1\"" else ""
                when (v) {
                    null -> {}
                    is Number -> append("<c r=\"$ref\"$st><v>$v</v></c>")
                    else -> append("<c r=\"$ref\" t=\"inlineStr\"$st><is><t xml:space=\"preserve\">${xml(v.toString())}</t></is></c>")
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    // ------------------------------------------------------------------ PDF (A4 landscape, real text via StaticLayout)
    fun writePdf(
        context: Context, out: OutputStream, rows: List<TriageEntity>, ar: Boolean, title: String, info: List<Pair<String, String>>,
        summary: List<Triple<String, Int, Long>>,
    ) {
        val tf = runCatching { Typeface.createFromAsset(context.assets, "licensed-fonts/JannaLT-Regular.ttf") }.getOrDefault(Typeface.SANS_SERIF)
        val tfb = runCatching { Typeface.createFromAsset(context.assets, "licensed-fonts/JannaLT-Bold.ttf") }.getOrDefault(Typeface.DEFAULT_BOLD)
        val w = 842; val h = 595; val m = 36f
        val align = if (ar) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
        val doc = PdfDocument()
        val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = 9f; color = Color.rgb(20, 24, 28) }
        val bold = TextPaint(body).apply { typeface = tfb }
        val head = TextPaint(bold).apply { textSize = 17f }
        val rule = Paint().apply { color = Color.rgb(205, 210, 215); strokeWidth = 0.6f }
        val hd = listOf(0, 1, 2, 3, 5, 6, 8, 10)  // columns printed in PDF (answers go to XLSX)
        val widths = floatArrayOf(34f, 92f, 52f, 110f, 48f, 150f, 200f, 48f)
        val scale = (w - 2 * m) / widths.sum(); for (i in widths.indices) widths[i] *= scale
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        fun text(c: android.graphics.Canvas, s: String, x: Float, yy: Float, width: Float, p: TextPaint): Float {
            val l = StaticLayout.Builder.obtain(s, 0, s.length, p, width.toInt().coerceAtLeast(10)).setAlignment(align).setMaxLines(3).build()
            c.save(); c.translate(x, yy); l.draw(c); c.restore(); return l.height.toFloat()
        }
        fun colX(i: Int): Float { var x = 0f; for (k in 0 until i) x += widths[k]; return if (ar) w - m - x - widths[i] else m + x }
        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            val pg = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create()); page = pg
            val c = pg.canvas
            y = m
            y += text(c, title, m, y, w - 2 * m, head) + 4
            if (pageNo == 1) {
                info.forEach { (k, v) -> y += text(c, "$k: $v", m, y, w - 2 * m, body) + 1 }
                y += 8
                summary.forEach { (name, n, color) ->
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toInt() }
                    val bx = if (ar) w - m - 10f else m
                    c.drawRoundRect(bx, y + 2, bx + 10f, y + 12, 2f, 2f, p)
                    text(c, "$name  —  $n", if (ar) m else m + 16f, y, w - 2 * m - 16f, bold); y += 15
                }
                y += 10
            }
            hd.forEachIndexed { i, ci -> text(c, headers(ar)[ci], colX(i), y, widths[i] - 4, bold) }
            y += 14; c.drawLine(m, y, w - m, y, rule); y += 4
        }
        newPage()
        if (rows.isEmpty()) text(page!!.canvas, if (ar) "لا توجد سجلات في الفترة المحددة" else "No records in the selected range.", m, y, w - 2 * m, body)
        rows.forEach { r ->
            if (y > h - m - 24) newPage()
            val c = page!!.canvas
            val cells = cells(r, ar, emptyList())
            var rowH = 0f
            hd.forEachIndexed { i, ci -> rowH = maxOf(rowH, text(c, cells[ci]?.toString().orEmpty().ifBlank { "—" }, colX(i), y, widths[i] - 4, body)) }
            y += rowH + 3; c.drawLine(m, y, w - m, y, rule); y += 3
        }
        page?.let { doc.finishPage(it) }
        doc.writeTo(out); doc.close()
    }
}
