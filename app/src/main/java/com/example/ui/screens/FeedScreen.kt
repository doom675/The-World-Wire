package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.config.NewsSourcesConfig
import com.example.data.model.Article
import com.example.data.model.NewsCategory
import com.example.ui.WorldWireUiState
import com.example.ui.components.ArticleRowCard
import com.example.ui.components.CategoryTabsBar
import com.example.ui.components.MarketsStrip
import com.example.ui.components.TopStoryCard
import com.example.ui.theme.EditorialTheme

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.runtime.getValue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    uiState: WorldWireUiState,
    articles: List<Article>,
    liveClockMs: StateFlow<Long>,
    onCategorySelected: (NewsCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    onSourceFilterSelected: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onRefresh: () -> Unit,
    onApplyNewStories: () -> Unit,
    onArticleClick: (Article) -> Unit,
    onBookmarkClick: (Article) -> Unit,
    onShareClick: (Article) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = EditorialTheme.colors
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.scrollToTopSignal) {
        if (uiState.scrollToTopSignal > 0) {
            listState.animateScrollToItem(0)
        }
    }

    LaunchedEffect(uiState.selectedCategory) {
        listState.scrollToItem(0)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            MarketsStrip(
                quotes = uiState.markets,
                isCryptoStreaming = uiState.isCryptoStreaming,
                liveClockMs = liveClockMs
            )

            CategoryTabsBar(
                selectedCategory = uiState.selectedCategory,
                newCountByCategory = uiState.newCountByCategory,
                onCategorySelected = onCategorySelected
            )

            SegmentFreshnessBar(
                category = uiState.selectedCategory,
                storyCount = articles.size,
                updatedAtMs = uiState.categoryLastUpdatedMs[uiState.selectedCategory] ?: uiState.lastUpdatedMs,
                isSyncing = uiState.activeCategoryRefreshing == uiState.selectedCategory || uiState.isRefreshing,
                liveClockMs = liveClockMs
            )
            HorizontalDivider(thickness = 0.75.dp, color = colors.divider)

            // Expandable Search Input
            AnimatedVisibility(visible = uiState.isSearchActive) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkMeta
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = colors.inkMeta
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = onCloseSearch,
                                modifier = Modifier.testTag("close_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.close_label),
                                    tint = colors.inkPrimary
                                )
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.inkPrimary,
                            unfocusedBorderColor = colors.divider,
                            focusedTextColor = colors.inkPrimary,
                            unfocusedTextColor = colors.inkPrimary,
                            cursorColor = colors.accentRed
                        ),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("search_input")
                    )
                    HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
                }
            }

            // Source Filter Strip
            SourceFilterStrip(
                selectedSource = uiState.selectedSourceFilter,
                onSelectSource = onSourceFilterSelected
            )

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing && !uiState.isInitialLoading,
                onRefresh = onRefresh,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    uiState.isInitialLoading && articles.isEmpty() -> {
                        LoadingEditionState()
                    }
                    uiState.errorMessage != null && articles.isEmpty() -> {
                        ErrorEditionState(
                            message = uiState.errorMessage,
                            onRetry = onRefresh
                        )
                    }
                    articles.isEmpty() -> {
                        EmptyEditionState(
                            hasFilters = uiState.searchQuery.isNotBlank() || uiState.selectedSourceFilter != null,
                            onClearFilters = onClearFilters
                        )
                    }
                    else -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val isWideDesktop = maxWidth >= 840.dp
                            val topStory = articles.first()
                            val remaining = articles.drop(1)

                            if (isWideDesktop) {
                                val rows = remaining.chunked(3)
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(bottom = 24.dp),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("feed_list_grid")
                                ) {
                                    // Featured Lead Story
                                    item(key = "top_${topStory.id}") {
                                        TopStoryCard(
                                            article = topStory,
                                            onClick = { onArticleClick(topStory) },
                                            onBookmarkClick = { onBookmarkClick(topStory) },
                                            onShareClick = { onShareClick(topStory) }
                                        )
                                        HorizontalDivider(thickness = 1.dp, color = colors.divider)
                                    }

                                    // 3-column classic newspaper grid
                                    items(rows.size, key = { idx -> "grid_row_$idx" }) { rowIndex ->
                                        val rowItems = rows[rowIndex]
                                        Column {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(IntrinsicSize.Min)
                                            ) {
                                                for (col in 0 until 3) {
                                                    if (col > 0) {
                                                        VerticalDivider(
                                                            modifier = Modifier.fillMaxHeight(),
                                                            thickness = 0.75.dp,
                                                            color = colors.divider
                                                        )
                                                    }
                                                    val article = rowItems.getOrNull(col)
                                                    if (article != null) {
                                                        ArticleRowCard(
                                                            article = article,
                                                            onClick = { onArticleClick(article) },
                                                            onBookmarkClick = { onBookmarkClick(article) },
                                                            onShareClick = { onShareClick(article) },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    } else {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                            HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
                                        }
                                    }
                                }
                            } else {
                                // Phone single-column classic newspaper list
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(bottom = 24.dp),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("feed_list_single")
                                ) {
                                    item(key = "top_${topStory.id}") {
                                        TopStoryCard(
                                            article = topStory,
                                            onClick = { onArticleClick(topStory) },
                                            onBookmarkClick = { onBookmarkClick(topStory) },
                                            onShareClick = { onShareClick(topStory) }
                                        )
                                        HorizontalDivider(thickness = 1.dp, color = colors.divider)
                                    }

                                    items(
                                        items = remaining,
                                        key = { it.id }
                                    ) { article ->
                                        ArticleRowCard(
                                            article = article,
                                            onClick = { onArticleClick(article) },
                                            onBookmarkClick = { onBookmarkClick(article) },
                                            onShareClick = { onShareClick(article) }
                                        )
                                        HorizontalDivider(
                                            thickness = 0.75.dp,
                                            color = colors.divider,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Non-disruptive "New stories" pill button
        AnimatedVisibility(
            visible = uiState.newStoriesCount > 0,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 140.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.accentRed,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .clickable(onClick = onApplyNewStories)
                    .testTag("new_stories_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ArrowUpward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.new_stories_button, uiState.newStoriesCount),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        color = MaterialTheme.colorScheme.onSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceFilterStrip(
    selectedSource: String?,
    onSelectSource: (String?) -> Unit
) {
    val colors = EditorialTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = selectedSource == null,
                onClick = { onSelectSource(null) },
                label = {
                    Text(
                        text = stringResource(R.string.all_sources),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = colors.inkPrimary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    containerColor = MaterialTheme.colorScheme.background,
                    labelColor = colors.inkSecondary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedSource == null,
                    borderColor = colors.divider,
                    selectedBorderColor = colors.inkPrimary
                ),
                modifier = Modifier.testTag("source_chip_all")
            )

            NewsSourcesConfig.filterableSourceNames.forEach { sourceName ->
                val isSelected = selectedSource == sourceName
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectSource(if (isSelected) null else sourceName) },
                    label = {
                        Text(
                            text = sourceName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.inkPrimary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        containerColor = MaterialTheme.colorScheme.background,
                        labelColor = colors.inkSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = colors.divider,
                        selectedBorderColor = colors.inkPrimary
                    )
                )
            }
        }
        HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
    }
}

@Composable
private fun LoadingEditionState() {
    val colors = EditorialTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator(color = colors.accentRed, strokeWidth = 2.5.dp)
            Text(
                text = stringResource(R.string.loading_news),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ErrorEditionState(message: String, onRetry: () -> Unit) {
    val colors = EditorialTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.WifiOff,
                contentDescription = null,
                tint = colors.accentRed,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = stringResource(R.string.error_network_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.inkPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.inkPrimary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("error_retry_button")
            ) {
                Text(text = stringResource(R.string.retry_label))
            }
        }
    }
}

@Composable
private fun EmptyEditionState(hasFilters: Boolean, onClearFilters: () -> Unit) {
    val colors = EditorialTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Newspaper,
                contentDescription = null,
                tint = colors.inkMeta,
                modifier = Modifier.size(40.dp)
            )
            Text(
                text = stringResource(R.string.empty_feed_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.inkPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.empty_feed_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
                textAlign = TextAlign.Center
            )
            if (hasFilters) {
                OutlinedButton(
                    onClick = onClearFilters,
                    border = BorderStroke(1.dp, colors.divider),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("clear_filters_button")
                ) {
                    Text(
                        text = stringResource(R.string.clear_filters),
                        color = colors.inkPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentFreshnessBar(
    category: NewsCategory,
    storyCount: Int,
    updatedAtMs: Long,
    isSyncing: Boolean,
    liveClockMs: StateFlow<Long>
) {
    val colors = EditorialTheme.colors
    // Isolated clock read: only this compact row updates each second
    val nowMs by liveClockMs.collectAsStateWithLifecycle()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceAlt.copy(alpha = 0.6f))
            .padding(horizontal = 16.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(10.dp),
                    strokeWidth = 1.5.dp,
                    color = colors.accentRed
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(
                            color = colors.marketGain,
                            shape = androidx.compose.foundation.shape.CircleShape
                        )
                )
            }
            Text(
                text = "${category.label.uppercase()} · $storyCount stories",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                ),
                color = colors.inkPrimary
            )
        }

        Text(
            text = when {
                isSyncing -> "Syncing live…"
                updatedAtMs > 0L -> "Live · ${com.example.util.TimeFormatter.relativeTime(updatedAtMs, nowMs)}"
                else -> "Waiting for feed…"
            },
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = colors.inkMeta
        )
    }
}
