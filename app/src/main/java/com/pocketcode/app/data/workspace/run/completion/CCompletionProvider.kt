package com.pocketcode.app.data.workspace.run.completion

import kotlin.comparisons.compareBy
import kotlin.comparisons.thenBy

class CCompletionProvider : CompletionProvider {

    override val languageId: String = "c"

    private val keywords = listOf(
        "auto", "break", "case", "char", "const", "continue", "default", "do", "double",
        "else", "enum", "extern", "float", "for", "goto", "if", "inline", "int", "long",
        "register", "restrict", "return", "short", "signed", "sizeof", "static", "struct",
        "switch", "typedef", "union", "unsigned", "void", "volatile", "while", "_Alignas",
        "_Alignof", "_Atomic", "_Bool", "_Complex", "_Generic", "_Imaginary", "_Noreturn",
        "_Static_assert", "_Thread_local",
    )

    private val stdlib = listOf(
        "printf", "scanf", "fprintf", "fscanf", "sprintf", "sscanf", "puts", "gets",
        "getchar", "putchar", "puts", "fopen", "fclose", "fread", "fwrite", "fseek",
        "ftell", "rewind", "remove", "rename", "tmpfile", "tmpnam", "setvbuf", "setbuf",
        "malloc", "calloc", "realloc", "free", "abort", "exit", "atexit", "system",
        "getenv", "setenv", "unsetenv", "system", "qsort", "bsearch", "rand", "srand",
        "time", "difftime", "mktime", "clock", "time", "asctime", "ctime", "gmtime",
        "localtime", "strftime", "strcmp", "strcpy", "strncpy", "strcat", "strncat",
        "strlen", "strchr", "strrchr", "strstr", "strtok", "strcoll", "strerror",
        "memcpy", "memmove", "memcmp", "memset", "memchr", "isalnum", "isalpha", "isdigit",
        "islower", "isupper", "isspace", "isupper", "islower", "isdigit", "isxdigit",
        "isalpha", "isalnum", "isprint", "ispunct", "isspace", "isgraph", "iscntrl",
        "tolower", "toupper", "ascii",
        "sqrt", "sin", "cos", "tan", "asin", "acos", "atan", "atan2", "sinh", "cosh",
        "tanh", "exp", "exp2", "log", "log10", "log2", "pow", "fabs", "ceil", "floor",
        "round", "trunc", "fmod", "modf", "frexp", "ldexp", "scalbn", "scalbln", "ilogb",
        "hypot", "cbrt", "nextafter", "nexttoward", "remainder", "fma", "fmax", "fmin",
        "fdim", "nan", "nanf", "nanl",
        "signal", "raise", "sig_atomic_t", "setjmp", "longjmp", "va_arg", "va_start",
        "va_end", "va_copy", "errno", "perror", "strerror",
        "sizeof", "offsetof",
    )

    override fun provide(context: CompletionContext): List<CompletionItem> {
        val prefix = context.currentWord.lowercase()
        val items = mutableListOf<CompletionItem>()
        for (kw in keywords) {
            if (kw.lowercase().startsWith(prefix)) {
                items.add(CompletionItem(kw, "keyword", kw, CompletionKind.KEYWORD, 10))
            }
        }
        for (s in stdlib) {
            if (s.lowercase().startsWith(prefix)) {
                items.add(CompletionItem(s, "stdlib", s, CompletionKind.FUNCTION, 20))
            }
        }
        return items.sortedWith(compareBy<CompletionItem>({ it.priority })
            .thenBy { it.label.lowercase() })
    }
}
