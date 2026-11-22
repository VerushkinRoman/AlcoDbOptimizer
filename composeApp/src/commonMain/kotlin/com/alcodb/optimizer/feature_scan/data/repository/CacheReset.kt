package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.domain.utils.EmptyResult
import com.alcodb.optimizer.common.domain.utils.Error
import com.alcodb.optimizer.feature_scan.data.datasource.ScanCacheDataSource

/**
 * Сбрасывает только локальные таблицы кэша. Удалённая база не затрагивается.
 */
internal class CacheReset(
    private val cache: ScanCacheDataSource,
) {
    suspend fun reset(): EmptyResult<Error> = cache.resetAll()
}
