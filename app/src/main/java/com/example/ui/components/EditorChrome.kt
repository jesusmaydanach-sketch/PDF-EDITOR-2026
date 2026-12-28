package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.EditorMode
import com.example.model.ExportFormat
import com.example.model.ToolAction
import com.example.model.ZoomSpec
import com.example.ui.EditorUiState
import com.example.ui.ModalState
import com.example.ui.OpenRequest
import com.example.ui.theme.PliegoColors
import kotlin.math.roundToInt

@Composable
fun PliegoHeader(
    state: EditorUiState,
    isExpanded: Boolean,
    onOpenRequest: (OpenRequest) -> Unit,
    onRename: () -> Unit,
    onSaveProject: () -> Unit,
    onHelp: () -> Unit,
    onToggleAi: () -> Unit,
    onTogglePreview: () -> Unit,
    onPickFile: () -> Unit,
    onExportPdf: () -> Unit,
    onExportFormat: (ExportFormat) -> Unit
) {
    var fileMenu by remember { mutableStateOf(false) }
    var saveMenu by remember { mutableStateOf(false) }
    val preview = state.mode == EditorMode.PREVIEW

    Surface(color = PliegoColors.White, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = if (isExpanded) 18.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isExpanded) 8.dp else 4.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_pliego),
                    contentDescription = stringResource(R.string.cd_brand),
                    modifier = Modifier.size(30.dp)
                )
                if (isExpanded) {
                    Text(
                        "Pliego",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                        color = PliegoColors.Ink
                    )
                    Spacer(Modifier.width(4.dp))
                    Box(Modifier.width(1.dp).height(24.dp).background(PliegoColors.Line))
                }
                Box(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { fileMenu = true }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("file_menu_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (state.doc?.isProtected == true) {
                            Icon(Icons.Default.Shield, contentDescription = "PDF protegido", tint = PliegoColors.FileTeal, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = state.doc?.name ?: "Pliego",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (state.dirty) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(PliegoColors.Blue))
                        }
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.cd_file_menu), tint = PliegoColors.Muted, modifier = Modifier.size(16.dp))
                    }
                    DropdownMenu(expanded = fileMenu, onDismissRequest = { fileMenu = false }) {
                        DropdownMenuItem(text = { Text("Cambiar nombre") }, leadingIcon = { Icon(Icons.Outlined.Edit, null) }, onClick = { fileMenu = false; onRename() })
                        DropdownMenuItem(text = { Text("Nuevo PDF en blanco") }, leadingIcon = { Icon(Icons.Default.NoteAdd, null) }, onClick = { fileMenu = false; onOpenRequest(OpenRequest.Blank) })
                        DropdownMenuItem(text = { Text("Abrir ejemplo") }, leadingIcon = { Icon(Icons.Default.MenuBook, null) }, onClick = { fileMenu = false; onOpenRequest(OpenRequest.Demo) })
                        DropdownMenuItem(text = { Text("Ejemplo de estructura") }, leadingIcon = { Icon(Icons.Default.TableChart, null) }, onClick = { fileMenu = false; onOpenRequest(OpenRequest.Structure) })
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text("Guardar proyecto") }, leadingIcon = { Icon(Icons.Default.Save, null) }, onClick = { fileMenu = false; onSaveProject() })
                        DropdownMenuItem(text = { Text("Ayuda y gestos") }, leadingIcon = { Icon(Icons.Default.HelpOutline, null) }, onClick = { fileMenu = false; onHelp() })
                    }
                }

                // AI launch pill
                Surface(
                    onClick = onToggleAi,
                    color = if (state.showAi) PliegoColors.AiPurpleSelected else PliegoColors.AiPurpleBg,
                    border = BorderStroke(1.dp, if (state.showAi) PliegoColors.AiPurple.copy(alpha = 0.5f) else PliegoColors.AiPurpleBorder),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("ai_assistant_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (isExpanded) 12.dp else 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = stringResource(R.string.cd_ai_assistant), tint = PliegoColors.AiPurple, modifier = Modifier.size(18.dp))
                        if (isExpanded) {
                            Text("Asistente IA", style = MaterialTheme.typography.labelLarge, color = PliegoColors.AiPurple)
                        }
                    }
                }

                // Preview button
                IconButton(onClick = onTogglePreview, modifier = Modifier.testTag("preview_button")) {
                    Icon(
                        if (preview) Icons.AutoMirrored.Filled.ArrowBack else Icons.Outlined.Visibility,
                        contentDescription = stringResource(R.string.cd_preview),
                        tint = if (preview) PliegoColors.Blue else PliegoColors.MutedDark,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Open PDF button
                Surface(
                    onClick = onPickFile,
                    color = PliegoColors.White,
                    border = BorderStroke(1.dp, PliegoColors.LineStrong),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("open_pdf_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (isExpanded) 11.dp else 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = stringResource(R.string.cd_open_pdf), tint = PliegoColors.InkBody, modifier = Modifier.size(18.dp))
                        if (isExpanded) Text("Abrir PDF", style = MaterialTheme.typography.labelLarge)
                    }
                }

                // Split Export button
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(PliegoColors.Blue),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onExportPdf() }
                                .padding(start = if (isExpanded) 12.dp else 9.dp, end = if (isExpanded) 10.dp else 7.dp, top = 7.dp, bottom = 7.dp)
                                .testTag("export_pdf_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = stringResource(R.string.cd_export_pdf), tint = Color.White, modifier = Modifier.size(18.dp))
                            if (isExpanded) Text("Exportar PDF", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                        Box(Modifier.width(1.dp).height(24.dp).background(Color.White.copy(alpha = 0.35f)))
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { saveMenu = true }
                                .padding(horizontal = 6.dp, vertical = 7.dp)
                                .testTag("export_options_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = stringResource(R.string.cd_export_options), tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                    DropdownMenu(expanded = saveMenu, onDismissRequest = { saveMenu = false }) {
                        DropdownMenuItem(text = { Text("Descargar PDF") }, leadingIcon = { Icon(Icons.Default.FileDownload, null) }, onClick = { saveMenu = false; onExportPdf() })
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text("Imágenes PNG o JPG") }, leadingIcon = { Icon(Icons.Outlined.Image, null) }, onClick = { saveMenu = false; onExportFormat(ExportFormat.PNG) })
                        DropdownMenuItem(text = { Text("Word (.docx)") }, leadingIcon = { Icon(Icons.Outlined.Description, null) }, onClick = { saveMenu = false; onExportFormat(ExportFormat.DOCX) })
                        DropdownMenuItem(text = { Text("Excel (.xlsx)") }, leadingIcon = { Icon(Icons.Default.TableChart, null) }, onClick = { saveMenu = false; onExportFormat(ExportFormat.XLSX) })
                        DropdownMenuItem(text = { Text("Texto (.txt)") }, leadingIcon = { Icon(Icons.Default.Title, null) }, onClick = { saveMenu = false; onExportFormat(ExportFormat.TXT) })
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text("Guardar proyecto editable") }, leadingIcon = { Icon(Icons.Default.Save, null) }, onClick = { saveMenu = false; onSaveProject() })
                    }
                }
            }
            HorizontalDivider(color = PliegoColors.Line)
        }
    }
}

