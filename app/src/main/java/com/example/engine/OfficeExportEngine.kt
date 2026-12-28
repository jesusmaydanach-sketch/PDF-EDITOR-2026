package com.example.engine

import android.graphics.Bitmap
import com.example.model.Block
import com.example.model.Sheet
import com.example.model.StructureModel
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

object OfficeExportEngine {
    private const val DECL = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
    private const val PKG = "http://schemas.openxmlformats.org/package/2006"
    private const val OFFICE = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val DRAWING = "http://schemas.openxmlformats.org/drawingml/2006"
    private const val SPREADSHEET = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val WORD = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private const val OPEN_XML = "application/vnd.openxmlformats-officedocument"

    private fun emu(pt: Float): Long = (pt * 12700f).roundToLong()

    private fun escapeXml(value: String): String =
        value.replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), "")
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

    private fun rels(entries: List<Pair<String, String>>): String {
        val body = entries.mapIndexed { idx, (kind, target) ->
            "<Relationship Id=\"rId${idx + 1}\" Type=\"$OFFICE/$kind\" Target=\"$target\"/>"
        }.joinToString("")
        return "$DECL<Relationships xmlns=\"$PKG/relationships\">$body</Relationships>"
    }

    private fun columnName(column: Int): String {
        var c = column
        val sb = StringBuilder()
        while (c > 0) {
            c--
            sb.insert(0, ('A'.code + (c % 26)).toChar())
            c /= 26
        }
        return sb.toString()
    }

    private fun bitmapToPng(bmp: Bitmap): ByteArray =
        ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

    private fun bitmapToJpeg(bmp: Bitmap): ByteArray =
        ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()

    fun exportTxt(pages: List<Sheet>, indices: List<Int>): ByteArray {
        val sb = StringBuilder("\uFEFF")
        indices.forEachIndexed { pos, idx ->
            if (pos > 0) sb.append("\n\n")
            sb.append("Página ${idx + 1}\n\n")
            sb.append(StructureModel.readingOrder(pages[idx]).joinToString("\n") { it.text })
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    fun exportImages(
        renderPage: (Int, Int) -> Bitmap?,
        indices: List<Int>,
        pages: List<Sheet>,
        format: String,
        dpi: Int,
        baseName: String
    ): Pair<ByteArray, String> {
        val isPng = format == "png"
        val ext = if (isPng) "png" else "jpg"
        if (indices.size == 1) {
            val idx = indices.first()
            val targetW = ((pages[idx].w / 72f) * dpi).toInt().coerceIn(300, 2200)
            val bmp = renderPage(idx, targetW) ?: throw IllegalStateException("No se pudo renderizar la página.")
            val bytes = try { if (isPng) bitmapToPng(bmp) else bitmapToJpeg(bmp) } finally { bmp.recycle() }
            return bytes to "$baseName.$ext"
        }
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for (idx in indices) {
                val targetW = ((pages[idx].w / 72f) * dpi).toInt().coerceIn(300, 1800)
                val bmp = renderPage(idx, targetW) ?: continue
                val bytes = try { if (isPng) bitmapToPng(bmp) else bitmapToJpeg(bmp) } finally { bmp.recycle() }
                zip.putNextEntry(ZipEntry("$baseName - p${idx + 1}.$ext"))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray() to "$baseName.zip"
    }

    fun exportDocx(
        pages: List<Sheet>,
        indices: List<Int>,
        preserveLayout: Boolean,
        renderPage: (Int, Int) -> Bitmap?
    ): ByteArray {
        val content = StringBuilder()
        val images = mutableListOf<Pair<String, String>>()
        val zipEntries = mutableListOf<Pair<String, ByteArray>>()
        val types = mutableListOf<String>()

        indices.forEachIndexed { pos, idx ->
            val page = pages[idx]
            val newPage = pos > 0
            if (preserveLayout) {
                val targetW = ((page.w / 72f) * 140).toInt().coerceIn(400, 1600)
                val bmp = renderPage(idx, targetW) ?: return@forEachIndexed
                val png = try { bitmapToPng(bmp) } finally { bmp.recycle() }
                val id = images.size + 1
                val name = "media/image$id.png"
                zipEntries.add("word/$name" to png)
                images.add("image" to name)
                val scale = min(576f / page.w, 738f / page.h)
                val cx = emu(page.w * scale)
                val cy = emu(page.h * scale)
                val br = if (newPage) "<w:pageBreakBefore/>" else ""
                content.append(
                    "<w:p><w:pPr>$br<w:spacing w:before=\"0\" w:after=\"0\"/><w:jc w:val=\"center\"/></w:pPr>" +
                        "<w:r><w:drawing><wp:inline><wp:extent cx=\"$cx\" cy=\"$cy\"/><wp:docPr id=\"$id\" name=\"Página ${idx + 1}\"/>" +
                        "<a:graphic><a:graphicData uri=\"$DRAWING/picture\"><pic:pic>" +
                        "<pic:nvPicPr><pic:cNvPr id=\"$id\" name=\"Página ${idx + 1}\"/><pic:cNvPicPr/></pic:nvPicPr>" +
                        "<pic:blipFill><a:blip r:embed=\"rId$id\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>" +
                        "<pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"$cx\" cy=\"$cy\"/></a:xfrm>" +
                        "<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr></pic:pic></a:graphicData></a:graphic>" +
                        "</wp:inline></w:drawing></w:r></w:p>"
                )
            } else {
                if (newPage) content.append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>")
                val tables = StructureModel.detectTables(page)
                val tableIds = tables.flatMap { it.cells }.flatMap { it.ids }.toSet()
                val ordered: List<Block> = StructureModel.readingOrder(page)
                for (block in ordered) {
                    if (block.id in tableIds) continue
                    val hp = (2 * block.size.coerceIn(8f, 36f)).toInt()
                    val colorXml = if (block.color.matches(Regex("^#[\\da-fA-F]{6}$")) &&
                        !block.color.equals("#FFFFFF", ignoreCase = true)
                    ) "<w:color w:val=\"${block.color.drop(1)}\"/>" else ""
                    val runs = escapeXml(block.text.trim()).split(Regex("\\r?\\n"))
                        .joinToString("<w:br/>") { "<w:t xml:space=\"preserve\">$it</w:t>" }
                    content.append(
                        "<w:p><w:pPr><w:spacing w:after=\"80\"/></w:pPr><w:r><w:rPr>" +
                            (if (block.bold) "<w:b/>" else "") +
                            (if (block.italic) "<w:i/>" else "") +
                            "$colorXml<w:sz w:val=\"$hp\"/></w:rPr>$runs</w:r></w:p>"
                    )
                }
                for (grid in tables) {
                    val width = 9360 / max(1, grid.cols)
                    val cols = (0 until grid.cols).joinToString("") { "<w:gridCol w:w=\"$width\"/>" }
                    val borders = listOf("top", "left", "bottom", "right", "insideH", "insideV")
                        .joinToString("") { "<w:$it w:val=\"single\" w:sz=\"4\" w:color=\"CCD8E6\"/>" }
                    val rowsXml = (0 until grid.rows).joinToString("") { r ->
                        val cellsXml = (0 until grid.cols).joinToString("") { c ->
                            val txt = grid.cells.find { it.row == r && it.col == c }?.text ?: ""
                            val shade = if (r == 0) "<w:shd w:val=\"clear\" w:fill=\"E4EFF9\"/>" else ""
                            val bTag = if (r == 0) "<w:b/>" else ""
                            "<w:tc><w:tcPr><w:tcW w:type=\"dxa\" w:w=\"$width\"/>$shade</w:tcPr>" +
                                "<w:p><w:r><w:rPr>$bTag<w:sz w:val=\"18\"/></w:rPr>" +
                                "<w:t xml:space=\"preserve\">${escapeXml(txt)}</w:t></w:r></w:p></w:tc>"
                        }
                        "<w:tr>$cellsXml</w:tr>"
                    }
                    content.append(
                        "<w:tbl><w:tblPr><w:tblW w:type=\"dxa\" w:w=\"9360\"/><w:tblBorders>$borders</w:tblBorders></w:tblPr>" +
                            "<w:tblGrid>$cols</w:tblGrid>$rowsXml</w:tbl><w:p/>"
                    )
                }
            }
        }

        val margin = if (preserveLayout) 320 else 1080
        val docXml = "$DECL<w:document xmlns:w=\"$WORD\" xmlns:r=\"$OFFICE\" xmlns:a=\"$DRAWING/main\" " +
            "xmlns:wp=\"$DRAWING/wordprocessingDrawing\" xmlns:pic=\"$DRAWING/picture\">" +
            "<w:body>$content<w:sectPr><w:pgSz w:w=\"12240\" w:h=\"15840\"/>" +
            "<w:pgMar w:top=\"$margin\" w:bottom=\"$margin\" w:left=\"$margin\" w:right=\"$margin\" " +
            "w:header=\"0\" w:footer=\"0\" w:gutter=\"0\"/></w:sectPr></w:body></w:document>"
        zipEntries.add("word/document.xml" to docXml.toByteArray(Charsets.UTF_8))
        types.add("<Override PartName=\"/word/document.xml\" ContentType=\"$OPEN_XML.wordprocessingml.document.main+xml\"/>")
        if (images.isNotEmpty()) {
            zipEntries.add("word/_rels/document.xml.rels" to rels(images).toByteArray(Charsets.UTF_8))
        }
        zipEntries.add("_rels/.rels" to rels(listOf("officeDocument" to "word/document.xml")).toByteArray(Charsets.UTF_8))
        val contentTypes = "$DECL<Types xmlns=\"$PKG/content-types\">" +
            "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
            "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
            "<Default Extension=\"png\" ContentType=\"image/png\"/>" +
            "${types.joinToString("")}</Types>"
        zipEntries.add("[Content_Types].xml" to contentTypes.toByteArray(Charsets.UTF_8))
        return buildZip(zipEntries)
    }

    fun exportXlsx(
        pages: List<Sheet>,
        indices: List<Int>,
        renderPage: (Int, Int) -> Bitmap?
    ): ByteArray {
        val entries = mutableListOf<Pair<String, ByteArray>>()
        val types = mutableListOf<String>()
        val sheetsXml = StringBuilder()
        val links = mutableListOf<Pair<String, String>>()

        indices.forEachIndexed { pos, idx ->
            val id = pos + 1
            val page = pages[idx]
            val sheetFile = "worksheets/sheet$id.xml"
            links.add("worksheet" to sheetFile)
            sheetsXml.append("<sheet name=\"Página ${idx + 1}\" sheetId=\"$id\" r:id=\"rId$id\"/>")

            val tables = StructureModel.detectTables(page)
            val width = max(1, tables.maxOfOrNull { it.cols } ?: 1)
            val rows = StringBuilder()
            val merges = StringBuilder()
            var line = 1

            for (table in tables) {
                for (r in 0 until table.rows) {
                    val cellsXml = StringBuilder()
                    var height = 1
                    for (c in 0 until table.cols) {
                        val txt = table.cells.find { it.row == r && it.col == c }?.text ?: ""
                        height = max(height, txt.split('\n').sumOf { max(1, ceil(it.length / 29.0).toInt()) })
                        val safe = escapeXml(txt)
                        cellsXml.append(
                            "<c r=\"${columnName(c + 1)}$line\" t=\"inlineStr\" s=\"${if (r == 0) 1 else 0}\">" +
                                "<is><t xml:space=\"preserve\">$safe</t></is></c>"
                        )
                    }
                    rows.append("<row r=\"$line\" ht=\"${min(400, 17 * height + 9)}\" customHeight=\"1\">$cellsXml</row>")
                    line++
                }
                line++
            }
            for (block in StructureModel.readingOrder(page)) {
                if (width > 1) merges.append("<mergeCell ref=\"A$line:${columnName(width)}$line\"/>")
                val safe = escapeXml(block.text.trim())
                val hLines = safe.split('\n').sumOf { max(1, ceil(it.length / 90.0).toInt()) }
                rows.append(
                    "<row r=\"$line\" ht=\"${min(400, 17 * hLines + 9)}\" customHeight=\"1\">" +
                        "<c r=\"A$line\" t=\"inlineStr\" s=\"0\"><is><t xml:space=\"preserve\">$safe</t></is></c></row>"
                )
                line++
            }
            val mergeCount = Regex("<mergeCell ").findAll(merges).count()
            val mergeBlock = if (mergeCount > 0) "<mergeCells count=\"$mergeCount\">$merges</mergeCells>" else ""
            val hasImg = renderPage(idx, 560)?.let { bmp ->
                val png = try { bitmapToPng(bmp) } finally { bmp.recycle() }
                entries.add("xl/media/page$id.png" to png)
                entries.add("xl/drawings/_rels/drawing$id.xml.rels" to rels(listOf("image" to "../media/page$id.png")).toByteArray(Charsets.UTF_8))
                val scale = min(1f, min(495f / page.w, 675f / page.h))
                val cx = emu(page.w * scale)
                val cy = emu(page.h * scale)
                val drawingXml = "$DECL<xdr:wsDr xmlns:xdr=\"$DRAWING/spreadsheetDrawing\" xmlns:a=\"$DRAWING/main\" xmlns:r=\"$OFFICE\">" +
                    "<xdr:oneCellAnchor><xdr:from><xdr:col>${width + 1}</xdr:col><xdr:colOff>0</xdr:colOff>" +
                    "<xdr:row>0</xdr:row><xdr:rowOff>0</xdr:rowOff></xdr:from><xdr:ext cx=\"$cx\" cy=\"$cy\"/>" +
                    "<xdr:pic><xdr:nvPicPr><xdr:cNvPr id=\"$id\" name=\"Página ${idx + 1}\"/><xdr:cNvPicPr/></xdr:nvPicPr>" +
                    "<xdr:blipFill><a:blip r:embed=\"rId1\"/><a:stretch><a:fillRect/></a:stretch></xdr:blipFill>" +
                    "<xdr:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"$cx\" cy=\"$cy\"/></a:xfrm>" +
                    "<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></xdr:spPr></xdr:pic><xdr:clientData/></xdr:oneCellAnchor></xdr:wsDr>"
                entries.add("xl/drawings/drawing$id.xml" to drawingXml.toByteArray(Charsets.UTF_8))
                types.add("<Override PartName=\"/xl/drawings/drawing$id.xml\" ContentType=\"$OPEN_XML.drawing+xml\"/>")
                entries.add("xl/worksheets/_rels/sheet$id.xml.rels" to rels(listOf("drawing" to "../drawings/drawing$id.xml")).toByteArray(Charsets.UTF_8))
                true
            } ?: false
            val wsXml = "$DECL<worksheet xmlns=\"$SPREADSHEET\" xmlns:r=\"$OFFICE\">" +
                "<sheetViews><sheetView workbookViewId=\"0\" showGridLines=\"0\"/></sheetViews>" +
                "<cols><col min=\"1\" max=\"$width\" width=\"${if (width == 1) 95 else 32}\" customWidth=\"1\"/></cols>" +
                "<sheetData>$rows</sheetData>$mergeBlock" +
                (if (hasImg) "<drawing r:id=\"rId1\"/>" else "") +
                "</worksheet>"
            entries.add("xl/$sheetFile" to wsXml.toByteArray(Charsets.UTF_8))
            types.add("<Override PartName=\"/xl/$sheetFile\" ContentType=\"$OPEN_XML.spreadsheetml.worksheet+xml\"/>")
        }

        val stylesXml = "$DECL<styleSheet xmlns=\"$SPREADSHEET\">" +
            "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
            "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/></font></fonts>" +
            "<fills count=\"3\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill>" +
            "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF21436D\"/><bgColor indexed=\"64\"/></patternFill></fill></fills>" +
            "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
            "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
            "<cellXfs count=\"2\">" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyAlignment=\"1\"><alignment vertical=\"center\" wrapText=\"1\"/></xf>" +
            "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFill=\"1\" applyFont=\"1\" applyAlignment=\"1\"><alignment vertical=\"center\" wrapText=\"1\"/></xf>" +
            "</cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>"
        entries.add("xl/styles.xml" to stylesXml.toByteArray(Charsets.UTF_8))
        types.add("<Override PartName=\"/xl/styles.xml\" ContentType=\"$OPEN_XML.spreadsheetml.styles+xml\"/>")
        links.add("styles" to "styles.xml")
        val wbXml = "$DECL<workbook xmlns=\"$SPREADSHEET\" xmlns:r=\"$OFFICE\"><sheets>$sheetsXml</sheets></workbook>"
        entries.add("xl/workbook.xml" to wbXml.toByteArray(Charsets.UTF_8))
        types.add("<Override PartName=\"/xl/workbook.xml\" ContentType=\"$OPEN_XML.spreadsheetml.sheet.main+xml\"/>")
        entries.add("xl/_rels/workbook.xml.rels" to rels(links).toByteArray(Charsets.UTF_8))
        entries.add("_rels/.rels" to rels(listOf("officeDocument" to "xl/workbook.xml")).toByteArray(Charsets.UTF_8))
        val contentTypes = "$DECL<Types xmlns=\"$PKG/content-types\">" +
            "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
            "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
            "<Default Extension=\"png\" ContentType=\"image/png\"/>" +
            "${types.joinToString("")}</Types>"
        entries.add("[Content_Types].xml" to contentTypes.toByteArray(Charsets.UTF_8))
        return buildZip(entries)
    }

    private fun buildZip(entries: List<Pair<String, ByteArray>>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
