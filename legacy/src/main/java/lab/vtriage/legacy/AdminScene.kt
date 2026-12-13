package lab.vtriage.legacy

import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import lab.vtriage.core.LText
import lab.vtriage.core.Protocol
import lab.vtriage.core.Validator
import lab.vtriage.legacy.Ui.Companion.MATCH
import lab.vtriage.legacy.Ui.Companion.WRAP

/** Admin behind a PIN: protocol (approve, import/export, versions), routes, question texts, look, data, security. */
class AdminScene(m: MainActivity) : Scene(m) {
    enum class Sec(val icon: String, val ar: String, val en: String) {
        PROTOCOL("sys_policy", "البروتوكول والاعتماد", "Protocol & approval"),
        ROUTES("sys_route", "المسارات", "Routes"),
        QUESTIONS("sys_tree", "نصوص الأسئلة", "Question texts"),
        LOOK("sys_palette", "المظهر", "Look"),
        DATA("sys_save", "البيانات", "Data"),
        SECURITY("sys_shield", "الأمان والتدقيق", "Security & audit"),
    }

    private var sec = Sec.PROTOCOL
    private var unlocked = false
    private lateinit var holder: FrameLayout
    private var qSel: String? = null

    override fun build(): View = with(ui) {
        col().apply {
            setPadding(dp(16), dp(12), dp(16), dp(12))
            addView(titleBar(t("الإدارة", "Admin"), "sys_admin"))
            holder = FrameLayout(m)
            addView(holder, lp(MATCH, 0, 1f).margins(top = 10))
            fill()
        }
    }

    private fun fill() {
        holder.removeAllViews()
        holder.addView(if (!unlocked) gate() else main(), FrameLayout.LayoutParams(MATCH, MATCH))
    }

    // ------------------------------------------------------------------ PIN gate
    private fun gate(): View = with(ui) {
        val setup = !s.pinSet
        FrameLayout(m).apply {
            addView(col(Gravity.CENTER_HORIZONTAL).apply {
                setPadding(dp(28), dp(22), dp(28), dp(22)); background = panel(22)
                addView(icon("sys_lock", 40, pal.primary))
                addView(text(if (setup) t("إنشاء رمز الإدارة", "Create admin PIN") else t("رمز الإدارة", "Admin PIN"), 22f, pal.ink, bold = true, center = true), lp(WRAP, WRAP).margins(top = 8))
                if (setup) addView(text(t("4 إلى 8 أرقام. يُطلب لفتح الإدارة واعتماد البروتوكول.", "4 to 8 digits. Needed to open admin and approve the protocol."), 14f, pal.inkMuted, center = true))
                val a = field(t("الرمز", "PIN"), password = true, numeric = true).apply { gravity = Gravity.CENTER; setTextColor(pal.ink) }
                val b = field(t("أعد إدخال الرمز", "Repeat PIN"), password = true, numeric = true).apply { gravity = Gravity.CENTER; setTextColor(pal.ink) }
                addView(a, lp(dp(260), WRAP).margins(top = 10))
                if (setup) addView(b, lp(dp(260), WRAP))
                addView(button(if (setup) t("حفظ الرمز", "Save PIN") else t("دخول", "Unlock"), "sys_done", pal.primary, pal.onPrimary, pal.primary) {
                    val pin = a.text.toString()
                    if (setup) {
                        when {
                            !pin.matches(Regex("\\d{4,8}")) -> m.toast(t("الرمز من 4 إلى 8 أرقام", "PIN must be 4 to 8 digits"))
                            pin != b.text.toString() -> m.toast(t("الرمزان غير متطابقين", "PINs do not match"))
                            else -> { s.setPin(pin); app.store.audit("PIN_SET", "admin", "admin PIN created"); unlocked = true; fill() }
                        }
                    } else {
                        val lock = s.lockedFor()
                        if (lock > 0) m.toast(t("مقفل مؤقتًا، حاول بعد ${lock / 1000} ث", "Locked, try again in ${lock / 1000} s"))
                        else if (s.verify(pin)) { app.store.audit("ADMIN_UNLOCK", "admin", "ok"); unlocked = true; fill() }
                        else { app.store.audit("ADMIN_UNLOCK", "admin", "wrong PIN", "DENIED"); m.toast(t("رمز غير صحيح", "Wrong PIN")); a.setText("") }
                    }
                }, lp(dp(260), WRAP).margins(top = 12))
            }, flp(WRAP, WRAP, Gravity.CENTER))
        }
    }

