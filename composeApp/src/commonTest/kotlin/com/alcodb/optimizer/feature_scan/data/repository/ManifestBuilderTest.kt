package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.testing.TestDispatchers
import com.alcodb.optimizer.feature_scan.testing.TestFirestore
import com.alcodb.optimizer.feature_scan.testing.TestScanCache
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class ManifestBuilderTest {
    private fun builder(
        firestore: TestFirestore,
        cache: TestScanCache,
    ) = ManifestBuilder(firestore, cache, TestDispatchers())

    private fun firestoreWithUser(): TestFirestore = TestFirestore().apply {
        collections = listOf("users")
        documentsByPath = mapOf("users" to listOf("u1"))
        subcollectionsByPath = mapOf("users/u1" to listOf("users/u1/settings", "users/u1/data"))
    }

    @Test
    fun subcollectionPathIsCanonical() = runTest {
        val cache = TestScanCache()
        val outcome = builder(firestoreWithUser(), cache).walk(PassControl())

        assertEquals(WalkOutcome.Complete, (outcome as Result.Success).data)
        val paths = cache.manifest.map { it.path }
        assertTrue("users/u1/settings" in paths)
        assertTrue("users/u1/data" in paths)
        assertFalse(paths.any { it.contains("users/u1/users/u1") })
    }

    @Test
    fun stopBeforeWalkLeavesCollectionsPending() = runTest {
        val cache = TestScanCache()
        val control = PassControl().apply { requestStop() }
        val outcome = builder(firestoreWithUser(), cache).walk(control)

        assertEquals(WalkOutcome.Stopped, (outcome as Result.Success).data)
        assertNotNull(cache.nextPendingCollection().let { (it as Result.Success).data })
        assertEquals(emptyList(), cache.done.toList())
    }

    @Test
    fun secondWalkDoesNotRediscoverObjects() = runTest {
        val cache = TestScanCache()
        val firestore = firestoreWithUser()
        builder(firestore, cache).walk(PassControl())
        val discovered = cache.manifest.size

        builder(firestore, cache).walk(PassControl())

        assertEquals(discovered, cache.manifest.size)
    }
}
