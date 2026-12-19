package com.pocketcode.app.data.workspace.run.completion

import kotlin.comparisons.compareBy
import kotlin.comparisons.thenBy

class PythonCompletionProvider : CompletionProvider {

    override val languageId: String = "py"

    private val keywords = listOf(
        "False", "None", "True", "and", "as", "assert", "async", "await", "break",
        "class", "continue", "def", "del", "elif", "else", "except", "finally", "for",
        "from", "global", "if", "import", "in", "is", "lambda", "nonlocal", "not",
        "or", "pass", "raise", "return", "try", "while", "with", "yield",
    )

    private val builtins = listOf(
        "abs", "all", "any", "ascii", "bin", "bool", "breakpoint", "bytearray", "bytes",
        "callable", "chr", "classmethod", "compile", "complex", "copyright", "credits",
        "delattr", "dict", "dir", "divmod", "enumerate", "eval", "exec", "exit", "filter",
        "float", "format", "frozenset", "getattr", "globals", "hasattr", "hash",
        "help", "hex", "id", "input", "int", "isinstance", "issubclass", "iter", "len",
        "license", "list", "locals", "map", "max", "memoryview", "min", "next", "object",
        "oct", "open", "ord", "pow", "print", "quit", "range", "repr", "reversed", "round",
        "set", "setattr", "slice", "sorted", "staticmethod", "str", "sum", "super",
        "tuple", "type", "vars", "zip",
    )

    override fun provide(context: CompletionContext): List<CompletionItem> {
        val prefix = context.currentWord.lowercase()
        val items = mutableListOf<CompletionItem>()
        for (kw in keywords) {
            if (kw.lowercase().startsWith(prefix)) {
                items.add(CompletionItem(kw, "keyword", kw, CompletionKind.KEYWORD, 10))
            }
        }
        for (b in builtins) {
            if (b.lowercase().startsWith(prefix)) {
                items.add(CompletionItem(b, "builtin", b, CompletionKind.FUNCTION, 20))
            }
        }
        return items.sortedWith(compareBy<CompletionItem>({ it.priority })
            .thenBy { it.label.lowercase() })
    }
}
