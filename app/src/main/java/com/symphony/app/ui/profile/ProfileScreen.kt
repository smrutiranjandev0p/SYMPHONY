package com.symphony.app.ui.profile

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.symphony.app.data.auth.SymphonyAccountState
import com.symphony.app.data.local.SettingsPreferences
import com.symphony.app.data.local.SymphonyAccountProfile
import com.symphony.app.ui.auth.AccountAuthViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ProfileViewModel @Inject constructor(
    settingsPreferences: SettingsPreferences,
) : ViewModel() {
    private val preferences = settingsPreferences
    val profile: StateFlow<SymphonyAccountProfile> = preferences.accountProfile.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SymphonyAccountProfile(),
    )

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _saved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = _saved.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun save(displayName: String, email: String, avatarUri: String) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            _saved.value = false
            _error.value = null
            runCatching {
                preferences.saveAccountProfile(
                    SymphonyAccountProfile(
                        displayName = displayName,
                        email = email,
                        avatarUri = avatarUri,
                    ),
                )
            }.onSuccess {
                _saved.value = true
            }.onFailure {
                _error.value = it.message ?: "Could not save this profile"
            }
            _isSaving.value = false
        }
    }

    fun clearSaveFeedback() {
        _saved.value = false
        _error.value = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
    accountViewModel: AccountAuthViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val accountState by accountViewModel.accountState.collectAsStateWithLifecycle()
    val accountBusy by accountViewModel.isBusy.collectAsStateWithLifecycle()
    val accountFeedback by accountViewModel.feedback.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val saved by viewModel.saved.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val membershipUiProvider = remember { MembershipUiProviderFactory.create() }

    var displayName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var avatarUri by rememberSaveable { mutableStateOf("") }
    var hasEdited by rememberSaveable { mutableStateOf(false) }
    var showDeleteAccountConfirmation by rememberSaveable { mutableStateOf(false) }
    var acknowledgePlaySubscription by rememberSaveable { mutableStateOf(false) }
    val accountDeleted by accountViewModel.accountDeleted.collectAsStateWithLifecycle()
    val accountDeletionAvailable = com.symphony.app.BuildConfig.SYMPHONY_ACCOUNT_API_URL
        .trim().startsWith("https://", ignoreCase = true)

    LaunchedEffect(accountDeleted) {
        if (accountDeleted) {
            accountViewModel.resetAccountDeleted()
            onSignedOut()
        }
    }

    LaunchedEffect(profile) {
        if (!hasEdited) {
            displayName = profile.displayName
            email = profile.email
            avatarUri = profile.avatarUri
        }
    }

    LaunchedEffect(accountState) {
        val identity = accountState as? SymphonyAccountState.SignedIn
        if (identity != null && !hasEdited) {
            if (displayName.isBlank()) displayName = identity.displayName.orEmpty()
            if (email.isBlank()) email = identity.email.orEmpty()
            if (avatarUri.isBlank()) avatarUri = identity.photoUrl.orEmpty()
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            avatarUri = uri.toString()
            hasEdited = true
            viewModel.clearSaveFeedback()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Your profile", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatarUri.isNotBlank()) {
                        AsyncImage(
                            model = avatarUri,
                            contentDescription = "Profile photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                        )
                    } else {
                        Text(
                            text = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "S",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                TextButton(
                    onClick = { avatarPicker.launch(arrayOf("image/*")) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("  Change photo")
                }
                Text(
                    "Make SYMPHONY feel like yours.",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Your profile details are stored on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Personal details",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = {
                        displayName = it
                        hasEdited = true
                        viewModel.clearSaveFeedback()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Display name") },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        hasEdited = true
                        viewModel.clearSaveFeedback()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Profile email (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done,
                    ),
                )
                Text(
                    "This is a profile contact field. Your verified sign-in email is managed by your account provider.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = {
                        viewModel.save(displayName, email, avatarUri)
                        if (accountState is SymphonyAccountState.SignedIn && displayName.isNotBlank()) {
                            accountViewModel.updateDisplayName(displayName)
                        }
                        hasEdited = false
                    },
                    enabled = !isSaving && !accountBusy,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null)
                    }
                    Text(if (isSaving) "Saving…" else "Save profile", modifier = Modifier.padding(start = 8.dp))
                }
                if (saved) {
                    Text(
                        "Profile saved on this device.",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (error != null) {
                    Text(
                        error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(24.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (val account = accountState) {
                        is SymphonyAccountState.SignedIn -> {
                            RowIconTitle(
                                icon = Icons.Filled.CloudDone,
                                title = "SYMPHONY account connected",
                                subtitle = account.email ?: account.displayName ?: "Signed in",
                            )
                            Text(
                                if (account.emailVerified) "Email verified" else "Provider identity connected",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                "Connected methods: " + account.providers.joinToString().ifBlank { "Account" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            androidx.compose.material3.OutlinedButton(
                                onClick = {
                                    accountViewModel.signOut()
                                    onSignedOut()
                                },
                                enabled = !accountBusy,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Icon(Icons.Filled.Logout, contentDescription = null)
                                Text("  Sign out")
                            }

                            androidx.compose.material3.OutlinedButton(
                                onClick = {
                                    acknowledgePlaySubscription = false
                                    showDeleteAccountConfirmation = true
                                },
                                enabled = !accountBusy && accountDeletionAvailable,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                            ) {
                                Text("Delete account")
                            }
                            if (!accountDeletionAvailable) {
                                Text(
                                    "Account deletion is unavailable until the secure SYMPHONY account service is configured. This release must not be published while the service is unavailable.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        SymphonyAccountState.SignedOut -> {
                            RowIconTitle(
                                icon = Icons.Filled.CloudOff,
                                title = "No SYMPHONY account connected",
                                subtitle = "This device is currently signed out",
                            )
                            Text(
                                "Your local profile details remain on this device. Sign in from the welcome screen to connect them with your account.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        SymphonyAccountState.NotConfigured -> {
                            RowIconTitle(
                                icon = Icons.Filled.CloudOff,
                                title = "Account service setup pending",
                                subtitle = "Firebase project configuration is missing",
                            )
                            Text(
                                "The app is ready for Firebase Authentication, but cloud sign-in will activate after the SYMPHONY Firebase project is connected.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    accountFeedback?.let {
                        Text(
                            it.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (it.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (com.symphony.app.BuildConfig.PLAY_STORE_DISTRIBUTION) {
                membershipUiProvider?.Content(
                    accountUid = (accountState as? SymphonyAccountState.SignedIn)?.uid,
                ) ?: Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RowIconTitle(
                            icon = Icons.Filled.Star,
                            title = "Membership & billing",
                            subtitle = "SYMPHONY Plus",
                        )
                        Text(
                            "The Play Store membership component could not be loaded. No purchase has been started.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    if (showDeleteAccountConfirmation) {
        AlertDialog(
            onDismissRequest = {
                if (!accountBusy) {
                    showDeleteAccountConfirmation = false
                    acknowledgePlaySubscription = false
                }
            },
            title = { Text("Delete your SYMPHONY account?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "This permanently deletes your Firebase account, server-side SYMPHONY membership records and device-local SYMPHONY profile details. You will be signed out.",
                    )
                    Text(
                        "This action requires a recent sign-in. If the request is rejected, sign out, sign in again and retry.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Deleting your SYMPHONY account does not cancel a Google Play subscription. Cancel it separately in Google Play to stop future charges.",
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://play.google.com/store/account/subscriptions?package=com.symphony.app"),
                                    ),
                                )
                            }.onFailure {
                                accountViewModel.showError("Could not open Google Play subscription management.")
                            }
                        },
                    ) {
                        Text("Manage Google Play subscriptions")
                    }
                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = acknowledgePlaySubscription,
                            onCheckedChange = { acknowledgePlaySubscription = it },
                        )
                        Text(
                            "I understand that account deletion will not cancel Google Play billing.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = acknowledgePlaySubscription && !accountBusy,
                    onClick = {
                        showDeleteAccountConfirmation = false
                        accountViewModel.deleteAccount()
                    },
                ) {
                    Text("Delete account", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !accountBusy,
                    onClick = {
                        showDeleteAccountConfirmation = false
                        acknowledgePlaySubscription = false
                    },
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun RowIconTitle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
) {
    androidx.compose.foundation.layout.Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.padding(10.dp).size(20.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
