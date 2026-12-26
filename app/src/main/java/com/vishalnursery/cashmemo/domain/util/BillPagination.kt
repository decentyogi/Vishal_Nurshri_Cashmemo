package com.vishalnursery.cashmemo.domain.util

import com.vishalnursery.cashmemo.domain.model.BillExportLayout
import kotlin.math.min

data class PageReductionSuggestion(
    val perPage: Int,
    val pageCount: Int
)

object BillPagination {

    const val CLASSIC_DEFAULT_PER_PAGE = 15
    const val MODERN_DEFAULT_PER_PAGE = 16

    const val MIN_ITEMS_PER_PAGE = 5
    /**
     * Legibility-verified upper limit across Classic and Modern A4 outputs:
     * 5..18 keeps Classic >= 6.9pt and Modern >= 7.9pt at A4 (595x842pt) with full 2-line Hindi/English
     * descriptions unclipped and without ellipsis (20+ drops Classic below 6.5pt and 22/25 force ellipsis).
     */
    const val MAX_ITEMS_PER_PAGE = 18

    // Classic bill fixed table frame constants (1800x2546 logical units)
    const val CLASSIC_ROWS_TOP = 694f
    const val CLASSIC_BASE_ROW_HEIGHT = 78f
    const val CLASSIC_ROWS_BOTTOM = 1864f // CLASSIC_ROWS_TOP + 15 * 78f

    // Modern receipt table geometry derived from final footer's minimum height & clearance above terms (2388f)
    const val MODERN_ROWS_TOP = 554f
    const val MODERN_BASE_ROW_HEIGHT = 72f
    const val MODERN_FOOTER_GAP = 36f
    const val MODERN_MAX_FOOTER_TOP = 1830f
    const val MODERN_MAX_FINAL_FOOTER_HEIGHT = 422f
    const val MODERN_TERMS_TOP = 2388f
    const val MODERN_AVAILABLE_ROW_SPACE = (MODERN_MAX_FOOTER_TOP - MODERN_FOOTER_GAP) - MODERN_ROWS_TOP

    fun layoutDefault(layout: BillExportLayout): Int = when (layout) {
        BillExportLayout.CLASSIC_NURSERY -> CLASSIC_DEFAULT_PER_PAGE
        BillExportLayout.MODERN_RECEIPT -> MODERN_DEFAULT_PER_PAGE
    }

    fun maxItemsForLayout(layout: BillExportLayout): Int = when (layout) {
        BillExportLayout.CLASSIC_NURSERY -> MAX_ITEMS_PER_PAGE
        BillExportLayout.MODERN_RECEIPT -> MAX_ITEMS_PER_PAGE
    }

    fun clamp(value: Int): Int = value.coerceIn(MIN_ITEMS_PER_PAGE, MAX_ITEMS_PER_PAGE)

    fun sanitizeRawItemsPerPage(raw: Any?): Int? {
        val number: Double? = when (raw) {
            null, is Boolean -> null
            is Number -> raw.toDouble()
            is String -> raw.trim().toDoubleOrNull()
            else -> null
        }
        if (number == null || !number.isFinite()) return null
        val bounded = number.coerceIn(-1_000_000.0, 1_000_000.0)
        return clamp(kotlin.math.round(bounded).toInt())
    }

    fun sanitizeRawBoolean(raw: Any?): Boolean? = when (raw) {
        is Boolean -> raw
        is String -> when (raw.trim().lowercase()) {
            "true" -> true
            "false" -> false
            else -> null
        }
        else -> null
    }

    fun effectivePerPage(layout: BillExportLayout, requested: Int?): Int =
        clamp(requested ?: layoutDefault(layout))

    fun pageCount(itemCount: Int, perPage: Int): Int {
        val safePerPage = clamp(perPage)
        val safeCount = itemCount.coerceAtLeast(0)
        return if (safeCount == 0) 1 else ((safeCount - 1) / safePerPage) + 1
    }

    fun pageSlice(pageIndex: Int, perPage: Int, itemCount: Int): IntRange {
        val safePerPage = clamp(perPage)
        val safeCount = itemCount.coerceAtLeast(0)
        if (pageIndex < 0 || safeCount == 0) return IntRange.EMPTY
        val start = pageIndex * safePerPage
        if (start >= safeCount) return IntRange.EMPTY
        val endInclusive = min(safeCount, start + safePerPage) - 1
        return start..endInclusive
    }

    fun pageSizes(itemCount: Int, perPage: Int): List<Int> {
        val safePerPage = clamp(perPage)
        val safeCount = itemCount.coerceAtLeast(0)
        if (safeCount == 0) return listOf(0)
        val total = pageCount(safeCount, safePerPage)
        return List(total) { pageIdx ->
            val slice = pageSlice(pageIdx, safePerPage, safeCount)
            if (slice.isEmpty()) 0 else (slice.last - slice.first + 1)
        }
    }

    fun suggestFewerPages(
        itemCount: Int,
        currentPerPage: Int,
        layout: BillExportLayout
    ): PageReductionSuggestion? {
        val safeCount = itemCount.coerceAtLeast(0)
        val maxAllowed = maxItemsForLayout(layout)
        val safeCurrent = clamp(currentPerPage).coerceAtMost(maxAllowed)
        val currentPages = pageCount(safeCount, safeCurrent)
        if (currentPages <= 1 || safeCurrent >= maxAllowed) return null

        val lowestPages = pageCount(safeCount, maxAllowed)
        if (lowestPages >= currentPages) return null

        for (candidate in (safeCurrent + 1)..maxAllowed) {
            if (pageCount(safeCount, candidate) == lowestPages) {
                return PageReductionSuggestion(perPage = candidate, pageCount = lowestPages)
            }
        }
        return null
    }

    fun rowHeightPx(layout: BillExportLayout, perPage: Int): Float {
        val safePerPage = clamp(perPage)
        return when (layout) {
            BillExportLayout.CLASSIC_NURSERY -> (CLASSIC_ROWS_BOTTOM - CLASSIC_ROWS_TOP) / safePerPage.toFloat()
            BillExportLayout.MODERN_RECEIPT -> min(
                MODERN_BASE_ROW_HEIGHT,
                MODERN_AVAILABLE_ROW_SPACE / safePerPage.toFloat()
            )
        }
    }

    fun formatSummaryLine(itemCount: Int, perPage: Int): String {
        val safeCount = itemCount.coerceAtLeast(0)
        val sizes = pageSizes(safeCount, perPage)
        val itemsWord = if (safeCount == 1) "item" else "items"
        val pagesWord = if (sizes.size == 1) "page" else "pages"
        return "$safeCount $itemsWord \u2022 ${sizes.size} $pagesWord (${sizes.joinToString(" + ")})"
    }
}
