package com.alcodb.optimizer.feature_scan.data.di

import com.alcodb.optimizer.common.core.di.Inject
import com.alcodb.optimizer.feature_scan.data.datasource.ScanCacheDataSource
import com.alcodb.optimizer.feature_scan.data.datasource.ScanCacheDataSourceImpl
import com.alcodb.optimizer.feature_scan.data.datasource.ScanDataSource
import com.alcodb.optimizer.feature_scan.data.datasource.ScanDataSourceImpl
import com.alcodb.optimizer.feature_scan.data.repository.DatabaseBackupService
import com.alcodb.optimizer.feature_scan.data.repository.DocumentLoader
import com.alcodb.optimizer.feature_scan.data.repository.ManifestBuilder
import com.alcodb.optimizer.feature_scan.data.repository.ScanCacheRepositoryImpl
import com.alcodb.optimizer.feature_scan.data.repository.ScanRepositoryImpl
import com.alcodb.optimizer.feature_scan.domain.repository.LocalDatabaseBackupRepository
import com.alcodb.optimizer.feature_scan.domain.repository.ScanCacheRepository
import com.alcodb.optimizer.feature_scan.domain.repository.ScanRepository
import org.kodein.di.DI
import org.kodein.di.bindProvider
import org.kodein.di.bindSingleton
import org.kodein.di.instance

val scanDataModule = DI.Module("ScanDataModule") {
    bindProvider<ScanDataSource> {
        ScanDataSourceImpl(
            firestoreDataSource = Inject.instance(),
        )
    }

    bindProvider<ScanCacheDataSource> {
        ScanCacheDataSourceImpl(
            database = instance(),
            dispatchers = instance(),
        )
    }

    bindProvider<ScanCacheRepository> {
        ScanCacheRepositoryImpl(
            dataSource = instance(),
        )
    }

    bindProvider {
        ManifestBuilder(
            firestore = instance(),
            cache = instance(),
            dispatchers = instance(),
        )
    }

    bindProvider {
        DocumentLoader(
            firestore = instance(),
            cache = instance(),
            dispatchers = instance(),
        )
    }

    bindSingleton<LocalDatabaseBackupRepository> {
        DatabaseBackupService(
            driver = instance(),
            settings = instance(),
            configuration = instance(),
            cache = instance(),
            dispatchers = instance(),
            firestore = instance(),
        )
    }

    bindProvider<ScanRepository> {
        ScanRepositoryImpl(
            scanDataSource = instance(),
            firestoreDataSource = Inject.instance(),
            localStorageDataSource = instance(),
            cacheRepository = instance(),
            dispatchers = instance(),
            manifest = instance(),
            loader = instance(),
        )
    }
}
