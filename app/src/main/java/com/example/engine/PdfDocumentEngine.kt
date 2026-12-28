package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Base64
import com.example.model.Area
import com.example.model.Block
import com.example.model.BlockKind
import com.example.model.DiffPage
import com.example.model.DiffReport
import com.example.model.Doc
import com.example.model.EmbeddedImageInfo
import com.example.model.FieldKind
import com.example.model.FieldOptionBox
import com.example.model.LayoutEngine
import com.example.model.PdfField
import com.example.model.SUPPORTED_FONTS
import com.example.model.Sheet
import com.example.model.TextAlign
import com.example.model.newUid
import com.tom_roush.pdfbox.contentstream.PDFGraphicsStreamEngine
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDColor
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceRGB
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDComboBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDListBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDRadioButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import com.tom_roush.pdfbox.util.Matrix
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class PasswordRequiredException(message: String) : Exception(message)

class PdfSession(
    val key: String,
    val bytes: ByteArray,
    val password: String,
    val name: String,
    val renderFile: File
) {
    val renderLock = Any()
    private var renderer: PdfRenderer? = null
    private var pfd: ParcelFileDescriptor? = null

    fun renderPage(pageIndex: Int, targetWidthPx: Int): Bitmap? = synchronized(renderLock) {
        if (!renderFile.exists()) return null
        if (renderer == null) {
            pfd = ParcelFileDescriptor.open(renderFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd!!)
        }
        val r = renderer ?: return null
        if (pageIndex < 0 || pageIndex >= r.pageCount) return null
        val page = r.openPage(pageIndex)
        try {
            val aspect = if (page.width > 0) page.height.toFloat() / page.width.toFloat() else 1.414f
            val w = targetWidthPx.coerceIn(48, 2200)
            val h = (w * aspect).roundToInt().coerceIn(48, 3000)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bitmap
        } finally {
            page.close()
        }
    }

    fun close() = synchronized(renderLock) {
        try { renderer?.close() } catch (_: Exception) {}
        try { pfd?.close() } catch (_: Exception) {}
        renderer = null
        pfd = null
        try { renderFile.delete() } catch (_: Exception) {}
    }
}

class PdfDocumentEngine(private val context: Context) {
    private val sessions = ConcurrentHashMap<String, PdfSession>()

    fun getSession(key: String): PdfSession? = sessions[key]

    fun closeSession(key: String) {
        sessions.remove(key)?.close()
    }

    fun closeAll() {
        sessions.values.forEach { it.close() }
        sessions.clear()
    }

    fun createBlankPdfBytes(w: Float = 595.276f, h: Float = 841.89f): ByteArray {
        PDDocument().use { doc ->
            doc.addPage(PDPage(PDRectangle(w, h)))
            return ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
        }
    }

    fun openAsset(assetName: String, displayName: String, demo: Boolean = false): Doc {
        val bytes = context.assets.open(assetName).use { it.readBytes() }
        return registerPdf(bytes, displayName, "", demo)
    }

