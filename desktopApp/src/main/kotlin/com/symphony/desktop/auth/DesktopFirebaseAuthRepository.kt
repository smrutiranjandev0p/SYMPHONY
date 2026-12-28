package com.symphony.desktop.auth

import com.symphony.desktop.DesktopBackupSnapshot
import com.symphony.desktop.DesktopSettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

data class DesktopFirebaseConfig(
    val apiKey: String,
    val projectId: String,
) {
    val isConfigured: Boolean get() = apiKey.isNotBlank() && projectId.isNotBlank()

    companion object {
        fun load(): DesktopFirebaseConfig {
            val properties = readLocalEnvironment()
            fun value(key: String): String =
                System.getenv(key)?.trim()?.takeIf(String::isNotEmpty)
                    ?: properties[key]?.trim().orEmpty()
            return DesktopFirebaseConfig(
                apiKey = value("SYMPHONY_FIREBASE_API_KEY"),
                projectId = value("SYMPHONY_FIREBASE_PROJECT_ID"),
            )
        }

        private fun readLocalEnvironment(): Map<String, String> {
            val files = listOf(
                File(System.getProperty("user.dir"), ".env"),
                File(System.getProperty("user.home"), ".symphony/desktop.properties"),
            )
            return buildMap {
                files.filter(File::isFile).forEach { file ->
                    file.forEachLine { line ->
                        val text = line.trim()
                        if (text.isEmpty() || text.startsWith("#") || '=' !in text) return@forEachLine
                        val key = text.substringBefore('=').trim()
                        val value = text.substringAfter('=').trim().trim('"', '\'')
                        if (key.isNotBlank()) put(key, value)
                    }
                }
            }
        }
    }
}

@Serializable
data class DesktopFirebaseSession(
    val uid: String,
    val email: String,
    val displayName: String = "",
    val emailVerified: Boolean = false,
    val idToken: String,
    val refreshToken: String,
    val expiresAtEpochMs: Long,
)

/**
 * Firebase Identity Toolkit email/password adapter for the Windows app.
 * Refresh tokens are persisted only through WindowsCredentialVault (DPAPI).
 * Passwords are never stored. Account login is rejected until email verification.
 */
