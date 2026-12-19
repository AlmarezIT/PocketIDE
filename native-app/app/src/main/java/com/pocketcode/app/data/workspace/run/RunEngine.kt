package com.pocketcode.app.data.workspace.run

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.flow

/**
 * A run engine executes source files and streams console output back to the UI.
 *
 * Engines are pure Kotlin where possible; engines requiring native binaries
 * (QuickJS, CPython, Lua 5.4, ECJ/D8) ship as stubs that report
 * "[engine] not available — native binary not built" until the NDK/CMake
 * build is added in a later spike.
 */
interface RunEngine {

    /** The engine id. */
    val id: EngineId

    /** Whether this engine is available on the current device/build. */
    val isAvailable: Boolean

    /** Human-readable reason when [isAvailable] is false. */
    val unavailableReason: String?

    /**
     * The file extensions this engine can run, e.g. `[".js", ".mjs"]`.
     * Used by [EngineRouter] to pick the right engine for a file.
     */
    val extensions: List<String>

    /**
     * Stream of output lines for the current session. Emits [RunLine] values.
     * Subscribers should collect this flow to display console output.
     */
    val output: SharedFlow<RunLine>

    /**
     * Stream of session state changes. Emits [RunSessionState] values.
     */
    val state: SharedFlow<RunSessionState>

    /**
     * Start running [path] with the mirror-resolved text from [code].
     * Returns a [RunSession] id, or throws [IllegalStateException] if the engine
     * is not available.
     */
    suspend fun run(path: String, code: String): RunSession

    /** Send [text] to the running process's stdin (if supported). */
    suspend fun stdin(text: String)

    /** Stop the running process. */
    suspend fun stop()

    /** Clear the output buffer. */
    fun clear()

    /** Dispose of engine resources. */
    fun dispose()
}

/** Base for engines that stream output through a [MutableSharedFlow]. */
abstract class AbstractRunEngine(override val id: EngineId) : RunEngine {

    override val output: MutableSharedFlow<RunLine> = MutableSharedFlow(
        extraBufferCapacity = 64,
        replay = 50,
    )
    override val state: MutableSharedFlow<RunSessionState> = MutableSharedFlow(
        extraBufferCapacity = 8,
        replay = 1,
    )

    override fun clear() {
        // Replay buffer is cleared by emitting a clear marker; UI resets its list.
        output.tryEmit(RunLine(RunStream.SYSTEM, "[console cleared]"))
    }

    /** Emit a system line (not stdout/stderr). */
    protected fun system(text: String) = output.tryEmit(RunLine(RunStream.SYSTEM, text))

    /** Emit a stdout line. */
    protected fun out(text: String) = output.tryEmit(RunLine(RunStream.STDOUT, text))

    /** Emit a stderr line. */
    protected fun err(text: String) = output.tryEmit(RunLine(RunStream.STDERR, text))

    override fun toString(): String = "RunEngine(${id.name})"
}

/** An engine that is not available because its native binary is not built. */
open class UnavailableEngine(
    id: EngineId,
    reason: String,
    override val extensions: List<String> = emptyList(),
) : AbstractRunEngine(id) {
    override val isAvailable: Boolean = false
    override val unavailableReason: String = reason

    override suspend fun run(path: String, code: String): RunSession {
        err(unavailableReason)
        return RunSession(
            id = "unavailable-${id.name}",
            engineId = id,
            path = path,
            state = RunSessionState.ERROR,
            lines = listOf(RunLine(RunStream.STDERR, unavailableReason)),
            exitCode = -1,
            startedAtMs = System.currentTimeMillis(),
            finishedAtMs = System.currentTimeMillis(),
        )
    }

    override suspend fun stdin(text: String) = Unit
    override suspend fun stop() = Unit
    override fun dispose() = Unit
}
