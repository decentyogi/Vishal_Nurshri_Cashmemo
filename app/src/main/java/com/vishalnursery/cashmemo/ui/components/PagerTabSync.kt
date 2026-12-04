package com.vishalnursery.cashmemo.ui.components

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Pure state machine coordinating two-way sync between a [PagerState] and an external tab state.
 * Tracks unacknowledged pager settlement dispatches so stale/in-flight external tab emissions
 * arriving during rapid swipes never yank the pager back over the user's current page.
 */
internal class PagerTabSyncCoordinator(initialTab: Int) {
    private val pendingPagerDispatches = ArrayDeque<Int>()
    var lastObservedExternalTab: Int = initialTab
        private set

    fun onSettledPage(
        settledPage: Int,
        isScrollInProgress: Boolean,
        externalTab: Int
    ): Int? {
        if (isScrollInProgress) return null
        if (settledPage == externalTab && pendingPagerDispatches.isEmpty()) {
            return null
        }
        pendingPagerDispatches.addLast(settledPage)
        return settledPage
    }

    fun shouldAnimatePagerToExternalTab(
        externalTab: Int,
        currentPage: Int,
        settledPage: Int,
        isScrollInProgress: Boolean
    ): Boolean {
        lastObservedExternalTab = externalTab
        val idx = pendingPagerDispatches.indexOf(externalTab)
        if (idx >= 0) {
            repeat(idx + 1) { pendingPagerDispatches.removeFirst() }
            if (externalTab == settledPage) {
                pendingPagerDispatches.clear()
            }
            return false
        }
        if (externalTab == settledPage && pendingPagerDispatches.isEmpty()) {
            return false
        }
        return currentPage != externalTab && !isScrollInProgress
    }
}

/**
 * Keeps [pagerState] synchronized with [targetTab] without stale closure captures or
 * ping-pong animation loops during fast swiping.
 */
@Composable
fun PagerTabSync(
    pagerState: PagerState,
    targetTab: Int,
    onTargetTabChange: (Int) -> Unit,
    pageCount: Int = pagerState.pageCount
) {
    val maxIndex = (pageCount - 1).coerceAtLeast(0)
    val clampedTarget = targetTab.coerceIn(0, maxIndex)
    val latestExternalTab by rememberUpdatedState(clampedTarget)
    val latestOnTabChange by rememberUpdatedState(onTargetTabChange)
    val coordinator = remember(pagerState) { PagerTabSyncCoordinator(clampedTarget) }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage to pagerState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { (settledPage, isScrollInProgress) ->
                val report = coordinator.onSettledPage(
                    settledPage = settledPage.coerceIn(0, maxIndex),
                    isScrollInProgress = isScrollInProgress,
                    externalTab = latestExternalTab
                )
                if (report != null) {
                    latestOnTabChange(report)
                }
            }
    }

    LaunchedEffect(pagerState, clampedTarget) {
        if (
            coordinator.shouldAnimatePagerToExternalTab(
                externalTab = clampedTarget,
                currentPage = pagerState.currentPage.coerceIn(0, maxIndex),
                settledPage = pagerState.settledPage.coerceIn(0, maxIndex),
                isScrollInProgress = pagerState.isScrollInProgress
            )
        ) {
            pagerState.animateScrollToPage(clampedTarget)
        }
    }
}