class DesktopFirebaseAuthRepository(
    private val config: DesktopFirebaseConfig = DesktopFirebaseConfig.load(),
    private val vault: WindowsCredentialVault = WindowsCredentialVault(),
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build(),
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val isConfigured: Boolean get() = config.isConfigured && WindowsCredentialVault.isWindows()

    suspend fun signIn(email: String, password: String): DesktopFirebaseSession =
        withContext(Dispatchers.IO) {
            requireConfigured()
            require(email.isNotBlank() && password.isNotEmpty()) { "Enter your email and password." }
            authenticate(
                endpoint = "accounts:signInWithPassword",
                body = JSONObject()
                    .put("email", email.trim())
                    .put("password", password)
                    .put("returnSecureToken", true),
            )
        }

    suspend fun createAccount(email: String, password: String): String =
        withContext(Dispatchers.IO) {
            requireConfigured()
            require(email.isNotBlank() && password.length >= 6) {
                "Enter a valid email and a password with at least 6 characters."
            }
            val response = JSONObject(
                postIdentity(
                    "accounts:signUp",
                    JSONObject()
                        .put("email", email.trim())
                        .put("password", password)
                        .put("returnSecureToken", true),
                ),
            )
            val created = sessionFromIdentityResponse(response)
            requireSession(created)
            postIdentity(
                "accounts:sendOobCode",
                JSONObject().put("requestType", "VERIFY_EMAIL").put("idToken", created.idToken),
            )
            "Verification email sent to " + created.email + ". Verify it, then sign in."
        }

    suspend fun sendPasswordReset(email: String) = withContext(Dispatchers.IO) {
        requireConfigured()
        require(email.isNotBlank()) { "Enter your account email first." }
        postIdentity(
            "accounts:sendOobCode",
            JSONObject().put("requestType", "PASSWORD_RESET").put("email", email.trim()),
        )
    }

    suspend fun restoreSession(): DesktopFirebaseSession? = withContext(Dispatchers.IO) {
        requireConfigured()
        val stored = vault.load() ?: return@withContext null
        val session = try {
            json.decodeFromString<DesktopFirebaseSession>(stored.toString(Charsets.UTF_8))
        } finally {
            stored.fill(0)
        }
        val fresh = if (session.expiresAtEpochMs > System.currentTimeMillis() + TOKEN_REFRESH_SKEW_MS) {
            session
        } else {
            refresh(session.refreshToken)
        }
        val profile = lookupProfile(fresh)
        if (!profile.emailVerified) {
            vault.clear()
            throw IOException("This Firebase account is not verified. Verify the email, then sign in again.")
        }
        persist(profile)
        profile
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        vault.clear()
    }

    suspend fun syncToCloud(session: DesktopFirebaseSession, snapshot: DesktopBackupSnapshot) =
        withContext(Dispatchers.IO) {
            requireConfigured()
            val active = ensureFresh(session)
            val payload = json.encodeToString(snapshot)
            val now = java.time.Instant.now().toString()
            val document = JSONObject().put(
                "fields",
                JSONObject()
                    .put("schemaVersion", JSONObject().put("integerValue", snapshot.schemaVersion.toString()))
                    .put("updatedAt", JSONObject().put("timestampValue", now))
                    .put("portableSnapshot", JSONObject().put("stringValue", payload)),
            )
            val request = Request.Builder()
                .url(documentUrl(active.uid))
                .header("Authorization", "Bearer " + active.idToken)
                .patch(document.toString().toRequestBody(JSON))
                .build()
            execute(request)
        }

    suspend fun restoreFromCloud(session: DesktopFirebaseSession): DesktopBackupSnapshot? =
        withContext(Dispatchers.IO) {
            requireConfigured()
            val active = ensureFresh(session)
            val request = Request.Builder()
                .url(documentUrl(active.uid))
                .header("Authorization", "Bearer " + active.idToken)
                .get()
                .build()
            val body = runCatching { execute(request) }.getOrElse { failure ->
                if (failure.message?.contains("HTTP 404") == true) return@withContext null
                throw failure
            }
            val payload = JSONObject(body)
                .optJSONObject("fields")
                ?.optJSONObject("portableSnapshot")
                ?.optString("stringValue")
                .orEmpty()
            if (payload.isBlank()) null else json.decodeFromString<DesktopBackupSnapshot>(payload)
        }

    suspend fun syncCurrentSettings(session: DesktopFirebaseSession, store: DesktopSettingsStore) {
        syncToCloud(session, store.exportBackupSnapshot())
    }

    suspend fun restoreToSettings(session: DesktopFirebaseSession, store: DesktopSettingsStore): Boolean {
        val snapshot = restoreFromCloud(session) ?: return false
        store.restoreBackupSnapshot(snapshot)
        return true
    }

    private fun authenticate(endpoint: String, body: JSONObject): DesktopFirebaseSession {
        val base = sessionFromIdentityResponse(JSONObject(postIdentity(endpoint, body)))
        requireSession(base)
        val profile = lookupProfile(base)
        if (!profile.emailVerified) {
            throw IOException("Email verification is required. Check your inbox and verify the account before signing in.")
        }
        persist(profile)
        return profile
    }

    private fun sessionFromIdentityResponse(response: JSONObject) = DesktopFirebaseSession(
        uid = response.optString("localId"),
        email = response.optString("email"),
        displayName = response.optString("displayName"),
        emailVerified = response.optBoolean("emailVerified", false),
        idToken = response.optString("idToken"),
        refreshToken = response.optString("refreshToken"),
        expiresAtEpochMs = System.currentTimeMillis() +
            (response.optString("expiresIn").toLongOrNull() ?: 3_600L) * 1_000L,
    )

    private fun refresh(refreshToken: String): DesktopFirebaseSession {
        val request = Request.Builder()
            .url("https://securetoken.googleapis.com/v1/token?key=" + enc(config.apiKey))
            .post(
                ("grant_type=refresh_token&refresh_token=" + enc(refreshToken))
                    .toRequestBody("application/x-www-form-urlencoded".toMediaType()),
            )
            .build()
        val response = JSONObject(execute(request))
        val session = DesktopFirebaseSession(
            uid = response.optString("user_id"),
            email = "",
            displayName = "",
            emailVerified = true,
            idToken = response.optString("id_token"),
            refreshToken = response.optString("refresh_token"),
            expiresAtEpochMs = System.currentTimeMillis() +
                (response.optString("expires_in").toLongOrNull() ?: 3_600L) * 1_000L,
        )
        requireSession(session)
        return session
    }

    private fun lookupProfile(session: DesktopFirebaseSession): DesktopFirebaseSession {
        val response = JSONObject(
            postIdentity(
                "accounts:lookup",
                JSONObject().put("idToken", session.idToken),
            ),
        )
        val user = response.optJSONArray("users")?.optJSONObject(0)
        return session.copy(
            email = user?.optString("email").orEmpty(),
            displayName = user?.optString("displayName").orEmpty(),
            emailVerified = user?.optBoolean("emailVerified", false) ?: false,
        )
    }

    private fun ensureFresh(session: DesktopFirebaseSession): DesktopFirebaseSession {
        val refreshed = if (session.expiresAtEpochMs <= System.currentTimeMillis() + TOKEN_REFRESH_SKEW_MS) {
            refresh(session.refreshToken)
        } else session
        val profile = lookupProfile(refreshed)
        if (!profile.emailVerified) throw IOException("Verify the account email before cloud sync.")
        persist(profile)
        return profile
    }

    private fun persist(session: DesktopFirebaseSession) {
        val bytes = json.encodeToString(session).toByteArray(Charsets.UTF_8)
        try {
            vault.save(bytes)
        } finally {
            bytes.fill(0)
        }
    }

    private fun postIdentity(endpoint: String, body: JSONObject): String {
        val request = Request.Builder()
            .url("https://identitytoolkit.googleapis.com/v1/" + endpoint + "?key=" + enc(config.apiKey))
            .post(body.toString().toRequestBody(JSON))
            .build()
        return execute(request)
    }

    private fun execute(request: Request): String =
        http.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val reason = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull().orEmpty()
                throw IOException(
                    "Firebase request failed with HTTP " + response.code +
                        if (reason.isNotBlank()) ": " + reason else ".",
                )
            }
            body
        }

    private fun documentUrl(uid: String): String =
        "https://firestore.googleapis.com/v1/projects/" + enc(config.projectId) +
            "/databases/(default)/documents/users/" + enc(uid) + "/desktopState"

    private fun requireConfigured() {
        check(config.isConfigured) {
            "Firebase Desktop sync is not configured. Set SYMPHONY_FIREBASE_API_KEY and SYMPHONY_FIREBASE_PROJECT_ID in your local .env file."
        }
        check(WindowsCredentialVault.isWindows()) {
            "Secure account sessions require Windows DPAPI and are available on Windows 10/11."
        }
    }

    private fun requireSession(session: DesktopFirebaseSession) {
        check(session.uid.isNotBlank() && session.idToken.isNotBlank() && session.refreshToken.isNotBlank()) {
            "Firebase returned an incomplete sign-in session."
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8)

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
        private const val TOKEN_REFRESH_SKEW_MS = 90_000L
    }
}
