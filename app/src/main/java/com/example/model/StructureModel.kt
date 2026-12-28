package com.example.model

import java.text.Normalizer
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

object StructureModel {
    private val byLine = compareBy<Block>({ it.y }, { it.x })
    private val numericRegex = Regex("^[\\s\\p{Sc}\\d.,%+-]+$")
    private val tokenRegex = Regex("[\\p{L}\\d]{3,}")
    private val digitsRegex = Regex("\\p{Nd}+(?:[.,/:–-]\\p{Nd}+)*%?")

    private fun textBlocks(page: Sheet): List<Block> =
        page.blocks.filter { it.kind == BlockKind.TEXT && it.text.isNotBlank() }

    private fun within(c: Area, x: Float, y: Float): Boolean =
        x >= c.x && x < c.x + c.w && y >= c.y && y < c.y + c.h

    private fun rows(list: List<Block>): List<Block> {
        val out = mutableListOf<Block>()
        val row = mutableListOf<Block>()
        for (b in list.sortedWith(byLine)) {
            if (row.isNotEmpty() && b.y > row[0].y + 0.46f * min(row[0].size, b.size)) {
                out.addAll(row.sortedBy { it.x })
                row.clear()
            }
            row.add(b)
        }
        out.addAll(row.sortedBy { it.x })
        return out
    }

    private fun columns(list: List<Block>, depth: Int = 0): List<Block> {
        if (list.size <= 1 || depth > 12 || list.size > 2500) return list.sortedWith(byLine)
        for (axis in listOf('x', 'y')) {
            val sorted = list.map { it to LayoutEngine.bounds(it) }
                .sortedBy { (_, r) -> if (axis == 'x') r.x else r.y }
            var right = Float.NEGATIVE_INFINITY
            var cut = 0
            var score = 0f
            for (j in sorted.indices) {
                val (b, r) = sorted[j]
                val start = if (axis == 'x') r.x else r.y
                val extent = if (axis == 'x') r.w else r.h
                val gap = start - right
                val minGap = if (axis == 'x') max(6f, b.size * 0.62f) else 1f
                if (j > 0 && gap > score && gap > minGap) {
                    score = gap
                    cut = j
                }
                right = max(right, start + extent)
            }
            if (cut == 0) continue
            val left = sorted.subList(0, cut).map { it.first }
            val other = sorted.subList(cut, sorted.size).map { it.first }
            if (axis == 'x') {
                val leftMaxY = left.maxOf { it.y + it.h }
                val otherMinY = other.minOf { it.y }
                val otherMaxY = other.maxOf { it.y + it.h }
                val leftMinY = left.minOf { it.y }
                if (leftMaxY <= otherMinY || otherMaxY <= leftMinY) continue
                if (list.size >= 6 && list.count { numericRegex.matches(it.text) } >= list.size * 0.28) {
                    return rows(list)
                }
            }
            return columns(left, depth + 1) + columns(other, depth + 1)
        }
        return rows(list)
    }

    fun readingOrder(p: Sheet, strategy: String = "saved"): List<Block> {
        val all = textBlocks(p)
        if (strategy == "rows") return rows(all)
        if (strategy == "auto" || p.order.isNullOrEmpty()) {
            val header = all.filter {
                val b = LayoutEngine.bounds(it)
                b.y + b.h < 0.1f * p.h
            }.toMutableList()
            val footer = all.filter { LayoutEngine.bounds(it).y > 0.9f * p.h }.toMutableList()
            val body = all.filter {
                val b = LayoutEngine.bounds(it)
                b.y <= 0.9f * p.h && b.y + b.h >= 0.1f * p.h
            }.toMutableList()
            if (body.isEmpty() || all.size > 2500) return columns(all)
            val top = body.minOf { LayoutEngine.bounds(it).y }
            val bottom = body.maxOf { val b = LayoutEngine.bounds(it); b.y + b.h }
            if (header.any { val b = LayoutEngine.bounds(it); b.y + b.h > top - 10f }) {
                body.addAll(header); header.clear()
            }
            if (footer.any { LayoutEngine.bounds(it).y < bottom + 10f }) {
                body.addAll(footer); footer.clear()
            }
            return columns(header) + columns(body) + columns(footer)
        }
        val lookup = p.order.withIndex().associate { (idx, id) -> id to idx }
        return all.sortedWith(compareBy<Block>({ lookup[it.id] ?: Int.MAX_VALUE }, { it.y }, { it.x }))
    }

