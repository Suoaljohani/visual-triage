package lab.vtriage.feature.admin

import lab.vtriage.ui.kit.rememberStamp
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import lab.vtriage.AppContainer
import lab.vtriage.BuildConfig
import lab.vtriage.data.ActivationResult
import lab.vtriage.data.AdminAuth
import lab.vtriage.data.BackupCodec
import lab.vtriage.data.BackupError
import lab.vtriage.data.PolicyDraftEntity
import lab.vtriage.domain.policy.LText
import lab.vtriage.domain.policy.PolicyPackage
import lab.vtriage.domain.policy.Severity
import lab.vtriage.domain.policy.ValidationReport
import lab.vtriage.domain.policy.PolicyEngine
import lab.vtriage.ui.chrome.Scene
import lab.vtriage.ui.chrome.bodyInset
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.ChamferShape
import lab.vtriage.ui.kit.EmptyState
import lab.vtriage.ui.kit.Glyph
import lab.vtriage.ui.kit.Key
import lab.vtriage.ui.kit.KeyShape
import lab.vtriage.ui.kit.KeyTone
import lab.vtriage.ui.kit.LedgerRow
import lab.vtriage.ui.kit.Micro
import lab.vtriage.ui.kit.Plate
import lab.vtriage.ui.kit.Rule
import lab.vtriage.ui.kit.Segmented
import lab.vtriage.ui.kit.StatusChip
import lab.vtriage.ui.kit.T
import lab.vtriage.ui.kit.TightShape
import lab.vtriage.ui.kit.passport
import lab.vtriage.ui.kit.scrollEdge
import lab.vtriage.ui.theme.Geo
import lab.vtriage.ui.theme.Lang
import lab.vtriage.ui.theme.LocalLang
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.tr

// =====================================================================================  PIN GATE

/**
 * Admin gate. A PIN unlocks LOCAL CONFIGURATION for 3 minutes; it can never approve or activate a
 * clinical policy. Lockout is enforced by [AdminAuth] (persisted), not by this UI.
 */
@Composable
fun AdminGate(c: AppContainer, content: @Composable () -> Unit) {
    val session by c.admin.session.collectAsState()
    val pinSet by produceState<Boolean?>(null, session) { value = c.settings.pin() != null }
    if (session != null && c.admin.isUnlocked()) { content(); return }
    val set = pinSet ?: return
    PinPad(c, setMode = !set)
}

