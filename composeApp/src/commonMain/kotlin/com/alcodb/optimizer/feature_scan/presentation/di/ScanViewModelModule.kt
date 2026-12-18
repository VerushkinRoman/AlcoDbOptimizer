package com.alcodb.optimizer.feature_scan.presentation.di

import com.alcodb.optimizer.common.core.platform.PlatformConfiguration
import com.alcodb.optimizer.common.data.datasource.FirestoreDataSource
import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.presentation.RestoreViewModel
import com.alcodb.optimizer.feature_scan.domain.repository.LocalDatabaseBackupRepository
import com.alcodb.optimizer.feature_scan.domain.repository.ScanCacheRepository
import com.alcodb.optimizer.feature_scan.domain.repository.ScanRepository
import com.alcodb.optimizer.feature_scan.presentation.ScanViewModel
import com.alcodb.optimizer.feature_scan.presentation.coordinators.RemoteDocumentCopyCoordinator
import org.kodein.di.DI
import org.kodein.di.bindProvider
import org.kodein.di.instance

val scanViewModelModule = DI.Module("ScanViewModelModule") {
    bindProvider {
        RestoreViewModel(
            backupRepository = instance<ScanRepository>(),
            databaseBackup = instance<LocalDatabaseBackupRepository>(),
        )
    }
    bindProvider {
        val config = instance<PlatformConfiguration>()
        val dataSource = instance<FirestoreDataSource>()
        val cache = instance<ScanCacheRepository>()
        ScanViewModel(
            scanRepository = instance(),
            remoteCopy = RemoteDocumentCopyCoordinator(dataSource, cache),
            databaseBackup = instance<LocalDatabaseBackupRepository>(),
            initFirebase = {
                val result = dataSource.initialize(config.firebaseConfigPath)
                if (result is Result.Error) {
                    throw IllegalStateException("Firebase initialization failed: ${result.error}")
                }
            },
        )
    }
}
