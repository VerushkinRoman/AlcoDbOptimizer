package com.alcodb.optimizer.feature_scan.data.datasource

import com.alcodb.optimizer.common.domain.utils.EmptyResult
import com.alcodb.optimizer.common.domain.utils.Error
import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.domain.models.CachedRegistryUser

interface RegistryCacheDataSource {
    suspend fun upsertRegistryUser(user: CachedRegistryUser): EmptyResult<Error>
    suspend fun setRegistryUid(email: String, uid: String): EmptyResult<Error>
    suspend fun registryUser(email: String): Result<CachedRegistryUser?, Error>
    suspend fun deleteRegistryUser(email: String): EmptyResult<Error>
    suspend fun deleteAllRegistryUsers(): EmptyResult<Error>
}
