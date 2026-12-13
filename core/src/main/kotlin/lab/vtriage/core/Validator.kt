package lab.vtriage.core

enum class Severity { ERROR, WARNING }

data class Finding(val severity: Severity, val message: LText, val ref: String = "")

/**
 * Structural checks run before a protocol can be published. ERRORs block publishing; WARNINGs are shown.
 * It checks shape only (references, loops, reachability) — clinical content is the facility's responsibility.
 */
object Validator {

    fun check(p: Protocol): List<Finding> {
        val out = mutableListOf<Finding>()
        fun err(ar: String, en: String, ref: String = "") { out += Finding(Severity.ERROR, lt(ar, en), ref) }
        fun warn(ar: String, en: String, ref: String = "") { out += Finding(Severity.WARNING, lt(ar, en), ref) }

        val routeIds = p.routes.map { it.id }
        val qIds = p.questions.map { it.id }
        val precIds = p.precautions.map { it.id }.toSet()

        routeIds.groupBy { it }.filter { it.value.size > 1 }.keys.forEach { err("معرّف مسار مكرر: $it", "Duplicate route id: $it", it) }
        qIds.groupBy { it }.filter { it.value.size > 1 }.keys.forEach { err("معرّف سؤال مكرر: $it", "Duplicate question id: $it", it) }
        if (p.routes.isEmpty()) err("لا توجد مسارات", "No routes defined")
        val fallback = p.route(p.fallbackRoute)
        if (fallback == null) err("المسار الافتراضي غير موجود", "Fallback route does not exist")
        else if (!fallback.enabled) err("المسار الافتراضي معطّل", "Fallback route is disabled", fallback.id)
        if (p.routes.none { it.immediate && it.enabled }) warn("لا يوجد مسار فوري (حرج) مفعّل", "No enabled immediate (critical) route")
        if (p.entry.isEmpty()) err("لا يوجد سؤال بداية", "No starting question")
        p.entry.filter { it !in qIds }.forEach { err("سؤال البداية غير موجود: $it", "Starting question missing: $it", it) }

        p.routes.forEach { r ->
            if (r.name.isBlank) err("مسار بدون اسم", "Route without a name", r.id)
            r.precautions.filter { it !in precIds }.forEach { err("احتياط غير معرّف في المسار ${r.id}: $it", "Unknown precaution in route ${r.id}: $it", r.id) }
        }

        p.questions.forEach { q ->
            if (q.text.isBlank) err("سؤال بدون نص", "Question without text", q.id)
            if (q.options.isEmpty()) err("سؤال بدون خيارات: ${q.id}", "Question has no options: ${q.id}", q.id)
            if (q.kind == Kind.SINGLE && q.options.size < 2) warn("سؤال بخيار واحد: ${q.id}", "Single-choice question with one option: ${q.id}", q.id)
            q.options.groupBy { it.id }.filter { it.value.size > 1 }.keys.forEach { err("خيار مكرر في ${q.id}: $it", "Duplicate option in ${q.id}: $it", q.id) }
            q.options.forEach { o ->
                if (o.label.isBlank) err("خيار بدون نص في ${q.id}", "Option without text in ${q.id}", q.id)
                if (o.route != null && o.route !in routeIds) err("الخيار ${q.id}/${o.id} يشير إلى مسار غير موجود", "Option ${q.id}/${o.id} points to a missing route", q.id)
                o.next.filter { it !in qIds }.forEach { err("الخيار ${q.id}/${o.id} يشير إلى سؤال غير موجود: $it", "Option ${q.id}/${o.id} points to a missing question: $it", q.id) }
                o.precautions.filter { it !in precIds }.forEach { err("احتياط غير معرّف في ${q.id}/${o.id}", "Unknown precaution in ${q.id}/${o.id}", q.id) }
            }
        }

        // Loops: a follow-up chain that comes back to itself would never end.
        val graph = p.questions.associate { q -> q.id to q.options.flatMap { it.next }.distinct() }
        val state = HashMap<String, Int>()
        fun dfs(n: String): Boolean {
            state[n] = 1
            for (m in graph[n].orEmpty()) {
                if (state[m] == 1) return true
                if (state[m] == null && m in graph && dfs(m)) return true
            }
            state[n] = 2; return false
        }
        qIds.forEach { if (state[it] == null && dfs(it)) err("حلقة في تسلسل الأسئلة عند: $it", "Question loop detected at: $it", it) }

        // Reachability.
        val seen = HashSet<String>(); val stack = ArrayDeque(p.entry)
        while (stack.isNotEmpty()) { val n = stack.removeLast(); if (seen.add(n)) graph[n].orEmpty().forEach(stack::addLast) }
        qIds.filter { it !in seen }.forEach { warn("سؤال لا يمكن الوصول إليه: $it", "Unreachable question: $it", it) }

        return out
    }

    fun publishable(p: Protocol) = check(p).none { it.severity == Severity.ERROR }
}
