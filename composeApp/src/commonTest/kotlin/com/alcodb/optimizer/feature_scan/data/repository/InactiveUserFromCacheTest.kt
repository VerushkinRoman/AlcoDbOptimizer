package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.domain.models.CachedDay
import com.alcodb.optimizer.feature_scan.domain.models.LogicalUser
import com.alcodb.optimizer.feature_scan.testing.TestScanCache
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

class InactiveUserFromCacheTest {
    private val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toEpochDays()

    @Test
    fun anonymousBeyondThresholdIsInactive() = runTest {
        val cache = TestScanCache().apply {
            logical += LogicalUser("anon", "anon", null, true, false, true)
            days += day("anon", today - 200, "beer")
        }

        val users = InactiveUserReader(cache, InactiveUserDetector()).read()

        assertTrue(users is Result.Success)
        assertEquals(listOf("anon"), users.data.map { it.id })
    }

    @Test
    fun anonymousWithinThresholdIsActive() = runTest {
        val cache = TestScanCache().apply {
            logical += LogicalUser("anon", "anon", null, true, false, true)
            days += day("anon", today - 100, "beer")
        }

        val users = InactiveUserReader(cache, InactiveUserDetector()).read()

        assertTrue(users is Result.Success)
        assertTrue(users.data.isEmpty())
    }

    @Test
    fun emptyCalendarIsInactive() = runTest {
        val cache = TestScanCache().apply {
            logical += LogicalUser("empty", "empty", null, true, false, true)
        }

        val users = InactiveUserReader(cache, InactiveUserDetector()).read()

        assertTrue(users is Result.Success)
        assertEquals(listOf("empty"), users.data.map { it.id })
    }

    @Test
    fun registeredUsesLongerThreshold() = runTest {
        val cache = TestScanCache().apply {
            logical += LogicalUser("a@b.com", "uid", "a@b.com", false, true, true)
            days += day("a@b.com", today - 600, "wine")
        }

        val users = InactiveUserReader(cache, InactiveUserDetector()).read()

        assertTrue(users is Result.Success)
        assertTrue(users.data.isEmpty())
    }

    @Test
    fun dayConflictUsesHigherSourcePriority() = runTest {
        val cache = TestScanCache().apply {
            logical += LogicalUser("anon", "anon", null, true, false, true)
            // Новая схема (приоритет 2) старше legacy (приоритет 0) по дате,
            // но при конфликте ключа дня должна выбираться именно она.
            days += day("anon", today - 200, "Full", priority = 2, key = "same")
            days += day("anon", today - 100, "Full", priority = 0, key = "same")
        }

        val users = InactiveUserReader(cache, InactiveUserDetector()).read()

        assertTrue(users is Result.Success)
        assertEquals(1, users.data.size)
        assertEquals(today - 200, users.data.single().lastDrinkDate)
    }

    private fun day(
        user: String,
        epoch: Long,
        drinkType: String?,
        priority: Int = 2,
        key: String = "day",
    ) = CachedDay(
        documentPath = "users/$user/data/Dates",
        logicalUserId = user,
        dayKey = key,
        epochDay = epoch,
        drinkType = drinkType,
        drinkingPlace = null,
        sourcePriority = priority,
    )
}
