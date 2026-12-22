package com.symphony.app.data.backup

import androidx.datastore.core.DataStore
import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.symphony.app.data.autoeq.autoEqDataStore
import com.symphony.app.playback.automix.api.autoMixDataStore
import com.symphony.app.data.local.db.SavedPlaylistDao
import com.symphony.app.data.local.db.SavedPlaylistEntity
import com.symphony.app.data.local.db.RecommendationExclusionDao
import com.symphony.app.data.local.db.RecommendationExclusionEntity
import com.symphony.app.data.local.readSafely
import com.symphony.app.data.playlist.PlaylistPublicMirror
import com.symphony.app.playback.loudnessDataStore
import com.symphony.app.playback.usb.internalDirectDataStore
import com.symphony.app.playback.usb.usbExclusiveDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private const val SCHEMA_VERSION = 9
private const val BACKUP_TYPE = "symphony-backup"

/**
 * Preference keys whose on-disk type is Long. Backup schema <= 7 incorrectly
 * narrowed every Long to Int and restored it with an Int key. Preferences keys
 * are name-based, so reading one of those values through a Long key then throws
 * ClassCastException. Keep the names here both to repair old backups and to
 * normalise already-damaged preferences when they are backed up again.
 */
private val LONG_PREFERENCE_NAMES = setOf(
    "ytm_connected_at",
    "ytm_last_sync_at",
)

/**
 * Reusable login credentials must never be written into a plain JSON backup.
 * Keep both old and current preference names so even a backup made by a
 * pre-migration build cannot reintroduce tokens when restored.
 */
private val SENSITIVE_CREDENTIAL_PREFERENCE_NAMES = setOf(
    "ytm_cookies",
    "ytm_on_behalf_of_user",
    "ytm_page_id",
    "spotify_sp_dc",
    "spotify_personal_token",
    "spotify_personal_token_expires",
    "spotify_client_token",
    "spotify_client_token_expires",
    "lw_apikey",
    "lw_apisecret",
    "lw_sessionkey",
    "lw_lb_token",
    "lw_librefm_session",
    "symphony_apikey",
    "symphony_apisecret",
    "symphony_sessionkey",
    "symphony_lb_token",
    "symphony_librefm_session",
)

@Serializable
data class BackupPrefsSnapshot(
    val strings: Map<String, String> = emptyMap(),
    val booleans: Map<String, Boolean> = emptyMap(),
    val integers: Map<String, Int> = emptyMap(),
    val longs: Map<String, Long> = emptyMap(),
    val floats: Map<String, Float> = emptyMap(),
    val stringSets: Map<String, Set<String>> = emptyMap(),
)

@Serializable
data class BackupPlaylistSnapshot(
    val id: Long,
    val title: String,
    val subtitle: String,
    val mode: String,
    val tracksJson: String,
    val createdAtMillis: Long,
    val discoverSignature: String? = null,
    val customCoverUri: String? = null,
    val isPinned: Boolean = false,
)

/** Explicit recommendation exclusions were added to backup schema v7. */
@Serializable
data class BackupRecommendationExclusionSnapshot(
    val trackKey: String,
    val excludedAtMillis: Long,
    val trackName: String = "",
    val artistName: String = "",
)

@Serializable
data class BackupFile(
    val type: String = BACKUP_TYPE,
    val schemaVersion: Int = SCHEMA_VERSION,
    val createdAt: Long,
    val appVersion: String,
    val prefs: BackupPrefsSnapshot,
    val playlists: List<BackupPlaylistSnapshot>,
    val recommendationExclusions: List<BackupRecommendationExclusionSnapshot> = emptyList(),
    /** Separate DataStore files (EQ, loudness, automix, USB), added in schema v9. */
    val extraStores: Map<String, BackupPrefsSnapshot> = emptyMap(),
)

