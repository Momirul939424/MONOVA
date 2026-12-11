package com.monova.engine

import kotlinx.serialization.Serializable

/** Declarative theme package. Pure data: imported themes are never executed as code. */
@Serializable
data class ThemePackage(
    val schema: Int = 1,
    val id: String,
    val name: String,
    val collection: String,
    val author: String = "MONOVA",
    val palette: Palette,
    val wallpaper: Wallpaper = Wallpaper(),
    val font: String = "sans",
    val grid: Grid = Grid(),
    val dock: Dock = Dock(),
    val iconShape: String = "circle",
    val iconMappings: Map<String, String> = emptyMap(),
    val widgets: List<WidgetSpec> = emptyList(),
)

@Serializable
data class Palette(
    val background: String, val surface: String, val primary: String,
    val onPrimary: String, val text: String, val accent: String,
)

@Serializable
data class Wallpaper(
    val type: String = "gradient", // gradient | solid
    val colors: List<String> = listOf("#000000", "#111111"),
    val angle: Int = 90,
    val art: String = "none", // none | ridge | orb | lines (drawn procedurally, no bitmap assets)
)

@Serializable data class Grid(val columns: Int = 4, val rows: Int = 6, val pages: Int = 2)
@Serializable data class Dock(val slots: Int = 4, val translucent: Boolean = true)

@Serializable
data class WidgetSpec(val type: String, val page: Int = 0, val col: Int = 0, val row: Int = 0, val spanX: Int = 4, val spanY: Int = 1)

object ThemeConstants {
    val collections = listOf("BURGUNDY", "SILENT NATURE", "MONOCHROME", "MIDNIGHT", "EARTH TONE", "SOFT PASTEL")
    val fonts = setOf("sans", "serif", "mono", "condensed", "cursive")
    val iconShapes = setOf("circle", "squircle", "square", "teardrop")
    val widgetTypes = setOf("clock", "date", "weather", "battery", "calendar", "music")
    val wallpaperTypes = setOf("gradient", "solid")
    val arts = setOf("none", "ridge", "orb", "lines")
    const val MAX_JSON_BYTES = 256 * 1024
}
