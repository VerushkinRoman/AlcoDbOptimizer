package com.alcodb.optimizer.feature_scan.compose.dialogs

import alcodboptimizer.composeapp.generated.resources.Res
import alcodboptimizer.composeapp.generated.resources.cache_reset_confirm
import alcodboptimizer.composeapp.generated.resources.cache_reset_message
import alcodboptimizer.composeapp.generated.resources.cache_reset_title
import alcodboptimizer.composeapp.generated.resources.cancel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.alcodb.optimizer.feature_scan.presentation.models.ScanScreenEvent
import com.alcodb.optimizer.feature_scan.presentation.models.ScanScreenState
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CacheResetDialog(
    state: ScanScreenState,
    onEvent: (ScanScreenEvent) -> Unit,
) {
    if (!state.isCacheResetDialogVisible) return

    AlertDialog(
        onDismissRequest = { onEvent(ScanScreenEvent.OnCacheResetDismiss) },
        title = { Text(stringResource(Res.string.cache_reset_title)) },
        text = { Text(stringResource(Res.string.cache_reset_message)) },
        confirmButton = {
            Button(
                onClick = { onEvent(ScanScreenEvent.OnCacheResetConfirm) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text(stringResource(Res.string.cache_reset_confirm))
            }
        },
        dismissButton = {
            OutlinedButton(onClick = { onEvent(ScanScreenEvent.OnCacheResetDismiss) }) {
                Text(stringResource(Res.string.cancel))
            }
        },
    )
}
