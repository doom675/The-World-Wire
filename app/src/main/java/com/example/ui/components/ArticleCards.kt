package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.model.Article
import com.example.ui.theme.EditorialTheme
import com.example.util.TimeFormatter

@Composable
fun TopStoryCard(
    article: Article,
    onClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = EditorialTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("top_story_card")
    ) {
        // Real feed image only — never invent placeholder artwork
        if (!article.imageUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = article.imageUrl,
                contentDescription = article.title,
                contentScale = ContentScale.Crop,
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(colors.surfaceAlt)
                    )
                },
                error = {
                    // Omit cleanly if feed image fails to load
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.surfaceAlt)
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Kicker: Category label
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = article.category.label.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = colors.accentRed
            )
            if (article.alsoReportedBy.isNotEmpty()) {
                Text(
                    text = "· ${article.alsoReportedBy.size + 1} SOURCES",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = colors.inkPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = article.title,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 26.sp,
                lineHeight = 31.sp
            ),
            color = colors.inkPrimary
        )

        if (article.excerpt.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = article.excerpt,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.inkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (article.alsoReportedBy.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            val otherNames = article.alsoReportedBy.joinToString(", ") { it.sourceName }
            Text(
                text = stringResource(R.string.also_reported_by, otherNames),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        ArticleMetaRow(
            article = article,
            onBookmarkClick = onBookmarkClick,
            onShareClick = onShareClick
        )
    }
}

@Composable
fun ArticleRowCard(
    article: Article,
    onClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = EditorialTheme.colors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("article_row_${article.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = article.category.label.uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = colors.accentRed
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 18.sp,
                        lineHeight = 23.sp
                    ),
                    color = colors.inkPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (article.excerpt.isNotBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = article.excerpt,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = colors.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!article.imageUrl.isNullOrBlank()) {
                SubcomposeAsyncImage(
                    model = article.imageUrl,
                    contentDescription = article.title,
                    contentScale = ContentScale.Crop,
                    error = {
                        // Hide cleanly on failure
                    },
                    modifier = Modifier
                        .width(96.dp)
                        .height(74.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.surfaceAlt)
                )
            }
        }

        if (article.alsoReportedBy.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            val otherNames = article.alsoReportedBy.joinToString(", ") { it.sourceName }
            Text(
                text = stringResource(R.string.also_reported_by, otherNames),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        ArticleMetaRow(
            article = article,
            onBookmarkClick = onBookmarkClick,
            onShareClick = onShareClick
        )
    }
}

@Composable
private fun ArticleMetaRow(
    article: Article,
    onBookmarkClick: () -> Unit,
    onShareClick: () -> Unit
) {
    val colors = EditorialTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "${article.sourceName} · ${TimeFormatter.relativeTime(article.publishedAtMs)}",
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Medium
            ),
            color = colors.inkMeta,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onShareClick,
                modifier = Modifier.testTag("share_article_${article.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = stringResource(R.string.share_article),
                    tint = colors.inkMeta,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onBookmarkClick,
                modifier = Modifier.testTag("bookmark_article_${article.id}")
            ) {
                Icon(
                    imageVector = if (article.isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = stringResource(
                        if (article.isBookmarked) R.string.bookmark_remove else R.string.bookmark_add
                    ),
                    tint = if (article.isBookmarked) colors.accentRed else colors.inkMeta,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
