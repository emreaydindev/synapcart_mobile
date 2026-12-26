package com.neilb.synapcart.ui.screens.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neilb.synapcart.R
import com.neilb.synapcart.data.model.AnswerReportRequest
import com.neilb.synapcart.data.remote.toUiText
import com.neilb.synapcart.domain.repository.SynapCartRepository
import com.neilb.synapcart.ui.components.SynapTextField
import com.neilb.synapcart.ui.theme.Dimens
import com.neilb.synapcart.util.SnackbarController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ReportAnswerViewModel @Inject constructor(
    private val repository: SynapCartRepository,
    private val snackbarController: SnackbarController
) : ViewModel() {
    fun send(source: String, reason: String, comment: String, answer: String) {
        viewModelScope.launch {
            repository.reportAnswer(source, reason, comment, answer).fold(
                onSuccess = { snackbarController.showSnackbar(R.string.report_sent) },
                onFailure = { e -> snackbarController.showSnackbar(e.toUiText(R.string.error_report)) }
            )
        }
    }
}

private val REASONS = listOf(
    AnswerReportRequest.REASON_OFFENSIVE to R.string.report_reason_offensive,
    AnswerReportRequest.REASON_WRONG to R.string.report_reason_wrong,
    AnswerReportRequest.REASON_UNSAFE to R.string.report_reason_unsafe,
    AnswerReportRequest.REASON_OTHER to R.string.report_reason_other
)

/** The "Report this answer" button under every AI answer, with its dialog (Google Play requires in-app reporting). */
@Composable
fun ReportAnswerButton(
    answer: String,
    source: String,
    modifier: Modifier = Modifier,
    viewModel: ReportAnswerViewModel = hiltViewModel()
) {
    var isOpen by rememberSaveable { mutableStateOf(false) }

    TextButton(
        onClick = { isOpen = true },
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
    ) {
        Icon(Icons.Outlined.Flag, contentDescription = null, modifier = Modifier.size(Dimens.IconS))
        Spacer(Modifier.width(Dimens.SpaceXs))
        Text(stringResource(R.string.report_action), style = MaterialTheme.typography.labelMedium)
    }

    if (isOpen) {
        ReportDialog(
            onSend = { reason, comment ->
                isOpen = false
                viewModel.send(source, reason, comment, answer)
            },
            onDismiss = { isOpen = false }
        )
    }
}

@Composable
private fun ReportDialog(onSend: (reason: String, comment: String) -> Unit, onDismiss: () -> Unit) {
    var reason by rememberSaveable { mutableStateOf<String?>(null) }
    var comment by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.report_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                Text(
                    stringResource(R.string.report_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(Modifier.selectableGroup()) {
                    REASONS.forEach { (value, label) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = Dimens.TouchTarget)
                                .selectable(selected = reason == value, role = Role.RadioButton, onClick = { reason = value }),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = reason == value, onClick = null)
                            Spacer(Modifier.width(Dimens.SpaceM))
                            Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                SynapTextField(
                    value = comment,
                    onValueChange = { if (it.length <= AnswerReportRequest.MAX_COMMENT) comment = it },
                    label = stringResource(R.string.report_comment_label),
                    imeAction = ImeAction.Done,
                    singleLine = false
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { reason?.let { onSend(it, comment) } }, enabled = reason != null) {
                Text(stringResource(R.string.report_submit))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraLarge
    )
}
