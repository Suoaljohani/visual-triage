package lab.vtriage.legacy

import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import lab.vtriage.core.Evaluation
import lab.vtriage.core.Kind
import lab.vtriage.core.OptionDef
import lab.vtriage.core.Protocol
import lab.vtriage.core.QuestionDef
import lab.vtriage.core.RouteDef
import lab.vtriage.core.Stage
import lab.vtriage.core.Tone
import lab.vtriage.core.TriageState
import lab.vtriage.legacy.Ui.Companion.MATCH
import lab.vtriage.legacy.Ui.Companion.WRAP

/** Questions → result → saved, in one scene so the header (timer, critical, cancel) never moves. */
class TriageScene(m: MainActivity) : Scene(m) {
    private val flow = app.flow()
    private val p: Protocol = flow.protocol
    private val version = app.protocol().first
    private lateinit var body: FrameLayout
    private lateinit var header: LinearLayout
    private var timer: TextView? = null
    private var savedRec: Rec? = null
    private var lastDir = 0
    private val tick = object : Runnable {
        override fun run() {
            app.session?.let { timer?.text = Fmt.dur(System.currentTimeMillis() - it.startedUtc) }
            m.handler.postDelayed(this, 1000)
        }
    }

    private val st: TriageState get() = app.session ?: flow.start(Store.newId(), System.currentTimeMillis()).also { app.session = it }

    override fun build(): View = with(ui) {
        col().apply {
            setPadding(dp(16), dp(12), dp(16), dp(12))
            header = row()
            addView(header, lp(MATCH, WRAP))
            body = FrameLayout(m)
            addView(body, lp(MATCH, 0, 1f).margins(top = 12))
            render(0)
            m.handler.post(tick)
        }
    }

    override fun stop() { m.handler.removeCallbacks(tick) }

    override fun back(): Boolean {
        val s = app.session
        if (savedRec != null || s == null) { app.session = null; m.home(); return true }
        if (s.stage == Stage.RESULT && s.finalRoute != null) { update(flow.clearOverride(s)); return true }
        val b = flow.back(s)
        if (b == null) { app.session = null; m.home() } else update(b)
        return true
    }

    private fun update(s: TriageState) { app.session = s; render(s.direction) }

    fun render(dir: Int) {
        val s = st
        val e = flow.evaluate(s)
        lastDir = dir
        renderHeader(s, e)
        body.removeAllViews()
        val v = when {
            savedRec != null -> saved(savedRec!!)
            s.stage == Stage.QUESTIONS && e.current != null -> questions(s, e)
            else -> result(s, e)
        }
        body.addView(v, FrameLayout.LayoutParams(MATCH, MATCH))
        if (dir != 0) ui.enter(v, dx = 28 * dir * (if (ui.ar) -1 else 1), dy = 0, dur = 220)
    }

    // ------------------------------------------------------------------ header
    private fun renderHeader(s: TriageState, e: Evaluation) = with(ui) {
        header.removeAllViews()
        if (savedRec != null) return@with
        header.addView(iconButton("sys_back", t("رجوع", "Back")) { back() })
        header.addView(space(w = 12))
        header.addView(col().apply {
            addView(text(if (s.forcedRoute != null) t("حالة حرجة", "Critical") else t("فرز جديد", "New triage"), 18f, pal.ink, bold = true, lines = 1))
            addView(row().apply {
                addView(icon("sys_timer", 16, pal.inkMuted))
                addView(space(w = 4))
                timer = text(Fmt.dur(System.currentTimeMillis() - s.startedUtc), 14f, pal.inkMuted, bold = true)
                addView(timer)
            })
        })
        header.addView(space(w = 18))
        val answered = s.answers.size
        val total = answered + e.remaining
        header.addView(col().apply {
            addView(text(if (e.complete) t("اكتملت الأسئلة", "Questions complete")
            else t("السؤال ${answered + 1} · متبقٍ ${e.remaining}", "Question ${answered + 1} · ${e.remaining} left"), 13f, pal.inkMuted, bold = true, lines = 1))
            addView(progress(if (total == 0) 1f else answered.toFloat() / total, pal.primary), lp(MATCH, dp(6)).margins(top = 6))
        }, lp(0, WRAP, 1f))
        header.addView(space(w = 18))
        if (s.forcedRoute == null) {
            header.addView(button(t("حرجة الآن", "Critical now"), "critical", pal.danger, pal.onDanger, pal.danger) { HomeScene.critical(m, ui) })
            header.addView(space(w = 8))
        }
        header.addView(iconButton("sys_close", t("إلغاء الفرز", "Cancel triage")) {
            if (s.answers.isEmpty() && s.forcedRoute == null) { app.session = null; m.home() }
            else m.confirm(t("إلغاء الفرز؟", "Cancel triage?"), t("لن يُحفظ هذا الفرز.", "This triage will not be saved."), t("إلغاء الفرز", "Cancel triage")) {
                app.session = null; m.home()
            }
        })
    }

