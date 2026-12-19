package com.pocketcode.app.data.workspace.run

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * C engine — compiles and runs C source via `gcc` and executes the result.
 *
 * Requires `gcc` to be available in PATH.
 */
class CEngine(private val context: Context) : AbstractRunEngine(EngineId.C) {

    override val isAvailable: Boolean = isGccAvailable()
    override val unavailableReason: String? = if (isAvailable) null else "gcc not found in PATH"
    override val extensions: List<String> = listOf("c", "h")

    private fun isGccAvailable(): Boolean {
        return try {
            val pb = ProcessBuilder("gcc", "--version")
            pb.redirectErrorStream(true)
            val p = pb.start()
            p.waitFor() == 0
        } catch (e: Exception) {
            false
        }
    }

    override suspend fun run(path: String, code: String): RunSession {
        return withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            state.tryEmit(RunSessionState.RUNNING)
            clear()
            system("C engine — compiling $path")
            system("=".repeat(40))

            var exitCode: Int
            val allLines = mutableListOf<RunLine>()
            try {
                val cFile = java.io.File(path)
                if (!cFile.exists()) {
                    cFile.parentFile?.mkdirs()
                    cFile.createNewFile()
                }
                java.io.FileWriter(cFile).use { it.write(code) }

                val outFile = java.io.File(cFile.parent, cFile.name.removeSuffix(".c"))
                val compileResult = runCommand(listOf("gcc", path, "-o", outFile.absolutePath))
                compileResult.stdout.lines().forEach { line ->
                    out(line)
                    allLines.add(RunLine(RunStream.STDOUT, line))
                }
                compileResult.stderr.lines().forEach { line ->
                    err(line)
                    allLines.add(RunLine(RunStream.STDERR, line))
                }
                if (compileResult.exitCode != 0) {
                    val end = System.currentTimeMillis()
                    val session = RunSession(
                        id = "c-$start",
                        engineId = EngineId.C,
                        path = path,
                        state = RunSessionState.ERROR,
                        lines = allLines,
                        exitCode = compileResult.exitCode ?: -1,
                        startedAtMs = start,
                        finishedAtMs = end,
                    )
                    state.tryEmit(session.state)
                    return@withContext session
                }

                val runResult = runCommand(listOf(outFile.absolutePath))
                runResult.stdout.lines().forEach { line ->
                    out(line)
                    allLines.add(RunLine(RunStream.STDOUT, line))
                }
                runResult.stderr.lines().forEach { line ->
                    err(line)
                    allLines.add(RunLine(RunStream.STDERR, line))
                }
                exitCode = runResult.exitCode ?: -1
            } catch (e: Exception) {
                err("C error: ${e.message}")
                exitCode = -1
            }

            system("=".repeat(40))
            val end = System.currentTimeMillis()
            val session = RunSession(
                id = "c-$start",
                engineId = EngineId.C,
                path = path,
                state = if (exitCode == 0) RunSessionState.FINISHED else RunSessionState.ERROR,
                lines = allLines,
                exitCode = exitCode,
                startedAtMs = start,
                finishedAtMs = end,
            )
            state.tryEmit(session.state)
            session
        }
    }

    override suspend fun stdin(text: String) = Unit
    override suspend fun stop() = Unit
    override fun dispose() = Unit

    private fun runCommand(cmd: List<String>): com.pocketcode.app.data.workspace.terminal.PtyResult {
        return com.pocketcode.app.data.workspace.terminal.runCommand(cmd)
    }
}
