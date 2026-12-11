package com.monova.engine

import java.io.File
import kotlin.test.*

class ThemeEngineTest {
    private fun sample(id: String = "test-theme", cols: Int = 4, color: String = "#112233") = """
        {"id":"$id","name":"T","collection":"MIDNIGHT",
         "palette":{"background":"$color","surface":"#222222","primary":"#333333","onPrimary":"#FFFFFF","text":"#EEEEEE","accent":"#444444"},
         "grid":{"columns":$cols,"rows":6,"pages":2}}""".trimIndent()

    @Test fun parsesValidTheme() {
        val r = ThemeCodec.parse(sample())
        assertIs<ParseResult.Ok>(r)
        assertEquals("test-theme", r.theme.id)
    }
    @Test fun rejectsMalformedJson() { assertIs<ParseResult.Fail>(ThemeCodec.parse("{not json")) }
    @Test fun rejectsBadColor() {
        val r = ThemeCodec.parse(sample(color = "red"))
        assertIs<ParseResult.Fail>(r); assertTrue(r.errors.any { "background" in it })
    }
    @Test fun rejectsBadGrid() { assertIs<ParseResult.Fail>(ThemeCodec.parse(sample(cols = 99))) }
    @Test fun rejectsBadId() { assertIs<ParseResult.Fail>(ThemeCodec.parse(sample(id = "../evil"))) }
    @Test fun rejectsOversize() { assertIs<ParseResult.Fail>(ThemeCodec.parse(" ".repeat(300_000))) }
    @Test fun rejectsPathTraversalIconRef() {
        val t = (ThemeCodec.parse(sample()) as ParseResult.Ok).theme.copy(iconMappings = mapOf("com.a.b" to "../../x"))
        assertTrue(ThemeValidator.validate(t).isNotEmpty())
    }
    @Test fun rejectsUnknownWallpaperArt() {
        val t = (ThemeCodec.parse(sample()) as ParseResult.Ok).theme
        assertTrue(ThemeValidator.validate(t.copy(wallpaper = t.wallpaper.copy(art = "evil"))).isNotEmpty())
        assertTrue(ThemeValidator.validate(t.copy(wallpaper = t.wallpaper.copy(art = "ridge"))).isEmpty())
    }
    @Test fun exportImportRoundTrip() {
        val t = (ThemeCodec.parse(sample()) as ParseResult.Ok).theme
        val again = ThemeCodec.parse(ThemeCodec.export(t))
        assertIs<ParseResult.Ok>(again); assertEquals(t, again.theme)
    }
    @Test fun applyGivesUserIconOverridePriority() {
        val t = (ThemeCodec.parse(sample()) as ParseResult.Ok).theme.copy(iconMappings = mapOf("com.a.b" to "ic_one"))
        val cfg = ThemeApplier.apply(t, mapOf("com.a.b" to "ic_two"))
        assertEquals("ic_two", cfg.iconMappings["com.a.b"]); assertEquals(4, cfg.columns)
    }
    @Test fun parseColorHandlesAlpha() {
        assertEquals(0xFF112233L, ThemeApplier.parseColor("#112233"))
        assertEquals(0x80112233L, ThemeApplier.parseColor("#80112233"))
    }
    @Test fun bundledThemesAreAllValid() {
        val dir = listOf("../app/src/main/assets/themes", "app/src/main/assets/themes").map(::File).first { it.exists() }
        val files = dir.listFiles { f -> f.name.endsWith(".json") && f.name != "index.json" }!!
        assertTrue(files.size >= 15)
        val ids = mutableSetOf<String>()
        files.forEach { f ->
            val r = ThemeCodec.parse(f.readText()); assertIs<ParseResult.Ok>(r, "${f.name}: $r")
            assertTrue(ids.add(r.theme.id), "duplicate id ${r.theme.id}")
        }
        assertEquals(ThemeConstants.collections.toSet(), files.map { (ThemeCodec.parse(it.readText()) as ParseResult.Ok).theme.collection }.toSet())
    }
}

class GridLogicTest {
    @Test fun findsFirstFreeCellSkippingOccupied() {
        val occ = setOf(Cell(0, 0, 0), Cell(0, 1, 0))
        assertEquals(Cell(0, 2, 0), GridLogic.findFreeCell(occ, 4, 6, 2))
    }
    @Test fun spillsToNextPage() {
        val occ = buildSet { for (c in 0 until 2) for (r in 0 until 2) add(Cell(0, c, r)) }
        assertEquals(Cell(1, 0, 0), GridLogic.findFreeCell(occ, 2, 2, 2))
    }
    @Test fun returnsNullWhenFull() {
        val occ = buildSet { for (c in 0 until 2) for (r in 0 until 2) add(Cell(0, c, r)) }
        assertNull(GridLogic.findFreeCell(occ, 2, 2, 1))
    }
    @Test fun widgetFootprintBlocksCells() {
        val occ = GridLogic.footprint(Cell(0, 0, 0), 4, 1)
        assertFalse(GridLogic.fits(Cell(0, 1, 0), 1, 1, 4, 6, occ))
        assertTrue(GridLogic.fits(Cell(0, 0, 1), 4, 1, 4, 6, occ))
        assertFalse(GridLogic.fits(Cell(0, 3, 1), 2, 1, 4, 6, occ)) // overflows right edge
    }
}
