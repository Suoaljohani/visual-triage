package lab.vtriage.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExporterTest {
    private val rows = listOf(RecordRow("abcdef123456", Dataset.TRAINING, "DEMO_SCREENING", 1_700_000_000_000, 180, 42_000, "NONE_IDENTIFIED", "respiratory", 9, true, "DEMO", "0123456789abcdef", null),
        RecordRow("zz<&>\"", Dataset.TRAINING, "SCENARIO", 1_700_000_100_000, 180, 0, "INDETERMINATE", null, null, false, "DEMO", "ff", "3/9"))
    private val snap = ExportSnapshot(Dataset.TRAINING, 0, 1, 2, "t", rows.size, setOf("0123456789abcdef"))

    @Test fun xlsx_is_a_well_formed_ooxml_package() {
        val out = ByteArrayOutputStream(); Exporter.writeXlsx(out, rows, snap)
        val parts = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { z -> generateSequence { z.nextEntry }.forEach { parts[it.name] = z.readBytes() } }
        assertTrue(parts.keys.containsAll(listOf("[Content_Types].xml", "_rels/.rels", "xl/workbook.xml", "xl/worksheets/sheet1.xml", "xl/worksheets/sheet2.xml", "xl/styles.xml")))
        val db = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder()
        parts.filterKeys { it.endsWith(".xml") || it.endsWith(".rels") }.forEach { (_, b) -> db.parse(ByteArrayInputStream(b)) }   // throws if malformed
        val sheet = db.parse(ByteArrayInputStream(parts.getValue("xl/worksheets/sheet1.xml")))
        assertEquals(rows.size + 1, sheet.getElementsByTagName("row").length)
        assertTrue(String(parts.getValue("xl/worksheets/sheet2.xml")).contains("training/demo"))
    }

    @Test fun aggregates_are_computed_not_invented() {
        val a = Aggregates.of(rows)
        assertEquals(2, a.total); assertEquals(1, a.byDestination[null]); assertEquals(1, a.incomplete); assertEquals(42_000L, a.medianElapsedMs)
        assertEquals(0, Aggregates.of(emptyList()).total)
    }
}
