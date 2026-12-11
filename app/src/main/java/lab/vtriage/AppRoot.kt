package lab.vtriage

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.createSavedStateHandle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import lab.vtriage.data.AppSettings
import lab.vtriage.data.MotionPref
import lab.vtriage.data.RoomState
import lab.vtriage.data.ThemePref
import lab.vtriage.domain.policy.RouteId
import lab.vtriage.domain.screening.Mode
import lab.vtriage.feature.home.Dest
import lab.vtriage.feature.home.HomeScreen
import lab.vtriage.feature.home.HomeSummary
import lab.vtriage.feature.home.OpeningScreen
import lab.vtriage.feature.featureGraph
import lab.vtriage.feature.screening.ScreeningScreen
import lab.vtriage.feature.screening.ScreeningVM
import lab.vtriage.ui.chrome.Chrome
import lab.vtriage.ui.chrome.EmergencyOverlay
import lab.vtriage.ui.chrome.LocalChrome
import lab.vtriage.ui.chrome.ModeBadge
import lab.vtriage.ui.chrome.OrientationGuard
import lab.vtriage.ui.chrome.rememberFeedback
import lab.vtriage.ui.motion.Curve
import lab.vtriage.ui.motion.Dur
import lab.vtriage.ui.theme.Fonts
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.VTheme
import lab.vtriage.ui.theme.systemAnimationsOff

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("no container") }
val LocalShared = staticCompositionLocalOf<SharedTransitionScope?> { null }

object R0 {
    const val OPENING = "opening"; const val HOME = "home"; const val SCREEN = "screening/{mode}"
    fun screening(m: Mode) = "screening/${m.name}"
    const val PPE = "ppe?prec={prec}&demo={demo}"; fun ppe(prec: List<String>, demo: Boolean = false) = "ppe?prec=${prec.joinToString(",")}&demo=$demo"
    const val INSTR = "instructions?route={route}&demo={demo}"; fun instructions(r: RouteId?, demo: Boolean = false) = "instructions?route=${r?.key ?: ""}&demo=$demo"
    const val ROOMS = "rooms"; const val ROOM = "room/{id}"; fun room(id: String) = "room/$id"
    const val HISTORY = "history"; const val DETAIL = "detail/{ds}/{id}"; fun detail(ds: String, id: String) = "detail/$ds/$id"
    const val ANALYTICS = "analytics"; const val EXPORT = "export/{ds}/{from}/{to}"; fun export(ds: String, from: Long, to: Long) = "export/$ds/$from/$to"
    const val OUTBREAK = "outbreak"
    const val TRAINING = "training"; const val SCENARIO = "scenario/{id}"; fun scenario(id: String) = "scenario/$id"
    const val TRESULT = "tresult/{id}"; fun tresult(id: String) = "tresult/$id"
    const val REFS = "references"; const val READER = "reader/{id}"; fun reader(id: String) = "reader/$id"
    const val ADMIN = "admin"; const val EDITOR = "editor/{id}"; fun editor(id: String) = "editor/$id"
    const val VERSIONS = "versions"; const val SETTINGS = "settings"; const val BACKUP = "backup"
}

@Composable
fun AppRoot(container: AppContainer, startOpening: Boolean? = null) {
    val ctx = LocalContext.current
    val settings by container.settings.flow.collectAsState(initial = null)
    val s = settings ?: return // DataStore first read (local disk) — nothing rendered for that frame
    val fonts = remember { Fonts.load(ctx) }
    val dark = when (s.theme) { ThemePref.DARK -> true; ThemePref.LIGHT -> false; ThemePref.SYSTEM -> isSystemInDarkTheme() }
    val reduced = when (s.motion) { MotionPref.REDUCED -> true; MotionPref.FULL -> false; MotionPref.SYSTEM -> systemAnimationsOff(ctx) }
    VTheme(dark = dark, lang = s.lang, reducedMotion = reduced, family = fonts.first) {
        CompositionLocalProvider(LocalContainer provides container) {
            Root(container, s, startOpening ?: !s.openingSeen)
        }
    }
}