@Composable
private fun PinPad(c: AppContainer, setMode: Boolean) {
    val p = VT.p
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var first by remember { mutableStateOf<String?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    var lockedUntil by remember { mutableStateOf(0L) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lockedUntil) { while (lockedUntil > System.currentTimeMillis()) { now = System.currentTimeMillis(); delay(1000) }; now = System.currentTimeMillis() }
    val locked = lockedUntil > now
    val tInvalid = tr("الرمز من 6 إلى 12 رقمًا ولا يكون رقمًا واحدًا مكررًا", "6–12 digits, not all the same digit")
    val tMismatch = tr("الرمزان غير متطابقين", "The two entries do not match")
    val tConfirm = tr("أعد إدخال الرمز للتأكيد", "Enter the PIN again to confirm")
    val tWrong = tr("رمز غير صحيح · المحاولات المتبقية قبل القفل: ", "Wrong PIN · attempts left before lockout: ")
    val tNo = tr("لم يُعيَّن رمز", "No PIN set")
    fun submit() {
        val entered = pin; pin = ""
        scope.launch {
            if (setMode) {
                if (!AdminAuth.valid(entered)) { msg = tInvalid; return@launch }
                if (first == null) { first = entered; msg = tConfirm; return@launch }
                if (first != entered) { first = null; msg = tMismatch; return@launch }
                c.admin.setPin(entered)
            } else when (val r = c.admin.verify(entered)) {
                is AdminAuth.Result.Wrong -> msg = tWrong + r.remainingBeforeLock
                is AdminAuth.Result.Locked -> { lockedUntil = r.untilUtc; msg = null }
                AdminAuth.Result.NoPin -> msg = tNo
                else -> msg = null
            }
        }
    }
    Row(Modifier.fillMaxSize().padding(horizontal = bodyInset(), vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Column(Modifier.weight(0.45f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Micro(tr("وصول الإدارة المحلية", "LOCAL ADMINISTRATION ACCESS"), p.brand)
            T(if (setMode) tr("تعيين رمز الإدارة", "Set an administrator PIN") else tr("أدخل رمز الإدارة", "Enter the administrator PIN"), VT.type.title, p.ink)
            T(tr("يتيح الرمز إعدادات هذا الجهاز فقط. لا يمكنه اعتماد سياسة سريرية أو تفعيلها أو توقيعها.", "The PIN unlocks this device's configuration only. It can never approve, sign or activate a clinical policy."), VT.type.body, p.inkMuted)
            // entry indicator: one cell per digit (shape, not colour)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.semantics { contentDescription = "${pin.length}" }.passport("admin.pin.cells")) {
                repeat(maxOf(6, pin.length)) { i ->
                    Box(Modifier.size(18.dp).clip(TightShape).background(if (i < pin.length) p.ink else p.sunk).border(1.dp, p.ruleStrong, TightShape))
                }
            }
            if (locked) T(tr("مقفل مؤقتًا بعد محاولات خاطئة · ", "Temporarily locked after failed attempts · ") + "${(lockedUntil - now + 999) / 1000} s", VT.type.bodyStrong, p.warn, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            msg?.let { T(it, VT.type.bodyStrong, p.warn, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        }
        // keypad: digit order is fixed (0–9 never mirrored); RTL only mirrors the action keys row
        Column(Modifier.weight(0.55f).fillMaxHeight().passport("admin.pin.pad"), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { d -> Key(d, { if (pin.length < 12) pin += d }, Modifier.weight(1f), enabled = !locked, height = 52.dp) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Key(tr("مسح", "Clear"), { pin = pin.dropLast(1) }, Modifier.weight(1f), icon = Glyphs.back, enabled = !locked && pin.isNotEmpty(), height = 52.dp)
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
                    Key("0", { if (pin.length < 12) pin += "0" }, Modifier.weight(1f), enabled = !locked, height = 52.dp)
                }
                Key(tr("تأكيد", "Enter"), ::submit, Modifier.weight(1f).passport("admin.pin.enter"), icon = Glyphs.check, tone = KeyTone.PRIMARY, enabled = !locked && pin.length >= 6, height = 52.dp)
            }
        }
    }
}

// =====================================================================================  S22 ADMIN HOME

@Composable
fun AdminScreen(c: AppContainer, onBack: () -> Unit, onVersions: () -> Unit, onEditor: (String?) -> Unit, onBackup: () -> Unit) {
    val scope = rememberCoroutineScope()
    Scene("S22", tr("الإدارة المحلية", "Local administration"), onBack) {
        AdminGate(c) {
            val p = VT.p
            val audit by remember { c.ops.audit().observeRecent(60) }.collectAsState(initial = emptyList())
            val inset = bodyInset()
            Row(Modifier.fillMaxSize().padding(horizontal = inset, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(Modifier.weight(0.42f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(tr("جلسة إدارة مفتوحة · تنتهي بعد 3 دقائق خمول", "Admin session open · ends after 3 min idle"), p.brand, Glyphs.lock)
                    AdminRow(Glyphs.shield, tr("إصدارات السياسة", "Policy versions"), tr("استيراد · تحقق · حالة التفعيل", "Import · validate · activation status"), Modifier.passport("admin.versions")) { c.admin.touch(); onVersions() }
                    AdminRow(Glyphs.node, tr("محرر مسودات السياسة", "Policy draft editor"), tr("مسودات فقط — لا تفعيل من الجهاز", "Drafts only — no activation on device"), Modifier.passport("admin.editor")) { c.admin.touch(); onEditor(null) }
                    AdminRow(Glyphs.vault, tr("النسخ الاحتياطي والاستعادة", "Backup & restore"), tr("ملف مشفّر بعبارة مرور", "Passphrase-encrypted file"), Modifier.passport("admin.backup")) { c.admin.touch(); onBackup() }
                    AdminRow(Glyphs.rooms, tr("مسح مخطط الغرف", "Clear room plan"), tr("يحذف المخطط وسجل الحالات من هذا الجهاز", "Removes the plan and its status log from this device"), Modifier.passport("admin.clear-rooms")) {
                        scope.launch { c.rooms.clearPlan() }
                    }
                    Spacer(Modifier.height(4.dp))
                    Key(tr("قفل الآن", "Lock now"), { scope.launch { c.admin.lock() } }, icon = Glyphs.lock, tone = KeyTone.QUIET)
                }
                val sc = rememberScrollState()
                Column(Modifier.weight(0.58f).fillMaxHeight().scrollEdge(sc, p.ground, p.ruleStrong).verticalScroll(sc).passport("admin.audit")) {
                    Micro(tr("سجل التدقيق المحلي · آخر 60", "LOCAL AUDIT LOG · LAST 60"), p.inkMuted)
                    val f = rememberStamp(java.time.format.FormatStyle.SHORT, java.time.format.FormatStyle.MEDIUM)
                    audit.forEach { a -> LedgerRow(f(a.atUtc), "${a.type} · ${a.result}", note = "${a.entity} · ${a.detail}", icon = Glyphs.history) }
                }
            }
        }
    }
}

@Composable
private fun AdminRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    val p = VT.p
    Row(modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Glyph(icon, p.inkMuted, 22.dp)
        Column(Modifier.weight(1f)) { T(title, VT.type.heading, p.ink); T(sub, VT.type.caption, p.inkMuted) }
        Glyph(Glyphs.forward, p.inkFaint, 18.dp)
    }
    Rule()
}

// =====================================================================================  S24 VERSIONS

@Composable
fun VersionsScreen(c: AppContainer, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var last by remember { mutableStateOf<ValidationReport?>(null) }
    var activation by remember { mutableStateOf<String?>(null) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().takeIf { b -> b.size <= 2_000_000 }?.toString(Charsets.UTF_8) } }.getOrNull() }
            last = c.policies.import(text ?: "")
        }
    }
    Scene("S24", tr("إصدارات السياسة", "Policy versions"), onBack) {
        AdminGate(c) {
            val p = VT.p
            val versions by c.policies.versions.collectAsState(initial = emptyList())
            val inset = bodyInset()
            Row(Modifier.fillMaxSize().padding(horizontal = inset, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                val sc = rememberScrollState()
                Column(Modifier.weight(0.6f).fillMaxHeight().scrollEdge(sc, p.ground, p.ruleStrong).verticalScroll(sc).passport("versions.list")) {
                    Micro(tr("الحزم المخزنة (غير قابلة للتعديل)", "STORED PACKAGES (IMMUTABLE)"), p.inkMuted)
                    versions.forEach { v ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                T("${v.policyId} · v${v.version}", VT.type.bodyStrong, p.ink, Modifier.weight(1f))
                                if (v.active) StatusChip(tr("نشطة", "Active"), p.ok, Glyphs.check)
                                StatusChip(v.kind, if (v.kind == "CLINICAL") p.inkMuted else p.demo)
                            }
                            T(listOf(lab.vtriage.feature.more.iso(v.hash.take(16)), "${tr("التوقيع", "signature")}: ${lab.vtriage.feature.more.iso(v.trust)}", "${tr("التواريخ", "dates")}: ${lab.vtriage.feature.more.iso(v.dateStatus)}",
                                "${tr("أخطاء", "errors")}: ${v.errorCount}", lab.vtriage.feature.more.iso(v.origin)).joinToString(" · "), VT.type.caption, p.inkMuted)
                            Spacer(Modifier.height(6.dp))
                            Key(tr("طلب التفعيل", "Request activation"), {
                                scope.launch {
                                    activation = when (val r = c.policies.activate(v.id, c.admin.recentlyAuthenticated())) {
                                        ActivationResult.Activated -> "ACTIVATED"
                                        is ActivationResult.Refused -> r.reason
                                    }
                                }
                            }, Modifier.passport("versions.activate"), icon = Glyphs.shield, tone = KeyTone.QUIET)
                        }
                        Rule()
                    }
                }
                Column(Modifier.weight(0.4f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Plate(Modifier.fillMaxWidth(), TightShape, p.plane, p.warn) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            T(tr("بوابة التفعيل", "Activation gate"), VT.type.heading, p.ink)
                            T(tr("يتطلب التفعيل: حزمة سريرية سليمة، ضمن تاريخ السريان، موقّعة بمفتاح ثقة تثبّته المنشأة خارج التطبيق، وإعادة مصادقة المسؤول. لا يوجد مفتاح ثقة في هذا الإصدار، لذا يُرفض التفعيل دائمًا.",
                                "Activation requires: a valid CLINICAL package, in date, signed by a trust key provisioned by the facility outside this app, plus admin re-authentication. This build carries no trust key, so activation is always refused."), VT.type.caption, p.inkMuted)
                        }
                    }
                    Key(tr("استيراد حزمة (ملف JSON)", "Import package (JSON file)"), { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                        Modifier.fillMaxWidth().passport("versions.import"), icon = Glyphs.plus, tone = KeyTone.PRIMARY, shape = ChamferShape(Geo.chamferSmall), height = 56.dp)
                    activation?.let { T(tr("نتيجة التفعيل: ", "Activation result: ") + it, VT.type.bodyStrong, if (it == "ACTIVATED") p.ok else p.warn, Modifier.semantics { liveRegion = LiveRegionMode.Polite }.passport("versions.activation-result")) }
                    last?.let { ReportView(it) }
                }
            }
        }
    }
}

