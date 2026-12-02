package com.vishalnursery.cashmemo.ui.screens

import com.vishalnursery.cashmemo.domain.model.MemoFilter
import com.vishalnursery.cashmemo.domain.model.OrderFilter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelBadgeLogicTest {

    @Test
    fun customersBadgeTurnsOnOnlyWhenSearchOrDueFilterIsActive() {
        assertFalse(isCustomersFilterActive(searchQuery = "", filterMode = 0))
        assertFalse(isCustomersFilterActive(searchQuery = "   ", filterMode = 0))
        assertTrue(isCustomersFilterActive(searchQuery = "Mango", filterMode = 0))
        assertTrue(isCustomersFilterActive(searchQuery = "", filterMode = 1))
        assertTrue(isCustomersFilterActive(searchQuery = "Sample", filterMode = 1))
    }

    @Test
    fun plantRatesBadgeTurnsOnWhenNonAllCategorySelected() {
        assertFalse(isPlantRatesCategoryActive("All"))
        assertTrue(isPlantRatesCategoryActive("Fruit"))
        assertTrue(isPlantRatesCategoryActive("Timber"))
    }

    @Test
    fun historyBadgeReflectsOnlyCurrentlyVisibleTabFilter() {
        assertFalse(isHistoryFilterActive(page = 0, memoFilter = MemoFilter.ALL, orderFilter = OrderFilter.PENDING))
        assertTrue(isHistoryFilterActive(page = 0, memoFilter = MemoFilter.PENDING_DUE, orderFilter = OrderFilter.ALL))
        assertTrue(isHistoryFilterActive(page = 0, memoFilter = MemoFilter.PAID, orderFilter = OrderFilter.ALL))

        assertFalse(isHistoryFilterActive(page = 1, memoFilter = MemoFilter.PENDING_DUE, orderFilter = OrderFilter.ALL))
        assertTrue(isHistoryFilterActive(page = 1, memoFilter = MemoFilter.ALL, orderFilter = OrderFilter.PENDING))
        assertTrue(isHistoryFilterActive(page = 1, memoFilter = MemoFilter.ALL, orderFilter = OrderFilter.DELIVERED))
        assertTrue(isHistoryFilterActive(page = 1, memoFilter = MemoFilter.ALL, orderFilter = OrderFilter.CANCELLED))
    }
}
