package com.alcodb.optimizer.app

import android.app.Application
import com.alcodb.optimizer.common.core.platform.PlatformConfiguration
import com.alcodb.optimizer.common.core.platform.PlatformSDK
import com.alcodb.optimizer.common.data.database.createDatabaseDriver

class App : Application() {
    override fun onCreate() {
        super.onCreate()

        val databaseFile = getDatabasePath("optimizer.db")
        val backupDir = java.io.File(filesDir, "backups").apply { mkdirs() }
        PlatformSDK.init(
            PlatformConfiguration(
                isDebug = false,
                firebaseConfigPath = resolveFirebaseConfig(),
                databasePath = databaseFile.absolutePath,
                databaseBackupDir = backupDir.absolutePath,
            isDesktop = false,
            ),
            createDatabaseDriver(this),
        )
    }

    private fun resolveFirebaseConfig(): String {
        // Try environment variable
        System.getenv("FIREBASE_CONFIG_PATH")?.let { return it }

        // Try system property
        System.getProperty("firebase.config.path")?.let { return it }

        // Try internal storage
        val internalFile = java.io.File(filesDir, "firebase-service-account.json")
        if (internalFile.exists()) {
            return internalFile.absolutePath
        }

        // Try external storage
        getExternalFilesDir(null)?.let { dir ->
            val externalFile = java.io.File(dir, "firebase-service-account.json")
            if (externalFile.exists()) {
                return externalFile.absolutePath
            }
        }

        // Try bundled asset (optional, for local debug builds)
        try {
            assets.open("firebase-service-account.json").use { input ->
                val target = java.io.File(filesDir, "firebase-service-account.json")
                input.copyTo(target.outputStream())
                return target.absolutePath
            }
        } catch (_: Exception) {
            // Asset not bundled; continue without crashing.
        }

        // Try common download locations
        val downloadFile = java.io.File(android.os.Environment.getExternalStoragePublicDirectory(
            android.os.Environment.DIRECTORY_DOWNLOADS
        ), "firebase-service-account.json")
        if (downloadFile.exists()) {
            return downloadFile.absolutePath
        }

        throw IllegalStateException(
            "Firebase service account key not found. " +
                    "Place firebase-service-account.json in app assets or internal storage."
        )
    }
}
