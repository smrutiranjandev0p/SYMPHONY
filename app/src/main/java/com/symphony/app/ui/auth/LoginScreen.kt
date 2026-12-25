package com.symphony.app.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContracts
import com.facebook.CallbackManager
import com.facebook.FacebookSdk
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.symphony.app.R
import com.symphony.app.data.auth.SymphonyAccountState
import com.symphony.app.ui.common.adaptiveContentWidth
import com.symphony.app.ui.theme.ExpressivePillShape
import kotlin.math.abs
import kotlin.math.sin

/**
 * SYMPHONY account entry.
 *
 * Email/password, Google and Facebook authenticate against the SYMPHONY
 * Firebase Authentication project. YouTube Music remains independently
 * available under Settings → YouTube.
 */
@Composable
fun LoginScreen(
    onContinueAsGuest: () -> Unit,
    onRestoreBackupAndSignIn: ((String) -> Unit)? = null,
    onDismissError: (() -> Unit)? = null,
    errorMessage: String? = null,
    isBusy: Boolean = false,
    onOpenDownloads: (() -> Unit)? = null,
    accountViewModel: AccountAuthViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val accountState by accountViewModel.accountState.collectAsStateWithLifecycle()
    val authBusy by accountViewModel.isBusy.collectAsStateWithLifecycle()
    val authFeedback by accountViewModel.feedback.collectAsStateWithLifecycle()

    var restoreReadError by remember {
        mutableStateOf(
            if (com.symphony.app.di.DataStoreModule.consumePrefsReset()) context.getString(R.string.login_prefs_reset) else null,
        )
    }
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null && onRestoreBackupAndSignIn != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read this backup")
            }
            content.onSuccess {
                restoreReadError = null
                onRestoreBackupAndSignIn(it)
            }.onFailure {
                restoreReadError = it.message ?: "Could not read this backup"
            }
        }
    }


    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var createAccountMode by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val busy = authBusy || isBusy

    // Motion is intentionally limited to the hero area (wordmark + music icons
    // + audio spectrum). The sign-in card and every action below remain static.
    val heroMotion = rememberInfiniteTransition(label = "symphonyHeroMotion")
    val heroFloatY by heroMotion.animateFloat(
        initialValue = -1.8f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "heroFloatY",
    )
    val heroBreath by heroMotion.animateFloat(
        initialValue = 0.985f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "heroBreath",
    )
    val spectrumPhase by heroMotion.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_600, easing = LinearEasing),
        ),
        label = "spectrumPhase",
    )
    val iconColourPhase by heroMotion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "iconColourPhase",
    )
    val wordmarkShimmer by heroMotion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wordmarkShimmer",
    )
    val emblemPulse by heroMotion.animateFloat(
        initialValue = 0.965f,
        targetValue = 1.035f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "emblemPulse",
    )
    // Slow outer-canvas aurora drift. Read inside drawBehind so only the
    // background redraws; the form and its controls do not animate/recompose.
    val ambientDrift by heroMotion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24_000, easing = LinearEasing),
        ),
        label = "ambientDrift",
    )

    Scaffold(containerColor = colors.surface) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF080A14))
                .drawBehind {
                    val width = size.width
                    val height = size.height
                    val drift = ambientDrift

                    // Clearly visible premium perimeter lighting: midnight navy
                    // underneath saturated rose, violet and teal aurora pools.
                    // These are behind the existing layout; no card/control is changed.
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFB64F78).copy(alpha = 0.68f),
                                Color(0xFF793A62).copy(alpha = 0.42f),
                                Color.Transparent,
                            ),
                            center = Offset(width * (0.02f + drift * 0.10f), height * 0.08f),
                            radius = width * 1.05f,
                        ),
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF755CE0).copy(alpha = 0.62f),
                                Color(0xFF493B91).copy(alpha = 0.34f),
                                Color.Transparent,
                            ),
                            center = Offset(width * (0.98f - drift * 0.12f), height * 0.30f),
                            radius = width * 0.98f,
                        ),
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF278D91).copy(alpha = 0.54f),
                                Color(0xFF205E70).copy(alpha = 0.28f),
                                Color.Transparent,
                            ),
                            center = Offset(width * (0.02f + drift * 0.08f), height * 0.62f),
                            radius = width * 0.82f,
                        ),
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF9A4D9D).copy(alpha = 0.50f),
                                Color(0xFF633D82).copy(alpha = 0.28f),
                                Color.Transparent,
                            ),
                            center = Offset(width * (0.98f - drift * 0.10f), height * 0.78f),
                            radius = width * 0.92f,
                        ),
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFB45A69).copy(alpha = 0.50f),
                                Color(0xFF79404F).copy(alpha = 0.22f),
                                Color.Transparent,
                            ),
                            center = Offset(width * 0.48f, height * 1.02f),
                            radius = height * 0.72f,
                        ),
                    )

                    // Narrow cinematic light wash through the outer canvas.
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0x332C2449),
                                Color.Transparent,
                                Color(0x33204755),
                                Color(0x442C1830),
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(width, height),
                        ),
                    )

                    // Sparse, softly illuminated particles keep the finish refined.
                    val glints = listOf(
                        Offset(width * (0.12f + drift * 0.04f), height * 0.22f),
                        Offset(width * (0.86f - drift * 0.03f), height * 0.16f),
                        Offset(width * 0.94f, height * 0.48f),
                        Offset(width * 0.06f, height * 0.74f),
                        Offset(width * (0.82f + drift * 0.03f), height * 0.91f),
                    )
                    glints.forEachIndexed { index, point ->
                        drawCircle(
                            color = if (index % 2 == 0) {
                                Color(0xFFFFB8D0).copy(alpha = 0.24f)
                            } else {
                                Color(0xFF9CF5E8).copy(alpha = 0.22f)
                            },
                            radius = if (index == 2) 2.2f else 1.6f,
                            center = point,
                        )
                    }

                    // Keep text readable without crushing the perimeter colours.
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color(0x4403050D)),
                            center = Offset(width * 0.50f, height * 0.48f),
                            radius = maxOf(width, height) * 0.96f,
                        ),
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .adaptiveContentWidth(maxWidth = 520.dp)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            translationY = heroFloatY * 0.45f
                            alpha = heroBreath
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(13.dp),
                        color = lerp(Color(0xFF512B40), Color(0xFF24494B), iconColourPhase),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = lerp(Color(0xFFFFC1D4), Color(0xFF9AFFF0), iconColourPhase),
                            modifier = Modifier
                                .padding(9.dp)
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = 0.97f + iconColourPhase * 0.08f
                                    scaleY = 0.97f + iconColourPhase * 0.08f
                                },
                        )
                    }
                    Text(
                        "SYMPHONY",
                        modifier = Modifier
                            .padding(start = 10.dp)
                            .graphicsLayer {
                                scaleX = 0.995f + wordmarkShimmer * 0.012f
                                alpha = 0.94f + wordmarkShimmer * 0.06f
                            },
                        style = MaterialTheme.typography.titleLarge,
                        color = lerp(Color(0xFFF5EAF1), Color(0xFFCBB8FF), wordmarkShimmer),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.2.sp,
                    )
                }

                Spacer(Modifier.height(20.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                        .graphicsLayer { translationY = heroFloatY }
                        .drawBehind {
                            // A compact audio-spectrum visual stays entirely inside
                            // this 126dp hero slot; it cannot cross the tagline below.
                            val barCount = 25
                            val barWidth = 3.2.dp.toPx()
                            val maxSpan = minOf(size.width * 0.82f, 280.dp.toPx())
                            val barsWidth = barCount * barWidth
                            val gap = (maxSpan - barsWidth) / (barCount - 1)
                            val startX = (size.width - maxSpan) / 2f
                            val centerY = size.height / 2f
                            val minHeight = 6.dp.toPx()
                            val variableHeight = 39.dp.toPx()

                            val rose = Color(0xFFFF9EC5)
                            val violet = Color(0xFFB9A2FF)
                            val aqua = Color(0xFF82F2E3)

                            for (index in 0 until barCount) {
                                val position = index.toFloat() / (barCount - 1)
                                val waveA = abs(sin(spectrumPhase.toDouble() + index * 0.48))
                                val waveB = abs(sin(spectrumPhase.toDouble() * 0.72 - index * 0.27))
                                val energy = (0.22 + waveA * 0.56 + waveB * 0.22).toFloat()
                                val barHeight = minHeight + variableHeight * energy
                                val x = startX + index * (barWidth + gap)
                                val top = centerY - barHeight / 2f
                                val barColour = when {
                                    position < 0.5f -> lerp(rose, violet, position * 2f)
                                    else -> lerp(violet, aqua, (position - 0.5f) * 2f)
                                }

                                // Soft glow pass, followed by the crisp spectrum bar.
                                drawRoundRect(
                                    color = barColour.copy(alpha = 0.18f),
                                    topLeft = Offset(x - 1.5.dp.toPx(), top - 2.dp.toPx()),
                                    size = Size(barWidth + 3.dp.toPx(), barHeight + 4.dp.toPx()),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                )
                                drawRoundRect(
                                    color = barColour.copy(alpha = 0.88f),
                                    topLeft = Offset(x, top),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        modifier = Modifier
                            .size(82.dp)
                            .graphicsLayer {
                                scaleX = emblemPulse
                                scaleY = emblemPulse
                            },
                        shape = CircleShape,
                        color = lerp(Color(0xFF4E2D3D), Color(0xFF24474B), iconColourPhase),
                        shadowElevation = 16.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(38.dp)
                                    .graphicsLayer {
                                        rotationZ = (iconColourPhase - 0.5f) * 8f
                                    },
                                tint = lerp(Color(0xFFFFC0D3), Color(0xFF9AFFF0), iconColourPhase),
                            )
                        }
                    }
                }

                Text(
                    "YOUR MUSIC. YOUR SPACE.",
                    modifier = Modifier.graphicsLayer {
                        translationY = heroFloatY * 0.28f
                        alpha = heroBreath
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.8.sp,
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    if (createAccountMode) "Create your account" else "Welcome back",
                    modifier = Modifier.graphicsLayer {
                        translationY = heroFloatY * 0.22f
                        alpha = heroBreath
                    },
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    "Sign in to make every moment sound like you.",
                    modifier = Modifier.graphicsLayer {
                        translationY = heroFloatY * 0.18f
                        alpha = heroBreath
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(20.dp))

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color(0xFF78E5DB).copy(alpha = 0.58f),
                                    Color(0xFF9CAEFF).copy(alpha = 0.52f),
                                    Color(0xFFD5A8D2).copy(alpha = 0.38f),
                                    Color(0xFF78E5DB).copy(alpha = 0.30f),
                                ),
                            ),
                            shape = RoundedCornerShape(28.dp),
                        ),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        // Translucent midnight glass lets the new ambient background
                        // softly show through without changing the card's geometry.
                        containerColor = Color(0xFF171C2B).copy(alpha = 0.84f),
                    ),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            if (createAccountMode) "Join SYMPHONY" else "Sign in to SYMPHONY",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFF4F6FF),
                        )
                        Text(
                            "One account for your listening profile and membership.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFC2CCDF),
                        )

                        if (accountState == SymphonyAccountState.NotConfigured) {
                            Text(
                                "Firebase project setup is still required before account sign-in can connect.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.tertiary,
                            )
                        }

                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                accountViewModel.dismissFeedback()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Email address") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                            ),
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                accountViewModel.dismissFeedback()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Password") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                    )
                                }
                            },
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = if (createAccountMode) ImeAction.Next else ImeAction.Done,
                            ),
                        )
                        if (createAccountMode) {
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = {
                                    confirmPassword = it
                                    accountViewModel.dismissFeedback()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Confirm password") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done,
                                ),
                            )
                        }

                        Button(
                            onClick = {
                                val normalizedEmail = email.trim()
                                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
                                    accountViewModel.showError("Enter a valid email address.")
                                } else if (password.length < 6) {
                                    accountViewModel.showError("Your password must be at least 6 characters.")
                                } else if (createAccountMode && password != confirmPassword) {
                                    accountViewModel.showError("The passwords do not match.")
                                } else if (createAccountMode) {
                                    accountViewModel.createEmailAccount(normalizedEmail, password)
                                } else {
                                    accountViewModel.signInWithEmail(normalizedEmail, password)
                                }
                            },
                            enabled = !busy,
                            shape = ExpressivePillShape,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) {
                            if (authBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = colors.onPrimary,
                                    strokeWidth = 2.dp,
                                )
                                Text("  Please wait")
                            } else {
                                Text(if (createAccountMode) "Create account" else "Sign in")
                            }
                        }
                        if (!createAccountMode) {
                            TextButton(
                                onClick = {
                                    val normalizedEmail = email.trim()
                                    if (!android.util.Patterns.EMAIL_ADDRESS.matcher(normalizedEmail).matches()) {
                                        accountViewModel.showError("Enter your email address first.")
                                    } else {
                                        accountViewModel.sendPasswordReset(normalizedEmail)
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier.align(Alignment.End),
                            ) {
                                Text("Forgot password?", color = Color(0xFF85E4DE))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            androidx.compose.material3.HorizontalDivider(modifier = Modifier.weight(1f))
                            Text("OR CONTINUE WITH", style = MaterialTheme.typography.labelSmall, color = Color(0xFFAEBBD0))
                            androidx.compose.material3.HorizontalDivider(modifier = Modifier.weight(1f))
                        }

                        OutlinedButton(
                            onClick = {
                                val hostActivity = activity
                                if (hostActivity == null) {
                                    accountViewModel.showError("Google sign-in could not open from this screen.")
                                } else {
                                    accountViewModel.signInWithGoogle(hostActivity)
                                }
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) {
                            BrandMark(label = "G", tint = colors.onSurface)
                            Text("Continue with Google", modifier = Modifier.padding(start = 10.dp))
                        }
                        OutlinedButton(
                            onClick = {
                                val resultOwner = activity as? ActivityResultRegistryOwner
                                val facebookAppId = context.getString(R.string.facebook_app_id)
                                val facebookClientToken = context.getString(R.string.facebook_client_token)
                                if (facebookAppId.isBlank() || facebookAppId == "0" ||
                                    facebookClientToken.isBlank() || facebookClientToken == "0"
                                ) {
                                    accountViewModel.showError("Add the SYMPHONY Facebook App ID and Client Token, then enable Facebook Login in Firebase before using this option.")
                                } else if (resultOwner == null) {
                                    accountViewModel.showError("Facebook sign-in could not open from this screen.")
                                } else {
                                    runCatching {
                                        if (!FacebookSdk.isInitialized()) {
                                            FacebookSdk.setApplicationId(facebookAppId)
                                            FacebookSdk.setClientToken(facebookClientToken)
                                            @Suppress("DEPRECATION")
                                            FacebookSdk.sdkInitialize(context.applicationContext)
                                        }
                                        // Create all Facebook SDK objects only after explicit init.
                                        // The launch screen must not touch Facebook SDK at composition time.
                                        val facebookCallbackManager = CallbackManager.Factory.create()
                                        val loginManager = LoginManager.getInstance()
                                        loginManager.registerCallback(
                                            facebookCallbackManager,
                                            object : FacebookCallback<LoginResult> {
                                                override fun onSuccess(result: LoginResult) {
                                                    accountViewModel.signInWithFacebook(result.accessToken.token)
                                                }

                                                override fun onCancel() = Unit

                                                override fun onError(error: FacebookException) {
                                                    accountViewModel.showError(
                                                        error.localizedMessage ?: "Facebook sign-in failed.",
                                                    )
                                                }
                                            },
                                        )
                                        loginManager.logInWithReadPermissions(
                                            resultOwner,
                                            facebookCallbackManager,
                                            listOf("email", "public_profile"),
                                        )
                                    }.onFailure {
                                        accountViewModel.showError(it.localizedMessage ?: "Facebook sign-in could not start.")
                                    }
                                }
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) {
                            BrandMark(label = "f", tint = colors.primary)
                            Text("Continue with Facebook", modifier = Modifier.padding(start = 10.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (createAccountMode) "Already have an account? " else "New to SYMPHONY? ",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                            TextButton(
                                enabled = !busy,
                                onClick = {
                                    createAccountMode = !createAccountMode
                                    password = ""
                                    confirmPassword = ""
                                    accountViewModel.dismissFeedback()
                                },
                            ) {
                                Text(
                                    if (createAccountMode) "Sign in" else "Create account",
                                    color = Color(0xFFAFC4FF),
                                )
                            }
                        }

                        authFeedback?.let { feedback ->
                            Text(
                                feedback.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (feedback.isError) colors.error else colors.primary,
                            )
                        }

                        if (isBusy) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("  Restoring your library…", style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        val visibleError = errorMessage ?: restoreReadError
                        if (visibleError != null) {
                            Text(visibleError, style = MaterialTheme.typography.bodySmall, color = colors.error)
                            if (onDismissError != null) {
                                TextButton(onClick = {
                                    restoreReadError = null
                                    onDismissError()
                                }) { Text(stringResource(R.string.gen_dismiss)) }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // These existing guest / backup / offline actions remain unchanged.
                OutlinedButton(
                    onClick = onContinueAsGuest,
                    enabled = !busy,
                    shape = ExpressivePillShape,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(Icons.Filled.PersonOutline, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.login_guest))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.login_guest_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                if (onRestoreBackupAndSignIn != null) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        enabled = !busy,
                        shape = ExpressivePillShape,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                        Text("Restore backup")
                    }
                }

                if (onOpenDownloads != null) {
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = onOpenDownloads, enabled = !busy) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                        Text("Open Offline Downloads")
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    "Your listening space, across every mood.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun BrandMark(label: String, tint: androidx.compose.ui.graphics.Color) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.size(26.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, color = tint, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