    fun <T> shift(items: List<T>, index: Int, delta: Int): List<T> {
        val target = index + delta
        if (index !in items.indices || target !in items.indices) return items
        val copy = items.toMutableList()
        val item = copy.removeAt(index)
        copy.add(target, item)
        return copy
    }

    data class FlowResult(val next: List<Sheet>, val rest: String, val counts: List<Int>)

    fun flowText(pages: List<Sheet>, refs: List<BoxRef>, input: String, scale: Float): FlowResult {
        val next = pages.toMutableList()
        val counts = mutableListOf<Int>()
        var rest = input.replace(Regex("\\s+"), " ").trim()
        for ((pageIdx, block) in refs) {
            val size = round(block.size * scale * 100f) / 100f
            val availableH = (block.frameHeight ?: block.h) + 0.05f
            val lineCount = max(1, floor(availableH / (size * block.lineHeight)).toInt())
            val lines = mutableListOf<String>()
            val sample = block.copy(size = size)
            repeat(lineCount) {
                if (rest.isEmpty()) return@repeat
                val slice = rest.take(2048)
                var lo = 0
                var hi = slice.length
                while (lo < hi) {
                    val m = ceil((lo + hi) / 2.0).toInt()
                    if (LayoutEngine.widthOf(slice.substring(0, m), sample) <= block.w + 0.05f) {
                        lo = m
                    } else {
                        hi = m - 1
                    }
                }
                if (lo == 0) return@repeat
                if (lo < rest.length) {
                    val space = rest.lastIndexOf(' ', lo - 1)
                    if (space > 0) lo = space
                }
                if (lo == 0) return@repeat
                lines.add(rest.substring(0, lo).trimEnd())
                rest = rest.substring(lo).trimStart()
            }
            counts.add(lines.size)
            val text = lines.joinToString("\n")
            if (text != block.text || size != block.size) {
                next[pageIdx] = LayoutEngine.updateBlock(
                    next[pageIdx],
                    block.id,
                    {
                        it.copy(
                            text = text,
                            size = size,
                            fixed = true,
                            frameHeight = block.frameHeight ?: block.h
                        )
                    }
                )
            }
        }
        return FlowResult(next, rest, counts)
    }

    fun manualGrid(area: Area, nr: Int, nc: Int, id: String): TableGrid {
        val cells = mutableListOf<TableCell>()
        for (row in 0 until nr) {
            for (col in 0 until nc) {
                cells.add(
                    TableCell(
                        row = row,
                        col = col,
                        x = area.x + area.w * col / nc,
                        y = area.y + area.h * row / nr,
                        w = area.w / nc,
                        h = area.h / nr
                    )
                )
            }
        }
        return TableGrid(id, "manual", area.x, area.y, area.w, area.h, nr, nc, cells)
    }

    fun gridValues(grid: TableGrid, page: Sheet): TableGrid {
        val cells = grid.cells.map { it.copy(ids = emptyList(), text = "", locked = false) }.toMutableList()
        val original = mutableMapOf<String, Int>()
        grid.cells.forEachIndexed { idx, c -> c.ids.forEach { original[it] = idx } }
        for (block in textBlocks(page).sortedWith(byLine)) {
            val r = LayoutEngine.bounds(block)
            val cx = r.x + r.w / 2f
            val cy = r.y + r.h / 2f
            val idx = if (!block.changed && original.containsKey(block.id)) {
                original[block.id]!!
            } else {
                cells.indexOfFirst { within(Area(it.x, it.y, it.w, it.h), cx, cy) }
            }
            if (idx < 0) continue
            val cell = cells[idx]
            val tooWide = r.x < cell.x - 3f || r.x + r.w > cell.x + cell.w + 3f
            val tooTall = r.y < cell.y - 3f || r.y + r.h > cell.y + cell.h + 3f
            val locked = cell.locked || block.angle != 0f || tooWide || tooTall
            val joined = if (cell.text.isNotEmpty()) "${cell.text} ${block.text}" else block.text
            cells[idx] = cell.copy(text = joined, ids = cell.ids + block.id, locked = locked)
        }
        return grid.copy(cells = cells)
    }