    private fun progress(f: Float, color: Int): View = with(ui) {
        LinearLayout(m).apply {
            background = round(pal.sunk, 3)
            addView(View(m).apply { background = round(color, 3) }, LinearLayout.LayoutParams(0, MATCH, f.coerceIn(0.02f, 1f)))
            addView(View(m), LinearLayout.LayoutParams(0, MATCH, (1f - f).coerceIn(0f, 0.98f)))
        }
    }

    // ------------------------------------------------------------------ questions
    private fun questions(s: TriageState, e: Evaluation): View = with(ui) {
        val q = p.question(e.current)!!
        row(Gravity.TOP).apply {
            addView(questionCard(s, q), lp(0, MATCH, 2.6f).margins(end = 12))
            addView(live(s, e), lp(0, MATCH, 1f))
        }
    }

    private fun questionCard(s: TriageState, q: QuestionDef): View = with(ui) {
        val multi = q.kind == Kind.MULTI
        val sel = s.pending[q.id] ?: s.answers[q.id].orEmpty()
        col().apply {
            setPadding(dp(18), dp(16), dp(18), dp(14))
            background = panel(22)
            addView(row().apply {
                addView(FrameLayout(m).apply {
                    background = round(alpha(pal.primary, 0.18f), 28)
                    addView(icon(q.icon.ifBlank { "unknown" }, 28, readable(pal.primary, pal)), flp(dp(28), dp(28), Gravity.CENTER))
                }, lp(dp(54), dp(54)))
                addView(space(w = 14))
                addView(col().apply {
                    addView(text(L(q.text), 24f, pal.ink, bold = true))
                    val hint = L(q.hint).ifBlank { if (multi) t("اختر كل ما ينطبق ثم «متابعة»", "Select all that apply, then Continue") else "" }
                    if (hint.isNotBlank()) addView(text(hint, 14f, pal.inkMuted), lp(MATCH, WRAP).margins(top = 2))
                }, lp(0, WRAP, 1f))
            })
            val grid = col()
            val normal = q.options.filter { !(multi && it.exclusive) }
            val bars = q.options.filter { multi && it.exclusive }
            val cols = when (normal.size) { 1 -> 1; 2, 4 -> 2; 3, 5, 6 -> 3; else -> 4 }
            val dense = cols == 4
            var i = 0
            normal.chunked(cols).forEach { chunk ->
                val r = row(Gravity.TOP)
                chunk.forEachIndexed { ci, o ->
                    val tile = option(q, o, o.id in sel, multi, dense = dense)
                    r.addView(tile, lp(0, MATCH, 1f).margins(end = if (ci < cols - 1) 10 else 0))
                    if (lastDir != 0) enter(tile, dy = 10, delay = 30L * i++, dur = 200)
                }
                repeat(cols - chunk.size) { r.addView(space(), lp(0, MATCH, 1f)) }
                grid.addView(r, lp(MATCH, WRAP).margins(top = 10))
            }
            addView(ScrollView(m).apply { isFillViewport = false; addView(grid) }, lp(MATCH, 0, 1f).margins(top = 4))
            // "None of these" style answers stay pinned and visible: they are the most common tap.
            bars.forEach { o -> addView(option(q, o, o.id in sel, multi, bar = true), lp(MATCH, WRAP).margins(top = 10)) }
            if (multi) {
                val pending = s.pending[q.id].orEmpty()
                addView(row().apply {
                    addView(text(if (pending.isEmpty()) t("لم يُختر شيء بعد", "Nothing selected yet") else t("المختار: ${pending.size}", "Selected: ${pending.size}"),
                        14f, pal.inkMuted, bold = true), lp(0, WRAP, 1f))
                    addView(button(t("متابعة", "Continue"), "sys_forward", if (pending.isEmpty()) pal.sunk else pal.primary,
                        if (pending.isEmpty()) pal.inkFaint else pal.onPrimary, if (pending.isEmpty()) pal.rule else pal.primary) {
                        if (pending.isNotEmpty()) update(flow.commitMulti(st, q.id))
                    })
                }, lp(MATCH, WRAP).margins(top = 10))
            }
        }
    }