    private fun main(): View = with(ui) {
        row(Gravity.TOP).apply {
            addView(ScrollView(m).apply {
                addView(col().apply {
                    Sec.values().forEach { x ->
                        val on = x == sec
                        addView(row().apply {
                            minimumHeight = dp(52); setPadding(dp(12), dp(6), dp(12), dp(6))
                            background = pressed(round(if (on) alpha(pal.primary, 0.2f) else pal.panel, 12, 1, if (on) pal.primary else pal.rule), round(pal.raised, 12))
                            addView(icon(x.icon, 22, if (on) readable(pal.primary, pal) else pal.inkMuted))
                            addView(space(w = 10))
                            addView(text(if (ar) x.ar else x.en, 15f, pal.ink, bold = true, lines = 2), lp(0, WRAP, 1f))
                            tap(this, if (ar) x.ar else x.en) { sec = x; fill() }
                        }, lp(MATCH, WRAP).margins(bottom = 8))
                    }
                })
            }, lp(dp(210), MATCH).margins(end = 12))
            val content = when (sec) {
                Sec.PROTOCOL -> protocol(); Sec.ROUTES -> routes(); Sec.QUESTIONS -> questions()
                Sec.LOOK -> look(); Sec.DATA -> data(); Sec.SECURITY -> security()
            }
            addView(content, lp(0, MATCH, 1f))
            enter(content, dy = 10, dur = 200)
        }
    }

    private fun card(vararg children: View): LinearLayout = with(ui) {
        col().apply {
            setPadding(dp(16), dp(14), dp(16), dp(14)); background = panel(18)
            children.forEach { addView(it, lp(MATCH, WRAP).margins(bottom = 6)) }
        }
    }

    private fun scroll(vararg blocks: View): View = with(ui) {
        ScrollView(m).apply { addView(col().apply { blocks.forEach { addView(it, lp(MATCH, WRAP).margins(bottom = 12)) } }) }
    }

    private fun h(s: String) = ui.text(s, 17f, ui.pal.ink, bold = true)
    private fun note(s: String) = ui.text(s, 14f, ui.pal.inkMuted)

    // ------------------------------------------------------------------ protocol
    private fun protocol(): View = with(ui) {
        val v = app.activeVersion()
        val (_, p) = app.protocol()
        val findings = Validator.check(p)
        val status = if (v.approved) chip(t("معتمد: ", "Approved: ") + "${v.approvedBy} (${v.approvedRole}) · ${Fmt.stamp(v.approvedUtc ?: 0)}", pal.ok, icon = "sys_verified")
        else chip(t("غير معتمد — قالب يحتاج مراجعة واعتمادًا", "Not approved — template needs review and approval"), pal.warn, icon = "warning")
        val actions = row().apply {
            if (!v.approved) addView(button(t("اعتماد هذا الإصدار", "Approve this version"), "sys_verified", pal.ok, onColor(pal.ok), pal.ok) { approve(v) }, lp(WRAP, WRAP).margins(end = 8))
            addView(button(t("استيراد JSON", "Import JSON"), "sys_upload") { import() }, lp(WRAP, WRAP).margins(end = 8))
            addView(button(t("تصدير JSON", "Export JSON"), "sys_download") { exportJson(v.version, p) }, lp(WRAP, WRAP))
        }
        val vlist = col()
        app.store.versions().take(30).forEach { x ->
            vlist.addView(row().apply {
                minimumHeight = dp(52)
                addView(text("v${x.version}", 17f, if (x.active) readable(pal.primary, pal) else pal.ink, bold = true), lp(dp(56), WRAP))
                addView(col().apply {
                    addView(text(Fmt.stamp(x.createdUtc) + "  ·  " + x.note, 14f, pal.ink, lines = 1))
                    addView(text(if (x.approved) t("معتمد: ", "Approved: ") + x.approvedBy else t("غير معتمد", "Not approved"), 12f, if (x.approved) readable(pal.ok, pal) else readable(pal.warn, pal), bold = true))
                }, lp(0, WRAP, 1f))
                if (x.active) addView(chip(t("الحالي", "Active"), pal.primary))
                else addView(button(t("استعادة", "Restore"), "sys_restore") {
                    m.confirm(t("استعادة v${x.version}؟", "Restore v${x.version}?"), t("سيُنشأ إصدار جديد بمحتوى v${x.version} ويحتاج اعتمادًا.", "A new version with v${x.version}'s content is created and needs approval."), t("استعادة", "Restore")) {
                        if (app.store.restore(x.version) == null) m.toast(t("تعذّرت الاستعادة: أخطاء في التحقق", "Restore failed: validation errors")); fill()
                    }
                })
            }, lp(MATCH, WRAP).margins(top = 4))
            vlist.addView(rule())
        }
        scroll(
            card(h(t("الإصدار الحالي v", "Active version v") + v.version), note(Fmt.stamp(v.createdUtc) + "  ·  " + v.note), status,
                note(t("كل تعديل يُنشئ إصدارًا جديدًا يحتاج اعتمادًا باسم المعتمِد وصفته. «حرجة الآن» لا تتوقف على الاعتماد.",
                    "Every change creates a new version that needs approval with approver name and role. “Critical now” never waits for approval.")), actions),
            card(h(t("فحص البروتوكول", "Protocol check")), *(if (findings.isEmpty()) arrayOf<View>(chip(t("لا توجد ملاحظات", "No findings"), pal.ok, icon = "check"))
            else findings.map { f -> note("• [${f.severity}] ${f.message}") }.toTypedArray())),
            card(h(t("تحرير شجرة الأسئلة بالكامل", "Full question-tree editing")),
                note(t("لإضافة أسئلة أو تفرعات جديدة: صمّمها في التطبيق الرئيسي (أندرويد 6+) ثم صدّرها JSON واستوردها هنا. أو عدّل النصوص والمسارات مباشرة من الأقسام الأخرى.",
                    "To add questions or branches: build them in the main app (Android 6+), export JSON and import it here. Texts and routes can be edited directly in the other sections."))),
            card(h(t("الإصدارات", "Versions")), vlist),
        )
    }

