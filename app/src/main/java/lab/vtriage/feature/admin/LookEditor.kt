package lab.vtriage.feature.admin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lab.vtriage.core.LText
import lab.vtriage.data.Appearance
import lab.vtriage.data.BackupRepo
import lab.vtriage.data.BgKind
import lab.vtriage.data.Density
import lab.vtriage.data.Mode
import lab.vtriage.data.MotionLevel
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.Field
import lab.vtriage.ui.kit.GhostBtn
import lab.vtriage.ui.kit.LabeledSlider
import lab.vtriage.ui.kit.Panel
import lab.vtriage.ui.kit.SectionTitle
import lab.vtriage.ui.kit.Segmented
import lab.vtriage.ui.kit.Switch
import lab.vtriage.ui.kit.Tap
import lab.vtriage.ui.kit.enter
import lab.vtriage.ui.theme.LocalAppearance
import lab.vtriage.ui.theme.Presets
import lab.vtriage.ui.theme.UiText
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.tr

/** Copies a picked image into app-private storage (downscaled), so it survives and is included in backups. */
suspend fun importImage(ctx: Context, uri: Uri, name: String, maxPx: Int = 2400): String? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var s = 1; while (maxOf(bounds.outWidth, bounds.outHeight) / s > maxPx) s *= 2
        val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) } ?: return@runCatching null
        val dir = File(ctx.filesDir, BackupRepo.MEDIA).apply { mkdirs() }
        dir.listFiles()?.filter { it.name.startsWith(name) }?.forEach { it.delete() }
        val f = File(dir, "${name}_${System.currentTimeMillis()}.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        f.absolutePath
    }.getOrNull()
}

