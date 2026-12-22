package com.example.data.model

enum class NewsCategory(val label: String) {
    TOP("Top"),
    PAKISTAN("Pakistan"),
    WORLD("World"),
    WAR_CONFLICT("War & Conflict"),
    BUSINESS("Business"),
    ECONOMY("Economy"),
    STOCKS("Stocks"),
    CRYPTO("Crypto")
}

enum class SourceRegion(val label: String) {
    GLOBAL("Global"),
    PAKISTAN("Pakistan"),
    LICENSED("Licensed Wires")
}

enum class FeedHealthState {
    CHECKING,
    OK,
    ERROR,
    REQUIRES_LICENSED_API
}

data class NewsSourceConfig(
    val id: String,
    val name: String,
    val shortName: String,
    val feedUrl: String,
    val siteUrl: String,
    val region: SourceRegion,
    val defaultCategory: NewsCategory,
    val minRefreshSeconds: Int = 60,
    val requiresLicensedApi: Boolean = false,
    val apiNote: String? = null
)

data class SourceRef(
    val sourceId: String,
    val sourceName: String,
    val link: String
)

data class Article(
    val id: String,
    val title: String,
    val excerpt: String,
    val link: String,
    val imageUrl: String?,
    val sourceId: String,
    val sourceName: String,
    val alsoReportedBy: List<SourceRef>,
    val publishedAtMs: Long,
    val category: NewsCategory,
    val categories: Set<NewsCategory>,
    val isPakistan: Boolean,
    val isBookmarked: Boolean = false
)

data class SourceStatus(
    val sourceId: String,
    val sourceName: String,
    val region: SourceRegion,
    val feedUrl: String,
    val siteUrl: String,
    val state: FeedHealthState,
    val httpCode: Int? = null,
    val articleCount: Int = 0,
    val lastCheckedMs: Long = 0L,
    val latencyMs: Long? = null,
    val errorMessage: String? = null,
    val apiNote: String? = null
)

enum class MarketTickDirection {
    UP,
    DOWN,
    NONE
}

data class MarketQuote(
    val id: String,
    val label: String,
    val symbol: String,
    val priceFormatted: String?,
    val numericPrice: Double? = null,
    val changePercent: Double?,
    val updatedAtMs: Long,
    val isDelayed: Boolean,
    val isAvailable: Boolean,
    val sourceName: String,
    val isStreaming: Boolean = false,
    val lastDirection: MarketTickDirection = MarketTickDirection.NONE,
    val lastTickAtMs: Long = 0L
)

enum class AppDestination {
    FEED,
    BOOKMARKS,
    SOURCES
}

sealed interface SummaryState {
    data object Idle : SummaryState
    data object Loading : SummaryState
    data class Success(val text: String, val isPlaceholder: Boolean, val notice: String?) : SummaryState
    data class Error(val message: String) : SummaryState
}
