package com.example.engine

import com.example.model.Block
import com.example.model.BlockKind
import com.example.model.Doc
import com.example.model.FieldKind
import com.example.model.PdfField
import com.example.model.Sheet
import com.example.model.TextAlign
import com.example.model.newUid
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

object ProjectCodec {
    private const val MAGIC = "PLIEGO-1\n"

    fun encode(doc: Doc, pages: List<Sheet>, pdfBytes: ByteArray): ByteArray {
        if (doc.isProtected) {
            throw IllegalStateException(
                "El formato de proyecto guarda el texto sin cifrar. Para este documento protegido, usa Exportar PDF para conservar la contraseña."
            )
        }
        val root = JSONObject().apply {
            put("name", doc.name)
            put("pages", JSONArray().apply {
                pages.forEach { put(encodeSheet(it)) }
            })
        }
        val meta = root.toString().toByteArray(Charsets.UTF_8)
        val header = (MAGIC + meta.size.toString().padStart(10, '0')).toByteArray(Charsets.UTF_8)
        return ByteArrayOutputStream().apply {
            write(header)
            write(meta)
            write(pdfBytes)
        }.toByteArray()
    }

    data class DecodedProject(val name: String, val pages: List<Sheet>, val pdfBytes: ByteArray)

    fun decode(bytes: ByteArray): DecodedProject {
        val start = MAGIC.length + 10
        if (bytes.size <= start) throw IllegalArgumentException("El archivo de proyecto no es válido.")
        val header = String(bytes, 0, start, Charsets.UTF_8)
        if (!header.startsWith(MAGIC)) throw IllegalArgumentException("El archivo de proyecto no es válido.")
        val len = header.substring(MAGIC.length).toIntOrNull()
            ?: throw IllegalArgumentException("El archivo de proyecto no es válido.")
        if (len < 1 || len > bytes.size - start) throw IllegalArgumentException("Proyecto incompleto.")
        val meta = JSONObject(String(bytes, start, len, Charsets.UTF_8))
        val name = meta.optString("name", "Proyecto.pdf")
        val arr = meta.optJSONArray("pages") ?: throw IllegalArgumentException("Proyecto incompleto.")
        val pages = (0 until arr.length()).map { decodeSheet(arr.getJSONObject(it)) }
        val pdfBytes = bytes.copyOfRange(start + len, bytes.size)
        return DecodedProject(name, pages, pdfBytes)
    }

    private fun encodeSheet(s: Sheet): JSONObject = JSONObject().apply {
        put("uid", s.uid)
        put("src", s.src ?: JSONObject.NULL)
        put("w", s.w.toDouble())
        put("h", s.h.toDouble())
        put("blank", s.blank)
        s.ocr?.let { put("ocr", it) }
        s.ocrMode?.let { put("ocrMode", it) }
        put("hidden", JSONArray(s.hidden.toList()))
        s.order?.let { put("order", JSONArray(it)) }
        put("blocks", JSONArray().apply { s.blocks.forEach { put(encodeBlock(it)) } })
        put("fieldUpdates", JSONObject().apply { s.fieldUpdates.forEach { (k, v) -> put(k, v) } })
        put("newFields", JSONArray().apply { s.newFields.forEach { put(encodeField(it)) } })
    }

    private fun decodeSheet(o: JSONObject): Sheet {
        val hiddenArr = o.optJSONArray("hidden") ?: JSONArray()
        val hidden = (0 until hiddenArr.length()).map { hiddenArr.getString(it) }.toSet()
        val orderArr = o.optJSONArray("order")
        val order = orderArr?.let { a -> (0 until a.length()).map { a.getString(it) } }
        val blocksArr = o.optJSONArray("blocks") ?: JSONArray()
        val blocks = (0 until blocksArr.length()).map { decodeBlock(blocksArr.getJSONObject(it)) }
        val fuObj = o.optJSONObject("fieldUpdates") ?: JSONObject()
        val fu = fuObj.keys().asSequence().associateWith { fuObj.getString(it) }
        val nfArr = o.optJSONArray("newFields") ?: JSONArray()
        val nf = (0 until nfArr.length()).map { decodeField(nfArr.getJSONObject(it)) }
        return Sheet(
            uid = o.optString("uid", newUid()),
            src = if (o.isNull("src")) null else o.getInt("src"),
            w = o.optDouble("w", 595.276).toFloat(),
            h = o.optDouble("h", 841.89).toFloat(),
            blocks = blocks,
            hidden = hidden,
            blank = o.optBoolean("blank", false),
            ocr = o.optString("ocr").takeIf { it.isNotEmpty() },
            ocrMode = o.optString("ocrMode").takeIf { it.isNotEmpty() },
            fieldUpdates = fu,
            newFields = nf,
            order = order
        )
    }

