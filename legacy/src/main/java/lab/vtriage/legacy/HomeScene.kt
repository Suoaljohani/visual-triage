package lab.vtriage.legacy

import android.content.Context
import android.os.Vibrator
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import lab.vtriage.core.RouteDef
import lab.vtriage.legacy.Ui.Companion.MATCH
import lab.vtriage.legacy.Ui.Companion.WRAP

/** Home board: start / critical on the start side, the live route board on the end side. */
class HomeScene(m: MainActivity) : Scene(m) {
    private var clock: TextView? = null
    private val tick = object : Runnable {
        override fun run() { clock?.text = Fmt.time(System.currentTimeMillis()); m.handler.postDelayed(this, 15_000) }
    }

    override fun build(): View = with(ui) {
        val (_, p) = app.protocol()
        val version = app.activeVersion()
        col().apply {
            setPadding(dp(18), dp(14), dp(18), dp(14))
            addView(topBar(version))
            if (!version.approved) addView(approvalStrip(), lp(MATCH, WRAP).margins(top = 10))
            val body = row(Gravity.TOP)
            body.addView(actions(), lp(0, MATCH, 0.9f).margins(end = 14))
            body.addView(board(p.routes.filter { it.enabled }.sortedByDescending { it.priority }), lp(0, MATCH, 1.25f))
            addView(body, lp(MATCH, 0, 1f).margins(top = 12))
            if (s.showRecent) recent()?.let { addView(it, lp(MATCH, WRAP).margins(top = 10)) }
        }.also { m.handler.post(tick) }
    }

    override fun stop() { m.handler.removeCallbacks(tick) }

    private fun topBar(v: Version): View = with(ui) {
        row().apply {
            addView(ImageView(m).apply {
                setImageResource(if (pal.dark) R.drawable.hadithah_logo_white else R.drawable.hadithah_logo_color)
                adjustViewBounds = true
                contentDescription = t("شعار المستشفى", "Hospital logo")
            }, lp(WRAP, dp(44)))
            addView(space(w = 14))
            addView(col().apply {
                addView(text(s.title.ifBlank { t("الفرز البصري", "Visual Triage") }, 22f, pal.ink, bold = true, lines = 1))
                addView(text(listOfNotNull(s.institution.ifBlank { null }, t("قسم الطوارئ", "Emergency Department"),
                    t("البروتوكول v", "Protocol v") + v.version).joinToString("  ·  "), 13f, pal.inkMuted, lines = 1))
            }, lp(0, WRAP, 1f))
            addView(col(Gravity.END).apply {
                clock = text(Fmt.time(System.currentTimeMillis()), 26f, pal.ink, bold = true)
                addView(clock)
                addView(text(Fmt.dateLong(System.currentTimeMillis(), ar), 12f, pal.inkMuted, lines = 1))
            })
            addView(space(w = 14))
            addView(iconButton("sys_language", t("English", "العربية")) { s.arabic = !s.arabic; m.refresh() })
            addView(space(w = 8))
            addView(iconButton("sys_history", t("السجل", "History")) { m.go(HistoryScene(m)) })
            addView(space(w = 8))
            addView(iconButton("sys_reports", t("التقارير", "Reports")) { m.go(ReportsScene(m)) })
            addView(space(w = 8))
            addView(iconButton("sys_admin", t("الإدارة", "Admin")) { m.go(AdminScene(m)) })
        }
    }

    private fun approvalStrip(): View = with(ui) {
        row().apply {
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = round(alpha(pal.warn, 0.16f), 12, 1, alpha(pal.warn, 0.6f))
            addView(icon("warning", 22, readable(pal.warn, pal)))
            addView(space(w = 10))
            addView(text(t("بروتوكول غير معتمد بعد — قالب ابتدائي يجب مراجعته واعتماده من الإدارة باسم وصفة المعتمِد",
                "Protocol not approved yet — a starter template to be reviewed and approved in Admin with approver name and role"),
                14f, readable(pal.warn, pal), bold = true, lines = 2), lp(0, WRAP, 1f))
        }
    }