    private fun approve(v: Version) = with(ui) {
        val name = field(t("اسم المعتمِد", "Approver name"), rtl = ar)
        val role = field(t("الصفة / المنصب", "Role / position"), rtl = ar)
        val noteF = field(t("ملاحظة (اختياري)", "Note (optional)"), rtl = ar)
        val pin = field(t("رمز الإدارة للتأكيد", "Admin PIN to confirm"), password = true, numeric = true)
        val body = col().apply {
            addView(dtext(t("يُسجَّل الاعتماد في سجل التدقيق ويُطلب من جديد لكل إصدار جديد.", "Approval is audited and required again for every new version.")))
            addView(name); addView(role); addView(noteF); addView(pin)
        }
        m.dialog(t("اعتماد v${v.version}", "Approve v${v.version}"), body, t("اعتماد", "Approve")) {
            when {
                name.text.isBlank() || role.text.isBlank() -> { m.toast(t("الاسم والصفة إلزاميان", "Name and role are required")); false }
                !s.verify(pin.text.toString()) -> { m.toast(t("رمز غير صحيح", "Wrong PIN")); false }
                else -> { app.store.approve(v.version, name.text.toString(), role.text.toString(), noteF.text.toString()); fill(); true }
            }
        }
    }

    private fun import() = with(ui) {
        m.openDoc { uri ->
            val text = runCatching { m.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
            val p = text?.let { runCatching { Protocol.decode(it) }.getOrNull() }
            if (p == null) { m.toast(t("الملف ليس بروتوكولًا صالحًا", "Not a valid protocol file")); return@openDoc }
            val f = Validator.check(p)
            val ok = Validator.publishable(p)
            val noteF = field(t("ملاحظة الإصدار", "Version note"), t("مستورد", "imported"), rtl = ar)
            val body = col().apply {
                addView(dtext(L(p.title) + " · " + t("${p.questions.size} سؤال، ${p.routes.size} مسار", "${p.questions.size} questions, ${p.routes.size} routes"), 16f, bold = true))
                if (f.isEmpty()) addView(dtext(t("لا توجد ملاحظات في الفحص", "No validation findings")))
                f.forEach { addView(dtext("• [${it.severity}] ${it.message}", 14f)) }
                if (ok) addView(noteF) else addView(dtext(t("لا يمكن النشر حتى تُصلح الأخطاء", "Cannot publish until errors are fixed"), 15f, bold = true))
            }
            m.dialog(t("استيراد بروتوكول", "Import protocol"), body, if (ok) t("نشر كإصدار جديد", "Publish as new version") else null) {
                app.store.publish(p, noteF.text.toString().ifBlank { "imported" }); fill(); true
            }
        }
    }

    private fun exportJson(version: Int, p: Protocol) = with(ui) {
        m.createDoc("triage-protocol-v$version.json", "application/json") { uri ->
            runCatching {
                m.contentResolver.openOutputStream(uri)!!.use { it.write(Protocol.encode(p, pretty = true).toByteArray(Charsets.UTF_8)) }
                app.store.audit("PROTOCOL_EXPORT", "protocol v$version", "json")
                m.toast(t("تم التصدير", "Exported"))
            }.onFailure { m.toast(t("تعذّر التصدير", "Export failed")) }
        }
    }

    /** Publishes an edited protocol after asking for a version note. */
    private fun publishEdited(p: Protocol) = with(ui) {
        val f = Validator.check(p)
        if (!Validator.publishable(p)) {
            m.dialog(t("لا يمكن النشر", "Cannot publish"), col().apply { f.forEach { addView(dtext("• [${it.severity}] ${it.message}", 14f)) } }, null, t("إغلاق", "Close"))
            return@with
        }
        val noteF = field(t("ما الذي تغيّر؟", "What changed?"), rtl = ar)
        m.dialog(t("نشر إصدار جديد", "Publish new version"), col().apply {
            addView(dtext(t("سيصبح الإصدار الجديد فعّالًا فورًا ويحتاج اعتمادًا.", "The new version becomes active now and needs approval.")))
            addView(noteF)
        }, t("نشر", "Publish")) {
            if (noteF.text.isBlank()) { m.toast(t("اكتب وصف التغيير", "Describe the change")); false }
            else { app.store.publish(p, noteF.text.toString()); m.toast(t("تم النشر", "Published")); fill(); true }
        }
    }

    // ------------------------------------------------------------------ routes
    private val swatches = longArrayOf(0xFFE5484D, 0xFFF2994A, 0xFFE9B949, 0xFF2FB59A, 0xFF4C9EEB, 0xFF9B7BE8, 0xFFE86FB0, 0xFF46A758,
        0xFF0EA5A4, 0xFF3E63DD, 0xFF8D6E63, 0xFF78909C)

    private fun routes(): View = with(ui) {
        val (_, p) = app.protocol()
        val edits = p.routes.map { it.copy() }.toMutableList()
        val cards = edits.indices.map { i ->
            val r = edits[i]
            val nameAr = field("الاسم بالعربية", r.name.ar, rtl = true); val nameEn = field("Name in English", r.name.en, rtl = false)
            val locAr = field("الموقع بالعربية (اختياري)", r.location.ar, rtl = true); val locEn = field("Location in English (optional)", r.location.en, rtl = false)
            var color = r.color
            var enabled = r.enabled
            val sw = row()
            val headIcon = icon(r.icon, 26, readable(color.toInt(), pal))
            fun paintSw() {
                sw.removeAllViews()
                swatches.forEach { c ->
                    sw.addView(FrameLayout(m).apply {
                        background = round(c.toInt(), 20, if (c == color) 3 else 0, pal.ink)
                        if (c == color) addView(icon("check", 18, onColor(c.toInt())), flp(dp(18), dp(18), Gravity.CENTER))
                        tap(this, "#" + java.lang.Long.toHexString(c and 0xFFFFFF)) { color = c; headIcon.setColorFilter(readable(c.toInt(), pal)); paintSw() }
                    }, lp(dp(40), dp(40)).margins(end = 6))
                }
            }
            paintSw()
            val tg = toggle(t("مفعّل", "Enabled"), enabled) { enabled = it }
            val c = card(row().apply { addView(headIcon); addView(space(w = 10)); addView(h(L(r.name)), lp(0, WRAP, 1f)); addView(tg) },
                row().apply { addView(nameAr, lp(0, WRAP, 1f).margins(end = 8)); addView(nameEn, lp(0, WRAP, 1f)) },
                row().apply { addView(locAr, lp(0, WRAP, 1f).margins(end = 8)); addView(locEn, lp(0, WRAP, 1f)) },
                android.widget.HorizontalScrollView(m).apply { addView(sw) })
            c to {
                edits[i] = r.copy(name = LText(nameAr.text.toString().trim(), nameEn.text.toString().trim()),
                    short = if (r.short == r.name) LText(nameAr.text.toString().trim(), nameEn.text.toString().trim()) else r.short,
                    location = LText(locAr.text.toString().trim(), locEn.text.toString().trim()), color = color, enabled = enabled)
            }
        }
        val save = button(t("نشر التعديلات كإصدار جديد", "Publish changes as a new version"), "sys_save", pal.primary, pal.onPrimary, pal.primary) {
            cards.forEach { it.second() }
            publishEdited(p.copy(routes = edits.toList()))
        }
        scroll(*(listOf<View>(note(t("الأسماء والمواقع والألوان والتفعيل. الأولوية والتعليمات تُعدّل عبر استيراد JSON.",
            "Names, locations, colours and on/off. Priority and instructions change via JSON import."))) + cards.map { it.first } + save).toTypedArray())
    }

    fun toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit): View = with(ui) {
        var v = value
        val pill = text("", 14f, pal.ink, bold = true, center = true)
        fun paint() {
            pill.text = (if (v) "● " else "○ ") + label
            pill.setTextColor(if (v) pal.onPrimary else pal.inkMuted)
            pill.background = round(if (v) pal.primary else pal.sunk, 22, 1, if (v) pal.primary else pal.rule)
        }
        paint()
        pill.minHeight = dp(48); pill.setPadding(dp(16), 0, dp(16), 0)
        tap(pill, label) { v = !v; paint(); onChange(v) }
        pill
    }

