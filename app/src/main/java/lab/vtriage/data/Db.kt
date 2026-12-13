package lab.vtriage.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/*
 * Local store. NO patient identifiers are ever collected: no name, MRN, ID number, phone, photo or free text about
 * the patient. A triage record is: time, duration, answers given (snapshot), route proposed/final, precautions.
 */

@Entity(tableName = "triage", indices = [Index("startedUtc"), Index("routeId")])
@Serializable
data class TriageEntity(
    @PrimaryKey val id: String,
    val startedUtc: Long,
    val endedUtc: Long,
    val zoneOffsetMin: Int,
    val durationMs: Long,
    val routeId: String,
    val routeNameAr: String,
    val routeNameEn: String,
    val routeColor: Long,
    val proposedRouteId: String,
    val overridden: Boolean,
    val overrideReason: String?,
    val immediate: Boolean,
    /** JSON list of [AnswerSnap]: question / answer text as shown at the time. */
    val answersJson: String,
    val precautions: String,
    val flags: String,
    val protocolVersion: Int,
    val sequence: Int,
)

@Serializable
data class AnswerSnap(val qid: String, val qAr: String, val qEn: String, val oAr: List<String>, val oEn: List<String>)

@Entity(tableName = "protocol_versions")
@Serializable
data class ProtocolEntity(
    @PrimaryKey val version: Int,
    val json: String,
    val createdUtc: Long,
    val note: String,
    val active: Boolean,
    val approvedBy: String? = null,
    val approvedRole: String? = null,
    val approvedUtc: Long? = null,
    val approvalNote: String? = null,
)

@Entity(tableName = "route_status")
@Serializable
data class RouteStatusEntity(@PrimaryKey val routeId: String, val status: String, val updatedUtc: Long)

@Entity(tableName = "audit_log", indices = [Index("atUtc")])
@Serializable
data class AuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val atUtc: Long,
    val type: String,
    val actorRole: String,
    val entity: String,
    val detail: String,
    val result: String,
)

data class RouteCount(val routeId: String, val n: Int)

@Dao
interface TriageDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(e: TriageEntity): Long
    @Query("SELECT * FROM triage WHERE startedUtc >= :from AND startedUtc < :to ORDER BY startedUtc DESC")
    fun observeRange(from: Long, to: Long): Flow<List<TriageEntity>>
    @Query("SELECT * FROM triage WHERE startedUtc >= :from AND startedUtc < :to ORDER BY startedUtc DESC")
    suspend fun range(from: Long, to: Long): List<TriageEntity>
    @Query("SELECT * FROM triage ORDER BY startedUtc DESC LIMIT :n") fun observeRecent(n: Int): Flow<List<TriageEntity>>
    @Query("SELECT routeId, COUNT(*) AS n FROM triage WHERE startedUtc >= :from GROUP BY routeId") fun observeCounts(from: Long): Flow<List<RouteCount>>
    @Query("SELECT * FROM triage WHERE id = :id") suspend fun get(id: String): TriageEntity?
    @Query("SELECT * FROM triage ORDER BY startedUtc") suspend fun all(): List<TriageEntity>
    @Query("SELECT COALESCE(MAX(sequence), 0) FROM triage WHERE startedUtc >= :from") suspend fun maxSequenceSince(from: Long): Int
    @Query("DELETE FROM triage") suspend fun wipe()
    @Query("DELETE FROM triage WHERE startedUtc < :before") suspend fun deleteBefore(before: Long): Int
}

@Dao
interface ProtocolDao {
    @Query("SELECT * FROM protocol_versions WHERE active = 1 LIMIT 1") fun observeActive(): Flow<ProtocolEntity?>
    @Query("SELECT * FROM protocol_versions WHERE active = 1 LIMIT 1") suspend fun active(): ProtocolEntity?
    @Query("SELECT * FROM protocol_versions ORDER BY version DESC") fun observeAll(): Flow<List<ProtocolEntity>>
    @Query("SELECT * FROM protocol_versions ORDER BY version") suspend fun all(): List<ProtocolEntity>
    @Query("SELECT * FROM protocol_versions WHERE version = :v") suspend fun get(v: Int): ProtocolEntity?
    @Query("SELECT COALESCE(MAX(version), 0) FROM protocol_versions") suspend fun maxVersion(): Int
    @Insert suspend fun insert(e: ProtocolEntity)
    @Query("UPDATE protocol_versions SET active = 0") suspend fun deactivateAll()
    @Query("UPDATE protocol_versions SET active = 1 WHERE version = :v") suspend fun activate(v: Int)
    @Query("UPDATE protocol_versions SET approvedBy = :by, approvedRole = :role, approvedUtc = :at, approvalNote = :note WHERE version = :v")
    suspend fun approve(v: Int, by: String, role: String, at: Long, note: String)
    @Query("DELETE FROM protocol_versions") suspend fun wipe()
}

@Dao
interface RouteStatusDao {
    @Query("SELECT * FROM route_status") fun observe(): Flow<List<RouteStatusEntity>>
    @Query("SELECT * FROM route_status") suspend fun all(): List<RouteStatusEntity>
    @Upsert suspend fun upsert(e: RouteStatusEntity)
    @Query("DELETE FROM route_status") suspend fun wipe()
}

@Dao
interface AuditDao {
    @Insert suspend fun insert(e: AuditEntity)
    @Query("SELECT * FROM audit_log ORDER BY atUtc DESC LIMIT :n") fun observeRecent(n: Int): Flow<List<AuditEntity>>
    @Query("SELECT * FROM audit_log ORDER BY atUtc") suspend fun all(): List<AuditEntity>
    @Query("DELETE FROM audit_log") suspend fun wipe()
}

@Database(entities = [TriageEntity::class, ProtocolEntity::class, RouteStatusEntity::class, AuditEntity::class], version = 1, exportSchema = true)
abstract class AppDb : RoomDatabase() {
    abstract fun triage(): TriageDao
    abstract fun protocols(): ProtocolDao
    abstract fun status(): RouteStatusDao
    abstract fun audit(): AuditDao
}
