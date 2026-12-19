package com.pocketcode.app.data.workspace

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SaveCoordinatorTest {

    @Test
    fun delayUsesLargeBufferThreshold() {
        assertEquals(SaveCoordinator.SMALL_DELAY_MS, SaveCoordinator.delayFor(0))
        assertEquals(SaveCoordinator.SMALL_DELAY_MS, SaveCoordinator.delayFor(SaveCoordinator.LARGE_TEXT_THRESHOLD))
        assertEquals(SaveCoordinator.LARGE_DELAY_MS, SaveCoordinator.delayFor(SaveCoordinator.LARGE_TEXT_THRESHOLD + 1))
        assertEquals(400L, SaveCoordinator.SMALL_DELAY_MS)
        assertEquals(1200L, SaveCoordinator.LARGE_DELAY_MS)
        assertEquals(200 * 1024, SaveCoordinator.LARGE_TEXT_THRESHOLD)
    }

    @Test
    fun debouncesAndCoalescesEditsPerPath() = runTest {
        val saved = mutableListOf<String>()
        val coordinator = SaveCoordinator(backgroundScope) { saved += it }

        coordinator.schedule("a.js", 10)
        advanceTimeBy(300)
        runCurrent()
        assertTrue(coordinator.hasPending("a.js"))
        assertEquals(1, coordinator.pendingCount())
        assertTrue(saved.isEmpty())

        // A newer edit resets the timer.
        coordinator.schedule("a.js", 10)
        advanceTimeBy(399)
        runCurrent()
        assertTrue(saved.isEmpty())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("a.js"), saved)
        assertFalse(coordinator.hasPending("a.js"))
        assertEquals(0, coordinator.pendingCount())

        // No stale timer fires later.
        advanceTimeBy(5000)
        runCurrent()
        assertEquals(listOf("a.js"), saved)
    }

    @Test
    fun largeBuffersWaitLonger() = runTest {
        val saved = mutableListOf<String>()
        val coordinator = SaveCoordinator(backgroundScope) { saved += it }
        coordinator.schedule("big.txt", SaveCoordinator.LARGE_TEXT_THRESHOLD + 1)
        advanceTimeBy(400)
        runCurrent()
        assertTrue(saved.isEmpty())
        assertTrue(coordinator.hasPending("big.txt"))
        advanceTimeBy(800)
        runCurrent()
        assertEquals(listOf("big.txt"), saved)
    }

    @Test
    fun pathsAreScheduledIndependently() = runTest {
        val saved = mutableListOf<String>()
        val coordinator = SaveCoordinator(backgroundScope) { saved += it }
        coordinator.schedule("a", 10)
        coordinator.schedule("b", 10)
        coordinator.schedule("c", 10)
        assertEquals(3, coordinator.pendingCount())
        advanceTimeBy(400)
        runCurrent()
        assertEquals(listOf("a", "b", "c"), saved)
        assertEquals(0, coordinator.pendingCount())
    }

    @Test
    fun saveNowCancelsTimerAndSavesImmediately() = runTest {
        val saved = mutableListOf<String>()
        val coordinator = SaveCoordinator(backgroundScope) { saved += it }
        coordinator.schedule("a", 10)
        coordinator.saveNow("a")
        runCurrent()
        assertEquals(listOf("a"), saved)
        assertFalse(coordinator.hasPending("a"))
        advanceTimeBy(2000)
        runCurrent()
        assertEquals(listOf("a"), saved)
    }

    @Test
    fun flushSavesDistinctPathsOnceAndCancelsTimers() = runTest {
        val saved = mutableListOf<String>()
        val coordinator = SaveCoordinator(backgroundScope) { saved += it }
        coordinator.schedule("a", 10)
        coordinator.schedule("b", 10)
        coordinator.flush(listOf("a", "a", "b"))
        assertEquals(listOf("a", "b"), saved)
        assertFalse(coordinator.hasPending("a"))
        assertFalse(coordinator.hasPending("b"))
        advanceTimeBy(5000)
        runCurrent()
        assertEquals(listOf("a", "b"), saved)
    }

    @Test
    fun cancelDropsPendingSaveAndCancelAllClearsEverything() = runTest {
        val saved = mutableListOf<String>()
        val coordinator = SaveCoordinator(backgroundScope) { saved += it }
        coordinator.schedule("a", 10)
        coordinator.cancel("a")
        assertFalse(coordinator.hasPending("a"))
        advanceTimeBy(1000)
        runCurrent()
        assertTrue(saved.isEmpty())

        coordinator.schedule("a", 10)
        coordinator.schedule("b", 10)
        coordinator.cancelAll()
        assertEquals(0, coordinator.pendingCount())
        advanceTimeBy(1000)
        runCurrent()
        assertTrue(saved.isEmpty())
    }
}
