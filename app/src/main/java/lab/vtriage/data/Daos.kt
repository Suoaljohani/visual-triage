package lab.vtriage.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PolicyDao {
    @Query("SELECT * FROM policy_versions ORDER BY importedUtc DESC")
    fun observeAll(): Flow<List<PolicyVersionEntity>>

    @Query("SELECT * FROM policy_versions ORDER BY importedUtc DESC")
    suspend fun all(): List<PolicyVersionEntity>

    @Query("SELECT * FROM policy_versions WHERE id = :id")
    suspend fun byId(id: String): PolicyVersionEntity?

    @Query("DELETE FROM policy_versions") suspend fun wipe()

    @Query("SELECT * FROM policy_versions WHERE active = 1 LIMIT 1")
    fun observeActive(): Flow<PolicyVersionEntity?>

    @Query("SELECT * FROM policy_versions WHERE active = 1 LIMIT 1")
    suspend fun active(): PolicyVersionEntity?

    /** Immutable: a version+hash can be inserted once; re-import of identical content is ignored. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(e: PolicyVersionEntity): Long

    @Query("UPDATE policy_versions SET active = 0")
    suspend fun clearActive()

    @Query("UPDATE policy_versions SET active = 1 WHERE id = :id")
    suspend fun setActive(id: String)

    @Transaction
    suspend fun activateAtomically(id: String) { clearActive(); setActive(id) }
}

@Dao
interface SessionDao {
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertSession(s: SessionEntity)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertAnswers(a: List<AnswerEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertResult(r: ResultEntity)

    @Query("SELECT COUNT(*) FROM screening_sessions WHERE confirmToken = :token")
    suspend fun countToken(token: String): Int

    @Query("SELECT * FROM screening_sessions WHERE confirmToken = :token LIMIT 1")
    suspend fun byToken(token: String): SessionEntity?

    /** Atomic, idempotent finalization: the whole session is written or nothing is. */
    @Transaction
    suspend fun finalize(s: SessionEntity, answers: List<AnswerEntity>, result: ResultEntity?): String {
        byToken(s.confirmToken)?.let { return it.id }
        insertSession(s); insertAnswers(answers); result?.let { insertResult(it) }
        return s.id
    }

    @Query("SELECT * FROM screening_sessions WHERE startedUtc BETWEEN :from AND :to ORDER BY startedUtc DESC")
    fun observeRange(from: Long, to: Long): Flow<List<SessionEntity>>

    @Query("SELECT * FROM screening_sessions WHERE startedUtc BETWEEN :from AND :to ORDER BY startedUtc DESC")
    suspend fun range(from: Long, to: Long): List<SessionEntity>

    @Query("SELECT * FROM screening_sessions WHERE id = :id") suspend fun session(id: String): SessionEntity?
    @Query("SELECT * FROM screening_answers WHERE sessionId = :id") suspend fun answers(id: String): List<AnswerEntity>
    @Query("SELECT * FROM screening_results WHERE sessionId = :id") suspend fun result(id: String): ResultEntity?
    @Query("SELECT * FROM screening_results WHERE sessionId IN (:ids)") suspend fun results(ids: List<String>): List<ResultEntity>

    @Query("SELECT COUNT(*) FROM screening_sessions") suspend fun count(): Int
    @Query("SELECT COUNT(*) FROM screening_sessions WHERE startedUtc >= :from") fun observeCountSince(from: Long): Flow<Int>

    @Query("SELECT * FROM screening_sessions") suspend fun allSessions(): List<SessionEntity>
    @Query("SELECT * FROM screening_answers") suspend fun allAnswers(): List<AnswerEntity>
    @Query("SELECT * FROM screening_results") suspend fun allResults(): List<ResultEntity>
    @Query("DELETE FROM screening_results") suspend fun wipeResults()
    @Query("DELETE FROM screening_answers") suspend fun wipeAnswers()
    @Query("DELETE FROM screening_sessions") suspend fun wipeSessions()
}

@Dao
interface RoomDao {
    @Query("SELECT * FROM rooms ORDER BY row, col") fun observeAll(): Flow<List<RoomEntity>>
    @Query("SELECT * FROM rooms ORDER BY row, col") suspend fun all(): List<RoomEntity>
    @Query("SELECT * FROM rooms WHERE id = :id") suspend fun byId(id: String): RoomEntity?
    @Query("SELECT * FROM rooms WHERE id = :id") fun observe(id: String): Flow<RoomEntity?>
    @Upsert suspend fun upsert(r: RoomEntity)
    @Upsert suspend fun upsertAll(r: List<RoomEntity>)
    @Query("DELETE FROM rooms WHERE id = :id") suspend fun delete(id: String)
    @Insert suspend fun insertEvent(e: RoomEventEntity)
    @Query("SELECT * FROM room_events WHERE roomId = :id ORDER BY atUtc DESC LIMIT 30") fun observeEvents(id: String): Flow<List<RoomEventEntity>>
    @Query("SELECT * FROM room_events") suspend fun allEvents(): List<RoomEventEntity>

