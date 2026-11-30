package fr.positiveactu.app.domain

/**
 * Thèmes reconnus à partir des mots du titre ou du résumé.
 *
 * Les mots-clés sont comparés à des mots entiers (au singulier ou au pluriel en -s/-x),
 * jamais à des fragments : « mer » ne doit pas reconnaître « merci », ni « eau » « nouveau ».
 * Les mots ambigus en français (« train » dans « en train de », « recette », « marine »…)
 * sont exclus.
 */
enum class Topic(val label: String, val keywords: Set<String>) {
    ECOLOGIE(
        "Écologie",
        setOf(
            "forêt", "arbre", "climat", "climatique", "écologie", "écologique", "biodiversité",
            "nature", "reforestation", "faune", "flore", "abeille", "pollinisateur", "zéro-déchet",
            "recyclage", "recyclé", "recyclée"
        )
    ),
    SANTE(
        "Santé",
        setOf(
            "santé", "cancer", "médecine", "médecin", "médical", "médicale", "hôpital", "hôpitaux",
            "maladie", "thérapie", "vaccin", "infection", "soignant", "soignante", "chirurgie", "paludisme"
        )
    ),
    OCEANS(
        "Océans",
        setOf(
            "océan", "mer", "marin", "plastique", "plage", "corail", "coraux", "récif",
            "baleine", "dauphin", "tortue", "littoral"
        )
    ),
    ALIMENTATION(
        "Alimentation",
        setOf(
            "bio", "cantine", "repas", "alimentation", "alimentaire", "nourriture", "agriculture",
            "agriculteur", "agricultrice", "agricole", "potager", "maraîcher", "gaspillage"
        )
    ),
    MOBILITE(
        "Mobilité",
        setOf("transport", "vélo", "bus", "trains", "ferroviaire", "mobilité", "covoiturage", "tramway", "cyclable")
    ),
    ENERGIE(
        "Énergie",
        setOf(
            "solaire", "énergie", "éolien", "éolienne", "électricité", "photovoltaïque",
            "hydrogène", "renouvelable", "géothermie"
        )
    ),
    EDUCATION(
        "Éducation & Science",
        setOf(
            "école", "étudiant", "étudiante", "élève", "université", "science", "scientifique",
            "chercheur", "chercheuse", "invention", "enseignant", "enseignante"
        )
    );
}

object TopicClassifier {

    private val WORD_SEPARATOR = Regex("[^\\p{L}\\p{N}-]+")

    /**
     * Retourne le thème le plus représenté dans [text], ou null si aucun mot-clé n'apparaît.
     * En cas d'égalité, l'ordre de déclaration de [Topic] départage.
     */
    fun classify(text: String?): Topic? {
        if (text.isNullOrBlank()) return null
        val words = text.lowercase()
            .split(WORD_SEPARATOR)
            .flatMap { word -> listOf(word) + word.split('-') }
            .filter { it.isNotEmpty() }

        val counts = Topic.entries.associateWith { topic ->
            words.count { word -> word.matches(topic.keywords) }
        }
        val best = counts.maxByOrNull { it.value } ?: return null
        return best.key.takeIf { best.value > 0 }
    }

    private fun String.matches(keywords: Set<String>): Boolean =
        this in keywords ||
            (length > 3 && (endsWith('s') || endsWith('x')) && dropLast(1) in keywords)
}
