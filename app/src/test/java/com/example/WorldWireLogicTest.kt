package com.example

import com.example.data.model.NewsCategory
import com.example.data.model.NewsSourceConfig
import com.example.data.model.SourceRegion
import com.example.data.network.RawFeedItem
import com.example.data.network.RssParser
import com.example.data.network.StoryDeduplicator
import com.example.util.TimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldWireLogicTest {

    private val bbc = NewsSourceConfig(
        id = "bbc_world",
        name = "BBC News",
        shortName = "BBC",
        feedUrl = "https://feeds.bbci.co.uk/news/world/rss.xml",
        siteUrl = "https://www.bbc.com",
        region = SourceRegion.GLOBAL,
        defaultCategory = NewsCategory.WORLD
    )

    private val dawn = NewsSourceConfig(
        id = "dawn",
        name = "Dawn",
        shortName = "Dawn",
        feedUrl = "https://www.dawn.com/feeds/home",
        siteUrl = "https://www.dawn.com",
        region = SourceRegion.PAKISTAN,
        defaultCategory = NewsCategory.PAKISTAN
    )

    @Test
    fun deduplicator_mergesMatchingHeadlinesAndTracksAlsoReportedBy() {
        val now = System.currentTimeMillis()
        val raw = listOf(
            RawFeedItem(
                title = "Pakistan central bank holds policy interest rate steady amid easing inflation",
                excerpt = "Short summary.",
                link = "https://www.dawn.com/news/1",
                imageUrl = null,
                publishedAtMs = now,
                source = dawn,
                rawCategories = emptyList()
            ),
            RawFeedItem(
                title = "Pakistan central bank holds interest rate steady amid inflation decline",
                excerpt = "Longer detailed summary from BBC explaining the central bank decision and outlook for the economy.",
                link = "https://www.bbc.com/news/1",
                imageUrl = "https://ichef.bbci.co.uk/img.jpg",
                publishedAtMs = now - 60_000L,
                source = bbc,
                rawCategories = emptyList()
            )
        )

        val merged = StoryDeduplicator.mergeAndRank(raw, emptySet())
        assertEquals(1, merged.size)
        val story = merged.first()
        assertEquals(1, story.alsoReportedBy.size)
        assertEquals("BBC News", story.alsoReportedBy.first().sourceName)
        assertEquals("https://ichef.bbci.co.uk/img.jpg", story.imageUrl)
        assertTrue(NewsCategory.PAKISTAN in story.categories)
        assertTrue(NewsCategory.ECONOMY in story.categories)
    }

    @Test
    fun deduplicator_ranksMultiSourceStoriesHigherOnTop() {
        val now = System.currentTimeMillis()
        val singleSource = RawFeedItem(
            title = "Unique local science exhibition opens in Zurich today",
            excerpt = "Exhibition details.",
            link = "https://example.com/single",
            imageUrl = null,
            publishedAtMs = now,
            source = bbc,
            rawCategories = emptyList()
        )
        val multi1 = RawFeedItem(
            title = "Global summit agrees historic ceasefire deal for regional conflict",
            excerpt = "Leaders reach agreement.",
            link = "https://www.bbc.com/ceasefire",
            imageUrl = null,
            publishedAtMs = now - 30 * 60_000L,
            source = bbc,
            rawCategories = emptyList()
        )
        val multi2 = RawFeedItem(
            title = "Global summit agrees historic ceasefire deal in regional conflict",
            excerpt = "Leaders reach agreement.",
            link = "https://www.dawn.com/ceasefire",
            imageUrl = null,
            publishedAtMs = now - 35 * 60_000L,
            source = dawn,
            rawCategories = emptyList()
        )

        val merged = StoryDeduplicator.mergeAndRank(listOf(singleSource, multi1, multi2), emptySet())
        val topRanked = StoryDeduplicator.rankForCategory(merged, NewsCategory.TOP)
        assertEquals(2, topRanked.size)
        assertEquals(1, topRanked.first().alsoReportedBy.size)
    }

    @Test
    fun classifier_handlesWordBoundariesForFedAndKp() {
        val now = System.currentTimeMillis()
        val item = RawFeedItem(
            title = "Markets rally after signals from the Fed.",
            excerpt = "Heavy rain disrupts traffic across KP.",
            link = "https://example.com/fed-kp",
            imageUrl = null,
            publishedAtMs = now,
            source = bbc,
            rawCategories = emptyList()
        )
        val article = StoryDeduplicator.mergeAndRank(listOf(item), emptySet()).first()
        assertTrue(NewsCategory.ECONOMY in article.categories)
        assertTrue(NewsCategory.PAKISTAN in article.categories)
    }

    @Test
    fun rssParser_parseDateSupportsIsoAndRfc822Safely() {
        val isoUtc = RssParser.parseDate("2026-12-21T12:00:00Z")
        val isoOffset = RssParser.parseDate("2026-12-21T17:00:00+05:00")
        val rfc822 = RssParser.parseDate("Mon, 21 Dec 2026 12:00:00 +0000")
        assertTrue(isoUtc > 0L)
        assertEquals(isoUtc, isoOffset)
        assertEquals(isoUtc, rfc822)
    }

    @Test
    fun timeFormatter_formatsSecondsMinutesHoursAndChanges() {
        val now = 1_000_000_000L
        assertEquals("Just now", TimeFormatter.relativeTime(now - 2_000L, now))
        assertEquals("12s ago", TimeFormatter.relativeTime(now - 12_000L, now))
        assertEquals("5m ago", TimeFormatter.relativeTime(now - 5 * 60_000L, now))
        assertEquals("2h ago", TimeFormatter.relativeTime(now - 2 * 3_600_000L, now))
        assertEquals("+2.35%", TimeFormatter.formatPercentChange(2.349))
        assertEquals("-1.10%", TimeFormatter.formatPercentChange(-1.1))
    }
}