    @Transaction
    suspend fun changeState(id: String, next: String, at: Long, role: String, reason: String?): Boolean {
        val r = byId(id) ?: return false
        if (r.state == next) return false
        upsert(r.copy(state = next, updatedUtc = at))
        insertEvent(RoomEventEntity(roomId = id, previous = r.state, next = next, atUtc = at, actorRole = role, reason = reason))
        return true
    }

    @Query("DELETE FROM rooms") suspend fun wipeRooms()
    @Query("DELETE FROM room_events") suspend fun wipeEvents()
}

@Dao
interface ReferenceDao {
    @Query("SELECT * FROM references_docs ORDER BY importedUtc DESC") fun observeAll(): Flow<List<ReferenceEntity>>
    @Query("SELECT * FROM references_docs WHERE id = :id") suspend fun byId(id: String): ReferenceEntity?
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(r: ReferenceEntity): Long
    @Query("SELECT * FROM references_docs") suspend fun all(): List<ReferenceEntity>
    @Query("DELETE FROM references_docs") suspend fun wipe()
}

@Dao
interface AuditDao {
    @Insert suspend fun insert(a: AuditEntity)
    @Query("SELECT * FROM audit_log ORDER BY atUtc DESC, id DESC LIMIT :limit") fun observeRecent(limit: Int): Flow<List<AuditEntity>>
    @Query("SELECT * FROM audit_log") suspend fun all(): List<AuditEntity>
    @Query("SELECT COUNT(*) FROM audit_log") suspend fun count(): Int
    @Query("DELETE FROM audit_log") suspend fun wipe()
}

@Dao
interface DraftDao {
    @Query("SELECT * FROM policy_drafts ORDER BY updatedUtc DESC") fun observeAll(): Flow<List<PolicyDraftEntity>>
    @Query("SELECT * FROM policy_drafts WHERE id = :id") suspend fun byId(id: String): PolicyDraftEntity?
    @Upsert suspend fun upsert(d: PolicyDraftEntity)
    @Query("DELETE FROM policy_drafts WHERE id = :id") suspend fun delete(id: String)
    @Query("SELECT * FROM policy_drafts") suspend fun all(): List<PolicyDraftEntity>
    @Query("DELETE FROM policy_drafts") suspend fun wipe()
}

@Dao
interface TrainingDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(s: TrainingSessionEntity): Long
    @Query("SELECT * FROM training_sessions WHERE startedUtc BETWEEN :from AND :to ORDER BY startedUtc DESC")
    fun observeRange(from: Long, to: Long): Flow<List<TrainingSessionEntity>>
    @Query("SELECT * FROM training_sessions WHERE startedUtc BETWEEN :from AND :to ORDER BY startedUtc DESC")
    suspend fun range(from: Long, to: Long): List<TrainingSessionEntity>
    @Query("SELECT * FROM training_sessions WHERE id = :id") suspend fun byId(id: String): TrainingSessionEntity?
    @Query("SELECT * FROM training_sessions WHERE kind = 'SCENARIO' ORDER BY startedUtc DESC") fun observeScenarioRuns(): Flow<List<TrainingSessionEntity>>
    @Query("SELECT COUNT(*) FROM training_sessions") suspend fun count(): Int
    @Query("DELETE FROM training_sessions") suspend fun wipe()
    @Query("SELECT * FROM training_sessions WHERE confirmToken = :token LIMIT 1") suspend fun byToken(token: String): TrainingSessionEntity?
}

@Database(
    entities = [PolicyVersionEntity::class, SessionEntity::class, AnswerEntity::class, ResultEntity::class, RoomEntity::class,
        RoomEventEntity::class, ReferenceEntity::class, AuditEntity::class, PolicyDraftEntity::class],
    version = 1, exportSchema = true,
)
abstract class OpsDb : RoomDatabase() {
    abstract fun policies(): PolicyDao
    abstract fun sessions(): SessionDao
    abstract fun rooms(): RoomDao
    abstract fun references(): ReferenceDao
    abstract fun audit(): AuditDao
    abstract fun drafts(): DraftDao
}

@Database(entities = [TrainingSessionEntity::class], version = 1, exportSchema = true)
abstract class TrainingDb : RoomDatabase() {
    abstract fun training(): TrainingDao
}
