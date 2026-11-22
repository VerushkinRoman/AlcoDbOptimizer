package com.alcodb.optimizer.feature_scan.data.repository

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.db.OptimizerDatabase
import com.alcodb.optimizer.feature_scan.data.datasource.ScanCacheDataSourceImpl
import com.alcodb.optimizer.feature_scan.domain.models.CachedDocument
import com.alcodb.optimizer.feature_scan.testing.TestDispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class CacheDatabaseTest {
    private fun database(): OptimizerDatabase {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        OptimizerDatabase.Schema.create(driver)
        return OptimizerDatabase(driver)
    }

    @Test
    fun projectionReadsNewLegacyAndRawSchemas() = runTest {
        val source = ScanCacheDataSourceImpl(database(), TestDispatchers())
        val projection = CacheProjection(source)

        projection.project(
            "users/u1/data/Dates",
            """{"2026-01-01":{"date":20454,"drinkType":"Full","drinkingPlace":"Bar"}}""",
        )
        projection.project("a@b.com/Dates", """{"2024-01-01":{"date":19723}}""")

        val newDays = source.daysForUser("u1")
        assertTrue(newDays is Result.Success)
        assertEquals("Full", newDays.data.single().drinkType)
        assertEquals("Bar", newDays.data.single().drinkingPlace)
        assertEquals(2, newDays.data.single().sourcePriority)

        val legacyDays = source.daysForUser("a@b.com")
        assertTrue(legacyDays is Result.Success)
        assertNull(legacyDays.data.single().drinkType)
        assertEquals(0, legacyDays.data.single().sourcePriority)
    }

    @Test
    fun resetClearsOnlyLocalCacheTables() = runTest {
        val source = ScanCacheDataSourceImpl(database(), TestDispatchers())
        source.upsertDocument(
            CachedDocument("users/u1/data/Dates", "{}", false),
            2,
        )
        CacheReset(source).reset()

        assertNull((source.document("users/u1/data/Dates") as Result.Success).data)
    }
}
