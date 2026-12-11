package com.monova.launcher.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store: DataStore<Preferences> by preferencesDataStore("monova_prefs")

data class Settings(
    val activeTheme: String = "midnight-deep",
    val wallpaperUri: String? = null,
    val cols: Int = -1, val rows: Int = -1, val dockSlots: Int = -1, // -1 = use theme value
    val swipeDown: String = "notifications", // notifications | none
    val doubleTap: String = "none",          // none | drawer
    val weatherText: String = "21°|Clear",
)

class SettingsRepo(private val ctx: Context) {
    private object K {
        val THEME = stringPreferencesKey("active_theme")
        val WALL = stringPreferencesKey("wallpaper_uri")
        val COLS = intPreferencesKey("cols"); val ROWS = intPreferencesKey("rows"); val DOCK = intPreferencesKey("dock")
        val SWIPE = stringPreferencesKey("swipe_down"); val DTAP = stringPreferencesKey("double_tap")
        val WEATHER = stringPreferencesKey("weather")
    }
    val flow: Flow<Settings> = ctx.store.data.map { p ->
        val d = Settings()
        Settings(p[K.THEME] ?: d.activeTheme, p[K.WALL], p[K.COLS] ?: -1, p[K.ROWS] ?: -1, p[K.DOCK] ?: -1,
            p[K.SWIPE] ?: d.swipeDown, p[K.DTAP] ?: d.doubleTap, p[K.WEATHER] ?: d.weatherText)
    }
    suspend fun setTheme(id: String, resetGrid: Boolean = true) = ctx.store.edit {
        it[K.THEME] = id
        if (resetGrid) { it.remove(K.COLS); it.remove(K.ROWS); it.remove(K.DOCK) }
    }
    suspend fun setWallpaper(uri: String?) = ctx.store.edit { if (uri == null) it.remove(K.WALL) else it[K.WALL] = uri }
    suspend fun setGrid(cols: Int, rows: Int, dock: Int) = ctx.store.edit { it[K.COLS] = cols; it[K.ROWS] = rows; it[K.DOCK] = dock }
    suspend fun setSwipeDown(v: String) = ctx.store.edit { it[K.SWIPE] = v }
    suspend fun setDoubleTap(v: String) = ctx.store.edit { it[K.DTAP] = v }
    suspend fun setWeather(v: String) = ctx.store.edit { it[K.WEATHER] = v }
}
