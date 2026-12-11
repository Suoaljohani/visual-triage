package lab.vtriage.feature.rooms

import lab.vtriage.ui.kit.rememberStamp
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch
import lab.vtriage.AppContainer
import lab.vtriage.data.RoomEntity
import lab.vtriage.data.RoomState
import lab.vtriage.domain.policy.RouteId
import lab.vtriage.ui.chrome.Scene
import lab.vtriage.ui.chrome.bodyInset
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.EmptyState
import lab.vtriage.ui.kit.Glyph
import lab.vtriage.ui.kit.Key
import lab.vtriage.ui.kit.KeyShape
import lab.vtriage.ui.kit.KeyTone
import lab.vtriage.ui.kit.LedgerRow
import lab.vtriage.ui.kit.Micro
import lab.vtriage.ui.kit.PendingDash
import lab.vtriage.ui.kit.Plate
import lab.vtriage.ui.kit.Rule
import lab.vtriage.ui.kit.StatusChip
import lab.vtriage.ui.kit.T
import lab.vtriage.ui.kit.TightShape
import lab.vtriage.ui.kit.passport
import lab.vtriage.ui.kit.route
import lab.vtriage.ui.kit.routeName
import lab.vtriage.ui.kit.scrollEdge
import lab.vtriage.ui.motion.Curve
import lab.vtriage.ui.motion.Dur
import lab.vtriage.ui.motion.mTween
import lab.vtriage.ui.theme.Lang
import lab.vtriage.ui.theme.LocalLang
import lab.vtriage.ui.theme.Palette
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.tr

@Composable
fun stateName(s: RoomState) = when (s) {
    RoomState.AVAILABLE -> tr("متاحة", "Available"); RoomState.OCCUPIED -> tr("مشغولة", "Occupied")
    RoomState.CLEANING -> tr("قيد التنظيف", "Cleaning"); RoomState.UNAVAILABLE -> tr("غير متاحة", "Unavailable")
    RoomState.UNKNOWN -> tr("غير معروفة", "Unknown")
}

fun stateOf(e: RoomEntity) = runCatching { RoomState.valueOf(e.state) }.getOrDefault(RoomState.UNKNOWN)

/** Room state uses NEUTRAL operational tones (not route colours) + a glyph + the word. */
fun Palette.roomTone(s: RoomState) = when (s) {
    RoomState.AVAILABLE -> ok; RoomState.OCCUPIED -> inkMuted; RoomState.CLEANING -> brand
    RoomState.UNAVAILABLE -> inkFaint; RoomState.UNKNOWN -> warn
}
fun stateGlyph(s: RoomState) = when (s) {
    RoomState.AVAILABLE -> Glyphs.check; RoomState.OCCUPIED -> Glyphs.person; RoomState.CLEANING -> Glyphs.wind
    RoomState.UNAVAILABLE -> Glyphs.close; RoomState.UNKNOWN -> Glyphs.unknown
}