@Composable
fun LookEditor(avm: AdminVM) {
    val a = LocalAppearance.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    fun set(f: (Appearance) -> Appearance) = avm.saveLook(f(a))
    val pickBg = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { importImage(ctx, uri, "background")?.let { path -> avm.saveLook(a.copy(bgKind = BgKind.IMAGE, bgImage = path)) } }
    }
    val pickLogo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { importImage(ctx, uri, "logo", 1000)?.let { path -> avm.saveLook(a.copy(logoImage = path, showLogo = true)) } }
    }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Panel(Modifier.weight(0.55f).fillMaxHeight()) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SectionTitle(tr("الثيم", "Theme"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 3) {
                    Presets.all.forEachIndexed { i, pr ->
                        val sel = pr.id == a.preset
                        Tap({ set { it.copy(preset = pr.id, mode = if (pr.dark) Mode.DARK else Mode.LIGHT, primary = null, accent = null) } },
                            Modifier.weight(1f).height(112.dp).enter(i, step = 40), shape = VT.shapeSm, color = Color(pr.ground),
                            border = BorderStroke(if (sel) 3.dp else 1.dp, if (sel) VT.p.primary else VT.p.rule)) {
                            Column(Modifier.fillMaxSize().padding(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf(pr.primary, pr.accent, pr.danger, pr.ok).forEach { Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(Color(it))) }
                                }
                                Spacer(Modifier.weight(1f))
                                Box(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(5.dp)).background(Color(pr.panel)))
                                Spacer(Modifier.height(6.dp))
                                Text(if (VT.ar) pr.nameAr else pr.nameEn, style = VT.type.micro, color = Color(pr.ink))
                            }
                        }
                    }
                }
                Segmented(listOf(Mode.DARK to tr("داكن", "Dark"), Mode.LIGHT to tr("فاتح", "Light"), Mode.SYSTEM to tr("حسب الجهاز", "System")), a.mode, { m -> set { it.copy(mode = m) } }, Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ColorPick(tr("اللون الأساسي", "Primary colour"), a.primary, { v -> set { it.copy(primary = v) } }, Modifier.weight(1f), allowReset = true, fallback = VT.p.primary)
                    ColorPick(tr("لون التمييز", "Accent colour"), a.accent, { v -> set { it.copy(accent = v) } }, Modifier.weight(1f), allowReset = true, fallback = VT.p.accent)
                }

                SectionTitle(tr("الخلفية", "Background"))
                Segmented(listOf(BgKind.PRESET to tr("الثيم", "Theme"), BgKind.SOLID to tr("لون", "Solid"), BgKind.GRADIENT to tr("تدرّج", "Gradient"), BgKind.IMAGE to tr("صورة", "Image")),
                    a.bgKind, { k -> if (k == BgKind.IMAGE && a.bgImage == null) pickBg.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) else set { it.copy(bgKind = k) } }, Modifier.fillMaxWidth())
                when (a.bgKind) {
                    BgKind.SOLID -> ColorPick(tr("لون الخلفية", "Background colour"), a.bgColor1, { v -> v?.let { c -> set { it.copy(bgColor1 = c) } } })
                    BgKind.GRADIENT -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ColorPick(tr("اللون الأول", "From"), a.bgColor1, { v -> v?.let { c -> set { it.copy(bgColor1 = c) } } }, Modifier.weight(1f))
                        ColorPick(tr("اللون الثاني", "To"), a.bgColor2, { v -> v?.let { c -> set { it.copy(bgColor2 = c) } } }, Modifier.weight(1f))
                    }
                    BgKind.IMAGE -> {
                        GhostBtn(tr("اختيار صورة أخرى", "Choose another image"), { pickBg.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, icon = Glyphs.image)
                        LabeledSlider(tr("تعتيم الصورة", "Image dim"), a.bgDim, 0f..0.95f, { v -> set { it.copy(bgDim = v) } }, "${(a.bgDim * 100).toInt()}%")
                    }
                    BgKind.PRESET -> {}
                }
                LabeledSlider(tr("شفافية الألواح", "Panel opacity"), a.panelOpacity, 0.5f..1f, { v -> set { it.copy(panelOpacity = v) } }, "${(a.panelOpacity * 100).toInt()}%")

                SectionTitle(tr("الشكل والخط", "Shape & type"))
                LabeledSlider(tr("استدارة الزوايا", "Corner radius"), a.corner.toFloat(), 0f..36f, { v -> set { it.copy(corner = v.toInt()) } }, "${a.corner}dp")
                LabeledSlider(tr("حجم الخط", "Text size"), a.fontScale, 0.85f..1.4f, { v -> set { it.copy(fontScale = v) } }, "${(a.fontScale * 100).toInt()}%")
                Segmented(listOf(Density.COMFORT to tr("مريح", "Comfortable"), Density.COMPACT to tr("مضغوط", "Compact")), a.density, { v -> set { it.copy(density = v) } }, Modifier.fillMaxWidth())

                SectionTitle(tr("الهوية", "Identity"))
                LTextEdit(tr("اسم التطبيق", "App title"), a.appTitle, { v -> set { it.copy(appTitle = v) } })
                LTextEdit(tr("اسم المنشأة / القسم", "Facility / department"), a.institution, { v -> set { it.copy(institution = v) } })
                Switch(a.showLogo, { v -> set { it.copy(showLogo = v) } }, tr("إظهار الشعار", "Show logo"))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostBtn(tr("شعار مخصص", "Custom logo"), { pickLogo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, icon = Glyphs.image)
                    if (a.logoImage != null) GhostBtn(tr("الشعار الأصلي", "Original logo"), { set { it.copy(logoImage = null) } }, icon = Glyphs.restore)
                }

                SectionTitle(tr("الحركة والإحساس", "Motion & feel"))
                Segmented(listOf(MotionLevel.FULL to tr("دائمًا", "Always"), MotionLevel.SYSTEM to tr("حسب الجهاز", "Follow system"), MotionLevel.REDUCED to tr("مخففة", "Reduced")), a.motion, { v -> set { it.copy(motion = v) } }, Modifier.fillMaxWidth())
                Text(tr("\"دائمًا\" تُبقي الحركة حتى لو أوقفها الجهاز (مثل توفير البطارية). المحتوى السريري لا ينتظر الحركة أبدًا.", "\"Always\" keeps motion even if the phone disables it (e.g. battery saver). Clinical content never waits for motion."), style = VT.type.caption, color = VT.p.inkMuted)
                LabeledSlider(tr("سرعة الحركة", "Motion speed"), a.motionSpeed, 0.5f..2f, { v -> set { it.copy(motionSpeed = v) } }, "×${"%.1f".format(a.motionSpeed)}")
                Switch(a.haptics, { v -> set { it.copy(haptics = v) } }, tr("الاهتزاز عند اللمس", "Haptic feedback"), icon = Glyphs.vibration)
                Spacer(Modifier.height(30.dp))
            }
        }
        LivePreview(Modifier.weight(0.45f).fillMaxHeight())
    }
}

