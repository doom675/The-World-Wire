package com.example.data.network

import com.example.data.model.Article
import com.example.data.model.NewsCategory
import com.example.data.model.SourceRef
import com.example.data.model.SourceRegion
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs

object StoryDeduplicator {

    private const val DEDUP_WINDOW_MS = 36L * 60L * 60L * 1000L

    private val stopWords = setOf(
        "the", "a", "an", "and", "or", "but", "in", "on", "at", "to", "for", "of", "with",
        "by", "from", "as", "is", "was", "are", "were", "be", "been", "has", "have", "had",
        "it", "its", "this", "that", "these", "those", "after", "over", "into", "about",
        "says", "say", "said", "will", "would", "could", "should", "may", "might", "can",
        "new", "more", "out", "up", "down", "no", "not", "all", "how", "why", "what", "who",
        "when", "where", "live", "updates", "breaking", "news", "watch", "video", "report",
        "reports", "amid", "just", "first", "than", "their", "they", "his", "her"
    )

    private val pakistanKeywords = listOf(
        "pakistan", "islamabad", "karachi", "lahore", "rawalpindi", "peshawar", "quetta",
        "punjab", "sindh", "balochistan", "khyber", "kp ", "shehbaz", "imran khan", "asif zardari",
        "psx", "kse-100", "kse100", "state bank of pakistan", "sbp", "fbr", "pti", "pml-n", "ppp",
        "rupee", "cpec", "imf pakistan", "gwadar", "ispr", "pcb"
    )

    private val warKeywords = listOf(
        "war", "conflict", "airstrike", "airstrikes", "missile", "missiles", "strike", "strikes",
        "troops", "military", "army", "ceasefire", "hostage", "gaza", "ukraine", "russia",
        "israel", "hamas", "hezbollah", "iran", "yemen", "houthi", "sudan", "nato", "artillery",
        "bombing", "shelling", "drone attack", "frontline", "combat", "offensive", "killed in"
    )

    private val cryptoKeywords = listOf(
        "bitcoin", "btc", "ethereum", "eth", "crypto", "cryptocurrency", "blockchain", "solana",
        "binance", "coinbase", "defi", "stablecoin", "token", "altcoin", "web3", "nft",
        "sec crypto", "ripple", "xrp", "dogecoin", "halving", "etf inflow", "mining"
    )

    private val stocksKeywords = listOf(
        "stock", "stocks", "wall street", "nasdaq", "s&p 500", "s&p", "dow jones", "ftse",
        "nikkei", "psx", "kse-100", "kse100", "shares", "equity", "equities", "ipo",
        "earnings", "dividend", "bull market", "bear market", "rally", "selloff", "investor",
        "index", "indices", "treasury yield"
    )

    private val economyKeywords = listOf(
        "economy", "economic", "inflation", "gdp", "central bank", "interest rate", "rate cut",
        "fed ", "federal reserve", "ecb", "imf", "world bank", "tariff", "tariffs", "recession",
        "fiscal", "monetary", "deficit", "debt", "unemployment", "jobs report", "trade war",
        "cpi", "ppi", "budget", "tax", "subsidy", "exports", "imports", "remittances"
    )

    private val businessKeywords = listOf(
        "business", "company", "corporate", "merger", "acquisition", "ceo", "revenue",
        "profit", "loss", "startup", "tech giant", "apple", "google", "microsoft", "amazon",
        "tesla", "nvidia", "oil", "opec", "energy", "bank", "banking", "deal", "billion",
        "supply chain", "airline", "retail", "market"
    )

    private data class Cluster(
        var primary: RawFeedItem,
        val tokens: Set<String>,
        val members: MutableList<RawFeedItem>
    )

    fun normalizeSourceName(name: String): String =
        com.example.data.config.NewsSourcesConfig.normalizePublisherName(name)

