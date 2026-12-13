package lab.vtriage.feature.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import lab.vtriage.core.LText
import lab.vtriage.core.Protocol
import lab.vtriage.core.RouteDef
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.Btn
import lab.vtriage.ui.kit.Empty
import lab.vtriage.ui.kit.GhostBtn
import lab.vtriage.ui.kit.IconBtn
import lab.vtriage.ui.kit.Mark
import lab.vtriage.ui.kit.Panel
import lab.vtriage.ui.kit.Pill
import lab.vtriage.ui.kit.SectionTitle
import lab.vtriage.ui.kit.Switch
import lab.vtriage.ui.kit.Tap
import lab.vtriage.ui.kit.enter
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.onColor
import lab.vtriage.ui.theme.tr

@Composable
fun RoutesEditor(avm: AdminVM) {
    val d by avm.draft.collectAsStateWithLifecycle()
    val selId by avm.selectedRoute.collectAsStateWithLifecycle()
    val p = d ?: return
    val routes = p.routes.sortedByDescending { it.priority }
    val sel = p.route(selId) ?: routes.firstOrNull()
    TwoPane(
        list = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(6.dp)) {
                Text(tr("المسارات (الأعلى أولوية أولًا)", "Routes (highest priority first)"), style = VT.type.heading, color = VT.p.ink, modifier = Modifier.weight(1f))
                IconBtn(Glyphs.add, tr("مسار جديد", "New route"), { avm.addRoute() }, tint = VT.p.onPrimary, bg = VT.p.primary)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(routes, key = { _, r -> r.id }) { i, r ->
                    val s = r.id == sel?.id
                    val c = Color(r.color)
                    Tap({ avm.selectedRoute.value = r.id }, Modifier.fillMaxWidth().animateItem().enter(i, step = 30), color = if (s) c else Color.Transparent,
                        border = BorderStroke(1.dp, c.copy(alpha = 0.5f)), scaleTo = 0.98f) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Mark(Glyphs.of(r.icon), if (s) onColor(c) else c, size = 40.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(r.name.of(VT.ar), style = VT.type.bodyStrong, color = if (s) onColor(c) else VT.p.ink)
                                Text(tr("أولوية ${r.priority}", "Priority ${r.priority}") + (if (r.immediate) tr(" · فوري", " · immediate") else "") + (if (p.fallbackRoute == r.id) tr(" · افتراضي", " · default") else "") + (if (!r.enabled) tr(" · معطّل", " · disabled") else ""),
                                    style = VT.type.micro, color = if (s) onColor(c).copy(alpha = 0.8f) else VT.p.inkMuted)
                            }
                        }
                    }
                }
            }
        },
        editor = { if (sel == null) Empty(tr("أضف مسارًا", "Add a route"), Glyphs.route) else RouteForm(avm, p, sel) },
    )
}

@Composable
private fun RouteForm(avm: AdminVM, p: Protocol, r: RouteDef) {
    var confirmDelete by remember { mutableStateOf(false) }
    fun upd(f: (RouteDef) -> RouteDef) = avm.updateRoute(r.id, f)
    val c = Color(r.color)
    val ar = VT.ar
    val faint = VT.p.inkMuted
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // live preview of the result hero
        Box(Modifier.fillMaxWidth().height(110.dp).clip(VT.shape).background(c).padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Glyphs.of(r.icon), null, tint = onColor(c), modifier = Modifier.size(64.dp))
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(r.name.of(VT.ar), style = VT.type.display, color = onColor(c))
                    if (!r.location.isBlank) Text(r.location.of(VT.ar), style = VT.type.body, color = onColor(c))
                }
            }
        }
        SectionTitle(tr("بيانات المسار", "Route details")) {
            GhostBtn(tr("حذف", "Delete"), { confirmDelete = true }, icon = Glyphs.delete, color = VT.p.danger, enabled = p.fallbackRoute != r.id)
        }
        LTextEdit(tr("الاسم", "Name"), r.name, { v -> upd { it.copy(name = v) } })
        LTextEdit(tr("اسم مختصر", "Short name"), r.short, { v -> upd { it.copy(short = v) } })
        LTextEdit(tr("الموقع / الاتجاه", "Location / directions"), r.location, { v -> upd { it.copy(location = v) } })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            ColorPick(tr("اللون", "Colour"), r.color, { v -> v?.let { col -> upd { it.copy(color = col) } } }, Modifier.weight(1f))
            IconPick(tr("الأيقونة", "Icon"), r.icon, { v -> upd { it.copy(icon = v) } }, Modifier.weight(1f), tint = c)
            Stepper(tr("الأولوية", "Priority"), r.priority, { v -> upd { it.copy(priority = v) } }, Modifier.weight(1f))
        }
        Switch(r.enabled, { v -> upd { it.copy(enabled = v) } }, tr("مفعّل", "Enabled"), sub = tr("المسار المعطّل لا يُقترح ولا يظهر في الرئيسية", "A disabled route is never proposed or shown"))
        Switch(r.immediate, { v -> upd { it.copy(immediate = v) } }, tr("مسار فوري", "Immediate route"), sub = tr("الوصول إليه يُنهي الأسئلة فورًا (مثل الحالات الحرجة)", "Reaching it ends the questions at once (e.g. critical)"))
        Switch(p.fallbackRoute == r.id, { v -> if (v) avm.edit { it.copy(fallbackRoute = r.id) } }, tr("المسار الافتراضي", "Default route"), sub = tr("يُستخدم عندما لا تحدد الإجابات مسارًا", "Used when no answer points to a route"))

        SectionTitle(tr("التعليمات المعروضة في النتيجة", "Instructions shown in the result")) {
            Btn(tr("تعليمة", "Line"), { upd { it.copy(instructions = it.instructions + LText()) } }, icon = Glyphs.add)
        }
        r.instructions.forEachIndexed { i, ins ->
            Row(verticalAlignment = Alignment.Bottom) {
                LTextEdit("${i + 1}", ins, { v -> upd { it.copy(instructions = it.instructions.mapIndexed { j, x -> if (j == i) v else x }) } }, Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                IconBtn(Glyphs.delete, tr("حذف", "Delete"), { upd { it.copy(instructions = it.instructions.filterIndexed { j, _ -> j != i }) } }, tint = VT.p.danger)
            }
        }
        Text(tr("الاحتياطات الثابتة لهذا المسار", "Precautions always applied to this route"), style = VT.type.micro, color = VT.p.inkMuted)
        ChipSelect(p.precautions.map { it.id }, r.precautions.toSet(), { id -> p.precaution(id)?.name?.of(ar) ?: id }, { id -> p.precaution(id)?.let { Color(it.color) } ?: faint },
            { id -> upd { it.copy(precautions = if (id in it.precautions) it.precautions - id else it.precautions + id) } })
        Spacer(Modifier.height(40.dp))
    }
    if (confirmDelete) Confirm(tr("حذف المسار؟", "Delete route?"), tr("الخيارات التي تشير إليه ستصبح بدون مسار.", "Options pointing to it will have no route."), tr("حذف", "Delete"), true, { confirmDelete = false }) {
        confirmDelete = false; avm.deleteRoute(r.id); avm.selectedRoute.value = null
    }
}

