package com.pocketcode.app.data.workspace

/** A symbol in a source file (class, function, method, etc.) for the Structure panel. */
data class CodeSymbol(
    val kind: SymbolKind,
    val name: String,
    /** 1-based line number. */
    val line: Int,
    /** 1-based column where the symbol starts. */
    val col: Int,
    /** Parent symbol name, if nested (e.g. a method inside a class). */
    val parent: String? = null,
)

enum class SymbolKind { CLASS, FUNCTION, METHOD, FIELD, INTERFACE, ENUM, OTHER }

/**
 * Extracts structure symbols from source text using simple regex heuristics.
 *
 * Pure Kotlin, no Android dependencies — unit testable on the JVM.
 * Supported languages: js/ts/jsx/tsx, py, java, kt, c/cpp, cs, rs, go, php.
 */
object StructureExtractor {

    /**
     * Extract symbols from [text] for the given [kind] (language id).
     *
     * Returns a flat list sorted by line then column. Nested symbols (methods
     * inside classes) carry their parent symbol name in [CodeSymbol.parent].
     */
    fun extract(kind: String, text: String): List<CodeSymbol> {
        return when (kind) {
            "js", "ts", "jsx", "tsx" -> jsTsExtract(text)
            "py" -> pythonExtract(text)
            "java" -> javaExtract(text)
            "kt" -> kotlinExtract(text)
            "cpp", "c", "h", "hpp" -> cppExtract(text)
            "cs" -> csharpExtract(text)
            "rs" -> rustExtract(text)
            "go" -> goExtract(text)
            "php" -> phpExtract(text)
            else -> emptyList()
        }.sortedWith(compareBy<CodeSymbol> { it.line }.thenBy { it.col })
    }

    // ------------------------------------------------------------------
    // JavaScript / TypeScript / JSX / TSX
    // ------------------------------------------------------------------

