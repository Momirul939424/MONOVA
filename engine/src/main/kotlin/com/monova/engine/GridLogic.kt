package com.monova.engine

data class Cell(val page: Int, val col: Int, val row: Int)

/** Pure grid placement rules used by the launcher and covered by unit tests. */
object GridLogic {
    fun footprint(c: Cell, spanX: Int, spanY: Int): Set<Cell> =
        buildSet { for (x in 0 until spanX) for (y in 0 until spanY) add(Cell(c.page, c.col + x, c.row + y)) }

    fun fits(c: Cell, spanX: Int, spanY: Int, cols: Int, rows: Int, occupied: Set<Cell>): Boolean =
        c.col >= 0 && c.row >= 0 && c.col + spanX <= cols && c.row + spanY <= rows &&
            footprint(c, spanX, spanY).none { it in occupied }

    fun findFreeCell(occupied: Set<Cell>, cols: Int, rows: Int, pages: Int, startPage: Int = 0): Cell? {
        val order = (startPage until pages) + (0 until startPage)
        for (p in order) for (r in 0 until rows) for (c in 0 until cols) {
            val cell = Cell(p, c, r)
            if (cell !in occupied) return cell
        }
        return null
    }
}
