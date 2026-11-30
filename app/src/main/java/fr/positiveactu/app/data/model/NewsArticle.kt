package fr.positiveactu.app.data.model

/**
 * Modèle représentant un article d'actualité positive.
 */
data class NewsArticle(
    val id: String,
    val title: String,
    val summary: String,
    val content: String,
    val imageUrl: String,
    val source: NewsSource,
    val sourceUrl: String,
    val author: String? = null,
    val publishedAt: Long,
    /** Lieu réellement cité dans l'article (null si aucun n'est reconnu). */
    val locationName: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val category: String = "Général",
    /** Temps de lecture estimé, null si le flux ne donne qu'un extrait. */
    val readingTimeMinutes: Int? = null,
    val isTranslated: Boolean = false,
    val originalLanguage: String = "fr",
    /** Titre et texte avant traduction (null si l'article n'est pas traduit). */
    val originalTitle: String? = null,
    val originalContent: String? = null
)
