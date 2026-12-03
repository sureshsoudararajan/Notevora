package com.notevora.notely.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class OpenGraphParserTest {

    @Test
    fun extractsOpenGraphTitleDescriptionAndRelativeThumbnail() {
        val html = """
            <html>
              <head>
                <title>Fallback Title</title>
                <meta property="og:title" content="Notely &amp; Privacy Guide" />
                <meta content="Encrypted notes &amp; offline speech." property="og:description" />
                <meta property="og:site_name" content="Notevora Docs" />
                <meta property="og:image" content="/assets/preview.png" />
                <meta property="og:url" content="https://example.com/guide" />
              </head>
            </html>
        """.trimIndent()

        val parsed = OpenGraphParser.parse(html, "https://example.com/blog/post-1")
        assertEquals("Notely & Privacy Guide", parsed.title)
        assertEquals("Encrypted notes & offline speech.", parsed.description)
        assertEquals("Notevora Docs", parsed.siteName)
        assertEquals("https://example.com/assets/preview.png", parsed.imageUrl)
        assertEquals("https://example.com/guide", parsed.canonicalUrl)
    }

    @Test
    fun fallsBackToHtmlTitleAndTwitterImage() {
        val html = """
            <html><head>
            <title>Sample   Article</title>
            <meta name="description" content="Plain meta description">
            <meta name="twitter:image" content="https://cdn.example.com/thumb.jpg">
            </head></html>
        """.trimIndent()

        val parsed = OpenGraphParser.parse(html, "https://blog.example.com/post")
        assertEquals("Sample Article", parsed.title)
        assertEquals("Plain meta description", parsed.description)
        assertEquals("blog.example.com", parsed.siteName)
        assertEquals("https://cdn.example.com/thumb.jpg", parsed.imageUrl)
    }
}
