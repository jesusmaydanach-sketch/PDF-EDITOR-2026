package com.example.model

import java.util.UUID

fun newUid(): String = UUID.randomUUID().toString()

enum class BlockKind { TEXT, IMAGE, MARK }
enum class TextAlign { LEFT, CENTER, RIGHT, JUSTIFY }
enum class FieldKind { TEXT, CHECKBOX, COMBO, LIST, RADIO, UNSUPPORTED }
enum class EditorMode { EDIT, TEXT, MARK, PREVIEW }

sealed class ZoomSpec {
    data object Auto : ZoomSpec()
    data object Page : ZoomSpec()
    data object Width : ZoomSpec()
    data class Percent(val value: Float) : ZoomSpec()
}

enum class ExportFormat(val ext: String, val label: String) {
    PNG("png", "Imagen PNG"),
    JPG("jpg", "Imagen JPG"),
    DOCX("docx", "Word (.docx)"),
    XLSX("xlsx", "Excel (.xlsx)"),
    TXT("txt", "Texto (.txt)")
}

enum class ToolAction(
    val title: String,
    val description: String,
    val suffix: String,
    val group: Int
) {
    MERGE("Unir PDF", "Añade otro documento al final.", "Unido", 0),
    EXTRACT(
        "Extraer páginas",
        "Conserva solo las páginas elegidas, en el orden indicado. Puedes deshacer la selección.",
        "Selección",
        0
    ),
    ROTATE("Girar páginas", "Cambia la orientación del papel.", "Girado", 0),
    NUMBER("Numerar páginas", "Coloca un número consecutivo al pie.", "Numerado", 1),
    WATERMARK("Marca de agua", "Añade texto diagonal semitransparente.", "Con marca", 1),
    PROTECT(
        "Proteger PDF",
        "Protege el documento con una contraseña de apertura.",
        "Protegido",
        2
    ),
    COMPRESS("Comprimir PDF", "Optimiza el tamaño de las imágenes.", "Comprimido", 2),
    COMPARE("Comparar versiones", "Revisa las diferencias de texto por página.", "Comparación", 3),
    TXT("Extraer texto", "Revisa y copia el texto en orden de lectura.", "Texto", 3)
}

enum class StructureTab(val label: String) {
    FLOW("Columnas"),
    TABLES("Tablas"),
    FORMS("Formularios")
}

enum class AiTask(val label: String, val hint: String) {
    ASK("Preguntar", "¿Qué quieres saber del documento?"),
    SUMMARIZE("Resumir", "Ej. Resume en cinco puntos principales"),
    REWRITE("Reescribir", "Ej. Usa un tono formal y directo"),
    PROOFREAD("Corregir", "Ej. Corrige ortografía y puntuación"),
    TRANSLATE("Traducir", "Indicaciones de traducción (opcional)"),
    SHORTEN("Abreviar", "Ej. Conserva los datos y reduce a la mitad"),
    EXTRACT("Extraer datos", "Ej. Extrae fechas, importes y responsables"),
    REVIEW("Revisar", "Ej. Busca inconsistencias en cifras y fechas"),
    SEMANTIC("Buscar por significado", "Ej. ¿Dónde se habla de materiales sostenibles?"),
    COMPARE("Analizar cambios", "Ej. ¿Qué diferencias modifican el alcance?")
}

enum class AiScope { DOCUMENT, PAGE, BLOCK, RANGE, HITS, COMPARE }

data class Area(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float
)

data class FieldOptionBox(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val option: String
)

data class PdfField(
    val id: String,
    val name: String,
    val label: String,
    val kind: FieldKind,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val value: String = "",
    val options: List<String> = emptyList(),
    val readOnly: Boolean = false,
    val required: Boolean = false,
    val multiline: Boolean = false,
    val editable: Boolean = false,
    val reason: String = "",
    val maxLength: Int = 0,
    val boxes: List<FieldOptionBox> = emptyList()
)

data class EmbeddedImageInfo(
    val id: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val pixelW: Int = 0,
    val pixelH: Int = 0
)

data class Block(
    val id: String = newUid(),
    val kind: BlockKind = BlockKind.TEXT,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val angle: Float = 0f,
    val font: String = "Arial",
    val size: Float = 18f,
    val lineHeight: Float = 1.25f,
    val letterSpacing: Float = 0f,
    val color: String = "#1C242C",
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
    val align: TextAlign = TextAlign.LEFT,
    val text: String = "",
    val lines: List<String> = emptyList(),
    val imageBytesBase64: String? = null,
    val imageMime: String? = null,
    val embedded: Boolean = false,
    val originalFont: String? = null,
    val ocr: Boolean = false,
    val native: Boolean = false,
    val changed: Boolean = false,
    val fixed: Boolean = false,
    val frameHeight: Float? = null,
    val opacity: Float = 1f
)

