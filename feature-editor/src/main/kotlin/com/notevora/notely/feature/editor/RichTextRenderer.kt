package com.notevora.notely.feature.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.notevora.notely.domain.model.RichSpanType
import com.notevora.notely.domain.model.RichTextSpan

/**
 * Renders both explicit RichTextSpan attributes and Markdown inline/block markers
 * into Compose AnnotatedString while preserving raw text indices cleanly.
 */
object RichTextRenderer {

    fun buildAnnotatedPreview(
        text: String,
        spans: List<RichTextSpan>,
        searchHighlight: String = "",
    ): AnnotatedString = buildAnnotatedString {
        append(text)
        val len = text.length

        // Apply stored RichTextSpans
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

        // Also highlight lightweight Markdown lines (# Heading, > Quote, `code`, **bold**)
        var offset = 0
        text.lines().forEach { line ->
            val lineEnd = offset + line.length
            when {
                line.startsWith("# ") -> addStyle(SpanStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold), offset, lineEnd)
                line.startsWith("## ") -> addStyle(SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold), offset, lineEnd)
                line.startsWith("### ") -> addStyle(SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium), offset, lineEnd)
                line.startsWith("> ") -> addStyle(SpanStyle(fontStyle = FontStyle.Italic, color = Color(0xFF6B7280)), offset, lineEnd)
                line.startsWith("```") || line.startsWith("    ") -> addStyle(SpanStyle(fontFamily = FontFamily.Monospace), offset, lineEnd)
            }
            offset = lineEnd + 1
        }

        if (searchHighlight.isNotBlank()) {
            var idx = text.indexOf(searchHighlight, ignoreCase = true)
            while (idx >= 0) {
                addStyle(SpanStyle(background = Color(0x99FFD54F), color = Color.Black), idx, (idx + searchHighlight.length).coerceAtMost(len))
                idx = text.indexOf(searchHighlight, idx + searchHighlight.length, ignoreCase = true)
            }
        }
    }
}
