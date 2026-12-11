package lab.vtriage.feature.more

import lab.vtriage.ui.kit.rememberStamp
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lab.vtriage.AppContainer
import lab.vtriage.BuildConfig
import lab.vtriage.data.AppSettings
import lab.vtriage.data.DeviceRole
import lab.vtriage.data.LoadedPolicy
import lab.vtriage.data.MotionPref
import lab.vtriage.data.ThemePref
import lab.vtriage.ui.chrome.Scene
import lab.vtriage.ui.chrome.bodyInset
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.ChamferShape
import lab.vtriage.ui.kit.EmptyState
import lab.vtriage.ui.kit.Glyph
import lab.vtriage.ui.kit.IconKey
import lab.vtriage.ui.kit.Key
import lab.vtriage.ui.kit.KeyTone
import lab.vtriage.ui.kit.LedgerRow
import lab.vtriage.ui.kit.Micro
import lab.vtriage.ui.kit.Plate
import lab.vtriage.ui.kit.Rule
import lab.vtriage.ui.kit.Segmented
import lab.vtriage.ui.kit.StatusChip
import lab.vtriage.ui.kit.T
import lab.vtriage.ui.kit.TightShape
import lab.vtriage.ui.kit.Toggle
import lab.vtriage.ui.kit.passport
import lab.vtriage.ui.kit.scrollEdge
import lab.vtriage.ui.theme.Geo
import lab.vtriage.ui.theme.Lang
import lab.vtriage.ui.theme.LocalLang
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.tr

// =====================================================================================  S16 OUTBREAK

