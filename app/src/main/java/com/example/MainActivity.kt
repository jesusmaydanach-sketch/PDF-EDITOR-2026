package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.EditorMode
import com.example.model.ToolAction
import com.example.ui.EditorUiState
import com.example.ui.EditorViewModel
import com.example.ui.ModalState
import com.example.ui.components.AssistantPanel
import com.example.ui.components.BusyOverlay
import com.example.ui.components.EditorModals
import com.example.ui.components.InspectorPanel
import com.example.ui.components.PagesPanel
import com.example.ui.components.PdfWorkspaceCanvas
import com.example.ui.components.PliegoDocumentToolBar
import com.example.ui.components.PliegoFindBar
import com.example.ui.components.PliegoFooter
import com.example.ui.components.PliegoHeader
import com.example.ui.components.PliegoModeStrip
import com.example.ui.components.PliegoToolbar
import com.example.ui.components.StructureDialog
import com.example.ui.components.ToastPill
import com.example.ui.components.ToolboxDialog
import com.example.ui.theme.PliegoColors
import com.example.ui.theme.PliegoTheme

class MainActivity : ComponentActivity() {
    private val viewModel: EditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)

        setContent {
            PliegoTheme {
                val state by viewModel.ui.collectAsStateWithLifecycle()
                PliegoEditorScreen(state = state, viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            viewModel.openUri(uri)
        }
    }
}

