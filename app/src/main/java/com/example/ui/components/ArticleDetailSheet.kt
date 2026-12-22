package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.Article
import com.example.data.model.SummaryState
import com.example.ui.theme.EditorialTheme
import com.example.util.TimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ArticleDetailSheet(
    article: Article,
    summaryState: SummaryState,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onToggleBookmark: () -> Unit,
    onShare: () -> Unit,
    onSummarize: () -> Unit
) {
    val colors = EditorialTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = colors.inkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = article.category.label.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accentRed
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onShare, modifier = Modifier.testTag("sheet_share_button")) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = stringResource(R.string.share_article),
                            tint = colors.inkPrimary
                        )
                    }
                    IconButton(onClick = onToggleBookmark, modifier = Modifier.testTag("sheet_bookmark_button")) {
                        Icon(
                            imageVector = if (article.isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = stringResource(
                                if (article.isBookmarked) R.string.bookmark_remove else R.string.bookmark_add
                            ),
                            tint = if (article.isBookmarked) colors.accentRed else colors.inkPrimary
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("sheet_close_button")) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.close_label),
                            tint = colors.inkPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = article.title,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 25.sp,
                    lineHeight = 31.sp
                ),
                color = colors.inkPrimary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "${article.sourceName} · ${TimeFormatter.relativeTime(article.publishedAtMs)} (${TimeFormatter.clockTime(article.publishedAtMs)})",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = colors.inkMeta
            )

            val context = LocalContext.current
            var imageFailed by remember(article.imageUrl) { mutableStateOf(false) }
            if (!article.imageUrl.isNullOrBlank() && !imageFailed) {
                Spacer(modifier = Modifier.height(14.dp))
                val imageRequest = remember(article.imageUrl) {
                    ImageRequest.Builder(context)
                        .data(article.imageUrl)
                        .crossfade(180)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .size(1200, 675)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = article.title,
                    contentScale = ContentScale.Crop,
                    onError = { imageFailed = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.surfaceAlt)
                )
            }

            if (article.excerpt.isNotBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = article.excerpt,
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                    color = colors.inkSecondary
                )
            }

            if (article.alsoReportedBy.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "ALSO REPORTED BY",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = colors.inkMeta
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    article.alsoReportedBy.forEach { ref ->
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, colors.divider),
                            color = colors.surfaceAlt,
                            modifier = Modifier.clickable { onOpenUrl(ref.link) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = ref.sourceName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.inkPrimary
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = null,
                                    tint = colors.inkMeta,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Optional on-demand AI summary block
            when (summaryState) {
                SummaryState.Idle -> {
                    OutlinedButton(
                        onClick = onSummarize,
                        border = BorderStroke(1.dp, colors.divider),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("summarize_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = colors.accentRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.summarize_button),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.inkPrimary
                        )
                    }
                }
                SummaryState.Loading -> {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colors.surfaceAlt,
                        border = BorderStroke(1.dp, colors.divider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colors.accentRed
                            )
                            Text(
                                text = stringResource(R.string.ai_summary_loading),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkSecondary
                            )
                        }
                    }
                }
                is SummaryState.Success -> {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = colors.surfaceAlt,
                        border = BorderStroke(1.dp, colors.divider),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_summary_card")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.accentRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.ai_summary_label).uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentRed
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = summaryState.text,
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                color = colors.inkPrimary
                            )
                            if (summaryState.isPlaceholder || summaryState.notice != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = null,
                                        tint = colors.inkMeta,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .padding(top = 1.dp)
                                    )
                                    Text(
                                        text = summaryState.notice
                                            ?: stringResource(R.string.ai_summary_firebase_notice),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkMeta
                                    )
                                }
                            }
                        }
                    }
                }
                is SummaryState.Error -> {
                    Text(
                        text = summaryState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accentRed
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = { onOpenUrl(article.link) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("read_original_button")
            ) {
                Text(
                    text = stringResource(R.string.read_original, article.sourceName),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