@Composable
private fun Root(c: AppContainer, s: AppSettings, startOpening: Boolean) {
    val nav = rememberNavController()
    val active by c.policies.activeClinical.collectAsState(initial = null)
    var emergencyOpen by rememberSaveable { mutableStateOf(false) }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route.orEmpty()
    val mode = entry?.arguments?.getString("mode")
    val badge = when {
        route.startsWith("screening") && mode == Mode.DEMO.name -> ModeBadge.DEMO
        route.startsWith("training") || route.startsWith("scenario") || route.startsWith("tresult") -> ModeBadge.TRAINING
        route in setOf(R0.ADMIN, R0.EDITOR, R0.VERSIONS, R0.BACKUP) -> ModeBadge.ADMIN
        active != null -> ModeBadge.CLINICAL_ACTIVE
        else -> ModeBadge.CLINICAL_LOCKED
    }
    val chrome = Chrome(badge, active?.let { "${it.pkg.policyId} v${it.pkg.version}" }, active?.pkg?.emergency, { emergencyOpen = true }, rememberFeedback(s.haptic, s.sound))
    CompositionLocalProvider(LocalChrome provides chrome) {
        Box(Modifier.fillMaxSize().background(VT.p.ground).windowInsetsPadding(WindowInsets.safeDrawing)) {
            OrientationGuard {
                SharedTransitionLayout {
                    CompositionLocalProvider(LocalShared provides this) {
                        AppNav(nav, c, if (startOpening) R0.OPENING else R0.HOME)
                    }
                }
            }
            if (emergencyOpen) EmergencyOverlay(active?.pkg?.emergency, approved = active != null) { emergencyOpen = false }
        }
    }
}

@Composable
private fun AppNav(nav: NavHostController, c: AppContainer, start: String) {
    val reduced = VT.reduced
    val enter: EnterTransition = if (reduced) EnterTransition.None else fadeIn(tween(Dur.SCENE, easing = Curve.precision), initialAlpha = 0.4f)
    val exit: ExitTransition = if (reduced) ExitTransition.None else fadeOut(tween(Dur.FOCUS, easing = Curve.exit))
    NavHost(nav, start, enterTransition = { enter }, exitTransition = { exit }, popEnterTransition = { enter }, popExitTransition = { exit }) {
        composable(R0.OPENING) {
            OpeningScreen { nav.navigate(R0.HOME) { popUpTo(R0.OPENING) { inclusive = true } } }
            LaunchedEffect(Unit) { c.settings.setOpeningSeen() }
        }
        composable(R0.HOME) {
            val summary by homeSummary(c)
            HomeScreen(summary) { d -> navigateDest(nav, d) }
        }
        composable(R0.SCREEN) { e ->
            val mode = runCatching { Mode.valueOf(e.arguments?.getString("mode") ?: "") }.getOrDefault(Mode.DEMO)
            val vm: ScreeningVM = viewModel(factory = viewModelFactory { initializer { ScreeningVM(c, createSavedStateHandle(), mode) } })
            ScreeningScreen(
                vm, onExit = { nav.popBackStack(R0.HOME, inclusive = false) },
                onPpe = { nav.navigate(R0.ppe(it, mode == Mode.DEMO)) }, onInstructions = { nav.navigate(R0.instructions(it, mode == Mode.DEMO)) },
                onOpenDemo = { nav.navigate(R0.screening(Mode.DEMO)) { popUpTo(R0.HOME) } },
            )
        }
        featureGraph(nav, c)
    }
}

fun navigateDest(nav: NavHostController, d: Dest) = nav.navigate(
    when (d) {
        Dest.DEMO -> R0.screening(Mode.DEMO); Dest.CLINICAL -> R0.screening(Mode.CLINICAL)
        Dest.ROOMS -> R0.ROOMS; Dest.HISTORY -> R0.HISTORY; Dest.ANALYTICS -> R0.ANALYTICS; Dest.OUTBREAK -> R0.OUTBREAK
        Dest.TRAINING -> R0.TRAINING; Dest.REFERENCES -> R0.REFS; Dest.ADMIN -> R0.ADMIN; Dest.SETTINGS -> R0.SETTINGS
        Dest.PPE -> R0.ppe(emptyList()); Dest.INSTRUCTIONS -> R0.instructions(null)
    },
) { launchSingleTop = true }

@Composable
fun homeSummary(c: AppContainer) = produceState(HomeSummary(false, null, null, 0, false, 0, 0, 0, true)) {
    val startOfDay = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    combine(
        c.policies.activeClinical, c.rooms.rooms, c.ops.sessions().observeCountSince(startOfDay),
        c.training.training().observeRange(0, Long.MAX_VALUE), c.references.all,
    ) { pol, rooms, today, training, refs ->
        val known = rooms.filter { it.state != RoomState.UNKNOWN.name }
        HomeSummary(
            clinicalActive = pol != null, clinicalPolicyLabel = pol?.let { "${it.pkg.policyId} v${it.pkg.version}" },
            roomsAvailable = if (known.isEmpty()) null else rooms.count { it.state == RoomState.AVAILABLE.name },
            roomsTotal = rooms.size, roomsIllustrative = rooms.any { it.illustrative },
            clinicalSessionsToday = today, trainingRecords = training.size, references = refs.size,
            outbreakLocked = pol?.pkg?.outbreak == null,
        )
    }.collect { value = it }
}

@Suppress("unused") private val keepFlow = flowOf(Unit)
