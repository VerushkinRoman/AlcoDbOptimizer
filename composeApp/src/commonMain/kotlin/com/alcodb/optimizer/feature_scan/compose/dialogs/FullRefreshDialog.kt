package com.alcodb.optimizer.feature_scan.compose.dialogs

import alcodboptimizer.composeapp.generated.resources.Res
import alcodboptimizer.composeapp.generated.resources.cancel
import alcodboptimizer.composeapp.generated.resources.full_refresh_confirm
import alcodboptimizer.composeapp.generated.resources.full_refresh_message
import alcodboptimizer.composeapp.generated.resources.full_refresh_title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.alcodb.optimizer.feature_scan.presentation.models.ScanScreenEvent
import com.alcodb.optimizer.feature_scan.presentation.models.ScanScreenState
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun FullRefreshDialog(
    state: ScanScreenState,
    onEvent: (ScanScreenEvent) -> Unit,
) {
    if (!state.isFullRefreshConfirmVisible) return

    AlertDialog(
        onDismissRequest = { onEvent(ScanScreenEvent.OnFullRefreshDismiss) },
        title = { Text(stringResource(Res.string.full_refresh_title)) },
        text = { Text(stringResource(Res.string.full_refresh_message)) },
        confirmButton = {
            Button(onClick = { onEvent(ScanScreenEvent.OnFullRefreshConfirm) }) {
                Text(stringResource(Res.string.full_refresh_confirm))
            }
        },
        dismissButton = {
            OutlinedButton(onClick = { onEvent(ScanScreenEvent.OnFullRefreshDismiss) }) {
                Text(stringResource(Res.string.cancel))
            }
        },
    )
}
