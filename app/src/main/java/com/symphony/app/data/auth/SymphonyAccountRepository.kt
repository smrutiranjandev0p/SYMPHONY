package com.symphony.app.data.auth

import android.app.Activity
import android.content.Context
import com.symphony.app.BuildConfig
import com.symphony.app.data.local.SettingsPreferences
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FacebookAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface SymphonyAccountState {
    data object NotConfigured : SymphonyAccountState
    data object SignedOut : SymphonyAccountState
    data class SignedIn(
        val uid: String,
        val email: String?,
        val displayName: String?,
        val photoUrl: String?,
        val emailVerified: Boolean,
        val providers: Set<String>,
    ) : SymphonyAccountState
}

/**
 * First-party SYMPHONY identity backed by Firebase Authentication.
 *
 * Firebase is optional at build time so contributors can still build the app
 * before the owner adds app/google-services.json. Auth actions fail clearly
 * when the Firebase Android app/provider configuration has not been supplied.
 */
@Singleton
class SymphonyAccountRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val settingsPreferences: SettingsPreferences,
) {
    private val firebaseApp: FirebaseApp? = FirebaseApp.getApps(context)
        .firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }

    private val auth: FirebaseAuth? = firebaseApp?.let { FirebaseAuth.getInstance(it) }

    private val _state = MutableStateFlow(
        when (val user = auth?.currentUser) {
            null -> if (auth == null) SymphonyAccountState.NotConfigured else SymphonyAccountState.SignedOut
            else -> user.toAuthState()
        },
    )
    val state: StateFlow<SymphonyAccountState> = _state.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        _state.value = firebaseAuth.currentUser?.toAuthState() ?: SymphonyAccountState.SignedOut
    }

    init {
        auth?.addAuthStateListener(authListener)
    }

    fun isConfigured(): Boolean = auth != null

    suspend fun createEmailAccount(email: String, password: String): Result<String> = authResult {
        val firebaseAuth = requireAuth()
        val normalizedEmail = email.trim()
        val user = firebaseAuth.createUserWithEmailAndPassword(normalizedEmail, password).await().user
            ?: error("SYMPHONY account could not be created.")
        user.sendEmailVerification().await()
        firebaseAuth.signOut()
        "Verification email sent to $normalizedEmail. Verify your email, then sign in."
    }

    suspend fun signInWithEmail(email: String, password: String): Result<String> = authResult {
        val firebaseAuth = requireAuth()
        val signedInUser = firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await().user
            ?: error("SYMPHONY sign-in did not return an account.")
        signedInUser.reload().await()
        val user = firebaseAuth.currentUser ?: signedInUser
        if (!user.isEmailVerified) {
            runCatching { user.sendEmailVerification().await() }
            firebaseAuth.signOut()
            error("Verify your email first. We have sent another verification link.")
        }
        _state.value = user.toAccountState()
        "Signed in to SYMPHONY."
    }

    suspend fun sendPasswordReset(email: String): Result<String> = authResult {
        requireAuth().sendPasswordResetEmail(email.trim()).await()
        "Password reset email sent. Check your inbox."
    }

    suspend fun signInWithGoogle(activity: Activity): Result<String> = authResult {
        val firebaseAuth = requireAuth()
        val webClientId = activity.resources
            .getIdentifier("default_web_client_id", "string", activity.packageName)
            .takeIf { it != 0 }
            ?.let(activity::getString)
            .orEmpty()
        check(webClientId.isNotBlank()) {
            "Google sign-in is not configured yet. Add the Firebase google-services.json file with the Google provider enabled."
        }

        val googleOption = GetGoogleIdOption.Builder()
            .setServerClientId(webClientId)
            .setFilterByAuthorizedAccounts(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()
        val credentialManager = CredentialManager.create(activity)
        val response = try {
            credentialManager.getCredential(
                context = activity,
                request = request,
            )
        } catch (_: NoCredentialException) {
            // The credential bottom sheet can return no credentials when there is
            // no matching account on-device or Google sign-in prompts are disabled.
            // The explicit button flow can still let the user choose an account.
            val buttonOption = GetSignInWithGoogleOption.Builder(webClientId).build()
            val buttonRequest = GetCredentialRequest.Builder()
                .addCredentialOption(buttonOption)
                .build()
            credentialManager.getCredential(
                context = activity,
                request = buttonRequest,
            )
        }
        val credential = response.credential
        check(
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
        ) { "Google did not return a supported sign-in credential. Please try again." }

        val googleToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(googleToken, null)).await()
        "Signed in with Google."
    }

    suspend fun signInWithFacebook(accessToken: String): Result<String> = authResult {
        require(accessToken.isNotBlank()) { "Facebook did not return an access token." }
        requireAuth().signInWithCredential(FacebookAuthProvider.getCredential(accessToken)).await()
        "Signed in with Facebook."
    }

    suspend fun updateDisplayName(displayName: String): Result<String> = authResult {
        val user = requireAuth().currentUser ?: error("Sign in to a SYMPHONY account first.")
        val safeName = displayName.trim()
        require(safeName.isNotBlank()) { "Enter a display name." }
        user.updateProfile(
            UserProfileChangeRequest.Builder()
                .setDisplayName(safeName)
                .build(),
        ).await()
        user.reload().await()
        _state.value = requireAuth().currentUser?.toAccountState() ?: SymphonyAccountState.SignedOut
        "Profile name updated."
    }

    suspend fun deleteAccount(): Result<String> = authResult {
        val firebaseAuth = requireAuth()
        val user = firebaseAuth.currentUser
            ?: error("Sign in to your SYMPHONY account before deleting it.")
        val apiBaseUrl = BuildConfig.SYMPHONY_ACCOUNT_API_URL.trim().trimEnd('/')
        check(apiBaseUrl.startsWith("https://", ignoreCase = true)) {
            "Account deletion is unavailable because the secure SYMPHONY account service is not configured."
        }
        val idToken = user.getIdToken(false).await().token
            ?: error("Firebase did not provide an account token. Sign in again and retry.")

        val request = Request.Builder()
            .url("$apiBaseUrl/v1/account/me")
            .header("Authorization", "Bearer $idToken")
            .delete()
            .build()

        val deleted = withContext(Dispatchers.IO) {
            OkHttpClient().newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val serverMessage = runCatching {
                        JSONObject(body).optString("error")
                    }.getOrNull().orEmpty()
                    throw IllegalStateException(
                        serverMessage.ifBlank { "Account deletion failed. Please retry or contact SYMPHONY support." },
                    )
                }
                JSONObject(body).optBoolean("deleted")
            }
        }
        check(deleted) { "The account service did not confirm deletion. Please retry." }

        settingsPreferences.clearAccountProfile()
        firebaseAuth.signOut()
        "Your SYMPHONY account and server-side billing records were deleted. Google Play subscriptions are not cancelled automatically; cancel any active subscription separately in Google Play."
    }

    fun signOut() {
        auth?.signOut()
    }

    private fun requireAuth(): FirebaseAuth = auth
        ?: throw IllegalStateException(
            "SYMPHONY account services are not connected yet. Add app/google-services.json from the SYMPHONY Firebase project.",
        )

    private suspend fun authResult(action: suspend () -> String): Result<String> = try {
        Result.success(action())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(IllegalStateException(friendlyMessage(error), error))
    }

    private fun friendlyMessage(error: Throwable): String {
        if (error is NoCredentialException) {
            return "No Google account is available for sign-in on this device. Add or re-authenticate a Google Account in Android Settings, then try again."
        }
        val code = (error as? FirebaseAuthException)?.errorCode.orEmpty()
        return when (code.uppercase()) {
            "ERROR_INVALID_EMAIL" -> "That email address is not valid."
            "ERROR_EMAIL_ALREADY_IN_USE" -> "An account already exists with this email. Try signing in."
            "ERROR_WEAK_PASSWORD" -> "Choose a stronger password with at least 6 characters."
            "ERROR_USER_NOT_FOUND", "ERROR_INVALID_LOGIN_CREDENTIALS", "ERROR_INVALID_CREDENTIAL" -> "No matching account was found. Check your details."
            "ERROR_WRONG_PASSWORD" -> "That password is incorrect."
            "ERROR_USER_DISABLED" -> "This SYMPHONY account has been disabled."
            "ERROR_OPERATION_NOT_ALLOWED" -> "This sign-in provider is not enabled in Firebase Authentication yet."
            "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" -> "This email already uses another sign-in method. Sign in with that method first."
            "ERROR_NETWORK_REQUEST_FAILED" -> "Could not reach the account service. Check your internet connection."
            "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Please wait a little and try again."
            else -> error.message?.takeIf { it.isNotBlank() } ?: "Authentication failed. Please try again."
        }
    }

    private fun FirebaseUser.toAuthState(): SymphonyAccountState =
        if (providerData.any { it.providerId == "password" } && !isEmailVerified) {
            SymphonyAccountState.SignedOut
        } else {
            toAccountState()
        }

    private fun FirebaseUser.toAccountState() = SymphonyAccountState.SignedIn(
        uid = uid,
        email = email,
        displayName = displayName,
        photoUrl = photoUrl?.toString(),
        emailVerified = isEmailVerified,
        providers = providerData.mapNotNull { it.providerId }.toSet(),
    )
}
