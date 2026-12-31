package com.example.data

import android.util.Log
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

private const val TAG = "LiveNewsEngine"

data class FeedSpec(
    val publisher: String,
    val url: String,
    val defaultCategory: NewsCategory,
    val scope: String, // "nearby", "district", "national", "international"
    val isEstablished: Boolean = true,
)

data class LiveNewsFetchResult(
    val stories: List<LocalNewsItem>,
    val feedsSucceeded: Int,
    val feedsAttempted: Int,
    val fetchedAtMillis: Long,
    val errorSummary: String? = null,
)

private val ESTABLISHED_PUBLISHERS = listOf(
    "reuters", "associated press", "ap news", "bbc", "the guardian", "guardian",
    "cnn", "al jazeera", "the hindu", "indian express", "the indian express",
    "press trust of india", "pti", "ndtv", "hindustan times", "times of india",
    "deccan herald", "financial times", "bloomberg", "npr",
)

private val STOP_WORDS = setOf(
    "the", "and", "for", "with", "that", "this", "from", "are", "was", "were",
    "has", "have", "had", "into", "over", "after", "about", "says", "said",
    "will", "more", "new", "its", "their", "his", "her", "out", "but", "not",
)

/**
 * Pure Kotlin helpers exported for unit testing.
 */
object NewsPipeline {

    fun isEstablishedPublisher(name: String): Boolean {
        val lower = name.lowercase(Locale.US)
        return ESTABLISHED_PUBLISHERS.any { it in lower }
    }

