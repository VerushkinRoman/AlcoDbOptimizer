package com.alcodb.optimizer.feature_scan.presentation.coordinators

import com.alcodb.optimizer.common.data.datasource.FirestoreDocumentDataSource
import com.alcodb.optimizer.common.domain.utils.EmptyResult
import com.alcodb.optimizer.common.domain.utils.Error
import com.alcodb.optimizer.common.domain.utils.DataError
import com.alcodb.optimizer.common.domain.utils.Result

class RemoteDocumentCopyCoordinator(
    private val firestore: FirestoreDocumentDataSource,
) {
    suspend fun searchCollections(query: String): Result<List<String>, Error> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return Result.Success(emptyList())
        return when (val result = firestore.listCollections()) {
            is Result.Error -> result
            is Result.Success -> Result.Success(
                result.data.filter { it.contains(trimmed, ignoreCase = true) },
            )
        }
    }

    suspend fun listDocuments(collection: String): Result<List<String>, Error> =
        firestore.listDocumentsByPath(collection)

    suspend fun getDocument(collection: String, document: String): Result<Map<String, Any>?, Error> =
        firestore.getDocument(collection, document)

    suspend fun copy(
        sourceCollection: String,
        sourceDocument: String,
        targetCollection: String,
        targetDocument: String,
    ): EmptyResult<Error> {
        val source = firestore.getDocument(sourceCollection, sourceDocument)
        return when (source) {
            is Result.Error -> source
            is Result.Success -> {
                val data = source.data ?: return Result.Error(DataError.ReadError)
                firestore.setDocumentMerge(targetCollection, targetDocument, data)
            }
        }
    }
}