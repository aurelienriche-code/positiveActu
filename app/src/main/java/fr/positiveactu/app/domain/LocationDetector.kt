package fr.positiveactu.app.domain

import fr.positiveactu.app.domain.usecase.LocationUtils

/** Lieu reconnu dans le texte d'un article. */
data class DetectedPlace(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    /** Région ou territoire (Corse, Bretagne…) : reconnu dans les articles, pas proposé comme ville. */
    val isRegion: Boolean = false
)

/**
 * Détecte une ville française citée dans le texte d'un article.
 *
 * Recherche sensible à la casse et sur mot entier (« Lyon » mais pas « lyonnais »).
 * Les villes dont le nom est aussi un mot courant (Tours, Orange, Valence, Vienne…)
 * sont volontairement exclues pour éviter les faux positifs : mieux vaut aucun lieu
 * qu'un lieu faux.
 */
object LocationDetector {

    private class Entry(val place: DetectedPlace, val pattern: Regex)

    private fun entry(
        name: String,
        lat: Double,
        lon: Double,
        excludedBefore: String? = null,
        isRegion: Boolean = false
    ): Entry {
        val before = buildString {
            append("(?<![\\p{L}\\p{N}-])")
            // Ex. « l'Accord de Paris » ne parle pas d'un événement à Paris.
            if (excludedBefore != null) append("(?<!$excludedBefore)")
        }
        val pattern = Regex(before + Regex.escape(name) + "(?![\\p{L}\\p{N}-])")
        return Entry(DetectedPlace(name, lat, lon, isRegion), pattern)
    }

