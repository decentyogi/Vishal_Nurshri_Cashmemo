package com.vishalnursery.cashmemo.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

internal data class VisibleListItemSpan(
    val index: Int,
    val offset: Int,
    val size: Int
)

internal object ShortListOverscrollCalculator {

    /**
     * Computes trailing spacer height in pixels so short or empty lists in a fixed-height
     * viewport overflow by at least [minOverflowPx] (~1dp). That keeps Compose's native
     * `shouldDispatchOverscroll` (`canScrollForward || canScrollBackward`) enabled so
     * `LazyColumn` uses Android's genuine platform stretch/glow with immediate finger
     * release and zero synthetic fling lag.
     *
     * Returns `null` when no filler is needed (unmeasured, non-fixed wrap-content height,
     * scrolled past first item, offscreen real items remaining, or content already exceeds
     * the viewport inner height).
     */
    fun computeTrailingFillerPx(
        isFixedHeightViewport: Boolean,
        viewportEndOffset: Int,
        afterContentPadding: Int,
        mainAxisItemSpacing: Int,
        realItemsCount: Int,
        visibleItems: List<VisibleListItemSpan>,
        minOverflowPx: Int
    ): Int? {
        if (!isFixedHeightViewport) return null
        val viewportInnerHeight = viewportEndOffset - afterContentPadding
        if (viewportInnerHeight <= 0) return null
        val safeMinOverflow = minOverflowPx.coerceAtLeast(1)

        if (realItemsCount <= 0) {
            return viewportInnerHeight + safeMinOverflow
        }

        val realVisible = visibleItems.filter { it.index in 0 until realItemsCount }
        if (realVisible.isEmpty()) return null

        val firstReal = realVisible.first()
        val lastReal = realVisible.last()
        if (firstReal.index != 0 || lastReal.index != realItemsCount - 1) {
            return null
        }

        val realSpanPx = (lastReal.offset + lastReal.size) - firstReal.offset
        if (realSpanPx > viewportInnerHeight) {
            return null
        }

        return (viewportInnerHeight - realSpanPx + safeMinOverflow - mainAxisItemSpacing)
            .coerceAtLeast(0)
    }
}

private class CountingLazyListScope(
    private val delegate: LazyListScope
) : LazyListScope {
    var itemCount: Int = 0
        private set

    override fun item(
        key: Any?,
        contentType: Any?,
        content: @Composable LazyItemScope.() -> Unit
    ) {
        itemCount += 1
        delegate.item(key = key, contentType = contentType, content = content)
    }

    override fun items(
        count: Int,
        key: ((index: Int) -> Any)?,
        contentType: (index: Int) -> Any?,
        itemContent: @Composable LazyItemScope.(index: Int) -> Unit
    ) {
        if (count > 0) {
            itemCount += count
        }
        delegate.items(count = count, key = key, contentType = contentType, itemContent = itemContent)
    }

    @ExperimentalFoundationApi
    override fun stickyHeader(
        key: Any?,
        contentType: Any?,
        content: @Composable LazyItemScope.() -> Unit
    ) {
        itemCount += 1
        delegate.stickyHeader(key = key, contentType = contentType, content = content)
    }
}

private const val OVERSCROLL_FILLER_KEY = "__cashmemo_overscroll_filler__"
private const val OVERSCROLL_FILLER_CONTENT_TYPE = "__cashmemo_overscroll_filler_type__"

private data class FillerGeometryKey(
    val isFixedHeight: Boolean,
    val viewportEndOffset: Int,
    val afterContentPadding: Int,
    val mainAxisItemSpacing: Int,
    val realItemsCount: Int
)

private data class FillerObservation(
    val key: FillerGeometryKey,
    val fillerPx: Int?
)

/**
 * Shared [LazyColumn] wrapper that measures identically to a plain [LazyColumn] (no outer Box)
 * while appending a minimal trailing filler when content is shorter than a fixed-height viewport,
 * enabling Compose's native top & bottom stretch/glow on short or empty lists without release lag.
 */
