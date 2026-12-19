package com.pocketcode.app.data.workspace.run.completion

import kotlin.comparisons.compareBy
import kotlin.comparisons.thenBy

class PerlCompletionProvider : CompletionProvider {

    override val languageId: String = "pl"

    private val keywords = listOf(
        "if", "unless", "while", "until", "for", "foreach", "foreach", "sub", "package",
        "use", "require", "my", "local", "our", "our", "state", "return", "die", "warn",
        "print", "say", "printf", "sprintf", "open", "close", "read", "write", "print",
        "chomp", "chop", "split", "join", "grep", "map", "sort", "reverse", "pop", "push",
        "shift", "unshift", "splice", "keys", "values", "each", "exists", "defined",
        "defined", "undef", "ref", "bless", "tie", "tied", "untie", "dbmopen", "dbmclose",
        "select", "select", "fcntl", "ioctl", "sysopen", "sysread", "syswrite", "sysseek",
        "pack", "unpack", "vec", "pos", "length", "index", "rindex", "substr",
        "sprintf", "printf", "printf", "printf",
    )

    override fun provide(context: CompletionContext): List<CompletionItem> {
        val prefix = context.currentWord.lowercase()
        val items = mutableListOf<CompletionItem>()
        for (kw in keywords) {
            if (kw.lowercase().startsWith(prefix)) {
                items.add(CompletionItem(kw, "keyword", kw, CompletionKind.KEYWORD, 10))
            }
        }
        return items.sortedWith(compareBy<CompletionItem>({ it.priority })
            .thenBy { it.label.lowercase() })
    }
}
