package com.example.data.config

import com.example.data.model.NewsCategory
import com.example.data.model.NewsSourceConfig
import com.example.data.model.SourceRegion

/**
 * Single central configuration file for all news sources in The World Wire.
 * Add, edit, or remove sources here — the fetcher, deduplicator, filters,
 * and Source Status page all read directly from this list.
 *
 * Reuters and Associated Press (AP) are intentionally flagged with
 * requiresLicensedApi = true so they are only activated once a licensed API
 * feed URL/key is supplied.
 */
object NewsSourcesConfig {

    val sources: List<NewsSourceConfig> = listOf(
        // ─── Global Trusted RSS Feeds ───────────────────────────────────────────
        NewsSourceConfig(
            id = "bbc_world",
            name = "BBC News",
            shortName = "BBC",
            feedUrl = "https://feeds.bbci.co.uk/news/world/rss.xml",
            siteUrl = "https://www.bbc.com/news/world",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.WORLD,
            minRefreshSeconds = 60
        ),
        NewsSourceConfig(
            id = "bbc_business",
            name = "BBC Business",
            shortName = "BBC",
            feedUrl = "https://feeds.bbci.co.uk/news/business/rss.xml",
            siteUrl = "https://www.bbc.com/news/business",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.BUSINESS,
            minRefreshSeconds = 45
        ),
        NewsSourceConfig(
            id = "bbc_middle_east",
            name = "BBC Middle East",
            shortName = "BBC",
            feedUrl = "https://feeds.bbci.co.uk/news/world/middle_east/rss.xml",
            siteUrl = "https://www.bbc.com/news/world/middle_east",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.WAR_CONFLICT,
            minRefreshSeconds = 45
        ),
        NewsSourceConfig(
            id = "bbc_europe",
            name = "BBC Europe",
            shortName = "BBC",
            feedUrl = "https://feeds.bbci.co.uk/news/world/europe/rss.xml",
            siteUrl = "https://www.bbc.com/news/world/europe",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.WAR_CONFLICT,
            minRefreshSeconds = 45
        ),
        NewsSourceConfig(
            id = "aljazeera",
            name = "Al Jazeera",
            shortName = "Al Jazeera",
            feedUrl = "https://www.aljazeera.com/xml/rss/all.xml",
            siteUrl = "https://www.aljazeera.com",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.WORLD,
            minRefreshSeconds = 45
        ),
        NewsSourceConfig(
            id = "guardian_world",
            name = "The Guardian",
            shortName = "Guardian",
            feedUrl = "https://www.theguardian.com/world/rss",
            siteUrl = "https://www.theguardian.com/world",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.WORLD,
            minRefreshSeconds = 45
        ),
        NewsSourceConfig(
            id = "guardian_business",
            name = "The Guardian Business",
            shortName = "Guardian",
            feedUrl = "https://www.theguardian.com/uk/business/rss",
            siteUrl = "https://www.theguardian.com/business",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.BUSINESS,
            minRefreshSeconds = 45
        ),
        NewsSourceConfig(
            id = "guardian_economics",
            name = "The Guardian Economics",
            shortName = "Guardian",
            feedUrl = "https://www.theguardian.com/business/economics/rss",
            siteUrl = "https://www.theguardian.com/business/economics",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.ECONOMY,
            minRefreshSeconds = 45
        ),
        NewsSourceConfig(
            id = "npr_world",
            name = "NPR",
            shortName = "NPR",
            feedUrl = "https://feeds.npr.org/1004/rss.xml",
            siteUrl = "https://www.npr.org/sections/world/",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.WORLD,
            minRefreshSeconds = 60
        ),
        NewsSourceConfig(
            id = "npr_business",
            name = "NPR Business",
            shortName = "NPR",
            feedUrl = "https://feeds.npr.org/1006/rss.xml",
            siteUrl = "https://www.npr.org/sections/business/",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.BUSINESS,
            minRefreshSeconds = 60
        ),
        NewsSourceConfig(
            id = "dw_world",
            name = "DW News",
            shortName = "DW",
            feedUrl = "https://rss.dw.com/rdf/rss-en-world",
            siteUrl = "https://www.dw.com/en/top-stories/s-9097",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.WORLD,
            minRefreshSeconds = 60
        ),
        NewsSourceConfig(
            id = "dw_business",
            name = "DW Business",
            shortName = "DW",
            feedUrl = "https://rss.dw.com/rdf/rss-en-bus",
            siteUrl = "https://www.dw.com/en/business/s-1431",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.ECONOMY,
            minRefreshSeconds = 60
        ),
        NewsSourceConfig(
            id = "france24",
            name = "France 24",
            shortName = "France 24",
            feedUrl = "https://www.france24.com/en/rss",
            siteUrl = "https://www.france24.com/en/",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.WORLD,
            minRefreshSeconds = 60
        ),
        NewsSourceConfig(
            id = "france24_middle_east",
            name = "France 24 Middle East",
            shortName = "France 24",
            feedUrl = "https://www.france24.com/en/middle-east/rss",
            siteUrl = "https://www.france24.com/en/middle-east/",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.WAR_CONFLICT,
            minRefreshSeconds = 60
        ),
        NewsSourceConfig(
            id = "un_news",
            name = "UN News",
            shortName = "UN News",
            feedUrl = "https://news.un.org/feed/subscribe/en/news/all/rss.xml",
            siteUrl = "https://news.un.org/en/",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.WORLD,
            minRefreshSeconds = 90
        ),
        NewsSourceConfig(
            id = "cnbc_top",
            name = "CNBC",
            shortName = "CNBC",
            feedUrl = "https://www.cnbc.com/id/100003114/device/rss/rss.html",
            siteUrl = "https://www.cnbc.com",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.BUSINESS,
            minRefreshSeconds = 45
        ),
        NewsSourceConfig(
            id = "cnbc_economy",
            name = "CNBC Economy",
            shortName = "CNBC",
            feedUrl = "https://www.cnbc.com/id/20910258/device/rss/rss.html",
            siteUrl = "https://www.cnbc.com/economy/",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.ECONOMY,
            minRefreshSeconds = 45
        ),
        NewsSourceConfig(
            id = "cnbc_markets",
            name = "CNBC Markets",
            shortName = "CNBC",
            feedUrl = "https://www.cnbc.com/id/10000664/device/rss/rss.html",
            siteUrl = "https://www.cnbc.com/markets/",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.STOCKS,
            minRefreshSeconds = 45
        ),
        NewsSourceConfig(
            id = "coindesk",
            name = "CoinDesk",
            shortName = "CoinDesk",
            feedUrl = "https://www.coindesk.com/arc/outboundfeeds/rss/",
            siteUrl = "https://www.coindesk.com",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.CRYPTO,
            minRefreshSeconds = 45
        ),
        NewsSourceConfig(
            id = "cointelegraph",
            name = "Cointelegraph",
            shortName = "Cointelegraph",
            feedUrl = "https://cointelegraph.com/rss",
            siteUrl = "https://cointelegraph.com",
            region = SourceRegion.GLOBAL,
            defaultCategory = NewsCategory.CRYPTO,
            minRefreshSeconds = 45
        ),

        // ─── Pakistan Trusted RSS Feeds ─────────────────────────────────────────
        NewsSourceConfig(
            id = "dawn",
            name = "Dawn",
            shortName = "Dawn",
            feedUrl = "https://www.dawn.com/feeds/home",
            siteUrl = "https://www.dawn.com",
            region = SourceRegion.PAKISTAN,
            defaultCategory = NewsCategory.PAKISTAN,
            minRefreshSeconds = 60
        ),
        NewsSourceConfig(
            id = "express_tribune",
            name = "The Express Tribune",
            shortName = "Tribune",
            feedUrl = "https://tribune.com.pk/feed/home",
            siteUrl = "https://tribune.com.pk",
            region = SourceRegion.PAKISTAN,
            defaultCategory = NewsCategory.PAKISTAN,
            minRefreshSeconds = 60
        ),
        NewsSourceConfig(
            id = "geo_news",
            name = "Geo News",
            shortName = "Geo News",
            feedUrl = "https://www.geo.tv/rss/1/1",
            siteUrl = "https://www.geo.tv",
            region = SourceRegion.PAKISTAN,
            defaultCategory = NewsCategory.PAKISTAN,
            minRefreshSeconds = 60
        ),
        NewsSourceConfig(
            id = "the_news",
            name = "The News",
            shortName = "The News",
            feedUrl = "https://www.thenews.com.pk/rss/1/1",
            siteUrl = "https://www.thenews.com.pk",
            region = SourceRegion.PAKISTAN,
            defaultCategory = NewsCategory.PAKISTAN,
            minRefreshSeconds = 60
        ),
        NewsSourceConfig(
            id = "business_recorder",
            name = "Business Recorder",
            shortName = "BR",
            feedUrl = "https://www.brecorder.com/feeds/latest-news",
            siteUrl = "https://www.brecorder.com",
            region = SourceRegion.PAKISTAN,
            defaultCategory = NewsCategory.ECONOMY,
            minRefreshSeconds = 60
        ),

        // ─── Licensed Wire Services (Inactive Until Licensed API Supplied) ───────
        NewsSourceConfig(
            id = "reuters_api",
            name = "Reuters",
            shortName = "Reuters",
            feedUrl = "",
            siteUrl = "https://www.reuters.com",
            region = SourceRegion.LICENSED,
            defaultCategory = NewsCategory.WORLD,
            requiresLicensedApi = true,
            apiNote = "Available only via licensed Reuters Connect API credentials."
        ),
        NewsSourceConfig(
            id = "ap_api",
            name = "Associated Press",
            shortName = "AP",
            feedUrl = "",
            siteUrl = "https://apnews.com",
            region = SourceRegion.LICENSED,
            defaultCategory = NewsCategory.WORLD,
            requiresLicensedApi = true,
            apiNote = "Available only via licensed AP Media API credentials."
        )
    )

