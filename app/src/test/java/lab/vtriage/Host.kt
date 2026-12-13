package lab.vtriage

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import lab.vtriage.core.Starter
import lab.vtriage.core.TriageEngine
import lab.vtriage.data.Appearance
import lab.vtriage.data.Lang
import lab.vtriage.data.RouteState
import lab.vtriage.data.TriageRepo
import lab.vtriage.ui.kit.AppBackground
import lab.vtriage.ui.theme.Fonts
import lab.vtriage.ui.theme.MotionSpec
import lab.vtriage.ui.theme.VTheme

object Shots {
    const val PHONE = "w860dp-h400dp-land-xhdpi"
    const val TABLET = "w1280dp-h800dp-land-mdpi"
    val dir = System.getProperty("vtriage.shots") ?: "build/shots"
}

@Composable
fun Host(a: Appearance = Appearance(), lang: Lang = Lang.AR, motion: Boolean = false, content: @Composable () -> Unit) {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    VTheme(a, lang, true, MotionSpec(motion, 1f), Fonts.load(ctx).first) {
        Box(Modifier.fillMaxSize()) { AppBackground(); content() }
    }
}

/** Synthetic local data for captures (no real patients exist in this app). */
object Seed {
    fun container(records: Boolean = true): AppContainer = AppContainer(ApplicationProvider.getApplicationContext(), inMemory = true).also { c ->
        runBlocking {
            c.protocols.ensureSeeded()
            if (records) {
                val ap = c.protocols.activeNow()!!
                val eng = TriageEngine(ap.protocol)
                val paths = listOf(
                    mapOf("danger" to listOf("none"), "complaint" to listOf("resp"), "resp_severity" to listOf("yes"), "resp_isolation" to listOf("none")),
                    mapOf("danger" to listOf("chest")),
                    mapOf("danger" to listOf("none"), "complaint" to listOf("fever_rash")),
                    mapOf("danger" to listOf("none"), "complaint" to listOf("trauma"), "trauma_severity" to listOf("none"), "trauma_walk" to listOf("yes")),
                    mapOf("danger" to listOf("none"), "complaint" to listOf("pain"), "pain" to listOf("mild")),
                    mapOf("danger" to listOf("none"), "complaint" to listOf("pain"), "pain" to listOf("moderate")),
                    mapOf("danger" to listOf("none"), "complaint" to listOf("resp"), "resp_severity" to listOf("yes"), "resp_isolation" to listOf("none")),
                    mapOf("danger" to listOf("none"), "complaint" to listOf("minor"), "simple" to listOf("yes")),
                )
                val now = System.currentTimeMillis()
                paths.forEachIndexed { i, a ->
                    val e = eng.evaluate(a)
                    val final = if (i == 5) ap.protocol.route(Starter.FAST_TRACK)!! else e.route
                    c.triage.save(TriageRepo.newId(), maxOf(now - (paths.size - i) * 40_000L, c.triage.startOfToday() + (i + 1) * 1000L), 25_000L + i * 7_000L, ap.version, ap.protocol, e, a, final,
                        if (i == 5) "تقدير سريري من الممرض" else null)
                }
                c.status.set(Starter.RESPIRATORY, RouteState.BUSY)
                c.status.set(Starter.MINOR_TRAUMA, RouteState.CLOSED)
            }
        }
    }
}
