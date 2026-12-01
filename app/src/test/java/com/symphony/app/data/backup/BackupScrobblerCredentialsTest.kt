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
    fun backupExcludesReusableCredentialsAndRequiresReconnectAfterRestore() = runBlocking {
        val source = MemoryPreferences()
        val sourceAccounts = ExtraScrobblerPreferences(source)
        accounts.forEach { (service, account) -> sourceAccounts.save(service, account) }
        val lastFm = mapOf(
            "lw_apikey" to "lastfm-api-key",
            "lw_apisecret" to "lastfm-api-secret",
            "lw_sessionkey" to "lastfm-session",
            "lw_username" to "lastfm-user",
        )
        source.edit { prefs ->
            (lastFm + mapOf(
                "ytm_cookies" to """{"SID":"sensitive-cookie"}""",
                "spotify_sp_dc" to "sensitive-sp-dc",
                "spotify_personal_token" to "sensitive-personal-token",
                "spotify_client_token" to "sensitive-client-token",
            )).forEach { (name, value) -> prefs[stringPreferencesKey(name)] = value }
        }

        val content = repository(source).buildBackup("test")
        val backup = Json.decodeFromString<BackupFile>(content)
        assertThat(backup.prefs.strings["lw_username"]).isEqualTo("lastfm-user")
        assertThat(backup.prefs.strings["lw_lb_user"]).isEqualTo("lb-user")
        assertThat(backup.prefs.strings["lw_librefm_user"]).isEqualTo("libre-user")
        listOf(
            "lw_apikey", "lw_apisecret", "lw_sessionkey", "lw_lb_token",
            "lw_librefm_session", "ytm_cookies", "spotify_sp_dc",
            "spotify_personal_token", "spotify_client_token",
        ).forEach { secret ->
            assertThat(backup.prefs.strings).doesNotContainKey(secret)
            assertThat(content).doesNotContain(secret)
        }

        for (preserveSignedInSession in listOf(false, true)) {
            val destination = MemoryPreferences()
            destination.edit { it[stringPreferencesKey("lw_sessionkey")] = "current-lastfm-session" }
            assertThat(repository(destination).restore(content, preserveSignedInSession))
                .isEqualTo(RestoreResult.Success(0, 0))
            val restoredAccounts = ExtraScrobblerPreferences(destination)
            accounts.forEach { (service, account) ->
                val restored = restoredAccounts.current(service)
                assertThat(restored.credential).isEmpty()
                assertThat(restored.user).isEqualTo(account.user)
                assertThat(restored.server).isEqualTo(account.server)
            }
            assertThat(destination.data.first()[stringPreferencesKey("lw_sessionkey")])
                .isEqualTo(if (preserveSignedInSession) "current-lastfm-session" else null)
            assertThat(destination.data.first()[stringPreferencesKey("lw_lb_token")]).isNull()
            assertThat(destination.data.first()[stringPreferencesKey("lw_librefm_session")]).isNull()
        }
    }


    @Test
    fun restoreStripsCredentialsFromOlderPlaintextBackups() = runBlocking {
        val destination = MemoryPreferences()
        val legacyBackup = BackupFile(
            createdAt = 1L,
            appVersion = "2.5",
            prefs = BackupPrefsSnapshot(
                strings = mapOf(
                    "ytm_cookies" to """{"SID":"old-cookie"}""",
                    "spotify_sp_dc" to "old-sp-dc",
                    "lw_apikey" to "old-api-key",
                    "lw_apisecret" to "old-api-secret",
                    "lw_sessionkey" to "old-session",
                    "lw_lb_token" to "old-lb-token",
                    "lw_librefm_session" to "old-libre-session",
                    "lw_username" to "kept-user",
                ),
            ),
            playlists = emptyList(),
        )
        val content = Json.encodeToString(BackupFile.serializer(), legacyBackup)

        assertThat(repository(destination).restore(content)).isEqualTo(RestoreResult.Success(0, 0))
        val restored = destination.data.first()
        listOf(
            "ytm_cookies", "spotify_sp_dc", "lw_apikey", "lw_apisecret",
            "lw_sessionkey", "lw_lb_token", "lw_librefm_session",
        ).forEach { assertThat(restored[stringPreferencesKey(it)]).isNull() }
        assertThat(restored[stringPreferencesKey("lw_username")]).isEqualTo("kept-user")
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
