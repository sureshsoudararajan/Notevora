package com.notevora.notely.feature.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.notevora.notely.domain.model.RichSpanType
import com.notevora.notely.domain.model.RichTextSpan

sealed interface ViewerBlock {
    data class Heading(val level: Int, val text: AnnotatedString) : ViewerBlock
    data class Paragraph(val text: AnnotatedString) : ViewerBlock
    data class BulletItem(val text: AnnotatedString) : ViewerBlock
    data class NumberedItem(val number: String, val text: AnnotatedString) : ViewerBlock
    data class ChecklistItemBlock(val lineIndex: Int, val isChecked: Boolean, val text: AnnotatedString) : ViewerBlock
    data class Blockquote(val text: AnnotatedString) : ViewerBlock
    data class CodeBlock(val code: String) : ViewerBlock
    data object Divider : ViewerBlock
}

/**
 * Renders both explicit RichTextSpan attributes and Markdown inline/block syntax.
 * - [buildAnnotatedPreview]: preserves 1:1 character offsets for live editing inside BasicTextField.
 * - [parseViewerBlocks]: cleanly strips Markdown syntax delimiters, preserves RichTextSpans at exact
 *   remapped character coordinates, renders clickable links, headings, dividers, quotes, code fences,
 *   and interactive checklists for Viewer / Preview mode.
 */
object RichTextRenderer {

    private val boldRegex = Regex("\\*\\*(.+?)\\*\\*")
    private val italicRegex = Regex("(?<!\\*)\\*(?!\\*)(.+?)(?<!\\*)\\*(?!\\*)")
    private val underlineRegex = Regex("__(.+?)__")
    private val strikeRegex = Regex("~~(.+?)~~")
    private val highlightRegex = Regex("==(.+?)==")
    private val tripleInlineCodeRegex = Regex("```([^`\\n]+)```")
    private val inlineCodeRegex = Regex("(?<!`)`([^`\\n]+)`(?!`)")
    private val linkRegex = Regex("\\[([^\\]]+)]\\(([^)]+)\\)")
    private val numberedLineRegex = Regex("^(\\d+)\\.\\s+(.*)$")
    private val checklistLineRegex = Regex("^- \\[( |x|X)]\\s?(.*)$")

