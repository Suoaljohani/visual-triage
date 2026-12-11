package lab.vtriage.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import lab.vtriage.ui.theme.Lang

enum class ThemePref { DARK, LIGHT, SYSTEM }
enum class MotionPref { SYSTEM, REDUCED, FULL }
enum class DeviceRole { ENTRANCE_SCREENING, TRAINING_STATION, SUPERVISOR }

data class AppSettings(
    val lang: Lang = Lang.AR,
    val theme: ThemePref = ThemePref.DARK,
    val motion: MotionPref = MotionPref.SYSTEM,
    val sound: Boolean = false,          // off by default; never used for clinical alerts
    val haptic: Boolean = true,
    val role: DeviceRole = DeviceRole.ENTRANCE_SCREENING,
    val retentionDays: Int? = null,      // null = not configured (requires authorized local policy)
    val openingSeen: Boolean = false,
    val pinSet: Boolean = false,
)

val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "vtriage_settings")

class SettingsRepo(private val store: DataStore<Preferences>) {
    private object K {
        val lang = stringPreferencesKey("lang"); val theme = stringPreferencesKey("theme"); val motion = stringPreferencesKey("motion")
        val sound = booleanPreferencesKey("sound"); val haptic = booleanPreferencesKey("haptic"); val role = stringPreferencesKey("role")
        val retention = intPreferencesKey("retention_days"); val opening = booleanPreferencesKey("opening_seen")
        val pinHash = stringPreferencesKey("pin_verifier"); val pinSalt = stringPreferencesKey("pin_salt"); val pinIter = intPreferencesKey("pin_iter")
        val pinFails = intPreferencesKey("pin_failures"); val lockUntil = longPreferencesKey("pin_lock_until")
    }

    val flow: Flow<AppSettings> = store.data.map { p ->
        AppSettings(
            lang = p[K.lang]?.let { runCatching { Lang.valueOf(it) }.getOrNull() } ?: Lang.AR,
            theme = p[K.theme]?.let { runCatching { ThemePref.valueOf(it) }.getOrNull() } ?: ThemePref.DARK,
            motion = p[K.motion]?.let { runCatching { MotionPref.valueOf(it) }.getOrNull() } ?: MotionPref.SYSTEM,
            sound = p[K.sound] ?: false, haptic = p[K.haptic] ?: true,
            role = p[K.role]?.let { runCatching { DeviceRole.valueOf(it) }.getOrNull() } ?: DeviceRole.ENTRANCE_SCREENING,
            retentionDays = p[K.retention], openingSeen = p[K.opening] ?: false, pinSet = p[K.pinHash] != null,
        )
    }

    suspend fun current() = flow.first()
    suspend fun setLang(v: Lang) = store.edit { it[K.lang] = v.name }
    suspend fun setTheme(v: ThemePref) = store.edit { it[K.theme] = v.name }
    suspend fun setMotion(v: MotionPref) = store.edit { it[K.motion] = v.name }
    suspend fun setSound(v: Boolean) = store.edit { it[K.sound] = v }
    suspend fun setHaptic(v: Boolean) = store.edit { it[K.haptic] = v }
    suspend fun setRole(v: DeviceRole) = store.edit { it[K.role] = v.name }
    suspend fun setRetention(v: Int?) = store.edit { if (v == null) it.remove(K.retention) else it[K.retention] = v }
    suspend fun setOpeningSeen() = store.edit { it[K.opening] = true }

    data class PinRecord(val verifier: String, val salt: String, val iterations: Int, val failures: Int, val lockUntil: Long)

    suspend fun pin(): PinRecord? = store.data.first().let { p ->
        val v = p[K.pinHash] ?: return null
        PinRecord(v, p[K.pinSalt] ?: return null, p[K.pinIter] ?: return null, p[K.pinFails] ?: 0, p[K.lockUntil] ?: 0L)
    }
    suspend fun savePin(verifier: String, salt: String, iterations: Int) = store.edit {
        it[K.pinHash] = verifier; it[K.pinSalt] = salt; it[K.pinIter] = iterations; it[K.pinFails] = 0; it[K.lockUntil] = 0L
    }
    suspend fun recordPinFailure(failures: Int, lockUntil: Long) = store.edit { it[K.pinFails] = failures; it[K.lockUntil] = lockUntil }
    suspend fun clearPinFailures() = store.edit { it[K.pinFails] = 0; it[K.lockUntil] = 0L }
    suspend fun failuresAndLock(): Pair<Int, Long> = store.data.first().let { (it[K.pinFails] ?: 0) to (it[K.lockUntil] ?: 0L) }
}