@Composable
fun PliegoToolbar(
    state: EditorUiState,
    onTogglePages: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onZoomSpec: (ZoomSpec) -> Unit,
    onToggleProperties: () -> Unit
) {
    var zoomMenu by remember { mutableStateOf(false) }
    val preview = state.mode == EditorMode.PREVIEW

    Surface(color = PliegoColors.White, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onTogglePages, modifier = Modifier.testTag("toggle_pages_button")) {
                    Icon(Icons.Default.ViewSidebar, contentDescription = stringResource(R.string.cd_pages), tint = PliegoColors.MutedDark, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onUndo, enabled = !preview && state.canUndo, modifier = Modifier.testTag("undo_button")) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringResource(R.string.cd_undo), tint = if (!preview && state.canUndo) PliegoColors.MutedDark else PliegoColors.Muted.copy(alpha = 0.4f), modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onRedo, enabled = !preview && state.canRedo, modifier = Modifier.testTag("redo_button")) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = stringResource(R.string.cd_redo), tint = if (!preview && state.canRedo) PliegoColors.MutedDark else PliegoColors.Muted.copy(alpha = 0.4f), modifier = Modifier.size(20.dp))
                }

                Spacer(Modifier.weight(1f))

                if (preview) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Visibility, contentDescription = null, tint = PliegoColors.Blue, modifier = Modifier.size(18.dp))
                        Text("Vista previa del PDF", style = MaterialTheme.typography.titleSmall, color = PliegoColors.InkBody)
                    }
                    Spacer(Modifier.weight(1f))
                } else {
                    IconButton(onClick = onZoomOut, modifier = Modifier.testTag("zoom_out_button")) {
                        Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.cd_zoom_out), tint = PliegoColors.MutedDark, modifier = Modifier.size(18.dp))
                    }
                    Box {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { zoomMenu = true }
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                .testTag("zoom_menu_button"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${state.effectivePercent.roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = PliegoColors.InkBody)
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = PliegoColors.Muted, modifier = Modifier.size(16.dp))
                        }
                        DropdownMenu(expanded = zoomMenu, onDismissRequest = { zoomMenu = false }) {
                            DropdownMenuItem(text = { Text("Ajustar al ancho") }, onClick = { zoomMenu = false; onZoomSpec(ZoomSpec.Width) })
                            DropdownMenuItem(text = { Text("Página completa") }, onClick = { zoomMenu = false; onZoomSpec(ZoomSpec.Page) })
                            HorizontalDivider()
                            listOf(50f, 75f, 100f, 125f, 150f, 200f).forEach { pct ->
                                DropdownMenuItem(text = { Text("${pct.toInt()}%") }, onClick = { zoomMenu = false; onZoomSpec(ZoomSpec.Percent(pct)) })
                            }
                        }
                    }
                    IconButton(onClick = onZoomIn, modifier = Modifier.testTag("zoom_in_button")) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.cd_zoom_in), tint = PliegoColors.MutedDark, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onZoomSpec(if (state.zoom == ZoomSpec.Page) ZoomSpec.Auto else ZoomSpec.Page) }) {
                        Icon(Icons.Default.OpenInFull, contentDescription = stringResource(R.string.cd_fit_page), tint = PliegoColors.MutedDark, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onToggleProperties, modifier = Modifier.testTag("toggle_properties_button")) {
                        Icon(Icons.Default.ViewSidebar, contentDescription = stringResource(R.string.cd_properties), tint = if (state.showRight) PliegoColors.Blue else PliegoColors.MutedDark, modifier = Modifier.size(20.dp))
                    }
                }
            }
            HorizontalDivider(color = PliegoColors.Line)
        }
    }
}

