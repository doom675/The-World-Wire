package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Article
import com.example.ui.components.ArticleRowCard
import com.example.ui.theme.EditorialTheme

@Composable
fun BookmarksScreen(
    bookmarks: List<Article>,
    onArticleClick: (Article) -> Unit,
    onBookmarkClick: (Article) -> Unit,
    onShareClick: (Article) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = EditorialTheme.colors

    if (bookmarks.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.BookmarkBorder,
                    contentDescription = null,
                    tint = colors.inkMeta,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = stringResource(R.string.empty_bookmarks_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.inkPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.empty_bookmarks_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = modifier
                .fillMaxSize()
                .testTag("bookmarks_list")
        ) {
            item {
                Text(
                    text = "${bookmarks.size} SAVED",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accentRed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                )
                HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
            }

            items(items = bookmarks, key = { it.id }) { article ->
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
