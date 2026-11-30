package fr.positiveactu.app.domain

import kotlin.math.ceil

/**
 * Estimation du temps de lecture d'un article.
 *
 * Beaucoup de flux ne fournissent qu'un chapeau de quelques lignes : en dessous de
 * [MIN_WORDS_FOR_ESTIMATE] mots, on ne connaît pas la longueur réelle de l'article
 * et on ne donne donc pas d'estimation (plutôt que d'afficher un « 1 min » trompeur).
 */
object ReadingTime {

    /** Vitesse de lecture moyenne d'un adulte sur écran, en mots par minute. */
    const val WORDS_PER_MINUTE = 230

    const val MIN_WORDS_FOR_ESTIMATE = 150

    private val WHITESPACE = Regex("\\s+")

    fun countWords(text: String): Int =
        text.split(WHITESPACE).count { token -> token.any { it.isLetterOrDigit() } }

    fun estimateMinutes(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        val words = countWords(text)
        if (words < MIN_WORDS_FOR_ESTIMATE) return null
        return ceil(words.toDouble() / WORDS_PER_MINUTE).toInt().coerceAtLeast(1)
    }
}
