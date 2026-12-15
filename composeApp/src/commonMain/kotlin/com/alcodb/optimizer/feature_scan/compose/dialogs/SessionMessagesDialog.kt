package com.alcodb.optimizer.feature_scan.compose.dialogs

import alcodboptimizer.composeapp.generated.resources.Res
import alcodboptimizer.composeapp.generated.resources.close
import alcodboptimizer.composeapp.generated.resources.session_messages_empty
import alcodboptimizer.composeapp.generated.resources.session_messages_title
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.alcodb.optimizer.feature_scan.presentation.models.ScanScreenEvent
import com.alcodb.optimizer.feature_scan.presentation.models.ScanScreenState
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SessionMessagesDialog(
    state: ScanScreenState,
    onEvent: (ScanScreenEvent) -> Unit,
) {
    if (!state.isSessionMessagesDialogVisible) return

    AlertDialog(
        onDismissRequest = { onEvent(ScanScreenEvent.OnSessionMessagesDismiss) },
        title = { Text(stringResource(Res.string.session_messages_title)) },
        text = {
            if (state.sessionMessages.isEmpty()) {
                Text(stringResource(Res.string.session_messages_empty))
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 400.dp),
                ) {
                    items(state.sessionMessages) { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(onClick = { onEvent(ScanScreenEvent.OnSessionMessagesDismiss) }) {
                Text(stringResource(Res.string.close))
            }
        },
    )
}
