package fr.positiveactu.app.domain

/**
 * Corrige les erreurs récurrentes de la traduction automatique anglais → français
 * (ML Kit, sur l'appareil), relevées sur les articles de Good News Network.
 *
 * Chaque correction n'est appliquée que si le texte anglais confirme le sens : on ne
 * remplace « Turquie » par « dinde » que si l'article parle bien de l'oiseau.
 * Ajouter une règle : la tester d'abord sur une vraie traduction (voir les tests).
 */
object TranslationGlossary {

    /** Mentions éditoriales (« (LOOK) », « (WATCH) ») traduites en « (regard) », « (montre) ». */
    private val EDITORIAL_TAG = Regex(
        """\s*\((?:LOOK|WATCH|VIDEO|VIDEOS|PHOTO|PHOTOS|LISTEN|PICS)\)""",
        RegexOption.IGNORE_CASE
    )

    private class Rule(
        /** Condition sur le texte anglais complet (titre + article). */
        val appliesTo: (english: String) -> Boolean,
        val replacements: List<Pair<Regex, String>>
    )

    private fun words(vararg pairs: Pair<String, String>) = pairs.map { (from, to) -> Regex(from) to to }

    private val RULES = listOf(
        // « turkey » en minuscule dans l'article = la dinde. « Turkey » seul = le pays.
        Rule(
            appliesTo = { Regex("""\bturkeys?\b""").containsMatchIn(it) },
            replacements = words(
                """\bla Turquie\b""" to "la dinde",
                """\bde Turquie\b""" to "de dinde",
                """\bune Turquie\b""" to "une dinde",
                """\bTurquie\b""" to "dinde"
            )
        ),
        // « college » = l'université, le collège français étant le « middle school ».
        Rule(
            appliesTo = {
                Regex("""\bcollege\b""", RegexOption.IGNORE_CASE).containsMatchIn(it) &&
                    !Regex("""\b(?:middle|junior high) school\b""", RegexOption.IGNORE_CASE).containsMatchIn(it)
            },
            replacements = words(
                """\bau collège\b""" to "à l'université",
                """\bdu collège\b""" to "de l'université",
                """\ble collège\b""" to "l'université",
                """\bCollège\b""" to "Université",
                """\bcollège\b""" to "université"
            )
        ),
        // « raise money » : collecter des fonds, pas « surélever ».
        Rule(
            appliesTo = { Regex("""\brais(?:e|es|ed|ing)\b""", RegexOption.IGNORE_CASE).containsMatchIn(it) },
            replacements = words(
                """\bsurélev(?:é|ée|és|ées)(?= (?:de l'argent|des fonds|\d))""" to "collecté",
                """\bsurélever(?= (?:de l'argent|des fonds|\d))""" to "collecter"
            )
        ),
        // « trial » dans un article médical : un essai clinique, pas un procès.
        Rule(
            appliesTo = {
                Regex("""\btrials?\b""", RegexOption.IGNORE_CASE).containsMatchIn(it) &&
                    Regex("""\b(?:cancer|patients?|clinical|drug|treatment|therapy|hospital|vaccine|study)\b""", RegexOption.IGNORE_CASE)
                        .containsMatchIn(it) &&
                    !Regex("""\b(?:court|judge|jury|lawsuit)\b""", RegexOption.IGNORE_CASE).containsMatchIn(it)
            },
            replacements = words(
                """\bLe procès\b""" to "L'essai",
                """\ble procès\b""" to "l'essai",
                """\bdu procès\b""" to "de l'essai",
                """\bun procès\b""" to "un essai",
                """\bprocès\b""" to "essai"
            )
        ),
        Rule(
            appliesTo = { Regex("""\bChristmas Eve\b""", RegexOption.IGNORE_CASE).containsMatchIn(it) },
            replacements = words(
                // Pas de \b devant « à » : en Java, les lettres accentuées ne sont pas des « mots ».
                """(?<!\S)à (?:la )?Noël Eve\b""" to "la veille de Noël",
                """\bNoël Eve\b""" to "la veille de Noël"
            )
        ),
        // « infant girl / boy » : un nourrisson, pas une fille « infantile ».
        Rule(
            appliesTo = { Regex("""\binfant\b""", RegexOption.IGNORE_CASE).containsMatchIn(it) },
            replacements = words(
                """\bUne fille infantile\b""" to "Une petite fille",
                """\bune fille infantile\b""" to "une petite fille",
                """\bUn garçon infantile\b""" to "Un petit garçon",
                """\bun garçon infantile\b""" to "un petit garçon",
                """\bfille infantile\b""" to "petite fille",
                """\bgarçon infantile\b""" to "petit garçon"
            )
        ),
        Rule(
            appliesTo = { Regex("""\bgame[- ]changers?\b""", RegexOption.IGNORE_CASE).containsMatchIn(it) },
            replacements = words(
                """\bun changeur de jeu\b""" to "une révolution",
                """\bchangeurs? de jeu\b""" to "révolution"
            )
        ),
        Rule(
            appliesTo = { Regex("""\bcancer (?:drug|treatment|therapy)""", RegexOption.IGNORE_CASE).containsMatchIn(it) },
            replacements = words(
                """\bmédicament cancéreux\b""" to "médicament contre le cancer",
                """\btraitement cancéreux\b""" to "traitement contre le cancer"
            )
        )
    )

    /** À appliquer au texte anglais avant traduction. */
    fun prepareEnglish(text: String): String = text.replace(EDITORIAL_TAG, "").trim()

    /**
     * À appliquer à la traduction. [englishContext] est le texte anglais de l'article
     * entier (titre et corps) : un titre seul ne suffit pas à lever les ambiguïtés.
     */
    fun correct(french: String, englishContext: String): String {
        var result = french
        for (rule in RULES) {
            if (!rule.appliesTo(englishContext)) continue
            for ((pattern, replacement) in rule.replacements) {
                result = pattern.replace(result, replacement)
            }
        }
        return result
    }
}
