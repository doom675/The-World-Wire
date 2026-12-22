package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.RssFeed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.model.AppDestination
import com.example.data.model.Article
import com.example.ui.WorldWireViewModel
import com.example.ui.components.ArticleDetailSheet
import com.example.ui.components.EditorialMasthead
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.SourceStatusScreen
import com.example.ui.theme.EditorialTheme
import com.example.ui.theme.WorldWireTheme

class MainActivity : ComponentActivity() {

    private val viewModel: WorldWireViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Configure shared Coil ImageLoader once with tuned RAM + disk cache and shared OkHttpClient
        val imageLoader = ImageLoader.Builder(applicationContext)
            .okHttpClient(viewModel.sharedHttpClient)
            .memoryCache {
                MemoryCache.Builder(applicationContext)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(applicationContext.cacheDir.resolve("image_cache"))
                    .maxSizeBytes(50L * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(false)
            .build()
        Coil.setImageLoader(imageLoader)

        setContent {
            val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
            WorldWireTheme(darkTheme = isDarkMode) {
                WorldWireApp(
                    viewModel = viewModel,
                    isDarkMode = isDarkMode
                )
            }
        }
    }
}

@Composable
private fun WorldWireApp(
    viewModel: WorldWireViewModel,
    isDarkMode: Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val filteredArticles by viewModel.filteredArticles.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val colors = EditorialTheme.colors

    // Pause live WebSocket & polling loops cleanly when app goes to background
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onAppForeground()
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BackHandler(
        enabled = uiState.selectedTab != AppDestination.FEED || uiState.isSearchActive
    ) {
        if (uiState.isSearchActive) {
            viewModel.toggleSearchActive(false)
        } else {
            viewModel.selectTab(AppDestination.FEED)
        }
    }

    val shareArticle: (Article) -> Unit = { article ->
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, article.title)
            putExtra(
                Intent.EXTRA_TEXT,
                "${article.title} — ${article.sourceName}\n${article.link}"
            )
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share story"))
    }