    // ------------------------------------------------------------------ question texts
    private fun questions(): View = with(ui) {
        val (_, p) = app.protocol()
        val q = p.question(qSel) ?: p.questions.first()
        row(Gravity.TOP).apply {
            addView(ScrollView(m).apply {
                addView(col().apply {
                    p.questions.forEach { x ->
                        val on = x.id == q.id
                        addView(col().apply {
                            minimumHeight = dp(52); setPadding(dp(12), dp(6), dp(12), dp(6))
                            background = pressed(round(if (on) alpha(pal.primary, 0.2f) else pal.panel, 12, 1, if (on) pal.primary else pal.rule), round(pal.raised, 12))
                            addView(text(L(x.tag).ifBlank { x.id }, 12f, pal.inkMuted, lines = 1))
                            addView(text(L(x.text), 14f, pal.ink, bold = true, lines = 2))
                            tap(this) { qSel = x.id; fill() }
                        }, lp(MATCH, WRAP).margins(bottom = 6))
                    }
                })
            }, lp(0, MATCH, 0.8f).margins(end = 12))
            val tAr = field("نص السؤال بالعربية", q.text.ar, rtl = true); val tEn = field("Question in English", q.text.en, rtl = false)
            val hAr = field("تلميح بالعربية (اختياري)", q.hint.ar, rtl = true); val hEn = field("Hint in English (optional)", q.hint.en, rtl = false)
            val opts = q.options.map { o ->
                val a = field("الخيار بالعربية", o.label.ar, rtl = true); val e = field("Option in English", o.label.en, rtl = false)
                var route = o.route
                val rb = button("", "sys_route") {}
                fun paintR() { (rb.getChildAt(rb.childCount - 1) as android.widget.TextView).text = "→ " + (p.route(route)?.let { L(it.short) } ?: t("بدون توجيه", "No route")) }
                paintR()
                tap(rb, t("مسار الخيار", "Option route")) {
                    val choices = listOf<String?>(null) + p.routes.map { it.id }
                    val names = choices.map { id -> p.route(id)?.let { L(it.name) } ?: t("بدون توجيه", "No route") }.toTypedArray()
                    android.app.AlertDialog.Builder(m, if (pal.dark) android.app.AlertDialog.THEME_HOLO_DARK else android.app.AlertDialog.THEME_HOLO_LIGHT)
                        .setItems(names) { _, i -> route = choices[i]; paintR() }.show()
                }
                Triple(o, card(row().apply { addView(a, lp(0, WRAP, 1f).margins(end = 8)); addView(e, lp(0, WRAP, 1f)) }, rb)) {
                    o.copy(label = LText(a.text.toString().trim(), e.text.toString().trim()), route = route)
                }
            }
            val save = button(t("نشر التعديلات كإصدار جديد", "Publish changes as a new version"), "sys_save", pal.primary, pal.onPrimary, pal.primary) {
                val nq = q.copy(text = LText(tAr.text.toString().trim(), tEn.text.toString().trim()), hint = LText(hAr.text.toString().trim(), hEn.text.toString().trim()),
                    options = opts.map { it.third() })
                publishEdited(p.copy(questions = p.questions.map { if (it.id == q.id) nq else it }))
            }
            addView(scroll(*(listOf<View>(card(h(t("السؤال", "Question")), tAr, tEn, hAr, hEn)) + opts.map { it.second } + save).toTypedArray()), lp(0, MATCH, 1.6f))
        }
    }

