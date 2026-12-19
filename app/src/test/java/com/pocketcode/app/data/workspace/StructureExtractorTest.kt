package com.pocketcode.app.data.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StructureExtractorTest {

    private fun syms(kind: String, text: String): List<CodeSymbol> = StructureExtractor.extract(kind, text)

    @Test
    fun unknownKindReturnsEmpty() {
        assertTrue(syms("txt", "anything").isEmpty())
    }

    // ------------------------------------------------------------------
    // JavaScript
    // ------------------------------------------------------------------

    @Test
    fun jsClassAndFunction() {
        val s = syms("js", "class Foo {\n  bar() {}\n}\nfunction baz() {}\n")
        val kinds = s.map { it.kind to it.name }.toSet()
        assertTrue(kinds.contains(SymbolKind.CLASS to "Foo"))
        assertTrue(kinds.contains(SymbolKind.METHOD to "bar"))
        assertTrue(kinds.contains(SymbolKind.FUNCTION to "baz"))
    }

    @Test
    fun jsMethodHasParentClass() {
        val s = syms("js", "class Foo {\n  bar() {}\n}")
        val bar = s.first { it.name == "bar" }
        assertEquals("Foo", bar.parent)
        assertEquals(SymbolKind.METHOD, bar.kind)
    }

    @Test
    fun jsArrowFunction() {
        val s = syms("js", "const add = (a, b) => a + b;\n")
        assertTrue(s.any { it.name == "add" && it.kind == SymbolKind.FUNCTION })
    }

    // ------------------------------------------------------------------
    // Python
    // ------------------------------------------------------------------

    @Test
    fun pyClassAndDef() {
        val s = syms("py", "class Foo:\n    def bar(self):\n        pass\ndef baz():\n    pass\n")
        assertTrue(s.any { it.name == "Foo" && it.kind == SymbolKind.CLASS })
        assertTrue(s.any { it.name == "bar" && it.kind == SymbolKind.FUNCTION && it.parent == null })
        assertTrue(s.any { it.name == "baz" && it.kind == SymbolKind.FUNCTION && it.parent == null })
    }

    // ------------------------------------------------------------------
    // Java
    // ------------------------------------------------------------------

    @Test
    fun javaClassMethodInterfaceEnum() {
        val s = syms("java", "public class Foo {\n    void bar() {}\n}\ninterface Baz {}\nenum Qux { A, B }\n")
        assertTrue(s.any { it.name == "Foo" && it.kind == SymbolKind.CLASS })
        assertTrue(s.any { it.name == "bar" && it.kind == SymbolKind.METHOD })
        assertTrue(s.any { it.name == "Baz" && it.kind == SymbolKind.INTERFACE })
        assertTrue(s.any { it.name == "Qux" && it.kind == SymbolKind.ENUM })
    }

    // ------------------------------------------------------------------
    // Kotlin
    // ------------------------------------------------------------------

    @Test
    fun ktClassFunObject() {
        val s = syms("kt", "class Foo\nfun bar()\nobject Obj\n")
        assertTrue(s.any { it.name == "Foo" && it.kind == SymbolKind.CLASS })
        assertTrue(s.any { it.name == "bar" && it.kind == SymbolKind.FUNCTION })
        assertTrue(s.any { it.name == "Obj" && it.kind == SymbolKind.CLASS })
    }

    // ------------------------------------------------------------------
    // C++
    // ------------------------------------------------------------------

    @Test
    fun cppClassAndFunction() {
        val s = syms("cpp", "class Foo {};\nint bar() { return 0; }\n")
        assertTrue(s.any { it.name == "Foo" && it.kind == SymbolKind.CLASS })
        assertTrue(s.any { it.name == "bar" && it.kind == SymbolKind.FUNCTION })
    }

    // ------------------------------------------------------------------
    // C#
    // ------------------------------------------------------------------

    @Test
    fun csClassMethod() {
        val s = syms("cs", "public class Foo {\n    public void Bar() {}\n}\n")
        assertTrue(s.any { it.name == "Foo" && it.kind == SymbolKind.CLASS })
        assertTrue(s.any { it.name == "Bar" && it.kind == SymbolKind.METHOD && it.parent == "Foo" })
    }

    // ------------------------------------------------------------------
    // Rust
    // ------------------------------------------------------------------

    @Test
    fun rustStructFnImpl() {
        val s = syms("rs", "struct Foo {}\nfn bar() {}\nimpl Foo { fn baz() {} }\n")
        assertTrue(s.any { it.name == "Foo" && it.kind == SymbolKind.CLASS })
        assertTrue(s.any { it.name == "bar" && it.kind == SymbolKind.FUNCTION })
        assertTrue(s.any { it.name == "baz" && it.kind == SymbolKind.METHOD && it.parent == "Foo" })
    }

    // ------------------------------------------------------------------
    // Go
    // ------------------------------------------------------------------

    @Test
    fun goTypeFunc() {
        val s = syms("go", "type Foo struct{}\nfunc Bar() {}\n")
        assertTrue(s.any { it.name == "Foo" && it.kind == SymbolKind.CLASS })
        assertTrue(s.any { it.name == "Bar" && it.kind == SymbolKind.FUNCTION })
    }

    // ------------------------------------------------------------------
    // PHP
    // ------------------------------------------------------------------

    @Test
    fun phpClassMethod() {
        val s = syms("php", "class Foo {\n    public function bar() {}\n}\n")
        assertTrue(s.any { it.name == "Foo" && it.kind == SymbolKind.CLASS })
        assertTrue(s.any { it.name == "bar" && it.kind == SymbolKind.METHOD && it.parent == "Foo" })
    }

    // ------------------------------------------------------------------
    // Line/column
    // ------------------------------------------------------------------

    @Test
    fun lineAndColumnAreOneBased() {
        val s = syms("js", "function foo() {}\n")
        assertEquals(1, s.first().line)
        assertEquals(10, s.first().col) // "function " is 9 chars, foo starts at col 10
    }

    // ------------------------------------------------------------------
    // Sorted by line then column
    // ------------------------------------------------------------------

    @Test
    fun resultsSortedByLineThenCol() {
        val s = syms("js", "function b() {}\nfunction a() {}\n")
        assertEquals(listOf(1, 2), s.map { it.line })
    }
}
