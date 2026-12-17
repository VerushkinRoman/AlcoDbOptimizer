package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.data.datasource.FirestoreDataSource
import com.alcodb.optimizer.common.data.datasource.LocalStorageDataSource
import com.alcodb.optimizer.common.domain.utils.Dispatchers
import com.alcodb.optimizer.common.domain.utils.EmptyResult
import com.alcodb.optimizer.common.domain.utils.Error
import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.data.datasource.ScanDataSource
import com.alcodb.optimizer.feature_scan.domain.models.BackupEntry
import com.alcodb.optimizer.feature_scan.domain.models.CachePassState
import com.alcodb.optimizer.feature_scan.domain.models.CacheProgress
import com.alcodb.optimizer.feature_scan.domain.models.DeleteAllResult
import com.alcodb.optimizer.feature_scan.domain.models.InactiveUser
import com.alcodb.optimizer.feature_scan.domain.models.LostDataSearchCriteria
import com.alcodb.optimizer.feature_scan.domain.models.LostDataSearchResult
import com.alcodb.optimizer.feature_scan.domain.models.OrphanedRegistryUser
import com.alcodb.optimizer.feature_scan.domain.repository.ScanCacheRepository
import com.alcodb.optimizer.common.domain.utils.getOrNull
import com.alcodb.optimizer.feature_scan.domain.repository.ScanProgressState
import com.alcodb.optimizer.feature_scan.domain.repository.ScanRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Фасад фичи сканирования: держит роли и делегирует им вызовы.
 * Собственной логики не содержит.
 */
