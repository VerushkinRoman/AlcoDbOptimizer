package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.domain.utils.Result
import com.alcodb.optimizer.feature_scan.domain.models.CachedDay
import com.alcodb.optimizer.feature_scan.domain.models.ExpectedDay
import com.alcodb.optimizer.feature_scan.domain.models.ExpectedDrinkType
import com.alcodb.optimizer.feature_scan.domain.models.LogicalUser
import com.alcodb.optimizer.feature_scan.domain.models.LostDataSearchCriteria
import com.alcodb.optimizer.feature_scan.testing.TestDispatchers
import com.alcodb.optimizer.feature_scan.testing.TestScanCache
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LostDataSearchServiceTest {
    @Test
    fun dayConflictUsesHigherSourcePriority() = runTest {
        val expectedDate = LocalDate(2026, 1, 10)
        val otherDate = LocalDate(2025, 5, 1)
        val cache = TestScanCache().apply {
            logical += LogicalUser("u1", "u1", null, true, false, true)
            // Новая схема (приоритет 2) добавлена раньше legacy (приоритет 0):
            // поиск всё равно должен взять запись новой схемы.
            days += day("u1", "same", expectedDate.toEpochDays(), 2, "Full")
            days += day("u1", "same", otherDate.toEpochDays(), 0, "Full")
        }
        val service = LostDataSearchService(cache, TestDispatchers())

        val result = service.searchLostData(
            LostDataSearchCriteria(
                expectedDays = listOf(ExpectedDay(expectedDate, drinkType = ExpectedDrinkType.Full)),
            ),
        )

        assertTrue(result is Result.Success)
        assertTrue(result.data.collections.isNotEmpty())
        assertEquals(expectedDate, result.data.collections.single().firstDate)
    }

    private fun day(
        userId: String,
        key: String,
        epochDay: Long,
        priority: Int,
        drinkType: String,
    ) = CachedDay(
        documentPath = "users/$userId/data/Dates",
        logicalUserId = userId,
        dayKey = key,
        epochDay = epochDay,
        drinkType = drinkType,
        drinkingPlace = null,
        sourcePriority = priority,
    )
}
