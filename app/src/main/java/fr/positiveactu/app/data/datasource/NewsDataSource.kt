package fr.positiveactu.app.data.datasource

import fr.positiveactu.app.data.model.NewsSource

/** Catalogue des sources. Ajouter un éditeur = ajouter une entrée ici. */
object NewsDataSource {

    private fun unsplash(photoId: String) =
        "https://images.unsplash.com/photo-$photoId?w=800&auto=format&fit=crop&q=80"

    val SOURCES = listOf(
        NewsSource(
            id = "positivr",
            name = "POSITIVR",
            baseUrl = "https://positivr.fr",
            feedUrl = "https://positivr.fr/feed/",
            description = "Le média des initiatives positives, de l'écologie et des innovations sociales.",
            legalCitationNotice = "Article relayé sous le droit de citation. Retrouvez l'original sur POSITIVR.",
            contentSelectors = listOf("#the-content", ".entry-content"),
            fallbackCategory = "Écologie & Société",
            fallbackImageUrl = unsplash("1542601906990-b4d3fb778b09")
        ),
        NewsSource(
            id = "loptimisme",
            name = "L'Optimisme",
            baseUrl = "https://loptimisme.com",
            feedUrl = "https://loptimisme.com/feed/",
            description = "Premier média d'inspiration positive et d'initiatives constructives.",
            legalCitationNotice = "Source : L'Optimisme. Contenu partagé avec mention de l'éditeur d'origine.",
            contentSelectors = listOf("[itemprop=articleBody]", ".entry-content"),
            fallbackCategory = "Inspiration",
            fallbackImageUrl = unsplash("1576091160399-112ba8d25d1d")
        ),
        NewsSource(
            id = "lemediapositif",
            name = "Le Média Positif",
            baseUrl = "https://lemediapositif.com",
            feedUrl = "https://lemediapositif.com/rss.xml",
            description = "Média numérique indépendant dédié aux bonnes nouvelles du quotidien.",
            legalCitationNotice = "Relayé depuis Le Média Positif avec redirection vers l'article d'origine.",
            contentSelectors = listOf(".article-html-content", ".article-content"),
            fallbackCategory = "Initiatives",
            fallbackImageUrl = unsplash("1498837167922-ddd27525d352")
        ),
        NewsSource(
            id = "bonnesnouvellesdujour",
            name = "Bonnes Nouvelles du Jour",
            baseUrl = "https://www.bonnesnouvellesdujour.fr",
            // Aucun flux RSS public disponible (404) : source désactivée.
            feedUrl = null,
            isEnabled = false,
            description = "Portail quotidien recensant le meilleur de l'actualité positive.",
            legalCitationNotice = "Diffusé via le flux d'information public de Bonnes Nouvelles du Jour.",
            contentSelectors = listOf(".entry-content", ".post-content"),
            fallbackCategory = "Actualité"
        ),
        NewsSource(
            id = "actualitepositive",
            name = "Actualité Positive",
            baseUrl = "https://actualite-positive.fr",
            feedUrl = "https://actualite-positive.fr/feed/",
            description = "Portail français dédié aux informations et avancées réjouissantes.",
            legalCitationNotice = "Crédits originaux : Actualité Positive.",
            contentSelectors = listOf(".entry-content[itemprop=text]", ".entry-content"),
            fallbackCategory = "Innovation",
            fallbackImageUrl = unsplash("1498837167922-ddd27525d352")
        ),
        NewsSource(
            id = "goodnewsnetwork",
            name = "Good News Network",
            baseUrl = "https://www.goodnewsnetwork.org",
            feedUrl = "https://www.goodnewsnetwork.org/feed/",
            description = "Pionnier mondial de l'actualité positive internationale.",
            legalCitationNotice = "Traduit et adapté depuis Good News Network (goodnewsnetwork.org).",
            defaultLanguage = "en",
            // Le flux contient ~50 articles, tous à traduire : on se limite aux plus récents.
            maxArticlesPerFetch = 5,
            contentSelectors = listOf(".td-post-content", "[itemprop=articleBody]"),
            fallbackCategory = "International",
            fallbackImageUrl = unsplash("1507525428034-b723cf961d3e")
        )
    )

    /** Sources actives disposant d'un flux. */
    val activeSources: List<NewsSource>
        get() = SOURCES.filter { it.isEnabled && it.feedUrl != null }
}