    private val ENTRIES = listOf(
        entry("Paris", 48.8566, 2.3522, excludedBefore = "ccord de |ccords de "),
        entry("Marseille", 43.2965, 5.3698),
        entry("Lyon", 45.7640, 4.8357),
        entry("Toulouse", 43.6047, 1.4442),
        entry("Nice", 43.7102, 7.2620),
        entry("Nantes", 47.2184, -1.5536),
        entry("Montpellier", 43.6108, 3.8767),
        entry("Strasbourg", 48.5734, 7.7521),
        entry("Bordeaux", 44.8378, -0.5792),
        entry("Lille", 50.6292, 3.0573),
        entry("Rennes", 48.1173, -1.6778),
        entry("Reims", 49.2583, 4.0317),
        entry("Toulon", 43.1242, 5.9280),
        entry("Saint-Étienne", 45.4397, 4.3872),
        entry("Le Havre", 49.4944, 0.1079),
        entry("Grenoble", 45.1885, 5.7245),
        entry("Dijon", 47.3220, 5.0415),
        entry("Angers", 47.4784, -0.5632),
        entry("Nîmes", 43.8367, 4.3601),
        entry("Clermont-Ferrand", 45.7772, 3.0870),
        entry("Le Mans", 48.0061, 0.1996),
        entry("Aix-en-Provence", 43.5297, 5.4474),
        entry("Brest", 48.3904, -4.4861),
        entry("Limoges", 45.8336, 1.2611),
        entry("Amiens", 49.8941, 2.2958),
        entry("Perpignan", 42.6887, 2.8948),
        entry("Metz", 49.1193, 6.1757),
        entry("Besançon", 47.2378, 6.0241),
        entry("Orléans", 47.9030, 1.9093),
        entry("Rouen", 49.4432, 1.0999),
        entry("Mulhouse", 47.7508, 7.3359),
        entry("Caen", 49.1829, -0.3707),
        entry("Nancy", 48.6921, 6.1844),
        entry("Avignon", 43.9493, 4.8055),
        entry("Poitiers", 46.5802, 0.3404),
        entry("Annecy", 45.8992, 6.1294),
        entry("La Rochelle", 46.1603, -1.1511),
        entry("Pau", 43.2951, -0.3708),
        entry("Bayonne", 43.4929, -1.4748),
        entry("Biarritz", 43.4832, -1.5586),
        entry("Cannes", 43.5528, 7.0174),
        entry("Antibes", 43.5808, 7.1251),
        entry("Ajaccio", 41.9192, 8.7386),
        entry("Bastia", 42.6973, 9.4509),
        entry("Chambéry", 45.5646, 5.9178),
        entry("Lorient", 47.7483, -3.3700),
        entry("Quimper", 47.9960, -4.1020),
        entry("Vannes", 47.6582, -2.7608),
        entry("Saint-Malo", 48.6493, -2.0257),
        entry("Cherbourg", 49.6337, -1.6222),
        entry("Calais", 50.9513, 1.8587),
        entry("Dunkerque", 51.0344, 2.3768),
        entry("Arras", 50.2910, 2.7775),
        entry("Troyes", 48.2973, 4.0744),
        entry("Colmar", 48.0794, 7.3585),
        entry("Belfort", 47.6397, 6.8638),
        entry("Tarbes", 43.2328, 0.0781),
        entry("Albi", 43.9289, 2.1464),
        entry("Montauban", 44.0176, 1.3550),
        entry("Béziers", 43.3442, 3.2158),
        entry("Narbonne", 43.1840, 3.0042),
        entry("Carcassonne", 43.2130, 2.3491),
        entry("Arles", 43.6766, 4.6278),
        entry("Angoulême", 45.6484, 0.1562),
        entry("Niort", 46.3237, -0.4588),
        entry("Bourges", 47.0810, 2.3988),
        entry("Blois", 47.5861, 1.3359),
        entry("Chartres", 48.4439, 1.4890),
        entry("Brive-la-Gaillarde", 45.1589, 1.5331),
        entry("Martinique", 14.6415, -61.0242, isRegion = true),
        entry("Guadeloupe", 16.2650, -61.5510, isRegion = true),
        entry("La Réunion", -21.1151, 55.5364, isRegion = true),
        entry("Guyane", 3.9339, -53.1258, isRegion = true),
        entry("Corse", 42.0396, 9.0129, isRegion = true),
        entry("Bretagne", 48.2020, -2.9326, isRegion = true),
        entry("Normandie", 49.1829, -0.3707, isRegion = true),
        entry("Alsace", 48.3182, 7.4416, isRegion = true)
    )

    private val frenchCollator = java.text.Collator.getInstance(java.util.Locale.FRENCH)

    /** Villes proposées à l'utilisateur comme « ma ville », par ordre alphabétique français. */
    val cities: List<DetectedPlace> = ENTRIES
        .map { it.place }
        .filterNot { it.isRegion }
        .sortedWith { a, b -> frenchCollator.compare(a.name, b.name) }

    /**
     * Ville de la liste la plus proche d'un point GPS (repli hors ligne quand le géocodage
     * inverse échoue). Null au-delà de [maxDistanceKm] : on ne dira pas « Lille » à
     * quelqu'un qui est à Bruxelles.
     */
    fun nearestCity(latitude: Double, longitude: Double, maxDistanceKm: Double = 40.0): DetectedPlace? =
        cities
            .map { it to LocationUtils.calculateDistanceKm(latitude, longitude, it.latitude, it.longitude) }
            .filter { it.second <= maxDistanceKm }
            .minByOrNull { it.second }
            ?.first

    /**
     * Retourne le premier lieu cité dans [texts], examinés dans l'ordre (titre puis résumé).
     * Dans un même texte, le lieu cité le plus tôt l'emporte.
     */
    fun detect(vararg texts: String?): DetectedPlace? {
        for (text in texts) {
            if (text.isNullOrBlank()) continue
            val match = ENTRIES
                .mapNotNull { entry -> entry.pattern.find(text)?.let { it.range.first to entry.place } }
                .minByOrNull { it.first }
            if (match != null) return match.second
        }
        return null
    }
}
