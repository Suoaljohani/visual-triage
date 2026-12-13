package lab.vtriage.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lab.vtriage.AppContainer
import lab.vtriage.core.Finding
import lab.vtriage.core.Kind
import lab.vtriage.core.LText
import lab.vtriage.core.OptionDef
import lab.vtriage.core.PrecautionDef
import lab.vtriage.core.Protocol
import lab.vtriage.core.QuestionDef
import lab.vtriage.core.RouteDef
import lab.vtriage.core.Starter
import lab.vtriage.core.Validator
import lab.vtriage.data.AdminAuth
import lab.vtriage.data.Appearance

enum class Section { QUESTIONS, ROUTES, PRECAUTIONS, LOOK, HOME, TEXTS, PROTOCOL, DATA, SECURITY }

/** Admin working state. The protocol is edited as a draft and only reaches nurses when published. */
class AdminVM(val c: AppContainer) : ViewModel() {
    val pinSet = c.prefs.pinSet.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val versions = c.protocols.versions.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val audit = c.db.audit().observeRecent(300).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _unlocked = MutableStateFlow(c.admin.isUnlocked())
    val unlocked = _unlocked.asStateFlow()
    private val _draft = MutableStateFlow<Protocol?>(null)
    val draft = _draft.asStateFlow()
    private val _base = MutableStateFlow<Protocol?>(null)
    val base = _base.asStateFlow()
    val section = MutableStateFlow(Section.QUESTIONS)
    val selectedQuestion = MutableStateFlow<String?>(null)
    val selectedRoute = MutableStateFlow<String?>(null)
    val message = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            c.protocols.active.collect { ap -> if (ap != null && _base.value == null) { _base.value = ap.protocol; if (_draft.value == null) _draft.value = ap.protocol } }
        }
    }

    fun checkSession() { _unlocked.value = c.admin.isUnlocked() }
    suspend fun verify(pin: String): AdminAuth.Result = c.admin.verify(pin).also { checkSession() }
    suspend fun setPin(pin: String): AdminAuth.Result = c.admin.setPin(pin).also { checkSession() }
    fun lock() = viewModelScope.launch { c.admin.lock(); checkSession() }

    val dirty get() = _draft.value != null && _draft.value != _base.value
    fun findings(): List<Finding> = _draft.value?.let { Validator.check(it) }.orEmpty()

    fun edit(f: (Protocol) -> Protocol) { c.admin.touch(); _draft.update { it?.let(f) } }
    fun discard() { _draft.value = _base.value }
    fun loadDraft(p: Protocol) { _draft.value = p; c.admin.touch() }

    fun publish(note: String, done: (Boolean) -> Unit) = viewModelScope.launch {
        val d = _draft.value ?: return@launch done(false)
        val r = c.protocols.publish(d, note)
        if (r.isSuccess) { _base.value = d }
        done(r.isSuccess)
    }

    fun restore(version: Int) = viewModelScope.launch {
        c.protocols.restore(version).onSuccess { v -> c.protocols.get(v)?.let { e -> Protocol.decode(e.json).let { _base.value = it; _draft.value = it } } }
    }

    fun approve(version: Int, name: String, role: String, note: String) = viewModelScope.launch { c.protocols.approve(version, name, role, note) }

    fun saveLook(a: Appearance) = viewModelScope.launch { c.admin.touch(); c.prefs.setAppearance(a) }

    // ------------------------------------------------------------------ question helpers

    fun newId(prefix: String, taken: Collection<String>): String {
        var i = 1; while ("${prefix}_$i" in taken) i++; return "${prefix}_$i"
    }

    fun updateQuestion(id: String, f: (QuestionDef) -> QuestionDef) = edit { p -> p.copy(questions = p.questions.map { if (it.id == id) f(it) else it }) }

    fun addQuestion(linkFrom: Pair<String, String>? = null): String {
        val p = _draft.value ?: return ""
        val id = newId("q", p.questions.map { it.id })
        val q = QuestionDef(
            id, LText("سؤال جديد", "New question"), kind = Kind.SINGLE,
            options = listOf(OptionDef("yes", LText("نعم", "Yes"), "check", lab.vtriage.core.Tone.YES), OptionDef("no", LText("لا", "No"), "close", lab.vtriage.core.Tone.NO)),
        )
        edit { d ->
            val qs = d.questions + q
            val linked = if (linkFrom == null) qs else qs.map { x ->
                if (x.id != linkFrom.first) x else x.copy(options = x.options.map { o -> if (o.id == linkFrom.second) o.copy(next = o.next + id) else o })
            }
            d.copy(questions = linked, entry = if (d.entry.isEmpty()) listOf(id) else d.entry)
        }
        selectedQuestion.value = id
        return id
    }

    fun deleteQuestion(id: String) = edit { p ->
        p.copy(
            questions = p.questions.filter { it.id != id }.map { q -> q.copy(options = q.options.map { o -> o.copy(next = o.next - id) }) },
            entry = p.entry - id,
        )
    }.also { if (selectedQuestion.value == id) selectedQuestion.value = null }

    fun duplicateQuestion(id: String) {
        val p = _draft.value ?: return
        val q = p.question(id) ?: return
        val nid = newId(id, p.questions.map { it.id })
        edit { it.copy(questions = it.questions + q.copy(id = nid, text = LText(q.text.ar + " (نسخة)", q.text.en + " (copy)"))) }
        selectedQuestion.value = nid
    }

    // ------------------------------------------------------------------ routes / precautions

    fun updateRoute(id: String, f: (RouteDef) -> RouteDef) = edit { p -> p.copy(routes = p.routes.map { if (it.id == id) f(it) else it }) }

    fun addRoute(): String {
        val p = _draft.value ?: return ""
        val id = newId("route", p.routes.map { it.id })
        edit { it.copy(routes = it.routes + RouteDef(id, LText("مسار جديد", "New route"), color = 0xFF607D8B, icon = "hospital", priority = 20)) }
        selectedRoute.value = id
        return id
    }

    fun deleteRoute(id: String) = edit { p ->
        if (p.fallbackRoute == id) p else p.copy(
            routes = p.routes.filter { it.id != id },
            questions = p.questions.map { q -> q.copy(options = q.options.map { o -> if (o.route == id) o.copy(route = null) else o }) },
        )
    }

    fun updatePrecaution(id: String, f: (PrecautionDef) -> PrecautionDef) = edit { p -> p.copy(precautions = p.precautions.map { if (it.id == id) f(it) else it }) }
    fun addPrecaution() = edit { p -> p.copy(precautions = p.precautions + PrecautionDef(newId("prec", p.precautions.map { it.id }), LText("احتياط جديد", "New precaution"), "hand", 0xFF4C9EEB)) }
    fun deletePrecaution(id: String) = edit { p ->
        p.copy(
            precautions = p.precautions.filter { it.id != id },
            routes = p.routes.map { it.copy(precautions = it.precautions - id) },
            questions = p.questions.map { q -> q.copy(options = q.options.map { o -> o.copy(precautions = o.precautions - id) }) },
        )
    }

    fun resetToStarter() = loadDraft(Starter.protocol)

    class Factory(private val c: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AdminVM(c) as T
    }
}
