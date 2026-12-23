package com.example.tvlauncher

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

data class WeatherData(
    val city: String,
    val temperatureC: Int,
    val feelsLikeC: Int,
    val humidity: Int,
    val windMs: Int,
    val weatherCode: Int,
    val description: String
)

class WeatherRepository(private val prefs: AppPrefs) {

    fun fetchWeather(cityOverride: String? = null): WeatherData? {
        return try {
            val targetCity = cityOverride?.trim()?.takeIf { it.isNotEmpty() }
            val resolvedCity: String
            val lat: Double
            val lon: Double

            val savedCoords = if (targetCity == null) prefs.getWeatherCoords() else null
            if (savedCoords != null) {
                resolvedCity = prefs.getWeatherCity()
                lat = savedCoords.first
                lon = savedCoords.second
            } else {
                val query = targetCity ?: prefs.getWeatherCity()
                val geo = geocode(query) ?: return null
                resolvedCity = geo.first
                lat = geo.second
                lon = geo.third
                prefs.saveWeatherLocation(resolvedCity, lat, lon)
            }

            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m" +
                "&wind_speed_unit=ms&timezone=auto"

            val json = JSONObject(httpGet(url))
            val current = json.getJSONObject("current")
            val code = current.optInt("weather_code", 0)

            WeatherData(
                city = resolvedCity,
                temperatureC = current.optDouble("temperature_2m", 0.0).roundToInt(),
                feelsLikeC = current.optDouble("apparent_temperature", 0.0).roundToInt(),
                humidity = current.optInt("relative_humidity_2m", 0),
                windMs = current.optDouble("wind_speed_10m", 0.0).roundToInt(),
                weatherCode = code,
                description = describeCode(code)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun geocode(cityName: String): Triple<String, Double, Double>? {
        val encoded = URLEncoder.encode(cityName, "UTF-8")
        val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=ru&format=json"
        val json = JSONObject(httpGet(url))
        val results = json.optJSONArray("results") ?: return null
        if (results.length() == 0) return null
        val first = results.getJSONObject(0)
        return Triple(
            first.optString("name", cityName),
            first.getDouble("latitude"),
            first.getDouble("longitude")
        )
    }

    private fun httpGet(urlString: String): String {
        val conn = URL(urlString).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        conn.requestMethod = "GET"
        return try {
            BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        fun describeCode(code: Int): String = when (code) {
            0 -> "Ясно"
            1 -> "Преимущ. ясно"
            2 -> "Перем. облачность"
            3 -> "Пасмурно"
            45, 48 -> "Туман"
            51, 53, 55, 56, 57 -> "Морось"
            61, 63, 65, 66, 67, 80, 81, 82 -> "Дождь"
            71, 73, 75, 77, 85, 86 -> "Снег"
            95, 96, 99 -> "Гроза"
            else -> "Облачно"
        }

        fun iconRes(code: Int): Int = when (code) {
            0, 1 -> R.drawable.ic_weather_sun
            2, 3, 45, 48 -> R.drawable.ic_weather_cloud
            51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> R.drawable.ic_weather_rain
            71, 73, 75, 77, 85, 86 -> R.drawable.ic_weather_snow
            95, 96, 99 -> R.drawable.ic_weather_storm
            else -> R.drawable.ic_weather_cloud
        }
    }
}
