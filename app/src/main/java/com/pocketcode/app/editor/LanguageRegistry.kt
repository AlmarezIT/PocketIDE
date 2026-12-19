package com.pocketcode.app.editor

/**
 * Language registry ported from `src/languages.mjs` and reconciled with the
 * legacy `EXT` / `LG` maps in `src/app.js` (see docs/NATIVE_MIGRATION.md §1.3).
 *
 * - [LanguageDef.extensions] is the fine-grained registry used for syntax
 *   highlighting, completions and future lint/runtime integration.
 * - [Languages.legacyKindForPath] returns the 18-kind id used for run /
 *   template / key-bar compatibility (`js`, `py`, `html`, ..., `form`, `txt`).
 */
data class LanguageDef(
    val id: String,
    val name: String,
    val extensions: List<String>,
    val legacyKind: String,
    val capabilities: Int,
    val iconColor: Long,
    val iconLabel: String,
    val snippetPrefixes: List<String> = emptyList(),
    val projectFiles: List<String> = emptyList(),
) {
    val canEdit: Boolean get() = capabilities and CAP_EDIT != 0
    val canAnalyze: Boolean get() = capabilities and CAP_ANALYZE != 0
    val canRun: Boolean get() = capabilities and CAP_RUN != 0
    val canFormat: Boolean get() = capabilities and CAP_FORMAT != 0
}

const val CAP_EDIT = 1
const val CAP_ANALYZE = 2
const val CAP_RUN = 4
const val CAP_FORMAT = 8

object Languages {
    private fun lang(
        id: String,
        name: String,
        extensions: List<String>,
        legacyKind: String,
        capabilities: Int,
        iconColor: Long,
        iconLabel: String,
        snippetPrefixes: List<String> = emptyList(),
        projectFiles: List<String> = emptyList(),
    ) = LanguageDef(
        id, name, extensions, legacyKind, capabilities, iconColor, iconLabel,
        snippetPrefixes, projectFiles,
    )

