package io.github.bropines.lens.protocol

import kotlin.math.abs

/**
 * Finds the page in a screenshot of a reader, so that only the page need be
 * sent. No model: the page is the large block with straight edges on a plain
 * dark background, and the rest is the reader's and the system's bars.
 *
 * It would rather find nothing than cut a line of the page off. It gives up
 * on a light background, which could be the page's own paper with its panels
 * for blocks; on several blocks narrower than the screen, which could be the
 * panels of a black page; when the page's edges do not show (dark art running
 * into a dark reader); when anything but bars lies outside the page (a
 * webtoon's narration, a chat around a picture); and when there is nothing to
 * leave out. Whatever touches the page counts as page.
 */
public object PageFinder {
    /** The longer side of the grid the picture is looked at on. */
    private const val GRID = 600

    /** How far each channel may stray from the background (compression noise). */
    private const val TOLERANCE = 24

    /** The brightest a reader's background may be (BT.601 luma, 0..255); anything lighter could be paper. */
    private const val DARK = 64

    /** A block this large a part of the picture is a page, or a panel of one. */
    private const val BLOCK = 0.1f

    /** The pages together must fill this much of the picture. */
    private const val PAGES = 0.35f

    /** Bars live in this much of the height, at either end. */
    private const val BAR_ZONE = 0.12f

    /** This much of a page's edge must stand out from the background. */
    private const val EDGE = 0.9f

    /** Longer than this, it is a strip and not one screen. */
    private const val MAX_ASPECT = 2.8f

    private const val MIN_SIDE = 320

    /** The page (or the pages, in one rectangle), or null when the whole picture should be sent. */
    public fun find(raster: Raster): Region? {
        val w = raster.width
        val h = raster.height
        if (minOf(w, h) < MIN_SIDE || h > w * MAX_ASPECT) return null
        val cell = maxOf(1, (maxOf(w, h) + GRID - 1) / GRID)
        // Of several backgrounds that work out, the largest page: too much is sent rather than too little.
        val found = backgrounds(raster).mapNotNull { pageOn(grid(raster, cell, it)) }.maxByOrNull { it.area } ?: return null
        val left = found.left * cell
        val top = found.top * cell
        val right = minOf(w, (found.right + 1) * cell)
        val bottom = minOf(h, (found.bottom + 1) * cell)
        return Region(left.toFloat() / w, top.toFloat() / h, (right - left).toFloat() / w, (bottom - top).toFloat() / h)
    }

    /** The dark colours of the plain rows and columns, the most common first. */
    private fun backgrounds(raster: Raster): List<Int> {
        val w = raster.width
        val h = raster.height
        val colours = mutableListOf<Int>()
        val weights = mutableListOf<Int>()
        fun count(colour: Int?) {
            if (colour == null || !isDark(colour)) return
            val known = colours.indexOfFirst { near(it, colour) }
            if (known >= 0) {
                weights[known]++
            } else {
                colours += colour
                weights += 1
            }
        }
        for (y in 0 until h step 2) count(plain(raster, y * w, 1, w))
        // A column beside the page is still crossed by the bars at its ends.
        val from = (h * BAR_ZONE).toInt()
        for (x in 0 until w step 2) count(plain(raster, from * w + x, w, h - 2 * from))
        return colours.indices.sortedByDescending { weights[it] }.take(3).map { colours[it] }
    }

    /** The one colour of [count] pixels from [start] on, every [stride]th, or null when there is more than one. */
    private fun plain(raster: Raster, start: Int, stride: Int, count: Int): Int? {
        val first = raster.argb[start]
        for (i in 0 until count step 2) if (!near(raster.argb[start + i * stride], first)) return null
        return first
    }

    private fun isDark(colour: Int): Boolean =
        ((colour shr 16 and 0xFF) * 299 + (colour shr 8 and 0xFF) * 587 + (colour and 0xFF) * 114) / 1000 <= DARK

    private fun near(a: Int, b: Int): Boolean =
        abs((a shr 16 and 0xFF) - (b shr 16 and 0xFF)) <= TOLERANCE &&
            abs((a shr 8 and 0xFF) - (b shr 8 and 0xFF)) <= TOLERANCE &&
            abs((a and 0xFF) - (b and 0xFF)) <= TOLERANCE

    /** Which cells of the picture hold something other than the background. */
    private class Grid(val width: Int, val height: Int, val filled: BooleanArray)

    private fun grid(raster: Raster, cell: Int, background: Int): Grid {
        val gw = (raster.width + cell - 1) / cell
        val gh = (raster.height + cell - 1) / cell
        val other = IntArray(gw * gh)
        for (y in 0 until raster.height) {
            val row = y * raster.width
            val line = y / cell * gw
            for (x in 0 until raster.width) if (!near(raster.argb[row + x], background)) other[line + x / cell]++
        }
        // An eighth of a cell: thin strokes count, a stray pixel of noise does not.
        val enough = maxOf(1, cell * cell / 8)
        return Grid(gw, gh, BooleanArray(other.size) { other[it] >= enough })
    }

