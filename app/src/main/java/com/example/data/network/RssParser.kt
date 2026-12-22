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

    private val imgSrcPattern = Pattern.compile(
        "<img[^>]+src=[\"'](https?://[^\"']+)[\"']",
        Pattern.CASE_INSENSITIVE
    )

    private val whitespacePattern = Pattern.compile("\\s+")

    private val dateFormats = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "EEE, d MMM yyyy HH:mm:ss Z",
        "EEE, d MMM yyyy HH:mm:ss zzz",
        "EEE, dd MMM yy HH:mm:ss Z",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd HH:mm:ss",
        "dd MMM yyyy HH:mm:ss Z"
    )

    fun parse(xmlBody: String, source: NewsSourceConfig): List<RawFeedItem> {
        val cleanedXml = xmlBody.trim().removePrefix("\uFEFF")
        if (cleanedXml.isBlank()) return emptyList()

        val items = mutableListOf<RawFeedItem>()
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

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tagName = parser.name.lowercase(Locale.ROOT)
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
                                        if (type != null && type.startsWith("image/")) {
                                            if (imageUrl == null) imageUrl = sanitizeHttpsUrl(href)
                                        } else if (rel == null || rel == "alternate") {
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
                                    if (link.isBlank() && isPermalink != "false" && text.startsWith("http")) {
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
                                    val looksLikeImage = type.startsWith("image/") ||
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
                                        medium == "image" ||
                                        type.startsWith("image/") ||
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
                    val tagName = parser.name.lowercase(Locale.ROOT)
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
        return items.take(35)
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
        val decoded = Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString()
        return whitespacePattern.matcher(decoded.replace('\u00A0', ' ')).replaceAll(" ").trim()
    }

    private fun parseDate(raw: String): Long {
        if (raw.isBlank()) return System.currentTimeMillis()
        val normalized = raw.trim()
            .replace("UTC", "+0000")
            .replace("GMT", "+0000")
        for (pattern in dateFormats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = true
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(normalized)
                if (parsed != null) {
                    // Guard against bogus future timestamps far beyond clock skew
                    val now = System.currentTimeMillis()
                    return if (parsed.time > now + 3_600_000L) now else parsed.time
                }
            } catch (_: Exception) {
                // Try next pattern
            }
        }
        return System.currentTimeMillis()
    }
}
