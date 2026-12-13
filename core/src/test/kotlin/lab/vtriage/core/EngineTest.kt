package lab.vtriage.core

import lab.vtriage.core.Kind
import lab.vtriage.core.LText
import lab.vtriage.core.OptionDef
import lab.vtriage.core.Protocol
import lab.vtriage.core.QuestionDef
import lab.vtriage.core.Severity
import lab.vtriage.core.Starter
import lab.vtriage.core.TriageEngine
import lab.vtriage.core.Validator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTest {
    private val p = Starter.protocol
    private val e = TriageEngine(p)
    private fun run(vararg a: Pair<String, List<String>>) = e.evaluate(a.toMap())

    @Test fun starterIsValid() {
        val f = Validator.check(p)
        assertTrue(f.joinToString { it.message.en }, f.none { it.severity == Severity.ERROR })
        assertTrue(f.joinToString { it.message.en }, f.isEmpty())
    }

    @Test fun noCovidOrTravelContent() {
        val text = Protocol.encode(p).lowercase()
        listOf("covid", "corona", "كورونا", "mers", "travel", "سفر", "camel", "إبل", "outbreak").forEach { assertFalse("found $it", it in text) }
    }

    @Test fun firstQuestionIsDangerSigns() {
        val r = run()
        assertEquals("danger", r.current)
        assertFalse(r.complete)
    }

    @Test fun anyDangerSignEndsAtCriticalImmediately() {
        val r = run("danger" to listOf("breathing"))
        assertTrue(r.complete); assertTrue(r.immediate)
        assertEquals(Starter.CRITICAL, r.route.id)
        assertTrue("resus" in r.precautions)
    }

    @Test fun noDangerLeadsToComplaint() {
        assertEquals("complaint", run("danger" to listOf("none")).current)
    }

    @Test fun respiratoryWithoutInfectionSignsGoesRespiratory() {
        val r = run("danger" to listOf("none"), "complaint" to listOf("resp"), "resp_severity" to listOf("yes"), "resp_isolation" to listOf("none"))
        assertTrue(r.complete)
        assertEquals(Starter.RESPIRATORY, r.route.id)
        assertTrue("mask" in r.precautions)
    }

    @Test fun respiratoryWithTbSignsGoesIsolationAirborne() {
        val r = run("danger" to listOf("none"), "complaint" to listOf("resp"), "resp_severity" to listOf("yes"), "resp_isolation" to listOf("tb"))
        assertEquals(Starter.ISOLATION, r.route.id)
        assertTrue("airborne" in r.precautions)
    }

    @Test fun cannotSpeakFullSentencesIsCritical() {
        val r = run("danger" to listOf("none"), "complaint" to listOf("resp"), "resp_severity" to listOf("no"))
        assertEquals(Starter.CRITICAL, r.route.id); assertTrue(r.immediate)
    }

    @Test fun unknownIsNotTreatedAsNegative() {
        val r = run("danger" to listOf("none"), "complaint" to listOf("resp"), "resp_severity" to listOf("unsure"))
        assertEquals(Starter.CRITICAL, r.route.id)
    }

    @Test fun feverRashGoesIsolationWithAirborneAndContact() {
        val r = run("danger" to listOf("none"), "complaint" to listOf("fever_rash"))
        assertTrue(r.complete)
        assertEquals(Starter.ISOLATION, r.route.id)
        assertTrue(r.precautions.containsAll(listOf("airborne", "contact")))
    }

    @Test fun walkingMinorInjuryGoesMinorTrauma() {
        val r = run("danger" to listOf("none"), "complaint" to listOf("trauma"), "trauma_severity" to listOf("none"), "trauma_walk" to listOf("yes"))
        assertEquals(Starter.MINOR_TRAUMA, r.route.id)
    }

    @Test fun mildPainGoesFastTrack() {
        assertEquals(Starter.FAST_TRACK, run("danger" to listOf("none"), "complaint" to listOf("pain"), "pain" to listOf("mild")).route.id)
    }

    @Test fun severeGiIsGeneralWithUrgentFlagAndContact() {
        val r = run("danger" to listOf("none"), "complaint" to listOf("gi"), "gi" to listOf("yes"))
        assertEquals(Starter.GENERAL, r.route.id)
        assertTrue(r.flags.isNotEmpty()); assertTrue("contact" in r.precautions)
    }

    @Test fun followUpsDependOnTheAnswer() {
        assertEquals("resp_severity", run("danger" to listOf("none"), "complaint" to listOf("resp")).current)
        assertEquals("trauma_severity", run("danger" to listOf("none"), "complaint" to listOf("trauma")).current)
        assertEquals("simple", run("danger" to listOf("none"), "complaint" to listOf("minor")).current)
    }

    @Test fun changingAnEarlierAnswerPrunesStaleFollowUps() {
        val a = mapOf("danger" to listOf("none"), "complaint" to listOf("resp"), "resp_severity" to listOf("yes"))
        val changed = e.prune(a + ("complaint" to listOf("pain")))
        assertNull(changed["resp_severity"])
        assertEquals("pain", e.evaluate(changed).current)
    }

    @Test fun exclusiveOptionClearsOthersAndViceVersa() {
        var sel = e.toggle(emptyMap(), "danger", "breathing")
        sel = e.toggle(mapOf("danger" to sel), "danger", "chest")
        assertEquals(listOf("breathing", "chest"), sel)
        sel = e.toggle(mapOf("danger" to sel), "danger", "none")
        assertEquals(listOf("none"), sel)
        sel = e.toggle(mapOf("danger" to sel), "danger", "seizure")
        assertEquals(listOf("seizure"), sel)
    }

    @Test fun disabledRouteIsNeverProposed() {
        val d = p.copy(routes = p.routes.map { if (it.id == Starter.FAST_TRACK) it.copy(enabled = false) else it })
        val r = TriageEngine(d).evaluate(mapOf("danger" to listOf("none"), "complaint" to listOf("pain"), "pain" to listOf("mild")))
        assertEquals(Starter.GENERAL, r.route.id)
    }

    @Test fun highestPriorityRouteWins() {
        val q = QuestionDef("m", LText("m", "m"), kind = Kind.MULTI, options = listOf(
            OptionDef("a", LText("a", "a"), route = Starter.FAST_TRACK), OptionDef("b", LText("b", "b"), route = Starter.ISOLATION)))
        val d = p.copy(questions = listOf(q), entry = listOf("m"))
        assertEquals(Starter.ISOLATION, TriageEngine(d).evaluate(mapOf("m" to listOf("a", "b"))).route.id)
    }

    @Test fun validatorCatchesLoopsAndBrokenReferences() {
        val a = QuestionDef("a", LText("a", "a"), options = listOf(OptionDef("x", LText("x", "x"), next = listOf("b")), OptionDef("y", LText("y", "y"), route = "nope")))
        val b = QuestionDef("b", LText("b", "b"), options = listOf(OptionDef("x", LText("x", "x"), next = listOf("a")), OptionDef("z", LText("z", "z"), next = listOf("ghost"))))
        val f = Validator.check(p.copy(questions = listOf(a, b), entry = listOf("a")))
        val en = f.map { it.message.en }
        assertTrue(en.toString(), en.any { "loop" in it })
        assertTrue(en.any { "missing route" in it })
        assertTrue(en.any { "missing question" in it })
        assertFalse(Validator.publishable(p.copy(questions = listOf(a, b), entry = listOf("a"))))
    }

    @Test fun jsonRoundTrip() {
        assertEquals(p, Protocol.decode(Protocol.encode(p, pretty = true)))
    }
}
