package com.alcodb.optimizer.common.data.database

import app.cash.sqldelight.db.SqlDriver
import java.io.File

internal actual fun restoreDatabaseFromFile(
    driver: SqlDriver,
    backupFile: File,
    databaseFile: File,
    tables: List<String>,
): Boolean = try {
    if (!backupFile.exists() || backupFile.length() <= 0L) {
        false
    } else {
        val path = backupFile.absolutePath.replace('\\', '/').replace("'", "''")
        driver.execute(null, "ATTACH DATABASE '$path' AS backup_db", 0)
        try {
            for (table in tables) {
                driver.execute(null, "DELETE FROM main.$table", 0)
                driver.execute(null, "INSERT INTO main.$table SELECT * FROM backup_db.$table", 0)
            }
        } finally {
            try {
                driver.execute(null, "DETACH DATABASE backup_db", 0)
            } catch (_: Exception) {
            }
        }
        true
    }
} catch (_: Exception) {
    false
}
