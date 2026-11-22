package com.alcodb.optimizer.common.data.database

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.alcodb.optimizer.common.utils.getDataDir
import com.alcodb.optimizer.db.OptimizerDatabase
import java.io.File

private const val DATABASE_NAME = "optimizer.db"

fun createDatabaseDriver(): SqlDriver {
    val file = File(getDataDir(), DATABASE_NAME)
    file.parentFile?.mkdirs()
    val needsSchema = !file.exists() || file.length() == 0L
    val driver = JdbcSqliteDriver("jdbc:sqlite:${file.absolutePath}")
    if (needsSchema) {
        OptimizerDatabase.Schema.create(driver)
    }
    return driver
}
