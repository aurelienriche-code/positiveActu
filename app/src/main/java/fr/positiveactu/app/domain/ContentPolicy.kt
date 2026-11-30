package fr.positiveactu.app.domain

/**
 * Règles éditoriales communes sur la longueur du contenu affiché.
 *
 * Les sources non partenaires ne peuvent être citées que sous forme d'extrait :
 * on affiche au maximum [MAX_EXCERPT_CHARS] caractères et on renvoie vers
 * l'article d'origine via le bouton prévu dans l'écran de détail.
 */
object ContentPolicy {

    /** Longueur maximale du corps affiché pour une source non partenaire. */
    const val MAX_EXCERPT_CHARS = 800

    /** Longueur maximale du résumé affiché dans le fil. */
    const val MAX_SUMMARY_CHARS = 320

    /** En dessous de ce seuil, on va chercher le corps de l'article sur la page source. */
    private const val MIN_EXCERPT_BEFORE_FETCH = 700

    /** Pour une source partenaire, on ne refait l'appel réseau que si le flux est vraiment court. */
    private const val MIN_PARTNER_CONTENT_BEFORE_FETCH = 2000

    fun maxDisplayChars(requiresPartnerAuthorization: Boolean): Int =
        if (requiresPartnerAuthorization) Int.MAX_VALUE else MAX_EXCERPT_CHARS

    fun shouldFetchFullContent(contentLength: Int, requiresPartnerAuthorization: Boolean): Boolean {
        val threshold = if (requiresPartnerAuthorization) {
            MIN_PARTNER_CONTENT_BEFORE_FETCH
        } else {
            MIN_EXCERPT_BEFORE_FETCH
        }
        return contentLength < threshold
    }

    /**
     * Tronque proprement un texte à [maxChars] caractères en privilégiant une fin de phrase.
     */
    fun limitToExcerpt(text: String, maxChars: Int): String {
        val normalized = text.trim()
        if (maxChars <= 0 || normalized.length <= maxChars) return normalized

        val window = normalized.substring(0, maxChars)
        val sentenceEnd = window.lastIndexOfAny(charArrayOf('.', '!', '?'))
        val cutIndex = if (sentenceEnd >= maxChars * 6 / 10) {
            sentenceEnd + 1
        } else {
            window.lastIndexOf(' ').takeIf { it > 0 } ?: maxChars
        }

        val excerpt = window.substring(0, cutIndex)
            .trimEnd()
            .trimEnd(',', ';', ':', '-', '—', '–')
        return "$excerpt…"
    }
}