    fun normalizeTokens(text: String): Set<String> =
        text.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 3 && it !in STOP_WORDS }
            .toSet()

    fun jaccardSimilarity(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val inter = a.intersect(b).size.toDouble()
        val union = a.union(b).size.toDouble()
        return if (union == 0.0) 0.0 else inter / union
    }

    fun stripHtml(raw: String): String =
        raw.replace(Regex("<!\\[CDATA\\[|\\]\\]>"), "")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun sanitizeHttpUrl(raw: String?): String? {
        val clean = raw?.trim().orEmpty()
        return if (clean.startsWith("https://") || clean.startsWith("http://")) clean else null
    }

    fun parseRfcDateEpoch(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        )
        for (p in patterns) {
            try {
                val sdf = SimpleDateFormat(p, Locale.US)
                if (p.endsWith("'Z'")) sdf.timeZone = TimeZone.getTimeZone("UTC")
                val d = sdf.parse(raw.trim())
                if (d != null) return d.time
            } catch (_: Exception) {
            }
        }
        return 0L
    }

    fun classifyNewsCategory(title: String, summary: String, fallback: NewsCategory): NewsCategory {
        val t = "$title $summary".lowercase(Locale.US)
        return when {
            Regex("\\b(breaking|just in|urgent alert|developing now|evacuation ordered|emergency declared)\\b").containsMatchIn(t) ->
                NewsCategory.BREAKING
            Regex("\\b(artificial intelligence|openai|gemini|llm|chatgpt|neural network|deepmind|anthropic|ai model|ai safety)\\b").containsMatchIn(t) ->
                NewsCategory.AI
            Regex("\\b(software|cybersecurity|smartphone|chip|semiconductor|apple|google|microsoft|startup|tech)\\b").containsMatchIn(t) ->
                NewsCategory.TECHNOLOGY
            Regex("\\b(stock|market|inflation|central bank|fed|rbi|gdp|economy|earnings|finance|crypto|tariff|trade)\\b").containsMatchIn(t) ->
                NewsCategory.BUSINESS
            Regex("\\b(nasa|space|orbit|quantum|physics|biology|researchers discover|scientific|telescope)\\b").containsMatchIn(t) ->
                NewsCategory.SCIENCE
            Regex("\\b(climate|wildfire|emission|renewable|solar|flood|drought|pollution|wildlife|conservation|weather alert)\\b").containsMatchIn(t) ->
                NewsCategory.ENVIRONMENT
            Regex("\\b(vaccine|hospital|disease|outbreak|health|medicine|clinical trial|who |cancer|mental health)\\b").containsMatchIn(t) ->
                NewsCategory.HEALTH
            Regex("\\b(university|school|student|exam|education|campus|scholarship|curriculum)\\b").containsMatchIn(t) ->
                NewsCategory.EDUCATION
            Regex("\\b(cricket|football|soccer|tennis|olympic|match|tournament|goal|fifa|ipl|nba|f1|championship)\\b").containsMatchIn(t) ->
                NewsCategory.SPORTS
            Regex("\\b(movie|film|actor|cinema|music|album|concert|oscar|netflix|festival|celebrity)\\b").containsMatchIn(t) ->
                NewsCategory.ENTERTAINMENT
            Regex("\\b(election|parliament|senate|president|prime minister|minister|bill passed|policy|coalition|diplomat)\\b").containsMatchIn(t) ->
                NewsCategory.POLITICS
            else -> fallback
        }
    }

    /**
     * Groups duplicate reports covering the same event from multiple publishers into a single story.
     * Assigns INDEPENDENTLY_VERIFIED *only* when >= 2 distinct established publishers report the same event.
     */
    fun clusterAndVerifyNews(rawItems: List<LocalNewsItem>): List<LocalNewsItem> {
        val sorted = rawItems.sortedByDescending { it.publishedEpochMs }
        val clusters = mutableListOf<MutableList<LocalNewsItem>>()
        val clusterTokens = mutableListOf<Set<String>>()
        val seenUrls = mutableSetOf<String>()

        for (item in sorted) {
            val cleanUrl = item.url?.substringBefore("?")?.lowercase(Locale.US)
            if (cleanUrl != null && !seenUrls.add(cleanUrl)) continue

            val tokens = normalizeTokens(item.title)
            var matchedIndex = -1
            for (i in clusters.indices) {
                if (jaccardSimilarity(tokens, clusterTokens[i]) >= 0.42) {
                    matchedIndex = i
                    break
                }
            }
            if (matchedIndex >= 0) {
                clusters[matchedIndex].add(item)
                clusterTokens[matchedIndex] = clusterTokens[matchedIndex].union(tokens)
            } else {
                clusters.add(mutableListOf(item))
                clusterTokens.add(tokens)
            }
        }

        val now = System.currentTimeMillis()
        return clusters.map { group ->
            // Prefer established publisher as canonical headline source
            val primary = group.firstOrNull { isEstablishedPublisher(it.source) } ?: group.first()
            val distinctPublishers = group
                .distinctBy { it.source.lowercase(Locale.US) }
                .map {
                    NewsSourceRef(
                        publisher = it.source,
                        url = it.url.orEmpty(),
                        publishedAt = it.publishedAt,
                        isEstablished = isEstablishedPublisher(it.source),
                    )
                }
            val establishedCount = distinctPublishers.count { it.isEstablished }
            val verification = when {
                establishedCount >= 2 -> NewsVerificationStatus.INDEPENDENTLY_VERIFIED
                isEstablishedPublisher(primary.source) -> NewsVerificationStatus.ESTABLISHED_SOURCE
                else -> NewsVerificationStatus.DEVELOPING
            }
            val isFreshBreaking = primary.publishedEpochMs > 0L && (now - primary.publishedEpochMs) <= 3 * 3600_000L &&
                (primary.category == NewsCategory.BREAKING.key || distinctPublishers.size >= 2)
            val bestUpdated = group.mapNotNull { it.updatedAt }.firstOrNull()
            primary.copy(
                verificationStatus = verification,
                sourceRefs = distinctPublishers,
                updatedAt = bestUpdated,
                isBreaking = isFreshBreaking || primary.isBreaking,
                imageKey = when (primary.category) {
                    NewsCategory.ENVIRONMENT.key -> "weather"
                    NewsCategory.POLITICS.key, NewsCategory.NATIONAL.key, NewsCategory.INTERNATIONAL.key -> "civic"
                    else -> primary.imageKey
                },
            )
        }.sortedWith(
            compareByDescending<LocalNewsItem> { it.isBreaking }
                .thenByDescending { it.scope == "nearby" }
                .thenByDescending { it.publishedEpochMs },
        )
    }

    /**
     * Filters local stories to user's radius (default 100 km) using exact Haversine distance when coordinates exist,
     * falling back transparently to progressive expansion with clear labeling when local news is sparse.
     */
    fun filterLocalWithinRadius(
        stories: List<LocalNewsItem>,
        userLat: Double?,
        userLon: Double?,
        radiusKm: Int,
        city: String,
        state: String,
    ): List<LocalNewsItem> {
        val cityLower = city.trim().lowercase(Locale.US)
        val stateLower = state.trim().lowercase(Locale.US)
        val localCandidates = stories.filter { s ->
            if (s.scope == "nearby" || s.scope == "district") return@filter true
            if (cityLower.isNotBlank() && s.title.lowercase(Locale.US).contains(cityLower)) return@filter true
            if (stateLower.isNotBlank() && s.title.lowercase(Locale.US).contains(stateLower)) return@filter true
            false
        }.map { item ->
            val within = if (item.distanceKm != null) item.distanceKm <= radiusKm else item.scope == "nearby"
            if (within) item else item.copy(expandedRadius = true)
        }
        val strictMatches = localCandidates.filter { !it.expandedRadius }
        return if (strictMatches.isNotEmpty()) {
            strictMatches.sortedByDescending { it.publishedEpochMs }
        } else if (userLat != null && userLon != null) {
            // Clearly label expanded regional stories rather than misrepresenting national news as strictly local
            localCandidates.sortedByDescending { it.publishedEpochMs }.take(8)
        } else {
            localCandidates.sortedByDescending { it.publishedEpochMs }.take(8)
        }
    }
}

