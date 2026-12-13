package lab.vtriage.feature.admin

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lab.vtriage.BuildConfig
import lab.vtriage.core.Protocol
import lab.vtriage.core.Severity
import lab.vtriage.core.Validator
import lab.vtriage.data.AdminAuth
import lab.vtriage.data.BackupError
import lab.vtriage.data.Exporter
import lab.vtriage.feature.MainVM
import lab.vtriage.ui.icons.Glyphs
import lab.vtriage.ui.kit.Btn
import lab.vtriage.ui.kit.Field
import lab.vtriage.ui.kit.GhostBtn
import lab.vtriage.ui.kit.Modal
import lab.vtriage.ui.kit.Panel
import lab.vtriage.ui.kit.Pill
import lab.vtriage.ui.kit.SectionTitle
import lab.vtriage.ui.kit.Segmented
import lab.vtriage.ui.kit.iso
import lab.vtriage.ui.kit.rememberHaptics
import lab.vtriage.ui.theme.VT
import lab.vtriage.ui.theme.tr

private fun stamp(utc: Long) = Exporter.local(utc, java.util.TimeZone.getDefault().getOffset(utc) / 60000)

@Composable
fun ProtocolAdmin(vm: MainVM, avm: AdminVM) {
    val p = VT.p
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val ap by vm.active.collectAsStateWithLifecycle()
    val versions by avm.versions.collectAsStateWithLifecycle()
    val draft by avm.draft.collectAsStateWithLifecycle()
    var approving by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    val ar = VT.ar
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val d = draft ?: return@rememberLauncherForActivityResult
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(Protocol.encode(d, pretty = true).toByteArray()) } }.isSuccess }
            Toast.makeText(ctx, if (ok) "✓" else "✕", Toast.LENGTH_SHORT).show()
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val parsed = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(uri)?.use { Protocol.decode(it.readBytes().decodeToString()) } }.getOrNull() }
            if (parsed == null) Toast.makeText(ctx, if (ar) "ملف غير صالح" else "Invalid file", Toast.LENGTH_LONG).show()
            else {
                avm.loadDraft(parsed)
                val errs = Validator.check(parsed).count { it.severity == Severity.ERROR }
                Toast.makeText(ctx, if (ar) "تم التحميل كمسودة — راجعها ثم انشر ($errs أخطاء)" else "Loaded as draft — review then publish ($errs errors)", Toast.LENGTH_LONG).show()
            }
        }
    }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Panel(Modifier.weight(0.5f).fillMaxHeight()) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle(tr("الاعتماد", "Approval"))
                val a = ap
                if (a != null) {
                    Text(tr("الإصدار النشط: ", "Active version: ") + iso("v${a.version}"), style = VT.type.heading, color = p.ink)
                    if (a.approved) {
                        Pill(tr("معتمد", "Approved"), p.ok, icon = Glyphs.verified, filled = true)
                        Text(tr("اعتمده: ", "Approved by: ") + "${a.entity.approvedBy} — ${a.entity.approvedRole}", style = VT.type.body, color = p.ink)
                        Text(iso(stamp(a.entity.approvedUtc ?: 0)), style = VT.type.caption, color = p.inkMuted)
                        if (!a.entity.approvalNote.isNullOrBlank()) Text(a.entity.approvalNote.orEmpty(), style = VT.type.caption, color = p.inkMuted)
                    } else {
                        Pill(tr("غير معتمد بعد", "Not yet approved"), p.warn, icon = Glyphs.warning)
                        Text(
                            tr("سجّل اسم وصفة المسؤول الذي راجع الأسئلة والمسارات واعتمدها في المنشأة. التطبيق يعمل قبل الاعتماد لكن يظهر تنبيه للممرضين.",
                                "Record the name and role of the person who reviewed and approved the questions and routes for your facility. The app works before approval but nurses see a notice."),
                            style = VT.type.body, color = p.inkMuted,
                        )
                        Btn(tr("تسجيل الاعتماد", "Record approval"), { approving = true }, icon = Glyphs.verified)
                    }
                }
                SectionTitle(tr("استيراد وتصدير", "Import / export"))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostBtn(tr("تصدير JSON", "Export JSON"), { export.launch("vtriage-protocol-${LocalDate.now()}.json") }, icon = Glyphs.download)
                    GhostBtn(tr("استيراد JSON", "Import JSON"), { import.launch(arrayOf("application/json", "text/plain", "*/*")) }, icon = Glyphs.upload)
                }
                Text(tr("الاستيراد يحمّل الملف كمسودة، ولا يصل للممرضين إلا بعد النشر.", "Import loads the file as a draft; nurses only get it after Publish."), style = VT.type.caption, color = p.inkMuted)
                GhostBtn(tr("استعادة البروتوكول الأولي كمسودة", "Load the starter protocol as draft"), { confirmReset = true }, icon = Glyphs.restore)
            }
        }
        Panel(Modifier.weight(0.5f).fillMaxHeight()) {
            SectionTitle(tr("الإصدارات", "Versions"))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(versions, key = { it.version }) { v ->
                    Row(Modifier.fillMaxWidth().clip(VT.shapeSm).background(if (v.active) p.primarySoft else p.sunk.copy(alpha = 0.4f)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(iso("v${v.version}"), style = VT.type.title, color = if (v.active) p.primary else p.ink, modifier = Modifier.width(64.dp))
                        Column(Modifier.weight(1f)) {
                            Text(v.note, style = VT.type.bodyStrong, color = p.ink)
                            Text(iso(stamp(v.createdUtc)) + (v.approvedBy?.let { tr(" · معتمد من ", " · approved by ") + it } ?: ""), style = VT.type.caption, color = p.inkMuted)
                        }
                        if (v.active) Pill(tr("نشط", "Active"), p.ok)
                        else GhostBtn(tr("استعادة", "Restore"), { avm.restore(v.version) }, icon = Glyphs.restore)
                    }
                }
            }
        }
    }
    if (approving) ap?.let { a -> ApproveModal(avm, a.version) { approving = false } }
    if (confirmReset) Confirm(tr("تحميل البروتوكول الأولي؟", "Load starter protocol?"), tr("سيستبدل المسودة الحالية (لن يُنشر حتى تضغط نشر).", "Replaces the current draft (not published until you press Publish)."), tr("تحميل", "Load"), false, { confirmReset = false }) {
        confirmReset = false; avm.resetToStarter()
    }
}

