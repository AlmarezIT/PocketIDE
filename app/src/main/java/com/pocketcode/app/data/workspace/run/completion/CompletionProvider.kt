package com.pocketcode.app.data.workspace.run.completion

import kotlin.comparisons.compareBy
import kotlin.comparisons.thenBy

data class CompletionContext(
    val text: String,
    val line: Int,
    val col: Int,
    val languageId: String,
    val prefix: String,
    val suffix: String,
    val currentWord: String,
    val charBefore: Char?,
    val charAfter: Char?,
)

data class CompletionItem(
    val label: String,
    val detail: String? = null,
    val insertText: String,
    val kind: CompletionKind,
    val priority: Int = 0,
    val documentation: String? = null,
)

enum class CompletionKind {
    KEYWORD, FUNCTION, METHOD, CLASS, VARIABLE, FIELD, PROPERTY,
    CONSTANT, INTERFACE, ENUM, SNIPPET, TEXT, OPERATOR,
}

interface CompletionProvider {
    val languageId: String
    fun provide(context: CompletionContext): List<CompletionItem>
}

fun currentWord(text: String, line: Int, col: Int): String {
    val lines = text.lines()
    val lineText = lines.elementAtOrElse(line) { "" }
    val before = lineText.take(col.coerceAtMost(lineText.length))
    var lastNonWord = -1
    for (i in before.indices) {
        val ch = before[i]
        if (!ch.isLetterOrDigit() && ch != '_' && ch != '$' && ch != '.' && ch != '-') {
            lastNonWord = i
        }
    }
    val start = lastNonWord + 1
    return before.substring(start).takeWhile { ch ->
        ch.isLetterOrDigit() || ch == '_' || ch == '$' || ch == '.' || ch == '-'
    }
}

fun currentWordStart(text: String, line: Int, col: Int): Int {
    val lines = text.lines()
    val lineText = lines.elementAtOrElse(line) { "" }
    val before = lineText.take(col.coerceAtMost(lineText.length))
    var lastNonWord = -1
    for (i in before.indices) {
        val c = before[i]
        if (!c.isLetterOrDigit() && c != '_' && c != '$' && c != '.' && c != '-') {
            lastNonWord = i
        }
    }
    return lastNonWord + 1
}

fun filterByPrefix(items: List<CompletionItem>, prefix: String): List<CompletionItem> {
    if (prefix.isEmpty()) return items
    val lower = prefix.lowercase()
    return items.filter { it.label.lowercase().startsWith(lower) }
        .sortedWith(compareBy<CompletionItem>({ it.priority })
            .thenBy { it.label.lowercase() })
}
