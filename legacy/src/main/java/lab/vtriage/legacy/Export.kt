package lab.vtriage.legacy

import java.io.OutputStream
import java.util.Calendar
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class Stats(val total: Int, val byRoute: Map<String, Int>, val overridden: Int, val immediate: Int, val medianMs: Long?, val byHour: IntArray) {
    companion object {
        fun of(rows: List<Rec>): Stats {
            val d = rows.map { it.durationMs }.filter { it > 0 }.sorted()
            val hours = IntArray(24)
            val cal = Calendar.getInstance()
            rows.forEach { cal.timeInMillis = it.startedUtc; hours[cal.get(Calendar.HOUR_OF_DAY)]++ }
            return Stats(rows.size, rows.groupBy { it.routeId }.mapValues { it.value.size }, rows.count { it.overridden }, rows.count { it.immediate },
                if (d.isEmpty()) null else if (d.size % 2 == 1) d[d.size / 2] else (d[d.size / 2 - 1] + d[d.size / 2]) / 2, hours)
        }
    }
}

/** Same XLSX layout as the main app's Exporter (records + summary sheets, minimal OOXML with inline strings). */
object Xlsx {
    fun headers(ar: Boolean) = if (ar) listOf("رقم", "الوقت", "المدة (ث)", "المسار", "المقترح", "تم التغيير", "سبب التغيير", "فوري", "الاحتياطات", "ملاحظات", "إصدار البروتوكول", "الإجابات")
    else listOf("No.", "Time", "Duration (s)", "Route", "Proposed", "Changed", "Change reason", "Immediate", "Precautions", "Notes", "Protocol v", "Answers")

    fun cells(r: Rec, ar: Boolean): List<Any?> = listOf(
        r.sequence, Fmt.stamp(r.startedUtc), r.durationMs / 1000, if (ar) r.routeAr else r.routeEn, r.proposedId,
        if (r.overridden) (if (ar) "نعم" else "yes") else "", r.reason.orEmpty(), if (r.immediate) (if (ar) "نعم" else "yes") else "",
        r.precautions, r.flags.split("|").filter { it.isNotBlank() }.joinToString("; ") { it.split("~").let { p -> if (ar) p[0] else p.getOrElse(1) { p[0] } } },
        r.protocolVersion, r.answers().joinToString(" | ") { a -> (if (ar) a.qAr else a.qEn) + ": " + (if (ar) a.oAr else a.oEn).joinToString(", ") },
    )

    fun write(out: OutputStream, rows: List<Rec>, ar: Boolean, info: List<Pair<String, String>>) {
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
            put("xl/worksheets/sheet1.xml", sheet(listOf(headers(ar)) + rows.map { cells(it, ar) }, headerRow = true, rtl = ar))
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
}
