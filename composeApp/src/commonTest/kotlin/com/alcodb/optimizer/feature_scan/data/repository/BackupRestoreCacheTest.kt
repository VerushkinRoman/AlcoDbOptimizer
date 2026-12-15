package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.domain.models.BackupDay
import com.alcodb.optimizer.feature_scan.domain.models.BackupEntry
import com.alcodb.optimizer.feature_scan.domain.models.BackupSnapshot
import com.alcodb.optimizer.feature_scan.domain.models.InactiveUser
import com.alcodb.optimizer.feature_scan.domain.models.RegistryData
import com.alcodb.optimizer.feature_scan.testing.TestDispatchers
import com.alcodb.optimizer.feature_scan.testing.TestFirestore
import com.alcodb.optimizer.feature_scan.testing.TestScanCache
import com.alcodb.optimizer.feature_scan.testing.TestScanDataSource
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BackupRestoreCacheTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val user = InactiveUser("a@b.com", false, 20454, emptyMap(), 1, 1)

    @Test
    fun snapshotRestoresBothPathsAndCache() = runTest {
        val firestore = TestFirestore()
        val cache = TestScanCache()
        val service = BackupService(TestScanDataSource(), firestore, cache, cache, TestDispatchers(), json)
        val snapshot = BackupSnapshot(
            user = user,
            uid = "u1",
            email = "a@b.com",
            days = listOf(BackupDay("2026-01-01", 20454, "Full", "Bar")),
        )

        val result = service.restoreUser(BackupEntry("f", 0, user, snapshot))

        assertTrue(result is Result.Success)
        val paths = firestore.mergeCalls.map { it.collection to it.document }
        assertTrue(("users/u1/data" to "Dates") in paths)
        assertTrue(("a@b.com" to "Dates") in paths)
        val day = firestore.mergeCalls.first { it.collection == "users/u1/data" }.data
        @Suppress("UNCHECKED_CAST")
        val fields = (day["2026-01-01"] as Map<String, Any>)
        assertEquals("Full", fields["drinkType"])
        assertEquals("Bar", fields["drinkingPlace"])
        assertTrue("users/u1/data/Dates" in cache.documents)
        assertTrue("a@b.com/Dates" in cache.documents)
    }

    @Test
    fun oldBackupWithoutSnapshotRestoresOnlyLegacyDates() = runTest {
        val firestore = TestFirestore()
        val scan = TestScanDataSource()
        val cache = TestScanCache()
        val service = BackupService(scan, firestore, cache, cache, TestDispatchers(), json)
        val oldUser = user.copy(allDates = mapOf("2026-01-01" to 20454L))

        val result = service.restoreUser(BackupEntry("f", 0, oldUser))

        assertTrue(result is Result.Success)
        assertEquals(1, scan.restoredDates.size)
        assertTrue(firestore.mergeCalls.isEmpty())
        assertTrue("a@b.com/Dates" in cache.documents)
    }

    @Test
    fun registryFailureAfterDatesStillUpdatesDatesCache() = runTest {
        val firestore = TestFirestore()
        val scan = TestScanDataSource().apply { failRestoreRegistry = true }
        val cache = TestScanCache()
        val service = BackupService(scan, firestore, cache, cache, TestDispatchers(), json)
        val withRegistry = user.copy(
            registryData = RegistryData(nickname = "nick", email = "a@b.com"),
        )
        val snapshot = BackupSnapshot(
            user = withRegistry,
            uid = "u1",
            email = "a@b.com",
            days = listOf(BackupDay("2026-01-01", 20454, "Full", "Bar")),
        )

        val result = service.restoreUser(BackupEntry("f", 0, withRegistry, snapshot))

        assertTrue(result is Result.Error)
        assertTrue("users/u1/data/Dates" in cache.documents)
        assertTrue("a@b.com/Dates" in cache.documents)
    }
}
