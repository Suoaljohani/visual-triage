package lab.vtriage.feature

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import lab.vtriage.AppContainer
import lab.vtriage.R0
import lab.vtriage.data.Dataset
import lab.vtriage.domain.policy.RouteId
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
import lab.vtriage.feature.training.TrainingResultScreen
import lab.vtriage.feature.training.TrainingScreen

/** S08–S26. Every route here is a real scene; the transition graph is documented in design/TRANSITIONS.md. */
fun NavGraphBuilder.featureGraph(nav: NavHostController, c: AppContainer) {
    val back: () -> Unit = { nav.popBackStack() }
    val opt = { name: String -> navArgument(name) { type = NavType.StringType; nullable = true; defaultValue = null } }
    composable(R0.PPE, listOf(opt("prec"), opt("demo"))) { e ->
        PpeScreen(c, e.arguments?.getString("prec")?.split(',')?.filter { it.isNotBlank() }.orEmpty(), e.arguments?.getString("demo") == "true", back)
    }
    composable(R0.INSTR, listOf(opt("route"), opt("demo"))) { e ->
        InstructionsScreen(c, RouteId.of(e.arguments?.getString("route")), e.arguments?.getString("demo") == "true", back)
    }
    composable(R0.ROOMS) { RoomsScreen(c, back) { nav.navigate(R0.room(it)) } }
    composable(R0.ROOM) { e -> RoomDetailScreen(c, e.arguments?.getString("id").orEmpty(), back) }
    composable(R0.HISTORY) { HistoryScreen(c, back, { ds, id -> nav.navigate(R0.detail(ds.name, id)) }, { nav.navigate(R0.ANALYTICS) }) }
    composable(R0.DETAIL) { e -> RecordDetailScreen(c, ds(e.arguments?.getString("ds")), e.arguments?.getString("id").orEmpty(), back) }
    composable(R0.ANALYTICS) { AnalyticsScreen(c, back) { ds, f, t -> nav.navigate(R0.export(ds.name, f, t)) } }
    composable(R0.EXPORT) { e ->
        ExportScreen(c, ds(e.arguments?.getString("ds")), e.arguments?.getString("from")?.toLongOrNull() ?: 0L, e.arguments?.getString("to")?.toLongOrNull() ?: Long.MAX_VALUE, back)
    }
    composable(R0.OUTBREAK) { OutbreakScreen(c, back) }
    composable(R0.TRAINING) { TrainingScreen(c, back) { nav.navigate(R0.scenario(it)) } }
    composable(R0.SCENARIO) { e -> ScenarioScreen(c, e.arguments?.getString("id").orEmpty(), back) { run -> nav.navigate(R0.tresult(run)) { popUpTo(R0.TRAINING) } } }
    composable(R0.TRESULT) { e -> TrainingResultScreen(c, e.arguments?.getString("id").orEmpty(), back) { sid -> nav.navigate(R0.scenario(sid)) { popUpTo(R0.TRAINING) } } }
    composable(R0.REFS) { ReferencesScreen(c, back) { nav.navigate(R0.reader(it)) } }
    composable(R0.READER) { e -> ReaderScreen(c, e.arguments?.getString("id").orEmpty(), back) }
    composable(R0.ADMIN) { AdminScreen(c, back, { nav.navigate(R0.VERSIONS) }, { nav.navigate(R0.editor(it ?: "_")) }, { nav.navigate(R0.BACKUP) }) }
    composable(R0.EDITOR) { e ->
        val id = e.arguments?.getString("id")?.takeIf { it != "_" }
        EditorScreen(c, id, back) { nav.navigate(R0.editor(it)) }
    }
    composable(R0.VERSIONS) { VersionsScreen(c, back) }
    composable(R0.SETTINGS) { SettingsScreen(c, back) }
    composable(R0.BACKUP) { BackupScreen(c, back) }
}

private fun ds(s: String?) = runCatching { Dataset.valueOf(s ?: "") }.getOrDefault(Dataset.TRAINING)
