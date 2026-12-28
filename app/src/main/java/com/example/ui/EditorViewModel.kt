package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.AiAssistantEngine
import com.example.engine.OcrEngine
import com.example.engine.OfficeExportEngine
import com.example.engine.PasswordRequiredException
import com.example.engine.PdfDocumentEngine
import com.example.engine.ProjectCodec
import com.example.model.AiCatalog
import com.example.model.AiResult
import com.example.model.AiSegment
import com.example.model.AiTarget
import com.example.model.AiTask
import com.example.model.Block
import com.example.model.BlockKind
import com.example.model.DiffReport
import com.example.model.Doc
import com.example.model.EditorMode
import com.example.model.EditorSnapshot
import com.example.model.ExportFormat
import com.example.model.LayoutEngine
import com.example.model.PendingAiRequest
import com.example.model.Revision
import com.example.model.SearchHit
import com.example.model.Sheet
import com.example.model.StructureModel
import com.example.model.TextSelectionRange
import com.example.model.ToolAction
import com.example.model.ZoomSpec
import com.example.model.newUid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min

sealed class ModalState {
    data object Convert : ModalState()
    data object Password : ModalState()
    data object Rename : ModalState()
    data object Ocr : ModalState()
    data object Help : ModalState()
    data object Discard : ModalState()
    data class Warning(val message: String, val asProject: Boolean = false) : ModalState()
    data class Error(val message: String) : ModalState()
}

data class PendingFileSave(
    val suggestedName: String,
    val mimeType: String,
    val bytes: ByteArray,
    val onSaved: () -> Unit = {}
)

sealed class OpenRequest {
    data object Blank : OpenRequest()
    data object Demo : OpenRequest()
    data object Structure : OpenRequest()
    data class Bytes(val name: String, val data: ByteArray) : OpenRequest()
}

