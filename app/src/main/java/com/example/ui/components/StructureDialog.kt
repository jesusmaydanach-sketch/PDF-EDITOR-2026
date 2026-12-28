package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.Area
import com.example.model.BoxRef
import com.example.model.FieldKind
import com.example.model.PdfField
import com.example.model.Sheet
import com.example.model.StructureModel
import com.example.model.StructureTab
import com.example.model.TableGrid
import com.example.model.newUid
import com.example.ui.theme.PliegoColors
import kotlin.math.roundToInt

@Composable
fun StructureDialog(
    pages: List<Sheet>,
    initialPageIndex: Int,
    onApply: (nextPages: List<Sheet>, focusPage: Int, info: String) -> Unit,
    onExportCsv: (fileName: String, csv: String) -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableStateOf(StructureTab.FLOW) }
    var pageIdx by remember { mutableIntStateOf(initialPageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))) }
    var working by remember(pages) { mutableStateOf(pages) }
    var dirty by remember { mutableStateOf(false) }
    var askDiscard by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf("") }

    val page = working.getOrNull(pageIdx)

    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text("Descartar cambios") },
            text = { Text("Tienes cambios de estructura sin aplicar. ¿Deseas salir sin guardarlos?") },
            confirmButton = {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Danger)
                ) { Text("Descartar") }
            },
            dismissButton = {
                TextButton(onClick = { askDiscard = false }) { Text("Seguir editando") }
            }
        )
    }

    Dialog(
        onDismissRequest = { if (dirty) askDiscard = true else onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = PliegoColors.White
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Estructura del PDF",
                        style = MaterialTheme.typography.titleMedium,
                        color = PliegoColors.Ink,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                onApply(working, pageIdx, "Estructura actualizada.")
                            },
                            enabled = dirty,
                            colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(40.dp).testTag("structure_apply")
                        ) { Text("Aplicar") }
                        IconButton(
                            onClick = { if (dirty) askDiscard = true else onDismiss() },
                            modifier = Modifier.testTag("structure_close")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar estructura")
                        }
                    }
                }

                // Page selector strip if multiple pages
                if (working.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PliegoColors.SubtleBg)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        working.indices.forEach { idx ->
                            FilterChip(
                                selected = pageIdx == idx,
                                onClick = { pageIdx = idx; feedback = "" },
                                label = { Text("Pág. ${idx + 1}") }
                            )
                        }
                    }
                }

                // Tabs
                TabRow(
                    selectedTabIndex = tab.ordinal,
                    containerColor = PliegoColors.White,
                    contentColor = PliegoColors.Blue,
                    indicator = { positions ->
                        SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(positions[tab.ordinal]),
                            color = PliegoColors.Blue
                        )
                    }
                ) {
                    StructureTab.entries.forEach { item ->
                        Tab(
                            selected = tab == item,
                            onClick = { tab = item; feedback = "" },
                            text = { Text(item.label, fontWeight = FontWeight.Medium) },
                            modifier = Modifier.testTag("structure_tab_${item.name.lowercase()}")
                        )
                    }
                }
                HorizontalDivider(color = PliegoColors.Line)

                if (feedback.isNotEmpty()) {
                    Surface(
                        color = PliegoColors.BlueLight,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(feedback, color = PliegoColors.Blue, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }

                if (page != null) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (tab) {
                            StructureTab.FLOW -> FlowTabContent(
                                pages = working,
                                pageIdx = pageIdx,
                                page = page,
                                onUpdatePages = { next, msg ->
                                    working = next
                                    dirty = true
                                    feedback = msg
                                }
                            )
                            StructureTab.TABLES -> TablesTabContent(
                                page = page,
                                pageIdx = pageIdx,
                                onUpdatePage = { updated, msg ->
                                    val copy = working.toMutableList()
                                    copy[pageIdx] = updated
                                    working = copy
                                    dirty = true
                                    feedback = msg
                                },
                                onExportCsv = onExportCsv
                            )
                            StructureTab.FORMS -> FormsTabContent(
                                page = page,
                                onUpdatePage = { updated, msg ->
                                    val copy = working.toMutableList()
                                    copy[pageIdx] = updated
                                    working = copy
                                    dirty = true
                                    feedback = msg
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlowTabContent(
    pages: List<Sheet>,
    pageIdx: Int,
    page: Sheet,
    onUpdatePages: (List<Sheet>, String) -> Unit
) {
    var strategy by remember(page.uid) { mutableStateOf("saved") }
    var ordered by remember(page.uid, page.order, strategy) {
        mutableStateOf(StructureModel.readingOrder(page, strategy))
    }
    val selectedIds = remember(page.uid) { mutableStateListOf<String>() }
    var reflowText by remember(page.uid) { mutableStateOf("") }
    var sizeScale by remember { mutableFloatStateOf(1f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Orden de lectura", style = MaterialTheme.typography.titleSmall, color = PliegoColors.Ink)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("auto" to "Columnas auto", "rows" to "Por filas").forEach { (id, label) ->
                FilterChip(
                    selected = strategy == id,
                    onClick = {
                        strategy = id
                        val nextOrder = StructureModel.readingOrder(page, id)
                        ordered = nextOrder
                        val copy = pages.toMutableList()
                        copy[pageIdx] = page.copy(order = nextOrder.map { it.id })
                        onUpdatePages(copy, "Orden recalculado ($label).")
                    },
                    label = { Text(label) }
                )
            }
        }

        // Mini preview with hotspots
        if (ordered.isNotEmpty()) {
            val aspect = (page.w / page.h.coerceAtLeast(1f)).coerceIn(0.6f, 1.6f)
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .align(Alignment.CenterHorizontally)
                    .aspectRatio(aspect)
                    .background(Color.White, RoundedCornerShape(6.dp))
                    .border(1.dp, PliegoColors.LineStrong, RoundedCornerShape(6.dp))
            ) {
                ordered.forEachIndexed { idx, blk ->
                    val isSel = blk.id in selectedIds
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                    ) {
                        Surface(
                            color = if (isSel) PliegoColors.BlueLight else Color(0x22235FEE),
                            border = BorderStroke(if (isSel) 2.dp else 1.dp, PliegoColors.Blue),
                            shape = RoundedCornerShape(3.dp),
                            modifier = Modifier
                                .padding(
                                    start = ((blk.x / page.w).coerceIn(0f, 0.9f) * 160).dp,
                                    top = ((blk.y / page.h).coerceIn(0f, 0.9f) * 200).dp
                                )
                        ) {
                            Text(
                                text = "${idx + 1}",
                                fontSize = 9.sp,
                                color = PliegoColors.Blue,
                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = "Selecciona 2 o más cuadros para redistribuir texto entre columnas o usa las flechas para cambiar el orden.",
            style = MaterialTheme.typography.bodySmall,
            color = PliegoColors.Muted
        )

        ordered.forEachIndexed { idx, blk ->
            val checked = blk.id in selectedIds
            Surface(
                color = if (checked) PliegoColors.BlueLight else PliegoColors.SubtleBg,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (checked) PliegoColors.Blue else PliegoColors.Line),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { on ->
                            if (on) selectedIds.add(blk.id) else selectedIds.remove(blk.id)
                            val joined = ordered.filter { it.id in selectedIds }.joinToString(" ") { it.text.replace('\n', ' ') }
                            reflowText = joined
                        },
                        colors = CheckboxDefaults.colors(checkedColor = PliegoColors.Blue)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${idx + 1}. ${blk.text.replace('\n', ' ')}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = PliegoColors.Ink
                        )
                    }
                    IconButton(
                        onClick = {
                            val next = StructureModel.shift(ordered, idx, -1)
                            ordered = next
                            val copy = pages.toMutableList()
                            copy[pageIdx] = page.copy(order = next.map { it.id })
                            onUpdatePages(copy, "Orden actualizado.")
                        },
                        enabled = idx > 0
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Subir cuadro", modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = {
                            val next = StructureModel.shift(ordered, idx, 1)
                            ordered = next
                            val copy = pages.toMutableList()
                            copy[pageIdx] = page.copy(order = next.map { it.id })
                            onUpdatePages(copy, "Orden actualizado.")
                        },
                        enabled = idx < ordered.lastIndex
                    ) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Bajar cuadro", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (selectedIds.size >= 2) {
            HorizontalDivider(color = PliegoColors.Line)
            Text("Refluir texto entre ${selectedIds.size} columnas", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = reflowText,
                onValueChange = { reflowText = it },
                label = { Text("Texto continuo") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Tamaño relativo · ${(sizeScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = sizeScale,
                onValueChange = { sizeScale = it },
                valueRange = 0.65f..1f,
                colors = SliderDefaults.colors(thumbColor = PliegoColors.Blue, activeTrackColor = PliegoColors.Blue)
            )
            Button(
                onClick = {
                    val refs = ordered.filter { it.id in selectedIds }.map { BoxRef(pageIdx, it) }
                    val res = StructureModel.flowText(pages, refs, reflowText, sizeScale)
                    val msg = if (res.rest.isNotEmpty()) {
                        "Texto redistribuido (${res.rest.length} caracteres sin espacio)."
                    } else {
                        "Texto redistribuido en ${refs.size} cuadros."
                    }
                    onUpdatePages(res.next, msg)
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Redistribuir texto")
            }
        }
    }
}

@Composable
private fun TablesTabContent(
    page: Sheet,
    pageIdx: Int,
    onUpdatePage: (Sheet, String) -> Unit,
    onExportCsv: (String, String) -> Unit
) {
    val detected = remember(page.uid, page.blocks) { StructureModel.detectTables(page) }
    var manualGrid by remember(page.uid) { mutableStateOf<TableGrid?>(null) }
    val grids = remember(detected, manualGrid) { detected + listOfNotNull(manualGrid) }
    var selectedGridIdx by remember(page.uid) { mutableIntStateOf(0) }
    var newRows by remember { mutableStateOf("3") }
    var newCols by remember { mutableStateOf("3") }

    val activeGrid = grids.getOrNull(selectedGridIdx.coerceIn(0, (grids.size - 1).coerceAtLeast(0)))
    val cellValues = remember(activeGrid?.id) {
        mutableStateMapOf<String, String>().apply {
            activeGrid?.cells?.forEach { put(it.key, it.text) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newRows,
                onValueChange = { newRows = it.filter(Char::isDigit).take(2) },
                label = { Text("Filas") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = newCols,
                onValueChange = { newCols = it.filter(Char::isDigit).take(2) },
                label = { Text("Cols") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = {
                    val r = (newRows.toIntOrNull() ?: 3).coerceIn(2, 12)
                    val c = (newCols.toIntOrNull() ?: 3).coerceIn(2, 8)
                    val area = Area(40f, 120f, (page.w - 80f).coerceAtLeast(200f), (r * 28f).coerceAtMost(page.h - 160f))
                    val raw = StructureModel.manualGrid(area, r, c, newUid())
                    manualGrid = StructureModel.gridValues(raw, page)
                    selectedGridIdx = detected.size
                },
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Default.Add, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Crear")
            }
        }

        if (grids.isEmpty()) {
            Text(
                "No se detectaron tablas automáticamente en esta página. Crea una cuadrícula manual arriba.",
                style = MaterialTheme.typography.bodySmall,
                color = PliegoColors.Muted
            )
        } else {
            if (grids.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    grids.forEachIndexed { idx, g ->
                        FilterChip(
                            selected = selectedGridIdx == idx,
                            onClick = { selectedGridIdx = idx },
                            label = { Text("Tabla ${idx + 1} (${g.rows}×${g.cols})") }
                        )
                    }
                }
            }
            if (activeGrid != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (r in 0 until activeGrid.rows) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (c in 0 until activeGrid.cols) {
                                    val cell = activeGrid.cells.find { it.row == r && it.col == c }
                                    val key = "$r-$c"
                                    OutlinedTextField(
                                        value = cellValues[key] ?: "",
                                        onValueChange = { if (cell?.locked != true) cellValues[key] = it },
                                        readOnly = cell?.locked == true,
                                        trailingIcon = if (cell?.locked == true) {
                                            { Icon(Icons.Default.Lock, "Celda bloqueada", Modifier.size(14.dp), tint = PliegoColors.Muted) }
                                        } else null,
                                        singleLine = true,
                                        modifier = Modifier.widthIn(min = 128.dp, max = 160.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onExportCsv("tabla-p${pageIdx + 1}.csv", StructureModel.csv(activeGrid, cellValues))
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("CSV")
                    }
                    Button(
                        onClick = {
                            val res = StructureModel.editCells(page, activeGrid, cellValues)
                            if (res.error.isNotEmpty()) {
                                onUpdatePage(page, res.error)
                            } else {
                                onUpdatePage(res.result, "${res.changes} celdas actualizadas.")
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue)
                    ) { Text("Aplicar celdas") }
                }
            }
        }
    }
}

@Composable
private fun FormsTabContent(
    page: Sheet,
    onUpdatePage: (Sheet, String) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var newKind by remember { mutableStateOf(FieldKind.TEXT) }
    var formError by remember { mutableStateOf("") }
    val allFields = page.allFields

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Campos del formulario (${allFields.size})", style = MaterialTheme.typography.titleSmall)

        if (allFields.isEmpty()) {
            Text(
                "Esta página no tiene campos AcroForm. Puedes crear un campo de texto o casilla debajo.",
                style = MaterialTheme.typography.bodySmall,
                color = PliegoColors.Muted
            )
        } else {
            allFields.forEach { field ->
                val currentVal = page.fieldUpdates[field.id] ?: field.value
                Surface(
                    color = PliegoColors.SubtleBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PliegoColors.Line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = field.label.ifEmpty { field.name },
                                style = MaterialTheme.typography.labelLarge,
                                color = PliegoColors.Ink,
                                modifier = Modifier.weight(1f)
                            )
                            if (field.required) {
                                Surface(color = PliegoColors.WarnBg, shape = RoundedCornerShape(6.dp)) {
                                    Text("Obligatorio", fontSize = 10.sp, color = PliegoColors.Warn, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                            if (field.readOnly) {
                                Surface(color = PliegoColors.Line, shape = RoundedCornerShape(6.dp)) {
                                    Text("Solo lectura", fontSize = 10.sp, color = PliegoColors.MutedDark, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                        }
                        when (field.kind) {
                            FieldKind.CHECKBOX -> {
                                val checked = currentVal.equals("Yes", true) || currentVal.equals("true", true) || currentVal == "On"
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = checked,
                                        enabled = !field.readOnly,
                                        onCheckedChange = { on ->
                                            val updated = page.copy(fieldUpdates = page.fieldUpdates + (field.id to if (on) "Yes" else "Off"))
                                            onUpdatePage(updated, "Campo actualizado.")
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = PliegoColors.Blue)
                                    )
                                    Text(if (checked) "Marcado" else "Sin marcar")
                                }
                            }
                            FieldKind.RADIO, FieldKind.COMBO, FieldKind.LIST -> {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    field.options.forEach { opt ->
                                        FilterChip(
                                            selected = currentVal == opt,
                                            enabled = !field.readOnly,
                                            onClick = {
                                                val updated = page.copy(fieldUpdates = page.fieldUpdates + (field.id to opt))
                                                onUpdatePage(updated, "Campo actualizado.")
                                            },
                                            label = { Text(opt) }
                                        )
                                    }
                                }
                            }
                            else -> {
                                OutlinedTextField(
                                    value = currentVal,
                                    enabled = !field.readOnly,
                                    singleLine = !field.multiline,
                                    onValueChange = { v ->
                                        val nextVal = if (field.maxLength > 0) v.take(field.maxLength) else v
                                        val updated = page.copy(fieldUpdates = page.fieldUpdates + (field.id to nextVal))
                                        onUpdatePage(updated, "Campo actualizado.")
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = PliegoColors.Line)
        Text("Añadir nuevo campo", style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            value = newName,
            onValueChange = { newName = it; formError = "" },
            label = { Text("Nombre único del campo") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = newKind == FieldKind.TEXT, onClick = { newKind = FieldKind.TEXT }, label = { Text("Texto") })
            FilterChip(selected = newKind == FieldKind.CHECKBOX, onClick = { newKind = FieldKind.CHECKBOX }, label = { Text("Casilla") })
        }
        if (formError.isNotEmpty()) {
            Text(formError, color = PliegoColors.Danger, style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = {
                val clean = newName.trim().replace(Regex("[^a-zA-Z0-9_.-]"), "_")
                if (clean.isEmpty()) {
                    formError = "Escribe un nombre para el campo."
                } else if (allFields.any { it.name.equals(clean, ignoreCase = true) }) {
                    formError = "Ya existe un campo con ese nombre."
                } else {
                    val yPos = (80f + page.newFields.size * 34f).coerceAtMost(page.h - 40f)
                    val field = PdfField(
                        id = newUid(),
                        name = clean,
                        label = newName.trim(),
                        kind = newKind,
                        x = 48f,
                        y = yPos,
                        w = if (newKind == FieldKind.CHECKBOX) 18f else 200f,
                        h = if (newKind == FieldKind.CHECKBOX) 18f else 24f,
                        value = if (newKind == FieldKind.CHECKBOX) "Off" else ""
                    )
                    onUpdatePage(page.copy(newFields = page.newFields + field), "Campo \"$clean\" añadido.")
                    newName = ""
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Default.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Añadir campo")
        }
    }
}
