package com.alcodb.optimizer.feature_scan.compose.components

import alcodboptimizer.composeapp.generated.resources.Res
import alcodboptimizer.composeapp.generated.resources.card_deletion_title
import alcodboptimizer.composeapp.generated.resources.delete_all
import alcodboptimizer.composeapp.generated.resources.deleting
import alcodboptimizer.composeapp.generated.resources.deleting_progress
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.alcodb.optimizer.common.compose.base_components.AppButton
import com.alcodb.optimizer.common.compose.base_components.AppCard
import com.alcodb.optimizer.common.compose.base_components.ButtonTone
import com.alcodb.optimizer.common.compose.base_components.AppCircularProgressIndicator
import com.alcodb.optimizer.common.compose.base_components.AppLinearProgressIndicator
import com.alcodb.optimizer.common.compose.components.AppSectionTitle
import com.alcodb.optimizer.common.compose.theme.spacing
import com.alcodb.optimizer.feature_scan.presentation.models.ScanScreenEvent
import com.alcodb.optimizer.feature_scan.presentation.models.ScanScreenState
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DeletionProgressCard(
    state: ScanScreenState,
    onEvent: (ScanScreenEvent) -> Unit,
) {
    val spacing = MaterialTheme.spacing
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
        ) {
            AppSectionTitle(text = stringResource(Res.string.card_deletion_title))
            Spacer(modifier = Modifier.height(spacing.sm))
            if (state.isDeleting) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppCircularProgressIndicator(color = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(spacing.sm))
                    Text(
                        text = stringResource(Res.string.deleting),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(spacing.sm))
            }
            AppLinearProgressIndicator(
                progress = if (state.deletionTotal > 0) {
                    state.deletedCount.toFloat() / state.deletionTotal
                } else {
                    0f
                },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(modifier = Modifier.height(spacing.xs))
            Text(
                text = stringResource(Res.string.deleting_progress, state.deletedCount, state.deletionTotal),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(spacing.sm))
            AppButton(
                text = stringResource(Res.string.delete_all),
                onClick = { onEvent(ScanScreenEvent.OnDeleteAllClick) },
                enabled = state.inactiveUsers.isNotEmpty() && !state.isScanning,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                tone = ButtonTone.Action,
                icon = Icons.Default.DeleteForever,
            )
        }
    }
}