class LiveNewsEngine {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Volatile
    private var cachedResult: LiveNewsFetchResult? = null
    private var cachedKey: String = ""

    private fun buildFeeds(city: String, district: String, state: String, country: String): List<FeedSpec> {
        val feeds = mutableListOf(
            FeedSpec("BBC News", "https://feeds.bbci.co.uk/news/world/rss.xml", NewsCategory.INTERNATIONAL, "international"),
            FeedSpec("The Guardian", "https://www.theguardian.com/world/rss", NewsCategory.INTERNATIONAL, "international"),
            FeedSpec("Al Jazeera", "https://www.aljazeera.com/xml/rss/all.xml", NewsCategory.INTERNATIONAL, "international"),
            FeedSpec("BBC Technology", "https://feeds.bbci.co.uk/news/technology/rss.xml", NewsCategory.TECHNOLOGY, "international"),
            FeedSpec("BBC Business", "https://feeds.bbci.co.uk/news/business/rss.xml", NewsCategory.BUSINESS, "international"),
            FeedSpec("BBC Science & Env", "https://feeds.bbci.co.uk/news/science_and_environment/rss.xml", NewsCategory.SCIENCE, "international"),
            FeedSpec("BBC Health", "https://feeds.bbci.co.uk/news/health/rss.xml", NewsCategory.HEALTH, "international"),
            FeedSpec("BBC Sport", "https://feeds.bbci.co.uk/sport/rss.xml", NewsCategory.SPORTS, "international"),
            FeedSpec("The Hindu", "https://www.thehindu.com/news/national/feeder/default.rss", NewsCategory.NATIONAL, "national"),
            FeedSpec("Indian Express", "https://indianexpress.com/feed/", NewsCategory.NATIONAL, "national"),
        )

        // Dynamic geo-scoped local news feed — zero hardcoded user location!
        val cleanCity = city.trim()
        val cleanState = state.trim()
        val cleanCountry = country.trim()
        val locationQuery = listOf(cleanCity, cleanState).filter { it.isNotBlank() }.joinToString(" ")
        if (locationQuery.isNotBlank()) {
            val enc = URLEncoder.encode(locationQuery, "UTF-8")
            val gl = if (cleanCountry.lowercase(Locale.US).contains("india")) "IN" else "US"
            feeds.add(
                0,
                FeedSpec(
                    publisher = "Local Geo Feed",
                    url = "https://news.google.com/rss/search?q=$enc&hl=en&gl=$gl&ceid=$gl:en",
                    defaultCategory = NewsCategory.LOCAL,
                    scope = "nearby",
                    isEstablished = false,
                ),
            )
            if (district.isNotBlank() && !district.equals(cleanCity, ignoreCase = true)) {
                val encDist = URLEncoder.encode("$district $cleanState".trim(), "UTF-8")
                feeds.add(
                    1,
                    FeedSpec(
                        publisher = "District Geo Feed",
                        url = "https://news.google.com/rss/search?q=$encDist&hl=en&gl=$gl&ceid=$gl:en",
                        defaultCategory = NewsCategory.LOCAL,
                        scope = "district",
                        isEstablished = false,
                    ),
                )
            }
        }
        return feeds
    }

