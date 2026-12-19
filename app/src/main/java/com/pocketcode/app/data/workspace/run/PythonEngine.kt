package com.pocketcode.app.data.workspace.run

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Python engine — uses the system `python3` interpreter.
 *
 * Executes Python source files via `python3 <file>` and streams stdout/stderr
 * back to the UI. Works on any device with python3 installed; on Android this
 * requires python3 to be available in PATH (e.g., via Termux or a bundled
 * python3 binary).
 */
class PythonEngine(private val context: Context) : AbstractRunEngine(EngineId.PY) {

    override val isAvailable: Boolean = isPython3Available()
    override val unavailableReason: String? = if (isAvailable) null else "python3 not found in PATH"
    override val extensions: List<String> = listOf("py")

    private fun isPython3Available(): Boolean {
        return try {
            val pb = ProcessBuilder("python3", "--version")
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
            system("Python engine — running $path")
            system("=".repeat(40))

            var exitCode: Int
            val allLines = mutableListOf<RunLine>()
            try {
                val pb = ProcessBuilder("python3", path)
                pb.redirectErrorStream(false)
                val process = pb.start()

                // Write code to stdin
                val writer = PrintWriter(java.io.OutputStreamWriter(process.outputStream, "UTF-8"), true)
                writer.print(code)
                writer.close()

                // Read stdout
                val stdoutReader = BufferedReader(InputStreamReader(process.inputStream, "UTF-8"))
                var line: String?
                while (true) {
                    line = stdoutReader.readLine()
                    if (line == null) break
                    out(line)
                    allLines.add(RunLine(RunStream.STDOUT, line))
                }
                stdoutReader.close()

                // Read stderr
                val stderrReader = BufferedReader(InputStreamReader(process.errorStream, "UTF-8"))
                while (true) {
                    line = stderrReader.readLine()
                    if (line == null) break
                    err(line)
                    allLines.add(RunLine(RunStream.STDERR, line))
                }
                stderrReader.close()

                exitCode = process.waitFor()
            } catch (e: Exception) {
                err("Python error: ${e.message}")
                exitCode = -1
            }

            system("=".repeat(40))
            val end = System.currentTimeMillis()
            val session = RunSession(
                id = "py-$start",
                engineId = EngineId.PY,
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
}
