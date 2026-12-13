package lab.vtriage.feature.admin

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import lab.vtriage.core.Severity
import lab.vtriage.data.AdminAuth
import lab.vtriage.feature.MainVM
import lab.vtriage.feature.Screen
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.Btn
import lab.vtriage.ui.kit.Field
import lab.vtriage.ui.kit.GhostBtn
import lab.vtriage.ui.kit.IconBtn
import lab.vtriage.ui.kit.Modal
import lab.vtriage.ui.kit.Panel
import lab.vtriage.ui.kit.Pill
import lab.vtriage.ui.kit.Tap
import lab.vtriage.ui.kit.TopBar
import lab.vtriage.ui.kit.enter
import lab.vtriage.ui.kit.rememberHaptics
import lab.vtriage.ui.theme.UiText
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.tr
import lab.vtriage.ui.theme.ui

@Composable
fun AdminScreen(vm: MainVM) {
    val avm: AdminVM = viewModel(factory = AdminVM.Factory(vm.container))
    val unlocked by avm.unlocked.collectAsStateWithLifecycle()
    val pinSet by avm.pinSet.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { while (true) { avm.checkSession(); delay(5_000) } }
    when {
        pinSet == null -> Box(Modifier.fillMaxSize())
        pinSet == false -> PinGate(vm, avm, create = true)
        !unlocked -> PinGate(vm, avm, create = false)
        else -> AdminShell(vm, avm)
    }
}

// ====================================================================== PIN