@Composable
fun PrecautionsEditor(avm: AdminVM) {
    val d by avm.draft.collectAsStateWithLifecycle()
    val p = d ?: return
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Panel(Modifier.weight(0.6f).fillMaxHeight()) {
            SectionTitle(tr("الاحتياطات", "Precautions")) { Btn(tr("احتياط", "Precaution"), { avm.addPrecaution() }, icon = Glyphs.add) }
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                p.precautions.forEach { pr ->
                    Column(Modifier.fillMaxWidth().clip(VT.shapeSm).background(VT.p.sunk.copy(alpha = 0.45f)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Mark(Glyphs.of(pr.icon), Color(pr.color))
                            Text(pr.name.of(VT.ar), style = VT.type.bodyStrong, color = VT.p.ink, modifier = Modifier.weight(1f))
                            IconBtn(Glyphs.delete, tr("حذف", "Delete"), { avm.deletePrecaution(pr.id) }, tint = VT.p.danger)
                        }
                        LTextEdit(tr("الاسم", "Name"), pr.name, { v -> avm.updatePrecaution(pr.id) { it.copy(name = v) } })
                        LTextEdit(tr("التفاصيل", "Details"), pr.detail, { v -> avm.updatePrecaution(pr.id) { it.copy(detail = v) } })
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ColorPick(tr("اللون", "Colour"), pr.color, { v -> v?.let { col -> avm.updatePrecaution(pr.id) { it.copy(color = col) } } }, Modifier.weight(1f))
                            IconPick(tr("الأيقونة", "Icon"), pr.icon, { v -> avm.updatePrecaution(pr.id) { it.copy(icon = v) } }, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        Panel(Modifier.weight(0.4f).fillMaxHeight()) {
            SectionTitle(tr("أسباب تغيير المسار", "Route-change reasons")) {
                Btn(tr("سبب", "Reason"), { avm.edit { it.copy(overrideReasons = it.overrideReasons + LText()) } }, icon = Glyphs.add)
            }
            Text(tr("يختار الممرض أحدها عند تغيير المسار المقترح", "The nurse picks one when changing the proposed route"), style = VT.type.caption, color = VT.p.inkMuted)
            Spacer(Modifier.height(8.dp))
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                p.overrideReasons.forEachIndexed { i, r ->
                    Row(verticalAlignment = Alignment.Bottom) {
                        LTextEdit("${i + 1}", r, { v -> avm.edit { it.copy(overrideReasons = it.overrideReasons.mapIndexed { j, x -> if (j == i) v else x }) } }, Modifier.weight(1f))
                        Spacer(Modifier.width(6.dp))
                        IconBtn(Glyphs.delete, tr("حذف", "Delete"), { avm.edit { it.copy(overrideReasons = it.overrideReasons.filterIndexed { j, _ -> j != i }) } }, tint = VT.p.danger)
                    }
                }
                if (p.overrideReasons.isEmpty()) Pill(tr("بدون أسباب لن يمكن تغيير المسار", "Without reasons the route cannot be changed"), VT.p.warn)
            }
        }
    }
}
