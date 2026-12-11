package lab.vtriage.design

import lab.vtriage.Shots
import lab.vtriage.ui.passport.Passport
import lab.vtriage.ui.passport.Passports
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The registry and the source must agree in both directions, and the JSON export is regenerated from the
 * registry on every run (it is never hand-edited).
 */
class PassportRegistryTest {
    private val src = File("src/main/java").also { require(it.isDirectory) { "run from the app module" } }
    private val tagRx = Regex("""passport\("([^"$]+)(\$?)""")

    /** (tag or dynamic prefix, isDynamic) for every Modifier.passport(...) call in the app source. */
    private fun usedTags(): Set<Pair<String, Boolean>> = src.walkTopDown().filter { it.extension == "kt" && it.name != "Passports.kt" }
        .flatMap { f -> tagRx.findAll(f.readText()).map { it.groupValues[1] to it.groupValues[2].isNotEmpty() } }.toSet()

    @Test fun everyTagInSourceHasAPassport() {
        val missing = usedTags().filter { (t, dyn) -> if (dyn) Passports.all.none { it.dynamic && it.id == t } else Passports.resolve(t) == null }
        assertTrue("tags without a passport: $missing", missing.isEmpty())
    }

    @Test fun everyPassportIsUsed() {
        val used = usedTags().map { it.first }.toSet()
        val unused = Passports.all.filter { it.id !in used }.map { it.id }
        assertTrue("passports never used in source (remove or wire up): $unused", unused.isEmpty())
    }

    @Test fun idsUniqueAndEveryParentResolves() {
        assertEquals(Passports.all.size, Passports.all.map { it.id }.toSet().size)
        val known = Passports.all.map { it.id }.toSet() + Passports.all.map { it.scene } + setOf("root", "header.start", "header.end", "screening", "result", "home")
        val orphans = Passports.all.filter { it.parent !in known }.map { "${it.id}→${it.parent}" }
        assertTrue("unresolved parents: $orphans", orphans.isEmpty())
    }

    @Test fun motionStaysWithinContract() {
        Passports.all.forEach { p ->
            val m = p.motion ?: p.family.motion
            assertTrue("${p.id} exceeds 900ms", m.durationMs <= 900)
            assertTrue("${p.id} pulses", m.pulseCount <= 2)
            assertTrue("${p.id} lacks a reduced-motion rule", m.reduced.isNotBlank())
        }
        // emergency content is never delayed
        Passports.all.filter { it.family == lab.vtriage.ui.passport.Family.EMERGENCY }.forEach { assertEquals(0, (it.motion ?: it.family.motion).durationMs) }
    }

    @Test fun exportJson() {
        val out = File(Shots.dir).parentFile.resolve("passports.json")
        out.parentFile.mkdirs()
        out.writeText(toJson(Passports.all))
        assertTrue(out.length() > 0)
    }

    private fun q(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
    private fun toJson(list: List<Passport>): String = buildString {
        append("{\n  \"generatedBy\": \"PassportRegistryTest (from lab.vtriage.ui.passport.Passports)\",\n")
        append("  \"note\": \"design values, not measurements\",\n  \"families\": {\n")
        append(lab.vtriage.ui.passport.Family.entries.joinToString(",\n") { f ->
            val m = f.motion
            "    ${q(f.name)}: {\"role\": ${q(f.role)}, \"material\": ${q(f.material)}, \"light\": ${q(f.light)}, \"minTouchDp\": ${f.minTouchDp ?: "null"}, \"rtl\": ${q(f.rtl)}, " +
                "\"motion\": {\"trigger\": ${q(m.trigger)}, \"durationMs\": ${m.durationMs}, \"curve\": ${m.curve.bezier}, \"property\": ${q(m.property)}, \"from\": ${q(m.from)}, \"to\": ${q(m.to)}, " +
                "\"pulseCount\": ${m.pulseCount}, \"interruption\": ${q(m.interruption)}, \"reduced\": ${q(m.reduced)}}}"
        })
        append("\n  },\n  \"elements\": [\n")
        append(list.joinToString(",\n") { p ->
            val m = p.motion
            "    {\"id\": ${q(p.id)}, \"dynamic\": ${p.dynamic}, \"scene\": ${q(p.scene)}, \"family\": ${q(p.family.name)}, \"parent\": ${q(p.parent)}, \"relation\": ${q(p.relation)}, " +
                "\"reason\": ${q(p.reason)}, \"semantics\": ${q(p.semantics)}" +
                (if (m != null) ", \"motionOverride\": {\"trigger\": ${q(m.trigger)}, \"durationMs\": ${m.durationMs}, \"curve\": ${m.curve.bezier}, \"property\": ${q(m.property)}, \"from\": ${q(m.from)}, \"to\": ${q(m.to)}, \"reduced\": ${q(m.reduced)}}" else "") + "}"
        })
        append("\n  ]\n}\n")
    }
}
