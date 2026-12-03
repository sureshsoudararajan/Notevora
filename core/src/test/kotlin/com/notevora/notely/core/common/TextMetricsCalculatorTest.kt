package com.notevora.notely.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class TextMetricsCalculatorTest {

    @Test
    fun computesWordCharAndReadingTimeAccurately() {
        val sample = "# Heading\nThis is an **encrypted** note with ten words total."
        val metrics = TextMetricsCalculator.compute(sample)
        assertEquals(10, metrics.wordCount)
        assertEquals(sample.length, metrics.characterCount)
        assertEquals(1, metrics.readingTimeMinutes)
    }

    @Test
    fun handlesBlankTextCleanly() {
        val metrics = TextMetricsCalculator.compute("   \n ")
        assertEquals(0, metrics.wordCount)
        assertEquals(0, metrics.readingTimeMinutes)
    }
}
