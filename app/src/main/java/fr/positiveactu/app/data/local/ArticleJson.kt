package fr.positiveactu.app.data.local

import fr.positiveactu.app.data.model.NewsArticle
import fr.positiveactu.app.data.model.NewsSource
import org.json.JSONObject

/**
 * Format JSON d'un article, partagé par le cache du fil et les favoris.
 */
internal object ArticleJson {

    /** Le contenu complet n'est jamais affiché au-delà de 800 caractères (droit de citation). */
    private const val MAX_STORED_CONTENT_CHARS = 1_500

    private const val KEY_ID = "id"
    private const val KEY_TITLE = "title"
    private const val KEY_SUMMARY = "summary"
    private const val KEY_CONTENT = "content"
    private const val KEY_IMAGE_URL = "imageUrl"
    private const val KEY_SOURCE_ID = "sourceId"
    private const val KEY_SOURCE_URL = "sourceUrl"
    private const val KEY_AUTHOR = "author"
    private const val KEY_PUBLISHED_AT = "publishedAt"
    private const val KEY_LOCATION_NAME = "locationName"
    private const val KEY_LATITUDE = "latitude"
    private const val KEY_LONGITUDE = "longitude"
    private const val KEY_CATEGORY = "category"
    private const val KEY_READING_TIME = "readingTimeMinutes"
    private const val KEY_IS_TRANSLATED = "isTranslated"
    private const val KEY_ORIGINAL_LANGUAGE = "originalLanguage"
    private const val KEY_ORIGINAL_TITLE = "originalTitle"
    private const val KEY_ORIGINAL_CONTENT = "originalContent"

    fun toJson(article: NewsArticle): JSONObject = JSONObject().apply {
        put(KEY_ID, article.id)
        put(KEY_TITLE, article.title)
        put(KEY_SUMMARY, article.summary)
        put(KEY_CONTENT, storedContent(article))
        put(KEY_IMAGE_URL, article.imageUrl)
        put(KEY_SOURCE_ID, article.source.id)
        put(KEY_SOURCE_URL, article.sourceUrl)
        put(KEY_AUTHOR, article.author ?: JSONObject.NULL)
        put(KEY_PUBLISHED_AT, article.publishedAt)
        put(KEY_LOCATION_NAME, article.locationName ?: JSONObject.NULL)
        put(KEY_LATITUDE, article.latitude ?: JSONObject.NULL)
        put(KEY_LONGITUDE, article.longitude ?: JSONObject.NULL)
        put(KEY_CATEGORY, article.category)
        put(KEY_READING_TIME, article.readingTimeMinutes ?: JSONObject.NULL)
        put(KEY_IS_TRANSLATED, article.isTranslated)
        put(KEY_ORIGINAL_LANGUAGE, article.originalLanguage)
        put(KEY_ORIGINAL_TITLE, article.originalTitle ?: JSONObject.NULL)
        put(KEY_ORIGINAL_CONTENT, storedOriginalContent(article) ?: JSONObject.NULL)
    }

    /** Retourne null si la source n'existe plus ou si l'entrée est incomplète. */
    fun fromJson(json: JSONObject, sourcesById: Map<String, NewsSource>): NewsArticle? {
        val source = sourcesById[json.optString(KEY_SOURCE_ID)] ?: return null
        val id = json.optString(KEY_ID)
        val title = json.optString(KEY_TITLE)
        val sourceUrl = json.optString(KEY_SOURCE_URL)
        if (id.isBlank() || title.isBlank() || sourceUrl.isBlank()) return null

        return NewsArticle(
            id = id,
            title = title,
            summary = json.optString(KEY_SUMMARY),
            content = json.optString(KEY_CONTENT),
            imageUrl = json.optString(KEY_IMAGE_URL),
            source = source,
            sourceUrl = sourceUrl,
            author = json.optNullableString(KEY_AUTHOR),
            publishedAt = json.optLong(KEY_PUBLISHED_AT),
            locationName = json.optNullableString(KEY_LOCATION_NAME),
            latitude = json.optNullableDouble(KEY_LATITUDE),
            longitude = json.optNullableDouble(KEY_LONGITUDE),
            category = json.optString(KEY_CATEGORY, "Général"),
            readingTimeMinutes = json.optNullableInt(KEY_READING_TIME),
            isTranslated = json.optBoolean(KEY_IS_TRANSLATED, false),
            originalLanguage = json.optString(KEY_ORIGINAL_LANGUAGE, "fr"),
            originalTitle = json.optNullableString(KEY_ORIGINAL_TITLE),
            originalContent = json.optNullableString(KEY_ORIGINAL_CONTENT)
        )
    }

    private fun storedContent(article: NewsArticle): String =
        if (article.source.requiresPartnerAuthorization) {
            article.content
        } else {
            article.content.take(MAX_STORED_CONTENT_CHARS)
        }

    private fun storedOriginalContent(article: NewsArticle): String? =
        if (article.source.requiresPartnerAuthorization) {
            article.originalContent
        } else {
            article.originalContent?.take(MAX_STORED_CONTENT_CHARS)
        }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() }
    }

    private fun JSONObject.optNullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return optDouble(key)
    }

    private fun JSONObject.optNullableInt(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        return optInt(key)
    }
}
