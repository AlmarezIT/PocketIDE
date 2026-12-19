package com.pocketcode.app.editor

import io.github.rosemoe.sora.lang.EmptyLanguage
import io.github.rosemoe.sora.lang.analysis.AnalyzeManager
import io.github.rosemoe.sora.lang.analysis.SimpleAnalyzeManager
import io.github.rosemoe.sora.lang.styling.MappedSpans
import io.github.rosemoe.sora.lang.styling.Styles
import io.github.rosemoe.sora.lang.styling.TextStyle
import io.github.rosemoe.sora.text.ContentReference
import io.github.rosemoe.sora.widget.SymbolPairMatch

/**
 * Sora [SimpleAnalyzeManager] that turns [LineTokenizer] output into spans.
 * Runs on Sora's background analyze thread; cancellation is checked every 64 lines.
 */
class SyntaxAnalyzeManager(private val kind: String) : SimpleAnalyzeManager<Void?>() {
    override fun analyze(text: StringBuilder, delegate: Delegate<Void?>): Styles {
        val builder = MappedSpans.Builder(64)
        val scanner = LineTokenizer(kind)
        val normalStyle = plainStyle()
        val length = text.length
        var lineStart = 0
        var lineIndex = 0
        while (true) {
            if (lineIndex and 63 == 0 && delegate.isCancelled) break
            var lineEnd = lineStart
            while (lineEnd < length && text[lineEnd] != '\n') lineEnd++
            var contentEnd = lineEnd
            if (contentEnd > lineStart && text[contentEnd - 1] == '\r') contentEnd--
            val line = text.substring(lineStart, contentEnd)
            val tokens = scanner.tokenizeLine(line)
            var cursor = 0
            for (token in tokens) {
                val start = token.start.coerceIn(0, line.length)
                val end = token.end.coerceIn(start, line.length)
                if (end <= start) continue
                if (start > cursor) {
                    builder.addIfNeeded(lineIndex, cursor, normalStyle)
                }
                builder.addIfNeeded(lineIndex, start, styleFor(token.type))
                cursor = end
            }
            if (cursor < line.length || cursor == 0) {
                builder.addIfNeeded(lineIndex, cursor, normalStyle)
            }
            lineIndex++
            if (lineEnd >= length) break
            lineStart = lineEnd + 1
        }
        if (lineIndex == 0) {
            builder.addIfNeeded(0, 0, normalStyle)
            builder.determine(0)
        } else {
            builder.determine(lineIndex - 1)
        }
        builder.addNormalIfNull()
        return Styles(builder.build())
    }

    companion object {
        fun plainStyle(): Long = TextStyle.makeStyle(TokenColorIds.TEXT_NORMAL)

        fun styleFor(type: TokenType): Long = when (type) {
            TokenType.PLAIN -> plainStyle()
            TokenType.KEYWORD -> TextStyle.makeStyle(TokenColorIds.KEYWORD) or TextStyle.BOLD_BIT
            TokenType.STRING -> TextStyle.makeStyle(TokenColorIds.STRING)
            TokenType.NUMBER -> TextStyle.makeStyle(TokenColorIds.NUMBER)
            TokenType.COMMENT -> TextStyle.makeStyle(TokenColorIds.COMMENT) or TextStyle.ITALICS_BIT
            TokenType.FUNCTION -> TextStyle.makeStyle(TokenColorIds.FUNCTION_NAME)
            TokenType.TYPE -> TextStyle.makeStyle(TokenColorIds.TYPE)
            TokenType.TAG -> TextStyle.makeStyle(TokenColorIds.HTML_TAG)
            TokenType.ATTRIBUTE -> TextStyle.makeStyle(TokenColorIds.ATTRIBUTE_NAME)
            TokenType.OPERATOR -> TextStyle.makeStyle(TokenColorIds.OPERATOR)
            TokenType.PROPERTY -> TextStyle.makeStyle(TokenColorIds.PROPERTY)
            TokenType.HEADING -> TextStyle.makeStyle(TokenColorIds.HEADING) or TextStyle.BOLD_BIT
            TokenType.LINK -> TextStyle.makeStyle(TokenColorIds.LINK)
            TokenType.META -> TextStyle.makeStyle(TokenColorIds.META)
            TokenType.ANNOTATION -> TextStyle.makeStyle(TokenColorIds.ANNOTATION)
        }
    }
}

/** Sora [EmptyLanguage] implementation backed by [SyntaxAnalyzeManager]. */
class PocketLanguage(val highlightKind: String) : EmptyLanguage() {
    private val manager = SyntaxAnalyzeManager(highlightKind)
    private val pairs: SymbolPairMatch by lazy { buildPairs(highlightKind) }

    override fun getAnalyzeManager(): AnalyzeManager = manager

    override fun getSymbolPairs(): SymbolPairMatch = pairs

    override fun getIndentAdvance(content: ContentReference, line: Int, column: Int): Int = 0

    override fun useTab(): Boolean = false

    override fun destroy() {
        manager.destroy()
    }

    companion object {
        fun buildPairs(kind: String): SymbolPairMatch {
            val match = SymbolPairMatch()
            if (kind == "txt" || kind == "md") return match
            match.putPair('(', SymbolPairMatch.SymbolPair("(", ")"))
            match.putPair('[', SymbolPairMatch.SymbolPair("[", "]"))
            match.putPair('{', SymbolPairMatch.SymbolPair("{", "}"))
            if (kind != "json" && kind != "form") {
                match.putPair('"', SymbolPairMatch.SymbolPair("\"", "\""))
                match.putPair('\'', SymbolPairMatch.SymbolPair("'", "'"))
            }
            if (kind == "html" || kind == "xml") {
                match.putPair('<', SymbolPairMatch.SymbolPair("<", ">"))
            }
            return match
        }
    }
}
