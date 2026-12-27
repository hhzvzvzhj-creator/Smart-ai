package com.example.data.remote

import android.util.Xml
import com.example.data.model.NewsArticle
import com.example.data.model.NewsCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.security.MessageDigest

class NewsService(private val client: OkHttpClient) {

    suspend fun fetchCategoryNews(category: NewsCategory): Result<List<NewsArticle>> =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(category.feedUrl)
                    .header("User-Agent", "Mozilla/5.0 SmartAI-Android/1.0")
                    .header("Accept", "application/rss+xml, application/xml, text/xml")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("News feed returned HTTP ${response.code} for ${category.label}.")
                        )
                    }
                    val xml = response.body?.string()
                        ?: return@withContext Result.failure(IllegalStateException("Empty news feed."))
                    val items = parseRssFeed(xml, category)
                    Result.success(items)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun parseRssFeed(xml: String, category: NewsCategory): List<NewsArticle> {
        val articles = mutableListOf<NewsArticle>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var insideItem = false
        var currentTag = ""
        var title = ""
        var link = ""
        var description = ""
        var pubDate = ""
        var source = defaultSourceFor(category)
        var channelTitle = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && articles.size < 30) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name?.lowercase().orEmpty()
                    if (currentTag == "item" || currentTag == "entry") {
                        insideItem = true
                        title = ""
                        link = ""
                        description = ""
                        pubDate = ""
                        source = channelTitle.ifBlank { defaultSourceFor(category) }
                    } else if (insideItem && currentTag == "link") {
                        val href = parser.getAttributeValue(null, "href")
                        if (!href.isNullOrBlank()) {
                            link = href
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        if (!insideItem) {
                            if (currentTag == "title" && channelTitle.isEmpty()) {
                                channelTitle = cleanHtml(text)
                            }
                        } else {
                            when (currentTag) {
                                "title" -> title += text
                                "link" -> if (link.isEmpty()) link = text
                                "description", "summary" -> description += text
                                "pubdate", "published", "updated" -> if (pubDate.isEmpty()) pubDate = text
                                "source" -> source = cleanHtml(text)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val endName = parser.name?.lowercase().orEmpty()
                    if (endName == "item" || endName == "entry") {
                        val cleanTitle = cleanHtml(title)
                        val cleanDesc = cleanHtml(description)
                        if (cleanTitle.isNotBlank() && link.isNotBlank()) {
                            val id = sha1Short(link + cleanTitle)
                            val breaking = articles.size < 2 ||
                                cleanTitle.contains("breaking", ignoreCase = true) ||
                                cleanTitle.contains("urgent", ignoreCase = true)
                            articles.add(
                                NewsArticle(
                                    id = id,
                                    title = cleanTitle,
                                    description = cleanDesc.ifBlank {
                                        "Tap 'Open Original Article' to read the full story from ${source}."
                                    }.take(260),
                                    source = source.ifBlank { defaultSourceFor(category) },
                                    url = link,
                                    category = category,
                                    pubDate = formatShortPubDate(pubDate),
                                    isBreaking = breaking,
                                )
                            )
                        }
                        insideItem = false
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return articles
    }

    private fun defaultSourceFor(category: NewsCategory): String = when (category) {
        NewsCategory.PAKISTAN -> "Dawn News"
        NewsCategory.AI, NewsCategory.EDUCATION -> "Google News"
        else -> "BBC News"
    }

    private fun cleanHtml(raw: String): String {
        return raw
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun formatShortPubDate(raw: String): String {
        if (raw.isBlank()) return "Recent"
        val parts = raw.trim().split(" ")
        return if (parts.size >= 5) {
            "${parts[1]} ${parts[2]} • ${parts[4].take(5)}"
        } else {
            raw.take(22)
        }
    }

    private fun sha1Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