data class Sheet(
    val uid: String = newUid(),
    val src: Int? = null,
    val w: Float = 595.276f,
    val h: Float = 841.89f,
    val blocks: List<Block> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val blank: Boolean = false,
    val ocr: String? = null,
    val ocrMode: String? = null,
    val hasImages: Boolean = false,
    val images: List<EmbeddedImageInfo> = emptyList(),
    val recognized: List<Block>? = null,
    val fields: List<PdfField> = emptyList(),
    val fieldUpdates: Map<String, String> = emptyMap(),
    val newFields: List<PdfField> = emptyList(),
    val order: List<String>? = null
) {
    val allFields: List<PdfField> get() = fields + newFields
}

data class Doc(
    val name: String,
    val key: String = newUid(),
    val pages: List<Sheet>,
    val fonts: List<String> = SUPPORTED_FONTS,
    val isProtected: Boolean = false,
    val bytesCount: Long = 0L,
    val demo: Boolean = false,
    val sourcePages: List<Sheet> = pages,
    val password: String = ""
)

data class EditorSnapshot(
    val pages: List<Sheet>,
    val i: Int,
    val selected: String? = null
)

data class Revision(
    val doc: Doc,
    val snapshot: EditorSnapshot
)

data class TableCell(
    val row: Int,
    val col: Int,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val rowSpan: Int = 1,
    val colSpan: Int = 1,
    val ids: List<String> = emptyList(),
    val text: String = "",
    val locked: Boolean = false
) {
    val key: String get() = "$row-$col"
}

data class TableGrid(
    val id: String,
    val method: String,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val rows: Int,
    val cols: Int,
    val cells: List<TableCell>
)

data class BoxRef(val page: Int, val block: Block)

data class DiffPage(
    val number: Int,
    val added: List<String>,
    val removed: List<String>
)

data class DiffReport(
    val otherName: String,
    val total: Int,
    val truncated: Boolean,
    val pages: List<DiffPage>
) {
    fun toPlainText(): String = pages.joinToString("\n\n") { p ->
        val rem = p.removed.joinToString("\n") { "− $it" }
        val add = p.added.joinToString("\n") { "+ $it" }
        buildString {
            append("[p. ${p.number}]")
            if (rem.isNotEmpty()) append("\n$rem")
            if (add.isNotEmpty()) append("\n$add")
        }
    }
}

data class SearchHit(
    val pageIndex: Int,
    val blockId: String,
    val at: Int
)

data class TextSelectionRange(
    val blockId: String = "",
    val start: Int = 0,
    val end: Int = 0
)

data class AiSegment(val page: Int, val text: String)

data class AiTarget(
    val pageId: String,
    val blockId: String,
    val before: String,
    val start: Int,
    val end: Int
)

data class AiResult(
    val title: String,
    val question: String,
    val text: String,
    val model: String,
    val pages: List<Int>,
    val pageIds: List<String>,
    val partial: Boolean,
    val target: AiTarget? = null
)

data class AiModelOption(val id: String, val cloud: Boolean)

data class AiProviderInfo(
    val id: String,
    val name: String,
    val models: List<AiModelOption>,
    val configured: Boolean = false
)

data class AiCatalog(
    val providers: List<AiProviderInfo>,
    val embeddings: List<String> = emptyList(),
    val ollamaError: String = ""
)

data class PendingAiRequest(
    val provider: String,
    val model: String,
    val task: AiTask,
    val title: String,
    val instruction: String,
    val context: String,
    val pages: List<Int>,
    val pageIds: List<String>,
    val partial: Boolean,
    val cloud: Boolean,
    val viaLan: Boolean,
    val ollamaHost: String?,
    val searchParts: List<AiSegment>? = null,
    val target: AiTarget? = null
)

val SUPPORTED_FONTS = listOf(
    "Arial",
    "Helvetica",
    "Times New Roman",
    "Georgia",
    "Courier New",
    "Inter"
)

val PALETTE_COLORS = listOf(
    "#1C242C",
    "#606979",
    "#FFFFFF",
    "#E54043",
    "#F58A21",
    "#19A66A",
    "#2964F5",
    "#8A52DC"
)
