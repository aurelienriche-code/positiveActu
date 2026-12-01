package fr.positiveactu.app.domain

import fr.positiveactu.app.data.model.NewsArticle
import fr.positiveactu.app.data.model.NewsSource
import org.junit.Assert.assertEquals
import org.junit.Test

class FeedFiltersTest {

    private fun source(id: String) = NewsSource(
        id = id,
        name = id.uppercase(),
        baseUrl = "https://$id.example",
        description = "",
        legalCitationNotice = ""
    )

    private val positivr = source("positivr")
    private val optimisme = source("loptimisme")
    private val mediaPositif = source("lemediapositif")
    private val allSources = listOf(positivr, optimisme, mediaPositif)

    private fun article(id: String, category: String, src: NewsSource) = NewsArticle(
        id = id,
        title = id,
        summary = "",
        content = "",
        imageUrl = "",
        source = src,
        sourceUrl = "https://example.com/$id",
        publishedAt = 0L,
        category = category
    )

    private val feed = listOf(
        article("a", "Santé", positivr),
        article("b", "Écologie", optimisme),
        article("c", "Santé", optimisme),
        article("d", "Énergie", positivr)
    )
    private val favorites = listOf(article("z", "Océans", mediaPositif), article("b", "Écologie", optimisme))

    @Test
    fun apply_all_returnsFeedUnchanged() {
        assertEquals(feed, FeedFilters.apply(FeedFilter.All, feed, favorites))
    }

    @Test
    fun apply_favorites_returnsFavoritesInSavedOrder() {
        val result = FeedFilters.apply(FeedFilter.Favorites, feed, favorites)
        assertEquals(listOf("z", "b"), result.map { it.id })
    }

    @Test
    fun apply_categoryAndSource_keepFeedOrder() {
        assertEquals(listOf("a", "c"), FeedFilters.apply(FeedFilter.Category("Santé"), feed, favorites).map { it.id })
        assertEquals(listOf("b", "c"), FeedFilters.apply(FeedFilter.Source("loptimisme"), feed, favorites).map { it.id })
    }

    @Test
    fun options_sortsCategoriesByFrequency_andKeepsSourceOrder() {
        val options = FeedFilters.options(feed, allSources)
        assertEquals("Santé", options.categories.first())
        assertEquals(3, options.categories.size)
        // Le Média Positif n'a aucun article dans le fil : pas de puce pour cette source.
        assertEquals(listOf("positivr", "loptimisme"), options.sources.map { it.id })
    }

    @Test
    fun sanitize_fallsBackToAllWhenFilterNoLongerMatches() {
        val options = FeedFilters.options(feed, allSources)
        assertEquals(FeedFilter.All, FeedFilters.sanitize(FeedFilter.Category("Océans"), options))
        assertEquals(FeedFilter.All, FeedFilters.sanitize(FeedFilter.Source("lemediapositif"), options))
        assertEquals(FeedFilter.Category("Santé"), FeedFilters.sanitize(FeedFilter.Category("Santé"), options))
        assertEquals(FeedFilter.Favorites, FeedFilters.sanitize(FeedFilter.Favorites, options))
    }
}
