package lab.vtriage.legacy

import android.app.Application
import lab.vtriage.core.Protocol
import lab.vtriage.core.TriageFlow
import lab.vtriage.core.TriageState

class LegacyApp : Application() {
    lateinit var store: Store
    lateinit var settings: Settings

    /** The triage in progress survives screen changes (no patient identifiers, memory only). */
    var session: TriageState? = null

    private var cached: Pair<Int, Protocol>? = null
    private var cachedFlow: TriageFlow? = null

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        settings = Settings(this)
        store.ensureSeeded()
    }

    fun activeVersion(): Version = store.active() ?: run { store.ensureSeeded(); store.active()!! }

    fun protocol(): Pair<Int, Protocol> {
        val v = activeVersion()
        cached?.let { if (it.first == v.version) return it }
        val p = v.protocol ?: lab.vtriage.core.Starter.protocol
        return (v.version to p).also { cached = it; cachedFlow = TriageFlow(p) }
    }

    fun flow(): TriageFlow { protocol(); return cachedFlow!! }
}
