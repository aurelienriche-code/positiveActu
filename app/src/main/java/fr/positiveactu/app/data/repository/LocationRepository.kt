package fr.positiveactu.app.data.repository

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import androidx.core.content.ContextCompat
import fr.positiveactu.app.R
import fr.positiveactu.app.domain.LocationDetector
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class UserLocation(
    val latitude: Double,
    val longitude: Double,
    val cityName: String = "Paris",
    val isGpsBased: Boolean = false
)

/**
 * Position de l'utilisateur : une ville choisie dans la liste, ou sa position GPS
 * (localisation approximative suffisante). Le choix est mémorisé entre les lancements.
 */
class LocationRepository(private val context: Context) {

    private val fusedLocationClient: FusedLocationProviderClient by lazy {
        LocationServices.getFusedLocationProviderClient(context)
    }

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private val _userLocation = MutableStateFlow(
        loadSaved() ?: DEFAULT_LOCATION.copy(cityName = context.getString(R.string.location_default_city))
    )
    val userLocation: StateFlow<UserLocation> = _userLocation.asStateFlow()

    /** Vrai si l'utilisateur a choisi « Ma position » : on la réactualise à chaque lancement. */
    val prefersGps: Boolean get() = preferences.getBoolean(KEY_IS_GPS, false)

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * Met à jour la position depuis le GPS et la nomme (géocodage inverse, ou ville
     * connue la plus proche hors ligne). Retourne false si aucune position n'est disponible.
     */
    suspend fun updateLocationFromGps(): Boolean {
        if (!hasLocationPermission()) return false
        val location = currentLocation() ?: return false
        val cityName = cityNameFor(location)
        setLocation(UserLocation(location.latitude, location.longitude, cityName, isGpsBased = true))
        return true
    }

    fun setManualCity(latitude: Double, longitude: Double, cityName: String) {
        setLocation(UserLocation(latitude, longitude, cityName, isGpsBased = false))
    }

    private fun setLocation(location: UserLocation) {
        _userLocation.value = location
        preferences.edit()
            .putString(KEY_CITY, location.cityName)
            .putString(KEY_LATITUDE, location.latitude.toString())
            .putString(KEY_LONGITUDE, location.longitude.toString())
            .putBoolean(KEY_IS_GPS, location.isGpsBased)
            .apply()
    }

    private fun loadSaved(): UserLocation? {
        val city = preferences.getString(KEY_CITY, null) ?: return null
        val latitude = preferences.getString(KEY_LATITUDE, null)?.toDoubleOrNull() ?: return null
        val longitude = preferences.getString(KEY_LONGITUDE, null)?.toDoubleOrNull() ?: return null
        return UserLocation(latitude, longitude, city, preferences.getBoolean(KEY_IS_GPS, false))
    }

    /**
     * Position fraîche (10 s maximum), sinon la dernière connue. Dans cet ordre : la
     * dernière position connue peut dater d'un autre lieu (voyage, téléphone éteint).
     */
    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(): Location? {
        val fresh = withTimeoutOrNull(GPS_TIMEOUT_MS) {
            suspendCancellableCoroutine<Location?> { continuation ->
                val cancellation = CancellationTokenSource()
                continuation.invokeOnCancellation { cancellation.cancel() }
                fusedLocationClient
                    .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cancellation.token)
                    .addOnSuccessListener { continuation.resume(it) }
                    .addOnFailureListener { continuation.resume(null) }
            }
        }
        if (fresh != null) return fresh

        return suspendCancellableCoroutine { continuation ->
            fusedLocationClient.lastLocation
                .addOnSuccessListener { continuation.resume(it) }
                .addOnFailureListener { continuation.resume(null) }
        }
    }

    @Suppress("DEPRECATION") // L'API asynchrone n'existe qu'à partir d'Android 13.
    private suspend fun cityNameFor(location: Location): String = withContext(Dispatchers.IO) {
        val geocoded = try {
            if (Geocoder.isPresent()) {
                Geocoder(context, Locale.FRANCE)
                    .getFromLocation(location.latitude, location.longitude, 1)
                    ?.firstOrNull()
                    ?.let { it.locality ?: it.subAdminArea }
            } else {
                null
            }
        } catch (e: Exception) {
            null // Hors ligne ou service indisponible.
        }
        geocoded
            ?: LocationDetector.nearestCity(location.latitude, location.longitude)?.name
            ?: context.getString(R.string.location_my_position)
    }

    companion object {
        val DEFAULT_LOCATION = UserLocation(
            latitude = 48.8566,
            longitude = 2.3522,
            cityName = "Paris",
            isGpsBased = false
        )

        private const val PREFERENCES_NAME = "positiveactu_location"
        private const val KEY_CITY = "city"
        private const val KEY_LATITUDE = "latitude"
        private const val KEY_LONGITUDE = "longitude"
        private const val KEY_IS_GPS = "isGps"
        private const val GPS_TIMEOUT_MS = 10_000L
    }
}
