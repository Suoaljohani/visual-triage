package lab.vtriage.feature.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import lab.vtriage.core.LText
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.Field
import lab.vtriage.ui.kit.GhostBtn
import lab.vtriage.ui.kit.Modal
import lab.vtriage.ui.kit.Tap
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.onColor
import lab.vtriage.ui.theme.tr

/** Arabic + English side by side. */
@Composable
fun LTextEdit(label: String, value: LText, onChange: (LText) -> Unit, modifier: Modifier = Modifier, singleLine: Boolean = true) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Field(value.ar, { onChange(value.copy(ar = it)) }, Modifier.weight(1f), label = "$label — عربي", singleLine = singleLine, direction = androidx.compose.ui.text.style.TextDirection.Rtl)
        Field(value.en, { onChange(value.copy(en = it)) }, Modifier.weight(1f), label = "$label — English", singleLine = singleLine, direction = androidx.compose.ui.text.style.TextDirection.Ltr)
    }
}

val Swatches = listOf(
    0xFFE5484D, 0xFFFF6B6B, 0xFFF2994A, 0xFFE9B949, 0xFFF5C451, 0xFF9ECC3B, 0xFF2FB59A, 0xFF3CCB9B, 0xFF14B8A6, 0xFF35B6F0,
    0xFF4C9EEB, 0xFF0B5CAD, 0xFF6366F1, 0xFF8B7CFF, 0xFF9B7BE8, 0xFFD946EF, 0xFFEC4899, 0xFF8C4A12, 0xFF607D8B, 0xFF94A3B8,
    0xFF1E293B, 0xFF0A1018, 0xFF071512, 0xFF0D0B1E, 0xFFFFFFFF, 0xFFF1ECE3, 0xFFEEF2F6, 0xFF000000,
)

@Composable
fun ColorPick(label: String, value: Long?, onChange: (Long?) -> Unit, modifier: Modifier = Modifier, allowReset: Boolean = false, fallback: Color? = null) {
    var open by remember { mutableStateOf(false) }
    val c = value?.let { Color(it) } ?: fallback
    Column(modifier) {
        Text(label, style = VT.type.micro, color = VT.p.inkMuted)
        Spacer(Modifier.height(4.dp))
        Tap({ open = true }, Modifier.fillMaxWidth().height(48.dp), color = VT.p.sunk.copy(alpha = 0.7f), border = BorderStroke(1.dp, VT.p.rule)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(c ?: Color.Transparent).border(1.dp, VT.p.ruleStrong, RoundedCornerShape(8.dp)))
                Spacer(Modifier.width(10.dp))
                Text(value?.let { "#%06X".format(it and 0xFFFFFF) } ?: (tr("افتراضي", "Default") + (fallback?.let { " · #%06X".format(it.toArgb() and 0xFFFFFF) } ?: "")), style = VT.type.label, color = VT.p.ink)
            }
        }
    }
    if (open) Modal({ open = false }, maxWidth = 640.dp) {
        Text(label, style = VT.type.title, color = VT.p.ink)
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Swatches.forEach { s ->
                Tap({ onChange(s); open = false }, Modifier.size(52.dp), shape = CircleShape, color = Color(s), border = BorderStroke(2.dp, if (s == value) VT.p.ink else VT.p.rule)) {
                    if (s == value) Icon(Glyphs.done, null, tint = onColor(Color(s)))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        var hex by remember { mutableStateOf(value?.let { "%06X".format(it and 0xFFFFFF) } ?: "") }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(hex, { hex = it.filter { ch -> ch.isLetterOrDigit() }.take(6).uppercase() }, Modifier.weight(1f), label = tr("رمز اللون (HEX)", "Hex colour"), placeholder = "35B6F0")
            GhostBtn(tr("تطبيق", "Apply"), {
                hex.toLongOrNull(16)?.takeIf { hex.length == 6 }?.let { onChange(0xFF000000 or it); open = false }
            })
            if (allowReset) GhostBtn(tr("افتراضي", "Default"), { onChange(null); open = false })
        }
    }
}

@Composable
fun IconPick(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, tint: Color = VT.p.primary) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, style = VT.type.micro, color = VT.p.inkMuted)
        Spacer(Modifier.height(4.dp))
        Tap({ open = true }, Modifier.fillMaxWidth().height(48.dp), color = VT.p.sunk.copy(alpha = 0.7f), border = BorderStroke(1.dp, VT.p.rule)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Glyphs.of(value), null, tint = tint, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(10.dp))
                Text(value.ifBlank { tr("بدون", "None") }, style = VT.type.label, color = VT.p.ink)
            }
        }
    }
    if (open) Modal({ open = false }, maxWidth = 820.dp) {
        Text(label, style = VT.type.title, color = VT.p.ink)
        Spacer(Modifier.height(12.dp))
        LazyVerticalGrid(GridCells.Adaptive(64.dp), Modifier.height(380.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("" to null) + Glyphs.catalog.map { it.first to it.second }) { (k, v) ->
                val sel = k == value
                Tap({ onChange(k); open = false }, Modifier.size(64.dp), color = if (sel) VT.p.primary else VT.p.raised, label = k) {
                    if (v != null) Icon(v, null, tint = if (sel) VT.p.onPrimary else VT.p.ink, modifier = Modifier.size(30.dp))
                    else Text("—", style = VT.type.title, color = VT.p.inkMuted)
                }
            }
        }
    }
}

/** Multi-select chips. */
@Composable
fun <T> ChipSelect(items: List<T>, selected: Set<T>, label: (T) -> String, color: (T) -> Color, onToggle: (T) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { it ->
            val sel = it in selected
            val c = color(it)
            Tap({ onToggle(it) }, Modifier.height(44.dp), shape = RoundedCornerShape(50), color = if (sel) c else c.copy(alpha = 0.12f), scaleTo = 0.94f) {
                Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (sel) { Icon(Glyphs.done, null, tint = onColor(c), modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
                    Text(label(it), style = VT.type.label, color = if (sel) onColor(c) else VT.p.ink)
                }
            }
        }
    }
}

@Composable
fun Stepper(label: String, value: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier, step: Int = 10, range: IntRange = 0..1000) {
    Column(modifier) {
        Text(label, style = VT.type.micro, color = VT.p.inkMuted)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tap({ onChange((value - step).coerceIn(range)) }, Modifier.size(48.dp), color = VT.p.raised) { Text("−", style = VT.type.title, color = VT.p.ink) }
            Text("$value", style = VT.type.title, color = VT.p.ink, modifier = Modifier.width(72.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Tap({ onChange((value + step).coerceIn(range)) }, Modifier.size(48.dp), color = VT.p.raised) { Text("+", style = VT.type.title, color = VT.p.ink) }
        }
    }
}

@Composable
fun Confirm(title: String, body: String, confirm: String, danger: Boolean = false, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Modal(onDismiss, maxWidth = 560.dp) {
        Text(title, style = VT.type.title, color = VT.p.ink)
        Spacer(Modifier.height(8.dp))
        Text(body, style = VT.type.body, color = VT.p.inkMuted)
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            lab.vtriage.ui.kit.Btn(confirm, onConfirm, Modifier.weight(1f), color = if (danger) VT.p.danger else VT.p.primary)
            GhostBtn(tr("إلغاء", "Cancel"), onDismiss)
        }
    }
}
