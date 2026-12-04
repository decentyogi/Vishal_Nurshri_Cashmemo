package com.vishalnursery.cashmemo.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PagerTabSyncCoordinatorTest {

    @Test
    fun initialSettledMatchesExternalTabWithoutCallbacksOrAnimation() {
        val coordinator = PagerTabSyncCoordinator(initialTab = 0)
        assertNull(coordinator.onSettledPage(settledPage = 0, isScrollInProgress = false, externalTab = 0))
        assertFalse(
            coordinator.shouldAnimatePagerToExternalTab(
                externalTab = 0,
                currentPage = 0,
                settledPage = 0,
                isScrollInProgress = false
            )
        )
    }

    @Test
    fun ignoresSettledUpdatesWhileScrollIsInProgress() {
        val coordinator = PagerTabSyncCoordinator(initialTab = 0)
        assertNull(coordinator.onSettledPage(settledPage = 1, isScrollInProgress = true, externalTab = 0))
    }

    @Test
    fun delayedExternalTabEchoDoesNotYankPagerAfterFastDoubleSwipe() {
        val coordinator = PagerTabSyncCoordinator(initialTab = 0)

        // Swipe 1 settles at page 1; external state still reads 0
        assertEquals(1, coordinator.onSettledPage(settledPage = 1, isScrollInProgress = false, externalTab = 0))

        // User immediately swipes back to page 0 before async ViewModel updates externalTab away from 0
        assertEquals(0, coordinator.onSettledPage(settledPage = 0, isScrollInProgress = false, externalTab = 0))

        // Delayed ViewModel update from Swipe 1 arrives with externalTab = 1 while pager rests at 0: must NOT yank
        assertFalse(
            coordinator.shouldAnimatePagerToExternalTab(
                externalTab = 1,
                currentPage = 0,
                settledPage = 0,
                isScrollInProgress = false
            )
        )

        // Catch-up update arrives with externalTab = 0
        assertFalse(
            coordinator.shouldAnimatePagerToExternalTab(
                externalTab = 0,
                currentPage = 0,
                settledPage = 0,
                isScrollInProgress = false
            )
        )

        // Subsequent external navigation (e.g. jump to Orders tab 1) still animates cleanly
        assertTrue(
            coordinator.shouldAnimatePagerToExternalTab(
                externalTab = 1,
                currentPage = 0,
                settledPage = 0,
                isScrollInProgress = false
            )
        )
    }
}