@Composable
fun PliegoModeStrip(
    state: EditorUiState,
    onMode: (EditorMode) -> Unit,
    onInsertImage: () -> Unit,
    onOcr: () -> Unit,
    onFind: () -> Unit,
    onStructure: () -> Unit,
    onToggleTools: () -> Unit
) {
    if (state.mode == EditorMode.PREVIEW) return
    Surface(color = PliegoColors.White, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ModeIconBtn(Icons.Default.TextFields, stringResource(R.string.cd_tool_edit), state.mode == EditorMode.EDIT && !state.findOpen, "mode_edit_btn") { onMode(EditorMode.EDIT) }
                ModeIconBtn(Icons.Default.Title, stringResource(R.string.cd_tool_text), state.mode == EditorMode.TEXT, "mode_text_btn") { onMode(EditorMode.TEXT) }
                ModeIconBtn(Icons.Default.Image, stringResource(R.string.cd_tool_image), false, "insert_image_btn", onClick = onInsertImage)
                ModeIconBtn(Icons.Default.Draw, stringResource(R.string.cd_tool_mark), state.mode == EditorMode.MARK, "mode_mark_btn") { onMode(EditorMode.MARK) }
                ModeIconBtn(Icons.Default.DocumentScanner, stringResource(R.string.cd_tool_ocr), false, "ocr_btn", onClick = onOcr)
                ModeIconBtn(Icons.Default.Search, stringResource(R.string.cd_tool_search), state.findOpen, "find_btn", onClick = onFind)
                ModeIconBtn(Icons.Default.TableChart, stringResource(R.string.cd_tool_structure), false, "structure_btn", onClick = onStructure)
                ModeIconBtn(
                    if (state.showTools) Icons.Default.GridView else Icons.Outlined.GridView,
                    stringResource(R.string.cd_tool_toolbox),
                    state.showTools,
                    "tools_toggle_btn",
                    onClick = onToggleTools
                )
            }
            HorizontalDivider(color = PliegoColors.Line)
        }
    }
}

