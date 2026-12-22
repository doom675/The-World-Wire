package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ThemePreferences
import com.example.data.local.WorldWireDatabase
import com.example.data.model.AppDestination
import com.example.data.model.Article
import com.example.data.model.MarketQuote
import com.example.data.model.NewsCategory
import com.example.data.model.SourceStatus
import com.example.data.model.SummaryState
import com.example.data.network.AiSummaryRepository
import com.example.data.network.MarketRepository
import com.example.data.network.NewsRepository
import com.example.data.network.PlaceholderAiSummaryRepository
import com.example.data.network.StoryDeduplicator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class WorldWireUiState(
    val selectedTab: AppDestination = AppDestination.FEED,
    val selectedCategory: NewsCategory = NewsCategory.TOP,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val selectedSourceFilter: String? = null,
    val articles: List<Article> = emptyList(),
    val pendingNewArticles: List<Article> = emptyList(),
    val newStoriesCount: Int = 0,
    val newCountByCategory: Map<NewsCategory, Int> = emptyMap(),
    val categoryLastUpdatedMs: Map<NewsCategory, Long> = emptyMap(),
    val activeCategoryRefreshing: NewsCategory? = null,
    val markets: List<MarketQuote> = MarketRepository.defaultUnavailableQuotes(),
    val marketsLastUpdatedMs: Long = 0L,
    val isCryptoStreaming: Boolean = false,
    val sourceStatuses: List<SourceStatus> = emptyList(),
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val lastUpdatedMs: Long = 0L,
    val successfulSourcesCount: Int = 0,
    val totalActiveSourcesCount: Int = 0,
    val errorMessage: String? = null,
    val selectedArticle: Article? = null,
    val summaryState: SummaryState = SummaryState.Idle,
    val scrollToTopSignal: Int = 0
)

private data class FilterCriteria(
    val articles: List<Article>,
    val category: NewsCategory,
    val query: String,
    val sourceFilter: String?
)

class WorldWireViewModel(application: Application) : AndroidViewModel(application) {

    private val database = WorldWireDatabase.getInstance(application)
    private val newsRepository = NewsRepository(database.dao())
    private val marketRepository = MarketRepository(newsRepository.httpClient)
    private val themePreferences = ThemePreferences(application)
    private val aiSummaryRepository: AiSummaryRepository = PlaceholderAiSummaryRepository()

    val sharedHttpClient get() = newsRepository.httpClient

    private val _uiState = MutableStateFlow(
        WorldWireUiState(
            sourceStatuses = newsRepository.initialSourceStatuses()
        )
    )
    val uiState: StateFlow<WorldWireUiState> = _uiState.asStateFlow()

    // Dedicated clock flow collected ONLY inside tiny timestamp leaf composables
    // so the entire feed and LazyColumn NEVER recompose every second.
    private val _liveClockMs = MutableStateFlow(System.currentTimeMillis())
    val liveClockMs: StateFlow<Long> = _liveClockMs.asStateFlow()