    fun registerPdf(bytes: ByteArray, name: String, password: String = "", demo: Boolean = false): Doc {
        val header = String(bytes, 0, min(bytes.size, 1024), Charsets.ISO_8859_1)
        if (!header.contains("%PDF-")) {
            throw IllegalArgumentException("Selecciona un archivo PDF válido.")
        }
        val pdDoc = try {
            PDDocument.load(bytes, password)
        } catch (_: InvalidPasswordException) {
            throw PasswordRequiredException(
                if (password.isEmpty()) "Este PDF requiere una contraseña para abrirse."
                else "La contraseña no es correcta."
            )
        }
        pdDoc.use { doc ->
            if (doc.numberOfPages <= 0) throw IllegalArgumentException("El PDF no tiene páginas.")
            val isProtected = doc.isEncrypted
            // Save an unencrypted temp file for Android PdfRenderer if the PDF is encrypted.
            val renderFile = File(context.cacheDir, "render_${newUid()}.pdf")
            if (isProtected) {
                doc.isAllSecurityToBeRemoved = true
                FileOutputStream(renderFile).use { doc.save(it) }
            } else {
                FileOutputStream(renderFile).use { it.write(bytes) }
            }
            val key = newUid()
            val sheets = mutableListOf<Sheet>()
            for (src in 0 until doc.numberOfPages) {
                val page = doc.getPage(src)
                val box = page.cropBox ?: page.mediaBox
                val rot = ((page.rotation % 360) + 360) % 360
                val pw = if (rot == 90 || rot == 270) box.height else box.width
                val ph = if (rot == 90 || rot == 270) box.width else box.height
                val textBlocks = extractTextBlocks(doc, src, pw, ph)
                val images = extractImages(page, pw, ph)
                val fields = extractFields(doc, page, src, pw, ph)
                val imageBlocks = images.map { img ->
                    LayoutEngine.freshBlock(img.x, img.y).copy(
                        id = img.id,
                        kind = BlockKind.IMAGE,
                        w = img.w,
                        h = img.h,
                        embedded = true,
                        text = "",
                        changed = false
                    )
                }
                sheets.add(
                    Sheet(
                        uid = newUid(),
                        src = src,
                        w = pw,
                        h = ph,
                        blocks = imageBlocks + textBlocks,
                        hidden = emptySet(),
                        blank = textBlocks.isEmpty() && images.isEmpty() && fields.isEmpty(),
                        hasImages = images.isNotEmpty(),
                        images = images,
                        fields = fields
                    )
                )
            }
            sessions[key] = PdfSession(key, bytes, password, name, renderFile)
            return Doc(
                name = name,
                key = key,
                pages = sheets,
                fonts = SUPPORTED_FONTS,
                isProtected = isProtected,
                bytesCount = bytes.size.toLong(),
                demo = demo,
                sourcePages = sheets,
                password = password
            )
        }
    }

    private fun extractTextBlocks(doc: PDDocument, pageIndex: Int, pageW: Float, pageH: Float): List<Block> {
        val rawLines = mutableListOf<Block>()
        val stripper = object : PDFTextStripper() {
            init {
                startPage = pageIndex + 1
                endPage = pageIndex + 1
                sortByPosition = true
            }

            override fun writeString(text: String, textPositions: MutableList<TextPosition>) {
                val clean = text.trim()
                if (clean.isEmpty() || textPositions.isEmpty()) return
                val first = textPositions.first()
                val minX = textPositions.minOf { it.xDirAdj }
                val maxX = textPositions.maxOf { it.xDirAdj + it.widthDirAdj }
                val minY = textPositions.minOf { it.yDirAdj - it.heightDir }
                val maxY = textPositions.maxOf { it.yDirAdj }
                val avgSize = textPositions.map { it.fontSizeInPt }.average().toFloat().coerceIn(4f, 140f)
                val fontName = first.font?.name ?: "Helvetica"
                val cleanFont = fontName.substringAfter('+').lowercase()
                val bold = cleanFont.contains("bold") || cleanFont.contains("black") || cleanFont.contains("heavy") ||
                    (first.font?.fontDescriptor?.fontWeight ?: 400f) >= 600f
                val italic = cleanFont.contains("italic") || cleanFont.contains("oblique")
                val mappedFont = when {
                    cleanFont.contains("courier") || cleanFont.contains("mono") -> "Courier New"
                    cleanFont.contains("times") -> "Times New Roman"
                    cleanFont.contains("georgia") || cleanFont.contains("serif") -> "Georgia"
                    cleanFont.contains("inter") -> "Inter"
                    else -> "Arial"
                }
                val x = minX.coerceIn(0f, pageW)
                val y = (minY - avgSize * 0.12f).coerceIn(0f, pageH)
                val w = max(12f, (maxX - minX) + avgSize * 0.3f).coerceAtMost(pageW - x)
                val h = max(avgSize * 1.15f, maxY - minY + avgSize * 0.2f)
                rawLines.add(
                    Block(
                        id = newUid(),
                        kind = BlockKind.TEXT,
                        x = x,
                        y = y,
                        w = w,
                        h = h,
                        font = mappedFont,
                        size = LayoutEngine.round2(avgSize),
                        lineHeight = 1.25f,
                        color = "#1C242C",
                        bold = bold,
                        italic = italic,
                        text = clean,
                        lines = listOf(clean),
                        originalFont = fontName,
                        native = true,
                        changed = false
                    )
                )
            }
        }
        try {
            stripper.getText(doc)
        } catch (_: Exception) {
            return emptyList()
        }
        // Merge vertically close lines that share column/style into paragraphs for smoother editing.
        val merged = mutableListOf<Block>()
        for (line in rawLines.sortedWith(compareBy({ it.y }, { it.x }))) {
            val prev = merged.lastOrNull()
            if (prev != null &&
                abs(prev.x - line.x) < 10f &&
                abs(prev.size - line.size) < 1.2f &&
                prev.bold == line.bold &&
                prev.italic == line.italic &&
                line.y - (prev.y + prev.h) in (-4f)..(prev.size * 0.65f) &&
                abs(prev.w - line.w) < max(prev.w, line.w) * 0.55f &&
                prev.text.length < 400 &&
                !line.text.startsWith("•")
            ) {
                val combined = prev.text + "\n" + line.text
                val newW = max(prev.w, line.w)
                val newH = (line.y + line.h) - prev.y
                merged[merged.lastIndex] = prev.copy(
                    text = combined,
                    lines = prev.lines + line.text,
                    w = newW,
                    h = max(prev.h + line.h, newH)
                )
            } else {
                merged.add(line)
            }
        }
        return merged
    }

