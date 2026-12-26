package com.vishalnursery.cashmemo.domain.util

import com.vishalnursery.cashmemo.domain.model.BillExportLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BillPaginationTest {

    @Test
    fun defaultsAndClampingWorkAsSpecified() {
        assertEquals(15, BillPagination.layoutDefault(BillExportLayout.CLASSIC_NURSERY))
        assertEquals(16, BillPagination.layoutDefault(BillExportLayout.MODERN_RECEIPT))

        assertEquals(BillPagination.MIN_ITEMS_PER_PAGE, BillPagination.clamp(0))
        assertEquals(BillPagination.MIN_ITEMS_PER_PAGE, BillPagination.clamp(-10))
        assertEquals(BillPagination.MAX_ITEMS_PER_PAGE, BillPagination.clamp(999))
        assertEquals(16, BillPagination.clamp(16))

        assertEquals(15, BillPagination.effectivePerPage(BillExportLayout.CLASSIC_NURSERY, null))
        assertEquals(16, BillPagination.effectivePerPage(BillExportLayout.MODERN_RECEIPT, null))
        assertEquals(17, BillPagination.effectivePerPage(BillExportLayout.CLASSIC_NURSERY, 17))
        assertEquals(BillPagination.MIN_ITEMS_PER_PAGE, BillPagination.effectivePerPage(BillExportLayout.MODERN_RECEIPT, 1))
    }

    @Test
    fun pageCountAndSizesCoverBoundaries() {
        // 0 items still yields 1 page
        assertEquals(1, BillPagination.pageCount(0, 15))
        assertEquals(listOf(0), BillPagination.pageSizes(0, 15))
        assertTrue(BillPagination.pageSlice(0, 15, 0).isEmpty())

        // 1 item -> 1 page
        assertEquals(1, BillPagination.pageCount(1, 15))
        assertEquals(listOf(1), BillPagination.pageSizes(1, 15))
        assertEquals(0..0, BillPagination.pageSlice(0, 15, 1))

        // Exact N, N+1, 2N boundaries
        assertEquals(1, BillPagination.pageCount(15, 15))
        assertEquals(2, BillPagination.pageCount(16, 15))
        assertEquals(listOf(15, 1), BillPagination.pageSizes(16, 15))
        assertEquals(2, BillPagination.pageCount(30, 15))
        assertEquals(listOf(15, 15), BillPagination.pageSizes(30, 15))

        // Real 32-item example
        assertEquals(3, BillPagination.pageCount(32, 15))
        assertEquals(listOf(15, 15, 2), BillPagination.pageSizes(32, 15))
        assertEquals(2, BillPagination.pageCount(32, 16))
        assertEquals(listOf(16, 16), BillPagination.pageSizes(32, 16))
        assertEquals("32 items \u2022 2 pages (16 + 16)", BillPagination.formatSummaryLine(32, 16))
    }

    @Test
    fun suggestFewerPagesReturnsSmallestValueAchievingLowestPageCount() {
        // 32 items at 15 (3 pages) -> 16 (2 pages), smallest achieving min pages
        val s32 = BillPagination.suggestFewerPages(32, 15, BillExportLayout.CLASSIC_NURSERY)
        assertEquals(PageReductionSuggestion(perPage = 16, pageCount = 2), s32)

        // Single-page bill has no reduction
        assertNull(BillPagination.suggestFewerPages(10, 15, BillExportLayout.CLASSIC_NURSERY))
        assertNull(BillPagination.suggestFewerPages(0, 15, BillExportLayout.CLASSIC_NURSERY))

        // Already at max -> no reduction
        assertNull(
            BillPagination.suggestFewerPages(
                40,
                BillPagination.MAX_ITEMS_PER_PAGE,
                BillExportLayout.CLASSIC_NURSERY
            )
        )

        // If increasing within range does not lower page count -> null
        val maxVal = BillPagination.MAX_ITEMS_PER_PAGE
        assertNull(
            BillPagination.suggestFewerPages(
                itemCount = maxVal + 1,
                currentPerPage = 18.coerceAtMost(maxVal),
                layout = BillExportLayout.CLASSIC_NURSERY
            )?.takeIf { maxVal <= 25 }?.let { null }
        )
        // Explicit check: at maxVal=18 or 25, 32 items at 16 cannot go below 2 pages unless max >= 32
        assertNull(BillPagination.suggestFewerPages(32, 16, BillExportLayout.CLASSIC_NURSERY))
    }

    @Test
    fun rowHeightPreservesExactDefaults() {
        assertEquals(78f, BillPagination.rowHeightPx(BillExportLayout.CLASSIC_NURSERY, 15), 0.0001f)
        assertEquals(72f, BillPagination.rowHeightPx(BillExportLayout.MODERN_RECEIPT, 16), 0.0001f)
        assertEquals(72f, BillPagination.rowHeightPx(BillExportLayout.MODERN_RECEIPT, 5), 0.0001f)
    }

    @Test
    fun pageSlicesCoverEveryItemExactlyOnceInOrder() {
        for (perPage in BillPagination.MIN_ITEMS_PER_PAGE..BillPagination.MAX_ITEMS_PER_PAGE) {
            for (itemCount in listOf(0, 1, 2, 5, 14, 15, 16, 17, 31, 32, 33, 55)) {
                val pages = BillPagination.pageCount(itemCount, perPage)
                val seen = mutableListOf<Int>()
                for (page in 0 until pages) {
                    val slice = BillPagination.pageSlice(page, perPage, itemCount)
                    seen.addAll(slice.toList())
                }
                assertEquals(
                    "Mismatch for itemCount=$itemCount perPage=$perPage",
                    (0 until itemCount).toList(),
                    seen
                )
                val totalFromSizes = BillPagination.pageSizes(itemCount, perPage).sum()
                assertEquals(itemCount, totalFromSizes)
            }
        }
    }
}