@Composable
private fun ModeIconBtn(
    icon: ImageVector,
    cd: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) PliegoColors.BlueSelected else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(8.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = cd, tint = if (selected) PliegoColors.Blue else PliegoColors.MutedDark, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun PliegoDocumentToolBar(
    visible: Boolean,
    isExpanded: Boolean,
    onSelect: (ToolAction) -> Unit
) {
    AnimatedVisibility(visible = visible) {
        Surface(color = PliegoColors.ToolbarBg, modifier = Modifier.fillMaxWidth()) {
            Column {
                val actions = ToolAction.entries
                if (isExpanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        actions.forEach { action -> ToolGridCell(action, compact = false, onClick = { onSelect(action) }) }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
                        actions.chunked(3).forEach { rowItems ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                rowItems.forEach { action ->
                                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        ToolGridCell(action, compact = true, onClick = { onSelect(action) })
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = PliegoColors.Line)
            }
        }
    }
}

private fun toolIcon(action: ToolAction): ImageVector = when (action) {
    ToolAction.MERGE -> Icons.Default.LibraryAdd
    ToolAction.EXTRACT -> Icons.Default.ContentCut
    ToolAction.ROTATE -> Icons.Default.RotateRight
    ToolAction.NUMBER -> Icons.Default.Tag
    ToolAction.WATERMARK -> Icons.Default.Draw
    ToolAction.PROTECT -> Icons.Default.Lock
    ToolAction.COMPRESS -> Icons.Default.FileDownload
    ToolAction.COMPARE -> Icons.Default.Difference
    ToolAction.TXT -> Icons.Outlined.Description
}

private fun toolTint(action: ToolAction): Color = when (action.group) {
    0 -> PliegoColors.BlueAction
    1 -> PliegoColors.StampPurple
    2 -> PliegoColors.FileTeal
    else -> PliegoColors.ReadSlate
}

@Composable
private fun ToolGridCell(action: ToolAction, compact: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .fillMaxWidth(if (compact) 1f else 0f)
            .clip(RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 4.dp else 10.dp, vertical = if (compact) 8.dp else 8.dp)
            .testTag("tool_${action.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp, Alignment.CenterHorizontally)
    ) {
        Icon(toolIcon(action), contentDescription = action.title, tint = toolTint(action), modifier = Modifier.size(if (compact) 15.dp else 17.dp))
        Text(
            action.title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (compact) 10.5.sp else 12.sp,
                fontWeight = FontWeight.Medium
            ),
            color = PliegoColors.InkBody,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PliegoFindBar(
    state: EditorUiState,
    onQueryChange: (String) -> Unit,
    onReplaceChange: (String) -> Unit,
    onToggleCase: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onReplaceOne: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit
) {
    AnimatedVisibility(visible = state.findOpen) {
        Surface(color = PliegoColors.White, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, PliegoColors.LineStrong, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        if (state.findQuery.isEmpty()) Text("Buscar en el PDF…", style = MaterialTheme.typography.bodySmall, color = PliegoColors.Muted)
                        BasicTextField(
                            value = state.findQuery,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = PliegoColors.InkBody),
                            cursorBrush = SolidColor(PliegoColors.Blue),
                            modifier = Modifier.fillMaxWidth().testTag("find_query_input")
                        )
                    }
                    Text(
                        if (state.searchHits.isEmpty()) "0" else "${state.currentMatchIdx + 1}/${state.searchHits.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PliegoColors.Muted,
                        modifier = Modifier.widthIn(min = 32.dp),
                        textAlign = TextAlign.Center
                    )
                    IconButton(onClick = onToggleCase) {
                        Text("Aa", style = MaterialTheme.typography.labelMedium, color = if (state.matchCase) PliegoColors.Blue else PliegoColors.Muted, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onPrev, enabled = state.searchHits.isNotEmpty()) { Icon(Icons.Default.KeyboardArrowUp, "Anterior") }
                    IconButton(onClick = onNext, enabled = state.searchHits.isNotEmpty()) { Icon(Icons.Default.KeyboardArrowDown, "Siguiente") }
                    IconButton(onClick = onClose) { Icon(Icons.Default.Close, stringResource(R.string.cd_close)) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.FindReplace, null, tint = PliegoColors.Muted, modifier = Modifier.size(16.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, PliegoColors.LineStrong, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        if (state.findReplace.isEmpty()) Text("Reemplazar por…", style = MaterialTheme.typography.bodySmall, color = PliegoColors.Muted)
                        BasicTextField(
                            value = state.findReplace,
                            onValueChange = onReplaceChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = PliegoColors.InkBody),
                            cursorBrush = SolidColor(PliegoColors.Blue),
                            modifier = Modifier.fillMaxWidth().testTag("find_replace_input")
                        )
                    }
                    Surface(
                        onClick = onReplaceOne,
                        enabled = state.searchHits.isNotEmpty(),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, PliegoColors.LineStrong),
                        color = PliegoColors.White,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Cambiar", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                    }
                    Surface(
                        onClick = onReplaceAll,
                        enabled = state.searchHits.isNotEmpty(),
                        shape = RoundedCornerShape(6.dp),
                        color = PliegoColors.BlueSelected,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Todo", style = MaterialTheme.typography.labelSmall, color = PliegoColors.Blue, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                    }
                }
                HorizontalDivider(color = PliegoColors.Line)
            }
        }
    }
}

@Composable
fun PliegoFooter(
    pageIndex: Int,
    pageCount: Int,
    onGoToPage: (Int) -> Unit,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember(pageIndex) { mutableStateOf((pageIndex + 1).toString()) }
    Surface(color = PliegoColors.White, modifier = modifier.fillMaxWidth()) {
        Column {
            HorizontalDivider(color = PliegoColors.Line)
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onGoToPage(pageIndex - 1) }, enabled = pageIndex > 0, modifier = Modifier.testTag("prev_page_button")) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = stringResource(R.string.cd_prev_page), tint = if (pageIndex > 0) PliegoColors.MutedDark else PliegoColors.Muted.copy(alpha = 0.35f))
                }
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .border(1.dp, PliegoColors.LineStrong, RoundedCornerShape(6.dp))
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) draft = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.labelLarge.copy(textAlign = TextAlign.Center, color = PliegoColors.InkBody),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = {
                            val n = draft.toIntOrNull()
                            if (n != null) onGoToPage(n - 1) else draft = (pageIndex + 1).toString()
                        }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text("de $pageCount", style = MaterialTheme.typography.bodySmall, color = PliegoColors.Muted)
                IconButton(onClick = { onGoToPage(pageIndex + 1) }, enabled = pageIndex < pageCount - 1, modifier = Modifier.testTag("next_page_button")) {
                    Icon(Icons.Default.ChevronRight, contentDescription = stringResource(R.string.cd_next_page), tint = if (pageIndex < pageCount - 1) PliegoColors.MutedDark else PliegoColors.Muted.copy(alpha = 0.35f))
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = PliegoColors.ShieldGreen, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.editor_local), style = MaterialTheme.typography.labelMedium, color = PliegoColors.MutedDark)
                }
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = onHelp, modifier = Modifier.testTag("help_button")) {
                    Icon(Icons.Default.HelpOutline, contentDescription = stringResource(R.string.cd_help), tint = PliegoColors.MutedDark, modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}