/** S16 — locked unless the ACTIVE approved policy carries an outbreak protocol. Nothing is invented. */
@Composable
fun OutbreakScreen(c: AppContainer, onBack: () -> Unit) {
    val active by produceState<LoadedPolicy?>(null) { value = c.policies.activeClinicalNow() }
    Scene("S16", tr("وضع التفشي", "Outbreak mode"), onBack) {
        val p = VT.p
        val inset = bodyInset()
        val proto = active?.pkg?.outbreak
        if (proto == null) {
            Row(Modifier.fillMaxSize().padding(inset), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Column(Modifier.weight(0.62f).verticalScroll(rememberScrollState()).passport("outbreak.lock"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Micro("S16 · ${tr("مقفل", "LOCKED")}", p.warn)
                    T(tr("لا يوجد بروتوكول تفشٍّ معتمد", "No approved outbreak protocol"), VT.type.title, p.ink)
                    T(tr("يُفعَّل هذا الوضع فقط عندما تتضمن السياسة السريرية النشطة والموقّعة بروتوكول تفشٍّ صادرًا عن الجهة المختصة. لا يقدّم التطبيق معايير أو أسئلة تفشٍّ من عنده.",
                        "This mode activates only when the active, signed clinical policy includes an outbreak protocol from the competent authority. The app supplies no outbreak criteria or questions of its own."), VT.type.body, p.inkMuted)
                    T(tr("الحالة الحالية: ", "Current state: ") + if (active == null) tr("لا سياسة سريرية نشطة", "no active clinical policy") else tr("السياسة النشطة بلا بروتوكول تفشٍّ", "active policy has no outbreak protocol"), VT.type.bodyStrong, p.warn)
                }
                Box(Modifier.weight(0.38f).fillMaxHeight(), contentAlignment = Alignment.Center) { Glyph(Glyphs.outbreak, p.warn.copy(alpha = 0.7f), 120.dp) }
            }
            return@Scene
        }
        val isAr = LocalLang.current == Lang.AR
        Column(Modifier.fillMaxSize().padding(inset).verticalScroll(rememberScrollState()).passport("outbreak.protocol"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StatusChip(tr("من السياسة المعتمدة", "From approved policy"), p.ok, Glyphs.shield)
            T(proto.title.pick(isAr), VT.type.title, p.ink)
            T(proto.summary.pick(isAr), VT.type.body, p.ink)
            proto.validUntil?.let { LedgerRow(tr("ساري حتى", "Valid until"), it) }
        }
    }
}

// =====================================================================================  S20 / S21 REFERENCES

@Composable
fun ReferencesScreen(c: AppContainer, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val refs by c.references.all.collectAsState(initial = null)
    var msg by remember { mutableStateOf<String?>(null) }
    val tOk = tr("تم الاستيراد (غير موثّق)", "Imported (unverified)")
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val name = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } }.getOrNull() }
            val r = c.references.import(uri, name)
            msg = if (r.isSuccess) tOk else r.exceptionOrNull()?.message
        }
    }
    Scene("S20", tr("المراجع", "References"), onBack, trailing = {
        Key(tr("استيراد ملف", "Import file"), { picker.launch(arrayOf("application/pdf", "text/plain")) }, icon = Glyphs.plus, tone = KeyTone.GHOST, modifier = Modifier.passport("refs.import"))
    }) {
        val p = VT.p
        val inset = bodyInset()
        val list = refs ?: return@Scene
        Column(Modifier.fillMaxSize().padding(horizontal = inset, vertical = 10.dp)) {
            msg?.let { T(it, VT.type.bodyStrong, p.inkMuted, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            if (list.isEmpty()) {
                EmptyState(tr("لا توجد مراجع محلية", "No local references"),
                    tr("استورد ملفات PDF أو نصية من هذا الجهاز. تبقى «غير موثّقة» ما لم تُدرج في حزمة سياسة معتمدة.", "Import PDF or text files from this device. They remain 'unverified' unless listed in an approved policy package."), Glyphs.reference)
                return@Column
            }
            val sc = rememberScrollState()
            Column(Modifier.weight(1f).scrollEdge(sc, p.ground, p.ruleStrong).verticalScroll(sc).passport("refs.list")) {
                val day = rememberStamp(time = null)
                list.forEach { r ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable { onOpen(r.id) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Glyph(Glyphs.reference, p.inkMuted, 22.dp)
                        Column(Modifier.weight(1f)) {
                            T(r.title, VT.type.heading, p.ink, maxLines = 2)
                            // Each Latin/number token is a Unicode isolate so the line keeps its order inside Arabic text.
                            val size = if (r.sizeBytes < 1024) "${r.sizeBytes} B" else "${r.sizeBytes / 1024} KB"
                            T(listOf("${r.pages} ${tr("صفحة", "pages")}", iso(size), iso("sha ${r.hash.take(12)}"), day(r.importedUtc)).joinToString(" · "), VT.type.caption, p.inkMuted)
                        }
                        StatusChip(if (r.status == "APPROVED") tr("معتمد", "Approved") else tr("غير موثّق", "Unverified"), if (r.status == "APPROVED") p.ok else p.warn)
                        Glyph(Glyphs.forward, p.inkFaint, 18.dp)
                    }
                    Rule()
                }
            }
        }
    }
}

/** S21 — local reader. PDF pages rendered by the platform PdfRenderer (no WebView, no network). */
@Composable
fun ReaderScreen(c: AppContainer, id: String, onBack: () -> Unit) {
    val ref by produceState<lab.vtriage.data.ReferenceEntity?>(null, id) { value = c.references.byId(id) }
    var page by rememberSaveable { mutableStateOf(0) }
    Scene("S21", ref?.title ?: tr("قارئ المرجع", "Reference reader"), onBack) {
        val r = ref ?: return@Scene
        val p = VT.p
        val file = c.references.file(r)
        Row(Modifier.fillMaxSize().padding(horizontal = bodyInset(), vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.width(200.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip(if (r.status == "APPROVED") tr("معتمد", "Approved") else tr("غير موثّق", "Unverified"), if (r.status == "APPROVED") p.ok else p.warn)
                LedgerRow(tr("الصفحة", "Page"), "${page + 1} / ${r.pages}")
                LedgerRow("SHA-256", r.hash.take(16) + "…")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconKey(Glyphs.back, tr("الصفحة السابقة", "Previous page"), { page = (page - 1).coerceAtLeast(0) }, enabled = page > 0)
                    IconKey(Glyphs.forward, tr("الصفحة التالية", "Next page"), { page = (page + 1).coerceAtMost(r.pages - 1) }, enabled = page < r.pages - 1)
                }
            }
            Plate(Modifier.weight(1f).fillMaxHeight().passport("reader.page"), TightShape, p.plane) {
                if (r.mime == "application/pdf") {
                    val bmp by produceState<Bitmap?>(null, file, page) {
                        value = withContext(Dispatchers.IO) {
                            runCatching {
                                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd -> PdfRenderer(fd).use { pr ->
                                    pr.openPage(page.coerceIn(0, pr.pageCount - 1)).use { pg ->
                                        val scale = 1600f / maxOf(pg.width, pg.height)
                                        Bitmap.createBitmap((pg.width * scale).toInt(), (pg.height * scale).toInt(), Bitmap.Config.ARGB_8888).also {
                                            it.eraseColor(android.graphics.Color.WHITE); pg.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                        }
                                    }
                                } }
                            }.getOrNull()
                        }
                    }
                    bmp?.let { Image(it.asImageBitmap(), tr("صفحة ${page + 1}", "Page ${page + 1}"), Modifier.fillMaxSize().padding(8.dp), contentScale = ContentScale.Fit) }
                        ?: T(tr("تعذّر عرض الصفحة", "Page could not be rendered"), VT.type.body, p.warn, Modifier.padding(16.dp))
                } else {
                    val text by produceState("", file) { value = withContext(Dispatchers.IO) { runCatching { file.readText().take(200_000) }.getOrDefault("") } }
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) { T(text, VT.type.body, p.ink) }
                }
            }
        }
    }
}

// =====================================================================================  S25 SETTINGS

