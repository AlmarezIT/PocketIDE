package com.pocketcode.app.data.workspace.run

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * SQLite run engine using the Android framework `SQLiteDatabase` (public domain,
 * no extra dependency). Runs `.sql` files against an in-memory SQLite database
 * and streams result rows as console output.
 *
 * Available on all devices — no NDK required.
 */
open class SqlEngine(
    private val context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : AbstractRunEngine(EngineId.SQL) {

    override val isAvailable: Boolean = true
    override val unavailableReason: String? = null
    override val extensions: List<String> = listOf("sql", "db", "sqlite")

    private var db: SQLiteDatabase? = null

    override suspend fun run(path: String, code: String): RunSession {
        return withContext(io) {
            val start = System.currentTimeMillis()
            state.tryEmit(RunSessionState.RUNNING)
            clear()
            system("SQLite engine — running $path")
            system("=" .repeat(40))

            var exitCode: Int
            try {
                db = SQLiteDatabase.create(null) // in-memory database
                val statements = splitStatements(code)
                var lineCount = 0
                for (stmt in statements) {
                    val trimmed = stmt.trim()
                    if (trimmed.isEmpty()) continue
                    if (trimmed.uppercase().startsWith("SELECT") ||
                        trimmed.uppercase().startsWith("WITH")) {
                        val cursor = try {
                            db!!.rawQuery(trimmed, null)
                        } catch (e: SQLiteException) {
                            err("SQLite error: ${e.message}")
                            break
                        }
                        try {
                            val cols = cursor.columnNames
                            out(cols.joinToString(" | "))
                            out("-" .repeat(cols.joinToString(" | ").length))
                            while (cursor.moveToNext()) {
                                val row = (0 until cursor.columnCount).mapIndexed { i, _ ->
                                    cursor.getString(i) ?: "NULL"
                                }
                                out(row.joinToString(" | "))
                                lineCount++
                            }
                        } finally {
                            cursor.close()
                        }
                    } else {
                        db!!.execSQL(trimmed)
                        out("OK")
                    }
                }
                exitCode = 0
                system("=" .repeat(40))
                system("$lineCount row(s) returned.")
            } catch (e: Exception) {
                err("SQLite error: ${e.message}")
                exitCode = -1
            } finally {
                db?.close()
                db = null
            }

            val end = System.currentTimeMillis()
            val session = RunSession(
                id = "sql-$start",
                engineId = EngineId.SQL,
                path = path,
                state = if (exitCode == 0) RunSessionState.FINISHED else RunSessionState.ERROR,
                lines = output.replayCache.toList(), // snapshot
                exitCode = exitCode,
                startedAtMs = start,
                finishedAtMs = end,
            )
            state.tryEmit(session.state)
            session
        }
    }

    override suspend fun stdin(text: String) = Unit // SQLite is non-interactive

    override suspend fun stop() = Unit // SQLite is synchronous; nothing to stop

    override fun dispose() {
        db?.close()
        db = null
    }

    internal fun splitStatements(sql: String): List<String> = splitStatementsPure(sql)
}

/** Pure statement splitter — no Context needed, testable on the JVM. */
internal fun splitStatementsPure(sql: String): List<String> {
    val statements = mutableListOf<String>()
    val current = StringBuilder()
    var inString = false
    var stringChar: Char = ' '
    var i = 0
    while (i < sql.length) {
        val ch = sql[i]
        when {
            inString -> {
                current.append(ch)
                if (ch == stringChar) {
                    if (i + 1 < sql.length && sql[i + 1] == stringChar) {
                        current.append(sql[i + 1])
                        i++
                    } else {
                        inString = false
                    }
                }
            }
            ch == '\'' || ch == '"' -> {
                inString = true
                stringChar = ch
                current.append(ch)
            }
            ch == ';' -> {
                current.append(ch)
                val stmt = current.toString().trim()
                if (stmt.isNotEmpty()) statements.add(stmt)
                current.setLength(0)
            }
            else -> current.append(ch)
        }
        i++
    }
    val last = current.toString().trim()
    if (last.isNotEmpty()) statements.add(last)
    return statements
}
