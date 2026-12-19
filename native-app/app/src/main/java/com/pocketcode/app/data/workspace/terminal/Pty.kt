package com.pocketcode.app.data.workspace.terminal

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.io.PrintWriter

/**
 * A PTY-backed process for running shell commands and interactive terminals.
 *
 * On Android, a true PTY requires root or the Termux `terminal-emulator` module.
 * Until the Termux dependency is added, [Pty] falls back to `ProcessBuilder`
 * with redirected stdin/stdout, which works for non-interactive commands but
 * does not support full terminal control (cursor movement, colors, etc.).
 */
class Pty(
    private val command: List<String>,
    private val workingDir: String? = null,
    private val environment: Map<String, String> = emptyMap(),
) {

    private var process: Process? = null
    private var writer: PrintWriter? = null
    private var reader: BufferedReader? = null
    private var errorReader: BufferedReader? = null

    /** Whether the process is still running. */
    val isAlive: Boolean
        get() = process?.isAlive == true

    /** Exit code, or null if still running. */
    val exitCode: Int?
        get() = try {
            process?.exitValue()
        } catch (e: IllegalThreadStateException) {
            null
        }

    /** Launch the process. */
    fun launch(): Boolean {
        try {
            val pb = ProcessBuilder(*command.toTypedArray())
            workingDir?.let { pb.directory(java.io.File(it)) }
            if (environment.isNotEmpty()) {
                pb.environment().putAll(environment)
            }
            // Merge stderr into stdout for simpler terminal output
            pb.redirectErrorStream(true)
            process = pb.start()
            writer = PrintWriter(OutputStreamWriter(process!!.outputStream, "UTF-8"), true)
            reader = BufferedReader(InputStreamReader(process!!.inputStream, "UTF-8"))
            errorReader = BufferedReader(InputStreamReader(process!!.errorStream, "UTF-8"))
            return true
        } catch (e: Exception) {
            process = null
            writer = null
            reader = null
            errorReader = null
            return false
        }
    }

    /** Send text to the process's stdin. */
    fun write(text: String) {
        writer?.print(text)
        writer?.flush()
    }

    /** Send text followed by a newline to stdin. */
    fun writeln(text: String = "") {
        write(text + "\n")
    }

    /** Close stdin so the process knows input is done. */
    fun closeStdin() {
        writer?.close()
    }

    /** Read one line from stdout, or null if EOF. */
    fun readLine(): String? = reader?.readLine()

    /** Read one line from stderr, or null if EOF. */
    fun readErrorLine(): String? = errorReader?.readLine()

    /** Wait for the process to finish. */
    fun waitFor(): Int? {
        return try {
            process?.waitFor()
        } catch (e: InterruptedException) {
            null
        }
    }

    /** Send SIGTERM to the process. */
    fun destroy() {
        process?.destroy()
    }

    /** Send SIGKILL to the process. */
    fun destroyForcibly() {
        process?.destroyForcibly()
    }

    /** Close all streams. */
    fun close() {
        writer?.close()
        reader?.close()
        errorReader?.close()
        destroy()
    }
}

/**
 * Result of a one-shot command execution.
 */
data class PtyResult(
    val exitCode: Int?,
    val stdout: String,
    val stderr: String,
)

/**
 * Run a command once and capture all output. Blocks until completion.
 */
fun runCommand(
    command: List<String>,
    workingDir: String? = null,
    environment: Map<String, String> = emptyMap(),
    stdin: String? = null,
): PtyResult {
    val pty = Pty(command, workingDir, environment)
    if (!pty.launch()) {
        return PtyResult(null, "", "Failed to launch: ${command.joinToString(" ")}")
    }
    stdin?.let { pty.writeln(it) }
    pty.closeStdin() // close stdin so the process knows input is done

    val stdout = StringBuilder()
    val stderr = StringBuilder()
    while (true) {
        val line = pty.readLine()
        if (line == null) break
        stdout.append(line).append("\n")
    }
    while (true) {
        val line = pty.readErrorLine()
        if (line == null) break
        stderr.append(line).append("\n")
    }
    val exitCode = pty.waitFor()
    pty.close()
    return PtyResult(exitCode, stdout.toString(), stderr.toString())
}