    private fun extractImages(page: PDPage, pageW: Float, pageH: Float): List<EmbeddedImageInfo> {
        val found = mutableListOf<EmbeddedImageInfo>()
        try {
            val engine = object : PDFGraphicsStreamEngine(page) {
                override fun appendRectangle(p0: android.graphics.PointF, p1: android.graphics.PointF, p2: android.graphics.PointF, p3: android.graphics.PointF) {}
                override fun drawImage(pdImage: com.tom_roush.pdfbox.pdmodel.graphics.image.PDImage) {
                    val ctm: Matrix = graphicsState.currentTransformationMatrix
                    val iw = abs(ctm.scalingFactorX)
                    val ih = abs(ctm.scalingFactorY)
                    if (iw < 14f || ih < 14f) return
                    val x = ctm.translateX.coerceIn(0f, pageW)
                    val yPdf = ctm.translateY
                    val y = (pageH - yPdf - ih).coerceIn(0f, pageH)
                    found.add(
                        EmbeddedImageInfo(
                            id = newUid(),
                            x = x,
                            y = y,
                            w = iw.coerceAtMost(pageW - x),
                            h = ih.coerceAtMost(pageH - y),
                            pixelW = pdImage.width,
                            pixelH = pdImage.height
                        )
                    )
                }
                override fun clip(windingRule: android.graphics.Path.FillType) {}
                override fun moveTo(x: Float, y: Float) {}
                override fun lineTo(x: Float, y: Float) {}
                override fun curveTo(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {}
                override fun getCurrentPoint(): android.graphics.PointF = android.graphics.PointF(0f, 0f)
                override fun closePath() {}
                override fun endPath() {}
                override fun strokePath() {}
                override fun fillPath(windingRule: android.graphics.Path.FillType) {}
                override fun fillAndStrokePath(windingRule: android.graphics.Path.FillType) {}
                override fun shadingFill(shadingName: COSName) {}
            }
            engine.processPage(page)
        } catch (_: Exception) {
        }
        return found.take(30)
    }

    private fun extractFields(doc: PDDocument, page: PDPage, pageIndex: Int, pageW: Float, pageH: Float): List<PdfField> {
        val acroForm = doc.documentCatalog.acroForm ?: return emptyList()
        val widgets = try { page.annotations.filterIsInstance<PDAnnotationWidget>() } catch (_: Exception) { return emptyList() }
        if (widgets.isEmpty()) return emptyList()
        val result = linkedMapOf<String, PdfField>()
        for (widget in widgets) {
            val rect = widget.rectangle ?: continue
            val parentDict = widget.cosObject.getDictionaryObject(COSName.PARENT) as? com.tom_roush.pdfbox.cos.COSDictionary
            val field: PDField = acroForm.fields.find { f ->
                f.widgets.any { it.cosObject === widget.cosObject } ||
                    f.fullyQualifiedName == parentDict?.getString(COSName.T)
            } ?: continue
            val name = field.fullyQualifiedName ?: continue
            val kind = when (field) {
                is PDTextField -> if (field.isPassword) FieldKind.UNSUPPORTED else FieldKind.TEXT
                is PDCheckBox -> FieldKind.CHECKBOX
                is PDRadioButton -> FieldKind.RADIO
                is PDComboBox -> FieldKind.COMBO
                is PDListBox -> FieldKind.LIST
                else -> FieldKind.UNSUPPORTED
            }
            val x = rect.lowerLeftX.coerceIn(0f, pageW)
            val y = (pageH - rect.upperRightY).coerceIn(0f, pageH)
            val w = max(8f, rect.width)
            val h = max(8f, rect.height)
            val options = when (field) {
                is PDComboBox -> field.options ?: emptyList()
                is PDListBox -> field.options ?: emptyList()
                is PDRadioButton -> field.onValues?.toList() ?: emptyList()
                is PDCheckBox -> listOf("Off", field.onValue ?: "Yes")
                else -> emptyList()
            }
            val value = when (field) {
                is PDCheckBox -> if (field.isChecked) (field.onValue ?: "Yes") else "Off"
                else -> field.valueAsString ?: ""
            }
            val optBox = FieldOptionBox(x, y, w, h, if (field is PDRadioButton) widget.appearanceState?.name ?: "" else "")
            val existing = result[name]
            if (existing != null) {
                result[name] = existing.copy(boxes = existing.boxes + optBox)
            } else {
                result[name] = PdfField(
                    id = "field:$name",
                    name = name,
                    label = field.alternateFieldName?.takeIf { it.isNotBlank() } ?: name,
                    kind = kind,
                    x = x,
                    y = y,
                    w = w,
                    h = h,
                    value = value,
                    options = options,
                    readOnly = field.isReadOnly || kind == FieldKind.UNSUPPORTED,
                    required = field.isRequired,
                    multiline = (field as? PDTextField)?.isMultiline ?: false,
                    editable = (field as? PDComboBox)?.isEdit ?: false,
                    maxLength = (field as? PDTextField)?.maxLen?.coerceAtLeast(0) ?: 0,
                    reason = if (kind == FieldKind.UNSUPPORTED) "Este tipo de campo requiere otro lector de PDF." else "",
                    boxes = listOf(optBox)
                )
            }
        }
        return result.values.toList()
    }

    fun renderPageBitmap(sessionKey: String, pageIndex: Int, targetWidthPx: Int): Bitmap? {
        return sessions[sessionKey]?.renderPage(pageIndex, targetWidthPx)
    }

    fun exportPdfBytes(sessionKey: String, pages: List<Sheet>): ByteArray {
        val session = sessions[sessionKey] ?: throw IllegalStateException("Vuelve a abrir el documento para continuar.")
        val srcDoc = PDDocument.load(session.bytes, session.password)
        val outDoc = PDDocument()
        srcDoc.use { source ->
            outDoc.use { target ->
                for (sheet in pages) {
                    val pdPage = if (sheet.src != null && sheet.src in 0 until source.numberOfPages) {
                        target.importPage(source.getPage(sheet.src))
                    } else {
                        PDPage(PDRectangle(sheet.w, sheet.h)).also { target.addPage(it) }
                    }
                    applySheetEdits(target, pdPage, sheet, source, session)
                }
                val os = ByteArrayOutputStream()
                target.save(os)
                return os.toByteArray()
            }
        }
    }

    private fun applySheetEdits(
        doc: PDDocument,
        page: PDPage,
        sheet: Sheet,
        sourceDoc: PDDocument,
        session: PdfSession
    ) {
        val pageH = sheet.h
        // Apply AcroForm updates if present.
        if (sheet.fieldUpdates.isNotEmpty() || sheet.newFields.isNotEmpty()) {
            applyFieldsToPage(doc, page, sheet)
        }
        val origSheet = sheet.src?.let { idx ->
            if (idx in 0 until sourceDoc.numberOfPages) null else null
        }
        val hiddenNativeBlocks = sheet.hidden.mapNotNull { id ->
            sheet.blocks.find { it.id == id && it.native }
        }
        val editedImageIds = LayoutEngine.imageEdits(sheet)
        val drawnBlocks = sheet.blocks.filter { it.changed && !it.embedded }
        if (hiddenNativeBlocks.isEmpty() && editedImageIds.isEmpty() && drawnBlocks.isEmpty()) return

        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
            // 1. Cover removed/edited native text & moved/deleted embedded images with white mask.
            val masks = mutableListOf<Area>()
            for (hBlock in hiddenNativeBlocks) {
                masks.add(Area(hBlock.x - 1f, hBlock.y - 1f, hBlock.w + 2f, hBlock.h + 2f))
            }
            for ((imgId, _) in editedImageIds) {
                sheet.images.find { it.id == imgId }?.let { orig ->
                    masks.add(Area(orig.x, orig.y, orig.w, orig.h))
                }
            }
            if (masks.isNotEmpty()) {
                cs.setNonStrokingColor(255f / 255f, 255f / 255f, 255f / 255f)
                for (m in masks) {
                    cs.addRect(m.x, pageH - m.y - m.h, m.w, m.h)
                    cs.fill()
                }
            }

            // 2. Draw highlights (mark) first.
            for (b in drawnBlocks.filter { it.kind == BlockKind.MARK }) {
                val c = LayoutEngine.parseColor(b.color, 0xFFFFE234.toInt())
                cs.saveGraphicsState()
                val gs = PDExtendedGraphicsState()
                gs.nonStrokingAlphaConstant = 0.38f
                cs.setGraphicsStateParameters(gs)
                cs.setNonStrokingColor(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
                cs.addRect(b.x, pageH - b.y - b.h, b.w, b.h)
                cs.fill()
                cs.restoreGraphicsState()
            }

            // 3. Draw inserted images.
            for (b in drawnBlocks.filter { it.kind == BlockKind.IMAGE && !it.imageBytesBase64.isNullOrEmpty() }) {
                try {
                    val raw = Base64.decode(b.imageBytesBase64, Base64.DEFAULT)
                    val pdImg: PDImageXObject = if (b.imageMime == "image/jpeg") {
                        JPEGFactory.createFromByteArray(doc, raw)
                    } else {
                        val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size)
                        LosslessFactory.createFromImage(doc, bmp).also { bmp?.recycle() }
                    }
                    cs.drawImage(pdImg, b.x, pageH - b.y - b.h, b.w, b.h)
                } catch (_: Exception) {
                }
            }

            // 4. Draw text blocks.
            for (b in drawnBlocks.filter { it.kind == BlockKind.TEXT && it.text.isNotEmpty() }) {
                val pdFont = resolvePdfFont(b.font, b.bold, b.italic)
                val c = LayoutEngine.parseColor(b.color)
                cs.saveGraphicsState()
                if (b.opacity < 0.99f) {
                    val gs = PDExtendedGraphicsState()
                    gs.nonStrokingAlphaConstant = b.opacity.coerceIn(0.05f, 1f)
                    cs.setGraphicsStateParameters(gs)
                }
                cs.setNonStrokingColor(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
                cs.setStrokingColor(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
                val lines = b.lines.ifEmpty { b.text.split('\n') }
                lines.forEachIndexed { lineIdx, rawLine ->
                    val safeLine = sanitizeWinAnsi(rawLine)
                    if (safeLine.isEmpty()) return@forEachIndexed
                    val lineW = try {
                        pdFont.getStringWidth(safeLine) / 1000f * b.size
                    } catch (_: Exception) {
                        LayoutEngine.widthOf(safeLine, b)
                    }
                    val offsetX = when (b.align) {
                        TextAlign.CENTER -> (b.w - lineW) / 2f
                        TextAlign.RIGHT -> b.w - lineW
                        else -> 0f
                    }
                    val baselineY = pageH - (b.y + lineIdx * b.size * b.lineHeight + b.size * 0.88f)
                    val tx = b.x + offsetX
                    cs.beginText()
                    cs.setFont(pdFont, b.size)
                    if (b.angle != 0f) {
                        val rad = Math.toRadians(-b.angle.toDouble())
                        cs.setTextMatrix(Matrix.getRotateInstance(rad, tx, baselineY))
                    } else {
                        cs.newLineAtOffset(tx, baselineY)
                    }
                    try { cs.showText(safeLine) } catch (_: Exception) {}
                    cs.endText()
                    if (b.underline) {
                        cs.setLineWidth(max(0.5f, b.size * 0.06f))
                        cs.moveTo(tx, baselineY - b.size * 0.14f)
                        cs.lineTo(tx + lineW, baselineY - b.size * 0.14f)
                        cs.stroke()
                    }
                    if (b.strike) {
                        cs.setLineWidth(max(0.5f, b.size * 0.06f))
                        cs.moveTo(tx, baselineY + b.size * 0.28f)
                        cs.lineTo(tx + lineW, baselineY + b.size * 0.28f)
                        cs.stroke()
                    }
                }
                cs.restoreGraphicsState()
            }
        }
    }

    private fun applyFieldsToPage(doc: PDDocument, page: PDPage, sheet: Sheet) {
        val acroForm = doc.documentCatalog.acroForm ?: PDAcroForm(doc).also {
            doc.documentCatalog.acroForm = it
        }
        val pageH = sheet.h
        // Update existing fields
        for ((fieldId, value) in sheet.fieldUpdates) {
            val name = fieldId.removePrefix("field:")
            val field = acroForm.getField(name) ?: continue
            if (field.isReadOnly) continue
            try {
                when (field) {
                    is PDCheckBox -> if (value.isNotEmpty() && value != "Off") field.check() else field.unCheck()
                    else -> field.setValue(value)
                }
            } catch (_: Exception) {
            }
        }
        // Add newly drawn fields
        for (nf in sheet.newFields) {
            try {
                val rect = PDRectangle(nf.x, pageH - nf.y - nf.h, nf.w, nf.h)
                val border = PDBorderStyleDictionary().apply { width = 1f; style = PDBorderStyleDictionary.STYLE_SOLID }
                if (nf.kind == FieldKind.CHECKBOX) {
                    val cb = PDCheckBox(acroForm).apply {
                        partialName = nf.name
                        alternateFieldName = nf.label
                        isRequired = nf.required
                    }
                    val widget = cb.widgets.first()
                    widget.rectangle = rect
                    widget.page = page
                    widget.borderStyle = border
                    page.annotations.add(widget)
                    acroForm.fields.add(cb)
                    if (nf.value.isNotEmpty() && nf.value != "Off") cb.check()
                } else {
                    val tf = PDTextField(acroForm).apply {
                        partialName = nf.name
                        alternateFieldName = nf.label
                        isRequired = nf.required
                        isMultiline = nf.multiline
                        defaultAppearance = "/Helv 11 Tf 0 g"
                    }
                    val widget = tf.widgets.first()
                    widget.rectangle = rect
                    widget.page = page
                    widget.borderStyle = border
                    page.annotations.add(widget)
                    acroForm.fields.add(tf)
                    tf.setValue(nf.value)
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun resolvePdfFont(font: String, bold: Boolean, italic: Boolean): PDType1Font =
        when (font.lowercase()) {
            "times new roman", "georgia", "serif" -> when {
                bold && italic -> PDType1Font.TIMES_BOLD_ITALIC
                bold -> PDType1Font.TIMES_BOLD
                italic -> PDType1Font.TIMES_ITALIC
                else -> PDType1Font.TIMES_ROMAN
            }
            "courier new", "monospace" -> when {
                bold && italic -> PDType1Font.COURIER_BOLD_OBLIQUE
                bold -> PDType1Font.COURIER_BOLD
                italic -> PDType1Font.COURIER_OBLIQUE
                else -> PDType1Font.COURIER
            }
            else -> when {
                bold && italic -> PDType1Font.HELVETICA_BOLD_OBLIQUE
                bold -> PDType1Font.HELVETICA_BOLD
                italic -> PDType1Font.HELVETICA_OBLIQUE
                else -> PDType1Font.HELVETICA
            }
        }

    private fun sanitizeWinAnsi(text: String): String =
        buildString(text.length) {
            for (ch in text) {
                when {
                    ch in ' '..'~' || ch.code in 0xA0..0xFF -> append(ch)
                    ch == '•' || ch == '·' -> append('-')
                    ch == '–' || ch == '—' -> append('-')
                    ch == '“' || ch == '”' -> append('"')
                    ch == '‘' || ch == '’' -> append('\'')
                    ch == '…' -> append("...")
                    ch == '€' -> append("EUR")
                    else -> append('?')
                }
            }
        }

    // --- PDF Tools ---

    fun mergePdf(baseBytes: ByteArray, basePass: String, extraBytes: ByteArray): ByteArray {
        PDDocument.load(baseBytes, basePass).use { base ->
            PDDocument.load(extraBytes).use { extra ->
                for (i in 0 until extra.numberOfPages) {
                    base.importPage(extra.getPage(i))
                }
                return ByteArrayOutputStream().also { base.save(it) }.toByteArray()
            }
        }
    }

    fun extractPages(baseBytes: ByteArray, basePass: String, indices: List<Int>): ByteArray {
        require(indices.isNotEmpty()) { "Indica un intervalo válido, por ejemplo 1-3, 5." }
        PDDocument.load(baseBytes, basePass).use { base ->
            PDDocument().use { out ->
                indices.forEach { idx ->
                    if (idx in 0 until base.numberOfPages) out.importPage(base.getPage(idx))
                }
                return ByteArrayOutputStream().also { out.save(it) }.toByteArray()
            }
        }
    }

    fun rotatePages(baseBytes: ByteArray, basePass: String, indices: List<Int>, degrees: Int): ByteArray {
        PDDocument.load(baseBytes, basePass).use { doc ->
            indices.forEach { idx ->
                if (idx in 0 until doc.numberOfPages) {
                    val p = doc.getPage(idx)
                    p.rotation = ((p.rotation + degrees) % 360 + 360) % 360
                }
            }
            return ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
        }
    }

    fun numberPages(
        baseBytes: ByteArray,
        basePass: String,
        indices: List<Int>,
        start: Int,
        position: String
    ): ByteArray {
        PDDocument.load(baseBytes, basePass).use { doc ->
            indices.forEachIndexed { ordinal, idx ->
                if (idx !in 0 until doc.numberOfPages) return@forEachIndexed
                val page = doc.getPage(idx)
                val box = page.cropBox ?: page.mediaBox
                val label = (start + ordinal).toString()
                val font = PDType1Font.HELVETICA
                val size = 11f
                val tw = font.getStringWidth(label) / 1000f * size
                val x = when (position) {
                    "left" -> 28f
                    "center" -> (box.width - tw) / 2f
                    else -> box.width - tw - 28f
                }
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.setNonStrokingColor(0.14f, 0.21f, 0.33f)
                    cs.beginText()
                    cs.setFont(font, size)
                    cs.newLineAtOffset(x, 22f)
                    cs.showText(label)
                    cs.endText()
                }
            }
            return ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
        }
    }

    fun watermarkPages(
        baseBytes: ByteArray,
        basePass: String,
        indices: List<Int>,
        text: String,
        opacity: Float
    ): ByteArray {
        val clean = sanitizeWinAnsi(text.trim())
        require(clean.isNotEmpty()) { "Escribe una marca de agua." }
        PDDocument.load(baseBytes, basePass).use { doc ->
            indices.forEach { idx ->
                if (idx !in 0 until doc.numberOfPages) return@forEach
                val page = doc.getPage(idx)
                val box = page.cropBox ?: page.mediaBox
                val font = PDType1Font.HELVETICA_BOLD
                val size = min(box.width * 0.14f, (box.width * 1.1f) / max(1, clean.length))
                val tw = font.getStringWidth(clean) / 1000f * size
                PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.saveGraphicsState()
                    val gs = PDExtendedGraphicsState().apply { nonStrokingAlphaConstant = opacity.coerceIn(0.05f, 0.8f) }
                    cs.setGraphicsStateParameters(gs)
                    cs.setNonStrokingColor(0.27f, 0.34f, 0.46f)
                    cs.beginText()
                    cs.setFont(font, size)
                    val cx = box.width / 2f
                    val cy = box.height / 2f
                    val rad = Math.toRadians(32.0)
                    val tx = cx - (tw / 2f) * kotlin.math.cos(rad).toFloat()
                    val ty = cy - (tw / 2f) * kotlin.math.sin(rad).toFloat()
                    cs.setTextMatrix(Matrix.getRotateInstance(rad, tx, ty))
                    cs.showText(clean)
                    cs.endText()
                    cs.restoreGraphicsState()
                }
            }
            return ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
        }
    }

    fun protectPdf(baseBytes: ByteArray, basePass: String, newPassword: String): ByteArray {
        require(newPassword.isNotEmpty() && !newPassword.contains(',') && newPassword.toByteArray().size <= 127) {
            "Usa entre 1 y 127 bytes y evita las comas en la contraseña."
        }
        PDDocument.load(baseBytes, basePass).use { doc ->
            val ap = AccessPermission()
            val spp = StandardProtectionPolicy(newPassword, newPassword, ap).apply {
                encryptionKeyLength = 256
                permissions = ap
            }
            doc.protect(spp)
            return ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
        }
    }

    fun compressPdf(baseBytes: ByteArray, basePass: String): ByteArray {
        PDDocument.load(baseBytes, basePass).use { doc ->
            for (i in 0 until doc.numberOfPages) {
                val resources: PDResources = doc.getPage(i).resources ?: continue
                for (name in resources.xObjectNames) {
                    val xObj = try { resources.getXObject(name) } catch (_: Exception) { null }
                    if (xObj is PDImageXObject && (xObj.width > 1200 || xObj.height > 1200)) {
                        try {
                            val bmp = xObj.image ?: continue
                            val maxDim = 1200f
                            val scale = min(maxDim / bmp.width, maxDim / bmp.height)
                            if (scale < 0.92f) {
                                val nw = max(1, (bmp.width * scale).roundToInt())
                                val nh = max(1, (bmp.height * scale).roundToInt())
                                val scaled = Bitmap.createScaledBitmap(bmp, nw, nh, true)
                                val compressed = JPEGFactory.createFromImage(doc, scaled, 0.72f)
                                resources.put(name, compressed)
                                scaled.recycle()
                            }
                            bmp.recycle()
                        } catch (_: Exception) {
                        }
                    }
                }
            }
            return ByteArrayOutputStream().also { doc.save(it) }.toByteArray()
        }
    }

    fun comparePdfs(aBytes: ByteArray, aPass: String, bBytes: ByteArray, otherName: String): DiffReport {
        PDDocument.load(aBytes, aPass).use { a ->
            PDDocument.load(bBytes).use { b ->
                val stripper = PDFTextStripper()
                fun lines(doc: PDDocument, idx: Int): List<String> {
                    if (idx >= doc.numberOfPages) return emptyList()
                    stripper.startPage = idx + 1
                    stripper.endPage = idx + 1
                    return try {
                        stripper.getText(doc).lines().map { it.trim() }.filter { it.isNotEmpty() }
                    } catch (_: Exception) {
                        emptyList()
                    }
                }
                fun minus(x: List<String>, y: List<String>): List<String> {
                    val counts = y.groupingBy { it }.eachCount().toMutableMap()
                    return x.filter { line ->
                        val n = counts[line] ?: 0
                        counts[line] = n - 1
                        n <= 0
                    }
                }
                val maxPages = max(a.numberOfPages, b.numberOfPages)
                val diffs = mutableListOf<DiffPage>()
                var total = 0
                for (n in 0 until maxPages) {
                    val x = lines(a, n)
                    val y = lines(b, n)
                    val added = minus(y, x)
                    val removed = minus(x, y)
                    if (added.isNotEmpty() || removed.isNotEmpty()) {
                        total++
                        if (diffs.size < 200) diffs.add(DiffPage(n + 1, added, removed))
                    }
                }
                return DiffReport(otherName, total, total > diffs.size, diffs)
            }
        }
    }
}