    private fun encodeBlock(b: Block): JSONObject = JSONObject().apply {
        put("id", b.id)
        put("kind", b.kind.name.lowercase())
        put("x", b.x.toDouble())
        put("y", b.y.toDouble())
        put("w", b.w.toDouble())
        put("h", b.h.toDouble())
        put("angle", b.angle.toDouble())
        put("font", b.font)
        put("size", b.size.toDouble())
        put("lineHeight", b.lineHeight.toDouble())
        put("letterSpacing", b.letterSpacing.toDouble())
        put("color", b.color)
        put("bold", b.bold)
        put("italic", b.italic)
        put("underline", b.underline)
        put("strike", b.strike)
        put("align", b.align.name.lowercase())
        put("text", b.text)
        b.imageBytesBase64?.let { put("imageBytesBase64", it) }
        b.imageMime?.let { put("imageMime", it) }
        put("embedded", b.embedded)
        b.originalFont?.let { put("originalFont", it) }
        put("ocr", b.ocr)
        put("native", b.native)
        put("changed", b.changed)
        put("fixed", b.fixed)
    }

    private fun decodeBlock(o: JSONObject): Block = Block(
        id = o.optString("id", newUid()),
        kind = when (o.optString("kind")) {
            "image" -> BlockKind.IMAGE
            "mark" -> BlockKind.MARK
            else -> BlockKind.TEXT
        },
        x = o.optDouble("x", 0.0).toFloat(),
        y = o.optDouble("y", 0.0).toFloat(),
        w = o.optDouble("w", 100.0).toFloat(),
        h = o.optDouble("h", 24.0).toFloat(),
        angle = o.optDouble("angle", 0.0).toFloat(),
        font = o.optString("font", "Arial"),
        size = o.optDouble("size", 14.0).toFloat(),
        lineHeight = o.optDouble("lineHeight", 1.25).toFloat(),
        letterSpacing = o.optDouble("letterSpacing", 0.0).toFloat(),
        color = o.optString("color", "#1C242C"),
        bold = o.optBoolean("bold", false),
        italic = o.optBoolean("italic", false),
        underline = o.optBoolean("underline", false),
        strike = o.optBoolean("strike", false),
        align = when (o.optString("align")) {
            "center" -> TextAlign.CENTER
            "right" -> TextAlign.RIGHT
            "justify" -> TextAlign.JUSTIFY
            else -> TextAlign.LEFT
        },
        text = o.optString("text", ""),
        imageBytesBase64 = o.optString("imageBytesBase64").takeIf { it.isNotEmpty() },
        imageMime = o.optString("imageMime").takeIf { it.isNotEmpty() },
        embedded = o.optBoolean("embedded", false),
        originalFont = o.optString("originalFont").takeIf { it.isNotEmpty() },
        ocr = o.optBoolean("ocr", false),
        native = o.optBoolean("native", false),
        changed = o.optBoolean("changed", false),
        fixed = o.optBoolean("fixed", false)
    )

    private fun encodeField(f: PdfField): JSONObject = JSONObject().apply {
        put("id", f.id)
        put("name", f.name)
        put("label", f.label)
        put("kind", f.kind.name.lowercase())
        put("x", f.x.toDouble())
        put("y", f.y.toDouble())
        put("w", f.w.toDouble())
        put("h", f.h.toDouble())
        put("value", f.value)
        put("required", f.required)
        put("multiline", f.multiline)
    }

    private fun decodeField(o: JSONObject): PdfField = PdfField(
        id = o.optString("id", newUid()),
        name = o.optString("name", "Campo"),
        label = o.optString("label", o.optString("name", "Campo")),
        kind = when (o.optString("kind")) {
            "checkbox" -> FieldKind.CHECKBOX
            else -> FieldKind.TEXT
        },
        x = o.optDouble("x", 0.0).toFloat(),
        y = o.optDouble("y", 0.0).toFloat(),
        w = o.optDouble("w", 120.0).toFloat(),
        h = o.optDouble("h", 24.0).toFloat(),
        value = o.optString("value", ""),
        required = o.optBoolean("required", false),
        multiline = o.optBoolean("multiline", false),
        options = if (o.optString("kind") == "checkbox") listOf("Off", "Yes") else emptyList()
    )
}
