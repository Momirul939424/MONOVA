package com.monova.engine

object ThemeValidator {
    private val hex = Regex("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$")
    private val idRx = Regex("^[a-z0-9][a-z0-9_-]{2,47}$")
    private val pkgRx = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")

    fun validate(t: ThemePackage): List<String> {
        val e = mutableListOf<String>()
        if (t.schema != 1) e += "Unsupported schema ${t.schema}"
        if (!idRx.matches(t.id)) e += "Invalid id '${t.id}'"
        if (t.name.isBlank() || t.name.length > 40) e += "Name must be 1-40 chars"
        if (t.collection !in ThemeConstants.collections) e += "Unknown collection '${t.collection}'"
        val p = t.palette
        listOf("background" to p.background, "surface" to p.surface, "primary" to p.primary,
            "onPrimary" to p.onPrimary, "text" to p.text, "accent" to p.accent)
            .forEach { (k, v) -> if (!hex.matches(v)) e += "Palette.$k is not a hex color: $v" }
        if (t.wallpaper.type !in ThemeConstants.wallpaperTypes) e += "Unknown wallpaper type"
        if (t.wallpaper.colors.isEmpty() || t.wallpaper.colors.size > 5) e += "Wallpaper needs 1-5 colors"
        t.wallpaper.colors.filterNot { hex.matches(it) }.forEach { e += "Bad wallpaper color $it" }
        if (t.wallpaper.art !in ThemeConstants.arts) e += "Unknown wallpaper art '${t.wallpaper.art}'"
        if (t.font !in ThemeConstants.fonts) e += "Unknown font '${t.font}'"
        if (t.iconShape !in ThemeConstants.iconShapes) e += "Unknown icon shape '${t.iconShape}'"
        if (t.grid.columns !in 3..6) e += "Grid columns must be 3-6"
        if (t.grid.rows !in 4..8) e += "Grid rows must be 4-8"
        if (t.grid.pages !in 1..8) e += "Pages must be 1-8"
        if (t.dock.slots !in 3..6) e += "Dock slots must be 3-6"
        if (t.iconMappings.size > 200) e += "Too many icon mappings"
        t.iconMappings.forEach { (pkg, res) ->
            if (!pkgRx.matches(pkg)) e += "Bad package name '$pkg'"
            if (res.length > 64 || res.contains("/") || res.contains("..")) e += "Bad icon reference for $pkg"
        }
        t.widgets.forEach { w ->
            if (w.type !in ThemeConstants.widgetTypes) e += "Unknown widget '${w.type}'"
            if (w.page !in 0 until t.grid.pages) e += "Widget page out of range"
            if (w.col < 0 || w.row < 0 || w.spanX < 1 || w.spanY < 1 ||
                w.col + w.spanX > t.grid.columns || w.row + w.spanY > t.grid.rows) e += "Widget ${w.type} outside grid"
        }
        return e
    }
}
