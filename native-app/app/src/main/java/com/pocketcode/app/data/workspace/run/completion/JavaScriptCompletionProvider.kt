package com.pocketcode.app.data.workspace.run.completion

import kotlin.comparisons.compareBy
import kotlin.comparisons.thenBy

class JavaScriptCompletionProvider : CompletionProvider {

    override val languageId: String = "js"

    private val keywords = listOf(
        "break", "case", "catch", "class", "const", "continue", "debugger", "default",
        "delete", "do", "else", "export", "extends", "finally", "for", "function", "if",
        "import", "in", "instanceof", "new", "return", "super", "switch", "this", "throw",
        "try", "typeof", "var", "void", "while", "with", "yield", "async", "await",
        "let", "static",
    )

    private val globals = listOf(
        "Array", "Boolean", "Date", "Error", "EvalError", "Function", "JSON", "Map",
        "Math", "Number", "Object", "Promise", "Proxy", "RangeError", "ReferenceError",
        "RegExp", "Set", "String", "Symbol", "SyntaxError", "TypeError", "URIError",
        "WeakMap", "WeakSet", "ArrayBuffer", "SharedArrayBuffer", "Atomics",
        "console", "document", "window", "setTimeout", "setInterval", "clearTimeout",
        "clearInterval", "fetch", "location", "localStorage", "sessionStorage",
    )

    override fun provide(context: CompletionContext): List<CompletionItem> {
        val prefix = context.currentWord.lowercase()
        val items = mutableListOf<CompletionItem>()
        for (kw in keywords) {
            if (kw.lowercase().startsWith(prefix)) {
                items.add(CompletionItem(kw, "keyword", kw, CompletionKind.KEYWORD, 10))
            }
        }
        for (g in globals) {
            if (g.lowercase().startsWith(prefix)) {
                items.add(CompletionItem(g, "global", g, CompletionKind.CLASS, 20))
            }
        }
        return items.sortedWith(compareBy<CompletionItem>({ it.priority })
            .thenBy { it.label.lowercase() })
    }
}
