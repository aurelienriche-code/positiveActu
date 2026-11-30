package fr.positiveactu.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TopicClassifierTest {

    @Test
    fun classify_matchesWholeWordsAndPlurals() {
        assertEquals(Topic.ECOLOGIE, TopicClassifier.classify("Ils plantent 10 000 arbres"))
        assertEquals(Topic.OCEANS, TopicClassifier.classify("Les mers retrouvent leurs dauphins"))
        assertEquals(Topic.SANTE, TopicClassifier.classify("Un nouveau vaccin contre le paludisme"))
    }

    @Test
    fun classify_handlesElision() {
        assertEquals(Topic.OCEANS, TopicClassifier.classify("Nettoyer l'océan en s'amusant"))
    }

    @Test
    fun classify_ignoresWordFragments() {
        // « merci » ≠ mer, « nouveau » ≠ eau, « besoin » ≠ soin, « abus » ≠ bus
        assertNull(TopicClassifier.classify("Merci pour ce nouveau geste, sans abus ni besoin"))
    }

    @Test
    fun classify_ignoresAmbiguousFrenchIdioms() {
        assertNull(TopicClassifier.classify("Elle est en train de changer le monde"))
    }

    @Test
    fun classify_noLongerUsesArticleSpecificKeywords() {
        // Ces mots étaient associés à « Santé » pour coller à des articles précis.
        assertNull(TopicClassifier.classify("Un aigle survole le Brésil"))
    }

    @Test
    fun classify_picksMostRepresentedTopic() {
        assertEquals(
            Topic.ENERGIE,
            TopicClassifier.classify("Une école passe au solaire et à l'éolien grâce à l'énergie citoyenne")
        )
    }

    @Test
    fun classify_returnsNullForBlankText() {
        assertNull(TopicClassifier.classify(""))
        assertNull(TopicClassifier.classify(null))
    }
}
