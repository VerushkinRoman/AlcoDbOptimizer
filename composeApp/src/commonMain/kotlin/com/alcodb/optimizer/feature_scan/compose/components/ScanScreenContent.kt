package com.alcodb.optimizer.feature_scan.compose.components

import alcodboptimizer.composeapp.generated.resources.Res
import alcodboptimizer.composeapp.generated.resources.actualize
import alcodboptimizer.composeapp.generated.resources.card_limit_title
import alcodboptimizer.composeapp.generated.resources.card_progress_title
import alcodboptimizer.composeapp.generated.resources.cache_calendars
import alcodboptimizer.composeapp.generated.resources.cache_documents
import alcodboptimizer.composeapp.generated.resources.cache_last_pass
import alcodboptimizer.composeapp.generated.resources.cache_never
import alcodboptimizer.composeapp.generated.resources.cache_percent
import alcodboptimizer.composeapp.generated.resources.cache_title
import alcodboptimizer.composeapp.generated.resources.cache_users_days
import alcodboptimizer.composeapp.generated.resources.collections_format
import alcodboptimizer.composeapp.generated.resources.continue_scan
import alcodboptimizer.composeapp.generated.resources.filter_registered
import alcodboptimizer.composeapp.generated.resources.full_refresh_title
import alcodboptimizer.composeapp.generated.resources.inactive_users_count
import alcodboptimizer.composeapp.generated.resources.manifest_phase_format
import alcodboptimizer.composeapp.generated.resources.no_inactive_users
import alcodboptimizer.composeapp.generated.resources.pause
import alcodboptimizer.composeapp.generated.resources.paused
import alcodboptimizer.composeapp.generated.resources.press_start_scan
import alcodboptimizer.composeapp.generated.resources.read_limit_label
import alcodboptimizer.composeapp.generated.resources.reads_format
import alcodboptimizer.composeapp.generated.resources.reset_all
import alcodboptimizer.composeapp.generated.resources.reset_counter
import alcodboptimizer.composeapp.generated.resources.resume
import alcodboptimizer.composeapp.generated.resources.retry_failed
import alcodboptimizer.composeapp.generated.resources.scanning
import alcodboptimizer.composeapp.generated.resources.scanning_database
import alcodboptimizer.composeapp.generated.resources.start_over
import alcodboptimizer.composeapp.generated.resources.start_scan
import alcodboptimizer.composeapp.generated.resources.stop
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.alcodb.optimizer.common.compose.base_components.AppButton
import com.alcodb.optimizer.common.compose.base_components.AppCard
import com.alcodb.optimizer.common.compose.base_components.ButtonTone
import com.alcodb.optimizer.common.compose.base_components.AppCircularProgressIndicator
import com.alcodb.optimizer.common.compose.base_components.AppFilterChip
import com.alcodb.optimizer.common.compose.base_components.AppLinearProgressIndicator
import com.alcodb.optimizer.common.compose.base_components.AppTextField
import com.alcodb.optimizer.common.compose.components.AppEmptyStateText
import com.alcodb.optimizer.common.compose.components.AppSectionTitle
import com.alcodb.optimizer.common.compose.theme.spacing
import com.alcodb.optimizer.feature_scan.presentation.models.ScanScreenEvent
import com.alcodb.optimizer.feature_scan.presentation.models.ScanScreenState
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

@Composable
internal fun ScanScreenContent(
    state: ScanScreenState,
    snackbarHostState: SnackbarHostState,
    onEvent: (ScanScreenEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(spacing.lg),
        ) {
            ReadLimitCard(state = state, onEvent = onEvent)
            Spacer(modifier = Modifier.height(spacing.sm))
            ScanProgressCard(state = state)
            CacheProgressCard(state = state, onEvent = onEvent)
            Actions(state = state, onEvent = onEvent)
            Spacer(modifier = Modifier.height(spacing.md))
            Results(state = state, onEvent = onEvent)
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(spacing.sm),
        )
    }
}

