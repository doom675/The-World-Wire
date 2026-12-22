package com.example.data.network

import com.example.data.model.Article
import kotlinx.coroutines.delay

/**
 * Single AI summarization boundary so Gemini (via Firebase AI Logic) can be plugged in
 * cleanly once Firebase is enabled.
 */
interface AiSummaryRepository {
    suspend fun summarizeArticle(article: Article): Result<AiSummaryResult>
}

data class AiSummaryResult(
    val text: String,
    val isPlaceholder: Boolean,
    val notice: String?
)

/**
 * Placeholder implementation used when Firebase setup was declined.
 * Never fabricates news, quotes, or numbers — derives a concise preview strictly
 * from the fetched headline and RSS excerpt, and clearly discloses that live
 * Gemini summaries require Firebase AI Logic.
 */
class PlaceholderAiSummaryRepository : AiSummaryRepository {
    override suspend fun summarizeArticle(article: Article): Result<AiSummaryResult> {
        delay(350)
        val excerptLine = article.excerpt
            .trim()
            .ifBlank { "No excerpt text was supplied by the RSS feed for this headline." }
        val sourcesLine = if (article.alsoReportedBy.isNotEmpty()) {
            val others = article.alsoReportedBy.joinToString(", ") { it.sourceName }
            "Also covered by: $others."
        } else {
            "Single-source wire item from ${article.sourceName}."
        }
        val text = buildString {
            append("• ").append(article.title).append('\n')
            append("• ").append(excerptLine).append('\n')
            append("• ").append(sourcesLine)
        }
        return Result.success(
            AiSummaryResult(
                text = text,
                isPlaceholder = true,
                notice = "Sample preview only — live Gemini AI summaries require enabling Firebase AI Logic."
            )
        )
    }
}
