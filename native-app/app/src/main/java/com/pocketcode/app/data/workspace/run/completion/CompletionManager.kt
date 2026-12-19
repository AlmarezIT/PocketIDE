package com.pocketcode.app.data.workspace.run.completion

class CompletionManager {

    private val providers = mutableMapOf<String, CompletionProvider>()

    init {
        register(CCompletionProvider())
        register(CppCompletionProvider())
        register(CSharpCompletionProvider())
        register(JavaCompletionProvider())
        register(JavaScriptCompletionProvider())
        register(PythonCompletionProvider())
        register(PerlCompletionProvider())
        register(SqlCompletionProvider())
    }

    fun register(provider: CompletionProvider) {
        providers[provider.languageId] = provider
    }

    fun provide(kind: String, context: CompletionContext): List<CompletionItem> {
        return providers[kind]?.provide(context) ?: emptyList()
    }
}
