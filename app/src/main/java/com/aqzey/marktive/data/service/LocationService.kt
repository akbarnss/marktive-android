package com.aqzey.marktive.data.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.aqzey.marktive.data.model.LocationSnapshot
import com.aqzey.marktive.data.model.LocationStatus
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.abs

class LocationService(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val _snapshot = MutableStateFlow(LocationSnapshot())
    val snapshot: StateFlow<LocationSnapshot> = _snapshot.asStateFlow()

    private var lastGeocodedLat: Double? = null
    private var lastGeocodedLon: Double? = null
    private var lastGeocodeRequestMs: Long = 0L
    private var geocodingEnabled: Boolean = true
    private var gpsEnabled: Boolean = true
    private var isTracking = false

    private var compassDegrees: Float? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { handleNewLocation(it, "Fused") }
        }
    }

    private val legacyListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleNewLocation(location, location.provider ?: "LocationManager")
        }

        @Deprecated("Deprecated in Android API 29")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    private val compassListener = object : SensorEventListener {
        private val rotationMatrix = FloatArray(9)
        private val orientation = FloatArray(3)

        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientation)
                val deg = Math.toDegrees(orientation[0].toDouble()).toFloat()
                compassDegrees = ((deg % 360f) + 360f) % 360f
                _snapshot.value = _snapshot.value.copy(compassDegrees = compassDegrees)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    fun updateSettings(gpsEnabled: Boolean, geocodingEnabled: Boolean) {
        this.gpsEnabled = gpsEnabled
        this.geocodingEnabled = geocodingEnabled
        if (!gpsEnabled) {
            stopTracking()
            _snapshot.value = LocationSnapshot(status = LocationStatus.DISABLED)
        }
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun startTracking() {
        if (!gpsEnabled) {
            _snapshot.value = LocationSnapshot(status = LocationStatus.DISABLED)
            return
        }
        if (!hasLocationPermission()) {
            _snapshot.value = LocationSnapshot(status = LocationStatus.PERMISSION_DENIED)
            return
        }
        if (isTracking) return
        isTracking = true
        _snapshot.value = _snapshot.value.copy(status = LocationStatus.SEARCHING)

        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let { sensor ->
            sensorManager.registerListener(compassListener, sensor, SensorManager.SENSOR_DELAY_UI)
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4000L)
            .setMinUpdateIntervalMillis(2000L)
            .build()

        runCatching {
            fusedClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) handleNewLocation(loc, "FusedLast")
            }
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
        }.onFailure {
            startLegacyFallback()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLegacyFallback() {
        if (!hasLocationPermission()) return
        val provider = when {
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> null
        }
        if (provider == null) {
            _snapshot.value = _snapshot.value.copy(status = LocationStatus.UNAVAILABLE)
            return
        }
        runCatching {
            locationManager.getLastKnownLocation(provider)?.let { handleNewLocation(it, provider) }
            locationManager.requestLocationUpdates(provider, 4000L, 2f, legacyListener, Looper.getMainLooper())
        }.onFailure {
            _snapshot.value = _snapshot.value.copy(status = LocationStatus.UNAVAILABLE)
        }
    }

    fun stopTracking() {
        if (!isTracking) return
        isTracking = false
        runCatching { fusedClient.removeLocationUpdates(locationCallback) }
        runCatching { locationManager.removeUpdates(legacyListener) }
        runCatching { sensorManager.unregisterListener(compassListener) }
    }

    @SuppressLint("MissingPermission")
    fun refreshNow() {
        if (!gpsEnabled || !hasLocationPermission()) {
            startTracking()
            return
        }
        _snapshot.value = _snapshot.value.copy(status = LocationStatus.SEARCHING)
        fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    handleNewLocation(loc, "FusedRefresh", forceGeocode = true)
                } else {
                    startLegacyFallback()
                }
            }
            .addOnFailureListener {
                startLegacyFallback()
            }
    }

    private fun handleNewLocation(location: Location, provider: String, forceGeocode: Boolean = false) {
        val current = _snapshot.value
        val updated = current.copy(
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
            altitudeMeters = if (location.hasAltitude()) location.altitude else null,
            compassDegrees = compassDegrees,
            fixTimestampMillis = location.time.takeIf { it > 0L } ?: System.currentTimeMillis(),
            provider = provider,
            status = LocationStatus.READY
        )
        _snapshot.value = updated

        if (geocodingEnabled) {
            val movedEnough = lastGeocodedLat == null || lastGeocodedLon == null ||
                abs(location.latitude - lastGeocodedLat!!) > 0.0003 ||
                abs(location.longitude - lastGeocodedLon!!) > 0.0003
            val elapsedOk = System.currentTimeMillis() - lastGeocodeRequestMs > 5000L
            if (forceGeocode || (movedEnough && elapsedOk)) {
                lastGeocodedLat = location.latitude
                lastGeocodedLon = location.longitude
                lastGeocodeRequestMs = System.currentTimeMillis()
                scope.launch {
                    resolveAddress(location.latitude, location.longitude)
                }
            }
        }
    }

    private suspend fun resolveAddress(lat: Double, lon: Double) {
        val androidAddress = withContext(Dispatchers.IO) {
            runCatching {
                val geocoder = Geocoder(context, Locale.getDefault())
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
            }.getOrNull()
        }

        if (androidAddress != null) {
            applyAndroidAddress(androidAddress)
            return
        }

        // Respect Nominatim rate limit (>= 1.5s) and provide honest User-Agent.
        val osmJson = withContext(Dispatchers.IO) {
            runCatching {
                val url = URL("https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon&addressdetails=1")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "MarktiveAndroid/1.0.0 (com.aqzey.marktive)")
                    connectTimeout = 4000
                    readTimeout = 4000
                }
                if (conn.responseCode == 200) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else null
            }.getOrNull()
        }

        if (!osmJson.isNullOrBlank()) {
            runCatching {
                val root = JSONObject(osmJson)
                val addr = root.optJSONObject("address")
                _snapshot.value = _snapshot.value.copy(
                    addressLine = root.optString("display_name", ""),
                    village = addr?.optString("village") ?: addr?.optString("suburb") ?: "",
                    district = addr?.optString("city_district") ?: addr?.optString("county") ?: "",
                    city = addr?.optString("city") ?: addr?.optString("town") ?: "",
                    province = addr?.optString("state") ?: "",
                    country = addr?.optString("country") ?: "",
                    postalCode = addr?.optString("postcode") ?: ""
                )
            }
        }
    }

    private fun applyAndroidAddress(addr: Address) {
        val fullLine = (0..addr.maxAddressLineIndex).joinToString(", ") { addr.getAddressLine(it) }
        _snapshot.value = _snapshot.value.copy(
            addressLine = fullLine.ifBlank { addr.featureName.orEmpty() },
            village = addr.subLocality.orEmpty(),
            district = addr.subAdminArea.orEmpty(),
            city = addr.locality.orEmpty(),
            province = addr.adminArea.orEmpty(),
            country = addr.countryName.orEmpty(),
            postalCode = addr.postalCode.orEmpty()
        )
    }
}
