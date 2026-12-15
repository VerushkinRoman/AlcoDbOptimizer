package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.testing.TestDispatchers
import com.alcodb.optimizer.feature_scan.testing.TestFirestore
import com.alcodb.optimizer.feature_scan.testing.TestScanCache
import com.alcodb.optimizer.feature_scan.testing.TestScanDataSource
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UserDeletionCacheTest {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    @Test
    fun failedRemoteStepDoesNotTouchCache() = runTest {
        val cache = TestScanCache()
        val firestore = TestFirestore().apply { failSubtreeFor = "bad" }
        val service = service(cache, firestore)

        val result = service.deleteUser("bad", isAnonymous = true)

        assertTrue(result is Result.Error)
        assertTrue(cache.deleteUserDataCalls.isEmpty())
        assertEquals(listOf("anonymous_user/bad"), firestore.deletedSubtrees)
    }

    @Test
    fun successfulRemoteStepUpdatesCacheOnce() = runTest {
        val cache = TestScanCache()
        val service = service(cache, TestFirestore())

        val result = service.deleteUser("anon-1", isAnonymous = true)

        assertTrue(result is Result.Success)
        assertEquals(1, cache.deleteUserDataCalls.size)
    }

    private fun service(cache: TestScanCache, firestore: TestFirestore): UserDeletionService {
        val dispatchers = TestDispatchers()
        val state = ScanStateStore()
        return UserDeletionService(
            scanDataSource = TestScanDataSource(),
            firestore = firestore,
            firestoreFields = firestore,
            cache = cache,
            cacheMirror = cache,
            dispatchers = dispatchers,
            state = state,
            backups = BackupService(TestScanDataSource(), firestore, cache, cache, dispatchers, json),
            json = json,
        )
    }
}
