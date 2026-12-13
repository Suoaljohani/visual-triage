package lab.vtriage.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import lab.vtriage.core.LText

@Serializable enum class Mode { DARK, LIGHT, SYSTEM }
@Serializable enum class BgKind { PRESET, SOLID, GRADIENT, IMAGE }
@Serializable enum class MotionLevel { FULL, SYSTEM, REDUCED }
@Serializable enum class Density { COMFORT, COMPACT }

/** Everything the administrator can change about how the app looks and behaves. Stored as one JSON document. */
@Serializable
data class Appearance(
    val preset: String = "nightward",
    val mode: Mode = Mode.DARK,
    /** null = use preset colour. */
    val primary: Long? = null,
    val accent: Long? = null,
    val bgKind: BgKind = BgKind.PRESET,
    val bgColor1: Long = 0xFF0B1320,
    val bgColor2: Long = 0xFF123040,
    val bgImage: String? = null,
    val bgDim: Float = 0.55f,
    val panelOpacity: Float = 0.92f,
    val corner: Int = 22,
    val fontScale: Float = 1f,
    val density: Density = Density.COMFORT,
    val appTitle: LText = LText("الفرز البصري", "Visual Triage"),
    val institution: LText = LText("قسم الطوارئ", "Emergency Department"),
    val showLogo: Boolean = true,
    val logoImage: String? = null,
    val motion: MotionLevel = MotionLevel.FULL,
    val motionSpeed: Float = 1f,
    val haptics: Boolean = true,
    val sound: Boolean = false,
    val optionColumns: Int = 0,          // 0 = automatic
    val showCounts: Boolean = true,
    val showRecent: Boolean = true,
    val showStatus: Boolean = true,
    val showClock: Boolean = true,
    val showCriticalButton: Boolean = true,
    val autoReturnSeconds: Int = 0,      // 0 = stay on result until the nurse moves on
    val texts: Map<String, LText> = emptyMap(),
) {
    companion object {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    }
}

enum class Lang(val tag: String) { AR("ar"), EN("en") }

data class PinRecord(val verifier: String, val salt: String, val iterations: Int, val failures: Int, val lockUntil: Long)

val Context.prefsStore: DataStore<Preferences> by preferencesDataStore(name = "vtriage_prefs")

class Prefs(private val store: DataStore<Preferences>) {
    private object K {
        val lang = stringPreferencesKey("lang"); val appearance = stringPreferencesKey("appearance")
        val pinHash = stringPreferencesKey("pin_verifier"); val pinSalt = stringPreferencesKey("pin_salt"); val pinIter = intPreferencesKey("pin_iter")
        val pinFails = intPreferencesKey("pin_failures"); val lockUntil = longPreferencesKey("pin_lock_until")
    }

    val lang: Flow<Lang> = store.data.map { p -> p[K.lang]?.let { runCatching { Lang.valueOf(it) }.getOrNull() } ?: Lang.AR }
    val appearance: Flow<Appearance> = store.data.map { p -> decode(p[K.appearance]) }
    val pinSet: Flow<Boolean> = store.data.map { it[K.pinHash] != null }

    suspend fun setLang(v: Lang) { store.edit { it[K.lang] = v.name } }
    suspend fun setAppearance(a: Appearance) { store.edit { it[K.appearance] = Appearance.json.encodeToString(Appearance.serializer(), a) } }
    suspend fun appearanceNow(): Appearance = appearance.first()
    suspend fun appearanceJson(): String? = store.data.first()[K.appearance]
    suspend fun restoreAppearanceJson(s: String?) { store.edit { if (s == null) it.remove(K.appearance) else it[K.appearance] = s } }

    suspend fun pin(): PinRecord? = store.data.first().let { p ->
        val v = p[K.pinHash] ?: return null
        PinRecord(v, p[K.pinSalt] ?: return null, p[K.pinIter] ?: return null, p[K.pinFails] ?: 0, p[K.lockUntil] ?: 0L)
    }
    suspend fun savePin(verifier: String, salt: String, iterations: Int) { store.edit {
        it[K.pinHash] = verifier; it[K.pinSalt] = salt; it[K.pinIter] = iterations; it[K.pinFails] = 0; it[K.lockUntil] = 0L
    } }
    suspend fun recordPinFailure(failures: Int, lockUntil: Long) { store.edit { it[K.pinFails] = failures; it[K.lockUntil] = lockUntil } }
    suspend fun clearPinFailures() { store.edit { it[K.pinFails] = 0; it[K.lockUntil] = 0L } }

    private fun decode(s: String?): Appearance = s?.let { runCatching { Appearance.json.decodeFromString(Appearance.serializer(), it) }.getOrNull() } ?: Appearance()
}