/**
 * S10 ROOM MAP — a configurable schematic (grid units from the local plan, never invented coordinates).
 * The sample plan is flagged ILLUSTRATIVE on screen. Status is manual, per device, and never feeds
 * the screening engine (enforced structurally: the engine has no room input).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomsScreen(c: AppContainer, onBack: () -> Unit, onRoom: (String) -> Unit) {
    val rooms by c.rooms.rooms.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    Scene("S10", tr("خريطة المناطق", "Area map"), onBack) {
        val list = rooms ?: return@Scene
        val p = VT.p
        val inset = bodyInset()
        if (list.isEmpty()) {
            EmptyState(
                tr("لا يوجد مخطط غرف", "No room plan configured"),
                tr("لم يُزوَّد مخطط المستشفى. يمكن تحميل مخطط توضيحي للتدريب فقط، ويظهر موسومًا بأنه توضيحي.", "No hospital plan was supplied. An illustrative sample can be loaded for training only; it stays labelled as illustrative."),
                Glyphs.rooms, Modifier.padding(inset),
            ) { Key(tr("تحميل مخطط توضيحي", "Load illustrative sample"), { scope.launch { c.rooms.seedIllustrative() } }, icon = Glyphs.plus, tone = KeyTone.QUIET) }
            return@Scene
        }
        Row(Modifier.fillMaxSize().padding(horizontal = inset, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            Column(Modifier.weight(0.68f).fillMaxHeight()) {
                if (list.any { it.illustrative }) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip(tr("مخطط توضيحي — ليس مخطط المستشفى", "Illustrative — not the hospital plan"), p.warn, Glyphs.info)
                }
                Spacer(Modifier.height(10.dp))
                Plan(list, Modifier.weight(1f).fillMaxWidth(), onRoom)
            }
            Column(Modifier.weight(0.32f).fillMaxHeight().verticalScroll(rememberScrollState()).passport("rooms.legend"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Micro(tr("الحالة اليدوية · هذا الجهاز", "MANUAL STATUS · THIS DEVICE"), p.inkMuted)
                RoomState.entries.forEach { s ->
                    val n = list.count { stateOf(it) == s }
                    LedgerRow(stateName(s), "$n", icon = stateGlyph(s), accent = p.roomTone(s))
                }
                Spacer(Modifier.height(8.dp))
                T(tr("حالة الغرف لا تغيّر نتيجة الفرز ولا الوجهة المقترحة.", "Room status never changes a screening result or proposed destination."), VT.type.caption, p.inkMuted)
                val last = list.maxOf { it.updatedUtc }
                T(tr("آخر تحديث: ", "Last update: ") + rememberStamp()(last), VT.type.caption, p.inkFaint)
            }
        }
    }
}

@Composable
private fun Plan(rooms: List<RoomEntity>, modifier: Modifier, onRoom: (String) -> Unit) {
    val p = VT.p
    val isAr = LocalLang.current == Lang.AR
    val cols = rooms.maxOf { it.col + it.w }; val rows = rooms.maxOf { it.row + it.h }
    BoxWithConstraints(modifier.passport("rooms.plan")) {
        val gap = 8.dp
        val cw = (maxWidth - gap * (cols - 1)) / cols
        val rh = minOf((maxHeight - gap * (rows - 1)) / rows, 140.dp)
        // corridor datum between plan rows (same lineage as the passage rail)
        Canvas(Modifier.fillMaxSize()) {
            for (r in 1 until rows) {
                val y = (rh + gap).toPx() * r - gap.toPx() / 2
                drawLine(p.rule, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 6f)))
            }
        }
        rooms.forEach { e ->
            val s = stateOf(e)
            val tone by animateColorAsState(p.roomTone(s), mTween(Dur.ROOM, Curve.precision), label = "room")
            val r = RouteId.of(e.route)
            val label = if (isAr) e.labelAr else e.labelEn
            val sn = stateName(s)
            Box(
                Modifier.offset(x = (cw + gap) * e.col, y = (rh + gap) * e.row).size(cw * e.w + gap * (e.w - 1), rh * e.h + gap * (e.h - 1))
                    .clip(TightShape).background(if (s == RoomState.OCCUPIED) p.raised else p.plane)
                    .drawBehind {
                        val st = Stroke(if (s == RoomState.UNKNOWN) 1.5.dp.toPx() else 1.dp.toPx(), pathEffect = if (s == RoomState.UNKNOWN) PendingDash else null)
                        drawRect(tone, style = st)
                        if (s == RoomState.UNAVAILABLE) drawLine(tone, Offset(0f, size.height), Offset(size.width, 0f), 1.dp.toPx())
                        // route relation tick on the logical-start edge (wayfinding only)
                        if (r != null) drawRect(p.route(r), size = androidx.compose.ui.geometry.Size(4.dp.toPx(), size.height),
                            topLeft = Offset(if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl) size.width - 4.dp.toPx() else 0f, 0f))
                    }
                    .clickable(role = Role.Button) { onRoom(e.id) }
                    .semantics { contentDescription = label; stateDescription = sn }
                    .passport("rooms.room.${e.id}")
                    .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            ) {
                val narrow = cw * e.w < 120.dp
                // Stacked, never overlaid: id → name → state. Narrow rooms keep the state glyph (non-colour cue,
                // keyed by the legend) and drop the word; the full state is always in semantics and on S11.
                Column(Modifier.fillMaxSize()) {
                    Micro(e.id, p.inkFaint)
                    T(label, if (narrow) VT.type.caption else VT.type.label, p.ink, maxLines = if (narrow) 1 else 2)
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Glyph(stateGlyph(s), tone, if (narrow) 20.dp else 16.dp)
                        if (!narrow) T(sn, VT.type.caption, tone, maxLines = 1)
                    }
                }
                if (r != null) Glyph(Glyphs.route(r), p.route(r).copy(alpha = 0.8f), 18.dp, Modifier.align(Alignment.TopEnd))
            }
        }
    }
}

private val reasons = listOf("CLEANING_SCHEDULED", "MAINTENANCE", "STAFFING", "OTHER")

@Composable
private fun reasonName(r: String) = when (r) {
    "CLEANING_SCHEDULED" -> tr("تنظيف مجدول", "Scheduled cleaning"); "MAINTENANCE" -> tr("صيانة", "Maintenance")
    "STAFFING" -> tr("توفر الكادر", "Staffing"); else -> tr("أخرى", "Other")
}

/** S11 ROOM DETAIL — manual state change with a coded reason (never free patient text) + audit trail. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomDetailScreen(c: AppContainer, id: String, onBack: () -> Unit) {
    val room by remember(id) { c.rooms.room(id) }.collectAsState(initial = null)
    val events by remember(id) { c.rooms.events(id) }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var reason by rememberSaveable { mutableStateOf<String?>(null) }
    Scene("S11", tr("تفاصيل المنطقة", "Area detail"), onBack) {
        val e = room ?: return@Scene
        val p = VT.p
        val isAr = LocalLang.current == Lang.AR
        val s = stateOf(e)
        val inset = bodyInset()
        Row(Modifier.fillMaxSize().padding(horizontal = inset, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(0.55f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Plate(Modifier.fillMaxWidth().passport("room.plate"), TightShape, p.plane, p.roomTone(s)) {
                    Column(Modifier.padding(18.dp)) {
                        Micro("${e.id}" + if (e.illustrative) tr(" · توضيحي", " · ILLUSTRATIVE") else "", if (e.illustrative) p.warn else p.inkMuted)
                        T(if (isAr) e.labelAr else e.labelEn, VT.type.title, p.ink)
                        RouteId.of(e.route)?.let { r -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Glyph(Glyphs.route(r), p.route(r), 18.dp); T(tr("مرتبطة بمسار: ", "Related stream: ") + routeName(r), VT.type.caption, p.inkMuted)
                        } }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Glyph(stateGlyph(s), p.roomTone(s), 24.dp); T(stateName(s), VT.type.heading, p.roomTone(s))
                        }
                    }
                }
                Micro(tr("سبب التغيير (رمز)", "CHANGE REASON (CODED)"), p.inkMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    reasons.forEach { r -> Key(reasonName(r), { reason = if (reason == r) null else r }, tone = if (reason == r) KeyTone.PRIMARY else KeyTone.QUIET, stateText = if (reason == r) tr("محدد", "Selected") else null) }
                }
                Micro(tr("تعيين الحالة", "SET STATUS"), p.inkMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoomState.entries.forEach { st ->
                        Key(stateName(st), { scope.launch { c.rooms.setState(e.id, st, reason); reason = null } }, Modifier.passport("room.set.${st.name}"),
                            icon = stateGlyph(st), tone = if (st == s) KeyTone.PRIMARY else KeyTone.QUIET, enabled = st != s, height = 52.dp)
                    }
                }
                T(tr("تُسجَّل كل تغييرات الحالة في سجل التدقيق المحلي. لا تؤثر في نتائج الفرز.", "Every change is written to the local audit log. It never affects screening results."), VT.type.caption, p.inkMuted)
            }
            val sc = rememberScrollState()
            Column(Modifier.weight(0.45f).fillMaxHeight().scrollEdge(sc, p.ground, p.ruleStrong).verticalScroll(sc).passport("room.events")) {
                Micro(tr("سجل الحالة · آخر 30", "STATUS LOG · LAST 30"), p.inkMuted)
                if (events.isEmpty()) T(tr("لا توجد تغييرات مسجلة بعد.", "No recorded changes yet."), VT.type.body, p.inkMuted, Modifier.padding(top = 8.dp))
                val f = rememberStamp()
                events.forEach { ev ->
                    val prev = runCatching { RoomState.valueOf(ev.previous) }.getOrDefault(RoomState.UNKNOWN)
                    val next = runCatching { RoomState.valueOf(ev.next) }.getOrDefault(RoomState.UNKNOWN)
                    LedgerRow(f(ev.atUtc), "${stateName(prev)} → ${stateName(next)}", icon = stateGlyph(next), accent = p.roomTone(next),
                        note = ev.reason?.let { reasonName(it) })
                }
            }
        }
    }
}

@Suppress("unused") private val keep = listOf(Color.Unspecified, KeyShape)
