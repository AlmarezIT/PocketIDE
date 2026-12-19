package com.pocketcode.app.data.workspace.run

import org.junit.Assert.assertEquals
import org.junit.Test

class SqlEngineTest {

    @Test
    fun splitStatementsHandlesMultipleStatements() {
        val sql = "CREATE TABLE t (id INTEGER);\nINSERT INTO t VALUES (1);\nSELECT * FROM t;"
        val statements = splitStatementsPure(sql)
        assertEquals(3, statements.size)
        assertEquals("CREATE TABLE t (id INTEGER);", statements[0])
        assertEquals("INSERT INTO t VALUES (1);", statements[1])
        assertEquals("SELECT * FROM t;", statements[2])
    }

    @Test
    fun splitStatementsHandlesSemicolonsInStrings() {
        val sql = "INSERT INTO t VALUES ('a;b;c');\nSELECT * FROM t;"
        val statements = splitStatementsPure(sql)
        assertEquals(2, statements.size)
        assertEquals("INSERT INTO t VALUES ('a;b;c');", statements[0])
        assertEquals("SELECT * FROM t;", statements[1])
    }

    @Test
    fun splitStatementsHandlesDoubleQuotedStrings() {
        val sql = "INSERT INTO t VALUES (\"a;b\");\nSELECT * FROM t;"
        val statements = splitStatementsPure(sql)
        assertEquals(2, statements.size)
        assertEquals("INSERT INTO t VALUES (\"a;b\");", statements[0])
        assertEquals("SELECT * FROM t;", statements[1])
    }

    @Test
    fun splitStatementsIgnoresTrailingSemicolon() {
        val sql = "SELECT * FROM t;;"
        val statements = splitStatementsPure(sql)
        assertEquals(2, statements.size)
    }

    @Test
    fun splitStatementsEmptyInput() {
        val statements = splitStatementsPure("")
        assertEquals(0, statements.size)
    }
}