@Composable
private fun ApproveModal(avm: AdminVM, version: Int, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    val ar = VT.ar
    Modal(onDone) {
        Text(tr("اعتماد الإصدار ", "Approve version ") + iso("v$version"), style = VT.type.title, color = VT.p.ink)
        Text(tr("يُسجَّل في سجل التدقيق. أدخل بيانات المعتمِد الحقيقي فقط.", "Recorded in the audit log. Enter the real approver only."), style = VT.type.caption, color = VT.p.inkMuted)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(name, { name = it.take(80) }, Modifier.weight(1f), label = tr("اسم المعتمِد", "Approver name"))
            Field(role, { role = it.take(80) }, Modifier.weight(1f), label = tr("الصفة / المنصب", "Role / title"))
        }
        Spacer(Modifier.height(10.dp))
        Field(note, { note = it.take(200) }, Modifier.fillMaxWidth(), label = tr("ملاحظة (مثل رقم محضر اللجنة)", "Note (e.g. committee minute ref.)"))
        Spacer(Modifier.height(10.dp))
        Field(pin, { pin = it.filter(Char::isDigit).take(12) }, Modifier.width(240.dp), label = tr("رمز المدير للتأكيد", "Admin PIN to confirm"), password = true)
        err?.let { Text(it, style = VT.type.label, color = VT.p.danger) }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(tr("اعتماد", "Approve"), {
                scope.launch {
                    if (avm.verify(pin) == AdminAuth.Result.Ok) { avm.approve(version, name, role, note); onDone() }
                    else err = if (ar) "رمز غير صحيح" else "Wrong PIN"
                }
            }, Modifier.weight(1f), icon = Glyphs.verified, enabled = name.isNotBlank() && role.isNotBlank() && pin.length >= 6)
            GhostBtn(tr("إلغاء", "Cancel"), onDone)
        }
    }
}