    fun mergeAndRank(rawItems: List<RawFeedItem>, bookmarkedIds: Set<String>): List<Article> {
        // Sort newest first with preference for items carrying images and excerpts
        val sorted = rawItems.sortedWith(
            compareByDescending<RawFeedItem> { it.publishedAtMs }
                .thenByDescending { it.imageUrl != null }
                .thenByDescending { it.excerpt.length }
        )

        val clusters = mutableListOf<Cluster>()

        for (item in sorted) {
            val tokens = extractKeywords(item.title)
            if (tokens.size < 2) {
                // Too short to reliably merge — keep as standalone if link unique
                if (clusters.none { it.primary.link == item.link }) {
                    clusters.add(Cluster(item, tokens, mutableListOf(item)))
                }
                continue
            }

            val matchingCluster = clusters.firstOrNull { cluster ->
                if (cluster.primary.link == item.link) return@firstOrNull true
                if (abs(cluster.primary.publishedAtMs - item.publishedAtMs) > DEDUP_WINDOW_MS) {
                    return@firstOrNull false
                }
                val similarity = jaccardSimilarity(tokens, cluster.tokens)
                val sharedCount = tokens.intersect(cluster.tokens).size
                similarity >= 0.42 || (sharedCount >= 4 && similarity >= 0.30)
            }

            if (matchingCluster != null) {
                // Avoid adding duplicate entries from the exact same normalized publisher
                val itemPublisher = normalizeSourceName(item.source.name)
                val alreadyHasPublisher = matchingCluster.members.any {
                    normalizeSourceName(it.source.name) == itemPublisher
                }
                if (!alreadyHasPublisher) {
                    matchingCluster.members.add(item)
                }
                // Keep richer image or excerpt from matching reports
                val current = matchingCluster.primary
                if (current.imageUrl == null && item.imageUrl != null) {
                    matchingCluster.primary = current.copy(imageUrl = item.imageUrl)
                }
                if (current.excerpt.length < 60 && item.excerpt.length > current.excerpt.length) {
                    matchingCluster.primary = matchingCluster.primary.copy(excerpt = item.excerpt)
                }
                if (item.publishedAtMs > matchingCluster.primary.publishedAtMs) {
                    matchingCluster.primary = matchingCluster.primary.copy(publishedAtMs = item.publishedAtMs)
                }
            } else {
                clusters.add(Cluster(item, tokens, mutableListOf(item)))
            }
        }

        return clusters.map { cluster ->
            val primary = cluster.primary
            val primaryPublisher = normalizeSourceName(primary.source.name)
            val otherSources = cluster.members
                .filter { normalizeSourceName(it.source.name) != primaryPublisher }
                .distinctBy { normalizeSourceName(it.source.name) }
                .map {
                    SourceRef(
                        sourceId = it.source.id,
                        sourceName = normalizeSourceName(it.source.name),
                        link = it.link
                    )
                }

            val categories = classifyCategories(primary, cluster.members)
            val id = stableId(primary.link)
            val primaryCategory = categories.firstOrNull { it != NewsCategory.TOP }
                ?: primary.source.defaultCategory

            Article(
                id = id,
                title = primary.title,
                excerpt = primary.excerpt,
                link = primary.link,
                imageUrl = primary.imageUrl,
                sourceId = primary.source.id,
                sourceName = primaryPublisher,
                alsoReportedBy = otherSources,
                publishedAtMs = primary.publishedAtMs,
                category = primaryCategory,
                categories = categories,
                isPakistan = NewsCategory.PAKISTAN in categories,
                isBookmarked = id in bookmarkedIds
            )
        }
    }

    fun rankForCategory(articles: List<Article>, category: NewsCategory): List<Article> {
        val filtered = when (category) {
            NewsCategory.TOP -> articles
            else -> articles.filter { category in it.categories }
        }
        return if (category == NewsCategory.TOP) {
            val now = System.currentTimeMillis()
            filtered.sortedByDescending { article ->
                val ageHours = ((now - article.publishedAtMs).coerceAtLeast(0L)) / 3_600_000.0
                val recencyScore = 100.0 / (1.0 + ageHours * 0.18)
                val multiSourceBoost = article.alsoReportedBy.size * 34.0
                val imageBoost = if (article.imageUrl != null) 8.0 else 0.0
                recencyScore + multiSourceBoost + imageBoost
            }
        } else {
            filtered.sortedByDescending { it.publishedAtMs }
        }
    }

    private fun classifyCategories(primary: RawFeedItem, members: List<RawFeedItem>): Set<NewsCategory> {
        val result = mutableSetOf<NewsCategory>(NewsCategory.TOP)
        val combinedText = buildString {
            append(primary.title).append(' ')
            append(primary.excerpt).append(' ')
            append(primary.rawCategories.joinToString(" ")).append(' ')
            members.forEach { append(it.source.defaultCategory.label).append(' ') }
        }.lowercase(Locale.ROOT)

        // Add default categories from contributing sources
        members.forEach { result.add(it.source.defaultCategory) }

        if (primary.source.region == SourceRegion.PAKISTAN ||
            pakistanKeywords.any { it in combinedText }
        ) {
            result.add(NewsCategory.PAKISTAN)
        }
        if (warKeywords.any { it in combinedText }) {
            result.add(NewsCategory.WAR_CONFLICT)
        }
        if (cryptoKeywords.any { it in combinedText }) {
            result.add(NewsCategory.CRYPTO)
        }
        if (stocksKeywords.any { it in combinedText }) {
            result.add(NewsCategory.STOCKS)
        }
        if (economyKeywords.any { it in combinedText }) {
            result.add(NewsCategory.ECONOMY)
        }
        if (businessKeywords.any { it in combinedText }) {
            result.add(NewsCategory.BUSINESS)
        }
        if (primary.source.region == SourceRegion.GLOBAL &&
            primary.source.defaultCategory == NewsCategory.WORLD
        ) {
            result.add(NewsCategory.WORLD)
        }
        return result
    }

    private fun extractKeywords(title: String): Set<String> {
        val cleaned = title
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s]"), " ")
        return cleaned.split(Regex("\\s+"))
            .filter { it.length >= 3 && it !in stopWords }
            .toSet()
    }

    private fun jaccardSimilarity(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val intersection = a.intersect(b).size.toDouble()
        val union = a.union(b).size.toDouble()
        return if (union == 0.0) 0.0 else intersection / union
    }

    private fun stableId(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.take(12).joinToString("") { "%02x".format(it) }
    }
}