/** Miniature of the home board with the current appearance. */
@Composable
private fun LivePreview(modifier: Modifier) {
    val p = VT.p
    Column(modifier) {
        Text(tr("معاينة مباشرة", "Live preview"), style = VT.type.micro, color = p.inkMuted)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(300.dp).clip(VT.shape)) {
            lab.vtriage.ui.kit.AppBackground()
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                lab.vtriage.ui.kit.BrandBlock()
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(0.45f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f).fillMaxWidth().clip(VT.shape).background(p.primary).padding(12.dp)) {
                            Text(lab.vtriage.ui.theme.ui(UiText.START), style = VT.type.heading, color = p.onPrimary, modifier = Modifier.align(Alignment.BottomStart))
                        }
                        Box(Modifier.height(40.dp).fillMaxWidth().clip(VT.shape).background(p.danger).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                            Text(lab.vtriage.ui.theme.ui(UiText.CRITICAL_NOW), style = VT.type.label, color = p.onDanger)
                        }
                    }
                    Column(Modifier.weight(0.55f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0xFFE5484D, 0xFFF2994A, 0xFFE9B949).forEach { c ->
                            Panel(Modifier.weight(1f).fillMaxWidth(), padding = 8.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(Color(c)))
                                    Spacer(Modifier.width(8.dp))
                                    Box(Modifier.height(10.dp).width(80.dp).clip(RoundedCornerShape(3.dp)).background(p.inkFaint))
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(tr("التغييرات في المظهر تُطبّق فورًا على كل الشاشات.", "Appearance changes apply instantly to every screen."), style = VT.type.caption, color = p.inkMuted)
    }
}

@Composable
fun ScreensEditor(avm: AdminVM) {
    val a = LocalAppearance.current
    fun set(f: (Appearance) -> Appearance) = avm.saveLook(f(a))
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Panel(Modifier.weight(0.5f).fillMaxHeight()) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionTitle(tr("الشاشة الرئيسية", "Home board"))
                Switch(a.showCriticalButton, { v -> set { it.copy(showCriticalButton = v) } }, tr("زر الحالة الحرجة", "Critical-now button"), sub = tr("يظهر في الرئيسية وأثناء الفرز", "On home and during triage"))
                Switch(a.showCounts, { v -> set { it.copy(showCounts = v) } }, tr("أعداد اليوم", "Today's counts"))
                Switch(a.showStatus, { v -> set { it.copy(showStatus = v) } }, tr("حالة المسارات (متاح/مزدحم/مغلق)", "Route status (open/busy/closed)"))
                Switch(a.showRecent, { v -> set { it.copy(showRecent = v) } }, tr("شريط آخر الحالات", "Recent cases strip"))
                Switch(a.showClock, { v -> set { it.copy(showClock = v) } }, tr("الساعة والتاريخ", "Clock and date"))
            }
        }
        Panel(Modifier.weight(0.5f).fillMaxHeight()) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SectionTitle(tr("شاشة الأسئلة", "Question screen"))
                Text(tr("عدد أعمدة الخيارات", "Option columns"), style = VT.type.micro, color = VT.p.inkMuted)
                Segmented(listOf(0 to tr("تلقائي", "Auto"), 1 to "1", 2 to "2", 3 to "3", 4 to "4"), a.optionColumns, { v -> set { it.copy(optionColumns = v) } }, Modifier.fillMaxWidth())
                SectionTitle(tr("بعد حفظ الحالة", "After saving a case"))
                Segmented(listOf(0 to tr("يبقى", "Stay"), 5 to tr("٥ ث", "5 s"), 10 to tr("١٠ ث", "10 s"), 20 to tr("٢٠ ث", "20 s")), a.autoReturnSeconds, { v -> set { it.copy(autoReturnSeconds = v) } }, Modifier.fillMaxWidth())
                Text(tr("العودة التلقائية للرئيسية بعد التأكيد", "Return to home automatically after confirming"), style = VT.type.caption, color = VT.p.inkMuted)
            }
        }
    }
}

@Composable
fun TextsEditor(avm: AdminVM) {
    val a = LocalAppearance.current
    Panel(Modifier.fillMaxSize()) {
        SectionTitle(tr("نصوص الواجهة", "Interface texts")) {
            GhostBtn(tr("استعادة الكل", "Reset all"), { avm.saveLook(a.copy(texts = emptyMap())) }, icon = Glyphs.restore)
        }
        Text(tr("اترك الحقل فارغًا لاستخدام النص الافتراضي", "Leave empty to use the default text"), style = VT.type.caption, color = VT.p.inkMuted)
        Spacer(Modifier.height(10.dp))
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            UiText.entries.forEach { k ->
                val v = a.texts[k.name] ?: LText()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                    Field(v.ar, { s -> avm.saveLook(a.copy(texts = a.texts + (k.name to v.copy(ar = s)))) }, Modifier.weight(1f), label = k.default.ar, placeholder = k.default.ar)
                    Field(v.en, { s -> avm.saveLook(a.copy(texts = a.texts + (k.name to v.copy(en = s)))) }, Modifier.weight(1f), label = k.default.en, placeholder = k.default.en)
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}
