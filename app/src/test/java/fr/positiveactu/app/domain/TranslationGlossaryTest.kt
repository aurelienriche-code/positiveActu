package fr.positiveactu.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/** Les traductions « FR » ci-dessous sont des sorties réelles de ML Kit. */
class TranslationGlossaryTest {

    @Test
    fun editorialTags_areRemovedBeforeTranslation() {
        assertEquals(
            "Retired Teacher Turns Retired Musical Instruments into Bird Feeders",
            TranslationGlossary.prepareEnglish("Retired Teacher Turns Retired Musical Instruments into Bird Feeders (LOOK)")
        )
        assertEquals("Baby otters play", TranslationGlossary.prepareEnglish("Baby otters play (WATCH) "))
    }

    @Test
    fun turkey_theBird_isNotTheCountry() {
        val english = "Farmer Rescues Turkey From Icy Pond. A farmer rescued a turkey that had fallen through the ice."
        assertEquals(
            "Le fermier sauve la dinde de l'étang glacé",
            TranslationGlossary.correct("Le fermier sauve la Turquie de l'étang glacé", english)
        )
        assertEquals(
            "La population de la dinde sauvage se remet dans l'Ohio.",
            TranslationGlossary.correct("La population de la Turquie sauvage se remet dans l'Ohio.", "The wild turkey population")
        )
    }

    @Test
    fun turkey_theCountry_isKept() {
        val english = "Earthquake Survivors in Turkey Rebuild Their Village. Volunteers from Turkey and Syria helped."
        val french = "Les survivants du tremblement de terre en Turquie reconstruisent leur village"
        assertEquals(french, TranslationGlossary.correct(french, english))
    }

    @Test
    fun college_isUniversity() {
        val english = "Texans Work for Free on Farms to Send Others’ Kids to College"
        assertEquals(
            "Texans travaille gratuitement sur les fermes pour envoyer les enfants des autres à l'université",
            TranslationGlossary.correct(
                "Texans travaille gratuitement sur les fermes pour envoyer les enfants des autres au collège",
                english
            )
        )
    }

    @Test
    fun college_withMiddleSchool_isLeftAlone() {
        val french = "Les élèves du collège ont planté des arbres."
        assertEquals(french, TranslationGlossary.correct(french, "Middle school students from the college prep program"))
    }

    @Test
    fun raisedMoney_isCollected() {
        assertEquals(
            "La ville a collecté de l'argent pour le groupe de lycée.",
            TranslationGlossary.correct(
                "La ville a surélevé de l'argent pour le groupe de lycée.",
                "The town raised money for the high school band."
            )
        )
    }

    @Test
    fun gameChanger_andCancerDrug() {
        assertEquals(
            "Les scientifiques disent que le nouveau médicament contre le cancer est une révolution.",
            TranslationGlossary.correct(
                "Les scientifiques disent que le nouveau médicament cancéreux est un changeur de jeu.",
                "Scientists say the new cancer drug is a game changer."
            )
        )
    }

    /** Article réel : « Girl given weeks to live on Christmas Eve… » (St. Jude). */
    private val stJudeEnglish = "An infant girl with weeks to live from aggressive brain cancer has made a full " +
        "recovery after her case arrived at the desk of a hospital which had just finished a rigorous study. " +
        "The trial had run at St. Jude Children’s Hospital. It was on Christmas Eve, 7 years ago."

    @Test
    fun medicalTrial_isAnEssai() {
        assertEquals(
            "L'essai avait couru à l'hôpital Saint-Jude pour enfants",
            TranslationGlossary.correct("Le procès avait couru à l'hôpital Saint-Jude pour enfants", stJudeEnglish)
        )
    }

    @Test
    fun courtTrial_staysAProces() {
        val french = "Le procès s'est terminé par un acquittement."
        assertEquals(french, TranslationGlossary.correct(french, "The trial ended when the jury acquitted the doctor at the hospital."))
    }

    @Test
    fun christmasEve_andInfant() {
        assertEquals(
            "Une petite fille avec des semaines à vivre, comme il l'était la veille de Noël, il y a 7 ans",
            TranslationGlossary.correct(
                "Une fille infantile avec des semaines à vivre, comme il l'était à Noël Eve, il y a 7 ans",
                stJudeEnglish
            )
        )
    }

    @Test
    fun unrelatedText_isUntouched() {
        val french = "Le chien de sauvetage a été adopté par une famille aimante."
        assertEquals(french, TranslationGlossary.correct(french, "The rescue dog was adopted by a loving family."))
    }
}
