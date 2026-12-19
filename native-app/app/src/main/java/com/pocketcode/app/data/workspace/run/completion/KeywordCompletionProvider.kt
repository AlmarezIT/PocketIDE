package com.pocketcode.app.data.workspace.run.completion

import kotlin.comparisons.compareBy
import kotlin.comparisons.thenBy

class KeywordCompletionProvider(
    override val languageId: String,
    private val keywords: List<String>,
) : CompletionProvider {

    override fun provide(context: CompletionContext): List<CompletionItem> {
        val prefix = context.currentWord.lowercase()
        return keywords
            .filter { kw -> kw.lowercase().startsWith(prefix) }
            .map { kw -> CompletionItem(kw, "keyword", kw, CompletionKind.KEYWORD, 10) }
            .sortedWith(compareBy<CompletionItem>({ it.priority })
                .thenBy { it.label.lowercase() })
    }
}
