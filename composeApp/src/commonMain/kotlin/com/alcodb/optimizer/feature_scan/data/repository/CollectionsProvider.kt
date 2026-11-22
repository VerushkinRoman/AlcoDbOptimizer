package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.data.datasource.ServiceCollections
import com.alcodb.optimizer.common.domain.utils.Error
import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.data.datasource.ScanDataSource

/**
 * Отдаёт список пользовательских коллекций из Firestore.
 */
internal class CollectionsProvider(
    private val scanDataSource: ScanDataSource,
) {
    suspend fun getCollections(): Result<List<String>, Error> =
        when (val fresh = scanDataSource.getAllCollections()) {
            is Result.Error -> fresh
            is Result.Success -> Result.Success(
                fresh.data.filterNot(ServiceCollections::isService).sorted(),
            )
        }
}
