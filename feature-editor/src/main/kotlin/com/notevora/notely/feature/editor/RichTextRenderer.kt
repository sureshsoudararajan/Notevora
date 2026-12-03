package com.notevora.notely.feature.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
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

/**
 * Renders both explicit RichTextSpan attributes and Markdown inline/block syntax
 * into Compose AnnotatedString while maintaining 1:1 character offsets for live editing.
 */
object RichTextRenderer {

    private val boldRegex = Regex("\\*\\*(.+?)\\*\\*")
    private val italicRegex = Regex("(?<!\\*)\\*(?!\\*)(.+?)(?<!\\*)\\*(?!\\*)")
    private val strikeRegex = Regex("~~(.+?)~~")
    private val inlineCodeRegex = Regex("`([^`]+)`")
    private val linkRegex = Regex("\\[([^\\]]+)]\\(([^)]+)\\)")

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
            val style = when (span.type) {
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
                    SpanStyle(background = c)
                }
                RichSpanType.FONT_SIZE -> {
                    val sz = span.value?.toFloatOrNull() ?: 16f
                    SpanStyle(fontSize = sz.sp)
                }
            }
            addStyle(style, start, end)
        }

        // 2. Markdown line blocks (# H1, ## H2, ### H3, > quote, ``` code, --- divider, bullets)
        var offset = 0
        var inCodeFence = false
        text.lines().forEach { line ->
            val lineEnd = offset + line.length
            if (line.trimStart().startsWith("```")) {
                inCodeFence = !inCodeFence
                addStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = Color(0xFF6B7280)), offset, lineEnd)
            } else if (inCodeFence) {
                addStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x1F808080)), offset, lineEnd)
            } else {
                when {
                    line.startsWith("### ") -> addStyle(SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium), offset, lineEnd)
                    line.startsWith("## ") -> addStyle(SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold), offset, lineEnd)
                    line.startsWith("# ") -> addStyle(SpanStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold), offset, lineEnd)
                    line.startsWith("> ") -> addStyle(SpanStyle(fontStyle = FontStyle.Italic, color = Color(0xFF6B7280)), offset, lineEnd)
                    line.trim() == "---" -> addStyle(SpanStyle(color = Color(0xFF9CA3AF), fontWeight = FontWeight.Bold), offset, lineEnd)
                    line.startsWith("- ") || line.startsWith("* ") ->
                        addStyle(SpanStyle(color = Color(0xFF1E63E9), fontWeight = FontWeight.Bold), offset, (offset + 2).coerceAtMost(lineEnd))
                }
            }
            offset = lineEnd + 1
        }

        // 3. Markdown inline styles (**bold**, *italic*, ~~strike~~, `code`, [label](url))
        boldRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(fontWeight = FontWeight.Bold), m.range.first, m.range.last + 1)
        }
        italicRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(fontStyle = FontStyle.Italic), m.range.first, m.range.last + 1)
        }
        strikeRegex.findAll(text).forEach { m ->
            addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), m.range.first, m.range.last + 1)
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