    /** All languages registered in `src/languages.mjs` (22 entries). */
    val ALL: List<LanguageDef> = listOf(
        lang("js", "JavaScript", listOf("js", "mjs", "cjs"), "js", CAP_EDIT or CAP_ANALYZE or CAP_RUN or CAP_FORMAT, 0xFFF0B400, "JS", listOf("clg", "log", "fn", "for", "if", "imp", "exp"), listOf("package.json")),
        lang("ts", "TypeScript", listOf("ts", "mts", "cts"), "js", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFF3178C6, "TS", listOf("clg", "log", "fn", "interface", "type"), listOf("tsconfig.json", "package.json")),
        lang("jsx", "JSX", listOf("jsx"), "js", CAP_EDIT or CAP_ANALYZE or CAP_RUN or CAP_FORMAT, 0xFFF0B400, "JSX", listOf("clg", "component", "rfc", "useState", "useEffect"), listOf("package.json")),
        lang("tsx", "TSX", listOf("tsx"), "js", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFF3178C6, "TSX", listOf("clg", "component", "rfc", "useState", "useEffect", "interface"), listOf("tsconfig.json", "package.json")),
        lang("py", "Python", listOf("py", "pyw"), "py", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFF3E7BFA, "PY", listOf("def", "class", "ifmain", "pr", "inp"), listOf("requirements.txt", "pyproject.toml", "setup.py")),
        lang("html", "HTML", listOf("html", "htm"), "html", CAP_EDIT or CAP_ANALYZE or CAP_RUN or CAP_FORMAT, 0xFFE8590C, "H", listOf("div", "span", "a", "img", "link", "script", "style"), listOf("index.html")),
        lang("css", "CSS", listOf("css"), "css", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFFA64CDB, "C", listOf("cls", "id", "flex", "grid", "media"), listOf("styles.css", "style.css")),
        lang("json", "JSON", listOf("json"), "json", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFF7B7F87, "{}", emptyList(), listOf("package.json", "tsconfig.json", "composer.json", "go.mod")),
        lang("md", "Markdown", listOf("md", "markdown"), "md", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFF5F6368, "M", listOf("h1", "h2", "code", "list", "table"), listOf("README.md")),
        lang("java", "Java", listOf("java"), "java", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFFE76F00, "J", listOf("psvm", "sout", "class", "fori", "ifn"), listOf("pom.xml", "build.gradle", "Main.java")),
        lang("kt", "Kotlin", listOf("kt", "kts"), "kt", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFF7F52FF, "K", listOf("main", "fun", "class", "for", "ifn"), listOf("build.gradle.kts", "settings.gradle.kts")),
        lang("c", "C", listOf("c", "h"), "cpp", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFF5C8DBC, "C", listOf("main", "inc", "for", "if", "printf"), listOf("Makefile", "CMakeLists.txt")),
        lang("cpp", "C++", listOf("cpp", "cc", "cxx", "hpp", "hh"), "cpp", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFF5C8DBC, "C+", listOf("main", "inc", "cout", "class", "for"), listOf("Makefile", "CMakeLists.txt")),
        lang("cs", "C#", listOf("cs"), "cs", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFF68217A, "C#", listOf("class", "for", "if", "prop", "ctor"), listOf("*.csproj")),
        lang("rs", "Rust", listOf("rs"), "rs", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFFB7410E, "RS", listOf("fn", "impl", "struct", "enum", "main"), listOf("Cargo.toml")),
        lang("go", "Go", listOf("go"), "go", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFF00ADD8, "GO", listOf("func", "main", "for", "if", "import"), listOf("go.mod")),
        lang("php", "PHP", listOf("php", "phtml"), "php", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFF777BB4, "PHP", listOf("class", "function", "for", "if", "echo"), listOf("composer.json")),
        lang("sql", "SQL", listOf("sql"), "sql", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFFC0392B, "SQL", listOf("select", "insert", "update", "create"), listOf("schema.sql")),
        lang("yaml", "YAML", listOf("yml", "yaml"), "yaml", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFFCB171E, "Y", emptyList(), listOf("docker-compose.yml", ".github/workflows/*.yml")),
        lang("xml", "XML", listOf("xml", "svg"), "xml", CAP_EDIT or CAP_ANALYZE or CAP_FORMAT, 0xFFE8590C, "<>", emptyList(), listOf("pom.xml", "build.xml", "AndroidManifest.xml")),
        lang("txt", "Plain text", listOf("txt", "text", "log"), "txt", CAP_EDIT, 0xFF7B7F87, "·"),
        lang("form", "Swing Form", listOf("form.json"), "form", CAP_EDIT or CAP_ANALYZE, 0xFF3574F0, "UI"),
    )

    val byId: Map<String, LanguageDef> = ALL.associateBy { it.id }

    /** Port of `EXT_TO_LANG` (extension lowercase, no dot). */
    val byExtension: Map<String, String> = buildMap {
        for (def in ALL) {
            for (raw in def.extensions) {
                val ext = raw.lowercase().removePrefix(".")
                put(ext, def.id)
            }
        }
    }

    /** Legacy `EXT` map from `src/app.js` (kept for reference / compatibility tests). */
    val LEGACY_EXT_MAP: Map<String, String> = mapOf(
        "js" to "js", "mjs" to "js", "jsx" to "js", "ts" to "js", "tsx" to "js",
        "py" to "py", "html" to "html", "htm" to "html", "css" to "css",
        "json" to "json", "md" to "md", "java" to "java", "kt" to "kt", "kts" to "kt",
        "c" to "cpp", "h" to "cpp", "cpp" to "cpp", "cc" to "cpp", "hpp" to "cpp",
        "cs" to "cs", "rs" to "rs", "go" to "go", "php" to "php", "sql" to "sql",
        "yml" to "yaml", "yaml" to "yaml", "xml" to "xml", "svg" to "xml",
    )

