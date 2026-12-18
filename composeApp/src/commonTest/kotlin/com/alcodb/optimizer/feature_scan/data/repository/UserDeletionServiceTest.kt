package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.data.models.CalendarData
import com.alcodb.optimizer.common.domain.utils.Dispatchers
import com.alcodb.optimizer.common.domain.utils.EmptyResult
import com.alcodb.optimizer.common.domain.utils.EmptySuccessResult
import com.alcodb.optimizer.common.domain.utils.Error
import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.data.datasource.ScanDataSource
import com.alcodb.optimizer.feature_scan.domain.models.InactiveUser
import com.alcodb.optimizer.feature_scan.domain.utils.ScanError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

import com.alcodb.optimizer.common.data.datasource.AuthUserRecord
import com.alcodb.optimizer.common.data.datasource.FirestoreDocumentDataSource
import com.alcodb.optimizer.common.data.datasource.FirestoreFieldDataSource
import com.alcodb.optimizer.common.domain.utils.DataError
import com.alcodb.optimizer.feature_scan.domain.models.CachedDay
import com.alcodb.optimizer.feature_scan.domain.models.CachedDocument
import com.alcodb.optimizer.feature_scan.domain.models.CachedRegistryUser
import com.alcodb.optimizer.feature_scan.domain.models.LogicalUser
import com.alcodb.optimizer.feature_scan.domain.models.UserCalendarSummary
import com.alcodb.optimizer.feature_scan.domain.repository.CacheMirrorRepository
import com.alcodb.optimizer.feature_scan.domain.repository.CacheProjectionRepository

class UserDeletionServiceTest {
    @Test
    fun partialDeletionReturnsFailedUsersAndKeepsThemInStorage() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scanDataSource = FakeScanDataSource(failUserId = "bad")
        val state = ScanStateStore()
        val stateJson = Json { ignoreUnknownKeys = true; prettyPrint = true }
        val service = UserDeletionService(
            scanDataSource = scanDataSource,
            firestore = FakeFirestore(failUser = "bad"),
            firestoreFields = FakeFirestore(),
            cache = FakeCache(),
            cacheMirror = FakeCache(),
            dispatchers = TestDispatchers(dispatcher),
            state = state,
            backups = BackupService(scanDataSource, FakeFirestore(), FakeCache(), FakeCache(), TestDispatchers(dispatcher), stateJson),
            json = stateJson,
        )
        state.inactiveUsers = listOf(user("good-1"), user("bad"), user("good-2"))

        val result = service.deleteAllInactiveUsers()

