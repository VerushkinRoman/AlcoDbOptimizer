package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.domain.utils.DataError
import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.domain.models.CachePassState
import com.alcodb.optimizer.feature_scan.domain.models.CacheProgress
import com.alcodb.optimizer.feature_scan.domain.models.ManifestObject
import com.alcodb.optimizer.feature_scan.testing.TestDispatchers
import com.alcodb.optimizer.feature_scan.testing.TestFirestore
import com.alcodb.optimizer.feature_scan.testing.TestFirestoreDataSource
import com.alcodb.optimizer.feature_scan.testing.TestLocalStorageDataSource
import com.alcodb.optimizer.feature_scan.testing.TestScanCache
import com.alcodb.optimizer.feature_scan.testing.TestScanDataSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScanRunnerTest {
    private fun runner(
        cache: TestScanCache,
        firestore: TestFirestore,
        local: TestLocalStorageDataSource = TestLocalStorageDataSource(),
        state: ScanStateStore = ScanStateStore(),
    ): ScanRunner {
        val dispatchers = TestDispatchers()
        return ScanRunner(
            cache = cache,
            manifest = ManifestBuilder(firestore, cache, dispatchers),
            loader = DocumentLoader(firestore, cache, dispatchers),
            firestoreDataSource = firestore,
            localStorageDataSource = local,
            dispatchers = dispatchers,
            state = state,
            inactiveReader = InactiveUserReader(cache, InactiveUserDetector()),
        )
    }

    @Test
    fun stopDuringActivePassFinishesPassOnlyAfterWalkStops() = runTest {
        val cache = TestScanCache()
        val started = CompletableDeferred<Unit>()
        val block = CompletableDeferred<Unit>()
        val firestore = TestFirestore().apply {
            collections = listOf("users")
            documentsByPath = mapOf("users" to emptyList())
            listCollectionsStarted = started
            listCollectionsBlock = block
        }
        val state = ScanStateStore()
        val runner = runner(cache, firestore, state = state)

        val job = async { runner.startScan(maxReads = 100) }
        started.await()
        runner.stopScan()
        assertEquals(emptyList(), cache.finishPassCalls)
        block.complete(Unit)
        val result = job.await()

        assertTrue(result is Result.Error)
        assertEquals(listOf(CachePassState.Stopped), cache.finishPassCalls)
        assertTrue(!state.progress.isScanning)
    }

    @Test
    fun openPassErrorStopsScan() = runTest {
        val cache = TestScanCache().apply { openPassError = DataError.WriteError }
        val runner = runner(cache, TestFirestore())

        val result = runner.startScan(maxReads = 100)

        assertTrue(result is Result.Error)
        assertTrue(cache.finishPassCalls.isEmpty())
    }

    @Test
    fun repeatedStopIsSafe() = runTest {
        val cache = TestScanCache()
        val runner = runner(cache, TestFirestore())

        val first = runner.stopScan()
        val second = runner.stopScan()

        assertTrue(first is Result.Success)
        assertTrue(second is Result.Success)
        assertEquals(listOf(CachePassState.Stopped, CachePassState.Stopped), cache.finishPassCalls)
    }

    @Test
    fun resetCounterKeepsCacheAndManifest() = runTest {
        val cache = TestScanCache().apply {
            manifest += ManifestObject("users/u1/data/Dates", null, "Dates", "document", 0)
            done += "users/u1/data/Dates"
        }
        val state = ScanStateStore()
        val runner = runner(cache, TestFirestore(), state = state)

        val result = runner.resetCounter()

        assertTrue(result is Result.Success)
        assertEquals(0, cache.resetCount)
        assertEquals(1, cache.manifest.size)
        assertEquals(setOf("users/u1/data/Dates"), cache.done)
        assertEquals(1, state.progress.collectionsTotal)
        assertEquals(1, state.progress.collectionsProcessed)
    }

    @Test
    fun progressUsesDocumentCounters() = runTest {
        val cache = TestScanCache().apply {
            progressValue = CacheProgress(documentsTotal = 10, calendarsTotal = 2, calendarsDone = 1)
            done += setOf("a", "b", "c", "d")
        }
        val dispatchers = TestDispatchers()
        val firestore = TestFirestore()
        val repository = ScanRepositoryImpl(
            scanDataSource = TestScanDataSource(),
            firestoreDataSource = TestFirestoreDataSource(firestore),
            localStorageDataSource = TestLocalStorageDataSource(),
            cacheRepository = cache,
            dispatchers = dispatchers,
            manifest = ManifestBuilder(firestore, cache, dispatchers),
            loader = DocumentLoader(firestore, cache, dispatchers),
        )

        val progress = repository.getScanProgress().first()

        assertEquals(10, progress.collectionsTotal)
        assertEquals(4, progress.collectionsProcessed)
    }
}