    data class CellEditResult(val result: Sheet, val error: String, val changes: Int)

    fun editCells(p: Sheet, grid: TableGrid, values: Map<String, String>): CellEditResult {
        var result = p
        var error = ""
        var changes = 0
        for (c in grid.cells) {
            val value = values[c.key] ?: continue
            if (value == c.text || c.locked) continue
            val old = p.blocks.find { it.id in c.ids }
            val neighborCell = grid.cells.find { o ->
                o.col == c.col && o.row > 0 && o.colSpan == c.colSpan && o.ids.size == 1 && !o.locked
            }
            val neighbor = neighborCell?.let { nc -> p.blocks.find { it.id == nc.ids[0] } }
            val inset = minOf(c.h / 10f, 4f, c.w / 8f)
            val w = c.w - inset * 2f
            val h = c.h - inset * 2f
            val base = old ?: LayoutEngine.freshBlock(c.x + inset, c.y + inset).copy(
                size = min(neighbor?.size ?: 11f, max(5f, h / 1.2f)),
                font = neighbor?.font ?: "Arial",
                color = neighbor?.color ?: "#14243C",
                align = neighbor?.align ?: TextAlign.LEFT
            )
            var desired = base.copy(
                w = w,
                fixed = true,
                text = value.trim(),
                x = c.x + inset,
                y = c.y + inset
            )
            val ref = old ?: neighbor
            val refCell = if (old != null) c else neighborCell
            if (ref != null && refCell != null) {
                val left = ref.x - refCell.x
                val right = refCell.x + refCell.w - ref.x - ref.w
                if (ref.align == TextAlign.RIGHT || (left > refCell.w * 0.36f && left > right * 1.5f && right >= -2f)) {
                    desired = desired.copy(
                        align = TextAlign.RIGHT,
                        w = desired.w - max(0f, min(right - inset, w * 0.3f))
                    )
                }
            }
            val minSize = min(6f, base.size)
            var fitted = LayoutEngine.layoutBlock(desired, p)
            fun fits(b: Block) = b.h <= h + 0.1f && b.lines.all { LayoutEngine.widthOf(it, b) <= b.w + 0.1f }
            if (fitted.size > minSize && !fits(fitted)) {
                var lo = (minSize * 4f).toInt()
                var hi = floor(min(fitted.size, 3000f) * 4f).toInt()
                while (lo < hi) {
                    val mid = ceil((lo + hi) / 2.0).toInt()
                    val candidate = LayoutEngine.layoutBlock(desired.copy(size = mid / 4f), p)
                    if (fits(candidate)) lo = mid else hi = mid - 1
                }
                fitted = LayoutEngine.layoutBlock(desired.copy(size = lo / 4f), p)
            }
            if (desired.text.isNotEmpty() && !fits(fitted)) {
                error = "El texto de la fila ${c.row + 1}, columna ${c.col + 1} es demasiado largo. Acórtalo para no invadir otras celdas."
                break
            }
            val finalY = when {
                old != null && c.ids.size == 1 && max(1, old.lines.size) == max(1, fitted.lines.size) &&
                    old.y >= c.y && old.y + fitted.h <= c.y + c.h -> old.y
                else -> c.y + (c.h - fitted.h) / 2f
            }
            fitted = fitted.copy(y = finalY)
            for (id in c.ids) if (id != old?.id) result = LayoutEngine.updateBlock(result, id, null)
            result = when {
                old != null -> LayoutEngine.updateBlock(result, old.id, if (desired.text.isNotEmpty()) { { fitted } } else null)
                desired.text.isNotEmpty() -> result.copy(blocks = result.blocks + fitted.copy(changed = true))
                else -> result
            }
            changes++
        }
        return CellEditResult(result, error, changes)
    }