@Composable
fun SettingsScreen(c: AppContainer, onBack: () -> Unit) {
    val s by c.settings.flow.collectAsState(initial = AppSettings())
    val scope = rememberCoroutineScope()
    Scene("S25", tr("الإعدادات", "Settings"), onBack) {
        val p = VT.p
        Row(Modifier.fillMaxSize().padding(horizontal = bodyInset(), vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Column(Modifier.weight(0.5f).fillMaxHeight().verticalScroll(rememberScrollState()).passport("settings.display"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Micro(tr("العرض", "DISPLAY"), p.inkMuted)
                Labeled(Glyphs.language, tr("اللغة", "Language")) { Segmented(listOf(Lang.AR.name to "العربية", Lang.EN.name to "English"), s.lang.name, { scope.launch { c.settings.setLang(Lang.valueOf(it)) } }, Modifier.passport("settings.lang")) }
                Labeled(Glyphs.theme, tr("المظهر", "Theme")) {
                    Segmented(listOf(ThemePref.DARK.name to tr("داكن", "Dark"), ThemePref.LIGHT.name to tr("فاتح", "Light"), ThemePref.SYSTEM.name to tr("النظام", "System")), s.theme.name, { scope.launch { c.settings.setTheme(ThemePref.valueOf(it)) } })
                }
                Labeled(Glyphs.motion, tr("الحركة", "Motion")) {
                    Segmented(listOf(MotionPref.SYSTEM.name to tr("النظام", "System"), MotionPref.REDUCED.name to tr("مخفّضة", "Reduced"), MotionPref.FULL.name to tr("كاملة", "Full")), s.motion.name, { scope.launch { c.settings.setMotion(MotionPref.valueOf(it)) } })
                }
                T(tr("المحتوى السريري لا ينتظر أي حركة في جميع الأوضاع. «مخفّضة» تعرض الحالات النهائية فورًا.", "Clinical content never waits for motion in any mode. 'Reduced' shows end states immediately."), VT.type.caption, p.inkMuted)
                Rule()
                Toggle(tr("الاهتزاز عند التأكيد", "Haptic on confirm"), s.haptic, { v -> scope.launch { c.settings.setHaptic(v) } }, icon = Glyphs.haptic)
                Toggle(tr("صوت النقر", "Click sound"), s.sound, { v -> scope.launch { c.settings.setSound(v) } }, sub = tr("لا يُستخدم الصوت للتنبيهات السريرية", "Sound is never used for clinical alerts"), icon = Glyphs.sound)
            }
            Column(Modifier.weight(0.5f).fillMaxHeight().verticalScroll(rememberScrollState()).passport("settings.device"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Micro(tr("الجهاز", "DEVICE"), p.inkMuted)
                Labeled(Glyphs.person, tr("دور الجهاز", "Device role")) {
                    Segmented(listOf(DeviceRole.ENTRANCE_SCREENING.name to tr("مدخل", "Entrance"), DeviceRole.TRAINING_STATION.name to tr("تدريب", "Training"), DeviceRole.SUPERVISOR.name to tr("مشرف", "Supervisor")),
                        s.role.name, { scope.launch { c.settings.setRole(DeviceRole.valueOf(it)) } })
                }
                LedgerRow(tr("مدة الاحتفاظ بالسجلات", "Record retention"), s.retentionDays?.let { "$it" } ?: tr("غير مُعدّة — تتطلب سياسة محلية معتمدة", "Not configured — requires an approved local policy"), icon = Glyphs.history, accent = p.warn)
                LedgerRow(tr("الشبكة", "Network"), tr("لا يوجد إذن إنترنت في هذا التطبيق", "This app has no internet permission"), icon = Glyphs.shield)
                LedgerRow(tr("الإصدار", "Version"), iso(BuildConfig.VERSION_NAME) + " · " + iso(BuildConfig.APPLICATION_ID), icon = Glyphs.info)
                LedgerRow(tr("الخط", "Typeface"), if (lab.vtriage.ui.theme.Fonts.load(LocalContext.current).second) "Janna LT (owner-provided)" else tr("خط النظام البديل", "System fallback"), icon = Glyphs.language)
                LedgerRow(tr("الوضع السريري", "Clinical mode"), tr("مقفل حتى تفعيل سياسة معتمدة موقّعة", "Locked until a signed approved policy is activated"), icon = Glyphs.lock, accent = p.warn)
            }
        }
    }
}

@Composable
private fun Labeled(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, content: @Composable () -> Unit) {
    val p = VT.p
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Glyph(icon, p.inkMuted, 22.dp)
        T(label, VT.type.bodyStrong, p.ink, Modifier.weight(1f))
        content()
    }
}

/** Left-to-right isolate (LRI … PDI): keeps codes, sizes and hashes intact inside right-to-left lines. */
internal fun iso(s: String) = "\u2066$s\u2069"
