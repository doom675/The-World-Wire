package com.example.data.network

import com.example.data.config.NewsSourcesConfig
import com.example.data.model.Article
import com.example.data.model.NewsCategory
import com.example.data.model.SourceRef
import com.example.data.model.SourceRegion
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs

object StoryDeduplicator {

    private const val DEDUP_WINDOW_MS = 36L * 60L * 60L * 1000L

    private val nonAlnumRegex = Regex("[^a-z0-9\\s]")
    private val whitespaceRegex = Regex("\\s+")

    private val sha256ThreadLocal = object : ThreadLocal<MessageDigest>() {
        override fun initialValue(): MessageDigest = MessageDigest.getInstance("SHA-256")
    }

    private val stopWords = setOf(
        "the", "a", "an", "and", "or", "but", "in", "on", "at", "to", "for", "of", "with",
        "by", "from", "as", "is", "was", "are", "were", "be", "been", "has", "have", "had",
        "it", "its", "this", "that", "these", "those", "after", "over", "into", "about",
        "says", "say", "said", "will", "would", "could", "should", "may", "might", "can",
        "new", "more", "out", "up", "down", "no", "not", "all", "how", "why", "what", "who",
        "when", "where", "live", "updates", "breaking", "news", "watch", "video", "report",
        "reports", "amid", "just", "first", "than", "their", "they", "his", "her"
    )

    private val pakistanRegex = Regex(
        "\\b(pakistan|pakistani|islamabad|karachi|lahore|rawalpindi|peshawar|quetta|punjab|sindh|" +
            "balochistan|khyber|kp|shehbaz|imran khan|asif zardari|psx|kse-100|kse100|" +
            "state bank of pakistan|sbp|fbr|pti|pml-n|ppp|rupee|cpec|gwadar|ispr|pcb)\\b"
    )

    private val warRegex = Regex(
        "\\b(war|conflict|airstrike|airstrikes|missile|missiles|strike|strikes|troops|military|" +
            "army|ceasefire|hostage|hostages|gaza|ukraine|russia|israel|hamas|hezbollah|iran|" +
            "yemen|houthi|sudan|nato|artillery|bombing|shelling|drone attack|frontline|combat|" +
            "offensive|killed in)\\b"
    )

    private val cryptoRegex = Regex(
        "\\b(bitcoin|btc|ethereum|eth|crypto|cryptocurrency|blockchain|solana|binance|coinbase|" +
            "defi|stablecoin|token|altcoin|web3|nft|ripple|xrp|dogecoin|halving|etf inflow|" +
            "crypto mining)\\b"
    )

    private val stocksRegex = Regex(
        "\\b(stock|stocks|wall street|nasdaq|s&p 500|s&p|dow jones|ftse|nikkei|psx|kse-100|" +
            "kse100|shares|equity|equities|ipo|earnings|dividend|bull market|bear market|" +
            "rally|selloff|investor|investors|index|indices|treasury yield)\\b"
    )

    private val economyRegex = Regex(
        "\\b(economy|economic|inflation|gdp|central bank|interest rate|rate cut|fed|" +
            "federal reserve|ecb|imf|world bank|tariff|tariffs|recession|fiscal|monetary|" +
            "deficit|debt|unemployment|jobs report|trade war|cpi|ppi|budget|tax|subsidy|" +
            "exports|imports|remittances)\\b"
    )

    private val businessRegex = Regex(
        "\\b(business|company|corporate|merger|acquisition|ceo|revenue|profit|loss|startup|" +
            "apple|google|microsoft|amazon|tesla|nvidia|oil|opec|energy|bank|banking|deal|" +
            "billion|supply chain|airline|retail|market)\\b"
    )

    private data class Cluster(
        var primary: RawFeedItem,
        var primaryPublisher: String,
        val tokens: Set<String>,
        val members: MutableList<RawFeedItem>,
        val memberPublishers: MutableSet<String>
    )

    fun normalizeSourceName(name: String): String =
        NewsSourcesConfig.normalizePublisherName(name)