internal class ScanRepositoryImpl(
    scanDataSource: ScanDataSource,
    firestoreDataSource: FirestoreDataSource,
    localStorageDataSource: LocalStorageDataSource,
    private val cacheRepository: ScanCacheRepository,
    dispatchers: Dispatchers,
    manifest: ManifestBuilder,
    loader: DocumentLoader,
) : ScanRepository {
    private val state = ScanStateStore()
    private val backups = BackupService(
        scanDataSource = scanDataSource,
        firestore = firestoreDataSource,
        cache = cacheRepository,
        projection = cacheRepository,
        dispatchers = dispatchers,
        json = state.json,
    )
    private val collections = CollectionsProvider(scanDataSource)
    private val inactiveReader = InactiveUserReader(cache = cacheRepository, detector = InactiveUserDetector())
    private val runner = ScanRunner(
        cache = cacheRepository,
        manifest = manifest,
        loader = loader,
        firestoreDataSource = firestoreDataSource,
        localStorageDataSource = localStorageDataSource,
        dispatchers = dispatchers,
        state = state,
        inactiveReader = inactiveReader,
    )
    private val deletion = UserDeletionService(
        scanDataSource = scanDataSource,
        firestore = firestoreDataSource,
        firestoreFields = firestoreDataSource,
        cache = cacheRepository,
        cacheMirror = cacheRepository,
        dispatchers = dispatchers,
        state = state,
        backups = backups,
        json = state.json,
    )
    private val registryCleanup = RegistryCleanupService(
        scanDataSource = scanDataSource,
        cache = cacheRepository,
        dispatchers = dispatchers,
        collections = collections,
        backups = backups,
        json = state.json,
    )
    private val authCleanup = AuthCleanupService(
        scanDataSource = scanDataSource,
        cache = cacheRepository,
        dispatchers = dispatchers,
        collections = collections,
    )
    private val lostDataSearch = LostDataSearchService(
        cache = cacheRepository,
        dispatchers = dispatchers,
    )

    override fun getDeletionProgress(): Flow<Pair<Int, Int>> = state.deletionProgressFlow

    override fun getInactiveUsers(): Flow<Result<List<InactiveUser>, Error>> = flow {
        when (val cached = inactiveReader.read()) {
            is Result.Error -> emit(cached)
            is Result.Success -> {
                state.inactiveUsers = cached.data
                emit(cached)
            }
        }
        state.inactiveUsersFlow.collect { users ->
            emit(Result.Success(users))
        }
    }

    override fun getScanProgress(): Flow<ScanProgressState> = flow {
        while (true) {
            val progress = cacheRepository.progress().getOrNull()
            val maxReads = progress?.maxReads?.takeIf { it > 0 } ?: 1000
            val intent = runner.passIntent
            val stopping = intent == PassControlState.StopRequested
            val pausing = intent == PassControlState.PauseRequested
            val runningInCache = progress?.state == CachePassState.Manifest ||
                progress?.state == CachePassState.Running
            // Проход активен только в текущем процессе: после перезапуска приложения
            // статус running/manifest в кэше не означает, что сканирование идёт.
            val active = runner.isPassActive
            emit(
                ScanProgressState(
                    isScanning = runningInCache && !stopping && !pausing && active,
                    isPaused = !stopping && (progress?.state == CachePassState.Paused || pausing),
                    isManifestPhase = progress?.isManifestPhase == true,
                    objectsFound = progress?.objectsFound ?: 0,
                    collectionsTotal = progress?.documentsTotal ?: 0,
                    collectionsProcessed = progress?.documentsDone ?: 0,
                    readsUsed = progress?.readsUsed ?: 0,
                    maxReads = maxReads,
                    lastScanDate = progress?.lastFullPassAt ?: 0L,
                    canScanToday = (progress?.readsUsed ?: 0) < maxReads,
                    isComplete = progress?.state == CachePassState.Complete ||
                        progress?.state == CachePassState.CompleteWithErrors,
                ),
            )
            delay(1_000)
        }
    }

    override fun getCacheProgress(): Flow<CacheProgress> = flow {
        while (true) {
            emit(cacheRepository.progress().getOrNull() ?: CacheProgress())
            delay(1_000)
        }
    }

    override suspend fun retryFailed(): EmptyResult<Error> = cacheRepository.resetFailedToPending()

    override suspend fun resetCache(): EmptyResult<Error> = cacheRepository.resetCache()

    override suspend fun startScan(maxReads: Int): EmptyResult<Error> = runner.startScan(maxReads)

    override suspend fun startIncrementalRefresh(maxReads: Int, staleLimit: Int): EmptyResult<Error> =
        runner.startIncrementalRefresh(maxReads = maxReads, staleLimit = staleLimit)

    override suspend fun startFullRefresh(maxReads: Int): EmptyResult<Error> =
        runner.startFullRefresh(maxReads = maxReads)

    override suspend fun stopScan(): EmptyResult<Error> = runner.stopScan()

    override suspend fun pauseScan(): EmptyResult<Error> = runner.pauseScan()

    override suspend fun resumeScan(): EmptyResult<Error> = runner.resumeScan()

    override suspend fun deleteAllInactiveUsers(): Result<DeleteAllResult, Error> =
        deletion.deleteAllInactiveUsers()

    override suspend fun deleteUser(userId: String, isAnonymous: Boolean): EmptyResult<Error> =
        deletion.deleteUser(userId, isAnonymous)

    override suspend fun exportFailedUsers(users: List<InactiveUser>): Result<String, Error> =
        deletion.exportFailedUsers(users)

    override suspend fun refreshInactiveUsers(): EmptyResult<Error> = runner.refreshInactiveUsers()

    override suspend fun resetCounter(): EmptyResult<Error> = runner.resetCounter()

    override suspend fun resetAll(): EmptyResult<Error> = runner.resetAll()

    override suspend fun findUidByEmail(email: String): Result<String?, Error> {
        val normalized = email.trim().lowercase()
        if (normalized.isBlank()) return Result.Success(null)
        return when (val users = cacheRepository.logicalUsers()) {
            is Result.Error -> users
            is Result.Success -> Result.Success(
                users.data.firstOrNull { it.email == normalized || it.id == normalized }?.uid,
            )
        }
    }

    override suspend fun getBackupEntries(): Result<List<BackupEntry>, Error> =
        backups.getBackupEntries()

    override suspend fun restoreUser(entry: BackupEntry): EmptyResult<Error> = backups.restoreUser(entry)

    override suspend fun findOrphanedRegistryUsers(): Result<Pair<Int, List<OrphanedRegistryUser>>, Error> =
        registryCleanup.findOrphanedRegistryUsers()

    override suspend fun removeRegistryUser(email: String): EmptyResult<Error> =
        registryCleanup.removeRegistryUser(email)

    override suspend fun removeAllOrphanedRegistryUsers(
        users: List<OrphanedRegistryUser>,
    ): EmptyResult<Error> = registryCleanup.removeAllOrphanedRegistryUsers(users)

    override suspend fun findOrphanedAuthUsers(): Result<List<String>, Error> =
        authCleanup.findOrphanedAuthUsers()

    override suspend fun deleteAuthUserByEmail(email: String): EmptyResult<Error> =
        authCleanup.deleteAuthUserByEmail(email)

    override suspend fun searchLostData(
        criteria: LostDataSearchCriteria,
    ): Result<LostDataSearchResult, Error> = lostDataSearch.searchLostData(criteria)
}
