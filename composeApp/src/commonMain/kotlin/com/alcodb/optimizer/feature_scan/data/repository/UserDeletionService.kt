package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.data.datasource.FirestoreDocumentDataSource
import com.alcodb.optimizer.common.data.datasource.FirestoreFieldDataSource
import com.alcodb.optimizer.common.data.datasource.ServiceCollections
import com.alcodb.optimizer.common.domain.utils.Dispatchers
import com.alcodb.optimizer.common.domain.utils.EmptyResult
import com.alcodb.optimizer.common.domain.utils.EmptySuccessResult
import com.alcodb.optimizer.common.domain.utils.Error
import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.common.domain.utils.getOrNull
import com.alcodb.optimizer.common.utils.getBackupDir
import com.alcodb.optimizer.feature_scan.data.datasource.ScanDataSource
import com.alcodb.optimizer.feature_scan.domain.models.DeleteAllResult
import com.alcodb.optimizer.feature_scan.domain.models.InactiveUser
import com.alcodb.optimizer.feature_scan.domain.repository.CacheMirrorRepository
import com.alcodb.optimizer.feature_scan.domain.repository.CacheProjectionRepository
import com.alcodb.optimizer.feature_scan.domain.utils.ScanError
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import kotlin.time.Clock

/**
 * Удаление коллекций, auth-записей и записей реестра с бэкапом.
 * Сначала выполняются все удалённые шаги, затем — write-through кэша.
 */
