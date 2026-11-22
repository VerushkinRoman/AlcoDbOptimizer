package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.data.datasource.FirestoreDocumentDataSource
import com.alcodb.optimizer.common.domain.utils.Dispatchers
import com.alcodb.optimizer.common.domain.utils.EmptyResult
import com.alcodb.optimizer.common.domain.utils.Error
import com.alcodb.optimizer.common.domain.utils.EmptySuccessResult
import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.domain.models.ManifestObject
import com.alcodb.optimizer.feature_scan.domain.repository.ScanCacheRepository
import kotlin.time.Clock
import kotlinx.coroutines.withContext

/**
 * Строит манифест структуры базы: коллекции, документы и подколлекции.
 * Payload документов не читается, поэтому манифест не расходует лимит чтений.
 */
internal class ManifestBuilder(
    private val firestore: FirestoreDocumentDataSource,
    private val cache: ScanCacheRepository,
    private val dispatchers: Dispatchers,
) {
    suspend fun build(): EmptyResult<Error> = withContext(dispatchers.io) {
        val roots = when (val result = firestore.listCollections()) {
            is Result.Error -> return@withContext result
            is Result.Success -> result.data
        }
        for (root in roots) {
            val collectionResult = cache.addManifestObject(
                ManifestObject(
                    path = root,
                    parentPath = null,
                    name = root,
                    kind = KIND_COLLECTION,
                    priority = PRIORITY_COLLECTION,
                ),
            )
            if (collectionResult is Result.Error) return@withContext collectionResult

            val walked = walkCollection(root)
            if (walked is Result.Error) return@withContext walked
        }
        cache.markManifestReady(Clock.System.now().toEpochMilliseconds())
    }

    private suspend fun walkCollection(collectionPath: String): EmptyResult<Error> {
        val documents = when (val result = firestore.listDocumentsByPath(collectionPath)) {
            is Result.Error -> return result
            is Result.Success -> result.data
        }
        for (document in documents) {
            val documentPath = "$collectionPath/$document"
            val documentResult = cache.addManifestObject(
                ManifestObject(
                    path = documentPath,
                    parentPath = collectionPath,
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
            for (subcollection in subcollections) {
                val subcollectionPath = "$documentPath/$subcollection"
                val subcollectionResult = cache.addManifestObject(
                    ManifestObject(
                        path = subcollectionPath,
                        parentPath = documentPath,
                        name = subcollection.substringAfterLast('/'),
                        kind = KIND_COLLECTION,
                        priority = PRIORITY_COLLECTION,
                    ),
                )
                if (subcollectionResult is Result.Error) return subcollectionResult

                val walked = walkCollection(subcollectionPath)
                if (walked is Result.Error) return walked
            }
        }
        return EmptySuccessResult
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
