package lab.vtriage.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowTest {
    private val f = TriageFlow(Starter.protocol)
    private fun s() = f.start("t", 0)

    @Test fun multiWaitsForContinueThenFollowUpAppears() {
        var s = f.choose(s(), "danger", "none")
        assertEquals(Stage.QUESTIONS, s.stage)
        assertEquals("danger", f.evaluate(s).current)
        s = f.commitMulti(s, "danger")
        assertEquals("complaint", f.evaluate(s).current)
    }

    @Test fun dangerOptionCommitsAndEndsAtOnce() {
        val danger = Starter.protocol.question("danger")!!.options.first { it.route == Starter.CRITICAL }
        val s = f.choose(s(), "danger", danger.id)
        assertEquals(Stage.RESULT, s.stage)
        assertEquals(Starter.CRITICAL, f.finalRoute(s).id)
    }

    @Test fun criticalNowSkipsQuestionsAndBackReturnsToThem() {
        val s = f.criticalNow("t", 0)!!
        assertEquals(Stage.RESULT, s.stage)
        assertEquals(Starter.CRITICAL, f.finalRoute(s).id)
        val b = f.back(s)!!
        assertEquals(Stage.QUESTIONS, b.stage)
        assertNull(b.forcedRoute)
    }

    @Test fun backKeepsPreviousAnswerHighlightedAndNullLeaves() {
        var s = f.commitMulti(f.choose(s(), "danger", "none"), "danger")
        s = f.choose(s, "complaint", "pain")
        val b = f.back(s)!!
        assertEquals("complaint", f.evaluate(b).current)
        assertEquals(listOf("pain"), b.pending["complaint"])
        assertNull(f.back(f.start("t", 0)))
    }

    @Test fun overrideAndClear() {
        var s = f.commitMulti(f.choose(s(), "danger", "none"), "danger")
        s = f.choose(s, "complaint", "pain"); s = f.choose(s, "pain", "mild")
        assertEquals(Stage.RESULT, s.stage)
        val o = f.override(s, Starter.GENERAL, "reason")
        assertEquals(Starter.GENERAL, f.finalRoute(o).id)
        assertTrue(f.finalRoute(f.clearOverride(o)).id != Starter.GENERAL || f.evaluate(s).route.id == Starter.GENERAL)
    }
}
