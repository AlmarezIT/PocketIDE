package com.pocketcode.app.data.workspace.run.host

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A host process for a native run engine (QuickJS, CPython, ECJ/D8, etc.).
 *
 * The host runs in a separate process and communicates via stdin/stdout pipes.
 * Each engine binary is launched once and kept alive for the session lifetime,
 * receiving source code on stdin and emitting results on stdout.
 */
abstract class EngineHost(
    /** Human-readable name of the host binary. */
    val binaryName: String,
    /** Command-line arguments to launch the binary. */
    val launchArgs: List<String> = emptyList(),
    /** Working directory for the host process. */
    val workingDir: String? = null,
    /** Environment variables for the host process. */
    val environment: Map<String, String> = emptyMap(),
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {

    /** Whether the host binary is available on this device. */
    abstract val isAvailable: Boolean

    /** Reason why the host is unavailable, or null if available. */
    abstract val unavailableReason: String?

    /** Launch the host process. Returns the process or null if unavailable. */
    abstract suspend fun launch(): Process?

    /** Send source code to the host's stdin. */
    abstract suspend fun sendStdin(code: String)

    /** Stop the host process. */
    abstract suspend fun stop()

    /** Dispose of host resources. */
    fun dispose() {
        // Override in subclasses if needed
    }

    /**
     * Create a callbackFlow that streams lines from the host's stdout.
     * Subclasses should call this from their launch() implementation.
     */
    protected fun stdoutFlow(process: Process): kotlinx.coroutines.flow.Flow<String> = callbackFlow {
        val reader = java.io.BufferedReader(
            java.io.InputStreamReader(process.inputStream)
        )
        try {
            for (line in reader.lineSequence()) {
                trySend(line)
            }
        } finally {
            reader.close()
        }
    }

    /**
     * Create a callbackFlow that streams lines from the host's stderr.
     * Subclasses should call this from their launch() implementation.
     */
    protected fun stderrFlow(process: Process): kotlinx.coroutines.flow.Flow<String> = callbackFlow {
        val reader = java.io.BufferedReader(
            java.io.InputStreamReader(process.errorStream)
        )
        try {
            for (line in reader.lineSequence()) {
                trySend(line)
            }
        } finally {
            reader.close()
        }
    }

    /**
     * Check if a binary exists at the given path.
     */
    protected fun binaryExists(path: String): Boolean {
        return java.io.File(path).exists()
    }

    /**
     * Get the path to a native library bundled in the APK.
     * Libraries are extracted to the app's native library directory.
     */
    protected fun libPath(libName: String): String {
        val libPath = System.getProperty("java.library.path") ?: ""
        return java.io.File(
            java.io.File(libPath.split(":").firstOrNull() ?: ""),
            libName
        ).absolutePath
    }
}

/**
 * Result of running code through a host process.
 */
data class HostRunResult(
    val exitCode: Int?,
    val stdout: String,
    val stderr: String,
    val durationMs: Long,
)