@Composable
fun DataAdmin(avm: AdminVM) {
    val p = VT.p
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val h = rememberHaptics()
    var pass by remember { mutableStateOf("") }
    var pass2 by remember { mutableStateOf("") }
    var restorePass by remember { mutableStateOf("") }
    var pendingRestore by remember { mutableStateOf<ByteArray?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    var confirmWipe by remember { mutableStateOf(false) }
    var keepDays by remember { mutableStateOf(90) }
    var confirmPurge by remember { mutableStateOf(false) }
    val ar = VT.ar
    fun t(a: String, e: String) = if (ar) a else e
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openOutputStream(uri)?.use { avm.c.backup.write(it, pass.toCharArray(), BuildConfig.VERSION_NAME) } } }
            msg = if (r.isSuccess) t("تم إنشاء النسخة الاحتياطية المشفّرة", "Encrypted backup created") else t("تعذّر إنشاء النسخة", "Backup failed")
            if (r.isSuccess) { pass = ""; pass2 = ""; h.confirm() } else h.reject()
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            pendingRestore = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(uri)?.use { avm.c.backup.read(it) } }.getOrNull() }
        }
    }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Panel(Modifier.weight(0.5f).fillMaxHeight()) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle(tr("نسخة احتياطية مشفّرة", "Encrypted backup"))
                Text(tr("تشمل السجلات والبروتوكولات والمظهر والصور. تُشفَّر بكلمة مرور لا تقل عن 12 حرفًا (AES-256-GCM).", "Includes records, protocols, appearance and images. Encrypted with a passphrase of 12+ characters (AES-256-GCM)."), style = VT.type.caption, color = p.inkMuted)
                Field(pass, { pass = it }, Modifier.fillMaxWidth(), label = tr("كلمة المرور", "Passphrase"))
                Field(pass2, { pass2 = it }, Modifier.fillMaxWidth(), label = tr("تأكيد كلمة المرور", "Confirm passphrase"))
                Btn(tr("إنشاء نسخة", "Create backup"), { backup.launch("vtriage-backup-${LocalDate.now()}.vtbk") }, icon = Glyphs.backup, enabled = pass.length >= 12 && pass == pass2)
                SectionTitle(tr("استعادة", "Restore"))
                GhostBtn(tr("اختيار ملف نسخة", "Choose a backup file"), { open.launch(arrayOf("*/*")) }, icon = Glyphs.restore)
                msg?.let { Text(it, style = VT.type.bodyStrong, color = p.primary) }
            }
        }
        Panel(Modifier.weight(0.5f).fillMaxHeight()) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle(tr("الاحتفاظ بالسجلات", "Record retention"))
                Segmented(listOf(30 to tr("30 يومًا", "30 days"), 90 to tr("90 يومًا", "90 days"), 180 to tr("180 يومًا", "180 days"), 365 to tr("سنة", "1 year")), keepDays, { keepDays = it }, Modifier.fillMaxWidth())
                GhostBtn(tr("حذف السجلات الأقدم من ذلك", "Delete records older than that"), { confirmPurge = true }, icon = Glyphs.delete)
                SectionTitle(tr("مسح كل السجلات", "Clear all records"))
                Text(tr("لا يمكن التراجع. أنشئ نسخة احتياطية أولًا.", "Cannot be undone. Make a backup first."), style = VT.type.caption, color = p.inkMuted)
                Btn(tr("مسح كل السجلات", "Clear all records"), { confirmWipe = true }, icon = Glyphs.delete, color = p.danger)
            }
        }
    }
    pendingRestore?.let { bytes ->
        Modal({ pendingRestore = null }) {
            Text(tr("استعادة نسخة", "Restore backup"), style = VT.type.title, color = p.ink)
            val man = remember(bytes) { runCatching { lab.vtriage.data.BackupCodec.peek(bytes) }.getOrNull() }
            Text(man?.let { tr("أُنشئت ", "Created ") + iso(stamp(it.createdUtc)) + " · " + it.counts.entries.joinToString { e -> "${e.key}=${e.value}" } } ?: tr("ليست نسخة صالحة", "Not a valid backup"), style = VT.type.caption, color = p.inkMuted)
            Text(tr("ستُستبدل كل البيانات الحالية.", "All current data will be replaced."), style = VT.type.bodyStrong, color = p.warn)
            Spacer(Modifier.height(10.dp))
            Field(restorePass, { restorePass = it }, Modifier.fillMaxWidth(), label = tr("كلمة المرور", "Passphrase"))
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn(tr("استعادة", "Restore"), {
                    scope.launch {
                        msg = try {
                            withContext(Dispatchers.IO) { avm.c.backup.restore(bytes, restorePass.toCharArray()) }; h.confirm(); t("تمت الاستعادة", "Restored")
                        } catch (e: BackupError.WrongPassphraseOrTampered) { h.reject(); t("كلمة مرور خاطئة أو ملف معدّل", "Wrong passphrase or modified file") }
                        catch (e: Throwable) { h.reject(); t("فشلت الاستعادة — لم يتغير شيء", "Restore failed — nothing changed") }
                        pendingRestore = null; restorePass = ""
                    }
                }, Modifier.weight(1f), icon = Glyphs.restore, enabled = man != null && restorePass.length >= 12, color = p.warn)
                GhostBtn(tr("إلغاء", "Cancel"), { pendingRestore = null })
            }
        }
    }
    if (confirmWipe) Confirm(tr("مسح كل السجلات؟", "Clear all records?"), tr("سيتم حذف كل حالات الفرز المحفوظة نهائيًا.", "Every saved triage case will be permanently deleted."), tr("مسح", "Clear"), true, { confirmWipe = false }) {
        confirmWipe = false; scope.launch { avm.c.triage.wipeAll(); msg = t("تم المسح", "Cleared") }
    }
    if (confirmPurge) Confirm(tr("حذف السجلات القديمة؟", "Delete old records?"), tr("الأقدم من $keepDays يومًا.", "Older than $keepDays days."), tr("حذف", "Delete"), true, { confirmPurge = false }) {
        confirmPurge = false; scope.launch { val n = avm.c.triage.deleteBefore(System.currentTimeMillis() - keepDays * 86_400_000L); msg = t("حُذف $n سجل", "$n records deleted") }
    }
}

