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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class Dataset { CLINICAL, TRAINING }

/** One exported / listed record. Contains no patient identifiers (none are ever collected). */
data class RecordRow(
    val id: String,
    val dataset: Dataset,
    val kind: String,              // CONFIRMED | INCOMPLETE_CONFIRMED | DEMO_SCREENING | SCENARIO …
    val startedUtc: Long,
    val zoneOffsetMin: Int,
    val elapsedMs: Long,
    val urgent: String?,
    val destination: String?,
    val score: Int?,
    val complete: Boolean,
    val policyId: String,
    val policyHash: String,
    val rubric: String?,
)

data class Aggregates(
    val total: Int,
    val byDestination: Map<String?, Int>,   // null key = no destination
    val escalate: Int,
    val indeterminateUrgent: Int,
    val incomplete: Int,
    val medianElapsedMs: Long?,
) {
    companion object {
        fun of(rows: List<RecordRow>): Aggregates {
            val el = rows.map { it.elapsedMs }.filter { it > 0 }.sorted()
            return Aggregates(
                rows.size, rows.groupingBy { it.destination }.eachCount(), rows.count { it.urgent == "ESCALATE" },
                rows.count { it.urgent == "INDETERMINATE" }, rows.count { !it.complete },
                if (el.isEmpty()) null else if (el.size % 2 == 1) el[el.size / 2] else (el[el.size / 2 - 1] + el[el.size / 2]) / 2,
            )
        }
    }
}

class RecordsRepo(private val ops: OpsDb, private val training: TrainingDb) {
    fun observe(ds: Dataset, from: Long, to: Long): Flow<List<RecordRow>> = when (ds) {
        Dataset.CLINICAL -> ops.sessions().observeRange(from, to).map { s -> clinicalRows(s) }
        Dataset.TRAINING -> training.training().observeRange(from, to).map { t -> t.map(::trainingRow) }
    }

    suspend fun rows(ds: Dataset, from: Long, to: Long): List<RecordRow> = when (ds) {
        Dataset.CLINICAL -> clinicalRows(ops.sessions().range(from, to))
        Dataset.TRAINING -> training.training().range(from, to).map(::trainingRow)
    }

    private suspend fun clinicalRows(s: List<SessionEntity>): List<RecordRow> {
        if (s.isEmpty()) return emptyList()
        val res = s.map { it.id }.chunked(500).flatMap { ops.sessions().results(it) }.associateBy { it.sessionId }
        return s.map { e ->
            val r = res[e.id]
            RecordRow(e.id, Dataset.CLINICAL, e.status, e.startedUtc, e.zoneOffsetMin, e.elapsedMs, r?.urgent, r?.destination, r?.score, r?.complete ?: false, e.policyId, e.policyHash, null)
        }
    }

    private fun trainingRow(t: TrainingSessionEntity) = RecordRow(
        t.id, Dataset.TRAINING, t.kind, t.startedUtc, t.zoneOffsetMin, t.elapsedMs, t.urgent, t.destination, t.score, t.complete, t.policyId, t.policyHash,
        if (t.rubricPoints != null && t.rubricMax != null) "${t.rubricPoints}/${t.rubricMax}" else null,
    )
}

/** Filter snapshot written into every export (what was exported, from which store, when, by which build). */
data class ExportSnapshot(val dataset: Dataset, val fromUtc: Long, val toUtc: Long, val generatedUtc: Long, val appVersion: String, val rows: Int, val policyHashes: Set<String>)

object Exporter {
    private val iso: DateTimeFormatter = DateTimeFormatter.ISO_OFFSET_DATE_TIME
    fun local(utc: Long, offsetMin: Int): String = Instant.ofEpochMilli(utc).atOffset(ZoneOffset.ofTotalSeconds(offsetMin * 60)).format(iso)
    fun utc(utc: Long): String = Instant.ofEpochMilli(utc).atOffset(ZoneOffset.UTC).format(iso)

    val headers = listOf("record", "dataset", "kind", "started_local", "elapsed_s", "urgent", "destination", "score", "complete", "policy_id", "policy_hash12", "rubric")

    fun cells(r: RecordRow): List<Any?> = listOf(
        r.id.take(8), r.dataset.name, r.kind, local(r.startedUtc, r.zoneOffsetMin), r.elapsedMs / 1000, r.urgent ?: "", r.destination ?: "NONE",
        r.score, if (r.complete) "yes" else "no", r.policyId, r.policyHash.take(12), r.rubric ?: "",
    )

    fun snapshotLines(s: ExportSnapshot): List<Pair<String, String>> = listOf(
        "dataset" to s.dataset.name + if (s.dataset == Dataset.TRAINING) " (training/demo — fictional, never clinical)" else " (operational)",
        "from_utc" to utc(s.fromUtc), "to_utc" to utc(s.toUtc), "generated_utc" to utc(s.generatedUtc),
        "app_version" to s.appVersion, "rows" to s.rows.toString(), "policy_hashes" to s.policyHashes.joinToString(" ") { it.take(12) }.ifBlank { "—" },
        "identifiers" to "none collected (no patient identifiers exist in this app)",
    )