    // ------------------------------------------------------------------ look
    private fun look(): View = with(ui) {
        val presets = col()
        Presets.all.chunked(3).forEach { chunk ->
            presets.addView(row().apply {
                chunk.forEach { pr ->
                    val on = pr.id == s.preset
                    addView(col().apply {
                        setPadding(dp(12), dp(10), dp(12), dp(10)); minimumHeight = dp(64)
                        background = round(pr.panel.toInt(), 14, if (on) 3 else 1, if (on) pr.primary.toInt() else pr.rule.toInt())
                        addView(text(if (ar) pr.nameAr else pr.nameEn, 15f, pr.ink.toInt(), bold = true, lines = 1))
                        addView(row().apply {
                            listOf(pr.primary, pr.accent, pr.danger, pr.warn, pr.ok).forEach { c -> addView(View(m).apply { background = round(c.toInt(), 8) }, lp(dp(16), dp(16)).margins(end = 4)) }
                        }, lp(WRAP, WRAP).margins(top = 6))
                        tap(this, if (ar) pr.nameAr else pr.nameEn) { s.preset = pr.id; s.primary = null; app.store.audit("LOOK", "preset", pr.id); m.refresh() }
                    }, lp(0, WRAP, 1f).margins(end = 8))
                }
            }, lp(MATCH, WRAP).margins(bottom = 8))
        }
        val prim = row().apply {
            addView(button(t("افتراضي", "Default"), null, if (s.primary == null) pal.primary else pal.raised, if (s.primary == null) pal.onPrimary else pal.ink) { s.primary = null; m.refresh() })
            swatches.forEach { c -> addView(FrameLayout(m).apply {
                background = round(c.toInt(), 20, if (s.primary == c) 3 else 0, pal.ink)
                tap(this, "#" + java.lang.Long.toHexString(c and 0xFFFFFF)) { s.primary = c; m.refresh() }
            }, lp(dp(40), dp(40)).margins(start = 6)) }
        }
        val scale = row().apply {
            listOf(0.9f to "A-", 1f to "A", 1.15f to "A+", 1.3f to "A++").forEach { (v, l) ->
                val on = kotlin.math.abs(s.textScale - v) < 0.01f
                addView(button(l, null, if (on) pal.primary else pal.raised, if (on) pal.onPrimary else pal.ink) { s.textScale = v; m.refresh() }, lp(WRAP, WRAP).margins(end = 8))
            }
        }
        val title = field(t("عنوان الشاشة (اختياري)", "Screen title (optional)"), s.title, rtl = ar)
        val inst = field(t("اسم المنشأة / القسم (اختياري)", "Facility / unit (optional)"), s.institution, rtl = ar)
        scroll(
            card(h(t("السمة", "Theme")), presets),
            card(h(t("اللون الأساسي", "Primary colour")), android.widget.HorizontalScrollView(m).apply { addView(prim) }),
            card(h(t("حجم النص", "Text size")), scale),
            card(h(t("الحركة واللمس", "Motion and touch")), row().apply {
                addView(toggle(t("الحركة", "Motion"), s.motion) { s.motion = it; m.refresh() }, lp(WRAP, WRAP).margins(end = 8))
                addView(toggle(t("الاهتزاز", "Haptics"), s.haptics) { s.haptics = it }, lp(WRAP, WRAP).margins(end = 8))
                addView(toggle(t("آخر الحالات في الرئيسية", "Latest on home"), s.showRecent) { s.showRecent = it }, lp(WRAP, WRAP))
            }, note(t("أوقف الحركة إذا كان الجهاز بطيئًا؛ المحتوى يظهر فورًا في الحالتين.", "Turn motion off on a slow device; content shows at once either way."))),
            card(h(t("النصوص", "Texts")), title, inst, button(t("حفظ", "Save"), "sys_save", pal.primary, pal.onPrimary, pal.primary) {
                s.title = title.text.toString().trim().take(40); s.institution = inst.text.toString().trim().take(60); m.toast(t("تم الحفظ", "Saved"))
            }),
        )
    }

