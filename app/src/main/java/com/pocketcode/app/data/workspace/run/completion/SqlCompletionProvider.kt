package com.pocketcode.app.data.workspace.run.completion

import kotlin.comparisons.compareBy
import kotlin.comparisons.thenBy

class SqlCompletionProvider : CompletionProvider {

    override val languageId: String = "sql"

    private val keywords = listOf(
        "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "SET", "DELETE",
        "FROM", "JOIN", "INNER", "LEFT", "RIGHT", "FULL", "OUTER", "CROSS", "ON", "USING",
        "GROUP", "BY", "ORDER", "HAVING", "LIMIT", "OFFSET", "UNION", "ALL", "INTERSECT",
        "EXCEPT", "DISTINCT", "AS", "AND", "OR", "NOT", "IN", "LIKE", "BETWEEN", "IS",
        "NULL", "NOT", "EXISTS", "CREATE", "TABLE", "DROP", "ALTER", "ADD", "DROP COLUMN",
        "RENAME", "INDEX", "VIEW", "TRIGGER", "PROCEDURE", "FUNCTION", "GRANT", "REVOKE",
        "COMMIT", "ROLLBACK", "BEGIN", "TRANSACTION", "BEGIN", "COMMIT", "ROLLBACK",
        "CREATE", "INDEX", "ON", "UNIQUE", "PRIMARY", "KEY", "FOREIGN", "REFERENCES",
        "CHECK", "DEFAULT", "NULL", "NOT", "AUTOINCREMENT", "AUTO_INCREMENT", "SERIAL",
    )

    private val functions = listOf(
        "COUNT", "SUM", "AVG", "MIN", "MAX", "LENGTH", "LEN", "UPPER", "LOWER", "TRIM",
        "SUBSTRING", "LEFT", "RIGHT", "ROUND", "ABS", "CEIL", "FLOOR", "RAND", "NOW",
        "CURRENT_DATE", "CURRENT_TIME", "CURRENT_TIMESTAMP", "DATE", "TIME", "YEAR",
        "MONTH", "DAY", "HOUR", "MINUTE", "SECOND", "STR_TO_DATE", "DATE_FORMAT",
        "CAST", "CONVERT", "ISNULL", "COALESCE", "NULLIF",
    )

    override fun provide(context: CompletionContext): List<CompletionItem> {
        val prefix = context.currentWord.uppercase()
        val items = mutableListOf<CompletionItem>()
        for (kw in keywords) {
            if (kw.startsWith(prefix)) {
                items.add(CompletionItem(kw, "keyword", kw, CompletionKind.KEYWORD, 10))
            }
        }
        for (f in functions) {
            if (f.startsWith(prefix)) {
                items.add(CompletionItem(f, "function", f + "(", CompletionKind.FUNCTION, 20))
            }
        }
        return items.sortedWith(compareBy<CompletionItem>({ it.priority })
            .thenBy { it.label.uppercase() })
    }
}
