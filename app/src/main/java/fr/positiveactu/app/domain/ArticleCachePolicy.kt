package fr.positiveactu.app.domain

/**
 * Politique de fraîcheur du cache local des actualités.
 *
 * Un article mis en cache est conservé au maximum 7 jours : au-delà, il est
 * purgé au chargement suivant afin de ne pas afficher indéfiniment des
 * actualités périmées (notamment quand une source est momentanément
 * inaccessible).
 *
 * La purge ne s'applique qu'au cache : un article fraîchement téléchargé
 * depuis un flux reste affiché même si sa date de publication est ancienne
 * (certaines sources publient peu).
 */
object ArticleCachePolicy {

    /** Durée de conservation maximale d'un article en cache. */
    const val MAX_ARTICLE_AGE_MS: Long = 7L * 24 * 60 * 60 * 1000

    /**
     * Indique si un article daté de [publishedAt] doit être purgé du cache.
     *
     * Les dates absentes ou invalides (≤ 0) sont considérées comme périmées ;
     * une date légèrement dans le futur (horloge de la source en avance) est
     * conservée.
     */
    fun isExpired(
        publishedAt: Long,
        now: Long = System.currentTimeMillis()
    ): Boolean {
        if (publishedAt <= 0L) return true
        return now - publishedAt > MAX_ARTICLE_AGE_MS
    }
}