    // ------------------------------------------------------------------ data
    private fun data(): View = with(ui) {
        val all = app.store.range(0, Long.MAX_VALUE).size
        scroll(
            card(h(t("السجلات المحفوظة: $all", "Stored records: $all")),
                note(t("لا تُحفظ أي بيانات تعريفية للمريض. البيانات على هذا الجهاز فقط.", "No patient identifiers are stored. Data stays on this device only.")),
                button(t("تصدير كل السجلات إلى Excel", "Export all records to Excel"), "sys_download") { ReportsScene.export(m, Span.ALL) }),
            card(h(t("الاحتفاظ", "Retention")), row().apply {
                listOf(90, 180).forEach { d ->
                    addView(button(t("حذف الأقدم من $d يومًا", "Delete older than $d days"), "sys_delete") {
                        m.confirm(t("حذف السجلات القديمة؟", "Delete old records?"), t("لا يمكن التراجع.", "This cannot be undone."), t("حذف", "Delete")) {
                            val n = app.store.deleteBefore(Store.startOfToday() - d * 86_400_000L); m.toast(t("حُذف $n", "Deleted $n")); fill()
                        }
                    }, lp(WRAP, WRAP).margins(end = 8))
                }
            }),
            card(h(t("حذف كل السجلات", "Delete all records")), note(t("يتطلب رمز الإدارة. البروتوكول والإعدادات تبقى.", "Needs the admin PIN. Protocol and settings stay.")),
                button(t("حذف الكل", "Delete all"), "sys_delete", pal.danger, pal.onDanger, pal.danger) {
                    val pin = field(t("رمز الإدارة", "Admin PIN"), password = true, numeric = true)
                    m.dialog(t("حذف كل السجلات؟", "Delete all records?"), pin, t("حذف", "Delete")) {
                        if (!s.verify(pin.text.toString())) { m.toast(t("رمز غير صحيح", "Wrong PIN")); false } else { app.store.wipeRecords(); fill(); true }
                    }
                }),
        )
    }

