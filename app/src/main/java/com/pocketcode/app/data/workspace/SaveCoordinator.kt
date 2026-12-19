package com.pocketcode.app.data.workspace

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Debounced autosave scheduler. Each path has at most one pending timer; a
 * newer edit supersedes the old timer. [saveNow] cancels the timer and runs the
 * save immediately (Ctrl+S, tab switch/close, app background, preview/run
 * start in later phases).
 *
 * Debounce is 400 ms, or 1200 ms for buffers larger than 200 KB (same rule as
 * the web app).
 */
class SaveCoordinator(
    private val scope: CoroutineScope,
    private val save: suspend (path: String) -> Unit,
) {
    private val jobs = HashMap<String, Job>()
    private val saveMutex = Mutex()

    /** Schedule a debounced save for [path] after an edit to a buffer of [textLength] chars. */
    fun schedule(path: String, textLength: Int) {
        jobs.remove(path)?.cancel()
        jobs[path] = scope.launch {
            delay(delayFor(textLength))
            if (jobs[path] === coroutineContext[Job]) jobs.remove(path)
            saveMutex.withLock { save(path) }
        }
    }

    /** Save [path] immediately, cancelling any pending timer. */
    fun saveNow(path: String) {
        jobs.remove(path)?.cancel()
        scope.launch { saveMutex.withLock { save(path) } }
    }

    /** Run [save] immediately for every path in [paths], one at a time. */
    suspend fun flush(paths: Collection<String>) {
        for (path in paths.distinct()) {
            jobs.remove(path)?.cancel()
            saveMutex.withLock { save(path) }
        }
    }

    /** Cancel a pending debounce timer for [path] without saving. */
    fun cancel(path: String) {
        jobs.remove(path)?.cancel()
    }

    /** Cancel all pending timers (for example when the project closes). */
    fun cancelAll() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
    }

    fun hasPending(path: String): Boolean = jobs[path]?.isActive == true

    fun pendingCount(): Int = jobs.values.count { it.isActive }

    companion object {
        const val SMALL_DELAY_MS = 400L
        const val LARGE_DELAY_MS = 1200L
        const val LARGE_TEXT_THRESHOLD = 200 * 1024

        fun delayFor(textLength: Int): Long =
            if (textLength > LARGE_TEXT_THRESHOLD) LARGE_DELAY_MS else SMALL_DELAY_MS
    }
}
