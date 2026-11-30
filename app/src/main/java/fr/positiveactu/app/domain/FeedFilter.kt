package fr.positiveactu.app.domain

import fr.positiveactu.app.data.model.NewsArticle
import fr.positiveactu.app.data.model.NewsSource

/** Filtre appliqué au fil (un seul actif à la fois). */
sealed interface FeedFilter {
    data object All : FeedFilter
    data object Favorites : FeedFilter
    data class Category(val label: String) : FeedFilter
    data class Source(val sourceId: String) : FeedFilter
}

/** Choix proposés dans la barre de filtres, tirés des articles réellement présents. */
data class FilterOptions(
    /** Catégories du fil, de la plus fréquente à la plus rare. */
    val categories: List<String>,
    /** Sources présentes dans le fil, dans l'ordre de [NewsDataSource][fr.positiveactu.app.data.datasource.NewsDataSource]. */
    val sources: List<NewsSource>
)

object FeedFilters {

    /**
     * Articles à afficher pour [filter]. [articles] est le fil déjà trié ; les favoris
     * gardent leur propre ordre (dernier ajouté en premier).
     */
    fun apply(
        filter: FeedFilter,
        articles: List<NewsArticle>,
        favorites: List<NewsArticle>
    ): List<NewsArticle> = when (filter) {
        FeedFilter.All -> articles
        FeedFilter.Favorites -> favorites
        is FeedFilter.Category -> articles.filter { it.category == filter.label }
        is FeedFilter.Source -> articles.filter { it.source.id == filter.sourceId }
    }

    fun options(articles: List<NewsArticle>, allSources: List<NewsSource>): FilterOptions {
        val categories = articles
            .groupingBy { it.category }
            .eachCount()
            .entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key }
        val presentSourceIds = articles.mapTo(HashSet()) { it.source.id }
        return FilterOptions(
            categories = categories,
            sources = allSources.filter { it.id in presentSourceIds }
        )
    }

    /**
     * Un filtre de catégorie ou de source qui ne correspond plus à rien (après un
     * rafraîchissement) retombe sur « Tout ». Les favoris restent sélectionnables même vides.
     */
    fun sanitize(filter: FeedFilter, options: FilterOptions): FeedFilter = when (filter) {
        is FeedFilter.Category -> if (filter.label in options.categories) filter else FeedFilter.All
        is FeedFilter.Source -> if (options.sources.any { it.id == filter.sourceId }) filter else FeedFilter.All
        else -> filter
    }
}