    val isDarkMode: StateFlow<Boolean> = themePreferences.isDarkMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val bookmarks: StateFlow<List<Article>> = newsRepository.observeBookmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filtering and Top ranking run completely off the main thread on Dispatchers.Default.
    val filteredArticles: StateFlow<List<Article>> = _uiState
        .map { state ->
            FilterCriteria(
                articles = state.articles,
                category = state.selectedCategory,
                query = state.searchQuery,
                sourceFilter = state.selectedSourceFilter
            )
        }
        .distinctUntilChanged()
        .map { criteria ->
            val ranked = StoryDeduplicator.rankForCategory(criteria.articles, criteria.category)
            val query = criteria.query.trim().lowercase()
            val sourceFilter = criteria.sourceFilter
            if (query.isEmpty() && sourceFilter == null) {
                ranked
            } else {
                ranked.filter { article ->
                    val matchesSource = sourceFilter == null ||
                        article.sourceName.equals(sourceFilter, ignoreCase = true) ||
                        article.alsoReportedBy.any { it.sourceName.equals(sourceFilter, ignoreCase = true) }

                    val matchesQuery = query.isEmpty() ||
                        article.title.lowercase().contains(query) ||
                        article.excerpt.lowercase().contains(query) ||
                        article.sourceName.lowercase().contains(query) ||
                        article.alsoReportedBy.any { it.sourceName.lowercase().contains(query) }

                    matchesSource && matchesQuery
                }
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _bookmarkIds = MutableStateFlow<Set<String>>(emptySet())
    private val refreshMutex = Mutex()
    private var newsPollingJob: Job? = null
    private var marketPollingJob: Job? = null
    private var cryptoStreamJob: Job? = null
    private var clockTickJob: Job? = null
    private var segmentRefreshJob: Job? = null
    private var summaryJob: Job? = null
    private var isForeground = false
    private var hasCompletedInitialLoad = false

    init {
        observeLocalData()
    }

    private fun observeLocalData() {
        viewModelScope.launch {
            newsRepository.observeBookmarkIds().collect { ids ->
                _bookmarkIds.value = ids
                _uiState.update { state ->
                    state.copy(
                        articles = state.articles.map {
                            if (it.isBookmarked == (it.id in ids)) it else it.copy(isBookmarked = it.id in ids)
                        },
                        pendingNewArticles = state.pendingNewArticles.map {
                            if (it.isBookmarked == (it.id in ids)) it else it.copy(isBookmarked = it.id in ids)
                        },
                        selectedArticle = state.selectedArticle?.let {
                            if (it.isBookmarked == (it.id in ids)) it else it.copy(isBookmarked = it.id in ids)
                        }
                    )
                }
            }
        }

        // Instant cold-start hydration from Room cache while live network requests run
        viewModelScope.launch {
            combine(
                newsRepository.observeCachedArticles(),
                _bookmarkIds
            ) { cached, ids ->
                cached.map { it.copy(isBookmarked = it.id in ids) }
            }.collect { cachedWithBookmarks ->
                if (_uiState.value.articles.isEmpty() && cachedWithBookmarks.isNotEmpty()) {
                    _uiState.update { state ->
                        state.copy(
                            articles = cachedWithBookmarks,
                            isInitialLoading = false
                        )
                    }
                }
            }
        }
    }

    fun onAppForeground() {
        if (isForeground) return
        isForeground = true
        _liveClockMs.value = System.currentTimeMillis()
        startClockTicker()
        startLiveMarkets()
        startLiveNewsLoop()
    }

    fun onAppBackground() {
        isForeground = false
        clockTickJob?.cancel()
        cryptoStreamJob?.cancel()
        marketPollingJob?.cancel()
        newsPollingJob?.cancel()
        segmentRefreshJob?.cancel()
    }

    private fun startClockTicker() {
        clockTickJob?.cancel()
        clockTickJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                _liveClockMs.value = System.currentTimeMillis()
            }
        }
    }

    private fun startLiveMarkets() {
        cryptoStreamJob?.cancel()
        cryptoStreamJob = viewModelScope.launch {
            while (isActive) {
                var receivedAny = false
                try {
                    marketRepository.streamLiveCryptoTicks().collect { liveQuote ->
                        receivedAny = true
                        _uiState.update { state ->
                            state.copy(
                                markets = marketRepository.mergeUpdate(state.markets, liveQuote),
                                marketsLastUpdatedMs = System.currentTimeMillis(),
                                isCryptoStreaming = true
                            )
                        }
                    }
                } catch (_: Exception) {
                    // Handled cleanly via reconnect backoff + REST fallback
                }
                _uiState.update { it.copy(isCryptoStreaming = false) }
                delay(if (receivedAny) 3_000L else 12_000L)
            }
        }

        marketPollingJob?.cancel()
        marketPollingJob = viewModelScope.launch {
            val initial = marketRepository.fetchAllMarkets(_uiState.value.markets)
            _uiState.update { state ->
                state.copy(
                    markets = initial,
                    marketsLastUpdatedMs = System.currentTimeMillis()
                )
            }

            var tick = 0
            while (isActive) {
                delay(10_000L)
                tick++
                if (!_uiState.value.isCryptoStreaming) {
                    val cryptoFresh = marketRepository.fetchCryptoSnapshot(_uiState.value.markets)
                    _uiState.update { state ->
                        var merged = state.markets
                        cryptoFresh.forEach { q -> merged = marketRepository.mergeUpdate(merged, q) }
                        state.copy(
                            markets = merged,
                            marketsLastUpdatedMs = System.currentTimeMillis()
                        )
                    }
                }
                if (tick % 2 == 0) {
                    val nonCryptoFresh = marketRepository.fetchEquitiesCommoditiesFx(_uiState.value.markets)
                    _uiState.update { state ->
                        var merged = state.markets
                        nonCryptoFresh.forEach { q -> merged = marketRepository.mergeUpdate(merged, q) }
                        state.copy(
                            markets = merged,
                            marketsLastUpdatedMs = System.currentTimeMillis()
                        )
                    }
                }
            }
        }
    }