    private fun actions(): View = with(ui) {
        col().apply {
            // Start triage: the largest target on the screen.
            val start = FrameLayout(m).apply {
                background = pressed(gradient(mix(pal.primary, pal.bgA, 0.15f), mix(pal.primary, pal.accent, 0.35f), 22),
                    gradient(mix(pal.primary, 0xFF000000.toInt(), 0.15f), mix(pal.primary, pal.accent, 0.2f), 22))
                val c = col().apply {
                    setPadding(dp(22), dp(18), dp(22), dp(18))
                    addView(FrameLayout(m).apply {
                        background = round(alpha(pal.onPrimary, 0.16f), 40)
                        addView(icon("sys_play", 40, pal.onPrimary), flp(dp(40), dp(40), Gravity.CENTER))
                    }, lp(dp(72), dp(72)))
                    addView(grow())
                    addView(text(t("ابدأ الفرز", "Start triage"), 32f, pal.onPrimary, bold = true))
                    addView(text(t("أسئلة قصيرة تتفرّع حسب الإجابة، ثم توجيه واضح", "Short questions that branch on each answer, then a clear destination"),
                        15f, alpha(pal.onPrimary, 0.85f), lines = 2))
                }
                addView(c, flp())
                tap(this, t("ابدأ الفرز", "Start triage")) {
                    app.session = app.flow().start(Store.newId(), System.currentTimeMillis())
                    m.go(TriageScene(m))
                }
            }
            addView(start, lp(MATCH, 0, 1f))
            enter(start, dy = 18)
            addView(space(h = 12))
            // Critical now: never gated by questions, status or approval.
            val crit = row().apply {
                setPadding(dp(18), dp(12), dp(18), dp(12))
                minimumHeight = dp(92)
                background = pressed(round(pal.danger, 20), round(mix(pal.danger, 0xFF000000.toInt(), 0.18f), 20))
                addView(FrameLayout(m).apply {
                    background = round(alpha(pal.onDanger, 0.18f), 30)
                    addView(icon("critical", 34, pal.onDanger), flp(dp(34), dp(34), Gravity.CENTER))
                }, lp(dp(58), dp(58)))
                addView(space(w = 14))
                addView(col().apply {
                    addView(text(t("حالة حرجة الآن", "Critical now"), 24f, pal.onDanger, bold = true, lines = 1))
                    addView(text(t("توجيه فوري دون أسئلة", "Immediate routing, no questions"), 14f, alpha(pal.onDanger, 0.9f), lines = 1))
                }, lp(0, WRAP, 1f))
                tap(this, t("حالة حرجة الآن", "Critical now")) { critical(m, ui) }
            }
            addView(crit, lp(MATCH, WRAP))
            enter(crit, dy = 18, delay = 60)
        }
    }

    private fun board(routes: List<RouteDef>): View = with(ui) {
        val counts = app.store.countsSince(Store.startOfToday())
        val status = app.store.status()
        col().apply {
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = panel(20)
            addView(row().apply {
                addView(icon("sys_route", 20, pal.inkMuted))
                addView(space(w = 8))
                addView(text(t("المسارات · الحالة اليدوية", "Routes · manual status"), 15f, pal.inkMuted, bold = true), lp(0, WRAP, 1f))
                addView(text(t("اليوم ", "Today ") + counts.values.sum(), 15f, pal.ink, bold = true))
            })
            addView(space(h = 8))
            val cols = 2
            routes.chunked(cols).forEachIndexed { ri, chunk ->
                val r = row(Gravity.TOP)
                chunk.forEachIndexed { ci, route ->
                    val tile = tile(route, counts[route.id] ?: 0, status[route.id] ?: RouteState.OPEN)
                    r.addView(tile, lp(0, MATCH, 1f).margins(end = if (ci < cols - 1) 10 else 0))
                    enter(tile, dy = 12, delay = 40L * (ri * cols + ci))
                }
                repeat(cols - chunk.size) { r.addView(space(), lp(0, MATCH, 1f)) }
                addView(r, lp(MATCH, 0, 1f).margins(top = if (ri == 0) 0 else 10))
            }
        }
    }

