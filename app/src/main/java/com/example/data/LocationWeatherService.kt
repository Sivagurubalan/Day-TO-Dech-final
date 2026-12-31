package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.util.Log
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GpsFixResult(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val city: String,
    val district: String,
    val state: String,
    val country: String = "",
    val postalCode: String = "",
)

/**
 * Great-circle Haversine distance in kilometres between two WGS84 coordinates.
 */
fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val earthRadiusKm = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return earthRadiusKm * c
}

class LocationWeatherService(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentGpsFix(): Result<GpsFixResult> = withContext(Dispatchers.IO) {
        try {
            val fused = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val location = fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
                ?: fused.lastLocation.await()
                ?: return@withContext Result.failure(
                    IllegalStateException("Unable to acquire GPS fix. Ensure location services are enabled."),
                )

            val lat = location.latitude
            val lon = location.longitude
            val acc = if (location.hasAccuracy()) location.accuracy.toDouble() else 50.0

            var city = ""
            var district = ""
            var state = ""
            var country = ""
            var postalCode = ""
            try {
                @Suppress("DEPRECATION")
                val addresses = Geocoder(context, Locale.getDefault()).getFromLocation(lat, lon, 1)
                val first = addresses?.firstOrNull()
                if (first != null) {
                    city = first.locality ?: first.subLocality ?: ""
                    district = first.subAdminArea ?: first.locality ?: ""
                    state = first.adminArea ?: ""
                    country = first.countryName ?: ""
                    postalCode = first.postalCode ?: ""
                }
            } catch (e: Exception) {
                Log.w("LocationWeather", "Geocoder lookup skipped: ${e.message}")
            }

            if (city.isBlank()) {
                city = String.format(Locale.US, "%.2f, %.2f", lat, lon)
            }
            if (district.isBlank()) district = city

            Result.success(
                GpsFixResult(
                    latitude = lat,
                    longitude = lon,
                    accuracyMeters = acc,
                    city = city,
                    district = district,
                    state = state,
                    country = country,
                    postalCode = postalCode,
                ),
            )
        } catch (e: Exception) {
            Log.e("LocationWeather", "GPS fix failed", e)
            Result.failure(e)
        }
    }

    /**
     * Real forward geocoding suggestions via Open-Meteo Geocoding API (no API key required).
     */
    suspend fun searchLocationSuggestions(query: String): Result<List<LocationSuggestion>> =
        withContext(Dispatchers.IO) {
            val clean = query.trim()
            if (clean.length < 2) return@withContext Result.success(emptyList())
            try {
                val encoded = URLEncoder.encode(clean, "UTF-8")
                val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=6&language=en&format=json"
                val req = Request.Builder().url(url).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(Exception("Location search HTTP ${resp.code}"))
                    }
                    val raw = resp.body?.string().orEmpty()
                    val arr = JSONObject(raw).optJSONArray("results")
                        ?: return@withContext Result.success(emptyList())
                    val results = (0 until arr.length()).mapNotNull { i ->
                        val o = arr.optJSONObject(i) ?: return@mapNotNull null
                        val city = o.optString("name").trim()
                        val state = o.optString("admin1").trim()
                        val country = o.optString("country").trim()
                        val lat = o.optDouble("latitude", Double.NaN)
                        val lon = o.optDouble("longitude", Double.NaN)
                        if (city.isBlank() || lat.isNaN() || lon.isNaN()) return@mapNotNull null
                        val display = listOf(city, state, country).filter { it.isNotBlank() }.joinToString(", ")
                        LocationSuggestion(
                            displayName = display,
                            city = city,
                            state = state,
                            country = country,
                            latitude = lat,
                            longitude = lon,
                        )
                    }
                    Result.success(results)
                }
            } catch (e: Exception) {
                Log.w("LocationWeather", "Location search failed: ${e.message}")
                Result.failure(e)
            }
        }

    suspend fun fetchLiveWeather(lat: Double, lon: Double): Result<WeatherMetrics> = withContext(Dispatchers.IO) {
        try {
            val url =
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,apparent_temperature,relative_humidity_2m,wind_speed_10m,weather_code"
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext Result.failure(Exception("Weather HTTP ${resp.code}"))
                val body = resp.body?.string().orEmpty()
                val current = JSONObject(body).getJSONObject("current")
                val code = current.optInt("weather_code", 0)
                Result.success(
                    WeatherMetrics(
                        temperatureC = current.optDouble("temperature_2m", 0.0),
                        feelsLikeC = current.optDouble("apparent_temperature", 0.0),
                        humidityPct = current.optInt("relative_humidity_2m", 50),
                        windKmh = current.optDouble("wind_speed_10m", 0.0),
                        condition = mapWeatherCode(code),
                    ),
                )
            }
        } catch (e: Exception) {
            Log.w("LocationWeather", "Open-Meteo weather fetch failed: ${e.message}")
            Result.failure(e)
        }
    }

    private fun mapWeatherCode(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2, 3 -> "Partly cloudy"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Light drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Rain showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Mild"
    }
}