sealed interface RestoreResult {
    data class Success(val playlistCount: Int, val exclusionCount: Int) : RestoreResult
    data object UnsupportedSchema : RestoreResult
    data object InvalidFile : RestoreResult
    data class Failed(val message: String) : RestoreResult
}

sealed interface BackupCheck {
    data class Valid(val playlistCount: Int) : BackupCheck
    data object UnsupportedSchema : BackupCheck
    data object Invalid : BackupCheck
}

/**
 * Faithful port of settings.js's Backup & Restore (§8.6): serializes the
 * entire local storage (all DataStore prefs, saved playlists, and explicit
 * recommendation exclusions) into one JSON file, and restores it with a
 * pre-restore snapshot so any failure mid-apply rolls back automatically
 * rather than leaving a half-restored state.
 *
 * Older backups remain compatible; their former automatic history is
 * intentionally ignored and never converted into explicit dislikes.
 */
@Singleton
class BackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dataStore: DataStore<Preferences>,
    private val playlistDao: SavedPlaylistDao,
    private val recommendationExclusionDao: RecommendationExclusionDao,
    private val playlistPublicMirror: PlaylistPublicMirror,
) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    fun checkBackup(content: String): BackupCheck {
        val backup = runCatching { json.decodeFromString<BackupFile>(content) }.getOrNull()
            ?: return BackupCheck.Invalid
        if (backup.type != BACKUP_TYPE) return BackupCheck.Invalid
        if (backup.schemaVersion > SCHEMA_VERSION) return BackupCheck.UnsupportedSchema
        return BackupCheck.Valid(backup.playlists.size)
    }

    suspend fun buildBackup(appVersionName: String): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val prefsSnapshot = dataStore.data.first().toSnapshot().withoutSensitiveCredentials()
        val extraStores = extraStores().mapValues { (_, store) -> store.data.first().toSnapshot().withoutSensitiveCredentials() }
        val playlists = playlistDao.getAll().map {
            BackupPlaylistSnapshot(
                id = it.id,
                title = it.title,
                subtitle = it.subtitle,
                mode = it.mode,
                tracksJson = it.tracksJson,
                createdAtMillis = it.createdAtMillis,
                discoverSignature = it.discoverSignature,
                customCoverUri = it.customCoverUri,
                isPinned = it.isPinned,
            )
        }
        val exclusions = recommendationExclusionDao.getAll().map {
            BackupRecommendationExclusionSnapshot(
                trackKey = it.trackKey,
                excludedAtMillis = it.excludedAtMillis,
                trackName = it.trackName,
                artistName = it.artistName,
            )
        }
        val backup = BackupFile(
            createdAt = System.currentTimeMillis(),
            appVersion = appVersionName,
            prefs = prefsSnapshot,
            playlists = playlists,
            recommendationExclusions = exclusions,
            extraStores = extraStores,
        )
        json.encodeToString(backup)
    }

    suspend fun restore(
        content: String,
        preserveSignedInSession: Boolean = false,
    ): RestoreResult {
        val backup = try {
            json.decodeFromString<BackupFile>(content)
        } catch (e: Exception) {
            return RestoreResult.InvalidFile
        }
        if (backup.type != BACKUP_TYPE) return RestoreResult.InvalidFile
        if (backup.schemaVersion > SCHEMA_VERSION) return RestoreResult.UnsupportedSchema

        val currentPrefs = try {
            dataStore.data.first()
        } catch (error: Exception) {
            return RestoreResult.Failed(error.message ?: "Could not read current settings")
        }
        val preservedAuthStrings = if (preserveSignedInSession) {
            AUTH_PREFERENCE_NAMES.mapNotNull { name ->
                currentPrefs.readSafely(stringPreferencesKey(name))?.let { value -> name to value }
            }.toMap()
        } else {
            emptyMap()
        }

        // Keep a private in-memory rollback snapshot with credentials intact.
        // The user-exported JSON backup is redacted; a failed restore must not log
        // the user out merely because its rollback snapshot was redacted too.
        val previousPrefsSnapshot = currentPrefs.toSnapshot()
        val previousExtraStores = try {
            extraStores().mapValues { (_, store) -> store.data.first().toSnapshot() }
        } catch (e: Exception) {
            return RestoreResult.Failed(e.message ?: "Could not snapshot current audio settings")
        }
        val previousPlaylists = try { playlistDao.getAll() } catch (e: Exception) { emptyList() }
        val previousExclusions = try { recommendationExclusionDao.getAll() } catch (e: Exception) { emptyList() }

        return try {
            dataStore.edit { mutablePrefs ->
                mutablePrefs.clear()
                mutablePrefs.applySnapshot(backup.prefs.withoutSensitiveCredentials())
                if (preserveSignedInSession) {
                    preservedAuthStrings.forEach { (name, value) ->
                        mutablePrefs[stringPreferencesKey(name)] = value
                    }
                    mutablePrefs[booleanPreferencesKey(GUEST_MODE_PREFERENCE)] = false
                }
            }
            restoreExtraStores(backup.extraStores)
            playlistDao.replaceAll(backup.playlists.map { p ->
                SavedPlaylistEntity(
                    id = p.id,
                    title = p.title,
                    subtitle = p.subtitle,
                    mode = p.mode,
                    tracksJson = p.tracksJson,
                    createdAtMillis = p.createdAtMillis,
                    discoverSignature = p.discoverSignature,
                    customCoverUri = p.customCoverUri,
                    isPinned = p.isPinned,
                )
            })
            if (backup.schemaVersion >= 7) {
                recommendationExclusionDao.clear()
                recommendationExclusionDao.upsertAll(
                    backup.recommendationExclusions.map {
                        RecommendationExclusionEntity(
                            trackKey = it.trackKey,
                            excludedAtMillis = it.excludedAtMillis,
                            trackName = it.trackName,
                            artistName = it.artistName,
                        )
                    },
                )
            }
            playlistPublicMirror.writeFromDatabase()
            RestoreResult.Success(backup.playlists.size, backup.recommendationExclusions.size)
        } catch (e: Exception) {
            try {
                dataStore.edit { mutablePrefs ->
                    mutablePrefs.clear()
                    mutablePrefs.applySnapshot(previousPrefsSnapshot, redactSensitiveCredentials = false)
                }
                restoreExtraStores(previousExtraStores, redactSensitiveCredentials = false)
                playlistDao.replaceAll(previousPlaylists)
                recommendationExclusionDao.clear()
                recommendationExclusionDao.upsertAll(previousExclusions)
            } catch (rollbackError: Exception) {
                // Nothing more we can safely do — surface the original failure.
            }
            RestoreResult.Failed(e.message ?: "Restore failed")
        }
    }

    private fun extraStores(): Map<String, DataStore<Preferences>> = mapOf(
        "autoeq_prefs" to context.autoEqDataStore,
        "loudness_prefs" to context.loudnessDataStore,
        "automix_prefs" to context.autoMixDataStore,
        "internal_direct_prefs" to context.internalDirectDataStore,
        "usb_exclusive_prefs" to context.usbExclusiveDataStore,
    )

    private suspend fun restoreExtraStores(
        snapshots: Map<String, BackupPrefsSnapshot>,
        redactSensitiveCredentials: Boolean = true,
    ) {
        val stores = extraStores()
        snapshots.forEach { (name, snapshot) ->
            stores[name]?.edit {
                it.clear()
                it.applySnapshot(snapshot, redactSensitiveCredentials)
            }
        }
    }

    private fun Preferences.toSnapshot(): BackupPrefsSnapshot {
        val strings = mutableMapOf<String, String>()
        val booleans = mutableMapOf<String, Boolean>()
        val integers = mutableMapOf<String, Int>()
        val longs = mutableMapOf<String, Long>()
        val floats = mutableMapOf<String, Float>()
        val stringSets = mutableMapOf<String, Set<String>>()
        for (entry in asMap()) {
            val key = entry.key.name
            when (val value = entry.value) {
                is String -> strings[key] = value
                is Boolean -> booleans[key] = value
                // A timestamp found as Int has already been truncated by the
                // old schema and cannot be reconstructed; reset it safely.
                is Int -> if (key in LONG_PREFERENCE_NAMES) longs[key] = 0L else integers[key] = value
                is Long -> longs[key] = value
                // Float prefs (lyrics scale, app volume, loudness preamp) were silently dropped before v9.
                is Float -> floats[key] = value
                is Set<*> -> stringSets[key] = value.mapNotNull { it as? String }.toSet()
                else -> Unit
            }
        }
        return BackupPrefsSnapshot(strings, booleans, integers, longs, floats, stringSets)
    }

    /**
     * Backup files created before the SYMPHONY preference namespace used `lw_*`
     * keys. Normalize those names on import so older backups restore into the
     * current settings keys. When both forms exist, the current SYMPHONY key wins.
     */
    private fun <T> Map<String, T>.withCurrentPreferenceNames(): Map<String, T> {
        val normalized = linkedMapOf<String, T>()
        forEach { (name, value) ->
            if (!name.startsWith("lw_")) normalized[name] = value
        }
        forEach { (name, value) ->
            if (name.startsWith("lw_")) {
                val currentName = "symphony_${name.removePrefix("lw_")}"
                normalized.putIfAbsent(currentName, value)
            }
        }
        return normalized
    }

    private fun BackupPrefsSnapshot.withoutSensitiveCredentials(): BackupPrefsSnapshot = copy(
        strings = strings.filterKeys { it !in SENSITIVE_CREDENTIAL_PREFERENCE_NAMES },
        booleans = booleans.filterKeys { it !in SENSITIVE_CREDENTIAL_PREFERENCE_NAMES },
        integers = integers.filterKeys { it !in SENSITIVE_CREDENTIAL_PREFERENCE_NAMES },
        longs = longs.filterKeys { it !in SENSITIVE_CREDENTIAL_PREFERENCE_NAMES },
        floats = floats.filterKeys { it !in SENSITIVE_CREDENTIAL_PREFERENCE_NAMES },
        stringSets = stringSets.filterKeys { it !in SENSITIVE_CREDENTIAL_PREFERENCE_NAMES },
    )

    private fun MutablePreferences.applySnapshot(
        snapshot: BackupPrefsSnapshot,
        redactSensitiveCredentials: Boolean = true,
    ) {
        val safeSnapshot = if (redactSensitiveCredentials) snapshot.withoutSensitiveCredentials() else snapshot
        safeSnapshot.strings.withCurrentPreferenceNames().forEach { (k, v) -> this[stringPreferencesKey(k)] = v }
        safeSnapshot.booleans.withCurrentPreferenceNames().forEach { (k, v) -> this[booleanPreferencesKey(k)] = v }
        // Repair v7-and-older backups that wrote Long preferences into the integer bucket.
        safeSnapshot.integers.withCurrentPreferenceNames().forEach { (k, v) ->
            if (k in LONG_PREFERENCE_NAMES) this[longPreferencesKey(k)] = 0L else this[intPreferencesKey(k)] = v
        }
        safeSnapshot.longs.withCurrentPreferenceNames().forEach { (k, v) -> this[longPreferencesKey(k)] = v }
        safeSnapshot.floats.withCurrentPreferenceNames().forEach { (k, v) -> this[floatPreferencesKey(k)] = v }
        safeSnapshot.stringSets.withCurrentPreferenceNames().forEach { (k, v) -> this[stringSetPreferencesKey(k)] = v }
    }

    private companion object {
        const val GUEST_MODE_PREFERENCE = "symphony_guest_mode"
        val AUTH_PREFERENCE_NAMES = listOf(
            "symphony_apikey",
            "symphony_apisecret",
            "symphony_sessionkey",
            "symphony_username",
        )
    }
}
