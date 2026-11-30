package fr.positiveactu.app.domain.usecase

import fr.positiveactu.app.data.model.NewsArticle
import fr.positiveactu.app.data.repository.UserLocation
import kotlin.math.exp

/**
 * Trie le fil par fraîcheur, avec un bonus pour les articles qui citent un lieu proche
 * de l'utilisateur.
 *
 * Score = 0,80 × fraîcheur + 0,20 × proximité. Un article sans lieu reconnu n'a pas de
 * bonus de proximité (0) : il n'est ni avantagé ni pénalisé par un lieu inventé.
 * À fraîcheur égale à 0 h, un article situé dans la ville de l'utilisateur équivaut
 * à un article sans lieu publié ~14 h plus tard.
 */
class GetPrioritizedNewsUseCase {

    operator fun invoke(
        articles: List<NewsArticle>,
        userLocation: UserLocation,
        currentTimeMs: Long = System.currentTimeMillis()
    ): List<NewsArticle> {
        return articles
            .map { article ->
                val score = WEIGHT_RECENCY * recencyScore(article.publishedAt, currentTimeMs) +
                    WEIGHT_PROXIMITY * proximityScore(article, userLocation)
                article to score
            }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    internal fun recencyScore(publishedAt: Long, currentTimeMs: Long): Double {
        val ageInHours = ((currentTimeMs - publishedAt).toDouble() / 3600_000.0).coerceAtLeast(0.0)
        // Décroissance exponentielle de constante de temps 48 h (demi-vie ≈ 33 h).
        return exp(-ageInHours / RECENCY_TIME_CONSTANT_HOURS)
    }

    internal fun proximityScore(article: NewsArticle, userLocation: UserLocation): Double {
        val artLat = article.latitude ?: return 0.0
        val artLon = article.longitude ?: return 0.0

        val distanceKm = LocationUtils.calculateDistanceKm(
            lat1 = userLocation.latitude,
            lon1 = userLocation.longitude,
            lat2 = artLat,
            lon2 = artLon
        )
        // 1,0 sur place, 0,5 à 150 km, ~0,2 à 600 km.
        return 1.0 / (1.0 + (distanceKm / 150.0))
    }

    private companion object {
        const val WEIGHT_RECENCY = 0.80
        const val WEIGHT_PROXIMITY = 0.20
        const val RECENCY_TIME_CONSTANT_HOURS = 48.0
    }
}