    private fun toneColor(o: OptionDef): Int {
        val pal = ui.pal
        val route = p.route(o.route)
        if (o.tone == Tone.NEUTRAL && route != null) return route.color.toInt()
        return when (o.tone) { Tone.DANGER -> pal.danger; Tone.YES -> pal.ok; Tone.NO -> pal.inkMuted; Tone.UNKNOWN -> pal.warn; Tone.NEUTRAL -> pal.primary }
    }

    private fun option(q: QuestionDef, o: OptionDef, selected: Boolean, multi: Boolean, bar: Boolean = false, dense: Boolean = false): View = with(ui) {
        val c = toneColor(o)
        val rc = readable(c, pal)
        row().apply {
            minimumHeight = dp(if (bar) 56 else 68)
            if (dense) setPadding(dp(8), dp(8), dp(8), dp(8)) else setPadding(dp(12), dp(10), dp(12), dp(10))
            val normal = if (selected) round(alpha(c, 0.22f), 16, 2, c) else round(pal.raised, 16, 1, alpha(c, 0.4f))
            background = pressed(normal, round(alpha(c, 0.3f), 16, 2, c))
            addView(FrameLayout(m).apply {
                background = round(if (selected) c else alpha(c, 0.18f), 22)
                addView(icon(o.icon.ifBlank { toneIcon(o.tone) }, if (dense) 20 else 24, if (selected) onColor(c) else rc), flp(dp(if (dense) 20 else 24), dp(if (dense) 20 else 24), Gravity.CENTER))
            }, lp(dp(if (dense) 36 else 44), dp(if (dense) 36 else 44)))
            addView(space(w = if (dense) 8 else 12))
            addView(col().apply {
                addView(text(L(o.label), if (dense) 16f else 18f, pal.ink, bold = true, lines = 3))
                val r = p.route(o.route)
                if (r != null && r.enabled) addView(text("→ " + L(r.short), 12f, readable(r.color.toInt(), pal), bold = true, lines = 1))
            }, lp(0, WRAP, 1f))
            if (multi || selected) addView(icon(if (selected) "check" else "sys_add", if (dense) 18 else 22, if (selected) rc else pal.inkFaint))
            tap(this, L(o.label) + if (selected) t(" · مختار", " · selected") else "") {
                val s = st
                val n = flow.choose(s, q.id, o.id)
                val moved = n.stage == Stage.RESULT || flow.evaluate(n).current != q.id
                update(n.copy(direction = if (moved) 1 else 0))
            }
        }
    }

    private fun toneIcon(t: Tone) = when (t) { Tone.YES -> "check"; Tone.NO -> "close"; Tone.UNKNOWN -> "unknown"; Tone.DANGER -> "warning"; Tone.NEUTRAL -> "more" }

    /** Live side panel: what the answers point to so far, precautions and the answer trail (tap to change). */
    private fun live(s: TriageState, e: Evaluation): View = with(ui) {
        ScrollView(m).apply {
            background = panel(22)
            addView(col().apply {
                setPadding(dp(16), dp(14), dp(16), dp(14))
                addView(text(t("التوجيه المقترح حتى الآن", "Proposed so far"), 13f, pal.inkMuted, bold = true))
                val r = e.route
                val c = r.color.toInt()
                addView(row().apply {
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    background = round(alpha(c, 0.16f), 14, 1, alpha(c, 0.6f))
                    addView(icon(r.icon, 28, readable(c, pal)))
                    addView(space(w = 10))
                    addView(col().apply {
                        addView(text(L(r.name), 19f, readable(c, pal), bold = true, lines = 2))
                        if (!e.complete) addView(text(t("قد يتغيّر مع الإجابات", "May change with answers"), 12f, pal.inkMuted, lines = 1))
                    }, lp(0, WRAP, 1f))
                }, lp(MATCH, WRAP).margins(top = 6))
                val prec = e.precautions.mapNotNull { p.precaution(it) }
                if (prec.isNotEmpty()) {
                    addView(text(t("الاحتياطات", "Precautions"), 13f, pal.inkMuted, bold = true), lp(MATCH, WRAP).margins(top = 12))
                    prec.forEach { pr -> addView(chip(L(pr.name), pr.color.toInt(), icon = pr.icon), lp(WRAP, WRAP).margins(top = 6)) }
                }
                if (s.answers.isNotEmpty()) {
                    addView(text(t("الإجابات · اضغط للتعديل", "Answers · tap to change"), 13f, pal.inkMuted, bold = true), lp(MATCH, WRAP).margins(top = 12))
                    trail(s).forEach { addView(it, lp(MATCH, WRAP).margins(top = 6)) }
                }
            })
        }
    }

