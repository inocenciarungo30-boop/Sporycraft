package com.example.data.remote

import com.example.model.AudioTrack
import com.example.model.PodcastShow
import com.example.model.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale

class PodcastRssParser(
    private val okHttpClient: OkHttpClient
) {
    suspend fun fetchEpisodes(show: PodcastShow, maxEpisodes: Int = 30): List<AudioTrack> =
        withContext(Dispatchers.IO) {
            if (show.feedUrl.isBlank()) return@withContext emptyList()
            val request = Request.Builder()
                .url(show.feedUrl)
                .header("User-Agent", "Spotycraft/1.0")
                .build()

            val xmlBody = okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                response.body?.string().orEmpty()
            }
            if (xmlBody.isBlank()) return@withContext emptyList()

            parseRssXml(xmlBody, show, maxEpisodes)
        }

    private fun parseRssXml(
        xml: String,
        show: PodcastShow,
        maxEpisodes: Int
    ): List<AudioTrack> {
        val episodes = mutableListOf<AudioTrack>()
        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
        }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var insideItem = false
        var title = ""
        var enclosureUrl = ""
        var durationStr = ""
        var imageUrl = ""
        var guid = ""
        var pubDateStr = ""
        var currentTag = ""
        val textBuffer = StringBuilder()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && episodes.size < maxEpisodes) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.orEmpty().lowercase()
                    textBuffer.setLength(0)
                    if (currentTag == "item") {
                        insideItem = true
                        title = ""
                        enclosureUrl = ""
                        durationStr = ""
                        imageUrl = ""
                        guid = ""
                        pubDateStr = ""
                    } else if (insideItem && currentTag == "enclosure") {
                        val type = parser.getAttributeValue(null, "type").orEmpty()
                        val url = parser.getAttributeValue(null, "url").orEmpty()
                        if (url.isNotBlank() && (type.isBlank() || type.contains("audio", ignoreCase = true))) {
                            enclosureUrl = url
                        }
                    } else if (insideItem && (currentTag == "itunes:image" || currentTag == "media:thumbnail")) {
                        val href = parser.getAttributeValue(null, "href")
                            ?: parser.getAttributeValue(null, "url")
                            ?: ""
                        if (href.isNotBlank()) imageUrl = href
                    }
                }

                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    if (insideItem && currentTag.isNotEmpty()) {
                        textBuffer.append(parser.text.orEmpty())
                    }
                }

                XmlPullParser.END_TAG -> {
                    val tag = parser.name.orEmpty().lowercase()
                    if (insideItem) {
                        val accumulated = textBuffer.toString().trim()
                        if (accumulated.isNotEmpty()) {
                            when (tag) {
                                "title" -> if (title.isBlank()) title = accumulated
                                "itunes:duration" -> if (durationStr.isBlank()) durationStr = accumulated
                                "guid" -> if (guid.isBlank()) guid = accumulated
                                "pubdate" -> if (pubDateStr.isBlank()) pubDateStr = accumulated
                            }
                        }
                        if (tag == "item") {
                            if (title.isNotBlank() && enclosureUrl.isNotBlank()) {
                                val episodeId = "pod_${show.id}_${(guid.ifBlank { enclosureUrl }).hashCode().toUInt()}"
                                episodes.add(
                                    AudioTrack(
                                        id = episodeId,
                                        title = title,
                                        artist = show.author.ifBlank { show.title },
                                        album = show.title,
                                        artworkUrl = imageUrl.ifBlank { show.artworkUrl },
                                        audioUrl = enclosureUrl,
                                        durationMs = parseDurationMs(durationStr),
                                        sourceType = SourceType.PODCAST,
                                        genre = show.genre.ifBlank { "Podcast" },
                                        releaseDateMillis = parseRfcDateMillis(pubDateStr)
                                    )
                                )
                            }
                            insideItem = false
                        }
                    }
                    textBuffer.setLength(0)
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }
        return episodes
    }

    private fun parseDurationMs(raw: String): Long {
        if (raw.isBlank()) return 0L
        val parts = raw.split(":").mapNotNull { it.trim().toLongOrNull() }
        return when (parts.size) {
            1 -> parts[0] * 1000L
            2 -> (parts[0] * 60L + parts[1]) * 1000L
            3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
            else -> 0L
        }
    }

    private fun parseRfcDateMillis(raw: String): Long {
        if (raw.isBlank()) return 0L
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm Z",
            "dd MMM yyyy HH:mm:ss Z"
        )
        for (p in patterns) {
            runCatching {
                val parsed = SimpleDateFormat(p, Locale.US).parse(raw.trim())
                if (parsed != null) return parsed.time
            }
        }
        return 0L
    }
}
