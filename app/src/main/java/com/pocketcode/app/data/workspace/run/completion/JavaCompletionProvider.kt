package com.pocketcode.app.data.workspace.run.completion

import kotlin.comparisons.compareBy
import kotlin.comparisons.thenBy

class JavaCompletionProvider : CompletionProvider {

    override val languageId: String = "java"

    private val keywords = listOf(
        "abstract", "assert", "boolean", "break", "byte", "case", "catch", "class",
        "const", "continue", "default", "do", "double", "else", "enum", "exports", "extends",
        "final", "finally", "float", "for", "goto", "if", "implements", "import", "instanceof",
        "int", "interface", "long", "module", "native", "new", "non-sealed", "open", "opens",
        "package", "private", "protected", "provides", "public", "record", "requires",
        "return", "sealed", "short", "static", "strictfp", "super", "switch", "synchronized",
        "this", "throw", "throws", "to", "transient", "try", "uses", "var", "void", "volatile",
        "while", "with", "yield",
    )

    private val commonClasses = listOf(
        "String", "Integer", "Long", "Double", "Float", "Boolean", "Character", "Void",
        "List", "ArrayList", "LinkedList", "Map", "HashMap", "LinkedHashMap", "TreeMap",
        "Set", "HashSet", "LinkedHashSet", "TreeSet", "Queue", "PriorityQueue", "Deque",
        "ArrayDeque", "Stack", "Collections", "Arrays", "Collections",
        "StringBuilder", "StringBuffer", "Math", "System", "Thread", "Runnable",
        "Exception", "RuntimeException", "NullPointerException", "IllegalArgumentException",
        "IOException", "FileInputStream", "FileOutputStream", "FileReader", "FileWriter",
        "BufferedReader", "BufferedWriter", "InputStreamReader", "OutputStreamWriter",
        "LocalDate", "LocalTime", "LocalDateTime", "Instant", "Duration", "Period",
        "Optional", "OptionalInt", "OptionalLong", "OptionalDouble",
        "Predicate", "Function", "Consumer", "Supplier", "Comparator",
        "Stream", "Collectors", "Optional",
    )

    override fun provide(context: CompletionContext): List<CompletionItem> {
        val prefix = context.currentWord.lowercase()
        val items = mutableListOf<CompletionItem>()
        for (kw in keywords) {
            if (kw.lowercase().startsWith(prefix)) {
                items.add(CompletionItem(kw, "keyword", kw, CompletionKind.KEYWORD, 10))
            }
        }
        for (c in commonClasses) {
            if (c.lowercase().startsWith(prefix)) {
                items.add(CompletionItem(c, "class", c, CompletionKind.CLASS, 20))
            }
        }
        return items.sortedWith(compareBy<CompletionItem>({ it.priority })
            .thenBy { it.label.lowercase() })
    }
}