@Composable
fun OverscrollLazyColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    reverseLayout: Boolean = false,
    verticalArrangement: Arrangement.Vertical =
        if (!reverseLayout) Arrangement.Top else Arrangement.Bottom,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    flingBehavior: FlingBehavior = ScrollableDefaults.flingBehavior(),
    userScrollEnabled: Boolean = true,
    content: LazyListScope.() -> Unit
) {
    val density = LocalDensity.current
    val minOverflowPx = remember(density) { with(density) { 1.dp.roundToPx().coerceAtLeast(1) } }
    // Keep layout-phase and content-scope signals outside Compose Snapshot writes so
    // LazyListItemProvider is never coupled back to state.layoutInfo during measure.
    val isFixedHeightViewportFlow = remember { MutableStateFlow(false) }
    val realItemsCountFlow = remember { MutableStateFlow(0) }
    val fillerPxState = remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(state, userScrollEnabled, minOverflowPx) {
        if (!userScrollEnabled) {
            fillerPxState.value = null
            return@LaunchedEffect
        }
        var lastKey: FillerGeometryKey? = null
        var changesForKey = 0
        var latchedNull = false

        combine(
            snapshotFlow { state.layoutInfo },
            isFixedHeightViewportFlow,
            realItemsCountFlow
        ) { info, isFixedHeight, realCount ->
            val key = FillerGeometryKey(
                isFixedHeight = isFixedHeight,
                viewportEndOffset = info.viewportEndOffset,
                afterContentPadding = info.afterContentPadding,
                mainAxisItemSpacing = info.mainAxisItemSpacing,
                realItemsCount = realCount
            )
            val visibleSpans = info.visibleItemsInfo.map { item ->
                VisibleListItemSpan(
                    index = item.index,
                    offset = item.offset,
                    size = item.size
                )
            }
            val fillerPx = ShortListOverscrollCalculator.computeTrailingFillerPx(
                isFixedHeightViewport = isFixedHeight,
                viewportEndOffset = info.viewportEndOffset,
                afterContentPadding = info.afterContentPadding,
                mainAxisItemSpacing = info.mainAxisItemSpacing,
                realItemsCount = realCount,
                visibleItems = visibleSpans,
                minOverflowPx = minOverflowPx
            )
            FillerObservation(key = key, fillerPx = fillerPx)
        }
            .distinctUntilChanged()
            .collect { observation ->
                if (observation.key != lastKey) {
                    lastKey = observation.key
                    changesForKey = 0
                    latchedNull = false
                }
                val nextTarget = if (latchedNull) null else observation.fillerPx
                if (fillerPxState.value != nextTarget) {
                    changesForKey++
                    if (changesForKey >= 4) {
                        latchedNull = true
                        fillerPxState.value = null
                    } else {
                        fillerPxState.value = nextTarget
                    }
                }
            }
    }

    val viewportProbeModifier = remember(isFixedHeightViewportFlow) {
        Modifier.layout { measurable, constraints ->
            val fixed = constraints.hasBoundedHeight && constraints.minHeight == constraints.maxHeight
            if (isFixedHeightViewportFlow.value != fixed) {
                isFixedHeightViewportFlow.value = fixed
            }
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) {
                placeable.place(0, 0)
            }
        }
    }

    LazyColumn(
        modifier = modifier.then(viewportProbeModifier),
        state = state,
        contentPadding = contentPadding,
        reverseLayout = reverseLayout,
        verticalArrangement = verticalArrangement,
        horizontalAlignment = horizontalAlignment,
        flingBehavior = flingBehavior,
        userScrollEnabled = userScrollEnabled
    ) {
        val countingScope = CountingLazyListScope(this)
        countingScope.content()
        val count = countingScope.itemCount
        if (realItemsCountFlow.value != count) {
            realItemsCountFlow.value = count
        }

        val fillerPx = fillerPxState.value
        if (fillerPx != null) {
            item(key = OVERSCROLL_FILLER_KEY, contentType = OVERSCROLL_FILLER_CONTENT_TYPE) {
                val fillerHeight = with(density) { fillerPx.toDp() }
                Spacer(modifier = Modifier.height(fillerHeight))
            }
        }
    }
}
