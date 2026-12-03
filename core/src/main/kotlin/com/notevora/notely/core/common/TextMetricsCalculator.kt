package com.notevora.notely.core.common

import kotlin.math.ceil

/**
 * Pure utility for computing writing metrics (word count, character count, reading time)
 * from plain or markdown text without touching Android framework APIs.
 */
object TextMetricsCalculator {

    private val markdownNoiseRegex = Regex("[#*_~`>\\[\\]()!\\-]+")
    private val whitespaceRegex = Regex("\\s+")

    data class TextMetrics(
        val wordCount: Int,
        val characterCount: Int,
        val characterCountNoSpaces: Int,
        val readingTimeMinutes: Int,
    )

    fun compute(rawText: String, wordsPerMinute: Int = 200): TextMetrics {
        if (rawText.isBlank()) {
            return TextMetrics(
                wordCount = 0,
                characterCount = rawText.length,
                characterCountNoSpaces = rawText.count { !it.isWhitespace() },
                readingTimeMinutes = 0,
            )
        }
        val cleaned = rawText.replace(markdownNoiseRegex, " ").trim()
        val words = if (cleaned.isEmpty()) 0 else cleaned.split(whitespaceRegex).count { it.isNotBlank() }
        val readingMinutes = if (words == 0) 0 else ceil(words.toDouble() / wordsPerMinute.coerceAtLeast(100)).toInt()
        return TextMetrics(
            wordCount = words,
            characterCount = rawText.length,
            characterCountNoSpaces = rawText.count { !it.isWhitespace() },
            readingTimeMinutes = readingMinutes,
        )
    }
}
