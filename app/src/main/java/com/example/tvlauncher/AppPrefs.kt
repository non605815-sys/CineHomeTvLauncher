package com.example.tvlauncher

import android.content.Context

class AppPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("tv_launcher_prefs", Context.MODE_PRIVATE)

    fun getFavorites(): Set<String> {
        return prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()
    }

    fun isFavorite(packageName: String): Boolean {
        return getFavorites().contains(packageName)
    }

    fun toggleFavorite(packageName: String): Boolean {
        val current = getFavorites().toMutableSet()
        val added = if (current.contains(packageName)) {
            current.remove(packageName)
            false
        } else {
            current.add(packageName)
            true
        }
        prefs.edit().putStringSet(KEY_FAVORITES, current).apply()
        return added
    }

    fun getShowNonTvApps(): Boolean = prefs.getBoolean(KEY_SHOW_NON_TV, true)
    fun setShowNonTvApps(show: Boolean) = prefs.edit().putBoolean(KEY_SHOW_NON_TV, show).apply()

    fun getColumns(): Int = prefs.getInt(KEY_COLUMNS, 5).coerceIn(4, 6)
    fun setColumns(columns: Int) = prefs.edit().putInt(KEY_COLUMNS, columns.coerceIn(4, 6)).apply()

    fun getWeatherCity(): String = prefs.getString(KEY_WEATHER_CITY, "Москва") ?: "Москва"

    fun saveWeatherLocation(city: String, lat: Double, lon: Double) {
        prefs.edit()
            .putString(KEY_WEATHER_CITY, city)
            .putString(KEY_WEATHER_LAT, lat.toString())
            .putString(KEY_WEATHER_LON, lon.toString())
            .apply()
    }

    fun clearWeatherCoords() {
        prefs.edit()
            .remove(KEY_WEATHER_LAT)
            .remove(KEY_WEATHER_LON)
            .apply()
    }

    fun getWeatherCoords(): Pair<Double, Double>? {
        val lat = prefs.getString(KEY_WEATHER_LAT, null)?.toDoubleOrNull() ?: return null
        val lon = prefs.getString(KEY_WEATHER_LON, null)?.toDoubleOrNull() ?: return null
        return lat to lon
    }

    companion object {
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_SHOW_NON_TV = "show_non_tv"
        private const val KEY_COLUMNS = "grid_columns"
        private const val KEY_WEATHER_CITY = "weather_city"
        private const val KEY_WEATHER_LAT = "weather_lat"
        private const val KEY_WEATHER_LON = "weather_lon"
    }
}
