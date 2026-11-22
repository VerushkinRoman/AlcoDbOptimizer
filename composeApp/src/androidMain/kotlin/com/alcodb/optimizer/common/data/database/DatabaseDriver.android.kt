package com.alcodb.optimizer.common.data.database

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.alcodb.optimizer.db.OptimizerDatabase

private const val DATABASE_NAME = "optimizer.db"

fun createDatabaseDriver(context: Context): SqlDriver =
    AndroidSqliteDriver(OptimizerDatabase.Schema, context, DATABASE_NAME)
