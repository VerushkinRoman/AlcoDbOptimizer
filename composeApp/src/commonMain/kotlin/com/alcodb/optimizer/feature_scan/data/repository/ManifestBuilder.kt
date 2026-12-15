package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.data.datasource.FirestoreDocumentDataSource
import com.alcodb.optimizer.common.domain.utils.Dispatchers
import com.alcodb.optimizer.common.domain.utils.EmptyResult
import com.alcodb.optimizer.common.domain.utils.Error
import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.domain.models.ManifestObject
import com.alcodb.optimizer.feature_scan.domain.repository.ScanCacheRepository
import kotlin.time.Clock
import kotlinx.coroutines.withContext

internal enum class WalkOutcome {
    Complete,
    Stopped,
    Paused,
}

/**
 * Строит манифест структуры базы: коллекции, документы и подколлекции.
 * Обход идёт очередью объектов-коллекций в локальной базе, поэтому его можно
 * остановить, поставить на паузу и продолжить с того же места. Payload
 * документов не читается, поэтому манифест не расходует лимит чтений.
 */
internal class ManifestBuilder(
    private val firestore: FirestoreDocumentDataSource,
    private val cache: ScanCacheRepository,
    private val dispatchers: Dispatchers,
) {
    suspend fun walk(control: PassControl): Result<WalkOutcome, Error> =
        withContext(dispatchers.io) {
            val roots = when (val result = firestore.listCollections()) {
                is Result.Error -> {
                    println("[Manifest] listCollections failed: ${result.error}")
                    return@withContext result
                }
                is Result.Success -> result.data
            }
            println("[Manifest] roots: ${roots.size}")
            for (root in roots) {
                val inserted = cache.addManifestObject(
                    ManifestObject(
                        path = root,
                        parentPath = null,
                        name = root,
                        kind = KIND_COLLECTION,
                        priority = PRIORITY_COLLECTION,
                    ),
                )
                if (inserted is Result.Error) return@withContext inserted
            }

            while (true) {
                when (control.state) {
                    PassControlState.StopRequested -> return@withContext Result.Success(WalkOutcome.Stopped)
                    PassControlState.PauseRequested -> return@withContext Result.Success(WalkOutcome.Paused)
                    PassControlState.Running -> Unit
                }
                val next = when (val result = cache.nextPendingCollection()) {
                    is Result.Error -> return@withContext result
                    is Result.Success -> result.data
                } ?: break
                val processed = processCollection(next)
                if (processed is Result.Error) {
                    println("[Manifest] collection '${next.path}' failed: ${processed.error}")
                    return@withContext processed
                }
            }

            val ready = cache.markManifestReady(Clock.System.now().toEpochMilliseconds())
            if (ready is Result.Error) {
                return@withContext ready
            }
            Result.Success(WalkOutcome.Complete)
        }

    private suspend fun processCollection(collection: ManifestObject): EmptyResult<Error> {
        val documents = when (val result = firestore.listDocumentsByPath(collection.path)) {
            is Result.Error -> return result
            is Result.Success -> result.data
        }
        for (document in documents) {
            val documentPath = "${collection.path}/$document"
            val documentResult = cache.addManifestObject(
                ManifestObject(
                    path = documentPath,
                    parentPath = collection.path,
                    name = document,
                    kind = KIND_DOCUMENT,
                    priority = priorityFor(documentPath),
                ),
            )
            if (documentResult is Result.Error) return documentResult

            val subcollections = when (val result = firestore.listSubcollections(documentPath)) {
                is Result.Error -> return result
                is Result.Success -> result.data
            }
            for (subcollectionPath in subcollections) {
                val subcollectionResult = cache.addManifestObject(
                    ManifestObject(
                        path = subcollectionPath,
                        parentPath = documentPath,
                        name = subcollectionPath.substringAfterLast('/'),
                        kind = KIND_COLLECTION,
                        priority = PRIORITY_COLLECTION,
                    ),
                )
                if (subcollectionResult is Result.Error) return subcollectionResult
            }
        }
        return cache.markCollectionDone(
            path = collection.path,
            at = Clock.System.now().toEpochMilliseconds(),
        )
    }

    private fun priorityFor(path: String): Int {
        val segments = path.split('/')
        val name = segments.last()
        return when {
            name == DOCUMENT_DATES -> PRIORITY_CALENDAR
            path == REGISTRY_PATH || segments.firstOrNull() == COLLECTION_EMAIL_INDEX ->
                PRIORITY_REGISTRY
            isProfileOrSettings(segments) -> PRIORITY_USER
            else -> PRIORITY_REST
        }
    }

    private fun isProfileOrSettings(segments: List<String>): Boolean {
        val isUserPath = segments.firstOrNull() == COLLECTION_USERS ||
            segments.firstOrNull() == COLLECTION_ANONYMOUS
        if (!isUserPath) return false
        return segments.size == 2 ||
            (segments.size >= 4 && segments[2] == SUBC0LLECTION_SETTINGS)
    }

    private companion object {
        const val COLLECTION_USERS = "users"
        const val COLLECTION_ANONYMOUS = "anonymous_user"
        const val COLLECTION_EMAIL_INDEX = "email_index"
        const val SUBC0LLECTION_SETTINGS = "settings"
        const val DOCUMENT_DATES = "Dates"
        const val REGISTRY_PATH = "Collection_of_all_users/Users"
        const val KIND_COLLECTION = "collection"
        const val KIND_DOCUMENT = "document"
        const val PRIORITY_CALENDAR = 0
        const val PRIORITY_REGISTRY = 1
        const val PRIORITY_USER = 2
        const val PRIORITY_REST = 3
        const val PRIORITY_COLLECTION = 10
    }
}
