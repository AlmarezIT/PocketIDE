package com.pocketcode.app.data.workspace.run

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CSharpEngine(private val context: Context) : AbstractRunEngine(EngineId.CSHARP) {

    override val isAvailable: Boolean = isDotnetAvailable()
    override val unavailableReason: String? = if (isAvailable) null else "dotnet not found in PATH"
    override val extensions: List<String> = listOf("cs", "csx")

    private fun isDotnetAvailable(): Boolean {
        return try {
            val pb = ProcessBuilder("dotnet", "--version")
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
            system("C# engine — running $path")
            system("=".repeat(40))

            var exitCode: Int
            val allLines = mutableListOf<RunLine>()
            try {
                val csFile = java.io.File(path)
                if (!csFile.exists()) {
                    csFile.parentFile?.mkdirs()
                    csFile.createNewFile()
                }
                java.io.FileWriter(csFile).use { it.write(code) }

                val csprojFile = java.io.File(csFile.parent, "Program.csproj")
                java.io.FileWriter(csprojFile).use { writer ->
                    writer.write("""<Project Sdk="Microsoft.NET.Sdk">
  <PropertyGroup>
    <OutputType>Exe</OutputType>
    <TargetFramework>net8.0</TargetFramework>
    <ImplicitUsings>enable</ImplicitUsings>
    <Nullable>enable</Nullable>
  </PropertyGroup>
</Project>
""")
                }

                val runResult = runCommand(listOf("dotnet", "run", "--project", csFile.parent))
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
                err("C# error: ${e.message}")
                exitCode = -1
            }

            system("=".repeat(40))
            val end = System.currentTimeMillis()
            val session = RunSession(
                id = "cs-$start",
                engineId = EngineId.CSHARP,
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
