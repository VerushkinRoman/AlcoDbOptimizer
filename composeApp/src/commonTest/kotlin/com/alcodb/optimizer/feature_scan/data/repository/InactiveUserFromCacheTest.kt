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

    private fun day(user: String, epoch: Long, drinkType: String?) = CachedDay(
        documentPath = "users/$user/data/Dates",
        logicalUserId = user,
        dayKey = "day",
        epochDay = epoch,
        drinkType = drinkType,
        drinkingPlace = null,
        sourcePriority = 2,
    )
}