    // ------------------------------------------------------------------ security
    private fun security(): View = with(ui) {
        val cur = field(t("الرمز الحالي", "Current PIN"), password = true, numeric = true).apply { setTextColor(pal.ink) }
        val n1 = field(t("الرمز الجديد", "New PIN"), password = true, numeric = true).apply { setTextColor(pal.ink) }
        val n2 = field(t("أعد إدخال الرمز الجديد", "Repeat new PIN"), password = true, numeric = true).apply { setTextColor(pal.ink) }
        val log = col()
        app.store.auditLog(150).forEach { a ->
            log.addView(row(Gravity.TOP).apply {
                addView(text(Fmt.dayTime(a.atUtc), 12f, pal.inkMuted), lp(dp(92), WRAP))
                addView(text(a.type + " · " + a.entity + " · " + a.detail, 13f, if (a.result == "OK") pal.ink else readable(pal.danger, pal)), lp(0, WRAP, 1f))
            }, lp(MATCH, WRAP).margins(top = 4))
        }
        scroll(
            card(h(t("تغيير رمز الإدارة", "Change admin PIN")), row().apply {
                addView(cur, lp(0, WRAP, 1f).margins(end = 8)); addView(n1, lp(0, WRAP, 1f).margins(end = 8)); addView(n2, lp(0, WRAP, 1f))
            }, button(t("تغيير", "Change"), "sys_lock", pal.primary, pal.onPrimary, pal.primary) {
                val a = n1.text.toString()
                when {
                    !s.verify(cur.text.toString()) -> m.toast(t("الرمز الحالي غير صحيح", "Current PIN is wrong"))
                    !a.matches(Regex("\\d{4,8}")) -> m.toast(t("الرمز من 4 إلى 8 أرقام", "PIN must be 4 to 8 digits"))
                    a != n2.text.toString() -> m.toast(t("الرمزان غير متطابقين", "PINs do not match"))
                    else -> { s.setPin(a); app.store.audit("PIN_CHANGED", "admin", "admin PIN changed"); m.toast(t("تم التغيير", "Changed")); fill() }
                }
            }),
            card(h(t("سجل التدقيق", "Audit log")), log),
        )
    }
}
