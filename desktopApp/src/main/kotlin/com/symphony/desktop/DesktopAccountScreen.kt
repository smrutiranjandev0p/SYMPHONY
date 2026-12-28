package com.symphony.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.symphony.desktop.auth.DesktopFirebaseAuthRepository
import com.symphony.desktop.auth.DesktopFirebaseSession
import kotlinx.coroutines.launch

@Composable
fun DesktopAccountScreen(
    store: DesktopSettingsStore,
    auth: DesktopFirebaseAuthRepository,
    modifier: Modifier = Modifier,
    onRestored: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var session by remember { mutableStateOf<DesktopFirebaseSession?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(auth) {
        if (!auth.isConfigured) return@LaunchedEffect
        busy = true
        runCatching { auth.restoreSession() }
            .onSuccess { restored ->
                session = restored
                status = if (restored != null) "Signed in as " + restored.email else "No saved account session."
            }
            .onFailure { failure -> error = failure.message ?: "Could not restore the saved session." }
        busy = false
    }

    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("SYMPHONY ACCOUNT", color = Color(0xFF9B7BFF), fontSize = 11.sp, letterSpacing = 2.sp)
        Text("Your account across devices", fontSize = 25.sp, fontWeight = FontWeight.Bold)

        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF141824))) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (session == null) {
                    Text("Email and password", fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it.take(254); error = null },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Email address") },
                        enabled = !busy,
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it.take(256); error = null },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        enabled = !busy,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            enabled = auth.isConfigured && !busy && email.isNotBlank() && password.isNotEmpty(),
                            onClick = {
                                scope.launch {
                                    busy = true
                                    error = null
                                    status = null
                                    runCatching { auth.signIn(email.trim(), password) }
                                        .onSuccess { signedIn ->
                                            session = signedIn
                                            password = ""
                                            status = "Signed in as " + signedIn.email
                                        }
                                        .onFailure { failure -> error = failure.message ?: "Sign-in failed." }
                                    busy = false
                                }
                            },
                        ) { Text(if (busy) "Please wait…" else "Sign in") }
                        TextButton(
                            enabled = auth.isConfigured && !busy && email.isNotBlank() && password.length >= 6,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    error = null
                                    status = null
                                    runCatching { auth.createAccount(email.trim(), password) }
                                        .onSuccess { message ->
                                            password = ""
                                            status = message
                                        }
                                        .onFailure { failure -> error = failure.message ?: "Account creation failed." }
                                    busy = false
                                }
                            },
                        ) { Text("Create account") }
                    }
                    TextButton(
                        enabled = auth.isConfigured && !busy && email.isNotBlank(),
                        onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                status = null
                                runCatching { auth.sendPasswordReset(email.trim()) }
                                    .onSuccess { status = "Password reset email requested. Check your inbox." }
                                    .onFailure { failure -> error = failure.message ?: "Password reset request failed." }
                                busy = false
                            }
                        },
                    ) { Text("Forgot password?") }
                    Text(
                        "Email verification is required before sign-in. Google and Facebook sign-in are not yet enabled in this Desktop preview.",
                        color = Color(0xFF9AA2B5),
                        fontSize = 11.sp,
                    )
                } else {
                    Text("SIGNED IN", color = Color(0xFF9BD6B2), fontSize = 10.sp, letterSpacing = 2.sp)
                    Text(session!!.email.ifBlank { session!!.uid }, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    Text("Refresh token is encrypted by Windows DPAPI for the current Windows user. It is not stored in regular preferences or included in portable backups.", color = Color(0xFF9AA2B5), fontSize = 11.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(enabled = !busy, onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                status = null
                                runCatching { auth.syncCurrentSettings(session!!, store) }
                                    .onSuccess {
                                        status = "Your profile and portable settings were uploaded to your private Firestore document."
                                        DesktopSystemTrayService.notify("Cloud backup complete", "SYMPHONY settings uploaded.")
                                    }
                                    .onFailure { failure -> error = failure.message ?: "Cloud upload failed." }
                                busy = false
                            }
                        }) { Text(if (busy) "Working…" else "Upload to cloud") }
                        TextButton(enabled = !busy, onClick = {
                            scope.launch {
                                busy = true
                                error = null
                                status = null
                                runCatching { auth.restoreToSettings(session!!, store) }
                                    .onSuccess { restored ->
                                        if (restored) {
                                            status = "Cloud settings restored on this PC. Re-link any library files whose paths differ."
                                            DesktopTrayActions.notify("Settings restored", "Cloud settings applied to this PC.")
                                            onRestored()
                                        } else {
                                            status = "No cloud backup exists for this account yet."
                                        }
                                    }
                                    .onFailure { failure -> error = failure.message ?: "Cloud restore failed." }
                                busy = false
                            }
                        }) { Text("Restore from cloud") }
                    }
                    TextButton(enabled = !busy, onClick = {
                        scope.launch {
                            busy = true
                            runCatching { auth.signOut() }
                                .onSuccess {
                                    session = null
                                    status = "Signed out. Local library and preferences remain on this PC."
                                }
                                .onFailure { failure -> error = failure.message ?: "Sign-out failed." }
                            busy = false
                        }
                    }) { Text("Sign out") }
                }
            }
        }

        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF141824))) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CLOUD SYNC BOUNDARY", fontWeight = FontWeight.SemiBold)
                Text(
                    "Upload and restore are explicit actions, not silent last-write-wins sync. The cloud document is scoped to users/{uid}/desktopState; Firebase security rules must enforce request.auth.uid == uid. Audio files are never uploaded. Library paths are device-local references. Passwords and refresh tokens are never sent to Firestore.",
                    color = Color(0xFF9AA2B5),
                    fontSize = 11.sp,
                )
            }
        }
        if (!auth.isConfigured) {
            Text("Set SYMPHONY_FIREBASE_API_KEY and SYMPHONY_FIREBASE_PROJECT_ID in your local .env file, enable Email/Password in Firebase Authentication, and apply docs/desktop-account-setup.md.", color = Color(0xFFE8C78A), fontSize = 11.sp)
        }
        status?.let { Text(it, color = Color(0xFF9BD6B2), fontSize = 12.sp) }
        error?.let { Text(it, color = Color(0xFFFF9B9B), fontSize = 12.sp) }
        Spacer(Modifier.height(2.dp))
    }
}
