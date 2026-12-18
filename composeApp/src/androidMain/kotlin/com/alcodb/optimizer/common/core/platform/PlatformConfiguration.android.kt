package com.alcodb.optimizer.common.core.platform

actual class PlatformConfiguration(
    actual val isDebug: Boolean,
    actual val firebaseConfigPath: String,
    actual val databasePath: String,
    actual val databaseBackupDir: String,
    actual val isDesktop: Boolean = false,
)
