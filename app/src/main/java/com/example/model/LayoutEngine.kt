package com.example.model

import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin

object LayoutEngine {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun round2(n: Float): Float = round(n * 100f) / 100f
    fun clamp(n: Float, lo: Float, hi: Float): Float = n.coerceIn(lo, hi.coerceAtLeast(lo))

    fun turn(x: Float, y: Float, angleDeg: Float = 0f): Pair<Float, Float> {
        val r = angleDeg * PI / 180.0
        val c = cos(r).toFloat()
        val s = sin(r).toFloat()
        return (x * c - y * s) to (x * s + y * c)
    }

    fun bounds(b: Block): Area {
        val u = turn(b.w, 0f, b.angle)
        val v = turn(0f, b.h, b.angle)
        val x = b.x + min(0f, u.first) + min(0f, v.first)
        val y = b.y + min(0f, u.second) + min(0f, v.second)
        return Area(x, y, abs(u.first) + abs(v.first), abs(u.second) + abs(v.second))
    }

    fun keepOnPage(b: Block, p: Sheet): Block {
        val frame = bounds(b)
        val nx = b.x + clamp(frame.x, 0f, p.w - frame.w) - frame.x
        val ny = b.y + clamp(frame.y, 0f, p.h - frame.h) - frame.y
        return b.copy(x = nx, y = ny)
    }

    fun rotateCenter(b: Block, p: Sheet, angle: Float): Block {
        val first = turn(b.w / 2f, b.h / 2f, b.angle)
        val second = turn(b.w / 2f, b.h / 2f, angle)
        return keepOnPage(
            b.copy(
                angle = angle,
                x = b.x + first.first - second.first,
                y = b.y + first.second - second.second
            ),
            p
        )
    }

    fun freshBlock(x: Float, y: Float): Block = Block(
        id = newUid(),
        kind = BlockKind.TEXT,
        text = "Nuevo texto",
        x = x,
        y = y,
        w = 185f,
        h = 24f,
        font = "Arial",
        size = 18f,
        lineHeight = 1.25f,
        letterSpacing = 0f,
        color = "#1C242C",
        bold = false,
        italic = false,
        underline = false,
        strike = false,
        align = TextAlign.LEFT,
        changed = true
    )

    private fun typefaceFor(font: String, bold: Boolean, italic: Boolean): Typeface {
        val style = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val family = when (font.lowercase()) {
            "times new roman", "georgia", "serif" -> Typeface.SERIF
            "courier new", "monospace" -> Typeface.MONOSPACE
            else -> Typeface.SANS_SERIF
        }
        return Typeface.create(family, style)
    }

    fun widthOf(s: String, b: Block): Float {
        if (s.isEmpty()) return 0f
        synchronized(paint) {
            paint.typeface = typefaceFor(b.font, b.bold, b.italic)
            paint.textSize = 100f
            val measured = paint.measureText(s) * b.size / 100f
            return measured + s.length * b.letterSpacing
        }
    }

    fun layoutBlock(b: Block, p: Sheet, expand: Boolean = false): Block {
        if (b.kind != BlockKind.TEXT) return b
        val normalized = b.text.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ")
        var w = b.w
        if (expand && !b.fixed && b.angle == 0f && !normalized.contains('\n') && b.align == TextAlign.LEFT) {
            val next = p.blocks.filter { a ->
                a.id != b.id && a.kind == BlockKind.TEXT && a.x >= b.x + b.w - 2f &&
                    a.y < b.y + b.h && a.y + a.h > b.y
            }
            val limit = (next.minOfOrNull { it.x - 3f } ?: (p.w - 5f)).coerceAtMost(p.w - 5f) - b.x
            if (limit > w) {
                w = max(w, min(widthOf(normalized, b) + 3f, limit))
            }
        }
        val lines = mutableListOf<String>()
        for (para in normalized.split('\n')) {
            var rest = para
            while (rest.isNotEmpty() && widthOf(rest, b) > w + 0.05f) {
                var lo = 1
                var hi = rest.length
                while (lo < hi) {
                    val mid = ceil((lo + hi) / 2.0).toInt()
                    if (widthOf(rest.substring(0, mid), b) <= w + 0.05f) lo = mid else hi = mid - 1
                }
                var end = rest.lastIndexOf(' ', lo - 1)
                if (end <= 0) end = lo
                lines.add(rest.substring(0, end).trimEnd())
                rest = rest.substring(end).trimStart()
            }
            if (rest.isNotEmpty() || para.isEmpty()) lines.add(rest)
        }
        val h = max(1, lines.size) * b.size * b.lineHeight
        return b.copy(w = w, text = normalized, lines = lines, h = h)
    }