@Composable
fun SecurityAdmin(avm: AdminVM) {
    val p = VT.p
    val scope = rememberCoroutineScope()
    val audit by avm.audit.collectAsStateWithLifecycle()
    var cur by remember { mutableStateOf("") }
    var n1 by remember { mutableStateOf("") }
    var n2 by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    val ar = VT.ar
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Panel(Modifier.weight(0.4f).fillMaxHeight()) {
            SectionTitle(tr("تغيير رمز المدير", "Change admin PIN"))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(cur, { cur = it.filter(Char::isDigit).take(12) }, Modifier.fillMaxWidth(), label = tr("الرمز الحالي", "Current PIN"), password = true)
                Field(n1, { n1 = it.filter(Char::isDigit).take(12) }, Modifier.fillMaxWidth(), label = tr("الرمز الجديد (6–12 رقمًا)", "New PIN (6–12 digits)"), password = true)
                Field(n2, { n2 = it.filter(Char::isDigit).take(12) }, Modifier.fillMaxWidth(), label = tr("تأكيد الرمز الجديد", "Confirm new PIN"), password = true)
                Btn(tr("حفظ", "Save"), {
                    scope.launch {
                        msg = when {
                            avm.verify(cur) != AdminAuth.Result.Ok -> if (ar) "الرمز الحالي غير صحيح" else "Current PIN is wrong"
                            n1 != n2 -> if (ar) "الرمزان غير متطابقين" else "PINs do not match"
                            avm.setPin(n1) != AdminAuth.Result.Ok -> if (ar) "رمز غير مقبول" else "PIN not accepted"
                            else -> { cur = ""; n1 = ""; n2 = ""; if (ar) "تم تغيير الرمز" else "PIN changed" }
                        }
                    }
                }, icon = Glyphs.save, enabled = cur.length >= 6 && n1.length >= 6)
                msg?.let { Text(it, style = VT.type.bodyStrong, color = p.primary) }
                Spacer(Modifier.height(10.dp))
                Text(tr("التطبيق يعمل دون إنترنت ولا يجمع أي بيانات تعريفية للمرضى.", "The app works fully offline and collects no patient identifiers."), style = VT.type.caption, color = p.inkMuted)
                Text(iso(tr("الإصدار ", "Version ") + BuildConfig.VERSION_NAME), style = VT.type.caption, color = p.inkFaint)
            }
        }
        Panel(Modifier.weight(0.6f).fillMaxHeight()) {
            SectionTitle(tr("سجل التدقيق", "Audit log"))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(audit, key = { it.id }) { e ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(if (e.result == "OK") p.ok else p.warn))
                        Spacer(Modifier.width(10.dp))
                        Text(iso(stamp(e.atUtc)), style = VT.type.caption, color = p.inkMuted, modifier = Modifier.width(140.dp))
                        Text(e.type, style = VT.type.label, color = p.ink, modifier = Modifier.width(170.dp))
                        Text(iso(e.detail), style = VT.type.caption, color = p.inkMuted, modifier = Modifier.weight(1f), maxLines = 2)
                    }
                }
            }
        }
    }
}