    /** A rectangle of cells, its last column and row included. */
    private data class Cells(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val area: Int get() = (right - left + 1) * (bottom - top + 1)

        fun with(o: Cells) = Cells(minOf(left, o.left), minOf(top, o.top), maxOf(right, o.right), maxOf(bottom, o.bottom))

        fun touches(o: Cells) = o.left <= right && o.right >= left && o.top <= bottom && o.bottom >= top
    }

    private fun pageOn(grid: Grid): Cells? {
        val all = grid.width * grid.height
        val (large, small) = blocks(grid).partition { it.area >= all * BLOCK }
        if (large.isEmpty() || large.any { !hasEdges(grid, it) }) return null
        // Pages above each other fill the width; blocks that do not could be panels, with text in the margins.
        if (large.size > 1 && large.any { it.left > 1 || it.right < grid.width - 2 }) return null
        var page = large.reduce(Cells::with)
        // What overlaps the page is part of it, which can bring in more.
        var outside = small
        while (true) {
            val (inside, rest) = outside.partition { it.touches(page) }
            if (inside.isEmpty()) break
            page = inside.fold(page, Cells::with)
            outside = rest
        }
        if (page.area < all * PAGES || outside.isEmpty()) return null
        val above = outside.filter { it.bottom < page.top }
        val below = outside.filter { it.top > page.bottom }
        if (above.size + below.size < outside.size) return null
        val zone = (grid.height * BAR_ZONE).toInt()
        if (above.any { it.bottom >= zone } || below.any { it.top < grid.height - zone }) return null
        if (!areBars(above, grid.width) || !areBars(below, grid.width)) return null
        // A little room around the page, never reaching the bars.
        val roomAbove = (page.top - (above.maxOfOrNull { it.bottom } ?: -1) - 1).coerceIn(0, 2)
        val roomBelow = ((below.minOfOrNull { it.top } ?: grid.height) - page.bottom - 1).coerceIn(0, 2)
        return Cells(
            maxOf(0, page.left - 2),
            page.top - roomAbove,
            minOf(grid.width - 1, page.right + 2),
            page.bottom + roomBelow,
        )
    }

    /**
     * Whether [parts] read as bars: a few lines, each reaching towards a side
     * of the screen (a clock, a title, a slider) or short (a page number).
     * A centred line of any length could be the story's narration.
     */
    private fun areBars(parts: List<Cells>, width: Int): Boolean {
        val lines = mutableListOf<Cells>()
        for (part in parts.sortedBy { it.top }) {
            val last = lines.lastOrNull()
            if (last != null && part.top <= last.bottom + 1) lines[lines.lastIndex] = last.with(part) else lines += part
        }
        return lines.size <= 3 &&
            lines.all { it.left < width / 10 || it.right >= width - width / 10 || it.right - it.left < width / 5 }
    }

    /** Whether each side of [block] that is not the picture's own edge is a straight line against the background. */
    private fun hasEdges(grid: Grid, block: Cells): Boolean {
        val w = grid.width
        val columns = block.left..block.right
        val rows = block.top..block.bottom
        // Noise around the page can put the block's side a cell or two outside the real one.
        fun solid(line: IntRange, at: (Int, Int) -> Int) = (0..2).any { inset ->
            line.count { grid.filled[at(it, inset)] } >= (line.last - line.first + 1) * EDGE
        }
        return (block.top == 0 || solid(columns) { x, i -> (block.top + i) * w + x }) &&
            (block.bottom == grid.height - 1 || solid(columns) { x, i -> (block.bottom - i) * w + x }) &&
            (block.left == 0 || solid(rows) { y, i -> y * w + block.left + i }) &&
            (block.right == w - 1 || solid(rows) { y, i -> y * w + block.right - i })
    }

    /** The bounds of each group of touching filled cells, diagonals included. */
    private fun blocks(grid: Grid): List<Cells> {
        val w = grid.width
        val seen = BooleanArray(grid.filled.size)
        val queue = IntArray(grid.filled.size)
        val out = mutableListOf<Cells>()
        for (start in grid.filled.indices) {
            if (!grid.filled[start] || seen[start]) continue
            var head = 0
            var tail = 0
            queue[tail++] = start
            seen[start] = true
            var bounds = Cells(start % w, start / w, start % w, start / w)
            while (head < tail) {
                val at = queue[head++]
                val x = at % w
                val y = at / w
                if (x < bounds.left || x > bounds.right || y < bounds.top || y > bounds.bottom) bounds = bounds.with(Cells(x, y, x, y))
                for (ny in maxOf(0, y - 1)..minOf(grid.height - 1, y + 1)) {
                    for (nx in maxOf(0, x - 1)..minOf(w - 1, x + 1)) {
                        val next = ny * w + nx
                        if (grid.filled[next] && !seen[next]) {
                            seen[next] = true
                            queue[tail++] = next
                        }
                    }
                }
            }
            out += bounds
        }
        return out
    }
}
