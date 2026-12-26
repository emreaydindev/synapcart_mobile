package com.neilb.synapcart.ui.screens.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.neilb.synapcart.BuildConfig
import com.neilb.synapcart.R
import com.neilb.synapcart.data.remote.toUiText
import com.neilb.synapcart.domain.repository.UserRepository
import com.neilb.synapcart.ui.components.PrimaryButton
import com.neilb.synapcart.ui.components.SettingsCard
import com.neilb.synapcart.ui.theme.Dimens
import com.neilb.synapcart.util.UiText
import com.neilb.synapcart.util.asString
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AiConsentViewModel @Inject constructor(private val userRepository: UserRepository) : ViewModel() {

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _error = MutableStateFlow<UiText?>(null)
    val error: StateFlow<UiText?> = _error.asStateFlow()

    fun accept(onGranted: () -> Unit) {
        if (_isSaving.value) return
        _isSaving.value = true
        _error.value = null
        viewModelScope.launch {
            userRepository.setAiConsent(true).fold(
                onSuccess = { onGranted() },
                onFailure = { e -> _error.value = e.toUiText(R.string.error_ai_consent) }
            )
            _isSaving.value = false
        }
    }
}

/**
 * Asks before any chat data goes to Google Gemini and SerpApi. Shown before the first message or
 * comparison, and from Profile. Keep the text in step with the web privacy policy.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiConsentSheet(
    onGranted: () -> Unit,
    onDismiss: () -> Unit,
    viewModel: AiConsentViewModel = hiltViewModel()
) {
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val privacyUrl = BuildConfig.WEB_URL + stringResource(R.string.web_path_privacy)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.ScreenPadding)
                .padding(bottom = Dimens.SpaceL),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL)
        ) {
            Text(
                stringResource(R.string.ai_consent_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() }
            )
            Text(stringResource(R.string.ai_consent_intro), style = MaterialTheme.typography.bodyLarge)
            Recipient(Icons.Outlined.AutoAwesome, stringResource(R.string.ai_consent_gemini_title), stringResource(R.string.ai_consent_gemini_body))
            Recipient(Icons.Outlined.Search, stringResource(R.string.ai_consent_serp_title), stringResource(R.string.ai_consent_serp_body))
            Text(
                stringResource(R.string.ai_consent_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            error?.let {
                Text(
                    it.asString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PrimaryButton(
                    text = stringResource(R.string.ai_consent_accept),
                    isLoading = isSaving,
                    onClick = { viewModel.accept(onGranted) }
                )
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.ai_consent_decline))
                }
                TextButton(onClick = { uriHandler.openUri(privacyUrl) }) {
                    Text(stringResource(R.string.legal_privacy))
                }
            }
        }
    }
}

@Composable
private fun Recipient(icon: ImageVector, title: String, body: String) {
    SettingsCard {
        Row(Modifier.padding(horizontal = Dimens.SpaceL, vertical = Dimens.SpaceM)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(Dimens.SpaceM))
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