    /** Legacy `LG` display names (keys = the 18 key-bar language kinds). */
    val LEGACY_KIND_NAMES: Map<String, String> = linkedMapOf(
        "js" to "JavaScript", "py" to "Python", "html" to "HTML", "css" to "CSS",
        "json" to "JSON", "md" to "Markdown", "java" to "Java", "kt" to "Kotlin",
        "cpp" to "C/C++", "cs" to "C#", "rs" to "Rust", "go" to "Go", "php" to "PHP",
        "sql" to "SQL", "yaml" to "YAML", "xml" to "XML", "form" to "Swing Form",
        "txt" to "Plain text",
    )

    /** The 18 key-bar language kinds in stable order (keys of legacy `LG`). */
    val KEY_BAR_LANGUAGE_IDS: List<String> = LEGACY_KIND_NAMES.keys.toList()

    fun byIdOrNull(id: String?): LanguageDef? = if (id == null) null else byId[id]

    fun get(id: String): LanguageDef = byId[id] ?: byId.getValue("txt")

    /** Port of `isFormFile`: `/\.form\.json$/i`. */
    fun isFormFile(path: String?): Boolean {
        if (path == null) return false
        return path.endsWith(".form.json", ignoreCase = true)
    }

    /** Port of `languageForExtension` from `src/languages.mjs`. */
    fun languageForExtension(ext: String): String {
        val key = ext.lowercase().removePrefix(".")
        return byExtension[key] ?: "txt"
    }

    /**
     * Port of `languageForPath` (plus the `isFormFile` check used by `kind()`
     * in `src/app.js`, so `*.form.json` resolves to `form`).
     */
    fun languageForPath(path: String?): String {
        if (path.isNullOrEmpty()) return "txt"
        if (isFormFile(path)) return "form"
        val base = path.substringAfterLast('/')
        val dot = base.lastIndexOf('.')
        if (dot < 0 || dot == base.length - 1) return "txt"
        return languageForExtension(base.substring(dot + 1))
    }

    /** Legacy `kind(path)`: form, else EXT lookup, else txt. */
    fun legacyKindForPath(path: String?): String {
        if (path.isNullOrEmpty()) return "txt"
        if (isFormFile(path)) return "form"
        val ext = path.substringAfterLast('/').substringAfterLast('.', "").lowercase()
        return LEGACY_EXT_MAP[ext] ?: "txt"
    }

    fun legacyKindForLanguage(languageId: String): String = byId[languageId]?.legacyKind ?: "txt"

    fun legacyKindName(kind: String): String = LEGACY_KIND_NAMES[kind] ?: "Plain text"

    /** Highlight kind used by the tokenizer for a language id. */
    fun highlightKindForLanguage(languageId: String): String {
        val legacy = legacyKindForLanguage(languageId)
        return if (legacy in KEY_BAR_LANGUAGE_IDS) legacy else "txt"
    }

    fun isRunnable(languageId: String): Boolean = byId[languageId]?.canRun == true

    fun hasFormat(languageId: String): Boolean = byId[languageId]?.canFormat == true

    /** Legacy LSnippet prefixes for a path, used by abbreviation/inline suggestion logic. */
    fun snippetPrefixesForLanguage(languageId: String): List<String> = byId[languageId]?.snippetPrefixes.orEmpty()

    /** Line comment token used by toggle-comment; null when the language has no line comment. */
    fun lineComment(kind: String): String? = when (kind) {
        "js", "java", "kt", "cpp", "cs", "rs", "go", "php" -> "//"
        "py" -> "#"
        "sql" -> "--"
        "yaml" -> "#"
        else -> null
    }

    /** Block comment pair used by toggle-comment for markup/CSS languages. */
    fun blockComment(kind: String): Pair<String, String>? = when (kind) {
        "html", "xml" -> "<!--" to "-->"
        "css" -> "/*" to "*/"
        else -> null
    }
}