    val openUrl: (String) -> Unit = { url ->
        runCatching {
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(browserIntent)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    Column(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        HorizontalDivider(thickness = 1.dp, color = colors.divider)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.background,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets(0, 0, 0, 0)
                        ) {
                            NavigationBarItem(
                                selected = uiState.selectedTab == AppDestination.FEED,
                                onClick = { viewModel.selectTab(AppDestination.FEED) },
                                icon = {
                                    Icon(
                                        imageVector = if (uiState.selectedTab == AppDestination.FEED) {
                                            Icons.Filled.Newspaper
                                        } else Icons.Outlined.Newspaper,
                                        contentDescription = stringResource(R.string.nav_feed)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_feed)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = colors.accentRed,
                                    selectedTextColor = colors.accentRed,
                                    indicatorColor = colors.accentRedContainer,
                                    unselectedIconColor = colors.inkMeta,
                                    unselectedTextColor = colors.inkMeta
                                ),
                                modifier = Modifier.testTag("nav_feed")
                            )
                            NavigationBarItem(
                                selected = uiState.selectedTab == AppDestination.BOOKMARKS,
                                onClick = { viewModel.selectTab(AppDestination.BOOKMARKS) },
                                icon = {
                                    Icon(
                                        imageVector = if (uiState.selectedTab == AppDestination.BOOKMARKS) {
                                            Icons.Filled.Bookmark
                                        } else Icons.Outlined.BookmarkBorder,
                                        contentDescription = stringResource(R.string.nav_bookmarks)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_bookmarks)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = colors.accentRed,
                                    selectedTextColor = colors.accentRed,
                                    indicatorColor = colors.accentRedContainer,
                                    unselectedIconColor = colors.inkMeta,
                                    unselectedTextColor = colors.inkMeta
                                ),
                                modifier = Modifier.testTag("nav_bookmarks")
                            )
                            NavigationBarItem(
                                selected = uiState.selectedTab == AppDestination.SOURCES,
                                onClick = { viewModel.selectTab(AppDestination.SOURCES) },
                                icon = {
                                    Icon(
                                        imageVector = if (uiState.selectedTab == AppDestination.SOURCES) {
                                            Icons.Filled.RssFeed
                                        } else Icons.Outlined.RssFeed,
                                        contentDescription = stringResource(R.string.nav_sources)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_sources)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = colors.accentRed,
                                    selectedTextColor = colors.accentRed,
                                    indicatorColor = colors.accentRedContainer,
                                    unselectedIconColor = colors.inkMeta,
                                    unselectedTextColor = colors.inkMeta
                                ),
                                modifier = Modifier.testTag("nav_sources")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.background
                    ) {
                        NavigationRailItem(
                            selected = uiState.selectedTab == AppDestination.FEED,
                            onClick = { viewModel.selectTab(AppDestination.FEED) },
                            icon = {
                                Icon(
                                    imageVector = if (uiState.selectedTab == AppDestination.FEED) {
                                        Icons.Filled.Newspaper
                                    } else Icons.Outlined.Newspaper,
                                    contentDescription = stringResource(R.string.nav_feed)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_feed)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = colors.accentRed,
                                selectedTextColor = colors.accentRed,
                                indicatorColor = colors.accentRedContainer,
                                unselectedIconColor = colors.inkMeta,
                                unselectedTextColor = colors.inkMeta
                            )
                        )
                        NavigationRailItem(
                            selected = uiState.selectedTab == AppDestination.BOOKMARKS,
                            onClick = { viewModel.selectTab(AppDestination.BOOKMARKS) },
                            icon = {
                                Icon(
                                    imageVector = if (uiState.selectedTab == AppDestination.BOOKMARKS) {
                                        Icons.Filled.Bookmark
                                    } else Icons.Outlined.BookmarkBorder,
                                    contentDescription = stringResource(R.string.nav_bookmarks)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_bookmarks)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = colors.accentRed,
                                selectedTextColor = colors.accentRed,
                                indicatorColor = colors.accentRedContainer,
                                unselectedIconColor = colors.inkMeta,
                                unselectedTextColor = colors.inkMeta
                            )
                        )
                        NavigationRailItem(
                            selected = uiState.selectedTab == AppDestination.SOURCES,
                            onClick = { viewModel.selectTab(AppDestination.SOURCES) },
                            icon = {
                                Icon(
                                    imageVector = if (uiState.selectedTab == AppDestination.SOURCES) {
                                        Icons.Filled.RssFeed
                                    } else Icons.Outlined.RssFeed,
                                    contentDescription = stringResource(R.string.nav_sources)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_sources)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = colors.accentRed,
                                selectedTextColor = colors.accentRed,
                                indicatorColor = colors.accentRedContainer,
                                unselectedIconColor = colors.inkMeta,
                                unselectedTextColor = colors.inkMeta
                            )
                        )
                    }
                    VerticalDivider(thickness = 1.dp, color = colors.divider)
                }

                Column(modifier = Modifier.weight(1f)) {
                    EditorialMasthead(
                        lastUpdatedMs = uiState.lastUpdatedMs,
                        liveClockMs = viewModel.liveClockMs,
                        isRefreshing = uiState.isRefreshing,
                        isDarkMode = isDarkMode,
                        showFeedActions = uiState.selectedTab == AppDestination.FEED,
                        onSearchClick = { viewModel.toggleSearchActive(!uiState.isSearchActive) },
                        onRefreshClick = { viewModel.manualRefresh() },
                        onToggleDarkMode = { viewModel.toggleDarkMode() }
                    )

                    when (uiState.selectedTab) {
                        AppDestination.FEED -> FeedScreen(
                            uiState = uiState,
                            articles = filteredArticles,
                            liveClockMs = viewModel.liveClockMs,
                            onCategorySelected = { viewModel.selectCategory(it) },
                            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                            onCloseSearch = { viewModel.toggleSearchActive(false) },
                            onSourceFilterSelected = { viewModel.selectSourceFilter(it) },
                            onClearFilters = { viewModel.clearFilters() },
                            onRefresh = { viewModel.manualRefresh() },
                            onApplyNewStories = { viewModel.applyPendingNewStories() },
                            onArticleClick = { viewModel.openArticle(it) },
                            onBookmarkClick = { viewModel.toggleBookmark(it) },
                            onShareClick = shareArticle,
                            modifier = Modifier.weight(1f)
                        )

                        AppDestination.BOOKMARKS -> BookmarksScreen(
                            bookmarks = bookmarks,
                            onArticleClick = { viewModel.openArticle(it) },
                            onBookmarkClick = { viewModel.toggleBookmark(it) },
                            onShareClick = shareArticle,
                            modifier = Modifier.weight(1f)
                        )

                        AppDestination.SOURCES -> SourceStatusScreen(
                            statuses = uiState.sourceStatuses,
                            isRefreshing = uiState.isRefreshing,
                            successfulCount = uiState.successfulSourcesCount,
                            totalActiveCount = uiState.totalActiveSourcesCount,
                            onRefresh = { viewModel.manualRefresh() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        val activeArticle = uiState.selectedArticle
        if (activeArticle != null) {
            ArticleDetailSheet(
                article = activeArticle,
                summaryState = uiState.summaryState,
                onDismiss = { viewModel.closeArticle() },
                onOpenUrl = openUrl,
                onToggleBookmark = { viewModel.toggleBookmark(activeArticle) },
                onShare = { shareArticle(activeArticle) },
                onSummarize = { viewModel.requestAiSummary(activeArticle) }
            )
        }
    }
}
