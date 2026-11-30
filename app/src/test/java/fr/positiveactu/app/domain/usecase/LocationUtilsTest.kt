package fr.positiveactu.app.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Test

class LocationUtilsTest {

    @Test
    fun calculateDistanceKm_sameLocation_returnsZero() {
        val distance = LocationUtils.calculateDistanceKm(
            lat1 = 48.8566,
            lon1 = 2.3522,
            lat2 = 48.8566,
            lon2 = 2.3522
        )
        assertEquals(0.0, distance, 0.01)
    }

    @Test
    fun calculateDistanceKm_parisToLyon_returnsApprox390km() {
        val distance = LocationUtils.calculateDistanceKm(
            lat1 = 48.8566, lon1 = 2.3522, // Paris
            lat2 = 45.7640, lon2 = 4.8357  // Lyon
        )
        assertEquals(390.0, distance, 15.0)
    }
}