internal class UserDeletionService(
    private val scanDataSource: ScanDataSource,
    private val firestore: FirestoreDocumentDataSource,
    private val firestoreFields: FirestoreFieldDataSource,
    private val cache: CacheProjectionRepository,
    private val cacheMirror: CacheMirrorRepository,
    private val dispatchers: Dispatchers,
    private val state: ScanStateStore,
    private val backups: BackupService,
    private val json: Json,
) {
    suspend fun deleteAllInactiveUsers(): Result<DeleteAllResult, Error> =
        withContext(dispatchers.io) {
            try {
                val users = state.inactiveUsers.filterNot { ServiceCollections.isService(it.id) }
                if (users.isEmpty()) {
                    return@withContext Result.Success(
                        DeleteAllResult(deleted = 0, total = 0, failedUsers = emptyList()),
                    )
                }

                val total = users.size
                state.deletionProgress = 0 to total
                var deleted = 0
                val deletedIds = mutableSetOf<String>()
                val failedUsers = mutableListOf<InactiveUser>()

                for ((index, user) in users.withIndex()) {
                    val backupFailed = if (!user.isAnonymous) {
                        when (val backup = backups.writeUser(user)) {
                            is Result.Error -> {
                                failedUsers += user
                                println("[Delete] Backup failed for ${user.id}: ${backup.error}")
                                true
                            }
                            is Result.Success -> false
                        }
                    } else {
                        false
                    }
                    if (!backupFailed) {
                        when (val deleteResult = deleteRemoteUser(user.id, user.isAnonymous)) {
                            is Result.Success -> {
                                deleted++
                                deletedIds += user.id
                            }
                            is Result.Error -> {
                                failedUsers += user
                                println("[Delete] Failed to delete ${user.id}: ${deleteResult.error}")
                            }
                        }
                    }
                    state.deletionProgress = (index + 1) to total
                    delay(100)
                }

                val remainingUsers = state.inactiveUsers.filterNot { it.id in deletedIds }
                state.inactiveUsers = remainingUsers
                state.deletionProgress = 0 to 0

                Result.Success(
                    DeleteAllResult(
                        deleted = deleted,
                        total = total,
                        failedUsers = failedUsers,
                    ),
                )
            } catch (e: Exception) {
                println("[Delete] deleteAllInactiveUsers ERROR: ${e.message}")
                e.printStackTrace()
                state.deletionProgress = 0 to 0
                Result.Error(ScanError.FailedToDeleteUser)
            }
        }

    suspend fun exportFailedUsers(users: List<InactiveUser>): Result<String, Error> =
        withContext(dispatchers.io) {
            try {
                val directory = File(getBackupDir()).apply { mkdirs() }
                val file = File(
                    directory,
                    "failed_users_${Clock.System.now().toEpochMilliseconds()}.csv",
                )
                file.writeText(buildFailedUsersCsv(users))
                Result.Success(file.absolutePath)
            } catch (e: Exception) {
                println("[Delete] exportFailedUsers ERROR: ${e.message}")
                Result.Error(ScanError.FailedToExportUsers)
            }
        }

    suspend fun deleteUser(userId: String, isAnonymous: Boolean): EmptyResult<Error> =
        withContext(dispatchers.io) {
            if (ServiceCollections.isService(userId)) {
                println("[Delete] Refusing to delete service collection: $userId")
                return@withContext Result.Error(ScanError.FailedToDeleteUser)
            }
            try {
                val users = state.inactiveUsers
                val user = users.find { it.id == userId }
                if (user != null && !user.isAnonymous) {
                    val backup = backups.writeUser(user)
                    if (backup is Result.Error) return@withContext backup
                }

                val deleteResult = deleteRemoteUser(userId, isAnonymous)
                if (deleteResult is Result.Error) {
                    return@withContext Result.Error(ScanError.FailedToDeleteUser)
                }
                state.inactiveUsers = users.filter { it.id != userId }

                EmptySuccessResult
            } catch (e: Exception) {
                println("[Delete] deleteUser($userId) ERROR: ${e.message}")
                e.printStackTrace()
                Result.Error(ScanError.FailedToDeleteUser)
            }
        }

    private suspend fun deleteRemoteUser(userId: String, isAnonymous: Boolean): EmptyResult<Error> {
        val logical = cache.logicalUsers().getOrNull()
            ?.firstOrNull { it.id == userId || it.uid == userId || it.email == userId }
        val uid = logical?.uid ?: userId.takeIf { isAnonymous }
        val emails = linkedSetOf<String>()
        logical?.email?.takeIf { it.isNotBlank() }?.let(emails::add)
        if (!isAnonymous && userId.contains('@')) emails += userId
        if (uid != null) emails += avatarVersionEmails(uid)

        if (uid != null && isAllowedServiceDocument("${if (isAnonymous) "anonymous_user" else "users"}/$uid")) {
            val result = firestore.deleteDocumentSubtree(
                "${if (isAnonymous) "anonymous_user" else "users"}/$uid",
            )
            if (result is Result.Error) return result
        }
        if (uid != null && isAllowedServiceDocument("Avatars/$uid")) {
            val result = firestore.deleteDocumentSubtree("Avatars/$uid")
            if (result is Result.Error) return result
        }
        if (uid != null && isAllowedServiceDocument("AvatarLarge/$uid")) {
            val result = firestore.deleteDocumentSubtree("AvatarLarge/$uid")
            if (result is Result.Error) return result
        }
        if (uid != null && isAllowedServiceDocument(AVATAR_VERSIONS_PATH)) {
            val result = firestoreFields.deleteField(AVATAR_VERSIONS_PATH, uid)
            if (result is Result.Error) return result
        }

        for (email in emails) {
            if (isAllowedServiceDocument("email_index/$email")) {
                val result = firestore.deleteDocumentSubtree("email_index/$email")
                if (result is Result.Error) return result
            }
            val collectionResult = scanDataSource.deleteUserCollection(email)
            if (collectionResult is Result.Error) return collectionResult
            val registryResult = scanDataSource.removeUserFromGlobalRegistry(email)
            if (registryResult is Result.Error) return registryResult
            val authResult = scanDataSource.deleteAuthUserByEmail(email)
            if (authResult is Result.Error) return authResult
        }

        if (isAnonymous && uid != null) {
            val result = scanDataSource.deleteAuthUser(uid)
            if (result is Result.Error) return result
        } else if (emails.isEmpty() && uid != null) {
            val result = scanDataSource.deleteAuthUser(uid)
            if (result is Result.Error) return result
        }

        val cacheResult = cache.deleteUserData(
            userId = logical?.id ?: userId,
            email = emails.firstOrNull(),
            uid = uid,
        )
        if (cacheResult is Result.Error) return cacheResult
        if (uid != null) {
            cacheMirror.deleteDocumentSubtree("Avatars/$uid")
            cacheMirror.deleteDocumentSubtree("AvatarLarge/$uid")
        }
        for (email in emails) {
            cacheMirror.deleteDocumentByPath("email_index/$email")
        }
        return EmptySuccessResult
    }

    private suspend fun avatarVersionEmails(uid: String): Set<String> {
        val payload = cacheMirror.document(AVATAR_VERSIONS_PATH).getOrNull()?.payload ?: return emptySet()
        return runCatching {
            val root = json.parseToJsonElement(payload) as? JsonObject ?: return emptySet()
            collectEmails(root[uid])
        }.getOrDefault(emptySet())
    }

    private fun collectEmails(element: JsonElement?): Set<String> = when (element) {
        null, is JsonNull -> emptySet()
        is JsonPrimitive -> setOfNotNull(
            element.content.takeIf { element.isString && it.contains('@') && !it.contains(' ') },
        )
        is JsonArray -> element.flatMap(::collectEmails).toSet()
        is JsonObject -> element.values.flatMap(::collectEmails).toSet()
    }

    private fun isAllowedServiceDocument(path: String): Boolean {
        val parts = path.split('/')
        if (parts.size != 2 || parts[1].isBlank()) return false
        return parts[0] in ALLOWED_DOCUMENT_ROOTS
    }

    private companion object {
        const val AVATAR_VERSIONS_PATH = "Collection_of_all_users/AvatarVersions"
        val ALLOWED_DOCUMENT_ROOTS = setOf(
            "users",
            "anonymous_user",
            "email_index",
            "Avatars",
            "AvatarLarge",
            "Collection_of_all_users",
        )
    }
}

internal fun buildFailedUsersCsv(users: List<InactiveUser>): String = buildString {
    appendLine("user_id")
    users.forEach { user -> appendLine(csvCell(user.id)) }
}

private fun csvCell(value: String): String =
    if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
        "\"${value.replace("\"", "\"\"")}\""
    } else {
        value
    }
