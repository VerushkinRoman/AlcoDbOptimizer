package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.domain.models.LogicalUser
import com.alcodb.optimizer.feature_scan.testing.TestDispatchers
import com.alcodb.optimizer.feature_scan.testing.TestFirestore
import com.alcodb.optimizer.feature_scan.testing.TestScanCache
import com.alcodb.optimizer.feature_scan.testing.TestScanDataSource
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OrphanCleanupTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun dataSource() = TestScanDataSource().apply {
        collections = listOf("legacy@example.com")
        registryIds = listOf("legacy@example.com", "new@example.com", "byuid@example.com", "orphan@example.com")
        authEmails = listOf("legacy@example.com", "new@example.com", "byuid@example.com", "orphan@example.com")
        collectionDocuments = mapOf(
            "email_index" to listOf("new@example.com"),
            "users" to listOf("u1"),
            "anonymous_user" to emptyList(),
        )
    }

    @Test
    fun registryCleanupSkipsUsersFromNewScheme() = runTest {
        val scan = dataSource()
        val cache = TestScanCache().apply {
            logical += LogicalUser("byuid@example.com", "u1", "byuid@example.com", false, true, true)
        }
        val service = RegistryCleanupService(
            scanDataSource = scan,
            cache = cache,
            dispatchers = TestDispatchers(),
            collections = CollectionsProvider(scan),
            backups = BackupService(scan, TestFirestore(), cache, cache, TestDispatchers(), json),
            json = json,
        )

        val result = service.findOrphanedRegistryUsers()

        assertTrue(result is Result.Success)
        assertEquals(listOf("orphan@example.com"), result.data.second.map { it.email })
    }

    @Test
    fun authCleanupSkipsUsersFromNewScheme() = runTest {
        val scan = dataSource()
        val cache = TestScanCache().apply {
            logical += LogicalUser("byuid@example.com", "u1", "byuid@example.com", false, true, true)
        }
        val service = AuthCleanupService(
            scanDataSource = scan,
            cache = cache,
            dispatchers = TestDispatchers(),
            collections = CollectionsProvider(scan),
        )

        val result = service.findOrphanedAuthUsers()

        assertTrue(result is Result.Success)
        assertEquals(listOf("orphan@example.com"), result.data)
    }
}
