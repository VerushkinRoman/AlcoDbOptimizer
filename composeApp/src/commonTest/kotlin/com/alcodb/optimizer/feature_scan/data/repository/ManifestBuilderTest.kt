package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.testing.TestDispatchers
import com.alcodb.optimizer.feature_scan.testing.TestFirestore
import com.alcodb.optimizer.feature_scan.testing.TestScanCache
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class ManifestBuilderTest {
    @Test
    fun nestedCollectionsAndPrioritiesAreWrittenWithoutPayloadReads() = runTest {
        val firestore = TestFirestore().apply {
            collections = listOf("users")
            documentsByPath = mapOf(
                "users" to listOf("u1"),
                "users/u1/data" to listOf("Dates"),
            )
            subcollectionsByPath = mapOf("users/u1" to listOf("data"))
        }
        val cache = TestScanCache()

        val result = ManifestBuilder(firestore, cache, TestDispatchers()).build()

        assertTrue(result is Result.Success)
        assertEquals(0, firestore.payloadReads)
        val paths = cache.manifest.map { it.path }
        assertTrue("users" in paths)
        assertTrue("users/u1" in paths)
        assertTrue("users/u1/data" in paths)
        assertTrue("users/u1/data/Dates" in paths)
        assertEquals(0, cache.manifest.first { it.path == "users/u1/data/Dates" }.priority)
        assertEquals(2, cache.manifest.first { it.path == "users/u1" }.priority)
    }
}