    val activeFeeds: List<NewsSourceConfig>
        get() = sources.filter { !it.requiresLicensedApi && it.feedUrl.isNotBlank() }

    fun normalizePublisherName(name: String): String = name
        .removeSuffix(" Middle East")
        .removeSuffix(" Europe")
        .removeSuffix(" Economics")
        .removeSuffix(" Business")
        .removeSuffix(" Economy")
        .removeSuffix(" Markets")

    fun activeFeedsForCategory(category: NewsCategory): List<NewsSourceConfig> {
        if (category == NewsCategory.TOP) return activeFeeds
        val direct = activeFeeds.filter { it.defaultCategory == category }
        // Supplement keyword-driven segments with broad wire feeds so they always stay fresh
        return when (category) {
            NewsCategory.WAR_CONFLICT -> (direct + activeFeeds.filter {
                it.id in setOf("aljazeera", "guardian_world", "un_news", "dw_world")
            }).distinctBy { it.id }
            NewsCategory.STOCKS -> (direct + activeFeeds.filter {
                it.id in setOf("cnbc_top", "bbc_business", "business_recorder", "guardian_business")
            }).distinctBy { it.id }
            NewsCategory.ECONOMY -> (direct + activeFeeds.filter {
                it.id in setOf("bbc_business", "npr_business", "cnbc_top")
            }).distinctBy { it.id }
            else -> direct.ifEmpty { activeFeeds }
        }
    }

    /**
     * Unique publisher names for the source filter chips/sheet.
     */
    val filterableSourceNames: List<String> by lazy {
        activeFeeds
            .map { normalizePublisherName(it.name) }
            .distinct()
            .sorted()
    }
}
