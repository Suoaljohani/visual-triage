package lab.vtriage.legacy

import android.graphics.Canvas
import android.graphics.Paint
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import lab.vtriage.legacy.Ui.Companion.MATCH
import lab.vtriage.legacy.Ui.Companion.WRAP

enum class Span(val days: Int, val ar: String, val en: String) {
    TODAY(1, "اليوم", "Today"), WEEK(7, "7 أيام", "7 days"), MONTH(30, "30 يومًا", "30 days"), ALL(0, "الكل", "All");
    fun from(): Long = when (this) { TODAY -> Store.startOfToday(); ALL -> 0L; else -> Store.startOfToday() - (days - 1) * 86_400_000L }
}

/** Shared title bar for secondary scenes. */
fun Scene.titleBar(title: String, icon: String, vararg extra: View): View = with(ui) {
    row().apply {
        addView(iconButton("sys_back", t("رجوع", "Back")) { m.home() })
        addView(space(w = 12))
        addView(icon(icon, 26, pal.primary))
        addView(space(w = 8))
        addView(text(title, 24f, pal.ink, bold = true, lines = 1), lp(0, WRAP, 1f))
        extra.forEach { addView(space(w = 8)); addView(it) }
    }
}

fun Scene.spans(cur: Span, pick: (Span) -> Unit): View = with(ui) {
    row().apply {
        Span.values().forEach { sp ->
            val on = sp == cur
            addView(row(Gravity.CENTER).apply {
                minimumHeight = dp(48); setPadding(dp(16), 0, dp(16), 0)
                background = round(if (on) pal.primary else pal.raised, 24, 1, if (on) pal.primary else pal.rule)
                addView(text(if (ui.ar) sp.ar else sp.en, 15f, if (on) pal.onPrimary else pal.ink, bold = true))
                tap(this, if (ui.ar) sp.ar else sp.en) { pick(sp) }
            }, lp(WRAP, WRAP).margins(end = 8))
        }
    }
}

class HistoryScene(m: MainActivity) : Scene(m) {
    private var span = Span.TODAY
    private var selected: String? = null
    private lateinit var holder: FrameLayout

    override fun build(): View = with(ui) {
        col().apply {
            setPadding(dp(16), dp(12), dp(16), dp(12))
            addView(titleBar(t("السجل", "History"), "sys_history"))
            holder = FrameLayout(m)
            addView(holder, lp(MATCH, 0, 1f).margins(top = 10))
            fill()
        }
    }

