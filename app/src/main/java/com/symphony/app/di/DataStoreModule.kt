package com.symphony.app.di

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.byteArrayPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * One-time migration from the former app's internal `lw_*` preference namespace.
 * Values are copied to `symphony_*` keys before the old keys are removed, so
 * upgrades retain themes, EQ, scrobbling credentials, Jam settings and other
 * user preferences instead of silently resetting them.
 */
private fun copyPreferenceValue(
    target: MutablePreferences,
    keyName: String,
    value: Any,
) {
    when (value) {
        is Boolean -> target[booleanPreferencesKey(keyName)] = value
        is Int -> target[intPreferencesKey(keyName)] = value
        is Long -> target[longPreferencesKey(keyName)] = value
        is Float -> target[floatPreferencesKey(keyName)] = value
        is Double -> target[doublePreferencesKey(keyName)] = value
        is String -> target[stringPreferencesKey(keyName)] = value
        is ByteArray -> target[byteArrayPreferencesKey(keyName)] = value
        is Set<*> -> {
            require(value.all { it is String }) {
                "Unsupported non-string set in legacy preference '$keyName'"
            }
            target[stringSetPreferencesKey(keyName)] = value.filterIsInstance<String>().toSet()
        }
        else -> error("Unsupported legacy preference type for '$keyName': ${value::class.java.name}")
    }
}

/**
 * One-time migration from the former app's internal `lw_*` preference namespace.
 * Values are copied to `symphony_*` keys before the old keys are removed, so
 * upgrades retain themes, EQ, scrobbling credentials, Jam settings and other
 * user preferences instead of silently resetting them.
 */
private class LegacyPreferenceKeyMigration : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        currentData.asMap().keys.any { it.name.startsWith("lw_") }

    override suspend fun migrate(currentData: Preferences): Preferences {
        val migrated = currentData.toMutablePreferences()
        val existingNames = currentData.asMap().keys.mapTo(mutableSetOf()) { it.name }

        currentData.asMap().forEach { (oldKey, value) ->
            if (oldKey.name.startsWith("lw_")) {
                val newName = "symphony_${oldKey.name.removePrefix("lw_")}"
                // A new-format value always wins if both formats are present.
                if (newName !in existingNames) {
                    copyPreferenceValue(migrated, newName, value)
                }
                migrated.remove(oldKey)
            }
        }
        return migrated
    }

    override suspend fun cleanUp() = Unit
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "symphony_prefs",
    produceMigrations = { listOf(LegacyPreferenceKeyMigration()) },
    // Recover from a torn/corrupt preferences file instead of entering a
    // permanent startup crash loop. User playlists/downloads live in Room and
    // public storage, so they are not touched by this settings-only reset.
    // This file also holds login, so the reset used to log users out silently;
    // flag it so Login can say why and point at Restore backup.
    corruptionHandler = ReplaceFileCorruptionHandler { error ->
        Log.e("DataStoreModule", "symphony_prefs corrupt; reset to defaults", error)
        prefsReset = true
        emptyPreferences()
    },
)

@Volatile
private var prefsReset = false

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {

    /** True once after a corruption reset; Login shows the notice. */
    fun consumePrefsReset(): Boolean = prefsReset.also { prefsReset = false }

    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.dataStore
}