        assertTrue(result is Result.Success)
        val data = result.data
        assertEquals(2, data.deleted)
        assertEquals(3, data.total)
        assertEquals(listOf("bad"), data.failedUsers.map { it.id })
        assertEquals(listOf("bad"), state.inactiveUsers.map { it.id })
    }

    @Test
    fun deleteAllCreatesFullBackupForEachRegisteredUser() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val backupDir = File(System.getProperty("java.io.tmpdir"), "alcodb-backup-test-${System.nanoTime()}")
        val scanDataSource = FakeScanDataSource()
        val state = ScanStateStore()
        val stateJson = Json { ignoreUnknownKeys = true; prettyPrint = true }
        val service = UserDeletionService(
            scanDataSource = scanDataSource,
            firestore = FakeFirestore(),
            firestoreFields = FakeFirestore(),
            cache = FakeCache(),
            cacheMirror = FakeCache(),
            dispatchers = TestDispatchers(dispatcher),
            state = state,
            backups = BackupService(
                scanDataSource,
                FakeFirestore(),
                FakeCache(),
                FakeCache(),
                TestDispatchers(dispatcher),
                stateJson,
                backupDir.absolutePath,
            ),
            json = stateJson,
        )
        state.inactiveUsers = listOf(registeredUser("reg@example.com"), user("anon"))

        val result = service.deleteAllInactiveUsers()

        assertTrue(result is Result.Success)
        assertEquals(2, result.data.deleted)
        val backups = backupDir.listFiles { file -> file.name.startsWith("backup_user_reg@example.com_") }
            .orEmpty()
        assertTrue(backups.isNotEmpty())
        assertTrue(backupDir.listFiles { file -> file.name.startsWith("backup_user_anon_") }.orEmpty().isEmpty())
        backupDir.deleteRecursively()
    }

    @Test
    fun serviceCollectionsAreNotDeletedByMassOperation() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scanDataSource = FakeScanDataSource()
        val state = ScanStateStore()
        val stateJson = Json { ignoreUnknownKeys = true; prettyPrint = true }
        val service = UserDeletionService(
            scanDataSource = scanDataSource,
            firestore = FakeFirestore(),
            firestoreFields = FakeFirestore(),
            cache = FakeCache(),
            cacheMirror = FakeCache(),
            dispatchers = TestDispatchers(dispatcher),
            state = state,
            backups = BackupService(scanDataSource, FakeFirestore(), FakeCache(), FakeCache(), TestDispatchers(dispatcher), stateJson),
            json = stateJson,
        )
        state.inactiveUsers = listOf(user("users"), user("good"))

        val result = service.deleteAllInactiveUsers()

        assertTrue(result is Result.Success)
        assertEquals(1, result.data.total)
        assertEquals(1, result.data.deleted)
        assertEquals(listOf("users"), state.inactiveUsers.map { it.id })
    }

    @Test
    fun singleDeleteRefusesServiceCollection() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scanDataSource = FakeScanDataSource()
        val state = ScanStateStore()
        val stateJson = Json { ignoreUnknownKeys = true; prettyPrint = true }
        val service = UserDeletionService(
            scanDataSource = scanDataSource,
            firestore = FakeFirestore(),
            firestoreFields = FakeFirestore(),
            cache = FakeCache(),
            cacheMirror = FakeCache(),
            dispatchers = TestDispatchers(dispatcher),
            state = state,
            backups = BackupService(scanDataSource, FakeFirestore(), FakeCache(), FakeCache(), TestDispatchers(dispatcher), stateJson),
            json = stateJson,
        )
        state.inactiveUsers = listOf(user("users"))

        val result = service.deleteUser("users", isAnonymous = false)

        assertTrue(result is Result.Error)
        assertEquals(ScanError.FailedToDeleteUser, result.error)
        assertEquals(emptyList(), scanDataSource.deletedCollections)
    }

    private class FakeScanDataSource(
        private val failUserId: String? = null,
    ) : ScanDataSource {
        val deletedCollections = mutableListOf<String>()

        override suspend fun getAllCollections(): Result<List<String>, Error> =
            Result.Success(emptyList())

        override suspend fun listCollectionDocumentIds(collection: String): Result<List<String>, Error> =
            Result.Success(emptyList())

        override suspend fun getUserDates(userId: String): Result<CalendarData, Error> =
            Result.Success(emptyMap())

        override suspend fun deleteUserCollection(userId: String): EmptyResult<Error> {
            if (userId == failUserId) return Result.Error(ScanError.FailedToDeleteUser)
            deletedCollections += userId
            return EmptySuccessResult
        }

        override suspend fun removeUserFromGlobalRegistry(userEmail: String): EmptyResult<Error> =
            EmptySuccessResult

        override suspend fun deleteAuthUser(userId: String): EmptyResult<Error> = EmptySuccessResult

        override suspend fun deleteAuthUserByEmail(email: String): EmptyResult<Error> =
            EmptySuccessResult

        override suspend fun restoreUserDates(
            userId: String,
            dates: Map<String, Any?>,
        ): EmptyResult<Error> = EmptySuccessResult

        override suspend fun restoreUserRegistryData(
            email: String,
            data: Map<String, Any?>,
        ): EmptyResult<Error> = EmptySuccessResult

        override suspend fun getRegistryUserIds(): Result<List<String>, Error> =
            Result.Success(emptyList())

        override suspend fun getRegistryUserData(email: String): Result<Map<String, Any>?, Error> =
            Result.Success(null)

        override suspend fun listAllAuthUsers(): Result<List<String>, Error> =
            Result.Success(emptyList())

        override suspend fun listAllAuthUserRecords(): Result<List<AuthUserRecord>, Error> =
            Result.Success(emptyList())

        override fun getReadCount(): Long = 0L
    }

    private class TestDispatchers(
        dispatcher: CoroutineDispatcher,
    ) : Dispatchers {
        override val main: CoroutineDispatcher = dispatcher
        override val io: CoroutineDispatcher = dispatcher
        override val default: CoroutineDispatcher = dispatcher
        override val unconfined: CoroutineDispatcher = dispatcher
    }

    private companion object {
        fun user(id: String) = InactiveUser(
            id = id,
            isAnonymous = true,
            lastDrinkDate = 0L,
            allDates = emptyMap(),
            totalDays = 0,
            drinkDays = 0,
        )

        fun registeredUser(id: String) = InactiveUser(
            id = id,
            isAnonymous = false,
            lastDrinkDate = 0L,
            allDates = emptyMap(),
            totalDays = 0,
            drinkDays = 0,
        )
    }
}