    // ------------------------------------------------------------------ XLSX (minimal OOXML, inline strings)
    fun writeXlsx(out: OutputStream, rows: List<RecordRow>, snap: ExportSnapshot) {
        ZipOutputStream(out).use { z ->
            fun put(name: String, body: String) { z.putNextEntry(ZipEntry(name)); z.write(body.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            put("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/></Types>""")
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            put("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Records" sheetId="1" r:id="rId1"/><sheet name="Filter" sheetId="2" r:id="rId2"/></sheets></workbook>""")
            put("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/><Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
            put("xl/styles.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts><fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border/></borders><cellStyleXfs count="1"><xf/></cellStyleXfs><cellXfs count="2"><xf fontId="0"/><xf fontId="1" applyFont="1"/></cellXfs></styleSheet>""")
            put("xl/worksheets/sheet1.xml", sheet(listOf(headers) + rows.map(::cells), headerRow = true))
            put("xl/worksheets/sheet2.xml", sheet(snapshotLines(snap).map { listOf(it.first, it.second) }, headerRow = false))
        }
    }

    private fun col(i: Int): String { var n = i + 1; val sb = StringBuilder(); while (n > 0) { val m = (n - 1) % 26; sb.insert(0, ('A' + m)); n = (n - 1) / 26 }; return sb.toString() }
    fun xml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        .filter { it == '\t' || it == '\n' || it == '\r' || it >= ' ' }

    private fun sheet(rows: List<List<Any?>>, headerRow: Boolean): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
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
    fun writePdf(context: Context, out: OutputStream, rows: List<RecordRow>, snap: ExportSnapshot, title: String) {
        val tf = runCatching { Typeface.createFromAsset(context.assets, "licensed-fonts/JannaLT-Regular.ttf") }.getOrDefault(Typeface.SANS_SERIF)
        val tfb = runCatching { Typeface.createFromAsset(context.assets, "licensed-fonts/JannaLT-Bold.ttf") }.getOrDefault(Typeface.DEFAULT_BOLD)
        val w = 842; val h = 595; val m = 36f
        val doc = PdfDocument()
        val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = 8.5f; color = Color.rgb(20, 24, 28) }
        val bold = TextPaint(body).apply { typeface = tfb }
        val head = TextPaint(bold).apply { textSize = 15f }
        val rule = Paint().apply { color = Color.rgb(200, 205, 210); strokeWidth = 0.6f }
        val widths = floatArrayOf(52f, 58f, 92f, 118f, 44f, 72f, 74f, 36f, 46f, 100f, 76f, 2f)
        val scale = (w - 2 * m) / widths.sum(); for (i in widths.indices) widths[i] *= scale
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        fun text(c: android.graphics.Canvas, s: String, x: Float, yy: Float, width: Float, p: TextPaint): Float {
            val l = StaticLayout.Builder.obtain(s, 0, s.length, p, width.toInt().coerceAtLeast(10)).setAlignment(Layout.Alignment.ALIGN_NORMAL).setMaxLines(3).build()
            c.save(); c.translate(x, yy); l.draw(c); c.restore(); return l.height.toFloat()
        }
        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            val pg = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create()); page = pg
            val c = pg.canvas
            y = m
            y += text(c, title, m, y, w - 2 * m, head) + 4
            if (snap.dataset == Dataset.TRAINING) y += text(c, "TRAINING / DEMO DATA — FICTIONAL — NOT A CLINICAL RECORD", m, y, w - 2 * m, bold) + 2
            y += text(c, "Page $pageNo · generated ${utc(snap.generatedUtc)} · ${snap.appVersion}", m, y, w - 2 * m, body) + 8
            if (pageNo == 1) {
                snapshotLines(snap).forEach { (k, v) -> text(c, k, m, y, 110f, bold); y += text(c, v, m + 110f, y, w - 2 * m - 110f, body) + 1 }
                y += 8
            }
            var x = m
            headers.forEachIndexed { i, hd -> text(c, hd, x, y, widths[i] - 4, bold); x += widths[i] }
            y += 14; c.drawLine(m, y, w - m, y, rule); y += 4
        }
        newPage()
        if (rows.isEmpty()) text(page!!.canvas, "No records in the selected range.", m, y, w - 2 * m, body)
        rows.forEach { r ->
            if (y > h - m - 24) newPage()
            val c = page!!.canvas
            var x = m; var rowH = 0f
            cells(r).forEachIndexed { i, v -> rowH = maxOf(rowH, text(c, v?.toString() ?: "—", x, y, widths[i] - 4, body)); x += widths[i] }
            y += rowH + 3; c.drawLine(m, y, w - m, y, rule); y += 3
        }
        page?.let { doc.finishPage(it) }
        doc.writeTo(out); doc.close()
    }
}