data class EditorUiState(
    val doc: Doc? = null,
    val pages: List<Sheet> = emptyList(),
    val pageIndex: Int = 0,
    val selectedId: String? = null,
    val editing: Boolean = false,
    val selectionRange: TextSelectionRange = TextSelectionRange(),
    val mode: EditorMode = EditorMode.EDIT,
    val zoom: ZoomSpec = ZoomSpec.Auto,
    val effectivePercent: Float = 100f,
    val dirty: Boolean = false,
    val showLeft: Boolean = false,
    val showRight: Boolean = false,
    val showAi: Boolean = false,
    val showTools: Boolean = true,
    val showStructure: Boolean = false,
    val activeTool: ToolAction? = null,
    val modal: ModalState? = null,
    val busy: String = "",
    val toast: String = "",
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    // Find & Replace
    val findOpen: Boolean = false,
    val findQuery: String = "",
    val findReplace: String = "",
    val matchCase: Boolean = false,
    val currentMatchIdx: Int = 0,
    val searchHits: List<SearchHit> = emptyList(),
    // Password & Rename
    val passwordError: String = "",
    // Export Dialog
    val exportFormat: ExportFormat = ExportFormat.PNG,
    val exportScope: String = "all",
    val exportRange: String = "",
    val exportWordLayout: Boolean = false,
    val exportDpi: Int = 150,
    val exportError: String = "",
    // OCR Dialog
    val ocrLang: String = "spa+eng",
    val ocrMode: String = "auto",
    val ocrWholeScan: Boolean = false,
    // Diff Report
    val diffReport: DiffReport? = null,
    // Pending SAF save
    val pendingSave: PendingFileSave? = null,
    // AI Assistant
    val aiCatalog: AiCatalog = AiAssistantEngine.defaultCatalog(),
    val aiLoadingCatalog: Boolean = false,
    val aiBusy: Boolean = false,
    val aiError: String = "",
    val aiHistory: List<AiResult> = emptyList(),
    val aiResult: AiResult? = null,
    val aiHits: List<AiSegment> = emptyList(),
    val aiPending: PendingAiRequest? = null,
    val aiProvider: String = "ollama",
    val aiOllamaHost: String = "",
    val aiModels: Map<String, String> = emptyMap(),
    val aiKeys: Map<String, String> = emptyMap(),
    val aiEmbedModel: String = ""
) {
    val currentPage: Sheet? get() = pages.getOrNull(pageIndex)
    val selectedBlock: Block? get() = currentPage?.blocks?.find { it.id == selectedId }
}

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    val engine = PdfDocumentEngine(application.applicationContext)

    private val _ui = MutableStateFlow(EditorUiState())
    val ui: StateFlow<EditorUiState> = _ui.asStateFlow()

    private val undoStack = mutableListOf<Revision>()
    private val redoStack = mutableListOf<Revision>()
    private var pendingOpen: OpenRequest? = null
    private var toastJob: Job? = null
    private var aiJob: Job? = null
    private var lastGroupKey: String = ""
    private var lastGroupTime: Long = 0L

    private val bitmapCache = object : android.util.LruCache<String, Bitmap>(24) {
        override fun entryRemoved(evicted: Boolean, key: String, oldValue: Bitmap, newValue: Bitmap?) {
            // Leave recycling to GC to avoid Compose draw-after-recycle crashes.
        }
    }

    init {
        loadDocument(OpenRequest.Structure)
    }

    override fun onCleared() {
        engine.closeAll()
        super.onCleared()
    }

    fun showToast(msg: String) {
        toastJob?.cancel()
        _ui.update { it.copy(toast = msg) }
        toastJob = viewModelScope.launch {
            delay(3200)
            _ui.update { it.copy(toast = "") }
        }
    }

    fun renderBitmapCached(sessionKey: String, srcIndex: Int, widthPx: Int): Bitmap? {
        val cacheKey = "$sessionKey:$srcIndex:${widthPx / 64 * 64}"
        bitmapCache.get(cacheKey)?.let { if (!it.isRecycled) return it }
        val bmp = engine.renderPageBitmap(sessionKey, srcIndex, widthPx) ?: return null
        bitmapCache.put(cacheKey, bmp)
        return bmp
    }

    fun getEmbeddedPreview(sessionKey: String, srcIndex: Int, widthPx: Int): Bitmap? =
        renderBitmapCached(sessionKey, srcIndex, widthPx)

    // --- Open / Load ---

    fun requestOpen(req: OpenRequest) {
        if (_ui.value.dirty) {
            pendingOpen = req
            _ui.update { it.copy(modal = ModalState.Discard) }
        } else {
            loadDocument(req)
        }
    }

    fun confirmDiscardAndOpen() {
        val req = pendingOpen ?: return
        pendingOpen = null
        _ui.update { it.copy(modal = null) }
        loadDocument(req)
    }

    fun openUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val (name, bytes) = withContext(Dispatchers.IO) { readUri(uri) }
                requestOpen(OpenRequest.Bytes(name, bytes))
            } catch (_: Exception) {
                _ui.update { it.copy(modal = ModalState.Error("No se pudo leer el archivo seleccionado.")) }
            }
        }
    }

    fun submitPassword(password: String) {
        val req = pendingOpen ?: return
        loadDocument(req, password)
    }

    private fun readUri(uri: Uri): Pair<String, ByteArray> {
        val cr = getApplication<Application>().contentResolver
        var name = "Documento.pdf"
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) c.getString(idx)?.let { name = it }
            }
        }
        val bytes = cr.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Archivo inaccesible.")
        return name to bytes
    }

    fun loadDocument(req: OpenRequest, password: String = "") {
        pendingOpen = req
        viewModelScope.launch {
            _ui.update { it.copy(busy = "Abriendo documento…", modal = null, passwordError = "") }
            try {
                val doc = withContext(Dispatchers.IO) {
                    when (req) {
                        is OpenRequest.Blank -> engine.registerPdf(engine.createBlankPdfBytes(), "Sin título.pdf")
                        is OpenRequest.Demo -> engine.openAsset("demo.pdf", "Casa del Valle.pdf", demo = true)
                        is OpenRequest.Structure -> engine.openAsset("estructura.pdf", "Taller de arquitectura.pdf", demo = false)
                        is OpenRequest.Bytes -> {
                            if (req.name.endsWith(".pliego", ignoreCase = true)) {
                                val decoded = ProjectCodec.decode(req.data)
                                val base = engine.registerPdf(decoded.pdfBytes, decoded.name, password)
                                val restored = decoded.pages.map { p ->
                                    if (p.src != null && p.src in base.pages.indices) {
                                        val orig = base.pages[p.src]
                                        p.copy(images = orig.images, fields = orig.fields, hasImages = orig.hasImages)
                                    } else p
                                }
                                base.copy(pages = restored, sourcePages = base.pages)
                            } else {
                                engine.registerPdf(req.data, req.name, password)
                            }
                        }
                    }
                }
                undoStack.clear()
                redoStack.clear()
                bitmapCache.evictAll()
                val initialSelected = if (doc.demo) {
                    doc.pages.firstOrNull()?.blocks?.find { it.text.contains("Casa del Valle") }?.id
                } else null
                _ui.update {
                    it.copy(
                        doc = doc,
                        pages = doc.pages,
                        pageIndex = 0,
                        selectedId = initialSelected,
                        editing = false,
                        mode = EditorMode.EDIT,
                        zoom = ZoomSpec.Auto,
                        dirty = false,
                        busy = "",
                        canUndo = false,
                        canRedo = false,
                        findOpen = false,
                        showStructure = false,
                        activeTool = null,
                        diffReport = null,
                        aiResult = null,
                        aiHits = emptyList(),
                        aiHistory = emptyList()
                    )
                }
                pendingOpen = null
            } catch (e: PasswordRequiredException) {
                _ui.update {
                    it.copy(
                        busy = "",
                        modal = ModalState.Password,
                        passwordError = e.message ?: "Introduce la contraseña del PDF."
                    )
                }
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        busy = "",
                        modal = ModalState.Error(e.message ?: "No se pudo abrir el documento.")
                    )
                }
            }
        }
    }

    // --- History / Snapshots ---

    private fun pushSnapshot(nextPages: List<Sheet>, nextIdx: Int, nextSel: String?, groupKey: String = "") {
        val current = _ui.value
        val doc = current.doc ?: return
        val now = System.currentTimeMillis()
        if (groupKey.isEmpty() || lastGroupKey != groupKey || now - lastGroupTime > 850L) {
            undoStack.add(Revision(doc, EditorSnapshot(current.pages, current.pageIndex, current.selectedId)))
            if (undoStack.size > 120) undoStack.removeAt(0)
        }
        redoStack.clear()
        lastGroupKey = groupKey
        lastGroupTime = now
        _ui.update {
            it.copy(
                pages = nextPages,
                pageIndex = nextIdx.coerceIn(0, (nextPages.size - 1).coerceAtLeast(0)),
                selectedId = nextSel,
                dirty = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = false
            )
        }
        recomputeSearch()
    }

    fun commitDocumentRevision(nextDoc: Doc, nextPages: List<Sheet>, nextIdx: Int, info: String) {
        val current = _ui.value
        val oldDoc = current.doc ?: return
        undoStack.add(Revision(oldDoc, EditorSnapshot(current.pages, current.pageIndex, current.selectedId)))
        if (undoStack.size > 120) undoStack.removeAt(0)
        redoStack.clear()
        lastGroupKey = ""
        _ui.update {
            it.copy(
                doc = nextDoc.copy(name = oldDoc.name),
                pages = nextPages,
                pageIndex = nextIdx.coerceIn(0, (nextPages.size - 1).coerceAtLeast(0)),
                selectedId = null,
                editing = false,
                dirty = true,
                activeTool = null,
                showAi = false,
                mode = EditorMode.EDIT,
                findOpen = false,
                canUndo = true,
                canRedo = false
            )
        }
        showToast(info)
    }

    fun undo() = stepHistory(forward = false)
    fun redo() = stepHistory(forward = true)

    private fun stepHistory(forward: Boolean) {
        val from = if (forward) redoStack else undoStack
        val to = if (forward) undoStack else redoStack
        val current = _ui.value
        val doc = current.doc ?: return
        if (from.isEmpty()) return
        to.add(Revision(doc, EditorSnapshot(current.pages, current.pageIndex, current.selectedId)))
        val target = from.removeAt(from.lastIndex)
        lastGroupKey = ""
        _ui.update {
            it.copy(
                doc = target.doc.copy(name = doc.name),
                pages = target.snapshot.pages,
                pageIndex = target.snapshot.i.coerceIn(0, (target.snapshot.pages.size - 1).coerceAtLeast(0)),
                selectedId = target.snapshot.selected,
                editing = false,
                dirty = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        recomputeSearch()
    }

    // --- UI Toggles & Navigation ---

    fun toggleLeft(show: Boolean? = null) = _ui.update {
        val next = show ?: !it.showLeft
        it.copy(showLeft = next, showRight = if (next) false else it.showRight, showAi = if (next) false else it.showAi)
    }

    fun toggleRight(show: Boolean? = null) = _ui.update {
        val next = show ?: !it.showRight
        it.copy(showRight = next, showLeft = if (next) false else it.showLeft, showAi = if (next) false else it.showAi)
    }

    fun toggleAi(show: Boolean? = null) = _ui.update {
        val next = show ?: !it.showAi
        if (next && it.aiCatalog.providers.firstOrNull()?.models?.isEmpty() == true && !it.aiLoadingCatalog) {
            refreshAiCatalog()
        }
        it.copy(
            showAi = next,
            showRight = if (next) false else it.showRight,
            showLeft = if (next) false else it.showLeft,
            findOpen = if (next) false else it.findOpen,
            mode = if (next) EditorMode.EDIT else it.mode
        )
    }

    fun toggleTools() = _ui.update { it.copy(showTools = !it.showTools, editing = false) }
    fun setMode(mode: EditorMode) = _ui.update {
        it.copy(
            mode = mode,
            selectedId = null,
            editing = false,
            showAi = false,
            findOpen = if (mode != EditorMode.EDIT) false else it.findOpen
        )
    }

    fun setZoom(zoom: ZoomSpec) = _ui.update { it.copy(zoom = zoom) }
    fun setEffectivePercent(p: Float) = _ui.update { it.copy(effectivePercent = p) }
    fun zoomBy(delta: Float) = _ui.update {
        it.copy(zoom = ZoomSpec.Percent((it.effectivePercent + delta).coerceIn(15f, 400f)))
    }

    fun openModal(modal: ModalState?) = _ui.update { it.copy(modal = modal, exportError = "") }
    fun openTool(action: ToolAction?) = _ui.update { it.copy(activeTool = action, editing = false) }
    fun openStructure(show: Boolean) = _ui.update { it.copy(showStructure = show, editing = false) }

    fun renameDocument(newName: String) {
        val clean = newName.trim().replace(Regex("[\\\\/\\x00-\\x1F]"), "-")
        if (clean.isEmpty()) return
        val pdfName = if (clean.endsWith(".pdf", ignoreCase = true)) clean else "$clean.pdf"
        _ui.update { it.copy(doc = it.doc?.copy(name = pdfName), dirty = true, modal = null) }
    }

    fun goToPage(index: Int, selectBlockId: String? = null) {
        val count = _ui.value.pages.size
        if (index !in 0 until count) return
        _ui.update { it.copy(pageIndex = index, selectedId = selectBlockId, editing = false) }
    }

    // --- Page Operations ---

    fun arrangePage(action: String, index: Int, to: Int = index + 1) {
        val list = _ui.value.pages.toMutableList()
        if (index !in list.indices) return
        val at = list[index]
        if ((action == "copy" || action == "remove") && at.fields.isNotEmpty()) {
            showToast("Esta página contiene campos de formulario. Puedes moverla sin perder sus datos.")
            return
        }
        var targetIdx = index
        when (action) {
            "add" -> {
                targetIdx = (index + 1).coerceAtMost(list.size)
                list.add(targetIdx, Sheet(uid = newUid(), src = null, w = at.w, h = at.h, blank = true))
            }
            "copy" -> {
                targetIdx = (index + 1).coerceAtMost(list.size)
                list.add(targetIdx, at.copy(uid = newUid()))
            }
            "remove" -> {
                if (list.size <= 1) return
                list.removeAt(index)
                targetIdx = index.coerceAtMost(list.lastIndex)
            }
            "move" -> {
                if (to !in list.indices || to == index) return
                val item = list.removeAt(index)
                list.add(to, item)
                targetIdx = to
            }
        }
        pushSnapshot(list, targetIdx, null)
    }

    // --- Block Editing ---

    fun selectBlock(id: String?, edit: Boolean = false) {
        lastGroupKey = ""
        _ui.update { it.copy(selectedId = id, editing = edit) }
    }

    fun setSelectionRange(range: TextSelectionRange) {
        _ui.update { it.copy(selectionRange = range) }
    }

    fun updateSelectedBlock(groupKey: String = "", expandHint: Boolean = false, transform: (Block) -> Block) {
        val st = _ui.value
        val page = st.currentPage ?: return
        val id = st.selectedId ?: return
        val updated = LayoutEngine.updateBlock(page, id, transform, expandHint)
        val list = st.pages.toMutableList()
        list[st.pageIndex] = updated
        pushSnapshot(list, st.pageIndex, id, groupKey)
    }

    fun addBlockAt(x: Float, y: Float, w: Float? = null, h: Float? = null) {
        val st = _ui.value
        val page = st.currentPage ?: return
        val base = LayoutEngine.freshBlock(x, y)
        val block = if (st.mode == EditorMode.MARK) {
            base.copy(
                kind = BlockKind.MARK,
                color = "#FFE234",
                text = "",
                w = w ?: 120f,
                h = if (h != null && h > 4f) h else 18f
            )
        } else {
            base.copy(
                w = w ?: min(page.w, (page.w - x).coerceIn(95f, 185f)),
                fixed = w != null
            )
        }
        insertBlock(block, edit = st.mode != EditorMode.MARK)
    }

    fun insertBlock(block: Block, edit: Boolean = false) {
        val st = _ui.value
        val page = st.currentPage ?: return
        val fitted = LayoutEngine.keepOnPage(LayoutEngine.layoutBlock(block, page), page)
        val list = st.pages.toMutableList()
        list[st.pageIndex] = page.copy(blocks = page.blocks + fitted)
        pushSnapshot(list, st.pageIndex, fitted.id)
        _ui.update { it.copy(mode = EditorMode.EDIT, editing = edit, showAi = false) }
    }

    fun duplicateSelected() {
        val b = _ui.value.selectedBlock ?: return
        if (b.embedded) return
        insertBlock(
            b.copy(
                id = newUid(),
                native = false,
                originalFont = null,
                ocr = false,
                changed = true,
                x = b.x + 12f,
                y = b.y + b.h + 6f
            )
        )
    }

    fun deleteSelected() {
        val st = _ui.value
        val page = st.currentPage ?: return
        val id = st.selectedId ?: return
        val list = st.pages.toMutableList()
        list[st.pageIndex] = LayoutEngine.updateBlock(page, id, null)
        pushSnapshot(list, st.pageIndex, null)
        _ui.update { it.copy(editing = false) }
    }

    fun resetSelected() {
        val st = _ui.value
        val page = st.currentPage ?: return
        val b = st.selectedBlock ?: return
        val srcIdx = page.src ?: return
        val pool = if (b.ocr) page.recognized else st.doc?.sourcePages?.getOrNull(srcIdx)?.blocks
        val orig = pool?.find { it.id == b.id } ?: return
        val list = st.pages.toMutableList()
        list[st.pageIndex] = page.copy(
            blocks = page.blocks.map { if (it.id == b.id) orig else it },
            hidden = page.hidden - b.id
        )
        pushSnapshot(list, st.pageIndex, b.id)
        _ui.update { it.copy(editing = false) }
    }

    fun splitSelected() {
        val st = _ui.value
        val page = st.currentPage ?: return
        val b = st.selectedBlock ?: return
        if (b.kind != BlockKind.TEXT) return
        val lines = b.lines.ifEmpty { b.text.split('\n') }
        val range = st.selectionRange
        val hasFrag = st.editing && range.blockId == b.id && range.end > range.start &&
            range.end - range.start < b.text.length
        val parts = mutableListOf<Block>()
        var pos = 0
        lines.forEachIndexed { lineNo, line ->
            val offset = b.text.indexOf(line, pos)
            if (offset < 0) return@forEachIndexed
            pos = offset + line.length
            val start = (range.start - offset).coerceIn(0, line.length)
            val end = (range.end - offset).coerceIn(0, line.length)
            val pieces = if (hasFrag && end > start) {
                listOf(line.substring(0, start), line.substring(start, end), line.substring(end))
            } else listOf(line)
            var prefix = ""
            for (raw in pieces) {
                val clean = raw.trim()
                if (clean.isNotEmpty()) {
                    val shift = LayoutEngine.turn(
                        LayoutEngine.widthOf(prefix, b),
                        lineNo * b.lineHeight * b.size,
                        b.angle
                    )
                    parts.add(
                        LayoutEngine.layoutBlock(
                            b.copy(
                                id = newUid(),
                                x = b.x + shift.first,
                                y = b.y + shift.second,
                                text = clean,
                                w = maxOf(14f, LayoutEngine.widthOf(clean, b) + 2f),
                                native = false,
                                fixed = false,
                                changed = true,
                                originalFont = null,
                                ocr = false
                            ),
                            page
                        )
                    )
                }
                prefix += raw
            }
        }
        if (parts.size < 2) {
            showToast("Selecciona una parte del texto dentro de una línea.")
            return
        }
        val nextPage = LayoutEngine.updateBlock(page, b.id, null)
        val list = st.pages.toMutableList()
        list[st.pageIndex] = nextPage.copy(blocks = nextPage.blocks + parts)
        pushSnapshot(list, st.pageIndex, parts.first().id)
        _ui.update { it.copy(editing = false) }
        showToast("Texto separado en cuadros independientes.")
    }

    fun insertImageFromUri(uri: Uri) {
        val page = _ui.value.currentPage ?: return
        viewModelScope.launch {
            try {
                val block = withContext(Dispatchers.IO) {
                    val cr = getApplication<Application>().contentResolver
                    val mime = cr.getType(uri) ?: "image/jpeg"
                    val raw = cr.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("No se pudo leer la imagen.")
                    val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size)
                        ?: throw IllegalArgumentException("Elige una imagen JPG o PNG válida.")
                    val maxDim = 1600f
                    val scaleDown = minOf(maxDim / bmp.width, maxDim / bmp.height, 1f)
                    val outBmp = if (scaleDown < 1f) {
                        Bitmap.createScaledBitmap(bmp, (bmp.width * scaleDown).toInt(), (bmp.height * scaleDown).toInt(), true)
                    } else bmp
                    val baos = ByteArrayOutputStream()
                    val outMime = if (mime.contains("png")) {
                        outBmp.compress(Bitmap.CompressFormat.PNG, 100, baos); "image/png"
                    } else {
                        outBmp.compress(Bitmap.CompressFormat.JPEG, 88, baos); "image/jpeg"
                    }
                    val factor = minOf((page.w * 0.45f) / outBmp.width, (page.h * 0.45f) / outBmp.height, 1f)
                    val w = outBmp.width * factor
                    val h = outBmp.height * factor
                    val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    if (outBmp !== bmp) outBmp.recycle()
                    bmp.recycle()
                    LayoutEngine.freshBlock((page.w - w) / 2f, (page.h - h) / 2f).copy(
                        kind = BlockKind.IMAGE,
                        w = w,
                        h = h,
                        text = "",
                        imageBytesBase64 = b64,
                        imageMime = outMime,
                        changed = true
                    )
                }
                insertBlock(block, edit = false)
            } catch (e: Exception) {
                _ui.update { it.copy(modal = ModalState.Error(e.message ?: "No se pudo insertar la imagen.")) }
            }
        }
    }

    // --- Search & Replace ---

    fun toggleFind() = _ui.update {
        val open = !it.findOpen
        it.copy(findOpen = open, mode = EditorMode.EDIT, findQuery = "", findReplace = "", searchHits = emptyList(), currentMatchIdx = 0)
    }

    fun updateFind(query: String? = null, replace: String? = null, matchCase: Boolean? = null) {
        _ui.update {
            it.copy(
                findQuery = query ?: it.findQuery,
                findReplace = replace ?: it.findReplace,
                matchCase = matchCase ?: it.matchCase
            )
        }
        recomputeSearch()
    }

    private fun recomputeSearch() {
        val st = _ui.value
        if (!st.findOpen || st.findQuery.isEmpty()) {
            _ui.update { it.copy(searchHits = emptyList(), currentMatchIdx = 0) }
            return
        }
        val needle = if (st.matchCase) st.findQuery else st.findQuery.lowercase()
        val hits = mutableListOf<SearchHit>()
        st.pages.forEachIndexed { idx, p ->
            p.blocks.filter { it.kind == BlockKind.TEXT }.forEach { b ->
                val hay = if (st.matchCase) b.text else b.text.lowercase()
                var at = hay.indexOf(needle)
                while (at >= 0) {
                    hits.add(SearchHit(idx, b.id, at))
                    at = hay.indexOf(needle, at + needle.length)
                }
            }
        }
        _ui.update { it.copy(searchHits = hits, currentMatchIdx = if (hits.isEmpty()) 0 else it.currentMatchIdx.coerceIn(0, hits.lastIndex)) }
    }

    fun jumpToMatch(index: Int) {
        val hits = _ui.value.searchHits
        if (hits.isEmpty()) return
        val wrapped = ((index % hits.size) + hits.size) % hits.size
        val hit = hits[wrapped]
        _ui.update { it.copy(currentMatchIdx = wrapped, pageIndex = hit.pageIndex, selectedId = hit.blockId, editing = false) }
    }

    fun replaceMatches(all: Boolean) {
        val st = _ui.value
        if (st.searchHits.isEmpty() || st.findQuery.isEmpty()) return
        val list = st.pages.toMutableList()
        val targets = if (all) st.searchHits.reversed() else listOf(st.searchHits[st.currentMatchIdx.coerceIn(0, st.searchHits.lastIndex)])
        for (hit in targets) {
            list[hit.pageIndex] = LayoutEngine.updateBlock(list[hit.pageIndex], hit.blockId, { b ->
                val end = (hit.at + st.findQuery.length).coerceAtMost(b.text.length)
                b.copy(text = b.text.substring(0, hit.at.coerceAtMost(b.text.length)) + st.findReplace + b.text.substring(end))
            })
        }
        val first = targets.last()
        pushSnapshot(list, first.pageIndex, first.blockId)
        showToast(if (all) "Se reemplazaron ${targets.size} coincidencias." else "Texto reemplazado.")
    }

    // --- OCR ---

    fun askOcr() {
        val st = _ui.value
        val p = st.currentPage ?: return
        val scans = st.pages.count { LayoutEngine.scanCandidate(it) }
        if (scans > 0 || p.hasImages || LayoutEngine.hasNewImage(p)) {
            _ui.update { it.copy(ocrWholeScan = !LayoutEngine.scanCandidate(p) && scans > 0, modal = ModalState.Ocr) }
        } else if (p.ocr != null) {
            showToast("Esta página ya tiene OCR. Deshaz el reconocimiento para repetirlo.")
        } else if (p.blocks.any { it.kind == BlockKind.TEXT }) {
            showToast("El texto ya es editable. Toca un cuadro para cambiarlo.")
        } else {
            showToast("Añade una imagen o abre un PDF escaneado para reconocer texto.")
        }
    }

    fun updateOcrOptions(lang: String? = null, mode: String? = null, whole: Boolean? = null) = _ui.update {
        it.copy(ocrLang = lang ?: it.ocrLang, ocrMode = mode ?: it.ocrMode, ocrWholeScan = whole ?: it.ocrWholeScan)
    }

    fun runOcr() {
        val st = _ui.value
        val doc = st.doc ?: return
        _ui.update { it.copy(modal = null, busy = "Reconociendo texto en este dispositivo…") }
        viewModelScope.launch {
            try {
                val list = st.pages.toMutableList()
                val targets = list.indices.filter { idx ->
                    if (st.ocrWholeScan) LayoutEngine.scanCandidate(list[idx]) else idx == st.pageIndex
                }.ifEmpty { listOf(st.pageIndex) }
                var totalLines = 0
                var firstIdx = -1
                for ((step, idx) in targets.withIndex()) {
                    _ui.update { it.copy(busy = "Reconociendo página ${step + 1} de ${targets.size}…") }
                    val page = list[idx]
                    val bmp = withContext(Dispatchers.IO) {
                        val srcIdx = page.src ?: return@withContext null
                        engine.renderPageBitmap(doc.key, srcIdx, 1400)
                    } ?: continue
                    val blocks = try {
                        OcrEngine.recognize(bmp, page)
                    } finally {
                        bmp.recycle()
                    }
                    if (blocks.isNotEmpty()) {
                        list[idx] = page.copy(
                            recognized = blocks,
                            blocks = blocks + page.blocks,
                            ocr = st.ocrLang,
                            ocrMode = st.ocrMode
                        )
                        totalLines += blocks.size
                        if (firstIdx < 0) firstIdx = idx
                    }
                }
                if (firstIdx < 0) {
                    throw IllegalStateException("No se detectó texto nuevo en las imágenes. Comprueba la nitidez del escaneo.")
                }
                pushSnapshot(list, firstIdx, list[firstIdx].blocks.firstOrNull()?.id)
                _ui.update { it.copy(busy = "", mode = EditorMode.EDIT) }
                showToast("$totalLines líneas reconocidas. Revisa el texto antes de guardar.")
            } catch (e: Exception) {
                _ui.update { it.copy(busy = "", modal = ModalState.Error(e.message ?: "Error en el reconocimiento OCR.")) }
            }
        }
    }

    // --- Export / Save ---

    fun openExportFormat(fmt: ExportFormat) = _ui.update {
        it.copy(exportFormat = fmt, exportScope = "all", exportRange = "", exportError = "", modal = ModalState.Convert)
    }

    fun updateExportOptions(
        format: ExportFormat? = null,
        scope: String? = null,
        range: String? = null,
        wordLayout: Boolean? = null,
        dpi: Int? = null
    ) = _ui.update {
        it.copy(
            exportFormat = format ?: it.exportFormat,
            exportScope = scope ?: it.exportScope,
            exportRange = range ?: it.exportRange,
            exportWordLayout = wordLayout ?: it.exportWordLayout,
            exportDpi = dpi ?: it.exportDpi,
            exportError = ""
        )
    }

    fun requestExportPdf(asProject: Boolean = false, skipWarning: Boolean = false) {
        val st = _ui.value
        val doc = st.doc ?: return
        if (!skipWarning && !asProject) {
            val badPages = st.pages.mapIndexedNotNull { idx, p ->
                if (p.blocks.any { LayoutEngine.blockIssue(p, it).isNotEmpty() }) idx + 1 else null
            }
            if (badPages.isNotEmpty()) {
                _ui.update {
                    it.copy(
                        modal = ModalState.Warning(
                            "Hay cuadros que se superponen o salen del papel en las páginas ${badPages.joinToString(", ")}. Puedes revisarlos en Vista previa antes de exportar."
                        )
                    )
                }
                return
            }
        }
        _ui.update { it.copy(modal = null, busy = if (asProject) "Guardando proyecto…" else "Preparando PDF…") }
        viewModelScope.launch {
            try {
                val baseName = doc.name.replace(Regex("\\.pdf$", RegexOption.IGNORE_CASE), "")
                val bytes = withContext(Dispatchers.IO) {
                    val pdfBytes = engine.exportPdfBytes(doc.key, st.pages)
                    if (asProject) ProjectCodec.encode(doc, st.pages, pdfBytes) else pdfBytes
                }
                val fileName = baseName + if (asProject) ".pliego" else " - editado.pdf"
                val mime = if (asProject) "application/octet-stream" else "application/pdf"
                _ui.update {
                    it.copy(
                        busy = "",
                        pendingSave = PendingFileSave(fileName, mime, bytes) {
                            _ui.update { s -> s.copy(dirty = false) }
                            showToast("Guardado · $fileName")
                        }
                    )
                }
            } catch (e: Exception) {
                _ui.update { it.copy(busy = "", modal = ModalState.Error(e.message ?: "No se pudo exportar.")) }
            }
        }
    }

    fun runFormatExport() {
        val st = _ui.value
        val doc = st.doc ?: return
        val rangeStr = when (st.exportScope) {
            "current" -> (st.pageIndex + 1).toString()
            "custom" -> st.exportRange
            else -> ""
        }
        if (st.exportScope == "custom" && rangeStr.isBlank()) {
            _ui.update { it.copy(exportError = "Escribe las páginas que quieres exportar.") }
            return
        }
        val indices = LayoutEngine.parsePageRange(rangeStr, st.pages.size)
        if (indices.isEmpty()) {
            _ui.update { it.copy(exportError = "Indica un intervalo válido, por ejemplo 1-3, 5.") }
            return
        }
        _ui.update { it.copy(modal = null, busy = "Exportando ${st.exportFormat.label}…") }
        viewModelScope.launch {
            try {
                val baseName = doc.name.replace(Regex("\\.pdf$", RegexOption.IGNORE_CASE), "")
                val (bytes, name, mime) = withContext(Dispatchers.IO) {
                    val renderer: (Int, Int) -> Bitmap? = { pIdx, w ->
                        st.pages[pIdx].src?.let { engine.renderPageBitmap(doc.key, it, w) }
                    }
                    when (st.exportFormat) {
                        ExportFormat.TXT -> Triple(OfficeExportEngine.exportTxt(st.pages, indices), "$baseName.txt", "text/plain")
                        ExportFormat.DOCX -> Triple(
                            OfficeExportEngine.exportDocx(st.pages, indices, st.exportWordLayout, renderer),
                            "$baseName.docx",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                        )
                        ExportFormat.XLSX -> Triple(
                            OfficeExportEngine.exportXlsx(st.pages, indices, renderer),
                            "$baseName.xlsx",
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        )
                        ExportFormat.PNG, ExportFormat.JPG -> {
                            val (data, outName) = OfficeExportEngine.exportImages(renderer, indices, st.pages, st.exportFormat.ext, st.exportDpi, baseName)
                            val m = when {
                                outName.endsWith(".zip") -> "application/zip"
                                st.exportFormat == ExportFormat.PNG -> "image/png"
                                else -> "image/jpeg"
                            }
                            Triple(data, outName, m)
                        }
                    }
                }
                _ui.update {
                    it.copy(
                        busy = "",
                        pendingSave = PendingFileSave(name, mime, bytes) {
                            showToast("Exportado · $name")
                        }
                    )
                }
            } catch (e: Exception) {
                _ui.update { it.copy(busy = "", exportError = e.message ?: "Error al exportar.", modal = ModalState.Convert) }
            }
        }
    }

    fun writePendingSave(uri: Uri) {
        val pending = _ui.value.pendingSave ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(pending.bytes)
                    } ?: throw IllegalStateException("No se pudo escribir el archivo.")
                }
                pending.onSaved()
            } catch (e: Exception) {
                showToast(e.message ?: "Error al guardar el archivo.")
            } finally {
                _ui.update { it.copy(pendingSave = null) }
            }
        }
    }

    fun clearPendingSave() = _ui.update { it.copy(pendingSave = null) }

    fun saveQuickBytes(name: String, mime: String, bytes: ByteArray, msg: String) {
        _ui.update {
            it.copy(pendingSave = PendingFileSave(name, mime, bytes) { showToast(msg) })
        }
    }

    // --- PDF Toolbox ---

    fun runTool(
        action: ToolAction,
        applyToDoc: Boolean,
        range: String,
        degrees: Int,
        startNum: Int,
        position: String,
        markText: String,
        opacity: Float,
        newPassword: String,
        extraPdfUri: Uri?,
        onDiffReady: (DiffReport) -> Unit = {}
    ) {
        val st = _ui.value
        val doc = st.doc ?: return
        _ui.update { it.copy(busy = "Procesando ${action.title}…") }
        viewModelScope.launch {
            try {
                if (action == ToolAction.TXT) {
                    val text = st.pages.mapIndexed { idx, p ->
                        "Página ${idx + 1}\n\n" + StructureModel.readingOrder(p).joinToString("\n") { it.text }
                    }.joinToString("\n\n")
                    val baseName = doc.name.replace(Regex("\\.pdf$", RegexOption.IGNORE_CASE), "")
                    _ui.update { it.copy(busy = "") }
                    saveQuickBytes("$baseName - Texto.txt", "text/plain", ("\uFEFF" + text).toByteArray(), "Texto guardado.")
                    return@launch
                }
                val baseBytes = withContext(Dispatchers.IO) { engine.exportPdfBytes(doc.key, st.pages) }
                if (action == ToolAction.COMPARE) {
                    val uri = extraPdfUri ?: throw IllegalArgumentException("Selecciona el segundo PDF.")
                    val (otherName, otherBytes) = withContext(Dispatchers.IO) { readUri(uri) }
                    val report = withContext(Dispatchers.IO) { engine.comparePdfs(baseBytes, doc.password, otherBytes, otherName) }
                    _ui.update { it.copy(busy = "", diffReport = report) }
                    onDiffReady(report)
                    return@launch
                }
                val chosen = LayoutEngine.parsePageRange(range, st.pages.size)
                if (action in setOf(ToolAction.EXTRACT, ToolAction.ROTATE, ToolAction.NUMBER, ToolAction.WATERMARK) && chosen.isEmpty()) {
                    throw IllegalArgumentException("Indica un intervalo válido, por ejemplo 1-3, 5.")
                }
                var outPass = doc.password
                val resultBytes = withContext(Dispatchers.IO) {
                    when (action) {
                        ToolAction.MERGE -> {
                            val uri = extraPdfUri ?: throw IllegalArgumentException("Selecciona el segundo PDF.")
                            val (_, extraBytes) = readUri(uri)
                            engine.mergePdf(baseBytes, doc.password, extraBytes)
                        }
                        ToolAction.EXTRACT -> engine.extractPages(baseBytes, doc.password, chosen)
                        ToolAction.ROTATE -> engine.rotatePages(baseBytes, doc.password, chosen, degrees)
                        ToolAction.NUMBER -> engine.numberPages(baseBytes, doc.password, chosen, startNum, position)
                        ToolAction.WATERMARK -> engine.watermarkPages(baseBytes, doc.password, chosen, markText, opacity)
                        ToolAction.PROTECT -> {
                            outPass = newPassword
                            engine.protectPdf(baseBytes, doc.password, newPassword)
                        }
                        ToolAction.COMPRESS -> engine.compressPdf(baseBytes, doc.password)
                        else -> baseBytes
                    }
                }
                if (action == ToolAction.COMPRESS && resultBytes.size >= baseBytes.size) {
                    _ui.update { it.copy(busy = "") }
                    showToast("Ya estaba optimizado. Se conservó el documento actual.")
                    return@launch
                }
                if (applyToDoc) {
                    val nextDoc = withContext(Dispatchers.IO) { engine.registerPdf(resultBytes, doc.name, outPass) }
                    val focus = when (action) {
                        ToolAction.EXTRACT -> 0
                        ToolAction.MERGE -> st.pages.size
                        else -> st.pageIndex
                    }.coerceIn(0, (nextDoc.pages.size - 1).coerceAtLeast(0))
                    val status = when (action) {
                        ToolAction.COMPRESS -> "${LayoutEngine.formatBytes(baseBytes.size.toLong())} → ${LayoutEngine.formatBytes(resultBytes.size.toLong())}"
                        ToolAction.PROTECT -> "Protección activada al exportar"
                        else -> "${action.title} · Cambio aplicado"
                    }
                    _ui.update { it.copy(busy = "") }
                    commitDocumentRevision(nextDoc, nextDoc.pages, focus, status)
                } else {
                    val baseName = doc.name.replace(Regex("\\.pdf$", RegexOption.IGNORE_CASE), "")
                    _ui.update { it.copy(busy = "") }
                    saveQuickBytes("$baseName - ${action.suffix}.pdf", "application/pdf", resultBytes, "Copia preparada.")
                }
            } catch (e: Exception) {
                _ui.update { it.copy(busy = "", modal = ModalState.Error(e.message ?: "No se pudo completar la operación.")) }
            }
        }
    }

    // --- Structure Apply ---

    fun applyStructure(nextPages: List<Sheet>, focusPage: Int, info: String) {
        pushSnapshot(nextPages, focusPage, null)
        _ui.update { it.copy(showStructure = false) }
        showToast(info)
    }

    // --- AI Assistant ---

    fun refreshAiCatalog() {
        val host = _ui.value.aiOllamaHost
        viewModelScope.launch {
            _ui.update { it.copy(aiLoadingCatalog = true, aiError = "") }
            val catalog = AiAssistantEngine.loadCatalog(host)
            _ui.update { st ->
                val ollama = catalog.providers.find { it.id == "ollama" }
                val firstLocal = ollama?.models?.firstOrNull { !it.cloud }?.id.orEmpty()
                val curModels = st.aiModels.toMutableMap()
                if (curModels["ollama"].isNullOrEmpty() && firstLocal.isNotEmpty()) {
                    curModels["ollama"] = firstLocal
                }
                st.copy(
                    aiCatalog = catalog,
                    aiLoadingCatalog = false,
                    aiModels = curModels,
                    aiEmbedModel = if (st.aiEmbedModel in catalog.embeddings) st.aiEmbedModel else catalog.embeddings.firstOrNull().orEmpty()
                )
            }
        }
    }

    fun updateAiSettings(
        provider: String? = null,
        ollamaHost: String? = null,
        model: String? = null,
        apiKey: String? = null,
        embedModel: String? = null
    ) {
        _ui.update { st ->
            val p = provider ?: st.aiProvider
            val nextModels = if (model != null) st.aiModels + (p to model) else st.aiModels
            val nextKeys = if (apiKey != null) st.aiKeys + (p to apiKey) else st.aiKeys
            st.copy(
                aiProvider = p,
                aiOllamaHost = ollamaHost ?: st.aiOllamaHost,
                aiModels = nextModels,
                aiKeys = nextKeys,
                aiEmbedModel = embedModel ?: st.aiEmbedModel,
                aiError = ""
            )
        }
    }

    fun submitAiRequest(req: PendingAiRequest, confirmed: Boolean = false) {
        if ((req.cloud || req.viaLan) && !confirmed) {
            _ui.update { it.copy(aiPending = req, aiError = "") }
            return
        }
        aiJob?.cancel()
        _ui.update { it.copy(aiPending = null, aiBusy = true, aiError = "", aiResult = null) }
        aiJob = viewModelScope.launch {
            try {
                if (req.task == AiTask.SEMANTIC) {
                    val indices = AiAssistantEngine.semanticSearch(req)
                    val hits = indices.mapNotNull { req.searchParts?.getOrNull(it) }
                    _ui.update { it.copy(aiBusy = false, aiHits = hits) }
                } else {
                    val key = _ui.value.aiKeys[req.provider].orEmpty()
                    val text = AiAssistantEngine.generate(req, key)
                    val entry = AiResult(
                        title = req.title,
                        question = req.instruction,
                        text = text,
                        model = req.model,
                        pages = req.pages,
                        pageIds = req.pageIds,
                        partial = req.partial,
                        target = req.target
                    )
                    _ui.update { st ->
                        st.copy(
                            aiBusy = false,
                            aiResult = entry,
                            aiHistory = (listOf(entry) + st.aiHistory).take(20)
                        )
                    }
                }
            } catch (e: Exception) {
                _ui.update { it.copy(aiBusy = false, aiError = e.message ?: "No se pudo completar la consulta de IA.") }
            }
        }
    }

    fun cancelAi() {
        aiJob?.cancel()
        aiJob = null
        _ui.update { it.copy(aiBusy = false, aiPending = null) }
    }

    fun clearAiResult() = _ui.update { it.copy(aiResult = null, aiError = "") }
    fun selectAiHistory(entry: AiResult) = _ui.update { it.copy(aiResult = entry, aiError = "") }
    fun clearAiHistory() = _ui.update { it.copy(aiHistory = emptyList(), aiResult = null) }
    fun clearAiHits() = _ui.update { it.copy(aiHits = emptyList()) }
    fun setAiError(msg: String) = _ui.update { it.copy(aiError = msg) }

    fun applyAiReplacement(target: AiTarget, newText: String, newSize: Float?) {
        val st = _ui.value
        val pIdx = st.pages.indexOfFirst { it.uid == target.pageId }
        if (pIdx < 0) return
        val orig = st.pages[pIdx].blocks.find { it.id == target.blockId }
        if (orig == null || orig.text != target.before) {
            showToast("El texto cambió. Genera otra propuesta.")
            return
        }
        val list = st.pages.toMutableList()
        list[pIdx] = LayoutEngine.updateBlock(list[pIdx], orig.id, { b ->
            val updated = b.copy(text = StructureModel.replacedText(target, newText))
            if (newSize != null) updated.copy(size = newSize, fixed = true) else updated
        })
        pushSnapshot(list, pIdx, orig.id)
        _ui.update { it.copy(showAi = false, editing = false) }
        showToast("Cambio aplicado. Puedes deshacerlo.")
    }

    fun insertAiAsNewPage(text: String, title: String) {
        val extra = StructureModel.responsePages(text, title)
        if (extra.isEmpty()) return
        val st = _ui.value
        val list = st.pages.toMutableList()
        val at = (st.pageIndex + 1).coerceAtMost(list.size)
        list.addAll(at, extra)
        pushSnapshot(list, at, extra.first().blocks.getOrNull(1)?.id)
        _ui.update { it.copy(showAi = false, editing = false) }
        showToast("Respuesta insertada en ${extra.size} pág.")
    }

    fun discussDiffInAi() {
        _ui.update { it.copy(activeTool = null, showAi = true, aiResult = null, aiError = "") }
    }
}
