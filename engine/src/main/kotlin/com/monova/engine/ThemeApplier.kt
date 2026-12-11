package com.monova.engine

/** Resolved, UI-ready launcher settings derived from a theme. Pure function => testable. */
data class LauncherConfig(
    val themeId: String, val columns: Int, val rows: Int, val pages: Int,
    val dockSlots: Int, val dockTranslucent: Boolean, val iconShape: String,
    val font: String, val iconMappings: Map<String, String>, val widgets: List<WidgetSpec>,
)

object ThemeApplier {
    fun apply(t: ThemePackage, userOverrides: Map<String, String> = emptyMap()) = LauncherConfig(
        themeId = t.id, columns = t.grid.columns, rows = t.grid.rows, pages = t.grid.pages,
        dockSlots = t.dock.slots, dockTranslucent = t.dock.translucent, iconShape = t.iconShape,
        font = t.font, iconMappings = t.iconMappings + userOverrides, // user overrides win
        widgets = t.widgets,
    )

    fun parseColor(hex: String): Long {
        val h = hex.removePrefix("#")
        val v = h.toLong(16)
        return if (h.length == 6) 0xFF000000L or v else v // AARRGGBB
    }
}
