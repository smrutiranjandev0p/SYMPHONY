package com.symphony.app.data.backup

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.common.truth.Truth.assertThat
import com.symphony.app.data.local.db.RecommendationExclusionDao
import com.symphony.app.data.local.db.SavedPlaylistDao
import com.symphony.app.data.playlist.PlaylistPublicMirror
import com.symphony.app.data.scrobbler.ExtraScrobblerPreferences
import com.symphony.app.data.scrobbler.ExtraService
import com.symphony.app.data.scrobbler.ScrobblerAccount
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], manifest = Config.NONE, application = Application::class)
class BackupScrobblerCredentialsTest {
    private val accounts = mapOf(
        ExtraService.LISTENBRAINZ to ScrobblerAccount("listenbrainz-token", "lb-user", "https://brainz.example/api"),
        ExtraService.LIBREFM to ScrobblerAccount("librefm-session", "libre-user", "https://libre.example"),
    )

    @Test
    fun backupExcludesReusableCredentialsButKeepsNonSecretAccountMetadata() = runBlocking {
        val source = MemoryPreferences()
        val sourceAccounts = ExtraScrobblerPreferences(source)
        accounts.forEach { (service, account) -> sourceAccounts.save(service, account) }
        val loginPreferences = mapOf(
            "symphony_apikey" to "lastfm-api-key",
            "symphony_apisecret" to "lastfm-api-secret",
            "symphony_sessionkey" to "lastfm-session",
            "symphony_username" to "lastfm-user",
            "ytm_cookies" to "youtube-cookie",
            "ytm_on_behalf_of_user" to "youtube-channel-delegation-token",
            "ytm_page_id" to "youtube-page-id-token",
            "spotify_sp_dc" to "spotify-cookie",
            "spotify_personal_token" to "spotify-personal-token",
            "spotify_client_token" to "spotify-client-token",
        )
        source.edit { prefs -> loginPreferences.forEach { (name, value) -> prefs[stringPreferencesKey(name)] = value } }

        val content = repository(source).buildBackup("test")
        val backup = Json.decodeFromString<BackupFile>(content)
        val expectedNonSecretProviderStrings = mapOf(
            "symphony_lb_user" to "lb-user",
            "symphony_lb_server" to "https://brainz.example/api",
            "symphony_librefm_user" to "libre-user",
            "symphony_librefm_server" to "https://libre.example",
            "symphony_username" to "lastfm-user",
        )
        assertThat(backup.prefs.strings).containsExactlyEntriesIn(expectedNonSecretProviderStrings)
        listOf(
            "listenbrainz-token",
            "librefm-session",
            "lastfm-api-key",
            "lastfm-api-secret",
            "lastfm-session",
            "youtube-cookie",
            "youtube-channel-delegation-token",
            "youtube-page-id-token",
            "spotify-cookie",
            "spotify-personal-token",
            "spotify-client-token",
        ).forEach { secret -> assertThat(content).doesNotContain(secret) }

        // A standard restore clears prior sessions and never imports credentials
        // from the file. Users reconnect integrations after restoring a backup.
        val destination = MemoryPreferences()
        destination.edit { prefs ->
            prefs[stringPreferencesKey("symphony_apikey")] = "old-api-key"
            prefs[stringPreferencesKey("symphony_apisecret")] = "old-api-secret"
            prefs[stringPreferencesKey("symphony_sessionkey")] = "old-session"
            prefs[stringPreferencesKey("symphony_lb_token")] = "old-lb-token"
            prefs[stringPreferencesKey("symphony_librefm_session")] = "old-libre-session"
        }
        assertThat(repository(destination).restore(content)).isEqualTo(RestoreResult.Success(0, 0))
        assertThat(destination.data.first()[stringPreferencesKey("symphony_apikey")]).isNull()
        assertThat(destination.data.first()[stringPreferencesKey("symphony_apisecret")]).isNull()
        assertThat(destination.data.first()[stringPreferencesKey("symphony_sessionkey")]).isNull()
        accounts.keys.forEach { service ->
            assertThat(ExtraScrobblerPreferences(destination).current(service).credential).isEmpty()
        }

        // The explicit keep-current-session path may preserve credentials already
        // on this device, but it still does not import credentials from the file.
        val preserveCurrent = MemoryPreferences()
        preserveCurrent.edit { prefs ->
            prefs[stringPreferencesKey("symphony_apikey")] = "current-api-key"
            prefs[stringPreferencesKey("symphony_apisecret")] = "current-api-secret"
            prefs[stringPreferencesKey("symphony_sessionkey")] = "current-session"
            prefs[stringPreferencesKey("symphony_username")] = "current-user"
            prefs[stringPreferencesKey("symphony_lb_token")] = "current-lb-token"
        }
        assertThat(repository(preserveCurrent).restore(content, preserveSignedInSession = true))
            .isEqualTo(RestoreResult.Success(0, 0))
        assertThat(preserveCurrent.data.first()[stringPreferencesKey("symphony_apikey")]).isEqualTo("current-api-key")
        assertThat(preserveCurrent.data.first()[stringPreferencesKey("symphony_apisecret")]).isEqualTo("current-api-secret")
        assertThat(preserveCurrent.data.first()[stringPreferencesKey("symphony_sessionkey")]).isEqualTo("current-session")
        assertThat(preserveCurrent.data.first()[stringPreferencesKey("symphony_lb_token")]).isNull()

        // Older backups may contain raw lw_* and provider credentials. Import
        // must normalize ordinary settings but discard credentials before write.
        val legacyPrefs = backup.prefs.copy(
            strings = backup.prefs.strings.mapKeys { (name, _) ->
                if (name.startsWith("symphony_")) "lw_${name.removePrefix("symphony_")}" else name
            } + mapOf(
                "lw_apikey" to "legacy-api-key",
                "lw_apisecret" to "legacy-api-secret",
                "lw_sessionkey" to "legacy-session",
                "lw_lb_token" to "legacy-lb-token",
                "lw_librefm_session" to "legacy-libre-session",
                "ytm_cookies" to "legacy-youtube-cookie",
                "spotify_sp_dc" to "legacy-spotify-cookie",
            ),
        )
        val legacyContent = Json.encodeToString(backup.copy(prefs = legacyPrefs))
        val legacyDestination = MemoryPreferences()
        assertThat(repository(legacyDestination).restore(legacyContent))
            .isEqualTo(RestoreResult.Success(0, 0))
        assertThat(legacyDestination.data.first()[stringPreferencesKey("symphony_apikey")]).isNull()
        assertThat(legacyDestination.data.first()[stringPreferencesKey("symphony_apisecret")]).isNull()
        assertThat(legacyDestination.data.first()[stringPreferencesKey("symphony_sessionkey")]).isNull()
        accounts.keys.forEach { service ->
            assertThat(ExtraScrobblerPreferences(legacyDestination).current(service).credential).isEmpty()
        }
        assertThat(legacyDestination.data.first()[stringPreferencesKey("symphony_username")]).isEqualTo("lastfm-user")
    }

    private fun repository(store: DataStore<Preferences>) = BackupRepository(
        context = RuntimeEnvironment.getApplication(),
        dataStore = store,
        playlistDao = mockk<SavedPlaylistDao>(relaxUnitFun = true) { coEvery { getAll() } returns emptyList() },
        recommendationExclusionDao = mockk<RecommendationExclusionDao>(relaxUnitFun = true) {
            coEvery { getAll() } returns emptyList()
        },
        playlistPublicMirror = mockk<PlaylistPublicMirror> { coEvery { writeFromDatabase() } returns Result.success(Unit) },
    )

    private class MemoryPreferences : DataStore<Preferences> {
        private val state = MutableStateFlow<Preferences>(emptyPreferences())
        override val data: Flow<Preferences> = state

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
            transform(state.value).also { state.value = it }
    }
}
