package lab.vtriage.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import lab.vtriage.data.Lang
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.theme.UiText
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.t
import lab.vtriage.ui.theme.ui

/** Screen header: back (optional), title block, then actions. */
@Composable
fun TopBar(
    title: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    onBack: (() -> Unit)? = null,
    leading: @Composable RowScope.() -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) { IconBtn(Glyphs.back, ui(UiText.BACK), onBack); Spacer(Modifier.width(14.dp)) }
        leading()
        Column(Modifier.weight(1f)) {
            Text(title, style = VT.type.title, color = VT.p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, style = VT.type.caption, color = VT.p.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/** Live clock (minute resolution). Western digits everywhere so times read the same in both languages. */
@Composable
fun Clock(modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(20_000) } }
    val ar = VT.ar
    val t = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
    Column(modifier, horizontalAlignment = Alignment.End) {
        Text(t.format(DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)), style = VT.type.title, color = VT.p.ink)
        Text(t.format(DateTimeFormatter.ofPattern("EEEE d MMM", if (ar) Locale.forLanguageTag("ar-u-nu-latn") else Locale.ENGLISH)), style = VT.type.micro, color = VT.p.inkMuted)
    }
}

@Composable
fun LangToggle(lang: Lang, onChange: (Lang) -> Unit) {
    Tap({ onChange(if (lang == Lang.AR) Lang.EN else Lang.AR) }, Modifier.height(48.dp), color = VT.p.raised.copy(alpha = 0.7f), label = "language") {
        Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Glyphs.language, null, tint = VT.p.ink, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (lang == Lang.AR) "EN" else "ع", style = VT.type.label, color = VT.p.ink)
        }
    }
}

/** Amber strip shown everywhere until the facility records an approval of the active protocol. */
@Composable
fun ApprovalStrip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = VT.p
    Tap(onClick, modifier.fillMaxWidth().padding(horizontal = 20.dp), color = p.warn.copy(alpha = 0.16f), scaleTo = 0.99f) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(androidx.compose.foundation.shape.CircleShape).background(p.warn))
            Spacer(Modifier.width(10.dp))
            Text(ui(UiText.NOT_APPROVED), style = VT.type.label, color = p.warn, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Glyphs.forward, null, tint = p.warn, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun BrandBlock(modifier: Modifier = Modifier) {
    val a = VT.look
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (a.showLogo) { Logo(height = 42.dp); Spacer(Modifier.width(14.dp)); Box(Modifier.width(1.dp).height(34.dp).background(VT.p.rule)); Spacer(Modifier.width(14.dp)) }
        Column {
            Text(a.appTitle.t(), style = VT.type.title, color = VT.p.ink, maxLines = 1)
            Text(a.institution.t(), style = VT.type.caption, color = VT.p.inkMuted, maxLines = 1)
        }
    }
}