    private fun trail(s: TriageState): List<View> = with(ui) {
        flow.engine.evaluate(s.answers).path.filter { s.answers.containsKey(it) }.mapNotNull { qid ->
            val q = p.question(qid) ?: return@mapNotNull null
            val labels = s.answers[qid].orEmpty().mapNotNull { id -> q.options.firstOrNull { it.id == id } }.joinToString("، ") { L(it.label) }
            col().apply {
                setPadding(dp(10), dp(6), dp(10), dp(6))
                minimumHeight = dp(48)
                background = pressed(round(pal.raised, 10), round(pal.sunk, 10))
                addView(text(L(q.tag).ifBlank { L(q.text) }, 12f, pal.inkMuted, lines = 1))
                addView(text(labels, 15f, pal.ink, bold = true, lines = 2))
                tap(this, L(q.text) + ": " + labels) { update(flow.reopen(st, qid)) }
            }
        }
    }

    // ------------------------------------------------------------------ result
    private fun result(s: TriageState, e: Evaluation): View = with(ui) {
        val final: RouteDef = flow.finalRoute(s)
        val c = final.color.toInt()
        val onC = onColor(c)
        val state = app.store.status()[final.id] ?: RouteState.OPEN
        row(Gravity.TOP).apply {
            // Hero: the destination, readable at a glance.
            val hero = col().apply {
                setPadding(dp(22), dp(18), dp(22), dp(18))
                background = gradient(c, mix(c, 0xFF000000.toInt(), 0.28f), 24)
                addView(row().apply {
                    addView(FrameLayout(m).apply {
                        background = round(alpha(onC, 0.18f), 44, 2, alpha(onC, 0.4f))
                        addView(icon(final.icon, 50, onC), flp(dp(50), dp(50), Gravity.CENTER))
                    }, lp(dp(88), dp(88)))
                    addView(space(w = 16))
                    addView(col().apply {
                        addView(text(t("التوجيه", "Destination"), 15f, alpha(onC, 0.85f), bold = true))
                        addView(text(L(final.name), 34f, onC, bold = true, lines = 2))
                    }, lp(0, WRAP, 1f))
                })
                if (!L(final.location).isBlank()) addView(row().apply {
                    addView(icon("place", 20, onC)); addView(space(w = 6))
                    addView(text(L(final.location), 17f, onC, bold = true, lines = 2))
                }, lp(MATCH, WRAP).margins(top = 12))
                val badges = row()
                if (e.immediate || final.immediate) badges.addView(chip(t("فوري — لا تؤخّر النقل", "Immediate — do not delay"), onC, filled = true, icon = "critical"))
                if (state != RouteState.OPEN) {
                    if (badges.childCount > 0) badges.addView(space(w = 8))
                    badges.addView(chip(if (state == RouteState.CLOSED) t("المسار مغلق حاليًا", "Route closed now") else t("المسار مزدحم", "Route busy"), onC, icon = "warning"))
                }
                if (badges.childCount > 0) addView(badges, lp(MATCH, WRAP).margins(top = 12))
                if (s.finalRoute != null && s.finalRoute != e.route.id) addView(col().apply {
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    background = round(alpha(0xFF000000.toInt(), 0.22f), 12)
                    addView(text(t("تم تغيير المسار من «${L(e.route.name)}»", "Changed from “${L(e.route.name)}”"), 14f, onC, bold = true))
                    addView(text(t("السبب: ", "Reason: ") + s.overrideReason.orEmpty(), 14f, alpha(onC, 0.9f)))
                }, lp(MATCH, WRAP).margins(top = 12))
                addView(grow())
                if (final.instructions.isNotEmpty()) {
                    addView(text(t("ماذا تفعل الآن", "Do now"), 14f, alpha(onC, 0.85f), bold = true), lp(MATCH, WRAP).margins(top = 12))
                    final.instructions.forEachIndexed { i, ins ->
                        addView(row(Gravity.TOP).apply {
                            addView(text("${i + 1}", 15f, c, bold = true, center = true).apply { background = round(onC, 13) }, lp(dp(26), dp(26)))
                            addView(space(w = 10))
                            addView(text(L(ins), 17f, onC, bold = true), lp(0, WRAP, 1f))
                        }, lp(MATCH, WRAP).margins(top = 8))
                    }
                }
            }
            addView(ScrollView(m).apply { isFillViewport = true; addView(hero) }, lp(0, MATCH, 1.25f).margins(end = 12))
            glow(hero)
            addView(side(s, e, final), lp(0, MATCH, 1f))
        }
    }

