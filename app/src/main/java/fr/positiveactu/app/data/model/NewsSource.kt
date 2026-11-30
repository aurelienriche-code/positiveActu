package fr.positiveactu.app.data.model

/**
 * Source d'actualités positives : tout ce qui est propre à un éditeur est décrit ici
 * (flux, langue, extraction de la page, valeurs par défaut), plutôt que dispersé dans
 * le code réseau sous forme de `when (sourceId)`.
 */
data class NewsSource(
    val id: String,
    val name: String,
    val baseUrl: String,
    val description: String,
    val legalCitationNotice: String,
    /** Flux RSS/Atom ; `null` si l'éditeur n'en publie pas. */
    val feedUrl: String? = null,
    val isEnabled: Boolean = true,
    val requiresPartnerAuthorization: Boolean = false,
    /** Langue des articles ; tout autre que le français est traduit sur l'appareil. */
    val defaultLanguage: String = "fr",
    /** Nombre maximum d'articles gardés par rafraîchissement (`null` : tout le flux). */
    val maxArticlesPerFetch: Int? = null,
    /** Sélecteurs CSS du corps de l'article sur la page de l'éditeur, par ordre de préférence. */
    val contentSelectors: List<String> = emptyList(),
    /** Catégorie affichée quand aucun thème n'est reconnu dans l'article. */
    val fallbackCategory: String = "Général",
    /** Illustration quand l'article n'a ni image ni thème reconnu. */
    val fallbackImageUrl: String? = null
) {
    val needsTranslation: Boolean get() = defaultLanguage != "fr"
}