    fun mergeAndRank(rawItems: List<RawFeedItem>, bookmarkedIds: Set<String>): List<Article> {
        val sorted = rawItems.sortedWith(
            compareByDescending<RawFeedItem> { it.publishedAtMs }
                .thenByDescending { it.imageUrl != null }
                .thenByDescending { it.excerpt.length }
        )

        val clusters = ArrayList<Cluster>(sorted.size / 2 + 1)

        for (item in sorted) {
            val itemPublisher = normalizeSourceName(item.source.name)
            val tokens = extractKeywords(item.title)
            if (tokens.size < 2) {
                if (clusters.none { it.primary.link == item.link }) {
                    clusters.add(
                        Cluster(
                            primary = item,
                            primaryPublisher = itemPublisher,
                            tokens = tokens,
                            members = mutableListOf(item),
                            memberPublishers = mutableSetOf(itemPublisher)
                        )
                    )
                }
                continue
            }

            var matchingCluster: Cluster? = null
            for (cluster in clusters) {
                if (cluster.primary.link == item.link) {
                    matchingCluster = cluster
                    break
                }
                if (abs(cluster.primary.publishedAtMs - item.publishedAtMs) > DEDUP_WINDOW_MS) {
                    continue
                }
                val sharedCount = countShared(tokens, cluster.tokens)
                if (sharedCount < 2) continue
                val unionCount = tokens.size + cluster.tokens.size - sharedCount
                val similarity = if (unionCount == 0) 0.0 else sharedCount.toDouble() / unionCount
                if (similarity >= 0.42 || (sharedCount >= 4 && similarity >= 0.30)) {
                    matchingCluster = cluster
                    break
                }
            }

            if (matchingCluster != null) {
                if (matchingCluster.memberPublishers.add(itemPublisher)) {
                    matchingCluster.members.add(item)
                }
                val current = matchingCluster.primary
                var updatedPrimary = current
                if (current.imageUrl == null && item.imageUrl != null) {
                    updatedPrimary = updatedPrimary.copy(imageUrl = item.imageUrl)
                }
                if (current.excerpt.length < 60 && item.excerpt.length > current.excerpt.length) {
                    updatedPrimary = updatedPrimary.copy(excerpt = item.excerpt)
                }
                if (item.publishedAtMs > current.publishedAtMs) {
                    updatedPrimary = updatedPrimary.copy(publishedAtMs = item.publishedAtMs)
                }
                matchingCluster.primary = updatedPrimary
            } else {
                clusters.add(
                    Cluster(
                        primary = item,
                        primaryPublisher = itemPublisher,
                        tokens = tokens,
                        members = mutableListOf(item),
                        memberPublishers = mutableSetOf(itemPublisher)
                    )
                )
            }
        }

        return clusters.map { cluster ->
            val primary = cluster.primary
            val primaryPublisher = cluster.primaryPublisher
            val seenOthers = mutableSetOf(primaryPublisher)
            val otherSources = mutableListOf<SourceRef>()
            for (member in cluster.members) {
                val pub = normalizeSourceName(member.source.name)
                if (seenOthers.add(pub)) {
                    otherSources.add(
                        SourceRef(
                            sourceId = member.source.id,
                            sourceName = pub,
                            link = member.link
                        )
                    )
                }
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
        val filtered = if (category == NewsCategory.TOP) {
            articles
        } else {
            articles.filter { category in it.categories }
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
        val result = mutableSetOf(NewsCategory.TOP)
        val combinedText = buildString(primary.title.length + primary.excerpt.length + 64) {
            append(primary.title).append(' ')
            append(primary.excerpt).append(' ')
            for (cat in primary.rawCategories) append(cat).append(' ')
            for (m in members) append(m.source.defaultCategory.label).append(' ')
        }.lowercase(Locale.ROOT)

        for (member in members) {
            result.add(member.source.defaultCategory)
        }

        if (primary.source.region == SourceRegion.PAKISTAN || pakistanRegex.containsMatchIn(combinedText)) {
            result.add(NewsCategory.PAKISTAN)
        }
        if (warRegex.containsMatchIn(combinedText)) {
            result.add(NewsCategory.WAR_CONFLICT)
        }
        if (cryptoRegex.containsMatchIn(combinedText)) {
            result.add(NewsCategory.CRYPTO)
        }
        if (stocksRegex.containsMatchIn(combinedText)) {
            result.add(NewsCategory.STOCKS)
        }
        if (economyRegex.containsMatchIn(combinedText)) {
            result.add(NewsCategory.ECONOMY)
        }
        if (businessRegex.containsMatchIn(combinedText)) {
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
        val cleaned = nonAlnumRegex.replace(title.lowercase(Locale.ROOT), " ")
        return whitespaceRegex.split(cleaned)
            .filterTo(HashSet()) { it.length >= 3 && it !in stopWords }
    }

    private fun countShared(a: Set<String>, b: Set<String>): Int {
        val (small, large) = if (a.size <= b.size) a to b else b to a
        var count = 0
        for (item in small) {
            if (item in large) count++
        }
        return count
    }

    private fun stableId(input: String): String {
        val digest = sha256ThreadLocal.get() ?: MessageDigest.getInstance("SHA-256")
        digest.reset()
        val bytes = digest.digest(input.toByteArray())
        val sb = StringBuilder(24)
        for (i in 0 until 12) {
            val v = bytes[i].toInt() and 0xFF
            sb.append(HEX[v ushr 4]).append(HEX[v and 0x0F])
        }
        return sb.toString()
    }

    private val HEX = charArrayOf('0','1','2','3','4','5','6','7','8','9','a','b','c','d','e','f')
}
