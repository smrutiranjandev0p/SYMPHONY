package com.symphony.app.data.auth

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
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
) {
    private val firebaseApp: FirebaseApp? = FirebaseApp.getApps(context)
        .firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }

    private val auth: FirebaseAuth? = firebaseApp?.let(FirebaseAuth::getInstance)

    private val _state = MutableStateFlow(
        when (val user = auth?.currentUser) {
            null -> if (auth == null) SymphonyAccountState.NotConfigured else SymphonyAccountState.SignedOut
            else -> user.toAccountState()
        },
    )
    val state: StateFlow<SymphonyAccountState> = _state.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        val emailAccountPendingVerification = user != null &&
            user.providerData.any { it.providerId == "password" } &&
            !user.isEmailVerified
        if (emailAccountPendingVerification) {
            // Unverified email registrations must not pass the launch gate.
            firebaseAuth.signOut()
        } else {
            _state.value = user?.toAccountState() ?: SymphonyAccountState.SignedOut
        }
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
        val response = CredentialManager.create(activity).getCredential(
            context = activity,
            request = request,
        )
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

    private fun FirebaseUser.toAccountState() = SymphonyAccountState.SignedIn(
        uid = uid,
        email = email,
        displayName = displayName,
        photoUrl = photoUrl?.toString(),
        emailVerified = isEmailVerified,
        providers = providerData.mapNotNull { it.providerId }.toSet(),
    )
}
