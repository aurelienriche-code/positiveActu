package fr.positiveactu.app.domain.usecase

import fr.positiveactu.app.data.model.NewsArticle
import fr.positiveactu.app.data.model.NewsSource
import fr.positiveactu.app.data.repository.UserLocation
import org.junit.Assert.assertEquals
import org.junit.Test

class GetPrioritizedNewsUseCaseTest {

    private val useCase = GetPrioritizedNewsUseCase()
    private val now = 1_800_000_000_000L
    private val paris = UserLocation(latitude = 48.8566, longitude = 2.3522, cityName = "Paris")

    private val sampleSource = NewsSource(
        id = "test_source",
        name = "Test Source",
        baseUrl = "https://example.com",
        description = "Description",
        legalCitationNotice = "Notice"
    )

    private fun article(id: String, hoursAgo: Long, lat: Double? = null, lon: Double? = null) = NewsArticle(
        id = id,
        title = id,
        summary = "Summary",
        content = "Content",
        imageUrl = "url",
        source = sampleSource,
        sourceUrl = "url",
        publishedAt = now - hoursAgo * 3600_000L,
        latitude = lat,
        longitude = lon
    )

    @Test
    fun invoke_prioritizesRecentAndCloseArticleFirst() {
        val oldFar = article("old_far", hoursAgo = 100, lat = 43.2965, lon = 5.3698) // Marseille
        val recentClose = article("recent_close", hoursAgo = 1, lat = 48.8566, lon = 2.3522) // Paris

        val result = useCase(listOf(oldFar, recentClose), paris, now)

        assertEquals("recent_close", result.first().id)
    }

    @Test
    fun invoke_withoutLocations_sortsByRecencyOnly() {
        val articles = listOf(article("b", 10), article("a", 1), article("c", 30))

        val result = useCase(articles, paris, now)

        assertEquals(listOf("a", "b", "c"), result.map { it.id })
    }

    @Test
    fun invoke_localArticleBeatsSlightlyNewerArticleWithoutLocation() {
        val unknown = article("unknown", hoursAgo = 2)
        val local = article("local", hoursAgo = 6, lat = 48.8566, lon = 2.3522)

        val result = useCase(listOf(unknown, local), paris, now)

        assertEquals("local", result.first().id)
    }

    @Test
    fun invoke_localBonusDoesNotOutweighAFullDayOfFreshness() {
        val fresh = article("fresh", hoursAgo = 0)
        val oldLocal = article("old_local", hoursAgo = 30, lat = 48.8566, lon = 2.3522)

        val result = useCase(listOf(oldLocal, fresh), paris, now)

        assertEquals("fresh", result.first().id)
    }

    @Test
    fun proximityScore_isZeroWithoutLocation() {
        assertEquals(0.0, useCase.proximityScore(article("x", 0), paris), 1e-9)
    }
}