    private fun startLiveNewsLoop() {
        newsPollingJob?.cancel()
        newsPollingJob = viewModelScope.launch {
            performFullNewsRefresh(
                isBackgroundPoll = hasCompletedInitialLoad,
                forceBypassRateLimit = !hasCompletedInitialLoad
            )
            hasCompletedInitialLoad = true
            while (isActive) {
                delay(45_000L)
                performFullNewsRefresh(isBackgroundPoll = true, forceBypassRateLimit = false)
            }
        }
    }

    fun manualRefresh() {
        viewModelScope.launch {
            val marketJob = launch {
                val freshMarkets = marketRepository.fetchAllMarkets(_uiState.value.markets)
                _uiState.update {
                    it.copy(
                        markets = freshMarkets,
                        marketsLastUpdatedMs = System.currentTimeMillis()
                    )
                }
            }
            performFullNewsRefresh(isBackgroundPoll = false, forceBypassRateLimit = true)
            marketJob.join()
        }
    }

    private suspend fun performFullNewsRefresh(
        isBackgroundPoll: Boolean,
        forceBypassRateLimit: Boolean
    ) {
        if (!refreshMutex.tryLock()) return
        try {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }

            val result = newsRepository.refreshAllFeeds(
                bookmarkedIds = _bookmarkIds.value,
                forceBypassRateLimit = forceBypassRateLimit
            )

            val now = result.fetchedAtMs
            val updatedCatTimes = NewsCategory.entries.associateWith { now }
            applyFeedResult(
                articles = result.articles,
                statuses = result.sourceStatuses,
                successfulCount = result.successfulSourcesCount,
                totalActiveCount = result.totalActiveSourcesCount,
                fetchedAtMs = now,
                updatedCategories = updatedCatTimes,
                isBackgroundPoll = isBackgroundPoll
            )
        } finally {
            _uiState.update { it.copy(isRefreshing = false) }
            refreshMutex.unlock()
        }
    }

    private fun refreshSegmentInRealTime(category: NewsCategory) {
        segmentRefreshJob?.cancel()
        segmentRefreshJob = viewModelScope.launch {
            _uiState.update { it.copy(activeCategoryRefreshing = category) }
            try {
                val result = newsRepository.refreshCategoryFeeds(
                    category = category,
                    bookmarkedIds = _bookmarkIds.value,
                    forceBypassRateLimit = false
                )
                val now = result.fetchedAtMs
                applyFeedResult(
                    articles = result.articles,
                    statuses = result.sourceStatuses,
                    successfulCount = result.successfulSourcesCount,
                    totalActiveCount = result.totalActiveSourcesCount,
                    fetchedAtMs = now,
                    updatedCategories = mapOf(category to now),
                    isBackgroundPoll = true
                )
            } finally {
                _uiState.update { state ->
                    if (state.activeCategoryRefreshing == category) {
                        state.copy(activeCategoryRefreshing = null)
                    } else state
                }
            }
        }
    }

    private fun applyFeedResult(
        articles: List<Article>,
        statuses: List<SourceStatus>,
        successfulCount: Int,
        totalActiveCount: Int,
        fetchedAtMs: Long,
        updatedCategories: Map<NewsCategory, Long>,
        isBackgroundPoll: Boolean
    ) {
        val currentArticles = _uiState.value.articles
        if (articles.isEmpty()) {
            _uiState.update { state ->
                state.copy(
                    sourceStatuses = statuses,
                    isInitialLoading = false,
                    lastUpdatedMs = fetchedAtMs,
                    successfulSourcesCount = successfulCount,
                    totalActiveSourcesCount = totalActiveCount,
                    errorMessage = if (currentArticles.isEmpty()) {
                        "Unable to reach live RSS feeds. Please check your connection and retry."
                    } else null
                )
            }
            return
        }

        if (isBackgroundPoll && currentArticles.isNotEmpty()) {
            val existingIds = currentArticles.mapTo(HashSet()) { it.id }
            val newItems = articles.filter { it.id !in existingIds }
            val mergedCategoryTimes = _uiState.value.categoryLastUpdatedMs + updatedCategories

            if (newItems.isNotEmpty()) {
                val perCategoryNew = mutableMapOf<NewsCategory, Int>()
                NewsCategory.entries.forEach { cat ->
                    val count = if (cat == NewsCategory.TOP) newItems.size
                    else newItems.count { cat in it.categories }
                    if (count > 0) perCategoryNew[cat] = count
                }
                _uiState.update { state ->
                    state.copy(
                        pendingNewArticles = articles,
                        newStoriesCount = newItems.size,
                        newCountByCategory = perCategoryNew,
                        categoryLastUpdatedMs = mergedCategoryTimes,
                        sourceStatuses = statuses,
                        isInitialLoading = false,
                        lastUpdatedMs = fetchedAtMs,
                        successfulSourcesCount = successfulCount,
                        totalActiveSourcesCount = totalActiveCount,
                        errorMessage = null
                    )
                }
            } else {
                _uiState.update { state ->
                    state.copy(
                        categoryLastUpdatedMs = mergedCategoryTimes,
                        sourceStatuses = statuses,
                        isInitialLoading = false,
                        lastUpdatedMs = fetchedAtMs,
                        successfulSourcesCount = successfulCount,
                        totalActiveSourcesCount = totalActiveCount,
                        errorMessage = null
                    )
                }
            }
        } else {
            _uiState.update { state ->
                state.copy(
                    articles = articles,
                    pendingNewArticles = emptyList(),
                    newStoriesCount = 0,
                    newCountByCategory = emptyMap(),
                    categoryLastUpdatedMs = state.categoryLastUpdatedMs + updatedCategories,
                    sourceStatuses = statuses,
                    isInitialLoading = false,
                    lastUpdatedMs = fetchedAtMs,
                    successfulSourcesCount = successfulCount,
                    totalActiveSourcesCount = totalActiveCount,
                    errorMessage = null
                )
            }
        }
    }

    fun applyPendingNewStories() {
        _uiState.update { state ->
            if (state.pendingNewArticles.isEmpty()) state
            else state.copy(
                articles = state.pendingNewArticles,
                pendingNewArticles = emptyList(),
                newStoriesCount = 0,
                newCountByCategory = emptyMap(),
                scrollToTopSignal = state.scrollToTopSignal + 1
            )
        }
    }

    fun selectTab(destination: AppDestination) {
        _uiState.update { it.copy(selectedTab = destination) }
    }

    fun selectCategory(category: NewsCategory) {
        _uiState.update { state ->
            state.copy(
                selectedCategory = category,
                newCountByCategory = state.newCountByCategory - category
            )
        }
        refreshSegmentInRealTime(category)
    }

    fun toggleSearchActive(active: Boolean) {
        _uiState.update { state ->
            state.copy(
                isSearchActive = active,
                searchQuery = if (!active) "" else state.searchQuery
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectSourceFilter(sourceName: String?) {
        _uiState.update { it.copy(selectedSourceFilter = sourceName) }
    }

    fun clearFilters() {
        _uiState.update {
            it.copy(searchQuery = "", selectedSourceFilter = null, isSearchActive = false)
        }
    }

    fun toggleDarkMode() {
        viewModelScope.launch {
            themePreferences.setDarkMode(!isDarkMode.value)
        }
    }

    fun toggleBookmark(article: Article) {
        viewModelScope.launch {
            newsRepository.toggleBookmark(article)
        }
    }

    fun openArticle(article: Article) {
        summaryJob?.cancel()
        _uiState.update {
            it.copy(
                selectedArticle = article,
                summaryState = SummaryState.Idle
            )
        }
    }

    fun closeArticle() {
        summaryJob?.cancel()
        _uiState.update {
            it.copy(
                selectedArticle = null,
                summaryState = SummaryState.Idle
            )
        }
    }

    fun requestAiSummary(article: Article) {
        summaryJob?.cancel()
        summaryJob = viewModelScope.launch {
            _uiState.update { it.copy(summaryState = SummaryState.Loading) }
            val result = aiSummaryRepository.summarizeArticle(article)
            result.fold(
                onSuccess = { summary ->
                    _uiState.update {
                        it.copy(
                            summaryState = SummaryState.Success(
                                text = summary.text,
                                isPlaceholder = summary.isPlaceholder,
                                notice = summary.notice
                            )
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            summaryState = SummaryState.Error(
                                error.localizedMessage ?: "Could not generate summary."
                            )
                        )
                    }
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        onAppBackground()
        summaryJob?.cancel()
    }
}
