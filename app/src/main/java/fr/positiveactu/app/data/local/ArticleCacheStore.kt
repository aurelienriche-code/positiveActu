package fr.positiveactu.app.data.local

import android.content.Context
import fr.positiveactu.app.data.datasource.NewsDataSource
import fr.positiveactu.app.data.model.NewsArticle
import fr.positiveactu.app.domain.ArticleCachePolicy
import org.json.JSONArray

/**
 * Cache persistant du dernier fil d'actualités (SharedPreferences + JSON).
 *
 * Permet d'afficher des articles dès le démarrage, avant même la fin du
 * rafraîchissement réseau, et de rester utilisable hors ligne.
 */
class ArticleCacheStore(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private val sourcesById = NewsDataSource.SOURCES.associateBy { it.id }

    init {
        if (preferences.contains(LEGACY_KEY_ARTICLES)) {
            preferences.edit().remove(LEGACY_KEY_ARTICLES).apply()
        }
    }

    fun loadArticles(): List<NewsArticle> {
        val raw = preferences.getString(KEY_ARTICLES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val json = array.optJSONObject(index) ?: continue
                    val article = ArticleJson.fromJson(json, sourcesById) ?: continue
                    if (!article.source.isEnabled) continue
                    // Purge des actualités trop anciennes (cache de plus de 7 jours).
                    if (ArticleCachePolicy.isExpired(article.publishedAt)) continue
                    add(article)
                }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveArticles(articles: List<NewsArticle>) {
        if (articles.isEmpty()) return
        // On n'écrit jamais d'actualité périmée : le cache ne contient que les 7 derniers jours.
        val freshArticles = articles.filterNot { ArticleCachePolicy.isExpired(it.publishedAt) }
        if (freshArticles.isEmpty()) {
            preferences.edit().remove(KEY_ARTICLES).apply()
            return
        }
        try {
            val array = JSONArray()
            freshArticles.forEach { array.put(ArticleJson.toJson(it)) }
            preferences.edit().putString(KEY_ARTICLES, array.toString()).apply()
        } catch (e: Exception) {
            // Cache non critique : on ignore silencieusement.
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "positiveactu_article_cache"
        /**
         * Clé versionnée : la v1 contenait des lieux et des scores d'importance fictifs.
         * Changer de clé les abandonne sans migration.
         */
        const val KEY_ARTICLES = "articles_v2"
        const val LEGACY_KEY_ARTICLES = "articles"
    }
}