    fun csv(grid: TableGrid, values: Map<String, String>): String {
        val lines = Array(grid.rows) { Array(grid.cols) { "" } }
        for (c in grid.cells) {
            if (c.row in 0 until grid.rows && c.col in 0 until grid.cols) {
                lines[c.row][c.col] = values[c.key] ?: c.text
            }
        }
        val numFormulaSafe = Regex("^\\s*[=+@-]")
        val pureNum = Regex("^-?\\d+([.,]\\d+)?$")
        return "\uFEFF" + lines.joinToString("\r\n") { row ->
            row.joinToString(";") { s ->
                val raw = if (numFormulaSafe.containsMatchIn(s) && !pureNum.matches(s)) "'$s" else s
                "\"" + raw.replace("\"", "\"\"") + "\""
            }
        }
    }

    /** Heuristic table detector from aligned multi-column text blocks on a page. */
    fun detectTables(page: Sheet): List<TableGrid> {
        val blocks = textBlocks(page).sortedWith(byLine)
        if (blocks.size < 4) return emptyList()
        // Group blocks into horizontal rows based on Y proximity.
        val rowGroups = mutableListOf<MutableList<Block>>()
        for (b in blocks) {
            val match = rowGroups.lastOrNull()?.firstOrNull()
            if (match != null && kotlin.math.abs(b.y - match.y) <= max(4f, min(match.size, b.size) * 0.6f)) {
                rowGroups.last().add(b)
            } else {
                rowGroups.add(mutableListOf(b))
            }
        }
        rowGroups.forEach { it.sortBy { b -> b.x } }
        // Find consecutive rows with >= 2 columns.
        val tables = mutableListOf<TableGrid>()
        var idx = 0
        while (idx < rowGroups.size) {
            if (rowGroups[idx].size < 2) { idx++; continue }
            var end = idx + 1
            while (end < rowGroups.size && rowGroups[end].size >= 2 &&
                (rowGroups[end].first().y - rowGroups[end - 1].first().y) < 42f
            ) {
                end++
            }
            if (end - idx >= 2) {
                val slice = rowGroups.subList(idx, end)
                val allInTable = slice.flatten()
                val minX = allInTable.minOf { it.x } - 4f
                val minY = allInTable.minOf { it.y } - 4f
                val maxX = allInTable.maxOf { it.x + it.w } + 4f
                val maxY = allInTable.maxOf { it.y + it.h } + 4f
                // Determine column boundaries by clustering x centers.
                val colStarts = mutableListOf<Float>()
                for (b in allInTable.sortedBy { it.x }) {
                    val existing = colStarts.indexOfFirst { kotlin.math.abs(it - b.x) < 28f }
                    if (existing < 0) colStarts.add(b.x)
                }
                colStarts.sort()
                if (colStarts.size >= 2) {
                    val xs = colStarts.mapIndexed { c, start ->
                        if (c == 0) minX else (colStarts[c - 1] + start) / 2f
                    } + maxX
                    val ys = slice.mapIndexed { r, grp ->
                        if (r == 0) minY else (slice[r - 1].maxOf { it.y + it.h } + grp.minOf { it.y }) / 2f
                    } + maxY
                    val cells = mutableListOf<TableCell>()
                    for (r in slice.indices) {
                        for (c in colStarts.indices) {
                            cells.add(
                                TableCell(
                                    row = r,
                                    col = c,
                                    x = xs[c],
                                    y = ys[r],
                                    w = max(8f, xs[c + 1] - xs[c]),
                                    h = max(8f, ys[r + 1] - ys[r])
                                )
                            )
                        }
                    }
                    val rawGrid = TableGrid(
                        id = newUid(),
                        method = "text",
                        x = minX,
                        y = minY,
                        w = maxX - minX,
                        h = maxY - minY,
                        rows = slice.size,
                        cols = colStarts.size,
                        cells = cells
                    )
                    tables.add(gridValues(rawGrid, page))
                }
            }
            idx = end
        }
        return tables
    }

