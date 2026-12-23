package com.example.tvlauncher

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: AppPrefs
    private lateinit var repository: AppRepository
    private lateinit var weatherRepository: WeatherRepository

    private lateinit var tvHeroTitle: TextView
    private lateinit var tvHeroSubtitle: TextView
    private lateinit var tvFavoritesTitle: TextView
    private lateinit var rvFavorites: RecyclerView
    private lateinit var rvAllApps: RecyclerView
    private lateinit var gridLayoutManager: GridLayoutManager

    private lateinit var weatherCard: View
    private lateinit var ivWeatherIcon: ImageView
    private lateinit var tvWeatherTemp: TextView
    private lateinit var tvWeatherMeta: TextView

    private lateinit var favoritesAdapter: AppAdapter
    private lateinit var allAppsAdapter: AppAdapter

    private var lastWeather: WeatherData? = null
    private var lastWeatherFetchMs: Long = 0L

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            reloadApps()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = AppPrefs(this)
        repository = AppRepository(this)
        weatherRepository = WeatherRepository(prefs)

        tvHeroTitle = findViewById(R.id.tvHeroTitle)
        tvHeroSubtitle = findViewById(R.id.tvHeroSubtitle)
        tvFavoritesTitle = findViewById(R.id.tvFavoritesTitle)
        rvFavorites = findViewById(R.id.rvFavorites)
        rvAllApps = findViewById(R.id.rvAllApps)

        weatherCard = findViewById(R.id.weatherCard)
        ivWeatherIcon = findViewById(R.id.ivWeatherIcon)
        tvWeatherTemp = findViewById(R.id.tvWeatherTemp)
        tvWeatherMeta = findViewById(R.id.tvWeatherMeta)

        val btnWifi: ImageButton = findViewById(R.id.btnWifi)
        val btnSettings: ImageButton = findViewById(R.id.btnSettings)

        weatherCard.setOnClickListener { showWeatherDialog() }
        btnWifi.setOnClickListener { openSystemIntent(Intent(Settings.ACTION_WIFI_SETTINGS)) }
        btnSettings.setOnClickListener { showSettingsDialog() }

        favoritesAdapter = AppAdapter(
            isHorizontalRail = true,
            onClick = ::launchApp,
            onLongClick = ::showAppMenu,
            onFocusChanged = ::updateHero
        )
        rvFavorites.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        rvFavorites.adapter = favoritesAdapter

        allAppsAdapter = AppAdapter(
            isHorizontalRail = false,
            onClick = ::launchApp,
            onLongClick = ::showAppMenu,
            onFocusChanged = ::updateHero
        )
        gridLayoutManager = GridLayoutManager(this, prefs.getColumns())
        rvAllApps.layoutManager = gridLayoutManager
        rvAllApps.adapter = allAppsAdapter

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (rvFavorites.visibility == View.VISIBLE) {
                    rvFavorites.requestFocus()
                } else {
                    rvAllApps.requestFocus()
                }
            }
        })

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(
            this,
            packageReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )

        reloadApps()
        refreshWeather(force = true)
    }

    override fun onResume() {
        super.onResume()
        val stale = System.currentTimeMillis() - lastWeatherFetchMs > WEATHER_TTL_MS
        if (stale) refreshWeather(force = false)
    }

    override fun onDestroy() {
        try { unregisterReceiver(packageReceiver) } catch (_: IllegalArgumentException) {}
        super.onDestroy()
    }

    private fun refreshWeather(force: Boolean, cityOverride: String? = null) {
        if (!force && cityOverride == null &&
            System.currentTimeMillis() - lastWeatherFetchMs < WEATHER_TTL_MS
        ) return

        lifecycleScope.launch {
            val data = withContext(Dispatchers.IO) {
                weatherRepository.fetchWeather(cityOverride)
            }
            if (data != null) {
                lastWeather = data
                lastWeatherFetchMs = System.currentTimeMillis()
                val sign = if (data.temperatureC > 0) "+" else ""
                tvWeatherTemp.text = "${sign}${data.temperatureC}°"
                tvWeatherMeta.text = "${data.city} • ${data.description}"
                ivWeatherIcon.setImageResource(WeatherRepository.iconRes(data.weatherCode))
            } else if (cityOverride != null) {
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.weather_city_not_found),
                    Toast.LENGTH_SHORT
                ).show()
            } else if (lastWeather == null) {
                tvWeatherTemp.text = "--°"
                tvWeatherMeta.text = getString(R.string.weather_offline)
            }
        }
    }

    private fun showWeatherDialog() {
        val w = lastWeather
        val header = if (w != null) {
            val sign = if (w.temperatureC > 0) "+" else ""
            val feelsSign = if (w.feelsLikeC > 0) "+" else ""
            "${w.city}: ${sign}${w.temperatureC}°C, ${w.description}\n" +
                "Ощущается: ${feelsSign}${w.feelsLikeC}° • Влажн.: ${w.humidity}% • Ветер: ${w.windMs} м/с"
        } else {
            getString(R.string.weather_offline_details)
        }
        val items = arrayOf(
            getString(R.string.weather_refresh),
            getString(R.string.weather_change_city)
        )
        AlertDialog.Builder(this, R.style.Theme_TvLauncher_Dialog)
            .setTitle(header)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> refreshWeather(force = true)
                    1 -> showCityPickerDialog()
                }
            }
            .show()
    }

    private fun showCityPickerDialog() {
        val presetCities = arrayOf(
            "Москва",
            "Санкт-Петербург",
            "Казань",
            "Екатеринбург",
            "Новосибирск",
            "Минск",
            "Алматы",
            "Лондон",
            getString(R.string.weather_custom_city)
        )
        AlertDialog.Builder(this, R.style.Theme_TvLauncher_Dialog)
            .setTitle(R.string.weather_select_city)
            .setItems(presetCities) { _, which ->
                if (which == presetCities.lastIndex) {
                    showCustomCityInput()
                } else {
                    refreshWeather(force = true, cityOverride = presetCities[which])
                }
            }
            .show()
    }

    private fun showCustomCityInput() {
        val input = EditText(this).apply {
            hint = getString(R.string.weather_city_hint)
            setText(prefs.getWeatherCity())
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            setHintTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            setPadding(48, 32, 48, 24)
        }
        AlertDialog.Builder(this, R.style.Theme_TvLauncher_Dialog)
            .setTitle(R.string.weather_change_city)
            .setView(input)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val city = input.text.toString().trim()
                if (city.isNotEmpty()) {
                    refreshWeather(force = true, cityOverride = city)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun reloadApps() {
        lifecycleScope.launch {
            val includeNonTv = prefs.getShowNonTvApps()
            val allApps = withContext(Dispatchers.IO) {
                repository.loadApps(includeNonTv)
            }
            val favSet = prefs.getFavorites()
            val favApps = allApps.filter { favSet.contains(it.packageName) }

            favoritesAdapter.submitList(favApps, favSet)
            allAppsAdapter.submitList(allApps, favSet)

            val showFavs = favApps.isNotEmpty()
            tvFavoritesTitle.visibility = if (showFavs) View.VISIBLE else View.GONE
            rvFavorites.visibility = if (showFavs) View.VISIBLE else View.GONE

            if (currentFocus == null) {
                val target = if (showFavs) rvFavorites else rvAllApps
                target.post {
                    target.findViewHolderForAdapterPosition(0)?.itemView?.requestFocus()
                }
            }
        }
    }

    private fun updateHero(item: AppItem) {
        tvHeroTitle.text = item.label
        tvHeroSubtitle.text = if (item.isTvApp) {
            getString(R.string.subtitle_tv_app)
        } else {
            getString(R.string.subtitle_mobile_app)
        }
    }

    private fun launchApp(item: AppItem) {
        try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(if (item.isTvApp) Intent.CATEGORY_LEANBACK_LAUNCHER else Intent.CATEGORY_LAUNCHER)
                component = ComponentName(item.packageName, item.activityName)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
            startActivity(intent)
        } catch (_: Exception) {
            val fallback = packageManager.getLaunchIntentForPackage(item.packageName)
            if (fallback != null) {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(fallback)
            } else {
                Toast.makeText(this, getString(R.string.error_launch), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showAppMenu(item: AppItem) {
        val isFav = prefs.isFavorite(item.packageName)
        val favLabel = if (isFav) getString(R.string.menu_remove_fav) else getString(R.string.menu_add_fav)
        val options = arrayOf(getString(R.string.menu_open), favLabel, getString(R.string.menu_app_info))
        AlertDialog.Builder(this, R.style.Theme_TvLauncher_Dialog)
            .setTitle(item.label)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> launchApp(item)
                    1 -> {
                        val added = prefs.toggleFavorite(item.packageName)
                        val msg = if (added) R.string.toast_added_fav else R.string.toast_removed_fav
                        Toast.makeText(this, getString(msg, item.label), Toast.LENGTH_SHORT).show()
                        reloadApps()
                    }
                    2 -> {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", item.packageName, null)
                        }
                        openSystemIntent(intent)
                    }
                }
            }
            .show()
    }

    private fun showSettingsDialog() {
        val showNonTv = prefs.getShowNonTvApps()
        val columns = prefs.getColumns()
        val toggleText = if (showNonTv) getString(R.string.settings_hide_mobile) else getString(R.string.settings_show_mobile)
        val items = arrayOf(
            toggleText,
            getString(R.string.settings_columns, columns),
            getString(R.string.settings_weather_city, prefs.getWeatherCity()),
            getString(R.string.settings_default_home),
            getString(R.string.settings_wifi),
            getString(R.string.settings_system)
        )
        AlertDialog.Builder(this, R.style.Theme_TvLauncher_Dialog)
            .setTitle(R.string.settings_title)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> {
                        prefs.setShowNonTvApps(!showNonTv)
                        reloadApps()
                    }
                    1 -> showColumnsDialog()
                    2 -> showCityPickerDialog()
                    3 -> openSystemIntent(Intent(Settings.ACTION_HOME_SETTINGS))
                    4 -> openSystemIntent(Intent(Settings.ACTION_WIFI_SETTINGS))
                    5 -> openSystemIntent(Intent(Settings.ACTION_SETTINGS))
                }
            }
            .show()
    }

    private fun showColumnsDialog() {
        val choices = arrayOf("4", "5", "6")
        val current = (prefs.getColumns() - 4).coerceIn(0, 2)
        AlertDialog.Builder(this, R.style.Theme_TvLauncher_Dialog)
            .setTitle(R.string.settings_columns_title)
            .setSingleChoiceItems(choices, current) { dialog, which ->
                val cols = 4 + which
                prefs.setColumns(cols)
                gridLayoutManager.spanCount = cols
                allAppsAdapter.notifyDataSetChanged()
                dialog.dismiss()
            }
            .show()
    }

    private fun openSystemIntent(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, getString(R.string.error_open_settings), Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val WEATHER_TTL_MS = 30L * 60L * 1000L
    }
}
