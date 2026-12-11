package lab.vtriage.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Operational (clinical-mode) store. Contains NO patient identifiers, names, MRN, images or free text.
 * Session ids are random UUIDs. Training/demo records live in a physically separate database
 * ([TrainingDb]) and can never be joined into these tables.
 */

@Entity(tableName = "policy_versions", indices = [Index(value = ["version", "hash"], unique = true), Index("policyId")])
@kotlinx.serialization.Serializable
data class PolicyVersionEntity(
    @PrimaryKey val id: String,           // "<policyId>@<version>#<hash12>"
    val policyId: String,
    val version: String,
    val hash: String,                      // sha-256 of canonical payload
    val kind: String,                      // PolicyKind
    val schemaVersion: Int,
    val payloadJson: String,               // canonical payload — immutable once inserted
    val importedUtc: Long,
    val origin: String,                    // BUNDLED_DEMO | IMPORTED_FILE | DRAFT_EXPORT
    val trust: String,                     // TrustStatus at import
    val dateStatus: String,
    val findingsJson: String,
    val errorCount: Int,
    val active: Boolean = false,           // only ever true for a clinically activatable package
)

@Entity(tableName = "screening_sessions", indices = [Index(value = ["confirmToken"], unique = true), Index("startedUtc")])
@kotlinx.serialization.Serializable
data class SessionEntity(
    @PrimaryKey val id: String,
    val mode: String,                      // CLINICAL only in this DB
    val startedUtc: Long,
    val endedUtc: Long,
    val zoneOffsetMin: Int,
    val elapsedMs: Long,                   // monotonic (SystemClock.elapsedRealtime) delta
    val status: String,                    // CONFIRMED | ABORTED | INCOMPLETE_CONFIRMED
    val policyId: String,
    val policyVersion: String,
    val policyHash: String,
    val confirmToken: String,              // idempotency key: one draft → at most one session
)

@Entity(
    tableName = "screening_answers",
    primaryKeys = ["sessionId", "questionId"],
    foreignKeys = [ForeignKey(SessionEntity::class, ["id"], ["sessionId"], onDelete = ForeignKey.RESTRICT)],
)
@kotlinx.serialization.Serializable
data class AnswerEntity(val sessionId: String, val questionId: String, val code: String, val recordedUtc: Long)

@Entity(
    tableName = "screening_results",
    foreignKeys = [ForeignKey(SessionEntity::class, ["id"], ["sessionId"], onDelete = ForeignKey.RESTRICT)],
)
@kotlinx.serialization.Serializable
data class ResultEntity(
    @PrimaryKey val sessionId: String,
    val complete: Boolean,
    val score: Int?,
    val threshold: Int?,
    val urgent: String,
    val precautions: String,              // comma separated precaution ids
    val precautionsIndeterminate: Boolean,
    val destination: String?,
    val destinationStatus: String,
    val traceJson: String,
    val policyHash: String,
)

@Entity(tableName = "rooms")
@kotlinx.serialization.Serializable
data class RoomEntity(
    @PrimaryKey val id: String,
    val labelAr: String,
    val labelEn: String,
    val route: String?,                   // relation to a stream label (wayfinding only, never clinical input)
    val col: Int, val row: Int, val w: Int, val h: Int,
    val state: String,                    // AVAILABLE | OCCUPIED | CLEANING | UNAVAILABLE | UNKNOWN
    val updatedUtc: Long,
    val illustrative: Boolean,            // true = sample schematic, not the real hospital plan
)

@Entity(tableName = "room_events", indices = [Index("roomId")])
@kotlinx.serialization.Serializable
data class RoomEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roomId: String,
    val previous: String,
    val next: String,
    val atUtc: Long,
    val actorRole: String,
    val reason: String?,                  // short coded reason only, never patient text
)

@Entity(tableName = "references_docs", indices = [Index(value = ["hash"], unique = true)])
@kotlinx.serialization.Serializable
data class ReferenceEntity(
    @PrimaryKey val id: String,
    val title: String,
    val version: String,
    val issuer: String,
    val hash: String,
    val pages: Int,
    val mime: String,
    val relPath: String,                  // app-private relative path
    val status: String,                   // IMPORTED_UNVERIFIED | APPROVED (approval only via trusted policy package)
    val importedUtc: Long,
    val sizeBytes: Long,
)

@Entity(tableName = "audit_log", indices = [Index("atUtc")])
@kotlinx.serialization.Serializable
data class AuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val atUtc: Long,
    val type: String,
    val actorRole: String,
    val entity: String,
    val detail: String,                   // never patient data
    val result: String,
)

@Entity(tableName = "policy_drafts")
@kotlinx.serialization.Serializable
data class PolicyDraftEntity(
    @PrimaryKey val id: String,
    val name: String,
    val basedOn: String?,
    val payloadJson: String,
    val updatedUtc: Long,
)

// ------------------------- training / demo store (separate DB file) -------------------------

@Entity(tableName = "training_sessions", indices = [Index("startedUtc"), Index(value = ["confirmToken"], unique = true)])
@kotlinx.serialization.Serializable
data class TrainingSessionEntity(
    @PrimaryKey val id: String,
    val kind: String,                     // DEMO_SCREENING | SCENARIO
    val scenarioId: String?,
    val startedUtc: Long,
    val endedUtc: Long,
    val zoneOffsetMin: Int,
    val elapsedMs: Long,
    val answersJson: String,
    val urgent: String?,
    val destination: String?,
    val score: Int?,
    val complete: Boolean,
    val rubricPoints: Int?,
    val rubricMax: Int?,
    val policyId: String,
    val policyHash: String,
    val confirmToken: String,
)