@Composable
fun ReportView(r: ValidationReport) {
    val p = VT.p
    Column(Modifier.passport("validation.report")) {
        Micro(tr("تقرير التحقق", "VALIDATION REPORT"), p.inkMuted)
        LedgerRow(tr("الحزمة", "Package"), "${r.policyId ?: "—"} · ${r.version ?: "—"} · ${r.kind ?: "—"}")
        LedgerRow(tr("التوقيع", "Signature"), r.trust.name, accent = p.warn)
        LedgerRow(tr("التواريخ", "Dates"), r.dates.name)
        LedgerRow(tr("الأخطاء / التحذيرات", "Errors / warnings"), "${r.errors.size} / ${r.findings.size - r.errors.size}", accent = if (r.errors.isEmpty()) p.ok else p.routes.critical)
        r.findings.take(40).forEach { f ->
            LedgerRow(f.code, f.detail, note = f.where, icon = if (f.severity == Severity.ERROR) Glyphs.close else Glyphs.alert, accent = if (f.severity == Severity.ERROR) p.routes.critical else p.warn)
        }
    }
}

// =====================================================================================  S23 EDITOR

/**
 * S23 POLICY DRAFT EDITOR — dependency graph (real appliesWhen edges) + list alternative; text edits
 * in both languages; live validation. A draft is never activatable: it can only be exported for
 * facility review and signing outside this device.
 */
