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
        assertEquals(4, reads.readsUsed)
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
        assertTrue("users/u1/data" in paths)
        assertFalse("users/u1/settings" in paths)
        assertFalse("users/u1" in paths)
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
            manifest += ManifestObject("a@b.com", null, "a@b.com", "collection", 10)
            manifest += ManifestObject("c@d.com", null, "c@d.com", "collection", 10)
            failDeleteSubtree = { it == "a@b.com" }
        }
        val outcome = builder(firestoreWithUser(), cache).walk(PassControl())

        assertEquals(WalkOutcome.Complete, (outcome as Result.Success).data)
        assertTrue("a@b.com" in cache.deleteSubtreeAttempts)
        assertTrue("c@d.com" in cache.deleteSubtreeAttempts)
        assertTrue(cache.manifest.any { it.path == "a@b.com" })
        assertFalse(cache.manifest.any { it.path == "c@d.com" })
    }

    @Test
    fun staleRootRemovedOnSuccess() = runTest {
        val cache = TestScanCache()
        cache.manifest += ManifestObject("stale@example.com", null, "stale@example.com", "collection", 10)
        val firestore = TestFirestore().apply {
            collections = listOf("users")
            documentsByPath = mapOf("users" to emptyList())
        }
        builder(firestore, cache).walk(PassControl())
        assertFalse(cache.manifest.any { it.path == "stale@example.com" })
    }

    @Test
    fun manifestKeepsOnlyCalendarsAndEmailIndex() = runTest {
        val cache = TestScanCache()
        val uid = "01iHIUqzQzVF9fxn0nYBTyDbtEf2"
        val firestore = TestFirestore().apply {
            collections = listOf(
                "users",
                "anonymous_user",
                "email_index",
                "Avatars",
                "Collection_of_all_users",
                "payments",
                "user@example.com",
                uid,
            )
            documentsByPath = mapOf(
                "users" to listOf("u1"),
                "anonymous_user" to listOf("anon1"),
                "email_index" to listOf("user@example.com"),
                "Avatars" to listOf("u1"),
                "Collection_of_all_users" to listOf("Users"),
                "payments" to listOf("p1"),
                "user@example.com" to listOf("Dates", "Achievements", "Notifications"),
                uid to listOf("Dates", "Achievements"),
                "users/u1/data" to listOf("Dates", "Achievements", "Notifications"),
                "anonymous_user/anon1/data" to listOf("Dates"),
            )
            subcollectionsByPath = mapOf(
                "users/u1" to listOf("users/u1/settings", "users/u1/data", "users/u1/legacySync"),
                "anonymous_user/anon1" to listOf("anonymous_user/anon1/data"),
            )
        }

        val outcome = builder(firestore, cache).walk(PassControl())

        assertEquals(WalkOutcome.Complete, (outcome as Result.Success).data)
        val paths = cache.manifest.map { it.path }.toSet()
        assertTrue("users" in paths)
        assertTrue("anonymous_user" in paths)
        assertTrue("email_index" in paths)
        assertTrue("email_index/user@example.com" in paths)
        assertTrue("user@example.com" in paths)
        assertTrue("user@example.com/Dates" in paths)
        assertFalse("user@example.com/Achievements" in paths)
        assertFalse("user@example.com/Notifications" in paths)
        assertTrue(uid in paths)
        assertTrue("$uid/Dates" in paths)
        assertFalse("$uid/Achievements" in paths)
        assertFalse("users/u1" in paths)
        assertFalse("users/u1/settings" in paths)
        assertFalse("users/u1/legacySync" in paths)
        assertTrue("users/u1/data" in paths)
        assertTrue("users/u1/data/Dates" in paths)
        assertFalse("users/u1/data/Achievements" in paths)
        assertFalse("users/u1/data/Notifications" in paths)
        assertTrue("anonymous_user/anon1/data" in paths)
        assertTrue("anonymous_user/anon1/data/Dates" in paths)
        assertFalse("Avatars" in paths)
        assertFalse("AvatarLarge" in paths)
        assertFalse("Collection_of_all_users" in paths)
        assertFalse("payments" in paths)
    }

    @Test
    fun everyManifestReadGrowsCounter() = runTest {
        val cache = TestScanCache()
        val uid = "01iHIUqzQzVF9fxn0nYBTyDbtEf2"
        val firestore = TestFirestore().apply {
            collections = listOf("users", "anonymous_user", "email_index", "Avatars", "user@example.com", uid)
            documentsByPath = mapOf(
                "users" to listOf("u1"),
                "anonymous_user" to listOf("anon1"),
                "email_index" to listOf("user@example.com"),
                "user@example.com" to listOf("Dates", "Achievements"),
                uid to listOf("Dates"),
                "users/u1/data" to listOf("Dates"),
                "anonymous_user/anon1/data" to listOf("Dates"),
            )
            subcollectionsByPath = mapOf(
                "users/u1" to listOf("users/u1/settings", "users/u1/data"),
                "anonymous_user/anon1" to listOf("anonymous_user/anon1/data"),
            )
        }
        val reads = ScanReadCounter(initialReads = 0, maxReads = 100)

        val outcome = builder(firestore, cache).walk(PassControl(), reads)

        assertEquals(WalkOutcome.Complete, (outcome as Result.Success).data)
        // 1 listCollections + 5 listDocuments + 2 listSubcollections + 2 listDocuments(data) = 10
        assertEquals(10, reads.readsUsed)
    }

    @Test
    fun limitCountsSubcollectionReads() = runTest {
        val cache = TestScanCache()
        val firestore = TestFirestore().apply {
            collections = listOf("users")
            documentsByPath = mapOf(
                "users" to listOf("u1"),
                "users/u1/data" to listOf("Dates"),
            )
            subcollectionsByPath = mapOf("users/u1" to listOf("users/u1/data"))
        }
        val reads = ScanReadCounter(initialReads = 0, maxReads = 3)

        val outcome = builder(firestore, cache).walk(PassControl(), reads)

        assertEquals(WalkOutcome.LimitReached, (outcome as Result.Success).data)
        assertEquals(3, reads.readsUsed)
        assertFalse("users/u1/data" in cache.done)
    }

    @Test
    fun pruneRemovesDeadObjects() = runTest {
        val cache = TestScanCache().apply {
            manifest += ManifestObject("users/u1/data/Dates", "users/u1/data", "Dates", "document", 0)
            manifest += ManifestObject("users/u1/data/Achievements", "users/u1/data", "Achievements", "document", 3)
            manifest += ManifestObject("users/u1", "users", "u1", "document", 2)
            manifest += ManifestObject("Avatars", null, "Avatars", "collection", 10)
            manifest += ManifestObject("Avatars/u1", null, "u1", "document", 3)
            manifest += ManifestObject("user@example.com/Dates", "user@example.com", "Dates", "document", 0)
            manifest += ManifestObject("user@example.com/Notifications", "user@example.com", "Notifications", "document", 3)
        }

        val result = builder(TestFirestore(), cache).pruneDeadObjects()

        assertTrue(result is Result.Success)
        val paths = cache.manifest.map { it.path }.toSet()
        assertEquals(setOf("users/u1/data/Dates", "user@example.com/Dates"), paths)
    }
}
