package fr.positiveactu.app.data.local

import android.content.Context
import fr.positiveactu.app.data.datasource.NewsDataSource
import fr.positiveactu.app.data.model.NewsArticle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/**
 * Articles mis en favori, du plus récemment ajouté au plus ancien.
 *
 * L'article complet est enregistré (et pas seulement son identifiant) : un favori doit
 * rester lisible après avoir quitté le fil ou dépassé la purge de 7 jours du cache.
 */
class FavoritesStore(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private val sourcesById = NewsDataSource.SOURCES.associateBy { it.id }

    private val _favorites = MutableStateFlow(load())
    val favorites: StateFlow<List<NewsArticle>> = _favorites.asStateFlow()

    fun isFavorite(articleId: String): Boolean = _favorites.value.any { it.id == articleId }

    /** Ajoute l'article s'il n'est pas en favori, le retire sinon. */
    fun toggle(article: NewsArticle) {
        val current = _favorites.value
        val updated = if (current.any { it.id == article.id }) {
            current.filterNot { it.id == article.id }
        } else {
            listOf(article) + current
        }
        _favorites.value = updated
        save(updated)
    }

    private fun load(): List<NewsArticle> {
        val raw = preferences.getString(KEY_ARTICLES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { ArticleJson.fromJson(it, sourcesById) }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun save(articles: List<NewsArticle>) {
        val array = JSONArray()
        articles.forEach { array.put(ArticleJson.toJson(it)) }
        preferences.edit().putString(KEY_ARTICLES, array.toString()).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "positiveactu_favorites"
        const val KEY_ARTICLES = "articles"
    }
}