@Composable
fun EditorScreen(c: AppContainer, draftId: String?, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    Scene("S23", tr("محرر مسودات السياسة", "Policy draft editor"), onBack) {
        AdminGate(c) {
            val p = VT.p
            if (draftId == null) {
                val drafts by c.ops.drafts().observeAll().collectAsState(initial = emptyList())
                Column(Modifier.fillMaxSize().padding(horizontal = bodyInset(), vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusChip(tr("المسودات لا تُفعَّل على الجهاز", "Drafts are never activated on device"), p.warn, Glyphs.lock)
                        Spacer(Modifier.weight(1f))
                        Key(tr("مسودة جديدة من السياسة التجريبية", "New draft from demo policy"), {
                            scope.launch {
                                val demo = c.policies.demo()
                                val payload = c.validator.json.parseToJsonElement(demo.entity.payloadJson).let { (it as JsonObject)["payload"] } ?: return@launch
                                val id = UUID.randomUUID().toString()
                                c.ops.drafts().upsert(PolicyDraftEntity(id, "Draft ${java.time.LocalDate.now()}", demo.entity.id, buildJsonObject { put("payload", payload) }.toString(), System.currentTimeMillis()))
                                c.audit.record("DRAFT_CREATE", id, "from ${demo.entity.id}", "OK")
                                onOpen(id)
                            }
                        }, Modifier.passport("editor.new"), icon = Glyphs.plus, tone = KeyTone.PRIMARY)
                    }
                    Spacer(Modifier.height(10.dp))
                    if (drafts.isEmpty()) EmptyState(tr("لا توجد مسودات", "No drafts"), tr("أنشئ مسودة لتجربة البنية والتحقق. لا تُستخدم المسودات في الفرز.", "Create a draft to explore structure and validation. Drafts are never used for screening."), Glyphs.node)
                    val stampShort = rememberStamp(java.time.format.FormatStyle.SHORT)
                    drafts.forEach { d ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { onOpen(d.id) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Glyph(Glyphs.node, p.inkMuted, 20.dp)
                            T(d.name, VT.type.bodyStrong, p.ink, Modifier.weight(1f))
                            T(stampShort(d.updatedUtc), VT.type.caption, p.inkMuted)
                            Glyph(Glyphs.forward, p.inkFaint, 18.dp)
                        }
                        Rule()
                    }
                }
            } else DraftEditor(c, draftId)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DraftEditor(c: AppContainer, id: String) {
    val p = VT.p
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAr = LocalLang.current == Lang.AR
    var draft by remember { mutableStateOf<PolicyDraftEntity?>(null) }
    var pkg by remember { mutableStateOf<PolicyPackage?>(null) }
    var view by rememberSaveable { mutableStateOf("graph") }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(id) {
        draft = c.ops.drafts().byId(id)
        pkg = draft?.let { c.validator.validateEnvelopeText(it.payloadJson).second }
    }
    val text = draft?.payloadJson
    val report = remember(text) { text?.let { c.validator.validateEnvelopeText(it).first } }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val t = draft?.payloadJson
        if (uri != null && t != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(t.toByteArray()) } }.isSuccess }
            c.audit.record("DRAFT_EXPORT", id, "unsigned draft exported for review", if (ok) "OK" else "FAILED")
        }
    }
    fun save(np: PolicyPackage) {
        val d = draft ?: return
        val payload = c.validator.json.encodeToJsonElement(PolicyPackage.serializer(), np)
        val nd = d.copy(payloadJson = buildJsonObject { put("payload", payload) }.toString(), updatedUtc = System.currentTimeMillis())
        draft = nd; pkg = np
        scope.launch { c.ops.drafts().upsert(nd); c.admin.touch() }
    }
    val pk = pkg ?: run { EmptyState(tr("تعذّر قراءة المسودة", "Draft could not be read"), id, Glyphs.alert); return }
    Row(Modifier.fillMaxSize().padding(horizontal = bodyInset(), vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(Modifier.weight(0.58f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Segmented(listOf("graph" to tr("مخطط", "Graph"), "list" to tr("قائمة", "List")), view, { view = it }, Modifier.passport("editor.view"))
                Spacer(Modifier.weight(1f))
                Key(tr("تصدير للمراجعة", "Export for review"), { exporter.launch("${pk.policyId}-draft.json") }, icon = Glyphs.export, tone = KeyTone.GHOST)
            }
            Spacer(Modifier.height(8.dp))
            if (view == "graph") DependencyGraph(pk, selected, { selected = it }, Modifier.weight(1f).fillMaxWidth())
            else {
                val sc = rememberScrollState()
                Column(Modifier.weight(1f).scrollEdge(sc, p.ground, p.ruleStrong).verticalScroll(sc).passport("editor.list")) {
                    pk.questions.forEach { q ->
                        LedgerRow("${q.id} · ${q.section}", q.text.pick(isAr), note = q.appliesWhen?.let { tr("يعتمد على: ", "Depends on: ") + PolicyEngine.refs(it).joinToString() },
                            icon = if (q.appliesWhen != null) Glyphs.node else Glyphs.check, onClick = { selected = q.id })
                    }
                }
            }
        }
        Column(Modifier.weight(0.42f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val q = pk.questions.firstOrNull { it.id == selected }
            if (q != null) {
                Micro("${q.id} · ${tr("تحرير النص", "EDIT TEXT")}", p.brand)
                TextBox(tr("العربية", "Arabic"), q.text.ar, rtl = true) { v -> save(pk.copy(questions = pk.questions.map { if (it.id == q.id) it.copy(text = LText(v, it.text.en)) else it })) }
                TextBox(tr("الإنجليزية", "English"), q.text.en, rtl = false) { v -> save(pk.copy(questions = pk.questions.map { if (it.id == q.id) it.copy(text = LText(it.text.ar, v)) else it })) }
                T(tr("القواعد والأوزان والعتبات لا تُحرَّر هنا؛ تأتي فقط من مصدر معتمد.", "Rules, weights and thresholds are not edited here; they only come from an approved source."), VT.type.caption, p.inkMuted)
            } else T(tr("اختر سؤالًا لتحرير نصه.", "Select a question to edit its text."), VT.type.body, p.inkMuted)
            Spacer(Modifier.height(6.dp))
            report?.let { ReportView(it) }
        }
    }
}

@Composable
private fun TextBox(label: String, value: String, rtl: Boolean, onChange: (String) -> Unit) {
    val p = VT.p
    var v by remember(value) { mutableStateOf(value) }
    Column {
        T(label, VT.type.caption, p.inkMuted)
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides if (rtl) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr) {
            BasicTextField(v, { v = it.take(240); onChange(v) }, Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(KeyShape).background(p.sunk).border(1.dp, p.ruleStrong, KeyShape).padding(12.dp),
                textStyle = VT.type.body.copy(color = p.ink), cursorBrush = SolidColor(p.brand))
        }
    }
}

