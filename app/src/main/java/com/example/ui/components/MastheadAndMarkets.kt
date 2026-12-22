package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.MarketQuote
import com.example.data.model.MarketTickDirection
import com.example.data.model.NewsCategory
import com.example.ui.theme.EditorialTheme
import com.example.util.TimeFormatter
import kotlinx.coroutines.flow.StateFlow

@Composable
fun EditorialMasthead(
    lastUpdatedMs: Long,
    liveClockMs: StateFlow<Long>,
    isRefreshing: Boolean,
    isDarkMode: Boolean,
    showFeedActions: Boolean,
    onSearchClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onToggleDarkMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = EditorialTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LiveUtilityStrip(
            lastUpdatedMs = lastUpdatedMs,
            liveClockMs = liveClockMs,
            isRefreshing = isRefreshing
        )

        HorizontalDivider(thickness = 0.75.dp, color = colors.divider)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.masthead_title),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 27.sp,
                    lineHeight = 32.sp,
                    letterSpacing = (-0.6).sp
                ),
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (showFeedActions) {
                IconButton(
                    onClick = onSearchClick,
                    modifier = Modifier.testTag("masthead_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.open_search),
                        tint = colors.inkPrimary
                    )
                }
            }

            IconButton(
                onClick = onRefreshClick,
                enabled = !isRefreshing,
                modifier = Modifier.testTag("masthead_refresh_button")
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colors.inkPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.refresh_feeds),
                        tint = colors.inkPrimary
                    )
                }
            }

            IconButton(
                onClick = onToggleDarkMode,
                modifier = Modifier.testTag("masthead_theme_toggle")
            ) {
                Icon(
                    imageVector = if (isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = stringResource(R.string.toggle_dark_mode),
                    tint = colors.inkPrimary
                )
            }
        }

        // Signature 3px solid navy bottom border
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(colors.mastheadBorder)
        )
    }
}

@Composable
private fun LiveUtilityStrip(
    lastUpdatedMs: Long,
    liveClockMs: StateFlow<Long>,
    isRefreshing: Boolean
) {
    val colors = EditorialTheme.colors
    // Isolated 1-second clock read: only this compact row recomposes each second
    val nowMs by liveClockMs.collectAsStateWithLifecycle()

    val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_pulse_alpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.accentRed)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // GPU-only alpha animation via graphicsLayer
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .graphicsLayer { alpha = pulseAlpha }
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSecondary)
                    )
                    Text(
                        text = stringResource(R.string.live_label),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSecondary
                    )
                }
            }
            Text(
                text = if (isRefreshing) {
                    stringResource(R.string.updating_label)
                } else if (lastUpdatedMs > 0L) {
                    stringResource(R.string.updated_prefix, TimeFormatter.relativeTime(lastUpdatedMs, nowMs))
                } else {
                    TimeFormatter.dateline(nowMs)
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkMeta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = TimeFormatter.dateline(nowMs),
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkMeta,
            maxLines = 1
        )
    }
}

@Composable
fun MarketsStrip(
    quotes: List<MarketQuote>,
    isCryptoStreaming: Boolean,
    liveClockMs: StateFlow<Long>,
    modifier: Modifier = Modifier
) {
    val colors = EditorialTheme.colors
    // Isolated clock read scoped strictly to the ticker strip
    val nowMs by liveClockMs.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceAlt)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(end = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isCryptoStreaming) colors.marketGain else colors.accentRed)
                )
                Column {
                    Text(
                        text = stringResource(R.string.markets_title),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.sp
                        ),
                        color = colors.accentRed
                    )
                    Text(
                        text = if (isCryptoStreaming) "Stream" else "Live",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = if (isCryptoStreaming) colors.marketGain else colors.inkMeta
                    )
                }
            }

            quotes.forEachIndexed { index, quote ->
                if (index > 0) {
                    VerticalDivider(
                        modifier = Modifier
                            .height(28.dp)
                            .padding(horizontal = 8.dp),
                        thickness = 0.75.dp,
                        color = colors.divider
                    )
                }

                val isFlashing = quote.lastTickAtMs > 0L && (nowMs - quote.lastTickAtMs) < 2_500L
                val targetHighlight = when {
                    isFlashing && quote.lastDirection == MarketTickDirection.UP ->
                        colors.marketGain.copy(alpha = 0.16f)
                    isFlashing && quote.lastDirection == MarketTickDirection.DOWN ->
                        colors.marketLoss.copy(alpha = 0.16f)
                    else -> Color.Transparent
                }
                val flashBg by animateColorAsState(
                    targetValue = targetHighlight,
                    animationSpec = tween(durationMillis = 300),
                    label = "market_flash_${quote.id}"
                )

                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(flashBg)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = quote.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = colors.inkPrimary,
                            maxLines = 1
                        )
                        if (quote.isAvailable) {
                            Text(
                                text = quote.priceFormatted.orEmpty(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = colors.inkSecondary,
                                maxLines = 1
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.market_unavailable),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkMeta,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val pct = quote.changePercent
                        if (quote.isAvailable && pct != null) {
                            val changeColor = if (pct >= 0) colors.marketGain else colors.marketLoss
                            Text(
                                text = TimeFormatter.formatPercentChange(pct),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = changeColor
                            )
                        }
                        if (quote.isAvailable && quote.updatedAtMs > 0L) {
                            val statusText = when {
                                quote.isStreaming -> "Stream"
                                quote.isDelayed -> stringResource(R.string.market_delayed)
                                else -> stringResource(R.string.market_live)
                            }
                            val timeLabel = if (!quote.isDelayed && (nowMs - quote.updatedAtMs) < 120_000L) {
                                TimeFormatter.relativeTime(quote.updatedAtMs, nowMs)
                            } else {
                                TimeFormatter.clockTime(quote.updatedAtMs)
                            }
                            Text(
                                text = "$timeLabel · $statusText",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = if (quote.isStreaming) colors.marketGain else colors.inkMeta,
                                maxLines = 1
                            )
                        } else if (!quote.isAvailable) {
                            Text(
                                text = quote.sourceName,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = colors.inkMeta,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
    }
}

@Composable
fun CategoryTabsBar(
    selectedCategory: NewsCategory,
    newCountByCategory: Map<NewsCategory, Int>,
    onCategorySelected: (NewsCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = EditorialTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NewsCategory.entries.forEach { category ->
                val isSelected = category == selectedCategory
                val newBadgeCount = newCountByCategory[category] ?: 0
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable { onCategorySelected(category) }
                        .padding(horizontal = 12.dp)
                        .testTag("category_tab_${category.name.lowercase()}")
                ) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                letterSpacing = 0.1.sp
                            ),
                            color = if (isSelected) colors.accentRed else colors.inkSecondary,
                            maxLines = 1
                        )
                        if (newBadgeCount > 0 && !isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentRed)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(11.dp))
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(2.5.dp)
                            .background(
                                if (isSelected) colors.accentRed else MaterialTheme.colorScheme.background
                            )
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.divider)
    }
}