    // --- Assistant Text Helpers ---
    fun chunks(pages: List<Sheet>, indices: List<Int>): List<AiSegment> {
        val out = mutableListOf<AiSegment>()
        for (i in indices) {
            val pageNum = i + 1
            val sorted = readingOrder(pages[i])
            var buffer = ""
            for (block in sorted) {
                var s = block.text.trim()
                if (buffer.isNotEmpty() && buffer.length + s.length > 950) {
                    out.add(AiSegment(pageNum, buffer))
                    buffer = ""
                }
                while (s.length > 1150) {
                    val idx = s.lastIndexOf(' ', 1100)
                    val split = if (idx > 400) idx else 1100
                    out.add(AiSegment(pageNum, s.substring(0, split)))
                    s = s.substring(split).trim()
                }
                buffer = if (buffer.isNotEmpty()) "$buffer\n$s" else s
            }
            if (buffer.isNotEmpty()) out.add(AiSegment(pageNum, buffer))
        }
        return out
    }

    data class ContextPacket(val context: String, val partial: Boolean, val parts: List<AiSegment>)

    private fun tokens(s: String): List<String> =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}"), "")
            .lowercase()
            .let { tokenRegex.findAll(it).map { m -> m.value }.toList() }

    fun contextOf(input: List<AiSegment>, budget: Int, question: String = ""): ContextPacket {
        fun join(list: List<AiSegment>) = list.joinToString("\n\n") { "[p. ${it.page}]\n${it.text}" }
        val full = join(input)
        if (full.length <= budget) return ContextPacket(full, false, input)
        if (input.size == 1) return ContextPacket(full.take(budget), true, input)
        val terms = tokens(question).toSet()
        val picked = if (terms.isNotEmpty()) {
            var left = budget
            input.mapIndexed { idx, part ->
                Triple(idx, part, tokens(part.text).toSet().count { it in terms })
            }.sortedByDescending { it.third }.filter { (_, part, _) ->
                val cost = part.text.length + 20
                if (cost > left) false else { left -= cost; true }
            }.sortedBy { it.first }.map { it.second }
        } else {
            val count = min(input.size, max(1, budget / 1200))
            (0 until count).map { i ->
                input[round((i * (input.size - 1)).toFloat() / max(1, count - 1)).toInt()]
            }
        }
        return ContextPacket(join(picked).take(budget), true, picked)
    }

    fun replacedText(t: AiTarget, text: String): String =
        t.before.substring(0, t.start.coerceIn(0, t.before.length)) +
            text +
            t.before.substring(t.end.coerceIn(0, t.before.length))

    fun changedNumbers(before: String, after: String): Boolean {
        val a = digitsRegex.findAll(before).map { it.value }.toList()
        val b = digitsRegex.findAll(after).map { it.value }.toList()
        return a != b
    }

    fun responsePages(text: String, title: String): List<Sheet> {
        val base = Sheet(src = null, w = 595.276f, h = 841.89f, blank = true)
        val box = LayoutEngine.layoutBlock(
            LayoutEngine.freshBlock(45f, 99f).copy(size = 12f, lineHeight = 1.48f, w = 505f, text = text, fixed = true),
            base
        )
        val header = LayoutEngine.layoutBlock(
            LayoutEngine.freshBlock(45f, 44f).copy(size = 21f, bold = true, text = title, w = 505f, color = "#1B4396"),
            base
        )
        return box.lines.chunked(38).map { piece ->
            val body = box.copy(
                id = newUid(),
                lines = piece,
                text = piece.joinToString("\n"),
                h = piece.size * box.size * box.lineHeight
            )
            base.copy(uid = newUid(), blocks = listOf(header.copy(id = newUid()), body))
        }
    }
}
