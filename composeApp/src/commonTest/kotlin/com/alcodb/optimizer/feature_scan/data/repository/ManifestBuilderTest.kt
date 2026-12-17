package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.domain.utils.DataError
import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.testing.TestDispatchers
import com.alcodb.optimizer.feature_scan.testing.TestFirestore
import com.alcodb.optimizer.feature_scan.domain.models.ManifestObject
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
    fun manifestWalkCountsEveryRead() = runTest {
        val cache = TestScanCache()
        val reads = ScanReadCounter(initialReads = 0, maxReads = 100)

        val outcome = builder(firestoreWithUser(), cache).walk(PassControl(), reads)

        assertEquals(WalkOutcome.Complete, (outcome as Result.Success).data)
        assertEquals(5, reads.readsUsed)
    }

    @Test
    fun manifestWalkStopsAtReadLimit() = runTest {
        val cache = TestScanCache()
        val reads = ScanReadCounter(initialReads = 0, maxReads = 2)

        val outcome = builder(firestoreWithUser(), cache).walk(PassControl(), reads)

        assertEquals(WalkOutcome.LimitReached, (outcome as Result.Success).data)
        assertEquals(2, reads.readsUsed)
        assertEquals(emptyList(), cache.done.toList())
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

    @Test
    fun listCollectionsErrorKeepsCache() = runTest {
        val cache = TestScanCache()
        cache.manifest += ManifestObject("stale", null, "stale", "collection", 10)
        val firestore = TestFirestore().apply {
            listCollectionsError = DataError.ReadError
        }
        val outcome = builder(firestore, cache).walk(PassControl())
        assertTrue(outcome is Result.Error)
        assertTrue(cache.manifest.any { it.path == "stale" })
    }

    @Test
    fun pathsReadErrorSkipsReconcile() = runTest {
        val cache = TestScanCache().apply {
            manifest += ManifestObject("stale", null, "stale", "collection", 10)
            allObjectPathsError = DataError.ReadError
        }
        val outcome = builder(firestoreWithUser(), cache).walk(PassControl())

        assertEquals(WalkOutcome.Complete, (outcome as Result.Success).data)
        assertTrue(cache.manifest.any { it.path == "stale" })
        assertTrue(cache.manifest.any { it.path == "users/u1/data" })
    }

    @Test
    fun deleteFailureDoesNotStopOtherStaleCleanup() = runTest {
        val cache = TestScanCache().apply {
            manifest += ManifestObject("staleA", null, "staleA", "collection", 10)
            manifest += ManifestObject("staleB", null, "staleB", "collection", 10)
            failDeleteSubtree = { it == "staleA" }
        }
        val outcome = builder(firestoreWithUser(), cache).walk(PassControl())

        assertEquals(WalkOutcome.Complete, (outcome as Result.Success).data)
        assertTrue("staleA" in cache.deleteSubtreeAttempts)
        assertTrue("staleB" in cache.deleteSubtreeAttempts)
        assertTrue(cache.manifest.any { it.path == "staleA" })
        assertFalse(cache.manifest.any { it.path == "staleB" })
    }

    @Test
    fun staleRootRemovedOnSuccess() = runTest {
        val cache = TestScanCache()
        cache.manifest += ManifestObject("stale", null, "stale", "collection", 10)
        val firestore = TestFirestore().apply {
            collections = listOf("users")
            documentsByPath = mapOf("users" to emptyList())
        }
        builder(firestore, cache).walk(PassControl())
        assertFalse(cache.manifest.any { it.path == "stale" })
    }
}
