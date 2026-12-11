package lab.vtriage.slice

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import kotlinx.coroutines.runBlocking
import lab.vtriage.AppContainer
import lab.vtriage.Look
import lab.vtriage.Shots
import lab.vtriage.TestHost
import lab.vtriage.data.Dataset
import lab.vtriage.data.ReferenceEntity
import lab.vtriage.data.RoomState
import lab.vtriage.domain.policy.PolicyEngine
import lab.vtriage.domain.policy.RouteId
import lab.vtriage.domain.screening.Draft
import lab.vtriage.domain.screening.Mode
import lab.vtriage.feature.admin.AdminScreen
import lab.vtriage.feature.admin.BackupScreen
import lab.vtriage.feature.admin.EditorScreen
import lab.vtriage.feature.admin.VersionsScreen
import lab.vtriage.feature.content.InstructionsScreen
import lab.vtriage.feature.content.PpeScreen
import lab.vtriage.feature.more.OutbreakScreen
import lab.vtriage.feature.more.ReaderScreen
import lab.vtriage.feature.more.ReferencesScreen
import lab.vtriage.feature.more.SettingsScreen
import lab.vtriage.feature.records.AnalyticsScreen
import lab.vtriage.feature.records.ExportScreen
import lab.vtriage.feature.records.HistoryScreen
import lab.vtriage.feature.records.RecordDetailScreen
import lab.vtriage.feature.rooms.RoomDetailScreen
import lab.vtriage.feature.rooms.RoomsScreen
import lab.vtriage.feature.training.ScenarioScreen
import lab.vtriage.feature.training.Scenarios
import lab.vtriage.feature.training.TrainingResultScreen
import lab.vtriage.feature.training.TrainingScreen
import lab.vtriage.feature.training.scoreRun
import lab.vtriage.ui.chrome.ModeBadge
import lab.vtriage.ui.theme.Lang
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Seeded local data for scene captures: illustrative rooms, demo training records, one text reference. Synthetic only. */
object Seed {
    fun container(admin: Boolean = false): AppContainer = AppContainer(ApplicationProvider.getApplicationContext(), inMemory = true).also { c ->
        runBlocking {
            c.rooms.seedIllustrative()
            c.rooms.setState("G01", RoomState.AVAILABLE, null); c.rooms.setState("R01", RoomState.OCCUPIED, null)
            c.rooms.setState("I01", RoomState.CLEANING, "CLEANING_SCHEDULED"); c.rooms.setState("C01", RoomState.UNAVAILABLE, "MAINTENANCE")
            val pol = c.policies.demo()
            val eng = PolicyEngine(pol.pkg, pol.entity.hash)
            pol.pkg.expectedCases.forEachIndexed { i, ec ->
                val d = Draft("seed-$i", Mode.DEMO, pol.pkg.policyId, pol.entity.hash, System.currentTimeMillis() - 3_600_000L - i * 1_800_000L, SystemClock.elapsedRealtime() - 40_000 - i * 3000, 180, ec.answers, emptyMap())
                c.screening.finalize(d, eng.evaluate(ec.answers), SystemClock.elapsedRealtime(), pol.entity)
            }
            val f = File(c.context.filesDir, "references/seed.txt").apply { parentFile?.mkdirs(); writeText("Synthetic reference text for rendering tests.\nNot a clinical document.") }
            c.ops.references().insert(ReferenceEntity("ref-seed", "Synthetic reference (test)", "—", "—", "0".repeat(64), 1, "text/plain", "references/seed.txt", "IMPORTED_UNVERIFIED", 1_765_400_000_000, f.length()))
            if (admin) { c.admin.setPin("482916") }
        }
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = Shots.PHONE)
class SceneShots {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, look: Look = Look(), badge: ModeBadge = ModeBadge.CLINICAL_LOCKED, tags: List<String> = emptyList(), content: @Composable () -> Unit) {
        rule.setContent { TestHost(look, badge) { content() } }
        rule.waitForIdle()
        if (tags.isNotEmpty()) rule.waitUntil(5_000) { runCatching { rule.onNodeWithTag(tags.first(), useUnmergedTree = true).assertExists() }.isSuccess }
        tags.forEach { rule.onNodeWithTag(it, useUnmergedTree = true).assertExists() }
        rule.mainClock.advanceTimeBy(2_000); rule.waitForIdle() // settle entrance motion: capture the resting frame
        rule.onRoot().captureRoboImage("${Shots.dir}/scenes/$name.png")
    }

