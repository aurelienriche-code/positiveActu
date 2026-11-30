package fr.positiveactu.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationDetectorTest {

    @Test
    fun detect_findsCityInTitle() {
        assertEquals("Lyon", LocationDetector.detect("À Lyon, une cantine 100 % bio")?.name)
    }

    @Test
    fun detect_prefersTitleOverSummary() {
        val place = LocationDetector.detect("Une forêt renaît à Grenoble", "Comme à Paris l'an dernier…")
        assertEquals("Grenoble", place?.name)
    }

    @Test
    fun detect_usesSummaryWhenTitleHasNoPlace() {
        assertEquals("Nantes", LocationDetector.detect("Un vélo-école ouvre", "Le projet est né à Nantes.")?.name)
    }

    @Test
    fun detect_returnsEarliestCityInSameText() {
        assertEquals("Bordeaux", LocationDetector.detect("De Bordeaux à Toulouse en train de nuit")?.name)
    }

    @Test
    fun detect_handlesCompoundNames() {
        assertEquals("Saint-Étienne", LocationDetector.detect("Saint-Étienne inaugure un jardin")?.name)
        assertEquals("Aix-en-Provence", LocationDetector.detect("Aix-en-Provence plante 1 000 arbres")?.name)
    }

    @Test
    fun detect_ignoresWordFragmentsAndLowercase() {
        assertNull(LocationDetector.detect("Les Parisiens adorent ce marché lyonnais"))
        assertNull(LocationDetector.detect("une soirée nice et tranquille"))
    }

    @Test
    fun detect_ignoresParisAgreement() {
        assertNull(LocationDetector.detect("L'Accord de Paris a dix ans : le bilan"))
    }

    @Test
    fun cities_excludeRegions_andAreSortedInFrenchOrder() {
        val names = LocationDetector.cities.map { it.name }
        assertTrue("Bretagne" !in names && "Corse" !in names)
        assertTrue("Lyon" in names)
        // Ordre alphabétique français : « Béziers » entre « Besançon » et « Biarritz ».
        val besancon = names.indexOf("Besançon")
        val beziers = names.indexOf("Béziers")
        val biarritz = names.indexOf("Biarritz")
        assertTrue(names.toString(), besancon in 0 until beziers && beziers < biarritz)
    }

    @Test
    fun nearestCity_findsCloseCity_butNotFarAwayOnes() {
        // Villeurbanne, à côté de Lyon.
        assertEquals("Lyon", LocationDetector.nearestCity(45.7719, 4.8902)?.name)
        // Bruxelles : Lille est à ~95 km, trop loin pour être « ma ville ».
        assertNull(LocationDetector.nearestCity(50.8503, 4.3517))
    }

    @Test
    fun detect_returnsNullWhenNoPlace() {
        assertNull(LocationDetector.detect("Une découverte scientifique majeure", null))
    }
}
