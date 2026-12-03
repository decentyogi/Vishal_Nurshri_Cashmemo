package com.vishalnursery.cashmemo.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShortListOverscrollCalculatorTest {

    @Test
    fun returnsNullWhenViewportIsUnmeasuredOrZeroHeight() {
        assertNull(
            ShortListOverscrollCalculator.computeTrailingFillerPx(
                isFixedHeightViewport = true,
                viewportEndOffset = 0,
                afterContentPadding = 0,
                mainAxisItemSpacing = 0,
                realItemsCount = 0,
                visibleItems = emptyList(),
                minOverflowPx = 3
            )
        )
        assertNull(
            ShortListOverscrollCalculator.computeTrailingFillerPx(
                isFixedHeightViewport = true,
                viewportEndOffset = 12,
                afterContentPadding = 24,
                mainAxisItemSpacing = 0,
                realItemsCount = 0,
                visibleItems = emptyList(),
                minOverflowPx = 3
            )
        )
    }

    @Test
    fun returnsNullForWrapContentNonFixedHeightViewport() {
        assertNull(
            ShortListOverscrollCalculator.computeTrailingFillerPx(
                isFixedHeightViewport = false,
                viewportEndOffset = 1000,
                afterContentPadding = 16,
                mainAxisItemSpacing = 12,
                realItemsCount = 2,
                visibleItems = listOf(
                    VisibleListItemSpan(index = 0, offset = 0, size = 120),
                    VisibleListItemSpan(index = 1, offset = 132, size = 120)
                ),
                minOverflowPx = 3
            )
        )
    }

    @Test
    fun computesFullViewportPlusOverflowForEmptyZeroItemList() {
        val filler = ShortListOverscrollCalculator.computeTrailingFillerPx(
            isFixedHeightViewport = true,
            viewportEndOffset = 1000,
            afterContentPadding = 16,
            mainAxisItemSpacing = 12,
            realItemsCount = 0,
            visibleItems = emptyList(),
            minOverflowPx = 3
        )
        assertEquals(987, filler)
    }

    @Test
    fun computesFillerForFillParentMaxSizeEmptyStateItem() {
        val filler = ShortListOverscrollCalculator.computeTrailingFillerPx(
            isFixedHeightViewport = true,
            viewportEndOffset = 1000,
            afterContentPadding = 16,
            mainAxisItemSpacing = 0,
            realItemsCount = 1,
            visibleItems = listOf(
                VisibleListItemSpan(index = 0, offset = 0, size = 968)
            ),
            minOverflowPx = 3
        )
        assertEquals(19, filler)
    }

    @Test
    fun computesFillerForShortTwoItemListWithContentPaddingAndSpacing() {
        val filler = ShortListOverscrollCalculator.computeTrailingFillerPx(
            isFixedHeightViewport = true,
            viewportEndOffset = 1200,
            afterContentPadding = 24,
            mainAxisItemSpacing = 24,
            realItemsCount = 2,
            visibleItems = listOf(
                VisibleListItemSpan(index = 0, offset = 0, size = 200),
                VisibleListItemSpan(index = 1, offset = 224, size = 200)
            ),
            minOverflowPx = 3
        )
        assertEquals(731, filler)
    }

    @Test
    fun clampsFillerToZeroWhenItemSpacingAloneProvidesOverflow() {
        val filler = ShortListOverscrollCalculator.computeTrailingFillerPx(
            isFixedHeightViewport = true,
            viewportEndOffset = 1016,
            afterContentPadding = 16,
            mainAxisItemSpacing = 24,
            realItemsCount = 1,
            visibleItems = listOf(
                VisibleListItemSpan(index = 0, offset = 0, size = 995)
            ),
            minOverflowPx = 3
        )
        assertEquals(0, filler)
    }

    @Test
    fun returnsNullForLongFortyItemListWithOffscreenItemsRemaining() {
        val visible = (0..7).map { idx ->
            VisibleListItemSpan(index = idx, offset = idx * 140, size = 128)
        }
        assertNull(
            ShortListOverscrollCalculator.computeTrailingFillerPx(
                isFixedHeightViewport = true,
                viewportEndOffset = 1000,
                afterContentPadding = 16,
                mainAxisItemSpacing = 12,
                realItemsCount = 40,
                visibleItems = visible,
                minOverflowPx = 3
            )
        )
    }

    @Test
    fun returnsNullWhenScrolledPastFirstItem() {
        assertNull(
            ShortListOverscrollCalculator.computeTrailingFillerPx(
                isFixedHeightViewport = true,
                viewportEndOffset = 1000,
                afterContentPadding = 16,
                mainAxisItemSpacing = 12,
                realItemsCount = 2,
                visibleItems = listOf(
                    VisibleListItemSpan(index = 1, offset = 20, size = 200)
                ),
                minOverflowPx = 3
            )
        )
    }

    @Test
    fun returnsNullForBorderlineOverflowingList() {
        assertNull(
            ShortListOverscrollCalculator.computeTrailingFillerPx(
                isFixedHeightViewport = true,
                viewportEndOffset = 1000,
                afterContentPadding = 16,
                mainAxisItemSpacing = 12,
                realItemsCount = 3,
                visibleItems = listOf(
                    VisibleListItemSpan(index = 0, offset = 0, size = 320),
                    VisibleListItemSpan(index = 1, offset = 332, size = 320),
                    VisibleListItemSpan(index = 2, offset = 664, size = 321)
                ),
                minOverflowPx = 3
            )
        )
    }
}