@Composable
private fun PinGate(vm: MainVM, avm: AdminVM, create: Boolean) {
    val p = VT.p
    val scope = rememberCoroutineScope()
    val h = rememberHaptics()
    var pin by remember { mutableStateOf("") }
    var first by remember { mutableStateOf<String?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    val ar = VT.ar
    fun t(a: String, e: String) = if (ar) a else e
    fun submit() {
        scope.launch {
            if (create) {
                if (first == null) {
                    if (!AdminAuth.valid(pin)) { msg = t("الرمز من 6 إلى 12 رقمًا وليست كلها متشابهة", "PIN must be 6–12 digits, not all the same"); h.reject(); pin = ""; return@launch }
                    first = pin; pin = ""; msg = t("أعد إدخال الرمز للتأكيد", "Enter the PIN again to confirm")
                } else if (first != pin) { msg = t("الرمزان غير متطابقين", "PINs do not match"); first = null; pin = ""; h.reject() }
                else { avm.setPin(pin); h.confirm() }
            } else when (val r = avm.verify(pin)) {
                AdminAuth.Result.Ok -> h.confirm()
                is AdminAuth.Result.Wrong -> { msg = t("رمز غير صحيح — متبقي ${r.remainingBeforeLock} محاولات", "Wrong PIN — ${r.remainingBeforeLock} tries left"); pin = ""; h.reject() }
                is AdminAuth.Result.Locked -> { msg = t("مقفل مؤقتًا بعد محاولات خاطئة", "Temporarily locked after failed attempts"); pin = ""; h.reject() }
                else -> { msg = t("أدخل الرمز", "Enter the PIN"); pin = "" }
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar(ui(UiText.ADMIN), onBack = { vm.go(Screen.Home) })
        Row(Modifier.weight(1f).fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(40.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).enter(0)) {
                Icon(Glyphs.lock, null, tint = p.primary, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text(if (create) tr("إنشاء رمز المدير", "Create admin PIN") else tr("أدخل رمز المدير", "Enter admin PIN"), style = VT.type.display, color = p.ink)
                Text(
                    if (create) tr("هذا الرمز يحمي تعديل الأسئلة والمسارات والمظهر والبيانات. احفظه في مكان آمن.", "This PIN protects editing of questions, routes, appearance and data. Keep it safe.")
                    else tr("يُقفل تلقائيًا بعد 3 دقائق من عدم النشاط.", "Locks automatically after 3 minutes of inactivity."),
                    style = VT.type.body, color = p.inkMuted,
                )
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(maxOf(6, pin.length)) { i ->
                        val c by animateColorAsState(if (i < pin.length) p.primary else p.rule, tween(VT.motion.ms(150)), label = "dot")
                        Box(Modifier.size(18.dp).clip(CircleShape).background(c))
                    }
                }
                msg?.let { Spacer(Modifier.height(12.dp)); Text(it, style = VT.type.bodyStrong, color = p.warn) }
            }
            Column(Modifier.width(360.dp).enter(1), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("⌫", "0", "✓")).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { k ->
                            val accent = k == "✓"
                            Tap({
                                when (k) { "⌫" -> pin = pin.dropLast(1); "✓" -> submit(); else -> if (pin.length < 12) pin += k }
                            }, Modifier.weight(1f).height(72.dp), color = if (accent) p.primary else p.raised, label = k) {
                                Text(k, style = VT.type.display, color = if (accent) p.onPrimary else p.ink, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ====================================================================== shell

private data class NavItem(val s: Section, val icon: ImageVector, val ar: String, val en: String)

private val nav = listOf(
    NavItem(Section.QUESTIONS, Glyphs.tree, "الأسئلة", "Questions"),
    NavItem(Section.ROUTES, Glyphs.route, "المسارات", "Routes"),
    NavItem(Section.PRECAUTIONS, Glyphs.shield, "الاحتياطات والأسباب", "Precautions"),
    NavItem(Section.LOOK, Glyphs.palette, "المظهر", "Appearance"),
    NavItem(Section.HOME, Glyphs.dashboard, "الواجهات", "Screens"),
    NavItem(Section.TEXTS, Glyphs.text, "النصوص", "Texts"),
    NavItem(Section.PROTOCOL, Glyphs.verified, "الاعتماد والإصدارات", "Approval"),
    NavItem(Section.DATA, Glyphs.backup, "البيانات", "Data"),
    NavItem(Section.SECURITY, Glyphs.lock, "الأمان والسجل", "Security"),
)

@Composable
private fun AdminShell(vm: MainVM, avm: AdminVM) {
    val p = VT.p
    val section by avm.section.collectAsStateWithLifecycle()
    val draft by avm.draft.collectAsStateWithLifecycle()
    val base by avm.base.collectAsStateWithLifecycle()
    val dirty = draft != null && draft != base
    val findings = remember(draft) { avm.findings() }
    val errors = findings.count { it.severity == Severity.ERROR }
    var publishing by remember { mutableStateOf(false) }
    var showFindings by remember { mutableStateOf(false) }
    val h = rememberHaptics()

    Column(Modifier.fillMaxSize()) {
        TopBar(ui(UiText.ADMIN), sub = tr("التغييرات على الأسئلة والمسارات تصل للممرضين بعد النشر", "Question and route changes reach nurses after Publish"), onBack = { vm.go(Screen.Home) }) {
            if (findings.isNotEmpty()) Tap({ showFindings = true }, Modifier.height(44.dp)) {
                Pill(
                    if (errors > 0) tr("$errors أخطاء", "$errors errors") else tr("${findings.size} ملاحظات", "${findings.size} notes"),
                    if (errors > 0) p.danger else p.warn, icon = Glyphs.warning,
                )
            }
            if (dirty) {
                Pill(tr("تعديلات غير منشورة", "Unpublished changes"), p.accent)
                GhostBtn(tr("تراجع", "Discard"), { avm.discard() }, icon = Glyphs.undo)
                Btn(tr("نشر", "Publish"), { publishing = true }, icon = Glyphs.upload, enabled = errors == 0)
            }
            IconBtn(Glyphs.logout, tr("قفل", "Lock"), { avm.lock(); vm.go(Screen.Home) })
        }
        Row(Modifier.weight(1f).fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            val narrow = VT.short
            Panel(Modifier.width(if (narrow) 68.dp else 214.dp).fillMaxHeight(), padding = 8.dp) {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    nav.forEachIndexed { i, n ->
                        val sel = n.s == section
                        val bg by animateColorAsState(if (sel) p.primary else Color.Transparent, tween(VT.motion.ms(220)), label = "nav")
                        Tap({ avm.section.value = n.s }, Modifier.fillMaxWidth().height(52.dp).enter(i, step = 30), color = bg, scaleTo = 0.97f) {
                            if (narrow) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(n.icon, if (VT.ar) n.ar else n.en, tint = if (sel) p.onPrimary else p.inkMuted, modifier = Modifier.size(24.dp))
                            } else Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(n.icon, null, tint = if (sel) p.onPrimary else p.inkMuted, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(12.dp))
                                Text(if (VT.ar) n.ar else n.en, style = VT.type.label, color = if (sel) p.onPrimary else p.ink)
                            }
                        }
                    }
                }
            }
            val mm = VT.motion
            AnimatedContent(section, Modifier.weight(1f).fillMaxHeight(), transitionSpec = {
                (fadeIn(tween(mm.ms(260))) + slideInVertically(tween(mm.ms(340))) { it / 14 }) togetherWith fadeOut(tween(mm.ms(120)))
            }, label = "section") { s ->
                when (s) {
                    Section.QUESTIONS -> QuestionsEditor(avm)
                    Section.ROUTES -> RoutesEditor(avm)
                    Section.PRECAUTIONS -> PrecautionsEditor(avm)
                    Section.LOOK -> LookEditor(avm)
                    Section.HOME -> ScreensEditor(avm)
                    Section.TEXTS -> TextsEditor(avm)
                    Section.PROTOCOL -> ProtocolAdmin(vm, avm)
                    Section.DATA -> DataAdmin(avm)
                    Section.SECURITY -> SecurityAdmin(avm)
                }
            }
        }
    }
    if (showFindings) Modal({ showFindings = false }) {
        Text(tr("فحص البروتوكول", "Protocol check"), style = VT.type.title, color = p.ink)
        Spacer(Modifier.height(10.dp))
        Column(Modifier.height(360.dp).verticalScroll(rememberScrollState())) {
            findings.forEach { f ->
                Tap({
                    showFindings = false
                    val d = draft
                    if (d?.question(f.ref) != null) { avm.section.value = Section.QUESTIONS; avm.selectedQuestion.value = f.ref }
                    else if (d?.route(f.ref) != null) { avm.section.value = Section.ROUTES; avm.selectedRoute.value = f.ref }
                }, Modifier.fillMaxWidth(), scaleTo = 0.99f) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Glyphs.warning, null, tint = if (f.severity == Severity.ERROR) p.danger else p.warn, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(f.message.of(VT.ar), style = VT.type.body, color = p.ink)
                    }
                }
            }
        }
    }
    if (publishing) {
        var note by remember { mutableStateOf("") }
        Modal({ publishing = false }) {
            Text(tr("نشر نسخة جديدة", "Publish a new version"), style = VT.type.title, color = p.ink)
            Text(tr("ستُستخدم فورًا في كل فرز جديد، وستحتاج اعتمادًا جديدًا من المنشأة.", "Used immediately for every new triage; it will need a new facility approval."), style = VT.type.body, color = p.inkMuted)
            Spacer(Modifier.height(12.dp))
            Field(note, { note = it.take(120) }, Modifier.fillMaxWidth(), label = tr("وصف التغيير", "Change note"), placeholder = tr("مثال: إضافة سؤال الحمل", "e.g. added pregnancy question"))
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn(tr("نشر الآن", "Publish now"), {
                    avm.publish(note.ifBlank { "update" }) { ok -> if (ok) h.confirm() else h.reject(); publishing = false }
                }, Modifier.weight(1f), icon = Glyphs.upload)
                GhostBtn(tr("إلغاء", "Cancel"), { publishing = false })
            }
        }
    }
}

/** Common two-pane admin layout: list on the start side, editor on the end side. */
@Composable
fun TwoPane(list: @Composable () -> Unit, editor: @Composable () -> Unit, listWeight: Float = 0.36f) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Panel(Modifier.weight(listWeight).fillMaxHeight(), padding = 10.dp) { list() }
        Panel(Modifier.weight(1f - listWeight).fillMaxHeight(), padding = 18.dp) { editor() }
    }
}
