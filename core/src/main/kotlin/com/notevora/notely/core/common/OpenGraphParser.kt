package com.notevora.notely.core.common

import java.net.URI

data class ParsedOpenGraphData(
    val title: String,
    val description: String,
    val siteName: String,
    val imageUrl: String?,
    val canonicalUrl: String,
)

/**
 * Pure Kotlin Open Graph, Twitter Card, and HTML <head> metadata extractor.
 */
object OpenGraphParser {

    private val metaTagRegex = Regex("<meta\\s+([^>]*?)/?>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val attrRegex = Regex("([a-zA-Z_:.-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'=<>`]+))")
    private val titleTagRegex = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val iconLinkRegex = Regex("<link\\s+([^>]*?)/?>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    fun parse(html: String, baseUrl: String): ParsedOpenGraphData {
        val metaMap = linkedMapOf<String, String>()
        metaTagRegex.findAll(html).forEach { match ->
            val attrs = extractAttributes(match.groupValues[1])
            val key = (attrs["property"] ?: attrs["name"] ?: attrs["itemprop"])?.lowercase()?.trim()
            val value = attrs["content"]?.trim()
            if (!key.isNullOrEmpty() && !value.isNullOrEmpty() && !metaMap.containsKey(key)) {
                metaMap[key] = decodeHtmlEntities(value)
            }
        }

        val htmlTitle = titleTagRegex.find(html)?.groupValues?.getOrNull(1)
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.let(::decodeHtmlEntities)
            .orEmpty()

        val title = metaMap["og:title"]
            ?: metaMap["twitter:title"]
            ?: htmlTitle.takeIf { it.isNotBlank() }
            ?: runCatching { URI(baseUrl).host }.getOrNull().orEmpty().ifBlank { baseUrl }

        val description = metaMap["og:description"]
            ?: metaMap["twitter:description"]
            ?: metaMap["description"]
            ?: ""

        val siteName = metaMap["og:site_name"]
            ?: runCatching { URI(baseUrl).host?.removePrefix("www.") }.getOrNull().orEmpty()

        val rawImage = metaMap["og:image:secure_url"]
            ?: metaMap["og:image:url"]
            ?: metaMap["og:image"]
            ?: metaMap["twitter:image:src"]
            ?: metaMap["twitter:image"]
            ?: findIconHref(html)

        val resolvedImage = rawImage?.let { resolveUrl(baseUrl, it) }
        val canonicalUrl = metaMap["og:url"]?.let { resolveUrl(baseUrl, it) } ?: baseUrl

        return ParsedOpenGraphData(
            title = title,
            description = description,
            siteName = siteName,
            imageUrl = resolvedImage,
            canonicalUrl = canonicalUrl,
        )
    }

    private fun findIconHref(html: String): String? {
        iconLinkRegex.findAll(html).forEach { match ->
            val attrs = extractAttributes(match.groupValues[1])
            val rel = attrs["rel"]?.lowercase().orEmpty()
            val href = attrs["href"]?.trim()
            if (!href.isNullOrBlank() && ("icon" in rel || "apple-touch-icon" in rel)) {
                return href
            }
        }
        return null
    }

    private fun extractAttributes(raw: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        attrRegex.findAll(raw).forEach { m ->
            val name = m.groupValues[1].lowercase()
            val value = m.groupValues[2].ifEmpty { m.groupValues[3].ifEmpty { m.groupValues[4] } }
            map[name] = value
        }
        return map
    }

    internal fun resolveUrl(baseUrl: String, candidate: String): String? {
        val trimmed = candidate.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("data:", ignoreCase = true)) return null
        return runCatching {
            val resolved = URI(baseUrl).resolve(trimmed).toString()
            if (resolved.startsWith("http://", true) || resolved.startsWith("https://", true)) resolved else null
        }.getOrNull()
    }

    internal fun decodeHtmlEntities(input: String): String {
        var out = input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#34;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
        out = Regex("&#(\\d+);").replace(out) { m ->
            val code = m.groupValues[1].toIntOrNull()
            if (code != null && code in 32..0x10FFFF) String(Character.toChars(code)) else m.value
        }
        out = Regex("&#x([0-9a-fA-F]+);").replace(out) { m ->
            val code = m.groupValues[1].toIntOrNull(16)
            if (code != null && code in 32..0x10FFFF) String(Character.toChars(code)) else m.value
        }
        return out
    }
}