    @Test fun s08_ppe() { val c = Seed.container(); shot("s08_ppe_ar", badge = ModeBadge.DEMO, tags = listOf("ppe.figure", "ppe.ledger")) { PpeScreen(c, listOf("pc_alpha"), true) {} } }
    @Test fun s08_ppe_en_light() { val c = Seed.container(); shot("s08_ppe_en_light", Look(dark = false, lang = Lang.EN), ModeBadge.DEMO, listOf("ppe.ledger")) { PpeScreen(c, emptyList(), true) {} } }
    @Test fun s09_instructions() { val c = Seed.container(); shot("s09_instructions_ar", badge = ModeBadge.DEMO, tags = listOf("instr.routes", "instr.plane")) { InstructionsScreen(c, RouteId.RESPIRATORY, true) {} } }
    @Test fun s10_rooms() { val c = Seed.container(); shot("s10_rooms_ar", tags = listOf("rooms.plan", "rooms.legend")) { RoomsScreen(c, {}, {}) } }
    @Test fun s10_rooms_empty() { val c = AppContainer(ApplicationProvider.getApplicationContext(), inMemory = true); shot("s10_rooms_empty_en", Look(lang = Lang.EN)) { RoomsScreen(c, {}, {}) } }
    @Test fun s11_room() { val c = Seed.container(); shot("s11_room_ar", tags = listOf("room.plate", "room.events")) { RoomDetailScreen(c, "I01") {} } }
    @Test fun s12_history() { val c = Seed.container(); shot("s12_history_ar", tags = listOf("history.list")) { HistoryScreen(c, {}, { _, _ -> }, {}) } }
    @Test fun s13_detail() {
        val c = Seed.container(); val id = runBlocking { c.training.training().range(0, Long.MAX_VALUE).first { it.destination == "respiratory" }.id }
        shot("s13_detail_ar", tags = listOf("detail.summary", "detail.answers")) { RecordDetailScreen(c, Dataset.TRAINING, id) {} }
    }
    @Test fun s14_analytics() { val c = Seed.container(); shot("s14_analytics_ar", tags = listOf("analytics.bars", "analytics.figures")) { AnalyticsScreen(c, {}) { _, _, _ -> } } }
    @Test fun s14_analytics_en_light() { val c = Seed.container(); shot("s14_analytics_en_light", Look(dark = false, lang = Lang.EN), tags = listOf("analytics.bars")) { AnalyticsScreen(c, {}) { _, _, _ -> } } }
    @Test fun s15_export() { val c = Seed.container(); shot("s15_export_ar", tags = listOf("export.snapshot", "export.pdf")) { ExportScreen(c, Dataset.TRAINING, 0, Long.MAX_VALUE) {} } }
    @Test fun s16_outbreak() { val c = Seed.container(); shot("s16_outbreak_locked_ar") { OutbreakScreen(c) {} } }
    @Test fun s17_training() { val c = Seed.container(); shot("s17_training_ar", badge = ModeBadge.TRAINING, tags = listOf("training.scenarios")) { TrainingScreen(c, {}, {}) } }
    @Test fun s18_scenario() { val c = Seed.container(); shot("s18_scenario_ar", badge = ModeBadge.TRAINING, tags = listOf("scenario.card", "scenario.questions")) { ScenarioScreen(c, "TR-06", {}, {}) } }
    @Test fun s19_debrief() {
        val c = Seed.container()
        val id = runBlocking {
            val pol = c.policies.demo(); val eng = PolicyEngine(pol.pkg, pol.entity.hash); val s = Scenarios.byId("TR-06")!!
            val mine = s.truth + ("R1" to "no")  // the classic error: unknown recorded as "no"
            val r = scoreRun(eng, s, mine)
            c.training.training().insert(lab.vtriage.data.TrainingSessionEntity("run-1", "SCENARIO", s.id, 1, 2, 180, 50_000,
                kotlinx.serialization.json.JsonObject(mine.mapValues { kotlinx.serialization.json.JsonPrimitive(it.value) }).toString(),
                r.mine.urgent.name, r.mine.destination?.key, r.mine.score, r.mine.completeness.complete, r.points, r.max, pol.pkg.policyId, pol.entity.hash, "run-1"))
            "run-1"
        }
        shot("s19_debrief_ar", badge = ModeBadge.TRAINING, tags = listOf("debrief.score", "debrief.answers")) { TrainingResultScreen(c, id, {}, {}) }
    }
    @Test fun s20_references() { val c = Seed.container(); shot("s20_references_ar", tags = listOf("refs.list")) { ReferencesScreen(c, {}, {}) } }
    @Test fun s21_reader() { val c = Seed.container(); shot("s21_reader_text_en", Look(lang = Lang.EN), tags = listOf("reader.page")) { ReaderScreen(c, "ref-seed") {} } }
    @Test fun s22_admin_locked() { val c = Seed.container(); shot("s22_admin_setpin_ar", badge = ModeBadge.ADMIN, tags = listOf("admin.pin.pad")) { AdminScreen(c, {}, {}, {}, {}) } }
    @Test fun s22_admin_open() { val c = Seed.container(admin = true); shot("s22_admin_open_ar", badge = ModeBadge.ADMIN, tags = listOf("admin.audit", "admin.versions")) { AdminScreen(c, {}, {}, {}, {}) } }
    @Test fun s23_editor() {
        val c = Seed.container(admin = true)
        val id = runBlocking {
            val demo = c.policies.demo()
            c.ops.drafts().upsert(lab.vtriage.data.PolicyDraftEntity("d1", "Draft", demo.entity.id, demo.entity.payloadJson, 1L)); "d1"
        }
        shot("s23_editor_graph_ar", badge = ModeBadge.ADMIN, tags = listOf("editor.graph", "validation.report")) { EditorScreen(c, id, {}, {}) }
    }
    @Test fun s24_versions() { val c = Seed.container(admin = true); shot("s24_versions_ar", badge = ModeBadge.ADMIN, tags = listOf("versions.list", "versions.import")) { VersionsScreen(c) {} } }
    @Test fun s25_settings() { val c = Seed.container(); shot("s25_settings_ar", tags = listOf("settings.display", "settings.device")) { SettingsScreen(c) {} } }
    @Test fun s25_settings_en_light() { val c = Seed.container(); shot("s25_settings_en_light", Look(dark = false, lang = Lang.EN), tags = listOf("settings.display")) { SettingsScreen(c) {} } }
    @Test fun s26_backup() { val c = Seed.container(admin = true); shot("s26_backup_ar", badge = ModeBadge.ADMIN, tags = listOf("backup.passphrase", "backup.create")) { BackupScreen(c) {} } }
}