@Composable
private fun PliegoEditorScreen(
    state: EditorUiState,
    viewModel: EditorViewModel
) {
    val context = LocalContext.current
    var extraPdfUri by remember(state.activeTool) { mutableStateOf<Uri?>(null) }
    var extraPdfName by remember(state.activeTool) { mutableStateOf("") }

    // SAF OpenDocument for main PDF / .pliego
    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.openUri(uri)
    }

    // SAF OpenDocument for Merge / Compare second PDF
    val openExtraPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            extraPdfUri = uri
            var name = "Documento.pdf"
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx)?.let { name = it }
                }
            }
            extraPdfName = name
        }
    }

    // Zero-permission Photo Picker for inserting images
    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.insertImageFromUri(uri)
    }

    // SAF CreateDocument for saving PDF / .pliego / DOCX / XLSX / PNG / JPG / ZIP / TXT / CSV
    val pendingSave = state.pendingSave
    val saveDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(pendingSave?.mimeType ?: "application/pdf")
    ) { uri ->
        if (uri != null) viewModel.writePendingSave(uri) else viewModel.clearPendingSave()
    }

    LaunchedEffect(pendingSave) {
        if (pendingSave != null) {
            saveDocLauncher.launch(pendingSave.suggestedName)
        }
    }

    // Back button handling for overlays and sub-modes
    BackHandler(enabled = state.showStructure) {
        viewModel.openStructure(false)
    }
    BackHandler(enabled = !state.showStructure && state.activeTool != null) {
        viewModel.openTool(null)
    }
    BackHandler(enabled = !state.showStructure && state.activeTool == null && state.showAi) {
        viewModel.toggleAi(false)
    }
    BackHandler(enabled = !state.showStructure && state.activeTool == null && !state.showAi && state.showRight) {
        viewModel.toggleRight(false)
    }
    BackHandler(enabled = !state.showStructure && state.activeTool == null && !state.showAi && !state.showRight && state.showLeft) {
        viewModel.toggleLeft(false)
    }
    BackHandler(enabled = !state.showStructure && state.activeTool == null && !state.showAi && !state.showRight && !state.showLeft && state.findOpen) {
        viewModel.toggleFind()
    }
    BackHandler(enabled = !state.showStructure && state.activeTool == null && !state.showAi && !state.showRight && !state.showLeft && !state.findOpen && state.mode == EditorMode.PREVIEW) {
        viewModel.setMode(EditorMode.EDIT)
    }

    Scaffold(
        containerColor = PliegoColors.CanvasBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(PliegoColors.White)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            val isExpanded = maxWidth >= 840.dp
            val preview = state.mode == EditorMode.PREVIEW

            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                PliegoHeader(
                    state = state,
                    isExpanded = isExpanded,
                    onOpenRequest = viewModel::requestOpen,
                    onRename = { viewModel.openModal(ModalState.Rename) },
                    onSaveProject = { viewModel.requestExportPdf(asProject = true, skipWarning = true) },
                    onHelp = { viewModel.openModal(ModalState.Help) },
                    onToggleAi = { viewModel.toggleAi() },
                    onTogglePreview = {
                        viewModel.setMode(if (preview) EditorMode.EDIT else EditorMode.PREVIEW)
                    },
                    onPickFile = {
                        openDocLauncher.launch(arrayOf("application/pdf", "application/octet-stream", "*/*"))
                    },
                    onExportPdf = { viewModel.requestExportPdf(asProject = false, skipWarning = false) },
                    onExportFormat = { fmt -> viewModel.openExportFormat(fmt) }
                )

                // Undo / Redo / Zoom / Panels Toolbar
                PliegoToolbar(
                    state = state,
                    onTogglePages = { viewModel.toggleLeft() },
                    onUndo = viewModel::undo,
                    onRedo = viewModel::redo,
                    onZoomIn = { viewModel.zoomBy(15f) },
                    onZoomOut = { viewModel.zoomBy(-15f) },
                    onZoomSpec = viewModel::setZoom,
                    onToggleProperties = { viewModel.toggleRight() }
                )

                // Edit Mode Strip
                PliegoModeStrip(
                    state = state,
                    onMode = viewModel::setMode,
                    onInsertImage = {
                        pickImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onOcr = viewModel::askOcr,
                    onFind = viewModel::toggleFind,
                    onStructure = { viewModel.openStructure(true) },
                    onToggleTools = viewModel::toggleTools
                )

                // Document Tools Grid / Strip
                PliegoDocumentToolBar(
                    visible = !preview && state.showTools && !state.findOpen,
                    isExpanded = isExpanded,
                    onSelect = viewModel::openTool
                )

                // Find & Replace Bar
                PliegoFindBar(
                    state = state,
                    onQueryChange = { q -> viewModel.updateFind(query = q) },
                    onReplaceChange = { r -> viewModel.updateFind(replace = r) },
                    onToggleCase = { viewModel.updateFind(matchCase = !state.matchCase) },
                    onPrev = { viewModel.jumpToMatch(state.currentMatchIdx - 1) },
                    onNext = { viewModel.jumpToMatch(state.currentMatchIdx + 1) },
                    onReplaceOne = { viewModel.replaceMatches(all = false) },
                    onReplaceAll = { viewModel.replaceMatches(all = true) },
                    onClose = viewModel::toggleFind
                )

                // Main Workspace Area
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        // Persistent left rail on tablets/foldables
                        if (isExpanded && !preview && state.doc != null) {
                            PagesPanel(
                                sessionKey = state.doc.key,
                                pages = state.pages,
                                currentIndex = state.pageIndex,
                                renderThumbnail = viewModel::renderBitmapCached,
                                onSelectPage = { idx -> viewModel.goToPage(idx) },
                                onArrangePage = viewModel::arrangePage,
                                onClose = null,
                                modifier = Modifier.width(210.dp)
                            )
                        }

                        // Central PDF Canvas
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(PliegoColors.CanvasBg)
                        ) {
                            PdfWorkspaceCanvas(
                                state = state,
                                renderPage = viewModel::renderBitmapCached,
                                onEffectiveZoom = viewModel::setEffectivePercent,
                                onPinchZoom = viewModel::zoomBy,
                                onSelectBlock = viewModel::selectBlock,
                                onUpdateBlock = viewModel::updateSelectedBlock,
                                onSelectionRange = viewModel::setSelectionRange,
                                onDrawCreate = { x, y, w, h -> viewModel.addBlockAt(x, y, w, h) }
                            )
                        }

                        // Persistent right rail on tablets/foldables
                        if (isExpanded && !preview) {
                            if (state.showAi) {
                                AssistantPanel(
                                    state = state,
                                    onClose = { viewModel.toggleAi(false) },
                                    onRefreshCatalog = viewModel::refreshAiCatalog,
                                    onUpdateSettings = viewModel::updateAiSettings,
                                    onSubmit = viewModel::submitAiRequest,
                                    onCancel = viewModel::cancelAi,
                                    onClearResult = viewModel::clearAiResult,
                                    onSelectHistory = viewModel::selectAiHistory,
                                    onClearHistory = viewModel::clearAiHistory,
                                    onClearHits = viewModel::clearAiHits,
                                    onSetError = viewModel::setAiError,
                                    onJumpToPage = { idx -> viewModel.goToPage(idx) },
                                    onApplyReplacement = viewModel::applyAiReplacement,
                                    onInsertNewPage = viewModel::insertAiAsNewPage,
                                    onToast = viewModel::showToast,
                                    modifier = Modifier.width(340.dp)
                                )
                            } else {
                                InspectorPanel(
                                    page = state.currentPage,
                                    block = state.selectedBlock,
                                    editing = state.editing,
                                    selectionRange = state.selectionRange,
                                    fonts = state.doc?.fonts.orEmpty(),
                                    onSelectBlock = viewModel::selectBlock,
                                    onUpdateBlock = viewModel::updateSelectedBlock,
                                    onAddText = { viewModel.addBlockAt(64f, 120f) },
                                    onAskOcr = viewModel::askOcr,
                                    onDuplicate = viewModel::duplicateSelected,
                                    onReset = viewModel::resetSelected,
                                    onDelete = viewModel::deleteSelected,
                                    onSplit = viewModel::splitSelected,
                                    onClose = null,
                                    modifier = Modifier.width(290.dp)
                                )
                            }
                        }
                    }

                    // Phone/Compact overlays for Left Pages drawer
                    if (!isExpanded) {
                        val showScrim = state.showLeft || state.showRight || state.showAi
                        androidx.compose.animation.AnimatedVisibility(visible = showScrim, enter = fadeIn(), exit = fadeOut()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0x55182235))
                                    .clickable {
                                        viewModel.toggleLeft(false)
                                        viewModel.toggleRight(false)
                                        viewModel.toggleAi(false)
                                    }
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = state.showLeft && state.doc != null,
                            enter = slideInHorizontally { -it },
                            exit = slideOutHorizontally { -it },
                            modifier = Modifier.align(Alignment.CenterStart)
                        ) {
                            state.doc?.let { doc ->
                                PagesPanel(
                                    sessionKey = doc.key,
                                    pages = state.pages,
                                    currentIndex = state.pageIndex,
                                    renderThumbnail = viewModel::renderBitmapCached,
                                    onSelectPage = { idx ->
                                        viewModel.goToPage(idx)
                                        viewModel.toggleLeft(false)
                                    },
                                    onArrangePage = viewModel::arrangePage,
                                    onClose = { viewModel.toggleLeft(false) },
                                    modifier = Modifier.width(260.dp)
                                )
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = state.showRight,
                            enter = slideInHorizontally { it },
                            exit = slideOutHorizontally { it },
                            modifier = Modifier.align(Alignment.CenterEnd)
                        ) {
                            InspectorPanel(
                                page = state.currentPage,
                                block = state.selectedBlock,
                                editing = state.editing,
                                selectionRange = state.selectionRange,
                                fonts = state.doc?.fonts.orEmpty(),
                                onSelectBlock = viewModel::selectBlock,
                                onUpdateBlock = viewModel::updateSelectedBlock,
                                onAddText = {
                                    viewModel.addBlockAt(64f, 120f)
                                    viewModel.toggleRight(false)
                                },
                                onAskOcr = {
                                    viewModel.toggleRight(false)
                                    viewModel.askOcr()
                                },
                                onDuplicate = viewModel::duplicateSelected,
                                onReset = viewModel::resetSelected,
                                onDelete = viewModel::deleteSelected,
                                onSplit = viewModel::splitSelected,
                                onClose = { viewModel.toggleRight(false) },
                                modifier = Modifier.width(300.dp)
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = state.showAi,
                            enter = slideInHorizontally { it },
                            exit = slideOutHorizontally { it },
                            modifier = Modifier.align(Alignment.CenterEnd)
                        ) {
                            AssistantPanel(
                                state = state,
                                onClose = { viewModel.toggleAi(false) },
                                onRefreshCatalog = viewModel::refreshAiCatalog,
                                onUpdateSettings = viewModel::updateAiSettings,
                                onSubmit = viewModel::submitAiRequest,
                                onCancel = viewModel::cancelAi,
                                onClearResult = viewModel::clearAiResult,
                                onSelectHistory = viewModel::selectAiHistory,
                                onClearHistory = viewModel::clearAiHistory,
                                onClearHits = viewModel::clearAiHits,
                                onSetError = viewModel::setAiError,
                                onJumpToPage = { idx -> viewModel.goToPage(idx) },
                                onApplyReplacement = viewModel::applyAiReplacement,
                                onInsertNewPage = viewModel::insertAiAsNewPage,
                                onToast = viewModel::showToast,
                                modifier = Modifier.fillMaxWidth(0.92f)
                            )
                        }
                    }

                    // Floating Toast Notification
                    ToastPill(
                        message = state.toast,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
                    )
                }

                // Footer page navigation
                PliegoFooter(
                    pageIndex = state.pageIndex,
                    pageCount = state.pages.size,
                    onGoToPage = { idx -> viewModel.goToPage(idx) },
                    onHelp = { viewModel.openModal(ModalState.Help) }
                )
            }

            // Full-screen Structure Dialog
            if (state.showStructure) {
                StructureDialog(
                    pages = state.pages,
                    initialPageIndex = state.pageIndex,
                    onApply = viewModel::applyStructure,
                    onExportCsv = { name, csv ->
                        viewModel.saveQuickBytes(name, "text/csv", csv.toByteArray(Charsets.UTF_8), "Tabla CSV guardada.")
                    },
                    onDismiss = { viewModel.openStructure(false) }
                )
            }

            // PDF Toolbox Dialog
            val activeTool = state.activeTool
            if (activeTool != null) {
                ToolboxDialog(
                    action = activeTool,
                    docName = state.doc?.name.orEmpty(),
                    pages = state.pages,
                    diffReport = state.diffReport,
                    extraPdfUri = extraPdfUri,
                    extraPdfName = extraPdfName,
                    onPickExtraPdf = { openExtraPdfLauncher.launch(arrayOf("application/pdf")) },
                    onDismiss = { viewModel.openTool(null) },
                    onRun = { apply, range, deg, startNum, pos, markText, op, pwd ->
                        viewModel.runTool(
                            action = activeTool,
                            applyToDoc = apply,
                            range = range,
                            degrees = deg,
                            startNum = startNum,
                            position = pos,
                            markText = markText,
                            opacity = op,
                            newPassword = pwd,
                            extraPdfUri = extraPdfUri
                        )
                    },
                    onSaveDiffTxt = { text ->
                        val base = state.doc?.name.orEmpty().replace(Regex("\\.pdf$", RegexOption.IGNORE_CASE), "")
                        viewModel.saveQuickBytes("$base - Diferencias.txt", "text/plain", ("\uFEFF" + text).toByteArray(Charsets.UTF_8), "Informe guardado.")
                    },
                    onDiscussDiffInAi = viewModel::discussDiffInAi,
                    onToast = viewModel::showToast
                )
            }

            // Modals (Convert, Password, Rename, OCR, Help, Discard, Warning, Error)
            EditorModals(
                state = state,
                onDismiss = { viewModel.openModal(null) },
                onUpdateExport = viewModel::updateExportOptions,
                onRunExport = viewModel::runFormatExport,
                onExportPdf = viewModel::requestExportPdf,
                onSubmitPassword = viewModel::submitPassword,
                onRename = viewModel::renameDocument,
                onUpdateOcr = viewModel::updateOcrOptions,
                onRunOcr = viewModel::runOcr,
                onConfirmDiscard = viewModel::confirmDiscardAndOpen,
                onPreviewMode = { viewModel.setMode(EditorMode.PREVIEW) }
            )

            // Busy progress overlay
            BusyOverlay(message = state.busy)
        }
    }
}
