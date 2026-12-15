package com.alcodb.optimizer.feature_scan.data.repository

import com.alcodb.optimizer.common.data.models.DataDayData
import com.alcodb.optimizer.feature_scan.domain.models.ExpectedDay
import com.alcodb.optimizer.feature_scan.domain.models.ExpectedDrinkType
import com.alcodb.optimizer.feature_scan.domain.models.LostDataSearchCriteria
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LostDataMatcherTest {
    private val matcher = LostDataMatcher()
    private val date = LocalDate(2026, 1, 10)

    @Test
    fun matchesExpectedDayAndDrinkType() {
        val result = matcher.match(
            collectionId = "user@example.com",
            dates = mapOf("d" to DataDayData(date.toEpochDays(), "Full")),
            criteria = LostDataSearchCriteria(
                expectedDays = listOf(ExpectedDay(date, drinkType = ExpectedDrinkType.Full)),
            ),
        )

        assertNotNull(result)
        assertEquals(1, result.drinkDays)
    }

    @Test
    fun rejectsWrongDrinkType() {
        val result = matcher.match(
            collectionId = "user@example.com",
            dates = mapOf("d" to DataDayData(date.toEpochDays(), "Half")),
            criteria = LostDataSearchCriteria(
                expectedDays = listOf(ExpectedDay(date, drinkType = ExpectedDrinkType.Full)),
            ),
        )

        assertNull(result)
    }

    @Test
    fun rejectsCalendarWithoutMarkedDays() {
        val result = matcher.match(
            collectionId = "user@example.com",
            dates = mapOf("d" to DataDayData(date.toEpochDays(), null)),
            criteria = LostDataSearchCriteria(),
        )

        assertNull(result)
    }

    @Test
    fun hugeEpochDayIsSkippedWithoutBreakingSearch() {
        val result = matcher.match(
            collectionId = "user@example.com",
            dates = mapOf(
                "bad" to DataDayData(Long.MAX_VALUE, "Full"),
                "good" to DataDayData(date.toEpochDays(), "Full"),
            ),
            criteria = LostDataSearchCriteria(
                expectedDays = listOf(ExpectedDay(date, drinkType = ExpectedDrinkType.Full)),
            ),
        )

        assertNotNull(result)
    }

    @Test
    fun dayToleranceIsApplied() {
        val result = matcher.match(
            collectionId = "user@example.com",
            dates = mapOf("d" to DataDayData(LocalDate.fromEpochDays(date.toEpochDays().toInt() + 2).toEpochDays(), "Full")),
            criteria = LostDataSearchCriteria(
                expectedDays = listOf(
                    ExpectedDay(date, exact = false, dayTolerance = 3, drinkType = ExpectedDrinkType.Full),
                ),
            ),
        )

        assertNotNull(result)
    }
}