    private fun jsTsExtract(text: String): List<CodeSymbol> {
        val out = mutableListOf<CodeSymbol>()
        val lines = text.split("\n")

        var currentClass: String? = null
        val classRegex = Regex("""(?:export\s+)?(?:abstract\s+)?class\s+([A-Za-z_$][\w$]*)""")
        val functionRegex = Regex("""(?:export\s+)?(?:async\s+)?(?:function\s+([A-Za-z_$][\w$]*)|([A-Za-z_$][\w$]*)\s*[:=]\s*\(|([A-Za-z_$][\w$]*)\s*\()""")
        val arrowRegex = Regex("""([A-Za-z_$][\w$]*)\s*[:=]\s*\([^)]*\)\s*=>""")

        for ((i, rawLine) in lines.withIndex()) {
            val line = rawLine.trim()
            if (line == "}") {
                currentClass = null
            }
            val cm = classRegex.find(line)
            if (cm != null) {
                // Only treat as an open class scope if the class line opens a body brace.
                if (line.contains("{")) currentClass = cm.groupValues[1]
                val col = rawLine.indexOf(cm.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.CLASS, cm.groupValues[1], i + 1, col))
                continue
            }
            val fm = functionRegex.find(line)
            if (fm != null) {
                val name = fm.groupValues[1].takeIf { it.isNotEmpty() }
                    ?: fm.groupValues[2].takeIf { it.isNotEmpty() }
                    ?: fm.groupValues[3].takeIf { it.isNotEmpty() }
                if (name != null) {
                    val col = rawLine.indexOf(name) + 1
                    out.add(
                        CodeSymbol(
                            if (currentClass != null) SymbolKind.METHOD else SymbolKind.FUNCTION,
                            name, i + 1, col, currentClass,
                        ),
                    )
                }
                continue
            }
            val am = arrowRegex.find(line)
            if (am != null && currentClass == null) {
                val col = rawLine.indexOf(am.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.FUNCTION, am.groupValues[1], i + 1, col))
            }
        }
        return out
    }

    // ------------------------------------------------------------------
    // Python
    // ------------------------------------------------------------------

    private fun pythonExtract(text: String): List<CodeSymbol> {
        val out = mutableListOf<CodeSymbol>()
        val lines = text.split("\n")
        val classRegex = Regex("""class\s+([A-Za-z_]\w*)""")
        val defRegex = Regex("""(?:async\s+)?def\s+([A-Za-z_]\w*)""")

        for ((i, rawLine) in lines.withIndex()) {
            val line = rawLine.trim()
            val cm = classRegex.find(line)
            if (cm != null) {
                val col = rawLine.indexOf(cm.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.CLASS, cm.groupValues[1], i + 1, col))
                continue
            }
            val dm = defRegex.find(line)
            if (dm != null) {
                val col = rawLine.indexOf(dm.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.FUNCTION, dm.groupValues[1], i + 1, col))
            }
        }
        return out
    }

    // ------------------------------------------------------------------
    // Java
    // ------------------------------------------------------------------

    private fun javaExtract(text: String): List<CodeSymbol> {
        val out = mutableListOf<CodeSymbol>()
        val lines = text.split("\n")
        var currentClass: String? = null
        val classRegex = Regex("""(?:public\s+)?(?:abstract\s+)?(?:final\s+)?class\s+([A-Za-z_]\w*)""")
        val interfaceRegex = Regex("""interface\s+([A-Za-z_]\w*)""")
        val enumRegex = Regex("""enum\s+([A-Za-z_]\w*)""")
        val methodRegex = Regex("""(?:public|private|protected|static|final|synchronized|abstract|native|\s)*[\w<>\[\],\s]+\s+([A-Za-z_]\w*)\s*\(""")

        for ((i, rawLine) in lines.withIndex()) {
            val line = rawLine.trim()
            if (line == "}") {
                currentClass = null
            }
            val cm = classRegex.find(line)
            if (cm != null) {
                if (line.contains("{")) currentClass = cm.groupValues[1]
                val col = rawLine.indexOf(cm.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.CLASS, cm.groupValues[1], i + 1, col))
                continue
            }
            val im = interfaceRegex.find(line)
            if (im != null && currentClass == null) {
                val col = rawLine.indexOf(im.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.INTERFACE, im.groupValues[1], i + 1, col))
                continue
            }
            val em = enumRegex.find(line)
            if (em != null) {
                val col = rawLine.indexOf(em.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.ENUM, em.groupValues[1], i + 1, col))
                continue
            }
            val mm = methodRegex.find(line)
            if (mm != null && line.contains("(") && !line.contains("import ") && !line.contains("package ")) {
                val name = mm.groupValues[1]
                val col = rawLine.indexOf(name) + 1
                out.add(
                    CodeSymbol(
                        if (currentClass != null) SymbolKind.METHOD else SymbolKind.FUNCTION,
                        name, i + 1, col, currentClass,
                    ),
                )
            }
        }
        return out
    }

    // ------------------------------------------------------------------
    // Kotlin
    // ------------------------------------------------------------------

    private fun kotlinExtract(text: String): List<CodeSymbol> {
        val out = mutableListOf<CodeSymbol>()
        val lines = text.split("\n")
        var currentClass: String? = null
        val classRegex = Regex("""(?:abstract\s+)?class\s+([A-Za-z_]\w*)""")
        val interfaceRegex = Regex("""interface\s+([A-Za-z_]\w*)""")
        val funRegex = Regex("""(?:suspend\s+)?fun\s+([A-Za-z_]\w*)""")
        val objectRegex = Regex("""object\s+([A-Za-z_]\w*)""")
        val valRegex = Regex("""(?:val|var)\s+([A-Za-z_]\w*)\s*[:=]""")

        for ((i, rawLine) in lines.withIndex()) {
            val line = rawLine.trim()
            if (line == "}") {
                currentClass = null
            }
            val cm = classRegex.find(line)
            if (cm != null) {
                if (line.contains("{")) currentClass = cm.groupValues[1]
                val col = rawLine.indexOf(cm.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.CLASS, cm.groupValues[1], i + 1, col))
                continue
            }
            val im = interfaceRegex.find(line)
            if (im != null && currentClass == null) {
                val col = rawLine.indexOf(im.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.INTERFACE, im.groupValues[1], i + 1, col))
                continue
            }
            val om = objectRegex.find(line)
            if (om != null) {
                val col = rawLine.indexOf(om.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.CLASS, om.groupValues[1], i + 1, col))
                continue
            }
            val fm = funRegex.find(line)
            if (fm != null) {
                val col = rawLine.indexOf(fm.groupValues[1]) + 1
                out.add(
                    CodeSymbol(
                        if (currentClass != null) SymbolKind.METHOD else SymbolKind.FUNCTION,
                        fm.groupValues[1], i + 1, col, currentClass,
                    ),
                )
                continue
            }
            val vm2 = valRegex.find(line)
            if (vm2 != null && currentClass != null) {
                val col = rawLine.indexOf(vm2.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.FIELD, vm2.groupValues[1], i + 1, col, currentClass))
            }
        }
        return out
    }

    // ------------------------------------------------------------------
    // C / C++
    // ------------------------------------------------------------------

    private fun cppExtract(text: String): List<CodeSymbol> {
        val out = mutableListOf<CodeSymbol>()
        val lines = text.split("\n")
        val classRegex = Regex("""class\s+([A-Za-z_]\w*)""")
        val structRegex = Regex("""struct\s+([A-Za-z_]\w*)""")
        val funcRegex = Regex("""(?:[\w:*&<>\s]+\s+)?(\w+)\s*\([^)]*\)""")

        for ((i, rawLine) in lines.withIndex()) {
            val line = rawLine.trim()
            if (line.startsWith("#")) continue
            val cm = classRegex.find(line)
            if (cm != null) {
                val col = rawLine.indexOf(cm.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.CLASS, cm.groupValues[1], i + 1, col))
                continue
            }
            val sm = structRegex.find(line)
            if (sm != null) {
                val col = rawLine.indexOf(sm.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.CLASS, sm.groupValues[1], i + 1, col))
                continue
            }
            val fm = funcRegex.find(line)
            if (fm != null && line.contains("(") && line.contains(")")) {
                val name = fm.groupValues[1]
                if (name.isNotEmpty() && name != "if" && name != "while" && name != "for" && name != "switch" && name != "return" && name != "sizeof" && name != "catch") {
                    val col = line.indexOf(name) + 1
                    out.add(CodeSymbol(SymbolKind.FUNCTION, name, i + 1, col))
                }
            }
        }
        return out
    }

    // ------------------------------------------------------------------
    // C#
    // ------------------------------------------------------------------

    private fun csharpExtract(text: String): List<CodeSymbol> {
        val out = mutableListOf<CodeSymbol>()
        val lines = text.split("\n")
        var currentClass: String? = null
        val classRegex = Regex("""(?:public\s+)?(?:abstract\s+)?(?:sealed\s+)?class\s+([A-Za-z_]\w*)""")
        val interfaceRegex = Regex("""interface\s+([A-Za-z_]\w*)""")
        val enumRegex = Regex("""enum\s+([A-Za-z_]\w*)""")
        val methodRegex = Regex("""(?:public|private|protected|internal|static|virtual|abstract|override|async|\s)*[\w<>\[\],\s]+\s+([A-Za-z_]\w*)\s*\(""")

        for ((i, rawLine) in lines.withIndex()) {
            val line = rawLine.trim()
            if (line == "}") {
                currentClass = null
            }
            val cm = classRegex.find(line)
            if (cm != null) {
                if (line.contains("{")) currentClass = cm.groupValues[1]
                val col = rawLine.indexOf(cm.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.CLASS, cm.groupValues[1], i + 1, col))
                continue
            }
            val im = interfaceRegex.find(line)
            if (im != null) {
                val col = rawLine.indexOf(im.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.INTERFACE, im.groupValues[1], i + 1, col))
                continue
            }
            val em = enumRegex.find(line)
            if (em != null) {
                val col = rawLine.indexOf(em.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.ENUM, em.groupValues[1], i + 1, col))
                continue
            }
            val mm = methodRegex.find(line)
            if (mm != null && line.contains("(")) {
                val col = rawLine.indexOf(mm.groupValues[1]) + 1
                out.add(
                    CodeSymbol(
                        if (currentClass != null) SymbolKind.METHOD else SymbolKind.FUNCTION,
                        mm.groupValues[1], i + 1, col, currentClass,
                    ),
                )
            }
        }
        return out
    }

    // ------------------------------------------------------------------
    // Rust
    // ------------------------------------------------------------------

    private fun rustExtract(text: String): List<CodeSymbol> {
        val out = mutableListOf<CodeSymbol>()
        val lines = text.split("\n")
        var currentImpl: String? = null
        val structRegex = Regex("""struct\s+([A-Za-z_]\w*)""")
        val enumRegex = Regex("""enum\s+([A-Za-z_]\w*)""")
        val traitRegex = Regex("""trait\s+([A-Za-z_]\w*)""")
        val implRegex = Regex("""impl(?:<[^>]+>)?\s+([A-Za-z_]\w*)""")
        val fnRegex = Regex("""(?:async\s+)?fn\s+([A-Za-z_]\w*)""")

        for ((i, rawLine) in lines.withIndex()) {
            val line = rawLine.trim()
            if (line == "}") {
                currentImpl = null
            }
            val sm = structRegex.find(line)
            if (sm != null) {
                val col = rawLine.indexOf(sm.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.CLASS, sm.groupValues[1], i + 1, col))
                continue
            }
            val em = enumRegex.find(line)
            if (em != null) {
                val col = rawLine.indexOf(em.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.ENUM, em.groupValues[1], i + 1, col))
                continue
            }
            val tm = traitRegex.find(line)
            if (tm != null) {
                val col = rawLine.indexOf(tm.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.INTERFACE, tm.groupValues[1], i + 1, col))
                continue
            }
            val im = implRegex.find(line)
            if (im != null) {
                currentImpl = im.groupValues[1]
            }
            val fm = fnRegex.find(line)
            if (fm != null) {
                val col = rawLine.indexOf(fm.groupValues[1]) + 1
                out.add(
                    CodeSymbol(
                        if (currentImpl != null) SymbolKind.METHOD else SymbolKind.FUNCTION,
                        fm.groupValues[1], i + 1, col, currentImpl,
                    ),
                )
            }
        }
        return out
    }

    // ------------------------------------------------------------------
    // Go
    // ------------------------------------------------------------------

    private fun goExtract(text: String): List<CodeSymbol> {
        val out = mutableListOf<CodeSymbol>()
        val lines = text.split("\n")
        val typeRegex = Regex("""type\s+([A-Za-z_]\w*)\s+(struct|interface)""")
        val funcRegex = Regex("""func(?:\([^)]*\))?\s+([A-Za-z_]\w*)\s*\(""")

        for ((i, rawLine) in lines.withIndex()) {
            val line = rawLine.trim()
            val tm = typeRegex.find(line)
            if (tm != null) {
                val col = rawLine.indexOf(tm.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.CLASS, tm.groupValues[1], i + 1, col))
                continue
            }
            val fm = funcRegex.find(line)
            if (fm != null) {
                val col = rawLine.indexOf(fm.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.FUNCTION, fm.groupValues[1], i + 1, col))
            }
        }
        return out
    }

    // ------------------------------------------------------------------
    // PHP
    // ------------------------------------------------------------------

    private fun phpExtract(text: String): List<CodeSymbol> {
        val out = mutableListOf<CodeSymbol>()
        val lines = text.split("\n")
        var currentClass: String? = null
        val classRegex = Regex("""(?:abstract\s+)?class\s+([A-Za-z_]\w*)""")
        val interfaceRegex = Regex("""interface\s+([A-Za-z_]\w*)""")
        val traitRegex = Regex("""trait\s+([A-Za-z_]\w*)""")
        val functionRegex = Regex("""(?:public|private|protected|static|final|\s)*function\s+([A-Za-z_]\w*)\s*\(""")

        for ((i, rawLine) in lines.withIndex()) {
            val line = rawLine.trim()
            if (line == "}") {
                currentClass = null
            }
            val cm = classRegex.find(line)
            if (cm != null) {
                if (line.contains("{")) currentClass = cm.groupValues[1]
                val col = rawLine.indexOf(cm.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.CLASS, cm.groupValues[1], i + 1, col))
                continue
            }
            val im = interfaceRegex.find(line)
            if (im != null) {
                val col = rawLine.indexOf(im.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.INTERFACE, im.groupValues[1], i + 1, col))
                continue
            }
            val tm = traitRegex.find(line)
            if (tm != null) {
                val col = rawLine.indexOf(tm.groupValues[1]) + 1
                out.add(CodeSymbol(SymbolKind.CLASS, tm.groupValues[1], i + 1, col))
                continue
            }
            val fm = functionRegex.find(line)
            if (fm != null) {
                val col = rawLine.indexOf(fm.groupValues[1]) + 1
                out.add(
                    CodeSymbol(
                        if (currentClass != null) SymbolKind.METHOD else SymbolKind.FUNCTION,
                        fm.groupValues[1], i + 1, col, currentClass,
                    ),
                )
            }
        }
        return out
    }
}
