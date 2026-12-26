package com.neilb.synapcart.ui.screens.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.neilb.synapcart.R
import com.neilb.synapcart.data.remote.toUiText
import com.neilb.synapcart.domain.repository.UserRepository
import com.neilb.synapcart.ui.components.PrimaryButton
import com.neilb.synapcart.ui.components.SecondaryButton
import com.neilb.synapcart.ui.theme.Dimens
import com.neilb.synapcart.util.UiText
import com.neilb.synapcart.util.asString
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VerifyEmailState(
    val email: String? = null,
    val isChecking: Boolean = false,
    val isSending: Boolean = false,
    val message: UiText? = null,
    val isError: Boolean = false,
    val isVerified: Boolean = false
)

@HiltViewModel
class VerifyEmailViewModel @Inject constructor(private val userRepository: UserRepository) : ViewModel() {

    private val _state = MutableStateFlow(VerifyEmailState())
    val state: StateFlow<VerifyEmailState> = _state.asStateFlow()

    /** Asks the server. [silent]: on returning to the app, where "not yet" isn't an error. */
    fun check(silent: Boolean) {
        if (_state.value.isChecking) return
        _state.update { it.copy(isChecking = true, message = if (silent) it.message else null) }
        viewModelScope.launch {
            userRepository.getUserProfile().fold(
                onSuccess = { profile ->
                    val verified = profile.needsEmailVerification != true
                    _state.update {
                        it.copy(
                            email = profile.email,
                            isVerified = verified,
                            isError = !verified && !silent || it.isError && silent,
                            message = if (!verified && !silent) UiText.Res(R.string.verify_email_not_yet) else it.message
                        )
                    }
                },
                onFailure = { e ->
                    if (!silent) _state.update { it.copy(message = e.toUiText(R.string.error_generic), isError = true) }
                }
            )
            _state.update { it.copy(isChecking = false) }
        }
    }

    fun resend() {
        if (_state.value.isSending) return
        _state.update { it.copy(isSending = true, message = null) }
        viewModelScope.launch {
            val result = userRepository.resendVerificationEmail()
            _state.update {
                it.copy(
                    isSending = false,
                    isError = result.isFailure,
                    message = result.exceptionOrNull()?.toUiText(R.string.error_generic) ?: UiText.Res(R.string.verify_email_sent)
                )
            }
        }
    }

    fun reset() {
        _state.value = VerifyEmailState()
    }
}

/** Shown before the first message of an account whose email isn't verified yet (403 `email_unverified`). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerifyEmailSheet(
    onVerified: () -> Unit,
    onDismiss: () -> Unit,
    viewModel: VerifyEmailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Also runs when the user comes back from the email.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.check(silent = true) }
    LaunchedEffect(state.isVerified) {
        if (state.isVerified) {
            viewModel.reset()
            onVerified()
        }
    }

    ModalBottomSheet(
        onDismissRequest = { viewModel.reset(); onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.ScreenPadding)
                .padding(bottom = Dimens.SpaceL),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL)
        ) {
            Icon(Icons.Outlined.MarkEmailUnread, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
                stringResource(R.string.verify_email_title),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                state.email?.let { stringResource(R.string.verify_email_body, it) } ?: stringResource(R.string.verify_email_body_short),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
            state.message?.let {
                Text(
                    it.asString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                PrimaryButton(
                    text = stringResource(R.string.verify_email_done),
                    isLoading = state.isChecking,
                    onClick = { viewModel.check(silent = false) }
                )
                SecondaryButton(
                    text = stringResource(R.string.verify_email_resend),
                    enabled = !state.isSending,
                    onClick = viewModel::resend,
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { viewModel.reset(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.ai_consent_decline))
                }
            }
        }
    }
}