    fun updateBlock(p: Sheet, id: String, transform: ((Block) -> Block)?, expandHint: Boolean = false): Sheet {
        val old = p.blocks.find { it.id == id } ?: return p
        val hidden = if (old.native && !old.changed) p.hidden + id else p.hidden
        val blocks = if (transform != null) {
            p.blocks.map { item ->
                if (item.id != id) item
                else layoutBlock(transform(item).copy(changed = true), p, expandHint)
            }
        } else {
            p.blocks.filterNot { it.id == id }
        }
        return p.copy(blocks = blocks, hidden = hidden)
    }

    fun blockIssue(p: Sheet, b: Block): String {
        if (!b.changed || (b.kind == BlockKind.TEXT && b.text.isBlank())) return ""
        val box = bounds(b)
        if (box.x < -0.1f || box.y < -0.1f || box.x + box.w > p.w + 0.1f || box.y + box.h > p.h + 0.1f) {
            return "El contenido sale de la página."
        }
        if (b.kind == BlockKind.TEXT) {
            val overlaps = p.blocks.any { o ->
                b.id != o.id && o.kind == BlockKind.TEXT &&
                    intersects(box, bounds(o), min(b.size, o.size) * 0.26f)
            }
            if (overlaps) return "El cuadro se cruza con otro texto."
        }
        return ""
    }

    private fun intersects(a: Area, b: Area, tolerance: Float): Boolean =
        min(a.x + a.w, b.x + b.w) - max(a.x, b.x) > 3f &&
            min(a.y + a.h, b.y + b.h) - max(a.y, b.y) > tolerance

    fun fitSuggestion(page: Sheet, box: Block, text: String): Float? {
        if (text.length > 4500) return null
        fun fits(size: Float): Boolean {
            val test = layoutBlock(box.copy(text = text, size = size, changed = true), page)
            return test.h <= box.h + 0.1f &&
                blockIssue(page, test).isEmpty() &&
                test.lines.all { widthOf(it, test) <= box.w + 0.1f }
        }
        if (fits(box.size)) return box.size
        if (box.size <= 7f || !fits(7f)) return null
        var lo = 70
        var hi = floor(box.size * 10f).toInt()
        while (lo < hi) {
            val mid = ceil((lo + hi) / 2.0).toInt()
            if (fits(mid / 10f)) lo = mid else hi = mid - 1
        }
        return lo / 10f
    }

    fun hasDigitalText(p: Sheet): Boolean =
        p.blocks.any { it.kind == BlockKind.TEXT && it.native && !it.ocr }

    fun hasNewImage(p: Sheet): Boolean =
        p.blocks.any { it.kind == BlockKind.IMAGE && !it.embedded } || imageEdits(p).isNotEmpty()

    fun imageEdits(p: Sheet): List<Pair<String, Area?>> {
        val byId = p.blocks.filter { it.embedded }.associateBy { it.id }
        return p.images.mapNotNull { img ->
            val b = byId[img.id]
            when {
                b == null -> img.id to null
                b.changed -> img.id to Area(b.x, b.y, b.w, b.h)
                else -> null
            }
        }
    }

    fun scanCandidate(p: Sheet): Boolean =
        p.ocr == null &&
            p.fields.isEmpty() &&
            p.blocks.none { it.native } &&
            p.hidden.isEmpty() &&
            (hasNewImage(p) || (p.src != null && (!p.blank || p.hasImages)))

    fun parsePageRange(range: String, count: Int): List<Int> {
        if (count <= 0) return emptyList()
        if (range.isBlank()) return (0 until count).toList()
        val set = linkedSetOf<Int>()
        val partRegex = Regex("^\\s*(\\d+)(?:\\s*-\\s*(\\d+))?\\s*$")
        for (part in range.split(',')) {
            val match = partRegex.find(part) ?: return emptyList()
            val a = match.groupValues[1].toIntOrNull() ?: return emptyList()
            val b = match.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: a
            if (a < 1 || b > count || b < a) return emptyList()
            for (idx in a..b) set.add(idx - 1)
        }
        return set.toList()
    }

    fun parseColor(hex: String, fallback: Int = 0xFF1C242C.toInt()): Int = try {
        android.graphics.Color.parseColor(hex)
    } catch (_: Exception) {
        fallback
    }

    fun formatBytes(bytes: Long): String =
        if (bytes > 1_048_576L) String.format(java.util.Locale("es"), "%.2f MB", bytes / 1_048_576.0)
        else "${ceil(bytes / 1024.0).toInt().coerceAtLeast(1)} KB"
}
