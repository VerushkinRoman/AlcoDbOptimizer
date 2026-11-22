package com.alcodb.optimizer.feature_scan.data.datasource

import com.alcodb.optimizer.common.domain.utils.EmptyResult
import com.alcodb.optimizer.common.domain.utils.Error

/**
 * Композитный источник SQLite-кэша. Состоит из узких контрактов, чтобы роли
 * зависели только от нужной им части, а реализация оставалась одной.
 */
interface ScanCacheDataSource :
    PassCacheDataSource,
    ManifestCacheDataSource,
    DocumentCacheDataSource,
    DayCacheDataSource,
    RegistryCacheDataSource,
    LogicalUserCacheDataSource {
    suspend fun resetAll(): EmptyResult<Error>
}