    private fun fill(): Unit = with(ui) {
        holder.removeAllViews()
        val rows = app.store.range(span.from(), Long.MAX_VALUE).take(500)
        val sel = rows.firstOrNull { it.id == selected } ?: rows.firstOrNull()
        holder.addView(row(Gravity.TOP).apply {
            addView(col().apply {
                addView(spans(span) { span = it; selected = null; fill() })
                addView(text(t("${rows.size} سجل", "${rows.size} records"), 13f, pal.inkMuted, bold = true), lp(MATCH, WRAP).margins(top = 8))
                val list = col()
                if (rows.isEmpty()) list.addView(text(t("لا توجد سجلات في هذه الفترة", "No records in this period"), 16f, pal.inkMuted), lp(MATCH, WRAP).margins(top = 20))
                rows.forEach { r -> list.addView(item(r, r.id == sel?.id), lp(MATCH, WRAP).margins(top = 6)) }
                addView(ScrollView(m).apply { addView(list) }, lp(MATCH, 0, 1f).margins(top = 4))
            }, lp(0, MATCH, 1.1f).margins(end = 12))
            addView(ScrollView(m).apply {
                background = panel(20)
                addView(if (sel == null) text("", 14f) else detail(sel))
            }, lp(0, MATCH, 1f))
        }, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    private fun item(r: Rec, on: Boolean): View = with(ui) {
        val c = r.routeColor.toInt()
        row().apply {
            minimumHeight = dp(56); setPadding(dp(12), dp(6), dp(12), dp(6))
            background = pressed(round(if (on) alpha(c, 0.18f) else pal.panel, 12, if (on) 2 else 1, if (on) c else pal.rule), round(alpha(c, 0.25f), 12, 1, c))
            addView(text("#${r.sequence}", 16f, pal.inkMuted, bold = true), lp(dp(54), WRAP))
            addView(View(m).apply { background = round(c, 3) }, lp(dp(6), dp(30)).margins(end = 10))
            addView(col().apply {
                addView(text(if (ui.ar) r.routeAr else r.routeEn, 16f, pal.ink, bold = true, lines = 1))
                val tags = listOfNotNull(if (r.immediate) t("فوري", "immediate") else null, if (r.overridden) t("تم التغيير", "changed") else null)
                if (tags.isNotEmpty()) addView(text(tags.joinToString(" · "), 12f, readable(pal.warn, pal), bold = true))
            }, lp(0, WRAP, 1f))
            addView(col(Gravity.END).apply {
                addView(text(if (span == Span.TODAY) Fmt.time(r.startedUtc) else Fmt.dayTime(r.startedUtc), 14f, pal.ink, bold = true))
                addView(text(Fmt.dur(r.durationMs), 12f, pal.inkMuted))
            })
            tap(this) { selected = r.id; fill() }
        }
    }

    private fun detail(r: Rec): View = with(ui) {
        val c = r.routeColor.toInt()
        val (_, p) = app.protocol()
        col().apply {
            setPadding(dp(18), dp(16), dp(18), dp(16))
            addView(row().apply {
                addView(icon(p.route(r.routeId)?.icon ?: "general", 30, readable(c, pal)))
                addView(space(w = 10))
                addView(text(if (ui.ar) r.routeAr else r.routeEn, 24f, readable(c, pal), bold = true), lp(0, WRAP, 1f))
                addView(text("#${r.sequence}", 20f, pal.inkMuted, bold = true))
            })
            addView(text(Fmt.stamp(r.startedUtc) + "  ·  " + t("المدة ", "Duration ") + Fmt.dur(r.durationMs) + "  ·  " + t("البروتوكول v", "Protocol v") + r.protocolVersion,
                13f, pal.inkMuted), lp(MATCH, WRAP).margins(top = 4))
            if (r.overridden) addView(col().apply {
                setPadding(dp(12), dp(8), dp(12), dp(8)); background = round(alpha(pal.warn, 0.14f), 12, 1, alpha(pal.warn, 0.5f))
                addView(text(t("تم التغيير من ", "Changed from ") + (p.route(r.proposedId)?.name?.of(ui.ar) ?: r.proposedId), 14f, pal.ink, bold = true))
                addView(text(t("السبب: ", "Reason: ") + r.reason.orEmpty(), 14f, pal.ink))
            }, lp(MATCH, WRAP).margins(top = 10))
            val prec = r.precautions.split(",").filter { it.isNotBlank() }.mapNotNull { p.precaution(it) }
            if (prec.isNotEmpty()) {
                addView(text(t("الاحتياطات", "Precautions"), 13f, pal.inkMuted, bold = true), lp(MATCH, WRAP).margins(top = 12))
                prec.forEach { addView(chip(L(it.name), it.color.toInt(), icon = it.icon), lp(WRAP, WRAP).margins(top = 6)) }
            }
            val answers = r.answers()
            if (answers.isNotEmpty()) {
                addView(text(t("الإجابات", "Answers"), 13f, pal.inkMuted, bold = true), lp(MATCH, WRAP).margins(top = 12))
                answers.forEach { a ->
                    addView(col().apply {
                        addView(text(if (ui.ar) a.qAr else a.qEn, 13f, pal.inkMuted))
                        addView(text((if (ui.ar) a.oAr else a.oEn).joinToString("، "), 16f, pal.ink, bold = true))
                    }, lp(MATCH, WRAP).margins(top = 6))
                }
            } else if (r.immediate) addView(text(t("وُجّه مباشرة بزر الحالة الحرجة", "Routed directly with the critical button"), 14f, pal.ink), lp(MATCH, WRAP).margins(top = 12))
        }
    }
}

class ReportsScene(m: MainActivity) : Scene(m) {
    private var span = Span.TODAY
    private lateinit var holder: FrameLayout

    override fun build(): View = with(ui) {
        col().apply {
            setPadding(dp(16), dp(12), dp(16), dp(12))
            addView(titleBar(t("التقارير", "Reports"), "sys_reports",
                button(t("تصدير Excel", "Export Excel"), "sys_download", pal.primary, pal.onPrimary, pal.primary) { export(m, span) }))
            holder = FrameLayout(m)
            addView(holder, lp(MATCH, 0, 1f).margins(top = 10))
            fill()
        }
    }

    private fun fill(): Unit = with(ui) {
        holder.removeAllViews()
        val rows = app.store.range(span.from(), Long.MAX_VALUE)
        val st = Stats.of(rows)
        val (_, p) = app.protocol()
        val content = col().apply {
            addView(spans(span) { span = it; fill() })
            addView(row().apply {
                kpi(this, t("الإجمالي", "Total"), "${st.total}", pal.primary)
                kpi(this, t("فوري / حرج", "Immediate"), "${st.immediate}", pal.danger)
                kpi(this, t("تم تغيير المسار", "Route changed"), "${st.overridden}", pal.warn)
                kpi(this, t("متوسط مدة الفرز", "Median time"), st.medianMs?.let { Fmt.dur(it) } ?: "—", pal.ok)
            }, lp(MATCH, WRAP).margins(top = 10))
            addView(row(Gravity.TOP).apply {
                addView(col().apply {
                    setPadding(dp(16), dp(14), dp(16), dp(14)); background = panel(20)
                    addView(text(t("حسب المسار", "By route"), 14f, pal.inkMuted, bold = true))
                    val max = (st.byRoute.values.maxOrNull() ?: 0).coerceAtLeast(1)
                    p.routes.sortedByDescending { it.priority }.forEach { r ->
                        val n = st.byRoute[r.id] ?: 0
                        val c = r.color.toInt()
                        addView(row().apply {
                            addView(icon(r.icon, 20, readable(c, pal)))
                            addView(text(L(r.short), 14f, pal.ink, bold = true, lines = 1), lp(dp(110), WRAP).margins(start = 8))
                            addView(LinearLayout(m).apply {
                                background = round(pal.sunk, 6)
                                addView(View(m).apply { background = round(c, 6) }, LinearLayout.LayoutParams(0, MATCH, n.toFloat().coerceAtLeast(0.001f)))
                                addView(View(m), LinearLayout.LayoutParams(0, MATCH, (max - n).toFloat().coerceAtLeast(0.001f)))
                            }, lp(0, dp(16), 1f).margins(start = 8, end = 8))
                            addView(text("$n", 16f, pal.ink, bold = true), lp(dp(40), WRAP))
                        }, lp(MATCH, WRAP).margins(top = 10))
                    }
                }, lp(0, WRAP, 1f).margins(end = 12))
                addView(col().apply {
                    setPadding(dp(16), dp(14), dp(16), dp(14)); background = panel(20)
                    addView(text(t("حسب الساعة", "By hour"), 14f, pal.inkMuted, bold = true))
                    addView(Hours(m, st.byHour, pal.primary, pal.rule, pal.inkMuted, ui), lp(MATCH, dp(170)).margins(top = 10))
                }, lp(0, WRAP, 1f))
            }, lp(MATCH, WRAP).margins(top = 12))
        }
        holder.addView(ScrollView(m).apply { addView(content) }, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    private fun kpi(parent: LinearLayout, label: String, value: String, color: Int) = with(ui) {
        parent.addView(col().apply {
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = round(pal.panel, 18, 1, alpha(color, 0.5f))
            addView(text(value, 30f, readable(color, pal), bold = true, lines = 1))
            addView(text(label, 13f, pal.inkMuted, bold = true, lines = 1))
        }, lp(0, WRAP, 1f).margins(end = 10))
    }

    /** 24 hourly bars; labels 00/06/12/18 each start a 6-hour block. */
    class Hours(m: MainActivity, private val h: IntArray, private val c: Int, private val rule: Int, private val label: Int, private val ui: Ui) : View(m) {
        private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c }
        private val line = Paint().apply { color = rule; strokeWidth = ui.dp(1).toFloat() }
        private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = label; textSize = ui.dp(11).toFloat(); typeface = ui.regular }
        override fun onDraw(cv: Canvas) {
            val w = width.toFloat(); val bottom = height - ui.dp(18f).toFloat()
            val max = (h.maxOrNull() ?: 0).coerceAtLeast(1)
            val slot = w / 24f
            cv.drawLine(0f, bottom, w, bottom, line)
            for (i in 0 until 24) {
                val x = if (layoutDirection == LAYOUT_DIRECTION_RTL) w - (i + 1) * slot else i * slot
                val bh = (bottom - ui.dp(4)) * h[i] / max
                if (h[i] > 0) cv.drawRoundRect(android.graphics.RectF(x + slot * 0.18f, bottom - bh, x + slot * 0.82f, bottom), 4f, 4f, bar)
                if (i % 6 == 0) cv.drawText(String.format(java.util.Locale.ENGLISH, "%02d", i), x + slot * 0.1f, height - ui.dp(3f).toFloat(), txt)
            }
        }
    }

    companion object {
        fun export(m: MainActivity, span: Span) {
            val ui = m.ui
            val rows = m.app.store.range(span.from(), Long.MAX_VALUE)
            val now = System.currentTimeMillis()
            m.createDoc("visual-triage-${Fmt.fileStamp(now)}.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet") { uri ->
                runCatching {
                    val st = Stats.of(rows)
                    val (v, p) = m.app.protocol()
                    val info = listOf(
                        ui.t("التقرير", "Report") to ui.t("الفرز البصري — قسم الطوارئ", "Visual triage — ED"),
                        ui.t("الفترة", "Period") to (if (ui.ar) span.ar else span.en),
                        ui.t("أُنشئ", "Generated") to Fmt.stamp(now),
                        ui.t("إصدار البروتوكول", "Protocol version") to "v$v",
                        ui.t("الإجمالي", "Total") to "${st.total}",
                        ui.t("فوري", "Immediate") to "${st.immediate}",
                        ui.t("تم تغيير المسار", "Route changed") to "${st.overridden}",
                    ) + p.routes.map { it.name.of(ui.ar) to "${st.byRoute[it.id] ?: 0}" }
                    m.contentResolver.openOutputStream(uri)!!.use { Xlsx.write(it, rows, ui.ar, info) }
                    m.app.store.audit("EXPORT_XLSX", "records", "${rows.size} rows")
                    m.toast(ui.t("تم التصدير: ${rows.size} سجل", "Exported ${rows.size} records"))
                }.onFailure { m.toast(ui.t("تعذّر التصدير", "Export failed") + ": " + it.message) }
            }
        }
    }
}
