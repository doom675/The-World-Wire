package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.FeedHealthState
import com.example.data.model.SourceRegion
import com.example.data.model.SourceStatus
import com.example.ui.theme.EditorialTheme
import com.example.util.TimeFormatter

@Composable
fun SourceStatusScreen(
    statuses: List<SourceStatus>,
    isRefreshing: Boolean,
    successfulCount: Int,
    totalActiveCount: Int,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = EditorialTheme.colors
    val pakistanSources = statuses.filter { it.region == SourceRegion.PAKISTAN }
    val globalSources = statuses.filter { it.region == SourceRegion.GLOBAL }
    val licensedSources = statuses.filter { it.region == SourceRegion.LICENSED }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("source_status_list")
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceAlt)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.source_status_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.inkPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (totalActiveCount > 0) {
                                "$successfulCount of $totalActiveCount RSS feeds online"
                            } else {
                                stringResource(R.string.source_status_subtitle)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedButton(
                        onClick = onRefresh,
                        enabled = !isRefreshing,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("sources_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.refresh_feeds))
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = colors.divider)
        }

        if (pakistanSources.isNotEmpty()) {
            item {
                RegionHeader(title = stringResource(R.string.region_pakistan).uppercase())
            }
            items(pakistanSources, key = { it.sourceId }) { status ->
                SourceStatusRow(status = status)
                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = colors.divider,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        if (globalSources.isNotEmpty()) {
            item {
                RegionHeader(title = stringResource(R.string.region_global).uppercase())
            }
            items(globalSources, key = { it.sourceId }) { status ->
                SourceStatusRow(status = status)
                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = colors.divider,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        if (licensedSources.isNotEmpty()) {
            item {
                RegionHeader(title = stringResource(R.string.region_licensed).uppercase())
            }
            items(licensedSources, key = { it.sourceId }) { status ->
                SourceStatusRow(status = status)
                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = colors.divider,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun RegionHeader(title: String) {
    val colors = EditorialTheme.colors
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = colors.accentRed,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 6.dp)
    )
    HorizontalDivider(thickness = 1.dp, color = colors.inkPrimary.copy(alpha = 0.2f))
}

@Composable
private fun SourceStatusRow(status: SourceStatus) {
    val colors = EditorialTheme.colors

    val (pillBg, pillFg, pillText, icon) = when (status.state) {
        FeedHealthState.OK -> Quad(
            colors.marketGain.copy(alpha = 0.12f),
            colors.marketGain,
            stringResource(R.string.status_ok),
            Icons.Outlined.CheckCircle
        )
        FeedHealthState.ERROR -> Quad(
            colors.accentRedContainer,
            colors.accentRed,
            stringResource(R.string.status_error),
            Icons.Outlined.ErrorOutline
        )
        FeedHealthState.CHECKING -> Quad(
            colors.surfaceAlt,
            colors.inkMeta,
            stringResource(R.string.status_checking),
            Icons.Outlined.Schedule
        )
        FeedHealthState.REQUIRES_LICENSED_API -> Quad(
            colors.surfaceAlt,
            colors.inkSecondary,
            stringResource(R.string.status_requires_api),
            Icons.Outlined.Lock
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = status.sourceName,
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(pillBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = pillFg,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        ),
                        color = pillFg
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        if (status.state == FeedHealthState.REQUIRES_LICENSED_API) {
            Text(
                text = status.apiNote ?: "Requires licensed wire API credentials.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
        } else {
            Text(
                text = status.feedUrl,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkMeta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            val details = buildList {
                if (status.articleCount > 0) add("${status.articleCount} stories")
                status.httpCode?.let { add("HTTP $it") }
                status.latencyMs?.let { add("${it}ms") }
                if (status.lastCheckedMs > 0L) add("Checked ${TimeFormatter.clockTime(status.lastCheckedMs)}")
            }.joinToString(" · ")
            if (details.isNotBlank()) {
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.inkSecondary
                )
            }
            if (!status.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = status.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.accentRed
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
