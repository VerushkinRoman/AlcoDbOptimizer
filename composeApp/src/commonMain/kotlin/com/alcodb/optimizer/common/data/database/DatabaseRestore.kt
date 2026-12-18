package com.alcodb.optimizer.common.data.database

import app.cash.sqldelight.db.SqlDriver
import java.io.File

internal expect fun restoreDatabaseFromFile(
    driver: SqlDriver,
    backupFile: File,
    databaseFile: File,
    tables: List<String>,
): Boolean
