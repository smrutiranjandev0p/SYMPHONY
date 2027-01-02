package com.symphony.app.ui.auth

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.symphony.app.data.auth.SymphonyAccountRepository
import com.symphony.app.data.auth.SymphonyAccountState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AccountAuthFeedback(
    val message: String,
    val isError: Boolean,
)

@HiltViewModel
class AccountAuthViewModel @Inject constructor(
    private val repository: SymphonyAccountRepository,
) : ViewModel() {
    val accountState: StateFlow<SymphonyAccountState> = repository.state

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedback = MutableStateFlow<AccountAuthFeedback?>(null)
    val feedback: StateFlow<AccountAuthFeedback?> = _feedback.asStateFlow()

    private val _accountDeleted = MutableStateFlow(false)
    val accountDeleted: StateFlow<Boolean> = _accountDeleted.asStateFlow()

    fun signInWithEmail(email: String, password: String) = runAccountAction {
        repository.signInWithEmail(email, password)
    }

    fun createEmailAccount(email: String, password: String) = runAccountAction {
        repository.createEmailAccount(email, password)
    }

    fun sendPasswordReset(email: String) = runAccountAction {
        repository.sendPasswordReset(email)
    }

    fun signInWithGoogle(activity: Activity) = runAccountAction {
        repository.signInWithGoogle(activity)
    }

    fun signInWithFacebook(accessToken: String) = runAccountAction {
        repository.signInWithFacebook(accessToken)
    }

    fun updateDisplayName(displayName: String) = runAccountAction {
        repository.updateDisplayName(displayName)
    }

    fun signOut() {
        repository.signOut()
        _feedback.value = AccountAuthFeedback("Signed out of your SYMPHONY account.", isError = false)
    }

    fun deleteAccount() {
        _accountDeleted.value = false
        runAccountAction({ repository.deleteAccount() }) {
            _accountDeleted.value = true
        }
    }

    fun resetAccountDeleted() {
        _accountDeleted.value = false
    }

    fun showError(message: String) {
        _feedback.value = AccountAuthFeedback(message, isError = true)
    }

    fun dismissFeedback() {
        _feedback.value = null
    }

    private fun runAccountAction(action: suspend () -> Result<String>) =
        runAccountAction(action, onSuccess = {})

    private fun runAccountAction(
        action: suspend () -> Result<String>,
        onSuccess: () -> Unit,
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _feedback.value = null
            try {
                action().fold(
                    onSuccess = {
                        _feedback.value = AccountAuthFeedback(it, isError = false)
                        onSuccess()
                    },
                    onFailure = {
                        _feedback.value = AccountAuthFeedback(
                            it.message ?: "Authentication failed. Please try again.",
                            isError = true,
                        )
                    },
                )
            } finally {
                _isBusy.value = false
            }
        }
    }
}
