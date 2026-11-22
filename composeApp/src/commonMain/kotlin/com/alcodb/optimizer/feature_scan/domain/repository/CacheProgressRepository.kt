package com.alcodb.optimizer.feature_scan.domain.repository

import com.alcodb.optimizer.common.domain.utils.EmptyResult
import com.alcodb.optimizer.common.domain.utils.Error
import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.domain.models.CacheCounts
import com.alcodb.optimizer.feature_scan.domain.models.CachePassRecord
import com.alcodb.optimizer.feature_scan.domain.models.CachePassState
import com.alcodb.optimizer.feature_scan.domain.models.CacheProgress
import com.alcodb.optimizer.feature_scan.domain.models.CacheStopReason
import com.alcodb.optimizer.feature_scan.domain.models.ManifestObject

interface CacheProgressRepository {
    suspend fun progress(maxReads: Int): Result<CacheProgress, Error>
    suspend fun openPass(readsDay: Long, readsToday: Int): EmptyResult<Error>
    suspend fun currentPass(): Result<CachePassRecord?, Error>
    suspend fun markManifestReady(at: Long): EmptyResult<Error>
    suspend fun updateReads(readsUsed: Int, readsToday: Int): EmptyResult<Error>
    suspend fun finishPass(
        state: CachePassState,
        stopReason: CacheStopReason?,
        finishedAt: Long,
    ): EmptyResult<Error>

    suspend fun addManifestObject(manifestObject: ManifestObject): EmptyResult<Error>
    suspend fun nextPending(limit: Int): Result<List<ManifestObject>, Error>
    suspend fun nextFailed(limit: Int): Result<List<ManifestObject>, Error>
    suspend fun markDone(path: String, at: Long): EmptyResult<Error>
    suspend fun markFailed(
        path: String,
        attempts: Int,
        error: String,
        at: Long,
    ): EmptyResult<Error>

    suspend fun resetFailedToPending(): EmptyResult<Error>
    suspend fun counts(): Result<CacheCounts, Error>
}