@Composable
private fun ReadLimitCard(
    state: ScanScreenState,
    onEvent: (ScanScreenEvent) -> Unit,
) {
    val spacing = MaterialTheme.spacing
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppSectionTitle(text = stringResource(Res.string.card_limit_title))
            Spacer(modifier = Modifier.height(spacing.sm))
            AppTextField(
                value = state.readLimit.toString(),
                onValueChange = { value ->
                    value.filter { it.isDigit() }.toIntOrNull()?.let { limit ->
                        onEvent(ScanScreenEvent.OnReadLimitChanged(limit))
                    }
                },
                label = stringResource(Res.string.read_limit_label),
                modifier = Modifier.width(140.dp),
                fillWidth = false,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                enabled = !state.isScanning,
            )
            Spacer(modifier = Modifier.height(spacing.sm))
            AppButton(
                text = stringResource(Res.string.reset_counter),
                onClick = { onEvent(ScanScreenEvent.OnResetCounter) },
                enabled = !state.isScanning,
                tone = ButtonTone.Action,
                icon = Icons.Default.Refresh,
            )
        }
    }
}

@Composable
private fun ScanProgressCard(state: ScanScreenState) {
    val spacing = MaterialTheme.spacing
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
        ) {
            AppSectionTitle(text = stringResource(Res.string.card_progress_title))
            Spacer(modifier = Modifier.height(spacing.sm))
            if (state.isScanning || state.isPaused) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.isScanning) {
                        AppCircularProgressIndicator()
                        Spacer(modifier = Modifier.width(spacing.sm))
                    }
                    Text(
                        text = when {
                            state.isPaused -> stringResource(Res.string.paused)
                            state.isManifestPhase -> stringResource(
                                Res.string.manifest_phase_format,
                                state.scanObjectsFound,
                            )
                            else -> stringResource(Res.string.scanning)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(modifier = Modifier.height(spacing.sm))
            }
            AppLinearProgressIndicator(
                progress = if (state.collectionsTotal > 0) {
                    state.collectionsProcessed.toFloat() / state.collectionsTotal
                } else {
                    0f
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(spacing.sm))
            Text(
                text = stringResource(
                    Res.string.collections_format,
                    state.collectionsProcessed,
                    state.collectionsTotal,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(Res.string.reads_format, state.readsUsed, state.maxReads),
                style = MaterialTheme.typography.bodySmall,
                color = if (state.readsUsed > state.maxReads * 0.8) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
    Spacer(modifier = Modifier.height(spacing.md))
}

@Composable
private fun CacheProgressCard(
    state: ScanScreenState,
    onEvent: (ScanScreenEvent) -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val lastPassLabel = if (state.cacheLastFullPassAt > 0L) {
        Instant.fromEpochMilliseconds(state.cacheLastFullPassAt)
            .toLocalDateTime(TimeZone.currentSystemDefault())
            .date
            .toString()
    } else {
        stringResource(Res.string.cache_never)
    }
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
        ) {
            AppSectionTitle(text = stringResource(Res.string.cache_title))
            Spacer(modifier = Modifier.height(spacing.sm))
            AppLinearProgressIndicator(
                progress = state.cachePercent / 100f,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(spacing.sm))
            Text(
                text = stringResource(Res.string.cache_percent, state.cachePercent),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    Res.string.cache_calendars,
                    state.cacheCalendarsPercent,
                    state.cacheCalendarsDone,
                    state.cacheCalendarsTotal,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    Res.string.cache_documents,
                    state.cacheDocumentsDone,
                    state.cacheDocumentsTotal,
                    state.cacheDocumentsFailed,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(
                    Res.string.cache_users_days,
                    state.cacheUsersCount,
                    state.cacheDayRecordsCount,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(Res.string.reads_format, state.readsUsed, state.maxReads),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(Res.string.cache_last_pass, lastPassLabel),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.cacheDocumentsFailed > 0) {
                Spacer(modifier = Modifier.height(spacing.sm))
                AppButton(
                    text = stringResource(Res.string.retry_failed),
                    onClick = { onEvent(ScanScreenEvent.OnRetryFailed) },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    tone = ButtonTone.Action,
                    icon = Icons.Default.Refresh,
                )
            }
        }
    }
    Spacer(modifier = Modifier.height(spacing.md))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Actions(
    state: ScanScreenState,
    onEvent: (ScanScreenEvent) -> Unit,
) {
    val spacing = MaterialTheme.spacing

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppSectionTitle(text = stringResource(Res.string.start_scan))
            Spacer(modifier = Modifier.height(spacing.sm))
            ActionRow {
                when {
                    state.isScanning -> {
                        AppButton(
                            onClick = { onEvent(ScanScreenEvent.OnStopScan) },
                            tone = ButtonTone.Action,
                        ) {
                            Icon(imageVector = Icons.Default.Stop, contentDescription = null)
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text(stringResource(Res.string.stop))
                        }
                        AppButton(
                            text = stringResource(Res.string.pause),
                            onClick = { onEvent(ScanScreenEvent.OnPauseScan) },
                            enabled = !state.isInitializingFirebase,
                            tone = ButtonTone.Action,
                            icon = Icons.Default.Pause,
                        )
                    }
                    state.isPaused -> {
                        AppButton(
                            onClick = { onEvent(ScanScreenEvent.OnResumeScan) },
                            enabled = !state.isInitializingFirebase,
                            tone = ButtonTone.Action,
                        ) {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text(stringResource(Res.string.resume))
                        }
                    }
                    else -> {
                        AppButton(
                            onClick = {
                                onEvent(
                                    if (state.collectionsProcessed > 0 && !state.isComplete) {
                                        ScanScreenEvent.OnContinueScan
                                    } else {
                                        ScanScreenEvent.OnStartScan
                                    },
                                )
                            },
                            enabled = !state.isInitializingFirebase,
                            tone = ButtonTone.Action,
                        ) {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text(
                                when {
                                    state.isComplete -> stringResource(Res.string.start_over)
                                    state.collectionsProcessed > 0 -> stringResource(Res.string.continue_scan)
                                    else -> stringResource(Res.string.start_scan)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(spacing.sm))

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppSectionTitle(text = stringResource(Res.string.cache_title))
            Spacer(modifier = Modifier.height(spacing.sm))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                AppButton(text = stringResource(Res.string.actualize), onClick = { onEvent(ScanScreenEvent.OnActualizeClick) }, enabled = !state.isScanning, tone = ButtonTone.Action, icon = Icons.Default.Sync)
                AppButton(text = stringResource(Res.string.full_refresh_title), onClick = { onEvent(ScanScreenEvent.OnFullRefreshClick) }, enabled = !state.isScanning, tone = ButtonTone.Action, icon = Icons.Default.Refresh)
                AppButton(text = stringResource(Res.string.reset_all), onClick = { onEvent(ScanScreenEvent.OnCacheResetClick) }, enabled = !state.isScanning, tone = ButtonTone.Action, icon = Icons.Default.DeleteSweep)
            }
        }
    }
    Spacer(modifier = Modifier.height(spacing.sm))

}

@Composable
private fun ActionRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.sm, Alignment.CenterHorizontally),
        content = content,
    )
}

@Composable
private fun ColumnScope.Results(
    state: ScanScreenState,
    onEvent: (ScanScreenEvent) -> Unit,
) {
    val spacing = MaterialTheme.spacing
    if (state.inactiveUsers.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            AppEmptyStateText(
                text = when {
                    state.isScanning -> stringResource(Res.string.scanning_database)
                    state.collectionsProcessed == 0 -> stringResource(Res.string.press_start_scan)
                    else -> stringResource(Res.string.no_inactive_users)
                },
                modifier = Modifier.padding(horizontal = spacing.lg),
            )
        }
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppSectionTitle(
            text = stringResource(Res.string.inactive_users_count, state.inactiveUsers.size),
            modifier = Modifier.weight(1f),
        )
        AppFilterChip(
            selected = state.showOnlyRegistered,
            onClick = { onEvent(ScanScreenEvent.OnToggleRegisteredOnly) },
            label = stringResource(Res.string.filter_registered),
        )
    }
    Spacer(modifier = Modifier.height(spacing.sm))
    val filteredUsers = if (state.showOnlyRegistered) {
        state.inactiveUsers.filter { it.id.contains("@") }
    } else {
        state.inactiveUsers
    }
    if (filteredUsers.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            AppEmptyStateText(
                text = stringResource(Res.string.no_inactive_users),
                modifier = Modifier.padding(horizontal = spacing.lg),
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            items(filteredUsers) { user ->
                UserListItem(
                    user = user,
                    onClick = { onEvent(ScanScreenEvent.OnUserClick(user)) },
                )
            }
        }
    }
}
