package com.example.data.network

import android.text.Html
import android.util.Xml
import com.example.data.model.NewsSourceConfig
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.regex.Pattern

data class RawFeedItem(
    val title: String,
    val excerpt: String,
    val link: String,
    val imageUrl: String?,
    val publishedAtMs: Long,
    val source: NewsSourceConfig,
    val rawCategories: List<String>
)

object RssParser {

    private const val MAX_ITEMS_PER_FEED = 35

    private val imgSrcPattern = Pattern.compile(
        "<img[^>]+src=[\"'](https?://[^\"']+)[\"']",
        Pattern.CASE_INSENSITIVE
    )
    private val whitespacePattern = Pattern.compile("\\s+")
    private val isoOffsetPattern = Pattern.compile("([+-]\\d{2}):(\\d{2})$")
    private val htmlTagOrEntityRegex = Regex("[<&]")

    // API 24-safe patterns (no 'XXX' pattern letter which crashes on API < 26)
    private val datePatterns = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "EEE, d MMM yyyy HH:mm:ss Z",
        "EEE, d MMM yyyy HH:mm:ss zzz",
        "EEE, dd MMM yy HH:mm:ss Z",
        "yyyy-MM-dd'T'HH:mm:ssZ",
        "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd HH:mm:ss",
        "dd MMM yyyy HH:mm:ss Z"
    )

    // Reuse SimpleDateFormat instances per thread instead of allocating thousands per refresh
    private val threadLocalFormatters = object : ThreadLocal<List<SimpleDateFormat>>() {
        override fun initialValue(): List<SimpleDateFormat> = datePatterns.map { pattern ->
            SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = true
                timeZone = TimeZone.getTimeZone("UTC")
            }
        }
    }

    fun parse(xmlBody: String, source: NewsSourceConfig): List<RawFeedItem> {
        val cleanedXml = xmlBody.trim().removePrefix("\uFEFF")
        if (cleanedXml.isBlank()) return emptyList()

        val items = ArrayList<RawFeedItem>(MAX_ITEMS_PER_FEED)
        try {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(cleanedXml))

            var eventType = parser.eventType
            var insideItem = false
            var title = ""
            var description = ""
            var contentEncoded = ""
            var link = ""
            var pubDate = ""
            var imageUrl: String? = null
            var bestImageWidth = 0
            val categories = mutableListOf<String>()

            while (eventType != XmlPullParser.END_DOCUMENT && items.size < MAX_ITEMS_PER_FEED) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val rawName = parser.name ?: ""
                        val tagName = rawName.lowercase(Locale.ROOT)
                        val localName = tagName.substringAfter(':')

                        when (tagName) {
                            "item", "entry" -> {
                                insideItem = true
                                title = ""
                                description = ""
                                contentEncoded = ""
                                link = ""
                                pubDate = ""
                                imageUrl = null
                                bestImageWidth = 0
                                categories.clear()
                            }
                            else -> if (insideItem) {
                                when {
                                    tagName == "title" -> {
                                        title = readText(parser)
                                    }
                                    tagName == "description" || tagName == "summary" -> {
                                        val text = readText(parser)
                                        if (description.isBlank()) description = text
                                        if (imageUrl == null) imageUrl = extractFirstImage(text)
                                    }
                                    tagName == "content:encoded" || tagName == "content" -> {
                                        val text = readText(parser)
                                        if (contentEncoded.isBlank()) contentEncoded = text
                                        if (imageUrl == null) imageUrl = extractFirstImage(text)
                                    }
                                    tagName == "link" -> {
                                        val href = parser.getAttributeValue(null, "href")
                                        val rel = parser.getAttributeValue(null, "rel")
                                        val type = parser.getAttributeValue(null, "type")
                                        if (!href.isNullOrBlank()) {
                                            if (type != null && type.startsWith("image/", ignoreCase = true)) {
                                                if (imageUrl == null) imageUrl = sanitizeHttpsUrl(href)
                                            } else if (rel == null || rel.equals("alternate", ignoreCase = true)) {
                                                if (link.isBlank()) link = href.trim()
                                            }
                                        } else {
                                            val textLink = readText(parser)
                                            if (link.isBlank() && textLink.isNotBlank()) {
                                                link = textLink.trim()
                                            }
                                        }
                                    }
                                    tagName == "guid" -> {
                                        val isPermalink = parser.getAttributeValue(null, "isPermaLink")
                                        val text = readText(parser)
                                        if (link.isBlank() &&
                                            !isPermalink.equals("false", ignoreCase = true) &&
                                            (text.startsWith("http://") || text.startsWith("https://"))
                                        ) {
                                            link = text.trim()
                                        }
                                    }
                                    tagName == "pubdate" || tagName == "dc:date" ||
                                        tagName == "published" || tagName == "updated" -> {
                                        val text = readText(parser)
                                        if (pubDate.isBlank() && text.isNotBlank()) pubDate = text.trim()
                                    }
                                    tagName == "category" -> {
                                        val term = parser.getAttributeValue(null, "term")
                                        val text = if (!term.isNullOrBlank()) term else readText(parser)
                                        if (text.isNotBlank()) categories.add(text.trim())
                                    }
                                    tagName == "enclosure" -> {
                                        val url = parser.getAttributeValue(null, "url")
                                        val type = parser.getAttributeValue(null, "type").orEmpty()
                                        val looksLikeImage = type.startsWith("image/", ignoreCase = true) ||
                                            url?.lowercase(Locale.ROOT)?.let {
                                                it.contains(".jpg") || it.contains(".jpeg") ||
                                                    it.contains(".png") || it.contains(".webp")
                                            } == true
                                        if (looksLikeImage && imageUrl == null) {
                                            imageUrl = sanitizeHttpsUrl(url)
                                        }
                                    }
                                    localName == "content" || localName == "thumbnail" -> {
                                        val url = parser.getAttributeValue(null, "url")
                                        val medium = parser.getAttributeValue(null, "medium").orEmpty()
                                        val type = parser.getAttributeValue(null, "type").orEmpty()
                                        val width = parser.getAttributeValue(null, "width")?.toIntOrNull() ?: 0
                                        val isImage = localName == "thumbnail" ||
                                            medium.equals("image", ignoreCase = true) ||
                                            type.startsWith("image/", ignoreCase = true) ||
                                            (medium.isBlank() && type.isBlank())
                                        val cleanUrl = sanitizeHttpsUrl(url)
                                        if (isImage && cleanUrl != null) {
                                            if (imageUrl == null || width > bestImageWidth) {
                                                imageUrl = cleanUrl
                                                bestImageWidth = width
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val tagName = parser.name?.lowercase(Locale.ROOT) ?: ""
                        if ((tagName == "item" || tagName == "entry") && insideItem) {
                            insideItem = false
                            val cleanTitle = cleanHtml(title).trim()
                            val rawBody = description.ifBlank { contentEncoded }
                            val cleanExcerpt = cleanHtml(rawBody).let { text ->
                                if (text.length > 260) text.take(257).substringBeforeLast(' ') + "…"
                                else text
                            }
                            val validLink = sanitizeHttpsUrl(link)
                            if (cleanTitle.isNotBlank() && validLink != null) {
                                val timestamp = parseDate(pubDate)
                                items.add(
                                    RawFeedItem(
                                        title = cleanTitle,
                                        excerpt = cleanExcerpt,
                                        link = validLink,
                                        imageUrl = imageUrl,
                                        publishedAtMs = timestamp,
                                        source = source,
                                        rawCategories = categories.toList()
                                    )
                                )
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
        } catch (_: Exception) {
            // Return whatever valid items were parsed before any malformed trailing markup
        }
        return items
    }

    private fun readText(parser: XmlPullParser): String {
        val result = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    if (depth == 1) result.append(parser.text.orEmpty())
                }
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> break
            }
        }
        return result.toString()
    }

    private fun extractFirstImage(html: String): String? {
        if (!html.contains("<img", ignoreCase = true)) return null
        val matcher = imgSrcPattern.matcher(html)
        while (matcher.find()) {
            val candidate = sanitizeHttpsUrl(matcher.group(1))
            if (candidate != null && !candidate.contains("pixel") && !candidate.contains("1x1")) {
                return candidate
            }
        }
        return null
    }

    private fun sanitizeHttpsUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        val upgraded = when {
            trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("http://") -> "https://" + trimmed.removePrefix("http://")
            trimmed.startsWith("//") -> "https:$trimmed"
            else -> return null
        }
        return upgraded.replace("&amp;", "&")
    }

    fun cleanHtml(raw: String): String {
        if (raw.isBlank()) return ""
        // Fast path: skip expensive Html.fromHtml when no markup or HTML entity exists
        val decoded = if (htmlTagOrEntityRegex.containsMatchIn(raw)) {
            Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString()
        } else {
            raw
        }
        return whitespacePattern.matcher(decoded.replace('\u00A0', ' ')).replaceAll(" ").trim()
    }

    fun parseDate(raw: String): Long {
        if (raw.isBlank()) return System.currentTimeMillis()
        var normalized = raw.trim()
            .replace("UTC", "+0000")
            .replace("GMT", "+0000")
        if (normalized.endsWith("Z")) {
            normalized = normalized.dropLast(1) + "+0000"
        } else {
            // Convert ISO-8601 +05:00 -> +0500 for API 24 SimpleDateFormat compatibility
            normalized = isoOffsetPattern.matcher(normalized).replaceAll("$1$2")
        }

        val formatters = threadLocalFormatters.get() ?: return System.currentTimeMillis()
        val now = System.currentTimeMillis()
        for (formatter in formatters) {
            try {
                val parsed = formatter.parse(normalized)
                if (parsed != null) {
                    return if (parsed.time > now + 3_600_000L) now else parsed.time
                }
            } catch (_: Exception) {
                // Try next pattern
            }
        }
        return now
    }
}