    private fun side(s: TriageState, e: Evaluation, final: RouteDef): View = with(ui) {
        col().apply {
            val info = col().apply {
                setPadding(dp(16), dp(14), dp(16), dp(14))
                val prec = (e.precautions + final.precautions).distinct().mapNotNull { p.precaution(it) }
                if (prec.isNotEmpty()) {
                    addView(text(t("الاحتياطات", "Precautions"), 13f, pal.inkMuted, bold = true))
                    prec.forEach { pr ->
                        addView(col().apply {
                            addView(chip(L(pr.name), pr.color.toInt(), icon = pr.icon))
                            if (!pr.detail.isBlank) addView(text(L(pr.detail), 13f, pal.inkMuted), lp(MATCH, WRAP).margins(start = 6, top = 2))
                        }, lp(MATCH, WRAP).margins(top = 6))
                    }
                }
                if (e.flags.isNotEmpty()) {
                    addView(text(t("ملاحظات", "Notes"), 13f, pal.inkMuted, bold = true), lp(MATCH, WRAP).margins(top = 12))
                    e.flags.forEach { f -> addView(chip(L(f), pal.warn, icon = "info"), lp(WRAP, WRAP).margins(top = 6)) }
                }
                if (e.reasons.isNotEmpty()) {
                    addView(text(t("لماذا هذا المسار", "Why this route"), 13f, pal.inkMuted, bold = true), lp(MATCH, WRAP).margins(top = 12))
                    e.reasons.forEach { r ->
                        addView(text("• " + L(r.question) + ": " + L(r.option), 14f, pal.ink), lp(MATCH, WRAP).margins(top = 4))
                    }
                }
                if (s.forcedRoute == null && s.answers.isNotEmpty()) {
                    addView(text(t("الإجابات · اضغط للتعديل", "Answers · tap to change"), 13f, pal.inkMuted, bold = true), lp(MATCH, WRAP).margins(top = 12))
                    trail(s).forEach { addView(it, lp(MATCH, WRAP).margins(top = 6)) }
                }
            }
            addView(ScrollView(m).apply { background = panel(22); addView(info) }, lp(MATCH, 0, 1f))
            val c = final.color.toInt()
            addView(button(t("تأكيد وحفظ", "Confirm and save"), "sys_done", c, onColor(c), c, big = true) { save(s, e, final) },
                lp(MATCH, WRAP).margins(top = 10))
            addView(row().apply {
                addView(button(t("تغيير المسار", "Change route"), "sys_route") { change(s, e) }, lp(0, WRAP, 1f).margins(end = 8))
                if (s.finalRoute != null) addView(button(t("إلغاء التغيير", "Undo change"), "sys_undo") { update(flow.clearOverride(st).copy(direction = 0)) }, lp(0, WRAP, 1f))
                else addView(button(t("تعديل الإجابات", "Edit answers"), "sys_edit") { back() }, lp(0, WRAP, 1f))
            }, lp(MATCH, WRAP).margins(top = 8))
        }
    }

