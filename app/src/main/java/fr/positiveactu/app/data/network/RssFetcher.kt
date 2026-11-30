package fr.positiveactu.app.data.network

import android.util.Xml
import fr.positiveactu.app.data.model.NewsArticle
import fr.positiveactu.app.data.model.NewsSource
import fr.positiveactu.app.domain.ContentPolicy
import fr.positiveactu.app.domain.LocationDetector
import fr.positiveactu.app.domain.ReadingTime
import fr.positiveactu.app.domain.Topic
import fr.positiveactu.app.domain.TranslationGlossary
import fr.positiveactu.app.domain.TopicClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.TimeZone
import java.util.regex.Pattern

/**
 * Télécharge et analyse les flux RSS des sources. Les adresses des flux, la langue et
 * les valeurs par défaut viennent de [NewsSource].
 */
class RssFetcher(private val client: OkHttpClient) {

    /** Recherche d'image : délais courts, l'affichage du fil n'attend pas ces requêtes. */
    private val ogImageClient = client.newBuilder()
        .connectTimeout(OG_IMAGE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .readTimeout(OG_IMAGE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .callTimeout(2 * OG_IMAGE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .build()

    private companion object {
        private val PUB_DATE_FORMATS = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )

        private val IMG_ATTRIBUTES_PATTERN = Pattern.compile("(?:src|data-src|data-orig-file|data-lazy-src)=[\"']([^\"']+\\.(?:jpg|jpeg|png|webp)(?:\\?[^\t\r\n\"']*)?)[\"']", Pattern.CASE_INSENSITIVE)
        private val SRCSET_PATTERN = Pattern.compile("srcset=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE)
        private val DIRECT_IMG_URL_PATTERN = Pattern.compile("https?://[^\n\"'<>\\s]+\\.(?:jpg|jpeg|png|webp)(?:\\?[^\n\"'<>\\s]*)?", Pattern.CASE_INSENSITIVE)

        /** Nombre maximum de pages interrogées pour trouver une image, par flux. */
        private const val MAX_OG_IMAGE_LOOKUPS = 12

        private const val OG_IMAGE_TIMEOUT_MS = 3000L
        private const val OG_IMAGE_CONCURRENCY = 4

        /** Illustration quand ni l'article, ni son thème, ni sa source n'en fournissent. */
        private const val GENERIC_FALLBACK_IMAGE =
            "https://images.unsplash.com/photo-1498837167922-ddd27525d352?w=800&auto=format&fit=crop&q=80"
    }

    /** Résultat du parsing d'un flux : les articles + ceux dont l'image reste à résoudre. */
    private data class ParsedFeed(
        val articles: List<NewsArticle>,
        val missingImageIds: Set<String>
    )

    /**
     * Émet chaque flux dès qu'il est prêt, puis une seconde fois avec les images
     * résolues. L'UI peut ainsi afficher les premières actualités en 1-2 s.
     */
    fun fetchRealArticlesStreaming(sources: List<NewsSource>): Flow<List<NewsArticle>> = channelFlow {
        val feeds = sources.mapNotNull { source -> source.feedUrl?.let { source to it } }

        feeds.forEach { (source, feedUrl) ->
            launch {
                try {
                    val parsed = fetchFeed(feedUrl, source)
                    if (parsed.articles.isNotEmpty()) {
                        send(parsed.articles)
                        if (parsed.missingImageIds.isNotEmpty()) {
                            send(enrichImages(parsed.articles, parsed.missingImageIds))
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun fetchFeed(feedUrl: String, source: NewsSource): ParsedFeed {
        val request = Request.Builder()
            .url(feedUrl)
            .header("Accept", "application/rss+xml, application/atom+xml, application/xml;q=0.9, */*;q=0.8")
            .build()
        // Le cache HTTP renvoie un 304 léger si le flux n'a pas changé.
        val xmlString = withContext(Dispatchers.IO) {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string() else null
            }
        } ?: return ParsedFeed(emptyList(), emptySet())
        return parseRss(xmlString, source)
    }

    /**
     * Résout les images manquantes en parallèle borné, sans bloquer l'affichage initial.
     */
    private suspend fun enrichImages(
        articles: List<NewsArticle>,
        missingImageIds: Set<String>
    ): List<NewsArticle> = coroutineScope {
        val semaphore = Semaphore(OG_IMAGE_CONCURRENCY)
        val targets = articles.filter { it.id in missingImageIds }.take(MAX_OG_IMAGE_LOOKUPS)

        val resolved = targets.map { article ->
            async {
                semaphore.withPermit {
                    val url = fetchOgImage(article.sourceUrl)
                    if (url != null) article.id to url else null
                }
            }
        }.awaitAll().filterNotNull().toMap()

        if (resolved.isEmpty()) {
            articles
        } else {
            articles.map { article ->
                resolved[article.id]?.let { article.copy(imageUrl = it) } ?: article
            }
        }
    }

    private suspend fun parseRss(xml: String, source: NewsSource): ParsedFeed {
        val articles = mutableListOf<NewsArticle>()
        val missingImageIds = mutableSetOf<String>()
        try {
            val factory = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                setInput(StringReader(xml))
            }

            var eventType = factory.eventType
            var title: String? = null
            var link: String? = null
            var description: String? = null
            var contentEncoded: String? = null
            var imageUrl: String? = null
            var pubDate: String? = null
            var inItem = false

            parseLoop@ while (eventType != XmlPullParser.END_DOCUMENT) {
                val name = factory.name ?: ""
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        if (name.equals("item", ignoreCase = true)) {
                            inItem = true
                            title = null
                            link = null
                            description = null
                            contentEncoded = null
                            imageUrl = null
                            pubDate = null
                        } else if (inItem) {
                            if (name.equals("title", ignoreCase = true)) {
                                title = factory.nextText()?.trim()
                            } else if (name.equals("link", ignoreCase = true)) {
                                link = factory.nextText()?.trim()
                            } else if (name.equals("pubDate", ignoreCase = true) || name.equals("published", ignoreCase = true) || name.equals("updated", ignoreCase = true)) {
                                pubDate = factory.nextText()?.trim()
                            } else if (name.equals("description", ignoreCase = true) || name.equals("summary", ignoreCase = true)) {
                                val rawDesc = factory.nextText()
                                if (!rawDesc.isNullOrBlank()) {
                                    description = rawDesc
                                    if (imageUrl == null) {
                                        imageUrl = extractImageFromHtml(rawDesc)
                                    }
                                }
                            } else if (name.equals("content:encoded", ignoreCase = true) || name.equals("encoded", ignoreCase = true)) {
                                // Attention : ne pas utiliser contains("content") ici, sinon <media:content>
                                // (balise auto-fermante) écrase le contenu complet par une chaîne vide.
                                val rawContent = factory.nextText()
                                if (!rawContent.isNullOrBlank()) {
                                    contentEncoded = rawContent
                                    if (imageUrl == null) {
                                        imageUrl = extractImageFromHtml(rawContent)
                                    }
                                }
                            } else if (name.equals("media:content", ignoreCase = true) || name.equals("media:thumbnail", ignoreCase = true) || name.equals("thumbnail", ignoreCase = true) || name.equals("enclosure", ignoreCase = true)) {
                                val attrImage = readImageAttribute(factory)
                                if (attrImage != null && imageUrl == null) {
                                    imageUrl = attrImage
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (name.equals("item", ignoreCase = true)) {
                            inItem = false
                            if (!title.isNullOrBlank() && !link.isNullOrBlank()) {
                                // Extract image from HTML before cleanHtml strips tags
                                if (imageUrl == null) {
                                    imageUrl = extractImageFromHtml(description ?: "") ?: extractImageFromHtml(contentEncoded ?: "")
                                }

                                var cleanTitle = cleanHtml(title)
                                val feedSummary = description?.takeIf { it.isNotBlank() }
                                val feedContent = contentEncoded?.takeIf { it.isNotBlank() }
                                var cleanDesc = cleanHtml(feedSummary ?: feedContent ?: cleanTitle)
                                var cleanFullContent = cleanHtml(feedContent ?: feedSummary ?: cleanTitle)
                                if (cleanFullContent.isBlank()) {
                                    cleanFullContent = cleanDesc
                                }
                                // Le texte intégral reste stocké ; la limitation au droit de citation
                                // est appliquée à l'affichage (ContentPolicy).
                                cleanDesc = ContentPolicy.limitToExcerpt(cleanDesc, ContentPolicy.MAX_SUMMARY_CHARS)
                                // Calculé sur le texte d'origine, avant traduction et avant la
                                // troncature du cache, pour rester stable d'un lancement à l'autre.
                                val readingTimeMinutes = ReadingTime.estimateMinutes(cleanFullContent)
                                val needsTranslation = source.needsTranslation

                                var originalTitle: String? = null
                                var originalContent: String? = null
                                if (needsTranslation) {
                                    originalTitle = TranslationGlossary.prepareEnglish(cleanTitle)
                                    originalContent = cleanFullContent
                                    // Le glossaire a besoin de l'article entier pour lever les ambiguïtés.
                                    val englishContext = "$originalTitle\n$cleanFullContent"
                                    cleanTitle = TranslationGlossary.correct(
                                        TranslationManager.translateText(originalTitle), englishContext
                                    )
                                    cleanDesc = TranslationGlossary.correct(
                                        TranslationManager.translateParagraphs(cleanDesc), englishContext
                                    )
                                    cleanFullContent = TranslationGlossary.correct(
                                        TranslationManager.translateParagraphs(cleanFullContent), englishContext
                                    )
                                }

                                val realImage = imageUrl?.takeIf {
                                    it.isNotBlank() &&
                                        !it.contains("logo") && !it.contains("avatar") &&
                                        !it.contains("pixel") && !it.contains("icon")
                                }
                                val articleId = "real-${source.id}-${link.hashCode()}"
                                val topic = TopicClassifier.classify(cleanTitle)
                                    ?: TopicClassifier.classify(cleanDesc)
                                val place = LocationDetector.detect(cleanTitle, cleanDesc)
                                val finalImage = realImage ?: fallbackImage(topic, source)
                                if (realImage == null) {
                                    missingImageIds.add(articleId)
                                }

                                articles.add(
                                    NewsArticle(
                                        id = articleId,
                                        title = cleanTitle,
                                        summary = cleanDesc,
                                        content = cleanFullContent,
                                        imageUrl = finalImage,
                                        source = source,
                                        sourceUrl = link,
                                        author = source.name,
                                        publishedAt = parsePublishedAt(pubDate)
                                            ?: (System.currentTimeMillis() - (articles.size * 3600_000L)),
                                        locationName = place?.name,
                                        latitude = place?.latitude,
                                        longitude = place?.longitude,
                                        category = topic?.label ?: source.fallbackCategory,
                                        readingTimeMinutes = readingTimeMinutes,
                                        isTranslated = needsTranslation,
                                        originalLanguage = source.defaultLanguage,
                                        originalTitle = originalTitle,
                                        originalContent = originalContent
                                    )
                                )
                                val maxArticles = source.maxArticlesPerFetch
                                if (maxArticles != null && articles.size >= maxArticles) {
                                    break@parseLoop
                                }
                            }
                        }
                    }
                }
                eventType = factory.next()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return ParsedFeed(articles, missingImageIds)
    }

    private fun extractImageFromHtml(html: String): String? {
        if (html.isBlank()) return null

        // 1. Look for wp-content/uploads or wp.com URL directly in HTML
        val wpUploadMatch = Regex("""(https?://[^\s"'<>]*(?:/wp-content/uploads/|wp\.com/)[^\s"'<>]+\.(?:jpg|jpeg|png|webp)(?:\?[^\s"'<>]*)?)""", RegexOption.IGNORE_CASE).find(html)
        if (wpUploadMatch != null) {
            return cleanImageUrl(wpUploadMatch.groupValues[1])
        }

        // 2. Check img tags with src
        val imgMatch = Regex("""<img[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
        if (imgMatch != null) {
            val src = imgMatch.groupValues[1]
            if (isImageLink(src) && !src.contains("logo") && !src.contains("avatar") && !src.contains("pixel") && !src.contains("icon")) {
                return cleanImageUrl(src)
            }
        }

        // 3. Check src, data-src, data-orig-file, data-lazy-src
        val attrMatcher = IMG_ATTRIBUTES_PATTERN.matcher(html)
        if (attrMatcher.find()) {
            val src = attrMatcher.group(1)
            if (!src.isNullOrBlank() && isImageLink(src)) return cleanImageUrl(src)
        }

        // 4. Check srcset
        val srcsetMatcher = SRCSET_PATTERN.matcher(html)
        if (srcsetMatcher.find()) {
            val srcset = srcsetMatcher.group(1)
            val firstUrl = srcset?.split(",")?.firstOrNull()?.trim()?.split(" ")?.firstOrNull()
            if (!firstUrl.isNullOrBlank() && isImageLink(firstUrl)) return cleanImageUrl(firstUrl)
        }

        // 5. Fallback direct image regex
        val directMatcher = DIRECT_IMG_URL_PATTERN.matcher(html)
        if (directMatcher.find()) {
            val src = directMatcher.group()
            if (!src.isNullOrBlank() && !src.contains("logo") && !src.contains("icon") && !src.contains("avatar")) {
                return cleanImageUrl(src)
            }
        }
        return null
    }

    /** Cherche l'image de partage (og:image) dans la page ; la page reste en cache pour le détail. */
    private fun fetchOgImage(articleUrl: String): String? {
        val html = fetchArticleHtml(ogImageClient, articleUrl) ?: return null
        val ogMatch = Regex("""<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
            ?: Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:image["']""", RegexOption.IGNORE_CASE).find(html)
            ?: Regex("""(https?://[^\s"'<>]*/wp-content/uploads/[^\s"'<>]+\.(?:jpg|jpeg|png|webp))""", RegexOption.IGNORE_CASE).find(html)
        return ogMatch?.let { cleanImageUrl(it.groupValues[1]) }
    }

    private fun cleanImageUrl(url: String): String {
        return url.replace("&amp;", "&")
    }

    private fun isImageLink(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains(".jpg") || lower.contains(".jpeg") || lower.contains(".png") || lower.contains(".webp") || lower.contains("wp-content/uploads") || lower.contains("images") || lower.contains("uploads") || lower.contains("wp.com")
    }

    private fun readImageAttribute(parser: XmlPullParser): String? {
        for (i in 0 until parser.attributeCount) {
            val attrName = parser.getAttributeName(i)?.lowercase() ?: continue
            if (attrName != "url" && attrName != "href") continue
            val attrValue = parser.getAttributeValue(i) ?: continue
            if (attrValue.isBlank()) continue
            if (isImageLink(attrValue) && !isPlaceholderImage(attrValue)) {
                return cleanImageUrl(attrValue)
            }
        }
        return null
    }

    private fun isPlaceholderImage(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("logo") || lower.contains("avatar") || lower.contains("pixel") ||
            lower.contains("icon") || lower.contains("gravatar") || lower.contains("emoji")
    }

    private fun parsePublishedAt(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        for (pattern in PUB_DATE_FORMATS) {
            try {
                val format = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = format.parse(raw.trim())
                if (parsed != null) return parsed.time
            } catch (e: Exception) {
                // Format suivant
            }
        }
        return null
    }

    private fun cleanHtml(html: String): String = HtmlTextExtractor.cleanHtml(html)

    /** Illustration générique quand l'article n'a pas d'image (en attendant og:image). */
    private fun fallbackImage(topic: Topic?, source: NewsSource): String {
        val photoId = when (topic) {
            Topic.ECOLOGIE -> "1542601906990-b4d3fb778b09"
            Topic.SANTE -> "1576091160399-112ba8d25d1d"
            Topic.OCEANS -> "1507525428034-b723cf961d3e"
            Topic.ALIMENTATION -> "1498837167922-ddd27525d352"
            Topic.MOBILITE -> "1544620347-c4fd4a3d5957"
            Topic.ENERGIE -> "1509391365360-2e959784a276"
            Topic.EDUCATION -> "1516849841032-87cbac4d88f7"
            null -> return source.fallbackImageUrl ?: GENERIC_FALLBACK_IMAGE
        }
        return "https://images.unsplash.com/photo-$photoId?w=800&auto=format&fit=crop&q=80"
    }
}