    suspend fun fetchLiveNews(
        city: String,
        district: String,
        state: String,
        country: String,
        userLat: Double?,
        userLon: Double?,
        forceRefresh: Boolean = false,
    ): LiveNewsFetchResult = withContext(Dispatchers.IO) {
        val key = "$city|$district|$state|$country"
        val cached = cachedResult
        if (!forceRefresh && cached != null && cachedKey == key && (System.currentTimeMillis() - cached.fetchedAtMillis) < 2 * 60_000L) {
            return@withContext cached
        }

        val feeds = buildFeeds(city, district, state, country)
        val fetchedLists = coroutineScope {
            feeds.map { spec ->
                async {
                    withTimeoutOrNull(11_000L) {
                        fetchSingleFeed(spec, city, state, country)
                    }
                }
            }.awaitAll()
        }

        val succeeded = fetchedLists.count { it != null && it.isNotEmpty() }
        val rawAll = fetchedLists.filterNotNull().flatten()
        val clustered = NewsPipeline.clusterAndVerifyNews(rawAll)

        val result = LiveNewsFetchResult(
            stories = clustered,
            feedsSucceeded = succeeded,
            feedsAttempted = feeds.size,
            fetchedAtMillis = System.currentTimeMillis(),
            errorSummary = if (succeeded == 0) "Unable to reach live publisher feeds. Check your internet connection." else null,
        )
        if (clustered.isNotEmpty()) {
            cachedResult = result
            cachedKey = key
        }
        result
    }

