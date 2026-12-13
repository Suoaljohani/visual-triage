package lab.vtriage

import android.content.Context
import androidx.room.Room
import lab.vtriage.data.AdminAuth
import lab.vtriage.data.AppDb
import lab.vtriage.data.AuditLog
import lab.vtriage.data.BackupRepo
import lab.vtriage.data.Prefs
import lab.vtriage.data.ProtocolRepo
import lab.vtriage.data.StatusRepo
import lab.vtriage.data.TriageRepo
import lab.vtriage.data.prefsStore

/** Manual dependency container: the graph is small and explicit. */
class AppContainer(val context: Context, inMemory: Boolean = false) {
    val db: AppDb = (if (inMemory) Room.inMemoryDatabaseBuilder(context, AppDb::class.java) else Room.databaseBuilder(context, AppDb::class.java, DB)).build()
    val prefs = Prefs(context.prefsStore)
    val audit = AuditLog(db.audit())
    val protocols = ProtocolRepo(db, audit)
    val triage = TriageRepo(db, audit)
    val status = StatusRepo(db, audit)
    val backup = BackupRepo(db, prefs, context.filesDir, audit)
    val admin = AdminAuth(prefs, audit)

    companion object { const val DB = "vtriage.db" }
}
