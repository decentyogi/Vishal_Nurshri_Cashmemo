package com.vishalnursery.cashmemo.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.overscroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

/**
 * Attaches a fallback vertical [OverscrollEffect] that activates whenever the
 * inner vertical scrollable cannot scroll (`!canScrollBackward && !canScrollForward`),
 * ensuring short or empty lists show the exact same Android 12+ RenderNode stretch
 * (and pre-12 platform glow) as long scrollable lists without interfering when
 * the inner scrollable handles overscroll itself.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberFallbackVerticalOverscrollModifier(
    canScroll: () -> Boolean
): Pair<Modifier, OverscrollEffect> {
    val overscrollEffect = ScrollableDefaults.overscrollEffect()
    val connection = remember(overscrollEffect, canScroll) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (canScroll()) return Offset.Zero
                if (overscrollEffect.isInProgress && available.y != 0f) {
                    return overscrollEffect.applyToScroll(
                        delta = Offset(0f, available.y),
                        source = source,
                        performScroll = { Offset.Zero }
                    )
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (canScroll()) return Offset.Zero
                if (available.y != 0f) {
                    return overscrollEffect.applyToScroll(
                        delta = Offset(0f, available.y),
                        source = source,
                        performScroll = { Offset.Zero }
                    )
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (canScroll()) return Velocity.Zero
                if (available.y != 0f || overscrollEffect.isInProgress) {
                    val v = Velocity(0f, available.y)
                    overscrollEffect.applyToFling(v) { Velocity.Zero }
                    return v
                }
                return Velocity.Zero
            }
        }
    }
    val mod = Modifier
        .overscroll(overscrollEffect)
        .nestedScroll(connection)
    return mod to overscrollEffect
}

/**
 * Shared [LazyColumn] wrapper providing uniform top & bottom platform overscroll
 * (stretch on Android 12+, glow on Android <12) even when items do not fill the
 * viewport or when an empty-state item is shown.
 */
@OptIn(ExperimentalFoundationApi::class)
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
    val (fallbackModifier, _) = rememberFallbackVerticalOverscrollModifier(
        canScroll = { state.canScrollForward || state.canScrollBackward }
    )
    Box(modifier = modifier.then(fallbackModifier)) {
        LazyColumn(
            modifier = Modifier.matchParentSize(),
            state = state,
            contentPadding = contentPadding,
            reverseLayout = reverseLayout,
            verticalArrangement = verticalArrangement,
            horizontalAlignment = horizontalAlignment,
            flingBehavior = flingBehavior,
            userScrollEnabled = userScrollEnabled,
            content = content
        )
    }
}
