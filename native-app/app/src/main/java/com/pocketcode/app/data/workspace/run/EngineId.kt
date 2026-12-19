package com.pocketcode.app.data.workspace.run

/** Stable id for each run engine. */
enum class EngineId(
    /** Legacy language kind id this engine runs by default. */
    val kind: String,
    /** Human-readable engine display name. */
    val displayName: String,
    /** Human-readable runtime name. */
    val runtime: String,
) {
    JS("js", "JavaScript", "Node.js"),
    PY("py", "Python", "CPython"),
    SQL("sql", "SQL", "SQLite"),
    LUA("lua", "Lua", "Lua"),
    JAVA("java", "Java", "Javac + java"),
    ONLINE("online", "Online (Judge0)", "HTTPS fallback"),
    TERMINAL("terminal", "Terminal", "Shell (sh)"),
    C("c", "C", "GCC"),
    CPP("cpp", "C++", "G++"),
    CSHARP("cs", "C#", ".NET"),
    PERL("pl", "Perl", "Perl"),
}

/** Result of attempting to run a file. */
data class RunResult(
    val engineId: EngineId,
    val exitCode: Int?,
    val stdout: String,
    val stderr: String,
    val durationMs: Long,
    val error: String?,
)

/** A single line of console output, with a stream tag. */
data class RunLine(
    val stream: RunStream,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

enum class RunStream { STDOUT, STDERR, SYSTEM }

/** State of a run session. */
enum class RunSessionState { IDLE, RUNNING, FINISHED, ERROR, STOPPED }

/** Active run session. */
data class RunSession(
    val id: String,
    val engineId: EngineId,
    val path: String,
    val state: RunSessionState = RunSessionState.IDLE,
    val lines: List<RunLine> = emptyList(),
    val exitCode: Int? = null,
    val startedAtMs: Long = 0,
    val finishedAtMs: Long = 0,
)
