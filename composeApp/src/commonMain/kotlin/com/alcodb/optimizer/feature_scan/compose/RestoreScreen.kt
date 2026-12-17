package com.alcodb.optimizer.feature_scan.compose

import alcodboptimizer.composeapp.generated.resources.Res
import alcodboptimizer.composeapp.generated.resources.auth_check
import alcodboptimizer.composeapp.generated.resources.card_remote_title
import alcodboptimizer.composeapp.generated.resources.card_search_title
import alcodboptimizer.composeapp.generated.resources.lost_search
import alcodboptimizer.composeapp.generated.resources.remote_copy
import alcodboptimizer.composeapp.generated.resources.restore
import alcodboptimizer.composeapp.generated.resources.restore_title
import alcodboptimizer.composeapp.generated.resources.uid_lookup_button
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alcodb.optimizer.common.compose.base_components.AppCard
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import com.alcodb.optimizer.common.compose.base_components.AppButton
import com.alcodb.optimizer.common.compose.base_components.ButtonTone
import com.alcodb.optimizer.common.compose.components.AppSectionTitle
import com.alcodb.optimizer.common.compose.theme.spacing
import com.alcodb.optimizer.common.compose.utils.rememberViewModel
import com.alcodb.optimizer.feature_scan.compose.components.DeletionProgressCard
import com.alcodb.optimizer.feature_scan.compose.dialogs.DeleteAllConfirmDialog
import com.alcodb.optimizer.feature_scan.compose.dialogs.DeleteFailedDialog
import com.alcodb.optimizer.feature_scan.compose.dialogs.LostSearchDialog
import com.alcodb.optimizer.feature_scan.compose.dialogs.RemoteCopyDialog
import com.alcodb.optimizer.feature_scan.compose.dialogs.RestoreDialog
import com.alcodb.optimizer.feature_scan.compose.dialogs.UidLookupDialog
import com.alcodb.optimizer.feature_scan.presentation.RestoreViewModel
import com.alcodb.optimizer.feature_scan.presentation.ScanViewModel
import com.alcodb.optimizer.feature_scan.presentation.models.RestoreEvent
import com.alcodb.optimizer.feature_scan.presentation.models.ScanScreenEvent
import org.jetbrains.compose.resources.stringResource

@Composable
fun RestoreScreen(
    scanViewModel: ScanViewModel,
    modifier: Modifier = Modifier,
) {
    val scanState by scanViewModel.viewStates().collectAsStateWithLifecycle()
    val restoreViewModel: RestoreViewModel by rememberViewModel()
    val restoreState by restoreViewModel.viewStates().collectAsStateWithLifecycle()

    val onScanEvent = scanViewModel::obtainEvent
    val onRestoreEvent = restoreViewModel::obtainEvent

    LostSearchDialog(state = scanState, onEvent = onScanEvent)
    UidLookupDialog(state = scanState, onEvent = onScanEvent)
    RemoteCopyDialog(state = scanState, onEvent = onScanEvent)
    DeleteAllConfirmDialog(state = scanState, onEvent = onScanEvent)
    DeleteFailedDialog(state = scanState, onEvent = onScanEvent)
    RestoreDialog(state = restoreState, onEvent = onRestoreEvent)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(MaterialTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.sm),
    ) {
        DeletionProgressCard(state = scanState, onEvent = onScanEvent)

        AppCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(MaterialTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AppSectionTitle(text = stringResource(Res.string.restore_title))
                AppButton(
                    text = stringResource(Res.string.restore),
                    onClick = { onRestoreEvent(RestoreEvent.OnRestoreClick) },
                    tone = ButtonTone.Action,
                    icon = Icons.Default.Restore,
                )
            }
        }

        AppCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(MaterialTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AppSectionTitle(text = stringResource(Res.string.card_search_title))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs),
                ) {
                    AppButton(
                        text = stringResource(Res.string.lost_search),
                        onClick = { onScanEvent(ScanScreenEvent.OnLostSearchClick) },
                        tone = ButtonTone.Action,
                        icon = Icons.Default.Search,
                    )
                    AppButton(
                        text = stringResource(Res.string.uid_lookup_button),
                        onClick = { onScanEvent(ScanScreenEvent.OnUidLookupClick) },
                        tone = ButtonTone.Action,
                        icon = Icons.Default.PersonSearch,
                    )
                }
            }
        }

        AppCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(MaterialTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AppSectionTitle(text = stringResource(Res.string.card_remote_title))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs),
                ) {
                    AppButton(
                        text = stringResource(Res.string.auth_check),
                        onClick = { onScanEvent(ScanScreenEvent.OnAuthCheckClick) },
                        enabled = !scanState.isScanning,
                        tone = ButtonTone.Action,
                        icon = Icons.Default.VerifiedUser,
                    )
                    AppButton(
                        text = stringResource(Res.string.remote_copy),
                        onClick = { onScanEvent(ScanScreenEvent.OnRemoteCopyClick) },
                        enabled = !scanState.isScanning,
                        tone = ButtonTone.Action,
                        icon = Icons.Default.ContentCopy,
                    )
                }
            }
        }
    }
}