    fun buildAnnotatedPreview(
        text: String,
        spans: List<RichTextSpan>,
        searchHighlight: String = "",
    ): AnnotatedString = buildAnnotatedString {
        append(text)
        val len = text.length

        // 1. Stored RichTextSpans
        spans.forEach { span ->
            val start = span.start.coerceIn(0, len)
            val end = span.end.coerceIn(start, len)
            if (start >= end) return@forEach
            spanStyleFor(span)?.let { addStyle(it, start, end) }
        }

        // 2. Markdown line blocks
        var offset = 0
        var inCodeFence = false
        text.split('\n').forEach { line ->
            val lineEnd = offset + line.length
            val trimmed = line.trim()
            val fenceCount = Regex("```").findAll(line).count()
            if (trimmed.startsWith("```") && fenceCount % 2 == 1) {
                inCodeFence = !inCodeFence
                addStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = Color(0xFF6B7280)), offset, lineEnd)
            } else if (trimmed.startsWith("```") && fenceCount >= 2) {
                addStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x1F808080)), offset, lineEnd)
            } else if (inCodeFence) {
                addStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x1F808080)), offset, lineEnd)
            } else {
                when {
                    line.startsWith("### ") -> addStyle(SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold), offset, lineEnd)
                    line.startsWith("## ") -> addStyle(SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold), offset, lineEnd)
                    line.startsWith("# ") -> addStyle(SpanStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold), offset, lineEnd)
                    line.startsWith("> ") -> addStyle(SpanStyle(fontStyle = FontStyle.Italic, color = Color(0xFF6B7280)), offset, lineEnd)
                    trimmed == "---" || trimmed == "***" -> addStyle(SpanStyle(color = Color(0xFF9CA3AF), fontWeight = FontWeight.Bold), offset, lineEnd)
                    checklistLineRegex.matches(line) ->
                        addStyle(SpanStyle(color = Color(0xFF1E63E9), fontWeight = FontWeight.Bold), offset, (offset + 6).coerceAtMost(lineEnd))
                    line.startsWith("- ") || line.startsWith("* ") ->
                        addStyle(SpanStyle(color = Color(0xFF1E63E9), fontWeight = FontWeight.Bold), offset, (offset + 2).coerceAtMost(lineEnd))
                    numberedLineRegex.matches(line) -> {
                        val dotIdx = line.indexOf(". ")
                        if (dotIdx > 0) {
                            addStyle(SpanStyle(color = Color(0xFF1E63E9), fontWeight = FontWeight.SemiBold), offset, (offset + dotIdx + 1).coerceAtMost(lineEnd))
                        }
                    }
                }
            }
            offset = lineEnd + 1
        }

        // 3. Markdown inline styles
        boldRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
        }
        italicRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
        }
        underlineRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(textDecoration = TextDecoration.Underline), m.range.first, m.range.last + 1)
        }
        strikeRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), m.range.first, m.range.last + 1)
        }
        highlightRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(background = Color(0x66FFEE58), color = Color.Black), m.range.first, m.range.last + 1)
        }
        tripleInlineCodeRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x22808080)), m.range.first, m.range.last + 1)
        }
        inlineCodeRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x22808080)), m.range.first, m.range.last + 1)
        }
        linkRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(color = Color(0xFF1E63E9), textDecoration = TextDecoration.Underline), m.range.first, m.range.last + 1)
        }

        // 4. Search highlights
        if (searchHighlight.isNotBlank()) {
            var idx = text.indexOf(searchHighlight, ignoreCase = true)
            while (idx >= 0) {
                addStyle(SpanStyle(background = Color(0xCCFFD54F), color = Color.Black), idx, (idx + searchHighlight.length).coerceAtMost(len))
                idx = text.indexOf(searchHighlight, idx + searchHighlight.length, ignoreCase = true)
            }
        }
    }

    fun parseViewerBlocks(
        text: String,
        spans: List<RichTextSpan>,
        searchHighlight: String = "",
    ): List<ViewerBlock> {
        if (text.isEmpty()) return emptyList()
        val lines = text.split('\n')
        val blocks = mutableListOf<ViewerBlock>()
        var lineStart = 0
        var idx = 0

        while (idx < lines.size) {
            val line = lines[idx]
            val trimmed = line.trim()

            // Multi-line fenced code block (starts cleanly with ``` on its own line)
            if (trimmed.startsWith("```") && Regex("```").findAll(line).count() == 1) {
                val codeLines = mutableListOf<String>()
                lineStart += line.length + 1
                idx++
                while (idx < lines.size) {
                    val inner = lines[idx]
                    lineStart += inner.length + 1
                    if (inner.trim().startsWith("```")) {
                        idx++
                        break
                    }
                    codeLines.add(inner)
                    idx++
                }
                blocks.add(ViewerBlock.CodeBlock(codeLines.joinToString("\n")))
                continue
            }

            when {
                trimmed == "---" || trimmed == "***" -> {
                    blocks.add(ViewerBlock.Divider)
                }
                line.startsWith("### ") -> {
                    blocks.add(ViewerBlock.Heading(3, renderInline(line, lineStart, 4, spans, searchHighlight)))
                }
                line.startsWith("## ") -> {
                    blocks.add(ViewerBlock.Heading(2, renderInline(line, lineStart, 3, spans, searchHighlight)))
                }
                line.startsWith("# ") -> {
                    blocks.add(ViewerBlock.Heading(1, renderInline(line, lineStart, 2, spans, searchHighlight)))
                }
                line.startsWith("> ") -> {
                    blocks.add(ViewerBlock.Blockquote(renderInline(line, lineStart, 2, spans, searchHighlight)))
                }
                checklistLineRegex.matches(line) -> {
                    val m = checklistLineRegex.matchEntire(line)!!
                    val isChecked = m.groupValues[1].equals("x", ignoreCase = true)
                    val prefixLen = m.groupValues[0].length - m.groupValues[2].length
                    blocks.add(
                        ViewerBlock.ChecklistItemBlock(
                            lineIndex = idx,
                            isChecked = isChecked,
                            text = renderInline(line, lineStart, prefixLen, spans, searchHighlight),
                        ),
                    )
                }
                line.startsWith("- ") || line.startsWith("* ") -> {
                    blocks.add(ViewerBlock.BulletItem(renderInline(line, lineStart, 2, spans, searchHighlight)))
                }
                numberedLineRegex.matches(line) -> {
                    val m = numberedLineRegex.matchEntire(line)!!
                    val num = m.groupValues[1]
                    val prefixLen = m.groupValues[0].length - m.groupValues[2].length
                    blocks.add(ViewerBlock.NumberedItem(num, renderInline(line, lineStart, prefixLen, spans, searchHighlight)))
                }
                else -> {
                    blocks.add(ViewerBlock.Paragraph(renderInline(line, lineStart, 0, spans, searchHighlight)))
                }
            }

            lineStart += line.length + 1
            idx++
        }
        return blocks
    }

    internal fun renderInline(
        rawLine: String,
        globalLineStart: Int,
        stripPrefixLen: Int,
        spans: List<RichTextSpan>,
        searchHighlight: String,
    ): AnnotatedString {
        if (stripPrefixLen >= rawLine.length) return AnnotatedString("")
        val slice = rawLine.substring(stripPrefixLen)
        val baseGlobalOffset = globalLineStart + stripPrefixLen

        // Map each visible character to its original global index so stored RichTextSpans align cleanly!
        val outChars = StringBuilder()
        val originalIndices = mutableListOf<Int>()
        val extraStyles = mutableListOf<Triple<Int, Int, SpanStyle>>()
        val linkRanges = mutableListOf<Triple<Int, Int, String>>()

        var i = 0
        while (i < slice.length) {
            // Link [label](url)
            if (slice[i] == '[') {
                val closeBracket = slice.indexOf(']', i + 1)
                if (closeBracket > i + 1 && closeBracket + 1 < slice.length && slice[closeBracket + 1] == '(') {
                    val closeParen = slice.indexOf(')', closeBracket + 2)
                    if (closeParen > closeBracket + 2) {
                        val label = slice.substring(i + 1, closeBracket)
                        val url = slice.substring(closeBracket + 2, closeParen).trim()
                        val visStart = outChars.length
                        for (k in label.indices) {
                            outChars.append(label[k])
                            originalIndices.add(baseGlobalOffset + i + 1 + k)
                        }
                        val visEnd = outChars.length
                        if (url.isNotEmpty() && visStart < visEnd) {
                            linkRanges.add(Triple(visStart, visEnd, url))
                        }
                        i = closeParen + 1
                        continue
                    }
                }
            }

            // Delimited markers: **bold**, __underline__, ~~strike~~, ==highlight==, ```code```, `code`, *italic*
            val markerMatch = matchInlineDelimiter(slice, i)
            if (markerMatch != null) {
                val (delimLen, closeIdx, style) = markerMatch
                val contentStart = i + delimLen
                val visStart = outChars.length
                for (k in contentStart until closeIdx) {
                    outChars.append(slice[k])
                    originalIndices.add(baseGlobalOffset + k)
                }
                val visEnd = outChars.length
                if (visStart < visEnd) {
                    extraStyles.add(Triple(visStart, visEnd, style))
                }
                i = closeIdx + delimLen
                continue
            }

            outChars.append(slice[i])
            originalIndices.add(baseGlobalOffset + i)
            i++
        }

        val visible = outChars.toString()
        return buildAnnotatedString {
            append(visible)

            // Apply explicit stored RichTextSpans mapped via originalIndices
            spans.forEach { span ->
                val style = spanStyleFor(span) ?: return@forEach
                val visStart = originalIndices.indexOfFirst { it in span.start until span.end }
                val visEndInclusive = originalIndices.indexOfLast { it in span.start until span.end }
                if (visStart >= 0 && visEndInclusive >= visStart) {
                    addStyle(style, visStart, visEndInclusive + 1)
                }
            }

            // Apply stripped Markdown inline styles
            extraStyles.forEach { (s, e, style) ->
                addStyle(style, s, e)
            }

            // Apply clickable links
            linkRanges.forEach { (s, e, url) ->
                val normalizedUrl = if (url.startsWith("http://", true) || url.startsWith("https://", true)) url else "https://$url"
                addLink(
                    LinkAnnotation.Url(
                        url = normalizedUrl,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = Color(0xFF1E63E9),
                                textDecoration = TextDecoration.Underline,
                                fontWeight = FontWeight.Medium,
                            ),
                        ),
                    ),
                    start = s,
                    end = e,
                )
            }

            // Search highlight
            if (searchHighlight.isNotBlank()) {
                var idx = visible.indexOf(searchHighlight, ignoreCase = true)
                while (idx >= 0) {
                    addStyle(SpanStyle(background = Color(0xCCFFD54F), color = Color.Black), idx, (idx + searchHighlight.length).coerceAtMost(visible.length))
                    idx = visible.indexOf(searchHighlight, idx + searchHighlight.length, ignoreCase = true)
                }
            }
        }
    }

    private data class DelimiterMatch(val delimLen: Int, val closeIdx: Int, val style: SpanStyle)

    private fun matchInlineDelimiter(slice: String, start: Int): DelimiterMatch? {
        val candidates = listOf(
            "```" to SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x22808080)),
            "**" to SpanStyle(fontWeight = FontWeight.Bold),
            "__" to SpanStyle(textDecoration = TextDecoration.Underline),
            "~~" to SpanStyle(textDecoration = TextDecoration.LineThrough),
            "==" to SpanStyle(background = Color(0x66FFEE58), color = Color.Black),
            "`" to SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x22808080)),
            "*" to SpanStyle(fontStyle = FontStyle.Italic),
        )
        for ((delim, style) in candidates) {
            if (slice.startsWith(delim, start)) {
                val searchFrom = start + delim.length
                val close = slice.indexOf(delim, searchFrom)
                if (close > searchFrom) {
                    return DelimiterMatch(delim.length, close, style)
                }
            }
        }
        return null
    }

    private fun spanStyleFor(span: RichTextSpan): SpanStyle? = when (span.type) {
        RichSpanType.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
        RichSpanType.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
        RichSpanType.UNDERLINE -> SpanStyle(textDecoration = TextDecoration.Underline)
        RichSpanType.STRIKETHROUGH -> SpanStyle(textDecoration = TextDecoration.LineThrough)
        RichSpanType.HEADING_1 -> SpanStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold)
        RichSpanType.HEADING_2 -> SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        RichSpanType.HEADING_3 -> SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium)
        RichSpanType.CODE_BLOCK -> SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x22808080))
        RichSpanType.BLOCKQUOTE -> SpanStyle(fontStyle = FontStyle.Italic, color = Color(0xFF6B7280))
        RichSpanType.LINK -> SpanStyle(color = Color(0xFF1E63E9), textDecoration = TextDecoration.Underline)
        RichSpanType.TEXT_COLOR -> {
            val c = span.value?.toLongOrNull(16)?.let { Color(it) } ?: Color.Unspecified
            SpanStyle(color = c)
        }
        RichSpanType.HIGHLIGHT -> {
            val c = span.value?.toLongOrNull(16)?.let { Color(it) } ?: Color(0x66FFEE58)
            SpanStyle(background = c, color = Color.Black)
        }
        RichSpanType.FONT_SIZE -> {
            val sz = span.value?.toFloatOrNull() ?: 16f
            SpanStyle(fontSize = sz.sp)
        }
    }
}

class RichTextVisualTransformation(
    private val spans: List<RichTextSpan>,
    private val searchHighlight: String = "",
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val styled = RichTextRenderer.buildAnnotatedPreview(text.text, spans, searchHighlight)
        return TransformedText(styled, OffsetMapping.Identity)
    }
}
