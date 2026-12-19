package com.pocketcode.app.data.workspace.run.completion

import kotlin.comparisons.compareBy
import kotlin.comparisons.thenBy

class CppCompletionProvider : CompletionProvider {

    override val languageId: String = "cpp"

    private val keywords = listOf(
        "alignas", "alignof", "and", "and_eq", "asm", "atomic_cancel", "atomic_commit",
        "atomic_noexcept", "auto", "bitand", "bitor", "bool", "break", "case", "catch",
        "char", "char8_t", "char16_t", "char32_t", "class", "compl", "concept", "const",
        "const_cast", "consteval", "constexpr", "constinit", "continue", "co_await",
        "co_return", "co_yield", "decltype", "default", "delete", "do", "dynamic_cast",
        "else", "enum", "explicit", "export", "extern", "false", "float", "for", "friend",
        "goto", "if", "inline", "int", "long", "mutable", "namespace", "new", "noexcept",
        "not", "not_eq", "nullptr", "operator", "or", "or_eq", "private", "protected",
        "public", "register", "reinterpret_cast", "requires", "return", "short", "signed",
        "sizeof", "static", "static_assert", "static_cast", "struct", "switch", "template",
        "this", "thread_local", "throw", "true", "try", "typedef", "typeid", "typename",
        "typedef", "typeid", "typename", "union", "unsigned", "using", "uuid", "virtual",
        "void", "wchar_t", "while", "xor", "xor_eq",
    )

    private val stdNames = listOf(
        "std", "cout", "cin", "cerr", "clog", "endl", "string", "vector", "list", "map",
        "set", "unordered_map", "unordered_set", "vector", "deque", "list", "forward_list",
        "array", "stack", "queue", "priority_queue", "algorithm", "sort", "find", "max",
        "min", "swap", "copy", "fill", "transform", "accumulate", "count", "find_if",
        "shared_ptr", "unique_ptr", "weak_ptr", "make_unique", "make_shared",
        "iostream", "fstream", "fstream", "sstream", "string", "string_view",
        "chrono", "thread", "mutex", "lock_guard", "unique_lock", "condition_variable",
        "atomic", "future", "promise", "async",
    )

    override fun provide(context: CompletionContext): List<CompletionItem> {
        val prefix = context.currentWord.lowercase()
        val items = mutableListOf<CompletionItem>()
        for (kw in keywords) {
            if (kw.lowercase().startsWith(prefix)) {
                items.add(CompletionItem(kw, "keyword", kw, CompletionKind.KEYWORD, 10))
            }
        }
        for (s in stdNames) {
            if (s.lowercase().startsWith(prefix)) {
                items.add(CompletionItem(s, "stdlib", s, CompletionKind.FUNCTION, 20))
            }
        }
        return items.sortedWith(compareBy<CompletionItem>({ it.priority })
            .thenBy { it.label.lowercase() })
    }
}