private class FakeFirestore(
    private val failUser: String? = null,
) : FirestoreDocumentDataSource, FirestoreFieldDataSource {
    override suspend fun listCollections(): Result<List<String>, Error> = Result.Success(emptyList())
    override suspend fun listDocumentsByPath(collectionPath: String): Result<List<String>, Error> =
        Result.Success(emptyList())

    override suspend fun listSubcollections(documentPath: String): Result<List<String>, Error> =
        Result.Success(emptyList())

    override suspend fun getDocumentByPath(path: String): Result<Map<String, Any>?, Error> =
        Result.Success(null)

    override suspend fun deleteDocumentByPath(path: String): EmptyResult<Error> = EmptySuccessResult
    override suspend fun deleteDocumentSubtree(path: String): EmptyResult<Error> =
        if (failUser != null && path.endsWith("/$failUser")) {
            Result.Error(DataError.DeleteError)
        } else {
            EmptySuccessResult
        }
    override suspend fun deleteField(path: String, field: String): EmptyResult<Error> = EmptySuccessResult
    override suspend fun listDocuments(collection: String): Result<List<String>, Error> =
        Result.Success(emptyList())

    override suspend fun getDocument(
        collection: String,
        document: String,
    ): Result<Map<String, Any>?, Error> = Result.Success(null)

    override suspend fun deleteDocument(collection: String, document: String): EmptyResult<Error> =
        EmptySuccessResult

    override suspend fun deleteCollectionRecursive(collection: String): EmptyResult<Error> =
        EmptySuccessResult

    override suspend fun setDocumentMerge(
        collection: String,
        document: String,
        data: Map<String, Any?>,
    ): EmptyResult<Error> = EmptySuccessResult

    override fun initialize(firebaseConfigPath: String): EmptyResult<Error> = EmptySuccessResult
    override fun isInitialized(): Boolean = true
    override fun getReadCount(): Long = 0L
    override fun resetReadCount() = Unit
}

private class FakeCache : CacheProjectionRepository, CacheMirrorRepository {
    override suspend fun document(path: String): Result<CachedDocument?, Error> =
        Result.Success(null)

    override suspend fun saveDocument(
        path: String,
        payload: String,
        sizeBytes: Int,
    ): EmptyResult<Error> = EmptySuccessResult

    override suspend fun saveDocumentMetadata(path: String, sizeBytes: Int): EmptyResult<Error> =
        EmptySuccessResult

    override suspend fun deleteDocumentByPath(path: String): EmptyResult<Error> = EmptySuccessResult
    override suspend fun deleteDocumentSubtree(path: String): EmptyResult<Error> = EmptySuccessResult
    override suspend fun projectDocument(path: String, payload: String): EmptyResult<Error> =
        EmptySuccessResult

    override suspend fun daysForUser(userId: String): Result<List<CachedDay>, Error> =
        Result.Success(emptyList())

    override suspend fun userIdsWithDays(): Result<List<String>, Error> = Result.Success(emptyList())
    override suspend fun summaries(): Result<List<UserCalendarSummary>, Error> =
        Result.Success(emptyList())

    override suspend fun dayRecordCount(): Result<Int, Error> = Result.Success(0)
    override suspend fun logicalUsers(): Result<List<LogicalUser>, Error> = Result.Success(emptyList())
    override suspend fun registryUser(email: String): Result<CachedRegistryUser?, Error> =
        Result.Success(null)

    override suspend fun saveRegistryUser(user: CachedRegistryUser): EmptyResult<Error> =
        EmptySuccessResult

    override suspend fun documentsUnder(prefix: String): Result<List<CachedDocument>, Error> =
        Result.Success(emptyList())

    override suspend fun deleteRegistryUser(email: String): EmptyResult<Error> = EmptySuccessResult

    override suspend fun deleteUserData(
        userId: String,
        email: String?,
        uid: String?,
    ): EmptyResult<Error> = EmptySuccessResult
}
