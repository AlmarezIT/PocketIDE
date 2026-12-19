package com.pocketcode.app.data.workspace.terminal

import android.content.Context
import com.pocketcode.app.data.workspace.run.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * Terminal engine — provides a shell terminal for interactive command execution.
 *
 * Unlike other run engines that execute a single file and exit, the terminal
 * keeps a shell process alive for interactive use (cd, ls, cat, git, etc.).
 *
 * Until the Termux terminal-emulator/terminal-view dependency is added,
 * this uses a fallback PTY via ProcessBuilder, which works for simple
 * commands but not full-screen terminal apps (vim, htop, etc.).
 */
class TerminalEngine(private val context: Context) : UnavailableEngine(
    EngineId.TERMINAL,
    "Terminal not available — Termux terminal-emulator/terminal-view not added.\n" +
        "To enable:\n" +
        "  1. Add Termux terminal-emulator + terminal-view (Apache-2.0) as dependency\n" +
        "  2. Or vendor the two modules from Termux repo\n" +
        "  3. Register in RunCoordinator.registerEngines()",
    extensions = emptyList(),
) {

    override val isAvailable: Boolean = true // Fallback PTY is available
    override val unavailableReason: String = "Terminal not available — Termux terminal-emulator/terminal-view not added"

    private val repository = TerminalRepository()

    /** All terminal sessions. */
    val sessions: List<TerminalSession> get() = repository.all

    /** Create a new terminal session. */
    fun createSession(
        scope: kotlinx.coroutines.CoroutineScope,
        name: String,
        workingDir: String,
        shell: String = "/system/bin/sh",
    ): TerminalSession {
        return repository.create(scope, name, workingDir, shell)
    }

    /** Get a session by id. */
    fun getSession(id: String): TerminalSession? = repository.get(id)

    /** Most recent session. */
    fun mostRecentSession(): TerminalSession? = repository.mostRecent()

    /** Remove a session. */
    fun removeSession(id: String) {
        repository.remove(id)
    }

    /** Stop all sessions. */
    fun stopAllSessions() {
        repository.stopAll()
    }

    override suspend fun run(path: String, code: String): RunSession {
        err("Terminal is interactive — use createSession() instead of run()")
        return RunSession(
            id = "terminal-${System.currentTimeMillis()}",
            engineId = EngineId.TERMINAL,
            path = path,
            state = RunSessionState.ERROR,
            lines = listOf(RunLine(RunStream.STDERR, "Terminal is interactive — create a session instead")),
            exitCode = -1,
            startedAtMs = System.currentTimeMillis(),
            finishedAtMs = System.currentTimeMillis(),
        )
    }

    override suspend fun stdin(text: String) = Unit
    override suspend fun stop() = Unit
    override fun dispose() {
        repository.stopAll()
    }
}
