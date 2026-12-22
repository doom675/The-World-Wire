package com.example.data.network

import com.example.data.config.NewsSourcesConfig
import com.example.data.local.BookmarkEntity
import com.example.data.local.CachedArticleEntity
import com.example.data.local.WorldWireDao
import com.example.data.model.Article
import com.example.data.model.FeedHealthState
import com.example.data.model.NewsCategory
import com.example.data.model.NewsSourceConfig
import com.example.data.model.SourceRef
import com.example.data.model.SourceStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class FeedRefreshResult(
    val articles: List<Article>,
    val sourceStatuses: List<SourceStatus>,
    val successfulSourcesCount: Int,
    val totalActiveSourcesCount: Int,
    val fetchedAtMs: Long
)

class NewsRepository(
    private val dao: WorldWireDao,
    val httpClient: OkHttpClient = createDefaultHttpClient()
) {

    private data class CachedFeedMeta(
        val items: List<RawFeedItem>,
        val lastFetchedMs: Long,
        val etag: String?,
        val lastModified: String?,
        val lastStatus: SourceStatus
    )

    private val feedCache = ConcurrentHashMap<String, CachedFeedMeta>()
    private val fetchSemaphore = Semaphore(8)

    companion object {
        fun createDefaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(6, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun observeBookmarks(): Flow<List<Article>> = dao.observeBookmarks().map { entities ->
        entities.map { entity ->
            Article(
                id = entity.id,
                title = entity.title,
                excerpt = entity.excerpt,
                link = entity.link,
                imageUrl = entity.imageUrl,
                sourceId = entity.sourceId,
                sourceName = entity.sourceName,
                alsoReportedBy = deserializeSourceRefs(entity.alsoReportedBySerialized),
                publishedAtMs = entity.publishedAtMs,
                category = runCatching { NewsCategory.valueOf(entity.categoryName) }
                    .getOrDefault(NewsCategory.WORLD),
                categories = setOf(
                    NewsCategory.TOP,
                    runCatching { NewsCategory.valueOf(entity.categoryName) }
                        .getOrDefault(NewsCategory.WORLD)
                ),
                isPakistan = entity.categoryName == NewsCategory.PAKISTAN.name,
                isBookmarked = true
            )
        }
    }

    fun observeBookmarkIds(): Flow<Set<String>> = dao.observeBookmarkIds().map { it.toSet() }

    fun observeCachedArticles(): Flow<List<Article>> = dao.observeCachedArticles().map { list ->
        list.map { entity ->
            val cats = entity.categoriesSerialized.split(",")
                .mapNotNull { name -> runCatching { NewsCategory.valueOf(name) }.getOrNull() }
                .toSet()
                .ifEmpty { setOf(NewsCategory.TOP, NewsCategory.WORLD) }
            Article(
                id = entity.id,
                title = entity.title,
                excerpt = entity.excerpt,
                link = entity.link,
                imageUrl = entity.imageUrl,
                sourceId = entity.sourceId,
                sourceName = entity.sourceName,
                alsoReportedBy = deserializeSourceRefs(entity.alsoReportedBySerialized),
                publishedAtMs = entity.publishedAtMs,
                category = runCatching { NewsCategory.valueOf(entity.categoryName) }
                    .getOrDefault(NewsCategory.WORLD),
                categories = cats,
                isPakistan = entity.isPakistan,
                isBookmarked = false
            )
        }
    }

    suspend fun toggleBookmark(article: Article) {
        dao.toggleBookmarkAtomic(
            BookmarkEntity(
                id = article.id,
                title = article.title,
                excerpt = article.excerpt,
                link = article.link,
                imageUrl = article.imageUrl,
                sourceId = article.sourceId,
                sourceName = article.sourceName,
                alsoReportedBySerialized = serializeSourceRefs(article.alsoReportedBy),
                publishedAtMs = article.publishedAtMs,
                categoryName = article.category.name,
                savedAtMs = System.currentTimeMillis()
            )
        )
    }

    fun initialSourceStatuses(): List<SourceStatus> = NewsSourcesConfig.sources.map { source ->
        SourceStatus(
            sourceId = source.id,
            sourceName = source.name,
            region = source.region,
            feedUrl = source.feedUrl,
            siteUrl = source.siteUrl,
            state = if (source.requiresLicensedApi) {
                FeedHealthState.REQUIRES_LICENSED_API
            } else {
                FeedHealthState.CHECKING
            },
            apiNote = source.apiNote
        )
    }

    suspend fun refreshAllFeeds(
        bookmarkedIds: Set<String>,
        forceBypassRateLimit: Boolean = false
    ): FeedRefreshResult = withContext(Dispatchers.IO) {
        val allSources = NewsSourcesConfig.sources
        val now = System.currentTimeMillis()

        val statuses = coroutineScope {
            allSources.map { source ->
                async {
                    if (source.requiresLicensedApi) {
                        SourceStatus(
                            sourceId = source.id,
                            sourceName = source.name,
                            region = source.region,
                            feedUrl = source.feedUrl,
                            siteUrl = source.siteUrl,
                            state = FeedHealthState.REQUIRES_LICENSED_API,
                            lastCheckedMs = now,
                            apiNote = source.apiNote
                        )
                    } else {
                        fetchSingleSource(source, now, forceBypassRateLimit)
                    }
                }
            }.awaitAll()
        }

        return@withContext mergeAndPersist(statuses, bookmarkedIds)
    }

    suspend fun refreshCategoryFeeds(
        category: NewsCategory,
        bookmarkedIds: Set<String>,
        forceBypassRateLimit: Boolean = false
    ): FeedRefreshResult = withContext(Dispatchers.IO) {
        val targetSources = NewsSourcesConfig.activeFeedsForCategory(category)
        val now = System.currentTimeMillis()
        val updatedById = coroutineScope {
            targetSources.map { source ->
                async {
                    source.id to fetchSingleSource(source, now, forceBypassRateLimit)
                }
            }.awaitAll().toMap()
        }

        val allStatuses = NewsSourcesConfig.sources.map { source ->
            when {
                source.requiresLicensedApi -> SourceStatus(
                    sourceId = source.id,
                    sourceName = source.name,
                    region = source.region,
                    feedUrl = source.feedUrl,
                    siteUrl = source.siteUrl,
                    state = FeedHealthState.REQUIRES_LICENSED_API,
                    lastCheckedMs = now,
                    apiNote = source.apiNote
                )
                updatedById.containsKey(source.id) -> updatedById.getValue(source.id)
                else -> feedCache[source.id]?.lastStatus ?: SourceStatus(
                    sourceId = source.id,
                    sourceName = source.name,
                    region = source.region,
                    feedUrl = source.feedUrl,
                    siteUrl = source.siteUrl,
                    state = FeedHealthState.CHECKING
                )
            }
        }
        return@withContext mergeAndPersist(allStatuses, bookmarkedIds)
    }

    private suspend fun mergeAndPersist(
        statuses: List<SourceStatus>,
        bookmarkedIds: Set<String>
    ): FeedRefreshResult {
        val allRawItems = feedCache.values.flatMap { it.items }
        val merged = StoryDeduplicator.mergeAndRank(allRawItems, bookmarkedIds)

        if (merged.isNotEmpty()) {
            val entities = merged.take(320).map { article ->
                CachedArticleEntity(
                    id = article.id,
                    title = article.title,
                    excerpt = article.excerpt,
                    link = article.link,
                    imageUrl = article.imageUrl,
                    sourceId = article.sourceId,
                    sourceName = article.sourceName,
                    alsoReportedBySerialized = serializeSourceRefs(article.alsoReportedBy),
                    publishedAtMs = article.publishedAtMs,
                    categoryName = article.category.name,
                    categoriesSerialized = article.categories.joinToString(",") { it.name },
                    isPakistan = article.isPakistan
                )
            }
            dao.replaceCachedArticles(entities)
        }

        val activeCount = NewsSourcesConfig.activeFeeds.size
        val okCount = statuses.count { it.state == FeedHealthState.OK }
        return FeedRefreshResult(
            articles = merged,
            sourceStatuses = statuses,
            successfulSourcesCount = okCount,
            totalActiveSourcesCount = activeCount,
            fetchedAtMs = System.currentTimeMillis()
        )
    }

    private suspend fun fetchSingleSource(
        source: NewsSourceConfig,
        now: Long,
        forceBypassRateLimit: Boolean
    ): SourceStatus = fetchSemaphore.withPermit {
        val cached = feedCache[source.id]
        val minIntervalMs = source.minRefreshSeconds * 1000L
        if (!forceBypassRateLimit && cached != null && (now - cached.lastFetchedMs) < minIntervalMs) {
            return@withPermit cached.lastStatus
        }

        val startMs = System.currentTimeMillis()
        try {
            val reqBuilder = Request.Builder()
                .url(source.feedUrl)
                .header(
                    "User-Agent",
                    "TheWorldWire/1.0 (+https://theworldwire.app; RSS Reader)"
                )
                .header(
                    "Accept",
                    "application/rss+xml, application/atom+xml, application/rdf+xml, application/xml, text/xml;q=0.9, */*;q=0.5"
                )
            if (cached?.etag != null) {
                reqBuilder.header("If-None-Match", cached.etag)
            }
            if (cached?.lastModified != null) {
                reqBuilder.header("If-Modified-Since", cached.lastModified)
            }

            httpClient.newCall(reqBuilder.build()).execute().use { response ->
                val latency = System.currentTimeMillis() - startMs
                val code = response.code

                if (code == 304 && cached != null) {
                    val status = cached.lastStatus.copy(
                        state = FeedHealthState.OK,
                        httpCode = 304,
                        lastCheckedMs = System.currentTimeMillis(),
                        latencyMs = latency,
                        errorMessage = null
                    )
                    feedCache[source.id] = cached.copy(
                        lastFetchedMs = System.currentTimeMillis(),
                        lastStatus = status
                    )
                    return@withPermit status
                }

                if (!response.isSuccessful) {
                    val errorStatus = SourceStatus(
                        sourceId = source.id,
                        sourceName = source.name,
                        region = source.region,
                        feedUrl = source.feedUrl,
                        siteUrl = source.siteUrl,
                        state = FeedHealthState.ERROR,
                        httpCode = code,
                        articleCount = cached?.items?.size ?: 0,
                        lastCheckedMs = System.currentTimeMillis(),
                        latencyMs = latency,
                        errorMessage = "HTTP $code ${response.message.ifBlank { "error" }}"
                    )
                    if (cached != null) {
                        feedCache[source.id] = cached.copy(
                            lastFetchedMs = System.currentTimeMillis(),
                            lastStatus = errorStatus
                        )
                    }
                    return@withPermit errorStatus
                }

                val xml = response.body?.string().orEmpty()
                val parsed = RssParser.parse(xml, source)
                if (parsed.isEmpty()) {
                    val errorStatus = SourceStatus(
                        sourceId = source.id,
                        sourceName = source.name,
                        region = source.region,
                        feedUrl = source.feedUrl,
                        siteUrl = source.siteUrl,
                        state = FeedHealthState.ERROR,
                        httpCode = code,
                        articleCount = cached?.items?.size ?: 0,
                        lastCheckedMs = System.currentTimeMillis(),
                        latencyMs = latency,
                        errorMessage = "Feed returned no readable entries"
                    )
                    feedCache[source.id] = CachedFeedMeta(
                        items = cached?.items ?: emptyList(),
                        lastFetchedMs = System.currentTimeMillis(),
                        etag = cached?.etag,
                        lastModified = cached?.lastModified,
                        lastStatus = errorStatus
                    )
                    return@withPermit errorStatus
                }

                val status = SourceStatus(
                    sourceId = source.id,
                    sourceName = source.name,
                    region = source.region,
                    feedUrl = source.feedUrl,
                    siteUrl = source.siteUrl,
                    state = FeedHealthState.OK,
                    httpCode = code,
                    articleCount = parsed.size,
                    lastCheckedMs = System.currentTimeMillis(),
                    latencyMs = latency,
                    errorMessage = null
                )
                feedCache[source.id] = CachedFeedMeta(
                    items = parsed,
                    lastFetchedMs = System.currentTimeMillis(),
                    etag = response.header("ETag"),
                    lastModified = response.header("Last-Modified"),
                    lastStatus = status
                )
                status
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - startMs
            val errorStatus = SourceStatus(
                sourceId = source.id,
                sourceName = source.name,
                region = source.region,
                feedUrl = source.feedUrl,
                siteUrl = source.siteUrl,
                state = FeedHealthState.ERROR,
                articleCount = cached?.items?.size ?: 0,
                lastCheckedMs = System.currentTimeMillis(),
                latencyMs = latency,
                errorMessage = e.localizedMessage?.take(90) ?: e.javaClass.simpleName
            )
            feedCache[source.id] = CachedFeedMeta(
                items = cached?.items ?: emptyList(),
                lastFetchedMs = System.currentTimeMillis(),
                etag = cached?.etag,
                lastModified = cached?.lastModified,
                lastStatus = errorStatus
            )
            errorStatus
        }
    }

    private fun serializeSourceRefs(refs: List<SourceRef>): String {
        if (refs.isEmpty()) return ""
        val array = JSONArray()
        refs.forEach { ref ->
            array.put(
                JSONObject()
                    .put("id", ref.sourceId)
                    .put("name", ref.sourceName)
                    .put("link", ref.link)
            )
        }
        return array.toString()
    }

    private fun deserializeSourceRefs(serialized: String): List<SourceRef> {
        if (serialized.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(serialized)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        SourceRef(
                            sourceId = obj.optString("id"),
                            sourceName = obj.optString("name"),
                            link = obj.optString("link")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
