package lab.vtriage

import android.content.Context
import androidx.room.Room
import lab.vtriage.data.AdminAuth
import lab.vtriage.data.AuditLog
import lab.vtriage.data.OpsDb
import lab.vtriage.data.PolicyRepo
import lab.vtriage.data.ReferenceRepo
import lab.vtriage.data.RoomsRepo
import lab.vtriage.data.ScreeningRepo
import lab.vtriage.data.SettingsRepo
import lab.vtriage.data.TrainingDb
import lab.vtriage.data.settingsStore
import lab.vtriage.domain.policy.PolicyValidator
import lab.vtriage.domain.policy.TrustStore

/**
 * Manual dependency container (no DI framework: the graph is small and explicit).
 * Two physically separate databases: operational and training/demo.
 * No destructive migration fallback is configured: schema changes must ship a tested Migration.
 */
class AppContainer(val context: Context, inMemory: Boolean = false) {
    val ops: OpsDb = (if (inMemory) Room.inMemoryDatabaseBuilder(context, OpsDb::class.java) else Room.databaseBuilder(context, OpsDb::class.java, OPS_DB)).build()
    val training: TrainingDb = (if (inMemory) Room.inMemoryDatabaseBuilder(context, TrainingDb::class.java) else Room.databaseBuilder(context, TrainingDb::class.java, TRAINING_DB)).build()
    val settings = SettingsRepo(context.settingsStore)
    val audit = AuditLog(ops.audit())
    /** Trust anchors are provisioned by the facility outside this app; none exist in this build (fail closed). */
    val trust = TrustStore.NONE
    val validator = PolicyValidator(trust)
    val policies = PolicyRepo(context, ops, audit, validator)
    val screening = ScreeningRepo(ops, training, audit)
    val rooms = RoomsRepo(ops, audit)
    val references = ReferenceRepo(context, ops, audit)
    val records = lab.vtriage.data.RecordsRepo(ops, training)
    val backup = lab.vtriage.data.BackupRepo(ops, training, context.filesDir, audit)
    val admin = AdminAuth(settings, audit)

    companion object {
        const val OPS_DB = "vtriage-ops.db"
        const val TRAINING_DB = "vtriage-training.db"
    }
}