    private fun change(s: TriageState, e: Evaluation) = with(ui) {
        var route: String? = null
        var reason: String? = null
        val other = field(t("اكتب السبب", "Type the reason"), rtl = ar)
        val routes = p.routes.filter { it.enabled && it.id != e.route.id }
        val reasons = p.overrideReasons.map { L(it) }
        val box = col()
        val routeRows = ArrayList<Pair<String, LinearLayout>>()
        val reasonRows = ArrayList<Pair<String, LinearLayout>>()
        fun paint() {
            routeRows.forEach { (id, v) -> val c = p.route(id)!!.color.toInt(); v.background = if (id == route) round(alpha(c, 0.3f), 10, 2, c) else round(0x00000000, 10, 1, alpha(c, 0.5f)) }
            reasonRows.forEach { (r, v) -> v.background = if (r == reason) round(alpha(pal.primary, 0.3f), 10, 2, pal.primary) else round(0x00000000, 10, 1, 0x55888888) }
        }
        box.addView(dtext(t("المسار الجديد", "New route"), 14f, bold = true))
        routes.forEach { r ->
            val v = row().apply {
                minimumHeight = dp(48); setPadding(dp(10), dp(4), dp(10), dp(4))
                addView(icon(r.icon, 22, readable(r.color.toInt(), pal))); addView(space(w = 10))
                addView(dtext(L(r.name), 16f, bold = true))
                tap(this, L(r.name)) { route = r.id; paint() }
            }
            routeRows += r.id to v
            box.addView(v, lp(MATCH, WRAP).margins(top = 6))
        }
        box.addView(dtext(t("السبب (إلزامي)", "Reason (required)"), 14f, bold = true), lp(MATCH, WRAP).margins(top = 14))
        reasons.forEach { r ->
            val v = row().apply {
                minimumHeight = dp(48); setPadding(dp(12), dp(4), dp(12), dp(4))
                addView(dtext(r, 15f))
                tap(this, r) { reason = r; paint() }
            }
            reasonRows += r to v
            box.addView(v, lp(MATCH, WRAP).margins(top = 6))
        }
        box.addView(other)
        paint()
        m.dialog(t("تغيير المسار", "Change route"), box, t("تطبيق", "Apply")) {
            val why = other.text.toString().trim().ifBlank { reason.orEmpty() }.let { if (reason != null && other.text.isNotBlank()) "$reason — ${other.text.toString().trim()}" else it }
            when {
                route == null -> { m.toast(t("اختر المسار الجديد", "Choose the new route")); false }
                why.isBlank() -> { m.toast(t("السبب إلزامي", "A reason is required")); false }
                else -> { update(flow.override(st, route!!, why.take(80)).copy(direction = 0)); true }
            }
        }
    }

    private fun save(s: TriageState, e: Evaluation, final: RouteDef) {
        val rec = app.store.save(s.id, s.startedUtc, System.currentTimeMillis() - s.startedUtc, version, p, e, s.answers, final, s.overrideReason)
        app.session = null
        savedRec = rec
        render(0)
    }

    // ------------------------------------------------------------------ saved
    private fun saved(r: Rec): View = with(ui) {
        val c = r.routeColor.toInt()
        FrameLayout(m).apply {
            background = gradient(mix(pal.ground, c, 0.25f), pal.ground, 24)
            val inner = col(Gravity.CENTER_HORIZONTAL).apply {
                val ring = FrameLayout(m).apply {
                    background = round(c, 60)
                    addView(icon("check", 64, onColor(c)), flp(dp(64), dp(64), Gravity.CENTER))
                }
                addView(ring, lp(dp(120), dp(120)))
                addView(text(t("تم الحفظ", "Saved"), 30f, pal.ink, bold = true, center = true), lp(WRAP, WRAP).margins(top = 16))
                addView(text("#${r.sequence} · ${if (ar) r.routeAr else r.routeEn} · ${Fmt.dur(r.durationMs)}", 20f, readable(c, pal), bold = true, center = true),
                    lp(WRAP, WRAP).margins(top = 4))
                addView(row(Gravity.CENTER).apply {
                    addView(button(t("فرز جديد", "New triage"), "sys_play", pal.primary, pal.onPrimary, pal.primary, big = true) {
                        savedRec = null
                        app.session = flow.start(Store.newId(), System.currentTimeMillis())
                        render(1)
                    })
                    addView(space(w = 12))
                    addView(button(t("الرئيسية", "Home"), "sys_back", big = true) { savedRec = null; m.home() })
                }, lp(WRAP, WRAP).margins(top = 24))
                if (motion) { ring.scaleX = 0.6f; ring.scaleY = 0.6f; ring.animate().scaleX(1f).scaleY(1f).setDuration(320).setInterpolator(android.view.animation.OvershootInterpolator(1.6f)).start() }
            }
            addView(inner, flp(WRAP, WRAP, Gravity.CENTER))
        }
    }
}