/** Real dependency graph: one column per section (headed once), an edge for every appliesWhen reference. Scrolls instead of squeezing nodes. */
@Composable
private fun DependencyGraph(pk: PolicyPackage, selected: String?, onSelect: (String) -> Unit, modifier: Modifier) {
    val p = VT.p
    val isAr = LocalLang.current == Lang.AR
    val sections = pk.questions.map { it.section }.distinct()
    val pos = remember(pk) {
        val m = mutableMapOf<String, Pair<Int, Int>>()
        sections.forEachIndexed { si, s -> pk.questions.filter { it.section == s }.forEachIndexed { qi, q -> m[q.id] = si to qi } }
        m
    }
    val rows = (pos.values.maxOfOrNull { it.second } ?: 0) + 1
    val rowH = 68.dp; val headH = 28.dp
    val sc = rememberScrollState()
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.passport("editor.graph")) {
        val colW = maxWidth / sections.size
        val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
        Box(Modifier.fillMaxSize().scrollEdge(sc, p.ground, p.ruleStrong).verticalScroll(sc)) {
            Box(Modifier.fillMaxWidth().height(headH + rowH * rows)) {
                Canvas(Modifier.fillMaxSize()) {
                    fun x(si: Int) = colW.toPx() * (si + 0.5f)
                    fun anchor(id: String, top: Boolean): Offset {
                        val (si, qi) = pos.getValue(id); val cx = x(si)
                        val y = headH.toPx() + rowH.toPx() * qi + if (top) 6.dp.toPx() else rowH.toPx() - 6.dp.toPx()
                        return Offset(if (rtl) size.width - cx else cx, y)
                    }
                    // section datum lines
                    sections.indices.forEach { si -> val cx = x(si).let { if (rtl) size.width - it else it }
                        drawLine(p.rule, Offset(cx, headH.toPx() - 4.dp.toPx()), Offset(cx, size.height), 1.dp.toPx()) }
                    pk.questions.forEach { q -> q.appliesWhen?.let { PolicyEngine.refs(it) }?.forEach { r: String ->
                        if (r in pos) {
                            val hot = q.id == selected || r == selected
                            val a = anchor(r, top = false); val b = anchor(q.id, top = true)
                            val path = androidx.compose.ui.graphics.Path().apply { moveTo(a.x, a.y); cubicTo(a.x, a.y + 28.dp.toPx(), b.x, b.y - 28.dp.toPx(), b.x, b.y) }
                            drawPath(path, if (hot) p.brand else p.inkFaint, style = androidx.compose.ui.graphics.drawscope.Stroke(if (hot) 2.dp.toPx() else 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))))
                            drawCircle(if (hot) p.brand else p.inkFaint, 3.dp.toPx(), b)
                        }
                    } }
                }
                sections.forEachIndexed { si, s ->
                    Box(Modifier.padding(start = colW * si + 8.dp).size(colW - 16.dp, headH), contentAlignment = Alignment.CenterStart) { Micro(s.name, p.inkMuted) }
                }
                pk.questions.forEach { q ->
                    val (si, qi) = pos.getValue(q.id)
                    val on = q.id == selected
                    Box(Modifier.padding(start = colW * si + 8.dp, top = headH + rowH * qi + 6.dp).size(colW - 16.dp, rowH - 12.dp)
                        .clip(KeyShape).background(if (on) p.brandSoft else p.raised).border(if (on) 2.dp else 1.dp, if (on) p.brand else p.rule, KeyShape)
                        .clickable { onSelect(q.id) }.padding(horizontal = 10.dp).semantics(mergeDescendants = true) {}, contentAlignment = Alignment.CenterStart) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            T(q.id, VT.type.bodyStrong, if (on) p.brand else p.ink)
                            T(q.text.pick(isAr), VT.type.caption, p.inkMuted, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================================  S26 BACKUP

@Composable
fun BackupScreen(c: AppContainer, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pass by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var pending by remember { mutableStateOf<ByteArray?>(null) }
    var busy by remember { mutableStateOf(false) }
    val tWeak = tr("عبارة المرور 12 حرفًا على الأقل", "Passphrase must be at least 12 characters")
    val tOk = tr("تم إنشاء النسخة المشفّرة", "Encrypted backup written")
    val tRestored = tr("تمت الاستعادة والتحقق", "Restored and verified")
    val tBad = tr("عبارة مرور خاطئة أو ملف معدَّل — لم يتغير شيء", "Wrong passphrase or modified file — nothing changed")
    val tNot = tr("الملف ليس نسخة V-TRIAGE", "Not a V-TRIAGE backup file")
    val creator = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) { busy = true; scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { c.backup.write(it, pass.toCharArray(), BuildConfig.VERSION_NAME) } } }
            status = if (r.isSuccess) true to tOk else false to (r.exceptionOrNull()?.message ?: "error"); busy = false
        } }
    }
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { pending = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(uri)!!.use { c.backup.read(it) } }.getOrNull() } }
    }
    Scene("S26", tr("النسخ الاحتياطي والاستعادة", "Backup & restore"), onBack) {
        AdminGate(c) {
            val p = VT.p
            val strong = BackupCodec.validPassphrase(pass.toCharArray())
            Row(Modifier.fillMaxSize().padding(horizontal = bodyInset(), vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column(Modifier.weight(0.5f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Micro(tr("عبارة المرور (لا تُخزَّن)", "PASSPHRASE (NEVER STORED)"), p.inkMuted)
                    BasicTextField(pass, { pass = it.take(128) }, Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(KeyShape).background(p.sunk).border(1.dp, if (strong) p.ruleStrong else p.warn, KeyShape).padding(14.dp).passport("backup.passphrase"),
                        textStyle = VT.type.body.copy(color = p.ink), cursorBrush = SolidColor(p.brand), singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                    if (!strong) T(tWeak, VT.type.caption, p.warn)
                    T(tr("AES-256-GCM بمفتاح مشتق PBKDF2 (210 ألف تكرار). البيان موثَّق ضمن التشفير. فقدان العبارة يعني فقدان النسخة.",
                        "AES-256-GCM with a PBKDF2-derived key (210k iterations). The manifest is authenticated. Losing the passphrase means losing the backup."), VT.type.caption, p.inkMuted)
                    Key(tr("إنشاء نسخة مشفّرة", "Create encrypted backup"), { creator.launch("vtriage-${java.time.LocalDate.now()}.vtbk") }, Modifier.fillMaxWidth().passport("backup.create"),
                        icon = Glyphs.vault, tone = KeyTone.PRIMARY, enabled = strong && !busy, shape = ChamferShape(Geo.chamferSmall), height = 56.dp)
                    status?.let { (ok, m) -> T(m, VT.type.bodyStrong, if (ok) p.ok else p.routes.critical, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
                }
                Column(Modifier.weight(0.5f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Key(tr("اختيار ملف للاستعادة", "Choose a file to restore"), { opener.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth().passport("backup.open"), icon = Glyphs.vault)
                    val bytes = pending
                    if (bytes != null) {
                        val man = remember(bytes) { runCatching { BackupCodec.peek(bytes) }.getOrNull() }
                        if (man == null) T(tNot, VT.type.bodyStrong, p.routes.critical)
                        else {
                            LedgerRow(tr("الصيغة", "Format"), man.format)
                            LedgerRow(tr("أُنشئت", "Created"), rememberStamp()(man.createdUtc))
                            LedgerRow(tr("الإصدار", "App version"), man.appVersion)
                            LedgerRow(tr("المحتوى", "Contents"), man.counts.entries.joinToString(" · ") { "${it.key} ${it.value}" })
                            T(tr("الاستعادة تستبدل كل البيانات المحلية بمحتوى الملف بعد التحقق الكامل. عند أي فشل يُعاد الوضع السابق.", "Restore replaces all local data with the file's content after full verification. Any failure restores the previous state."), VT.type.caption, p.warn)
                            Key(tr("تحقق واستعد", "Verify & restore"), {
                                busy = true
                                scope.launch {
                                    status = try { c.backup.restore(bytes, pass.toCharArray()); true to tRestored }
                                    catch (e: BackupError.WrongPassphraseOrTampered) { false to tBad }
                                    catch (e: BackupError.NotABackup) { false to tNot }
                                    catch (e: Throwable) { false to (e.message ?: "error") }
                                    busy = false
                                }
                            }, Modifier.fillMaxWidth().passport("backup.restore"), icon = Glyphs.undo, tone = KeyTone.CRITICAL, enabled = strong && !busy)
                        }
                    }
                }
            }
        }
    }
}

