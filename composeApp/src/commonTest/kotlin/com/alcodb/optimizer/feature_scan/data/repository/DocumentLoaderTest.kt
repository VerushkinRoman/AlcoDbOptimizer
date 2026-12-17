package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.domain.utils.DataError
import com.alcodb.optimizer.feature_scan.domain.models.ManifestObject
import com.alcodb.optimizer.feature_scan.testing.TestDispatchers
import com.alcodb.optimizer.feature_scan.testing.TestFirestore
import com.alcodb.optimizer.feature_scan.testing.TestScanCache
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class DocumentLoaderTest {
    @Test
    fun failedDocumentIsRetriedAndThenRunsSecondRound() = runTest {
        val cache = TestScanCache().apply {
            pending += ManifestObject("doc", null, "doc", "document", 3)
        }
        val firestore = TestFirestore().apply {
            failReads = 3
            readError = DataError.ReadError
        }

        val result = DocumentLoader(firestore, cache, TestDispatchers()).load(0, 100, PassControl())

        assertEquals(4, result.readsUsed)
        assertEquals(0, result.failed)
        assertEquals(LoadStop.Completed, result.stop)
        assertEquals(setOf("doc"), cache.done)
    }

    @Test
    fun retriesDoNotExceedReadLimit() = runTest {
        val cache = TestScanCache().apply {
            pending += ManifestObject("doc", null, "doc", "document", 3)
        }
        val firestore = TestFirestore().apply {
            failReads = 100
            readError = DataError.ReadError
        }

        val result = DocumentLoader(firestore, cache, TestDispatchers()).load(0, 2, PassControl())

        assertEquals(LoadStop.LimitReached, result.stop)
        assertEquals(2, result.readsUsed)
    }

    @Test
    fun fiveConsecutiveFailuresStopTheLoader() = runTest {
        val cache = TestScanCache().apply {
            repeat(5) { pending += ManifestObject("doc$it", null, "doc$it", "document", 3) }
        }
        val firestore = TestFirestore().apply { failReads = 100 }

        val result = DocumentLoader(firestore, cache, TestDispatchers()).load(0, 100, PassControl())

        assertEquals(LoadStop.SuspectedLimit, result.stop)
        assertEquals(15, result.readsUsed)
        assertEquals(5, result.failed)
    }

    @Test
    fun quotaStopsImmediately() = runTest {
        val cache = TestScanCache().apply {
            pending += ManifestObject("doc", null, "doc", "document", 3)
        }
        val firestore = TestFirestore().apply {
            failReads = 1
            readError = DataError.QuotaExceeded
        }

        val result = DocumentLoader(firestore, cache, TestDispatchers()).load(0, 100, PassControl())

        assertEquals(LoadStop.SuspectedLimit, result.stop)
        assertEquals(1, result.readsUsed)
    }

    @Test
    fun permissionDeniedStopsImmediately() = runTest {
        val cache = TestScanCache().apply {
            pending += ManifestObject("doc", null, "doc", "document", 3)
        }
        val firestore = TestFirestore().apply {
            failReads = 1
            readError = DataError.PermissionDenied
        }

        val result = DocumentLoader(firestore, cache, TestDispatchers()).load(0, 100, PassControl())

        assertEquals(LoadStop.PermissionDenied, result.stop)
        assertEquals(1, result.readsUsed)
    }
}
