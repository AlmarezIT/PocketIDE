package com.pocketcode.app.data.workspace.run.completion

import kotlin.comparisons.compareBy
import kotlin.comparisons.thenBy

class CSharpCompletionProvider : CompletionProvider {

    override val languageId: String = "cs"

    private val keywords = listOf(
        "abstract", "add", "alias", "ascending", "async", "await", "base", "bool", "break",
        "byte", "case", "catch", "char", "checked", "class", "const", "continue", "decimal",
        "default", "delegate", "descending", "do", "double", "dynamic", "else", "enum",
        "equals", "event", "explicit", "extern", "false", "finally", "fixed", "float", "for",
        "foreach", "from", "get", "global", "goto", "group", "if", "implicit", "in",
        "int", "interface", "into", "is", "join", "let", "lock", "long", "nameof", "new",
        "null", "object", "operator", "out", "override", "params", "partial", "private",
        "protected", "public", "readonly", "ref", "remove", "return", "sbyte", "sealed",
        "select", "set", "short", "sizeof", "stackalloc", "static", "string", "struct",
        "switch", "this", "throw", "true", "try", "typeof", "uint", "ulong", "unchecked",
        "unsafe", "ushort", "using", "value", "var", "virtual", "void", "volatile", "where",
        "while", "yield",
    )

    private val commonTypes = listOf(
        "object", "string", "int", "long", "short", "byte", "sbyte", "uint", "ulong", "ushort",
        "float", "double", "decimal", "char", "bool", "void", "DateTime", "DateTimeOffset",
        "TimeSpan", "Guid", "List", "Dictionary", "HashSet", "Queue", "Stack", "SortedList",
        "SortedDictionary", "SortedSet", "LinkedList", "Array", "ArrayList", "Hashtable",
        "StringBuilder", "Math", "Environment", "Process", "Thread", "Task", "Task",
        "Exception", "Exception", "ArgumentException", "InvalidOperationException",
        "NullReferenceException", "File", "FileInfo", "Directory", "DirectoryInfo",
        "FileStream", "StreamReader", "StreamWriter", "BinaryReader", "BinaryWriter",
        "Console", "Console", "ConsoleColor", "Encoding",
        "IEnumerable", "ICollection", "IList", "IDictionary", "IDictionary",
        "IQueryable", "IQueryable", "IComparable", "IComparer", "IEqualityComparer",
        "Func", "Action", "Predicate", "Task", "Task", "Task",
        "CancellationToken", "CancellationTokenSource", "TaskScheduler",
    )

    override fun provide(context: CompletionContext): List<CompletionItem> {
        val prefix = context.currentWord.lowercase()
        val items = mutableListOf<CompletionItem>()
        for (kw in keywords) {
            if (kw.lowercase().startsWith(prefix)) {
                items.add(CompletionItem(kw, "keyword", kw, CompletionKind.KEYWORD, 10))
            }
        }
        for (t in commonTypes) {
            if (t.lowercase().startsWith(prefix)) {
                items.add(CompletionItem(t, "type", t, CompletionKind.CLASS, 20))
            }
        }
        return items.sortedWith(compareBy<CompletionItem>({ it.priority })
            .thenBy { it.label.lowercase() })
    }
}
