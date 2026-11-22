package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.data.datasource.FirestoreDocumentDataSource
import com.alcodb.optimizer.common.data.datasource.LocalStorageDataSource
import com.alcodb.optimizer.common.domain.utils.Dispatchers
import com.alcodb.optimizer.common.domain.utils.EmptyResult
import com.alcodb.optimizer.common.domain.utils.Error
import com.alcodb.optimizer.common.domain.utils.EmptySuccessResult
import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.common.domain.utils.getOrNull
import com.alcodb.optimizer.feature_scan.domain.models.CachePassState
import com.alcodb.optimizer.feature_scan.domain.models.CacheStopReason
import com.alcodb.optimizer.feature_scan.domain.repository.ScanCacheRepository
import com.alcodb.optimizer.feature_scan.domain.repository.ScanProgressState
import com.alcodb.optimizer.feature_scan.domain.utils.ScanError
import kotlin.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Проход наполнения локального кэша: открытие/продолжение pass, построение
 * манифеста, загрузка документов и обновление списка неактивных из кэша.
 */
internal class ScanRunner(
    private val cache: ScanCacheRepository,
    private val manifest: ManifestBuilder,
    private val loader: DocumentLoader,
    private val firestoreDataSource: FirestoreDocumentDataSource,
    private val localStorageDataSource: LocalStorageDataSource,
    private val dispatchers: Dispatchers,
    private val state: ScanStateStore,
    private val inactiveReader: InactiveUserReader,
) {
    private val scanMutex = Mutex()
    private val stopRequested = MutableStateFlow(false)

    suspend fun startScan(maxReads: Int): EmptyResult<Error> = scanMutex.withLock {
        startScanLocked(maxReads)
    }

    private suspend fun startScanLocked(maxReads: Int): EmptyResult<Error> =
        withContext(dispatchers.io) {
            stopRequested.value = false
            val effectiveMaxReads = maxReads.coerceAtLeast(1)
            try {
                if (!firestoreDataSource.isInitialized()) {
                    return@withContext Result.Error(ScanError.FirebaseNotInitialized)
                }

                val today = getTodayStart()
                val lastScanDate = localStorageDataSource.getLastScanDate().getOrNull() ?: 0L
                val readsToday = if (lastScanDate >= today) {
                    localStorageDataSource.getReadsUsedToday().getOrNull() ?: 0
                } else {
                    localStorageDataSource.setReadsUsedToday(0)
                    localStorageDataSource.setLastScanDate(today)
                    0
                }

                if (readsToday >= effectiveMaxReads) {
                    state.progress = state.progress.copy(
                        isScanning = false,
                        readsUsed = readsToday,
                        maxReads = effectiveMaxReads,
                        canScanToday = false,
                    )
                    return@withContext Result.Error(ScanError.DailyLimitReached)
                }

                val pass = cache.currentPass().getOrNull()
                if (pass == null || pass.status !in RESUMABLE_STATUSES) {
                    cache.openPass(readsDay = today, readsToday = readsToday)
                }

                val current = cache.currentPass().getOrNull()
                if (current?.manifestAt == null) {
                    state.progress = state.progress.copy(
                        isScanning = true,
                        readsUsed = readsToday,
                        maxReads = effectiveMaxReads,
                        isComplete = false,
                    )
                    val built = manifest.build()
                    if (built is Result.Error) {
                        state.progress = state.progress.copy(isScanning = false)
                        return@withContext Result.Error(ScanError.FailedToReadDatabase)
                    }
                }

                state.progress = ScanProgressState(
                    isScanning = true,
                    collectionsTotal = countsOrNull()?.documentsTotal ?: 0,
                    collectionsProcessed = countsOrNull()?.documentsDone ?: 0,
                    readsUsed = readsToday,
                    maxReads = effectiveMaxReads,
                    lastScanDate = today,
                    canScanToday = true,
                )

                val result = loader.load(
                    readsUsed = readsToday,
                    maxReads = effectiveMaxReads,
                    isStopRequested = { stopRequested.value },
                ) { reads ->
                    localStorageDataSource.setReadsUsedToday(reads)
                    cache.updateReads(readsUsed = reads, readsToday = reads)
                    val live = countsOrNull()
                    state.progress = state.progress.copy(
                        readsUsed = reads,
                        collectionsProcessed = live?.documentsDone ?: state.progress.collectionsProcessed,
                        collectionsTotal = live?.documentsTotal ?: state.progress.collectionsTotal,
                    )
                }

                localStorageDataSource.setReadsUsedToday(result.readsUsed)
                cache.updateReads(readsUsed = result.readsUsed, readsToday = result.readsUsed)

                val now = Clock.System.now().toEpochMilliseconds()
                val passState = when (result.stop) {
                    LoadStop.Completed -> CachePassState.Complete
                    LoadStop.CompletedWithErrors -> CachePassState.CompleteWithErrors
                    else -> CachePassState.Stopped
                }
                cache.finishPass(
                    state = passState,
                    stopReason = result.stop.toStopReason(),
                    finishedAt = now,
                )

                refreshInactiveUsersInternal()

                val finalCounts = countsOrNull()
                state.progress = state.progress.copy(
                    isScanning = false,
                    collectionsProcessed = finalCounts?.documentsDone ?: state.progress.collectionsProcessed,
                    collectionsTotal = finalCounts?.documentsTotal ?: state.progress.collectionsTotal,
                    readsUsed = result.readsUsed,
                    canScanToday = result.readsUsed < effectiveMaxReads,
                    isComplete = result.stop == LoadStop.Completed ||
                        result.stop == LoadStop.CompletedWithErrors,
                )

                result.stop.toScanError()?.let { Result.Error(it) } ?: EmptySuccessResult
            } catch (e: Exception) {
                println("[Scan] FATAL ERROR: ${e.message}")
                e.printStackTrace()
                state.progress = state.progress.copy(isScanning = false)
                Result.Error(ScanError.FailedToReadDatabase)
            }
        }

    suspend fun stopScan(): EmptyResult<Error> = withContext(dispatchers.io) {
        stopRequested.value = true
        state.progress = state.progress.copy(isScanning = false, canScanToday = true)
        EmptySuccessResult
    }

    suspend fun refreshInactiveUsers(): EmptyResult<Error> = withContext(dispatchers.io) {
        refreshInactiveUsersInternal()
        EmptySuccessResult
    }

    suspend fun resetCounter(): EmptyResult<Error> = withContext(dispatchers.io) {
        localStorageDataSource.setReadsUsedToday(0)
        localStorageDataSource.setLastScanDate(0L)
        cache.updateReads(readsUsed = 0, readsToday = 0)
        state.progress = state.progress.copy(
            readsUsed = 0,
            collectionsProcessed = 0,
            collectionsTotal = 0,
            maxReads = state.progress.maxReads,
            lastScanDate = 0L,
            isComplete = false,
            canScanToday = true,
        )
        EmptySuccessResult
    }

    suspend fun resetAll(): EmptyResult<Error> = withContext(dispatchers.io) {
        cache.resetCache()
        localStorageDataSource.clearProgress()
        state.inactiveUsers = emptyList()
        state.progress = ScanProgressState()
        EmptySuccessResult
    }

    private suspend fun refreshInactiveUsersInternal() {
        val users = inactiveReader.read().getOrNull() ?: return
        state.inactiveUsers = users
    }

    private suspend fun countsOrNull() = when (val result = cache.counts()) {
        is Result.Error -> null
        is Result.Success -> result.data
    }

    private fun LoadStop.toStopReason(): CacheStopReason? = when (this) {
        LoadStop.LimitReached -> CacheStopReason.DailyLimit
        LoadStop.SuspectedLimit -> CacheStopReason.SuspectedLimit
        LoadStop.PermissionDenied -> CacheStopReason.PermissionDenied
        LoadStop.Unavailable -> CacheStopReason.ServiceUnavailable
        LoadStop.UserStopped -> CacheStopReason.UserStopped
        LoadStop.Completed, LoadStop.CompletedWithErrors -> null
    }

    private fun LoadStop.toScanError(): Error? = when (this) {
        LoadStop.LimitReached -> ScanError.DailyLimitReached
        LoadStop.SuspectedLimit -> ScanError.DailyLimitReached
        LoadStop.PermissionDenied -> ScanError.FailedToReadDatabase
        LoadStop.Unavailable -> ScanError.FailedToReadDatabase
        LoadStop.UserStopped -> ScanError.ScanStopped
        LoadStop.Completed, LoadStop.CompletedWithErrors -> null
    }

    private fun getTodayStart(): Long {
        val today = Clock.System.now()
            .toLocalDateTime(TimeZone.currentSystemDefault())
            .date
        return today.toEpochDays() * 86_400_000L
    }

    private companion object {
        val RESUMABLE_STATUSES = setOf("manifest", "running", "stopped")
    }
}