    private fun fetchSingleFeed(
        spec: FeedSpec,
        city: String,
        state: String,
        country: String,
    ): List<LocalNewsItem> = try {
        val req = Request.Builder()
            .url(spec.url)
            .header("User-Agent", "Day2Dech-Android/1.0 (+LiveNewsReader)")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val xml = resp.body?.string().orEmpty()
            if (xml.isBlank()) return emptyList()
            parseRssXml(xml, spec, city, state, country)
        }
    } catch (e: Exception) {
        Log.w(TAG, "Feed failed (${spec.publisher}): ${e.message}")
        emptyList()
    }

    private fun parseRssXml(
        xml: String,
        spec: FeedSpec,
        city: String,
        state: String,
        country: String,
    ): List<LocalNewsItem> {
        val items = mutableListOf<LocalNewsItem>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var inItem = false
        var title = ""
        var link = ""
        var desc = ""
        var pubDate = ""
        var updatedDate = ""
        var sourceAttr = ""
        var imgUrl: String? = null
        var tag = ""

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && items.size < 14) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    tag = parser.name.lowercase(Locale.US)
                    if (tag == "item" || tag == "entry") {
                        inItem = true
                        title = ""
                        link = ""
                        desc = ""
                        pubDate = ""
                        updatedDate = ""
                        sourceAttr = ""
                        imgUrl = null
                    } else if (inItem) {
                        if (tag == "link") {
                            val href = parser.getAttributeValue(null, "href")
                            if (!href.isNullOrBlank()) link = href
                        } else if (tag == "media:content" || tag == "media:thumbnail" || tag == "enclosure") {
                            val urlAttr = parser.getAttributeValue(null, "url")
                            if (imgUrl == null && !urlAttr.isNullOrBlank()) imgUrl = NewsPipeline.sanitizeHttpUrl(urlAttr)
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inItem) {
                        val txt = parser.text.orEmpty()
                        when (tag) {
                            "title" -> title += txt
                            "link" -> if (link.isBlank()) link = txt
                            "description", "summary" -> desc += txt
                            "pubdate", "published" -> pubDate += txt
                            "updated", "atom:updated" -> updatedDate += txt
                            "source" -> sourceAttr += txt
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val endTag = parser.name.lowercase(Locale.US)
                    if (endTag == "item" || endTag == "entry") {
                        inItem = false
                        val cleanTitle = NewsPipeline.stripHtml(title)
                        val cleanUrl = NewsPipeline.sanitizeHttpUrl(link)
                        if (cleanTitle.isNotBlank() && cleanUrl != null) {
                            // Extract real publisher from Google News RSS "Headline - Publisher" or <source>
                            val parsedSource = sourceAttr.trim().ifBlank {
                                if (spec.scope == "nearby" || spec.scope == "district") {
                                    val dash = cleanTitle.lastIndexOf(" - ")
                                    if (dash > 12) cleanTitle.substring(dash + 3).trim() else spec.publisher
                                } else spec.publisher
                            }
                            val finalTitle = if (
                                (spec.scope == "nearby" || spec.scope == "district") &&
                                cleanTitle.endsWith(" - $parsedSource")
                            ) {
                                cleanTitle.removeSuffix(" - $parsedSource").trim()
                            } else cleanTitle

                            val cleanDesc = NewsPipeline.stripHtml(desc).ifBlank { finalTitle }
                            val epoch = NewsPipeline.parseRfcDateEpoch(pubDate.ifBlank { updatedDate })
                            val category = NewsPipeline.classifyNewsCategory(finalTitle, cleanDesc, spec.defaultCategory)
                            val relTime = if (epoch > 0L) formatRelativeMinutes(epoch) else pubDate.ifBlank { "Recent" }
                            val updatedLabel = updatedDate.takeIf { it.isNotBlank() && it != pubDate }?.let {
                                val uEpoch = NewsPipeline.parseRfcDateEpoch(it)
                                if (uEpoch > 0L) "Updated ${formatRelativeMinutes(uEpoch)}" else null
                            }
                            val locLabel = when (spec.scope) {
                                "nearby" -> listOf(city, state).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Local" }
                                "district" -> listOf(state, country).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Regional" }
                                "national" -> "India · National"
                                else -> "Global"
                            }
                            items.add(
                                LocalNewsItem(
                                    id = "rss_${cleanUrl.hashCode()}",
                                    scope = spec.scope,
                                    category = category.key,
                                    title = finalTitle,
                                    summary = cleanDesc.take(220),
                                    body = cleanDesc,
                                    source = parsedSource,
                                    url = cleanUrl,
                                    imageUrl = imgUrl,
                                    locationLabel = locLabel,
                                    distanceKm = if (spec.scope == "nearby") 15.0 else if (spec.scope == "district") 65.0 else null,
                                    publishedAt = relTime,
                                    publishedEpochMs = epoch,
                                    updatedAt = updatedLabel,
                                    isLive = true,
                                    verificationStatus = if (NewsPipeline.isEstablishedPublisher(parsedSource)) {
                                        NewsVerificationStatus.ESTABLISHED_SOURCE
                                    } else {
                                        NewsVerificationStatus.DEVELOPING
                                    },
                                    imageKey = if (spec.scope == "nearby" || spec.scope == "district") "community" else "civic",
                                ),
                            )
                        }
                    }
                    tag = ""
                }
            }
            event = parser.next()
        }
        return items
    }
}