    private fun tile(r: RouteDef, count: Int, st: RouteState): View = with(ui) {
        val c = r.color.toInt()
        val (stLabel, stIcon, stColor) = when (st) {
            RouteState.OPEN -> Triple(t("مفتوح", "Open"), "check", pal.ok)
            RouteState.BUSY -> Triple(t("مزدحم", "Busy"), "clock", pal.warn)
            RouteState.CLOSED -> Triple(t("مغلق", "Closed"), "close", pal.danger)
        }
        row().apply {
            minimumHeight = dp(64)
            background = pressed(round(mix(pal.raised, c, 0.07f), 14, 1, alpha(c, 0.45f)), round(mix(pal.raised, c, 0.2f), 14, 1, c))
            addView(View(m).apply { background = round(c, 3) }, lp(dp(6), MATCH).margins(start = 6, top = 8, bottom = 8))
            addView(FrameLayout(m).apply {
                background = round(alpha(c, 0.2f), 24)
                addView(icon(r.icon, 24, readable(c, pal)), flp(dp(24), dp(24), Gravity.CENTER))
            }, lp(dp(42), dp(42)).margins(start = 10))
            addView(col().apply {
                setPadding(dp(10), dp(4), dp(4), dp(4))
                addView(text(L(r.name), 16f, pal.ink, bold = true, lines = 1))
                addView(chip(stLabel, stColor, icon = stIcon), lp(WRAP, WRAP).margins(top = 3))
            }, lp(0, WRAP, 1f))
            addView(text("$count", 26f, readable(c, pal), bold = true).apply { setPadding(dp(4), 0, dp(12), 0) })
            tap(this, L(r.name) + " · " + stLabel + " · " + t("اضغط لتغيير الحالة", "tap to change status")) {
                val next = RouteState.values()[(st.ordinal + 1) % RouteState.values().size]
                app.store.setStatus(r.id, next)
                m.refresh()
            }
        }
    }

    private fun recent(): View? = with(ui) {
        val rows = app.store.recent(8).filter { it.startedUtc >= Store.startOfToday() }
        if (rows.isEmpty()) return null
        HorizontalScrollView(m).apply {
            isHorizontalScrollBarEnabled = false
            addView(row().apply {
                addView(text(t("آخر الحالات", "Latest"), 13f, pal.inkMuted, bold = true))
                rows.forEach { r ->
                    addView(space(w = 10))
                    val c = r.routeColor.toInt()
                    addView(chip("#${r.sequence} · ${if (ar) r.routeAr else r.routeEn} · ${Fmt.time(r.startedUtc)}" + if (r.overridden) " ✎" else "", c))
                }
            })
        }
    }

    companion object {
        /** Shared by home and the triage header: start a critical session immediately. */
        fun critical(m: MainActivity, ui: Ui) {
            val now = System.currentTimeMillis()
            val cur = m.app.session
            val flow = m.app.flow()
            val crit = flow.criticalRoute() ?: return
            m.app.session = if (cur != null) cur.copy(forcedRoute = crit.id, stage = lab.vtriage.core.Stage.RESULT, finalRoute = null, overrideReason = null)
            else flow.criticalNow(Store.newId(), now)
            if (ui.s.haptics) runCatching { (m.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).vibrate(longArrayOf(0, 60, 80, 60), -1) }
            if (m.scene is TriageScene) (m.scene as TriageScene).render(0) else m.go(TriageScene(m))
        }
    }
}
