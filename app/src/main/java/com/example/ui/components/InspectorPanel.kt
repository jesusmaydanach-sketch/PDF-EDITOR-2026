package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WrapText
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Block
import com.example.model.BlockKind
import com.example.model.LayoutEngine
import com.example.model.PALETTE_COLORS
import com.example.model.SUPPORTED_FONTS
import com.example.model.Sheet
import com.example.model.TextAlign
import com.example.model.TextSelectionRange
import com.example.ui.theme.PliegoColors
import kotlin.math.roundToInt

@Composable
fun InspectorPanel(
    page: Sheet?,
    block: Block?,
    editing: Boolean,
    selectionRange: TextSelectionRange,
    fonts: List<String>,
    onSelectBlock: (String?, Boolean) -> Unit,
    onUpdateBlock: (String, Boolean, (Block) -> Block) -> Unit,
    onAddText: () -> Unit,
    onAskOcr: () -> Unit,
    onDuplicate: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit,
    onSplit: () -> Unit,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val hasFragment = editing && block != null &&
        selectionRange.blockId == block.id &&
        selectionRange.end > selectionRange.start &&
        selectionRange.end - selectionRange.start < block.text.length &&
        block.text.substring(
            selectionRange.start.coerceIn(0, block.text.length),
            selectionRange.end.coerceIn(0, block.text.length)
        ).isNotBlank()

    Surface(
        modifier = modifier.fillMaxHeight(),
        color = PliegoColors.White,
        border = BorderStroke(1.dp, PliegoColors.Line)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = when (block?.kind) {
                        BlockKind.TEXT -> "Texto"
                        BlockKind.MARK -> "Resaltado"
                        BlockKind.IMAGE -> "Imagen"
                        null -> "Propiedades"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = PliegoColors.Ink
                )
                if (onClose != null) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("inspector_close_button")
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Cerrar propiedades",
                            tint = PliegoColors.Muted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = PliegoColors.Line)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (page == null) {
                    Text(
                        "Abre un documento para editar sus propiedades.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PliegoColors.Muted
                    )
                } else if (block == null) {
                    EmptyInspectorContent(
                        page = page,
                        onSelectBlock = onSelectBlock,
                        onAddText = onAddText,
                        onAskOcr = onAskOcr
                    )
                } else {
                    when (block.kind) {
                        BlockKind.TEXT -> TextInspectorContent(
                            page = page,
                            block = block,
                            fonts = fonts.ifEmpty { SUPPORTED_FONTS },
                            editing = editing,
                            hasFragment = hasFragment,
                            onUpdateBlock = onUpdateBlock,
                            onEdit = { onSelectBlock(block.id, true) },
                            onSplit = onSplit,
                            onDuplicate = onDuplicate,
                            onReset = onReset,
                            onDelete = onDelete
                        )
                        BlockKind.MARK -> MarkInspectorContent(
                            block = block,
                            onUpdateBlock = onUpdateBlock,
                            onDuplicate = onDuplicate,
                            onDelete = onDelete
                        )
                        BlockKind.IMAGE -> ImageInspectorContent(
                            page = page,
                            block = block,
                            onUpdateBlock = onUpdateBlock,
                            onDuplicate = onDuplicate,
                            onReset = onReset,
                            onDelete = onDelete
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyInspectorContent(
    page: Sheet,
    onSelectBlock: (String?, Boolean) -> Unit,
    onAddText: () -> Unit,
    onAskOcr: () -> Unit
) {
    Surface(
        color = PliegoColors.SubtleBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, PliegoColors.Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Nada seleccionado",
                style = MaterialTheme.typography.titleSmall,
                color = PliegoColors.Ink
            )
            Text(
                text = "Toca un cuadro de texto, una imagen o un resaltado en la hoja para ajustar su formato y posición.",
                style = MaterialTheme.typography.bodySmall,
                color = PliegoColors.Muted
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onAddText,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("inspector_add_text"),
                colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.TextFields, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Añadir texto")
            }
            if (LayoutEngine.scanCandidate(page) || page.hasImages) {
                OutlinedButton(
                    onClick = onAskOcr,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("inspector_run_ocr"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PliegoColors.Blue)
                ) {
                    Icon(Icons.Default.DocumentScanner, null, tint = PliegoColors.Blue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reconocer texto (OCR)", color = PliegoColors.Blue)
                }
            }
        }
    }

    val embeddedImages = page.blocks.filter { it.kind == BlockKind.IMAGE }
    if (embeddedImages.isNotEmpty()) {
        Text(
            text = "Imágenes en la página",
            style = MaterialTheme.typography.labelLarge,
            color = PliegoColors.Ink
        )
        embeddedImages.forEachIndexed { idx, img ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = PliegoColors.White,
                border = BorderStroke(1.dp, PliegoColors.Line),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectBlock(img.id, false) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Image, null, tint = PliegoColors.Blue, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (img.embedded) "Imagen incrustada ${idx + 1}" else "Imagen añadida ${idx + 1}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PliegoColors.Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${img.w.roundToInt()} × ${img.h.roundToInt()} pt",
                            style = MaterialTheme.typography.bodySmall,
                            color = PliegoColors.Muted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TextInspectorContent(
    page: Sheet,
    block: Block,
    fonts: List<String>,
    editing: Boolean,
    hasFragment: Boolean,
    onUpdateBlock: (String, Boolean, (Block) -> Block) -> Unit,
    onEdit: () -> Unit,
    onSplit: () -> Unit,
    onDuplicate: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit
) {
    var fontMenuOpen by remember { mutableStateOf(false) }
    var hexInput by remember(block.id, block.color) { mutableStateOf(block.color) }
    var showPosition by remember { mutableStateOf(false) }
    val issue = LayoutEngine.blockIssue(page, block)
    val canJoin = block.text.contains('\n')
    val canSplit = hasFragment || (block.lines.size > 1 || block.text.contains('\n'))

    if (issue.isNotEmpty()) {
        Surface(
            color = PliegoColors.WarnBg,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, Color(0xFFEBD299)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.WarningAmber, null, tint = PliegoColors.Warn, modifier = Modifier.size(16.dp))
                    Text(issue, style = MaterialTheme.typography.bodySmall, color = PliegoColors.Warn)
                }
                val suggested = remember(block.text, block.w, block.h, block.size) {
                    LayoutEngine.fitSuggestion(page, block, block.text)
                }
                if (suggested != null && suggested < block.size) {
                    OutlinedButton(
                        onClick = { onUpdateBlock("fit", false) { it.copy(size = suggested) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("inspector_autofit_button"),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, PliegoColors.Warn)
                    ) {
                        Icon(Icons.Default.AutoFixHigh, null, tint = PliegoColors.Warn, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ajustar a ${String.format(java.util.Locale("es"), "%.1f", suggested)} pt", color = PliegoColors.Warn)
                    }
                }
            }
        }
    }

    // Font family
    SectionLabel("Tipografía")
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { fontMenuOpen = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("inspector_font_dropdown"),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, PliegoColors.LineStrong)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = block.font,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PliegoColors.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(Icons.Default.ExpandMore, null, tint = PliegoColors.Muted, modifier = Modifier.size(18.dp))
            }
        }
        DropdownMenu(
            expanded = fontMenuOpen,
            onDismissRequest = { fontMenuOpen = false }
        ) {
            fonts.forEach { family ->
                DropdownMenuItem(
                    text = { Text(family) },
                    onClick = {
                        fontMenuOpen = false
                        onUpdateBlock("font", false) { it.copy(font = family) }
                    }
                )
            }
        }
    }

    // Size stepper
    StepperRow(
        label = "Tamaño",
        valueText = "${block.size.roundToInt()} pt",
        onMinus = { onUpdateBlock("size", false) { it.copy(size = (it.size - 1f).coerceAtLeast(6f)) } },
        onPlus = { onUpdateBlock("size", false) { it.copy(size = (it.size + 1f).coerceAtMost(96f)) } },
        tagPrefix = "inspector_size"
    )

    // Formatting toggles
    SectionLabel("Estilo")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StyleToggleButton(Icons.Default.FormatBold, "Negrita", block.bold, Modifier.weight(1f), "fmt_bold") {
            onUpdateBlock("bold", false) { it.copy(bold = !it.bold) }
        }
        StyleToggleButton(Icons.Default.FormatItalic, "Cursiva", block.italic, Modifier.weight(1f), "fmt_italic") {
            onUpdateBlock("italic", false) { it.copy(italic = !it.italic) }
        }
        StyleToggleButton(Icons.Default.FormatUnderlined, "Subrayado", block.underline, Modifier.weight(1f), "fmt_underline") {
            onUpdateBlock("underline", false) { it.copy(underline = !it.underline) }
        }
        StyleToggleButton(Icons.Default.FormatStrikethrough, "Tachado", block.strike, Modifier.weight(1f), "fmt_strike") {
            onUpdateBlock("strike", false) { it.copy(strike = !it.strike) }
        }
    }

    // Alignment
    SectionLabel("Alineación")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StyleToggleButton(Icons.AutoMirrored.Filled.FormatAlignLeft, "Izquierda", block.align == TextAlign.LEFT, Modifier.weight(1f), "align_left") {
            onUpdateBlock("align", false) { it.copy(align = TextAlign.LEFT) }
        }
        StyleToggleButton(Icons.Default.FormatAlignCenter, "Centro", block.align == TextAlign.CENTER, Modifier.weight(1f), "align_center") {
            onUpdateBlock("align", false) { it.copy(align = TextAlign.CENTER) }
        }
        StyleToggleButton(Icons.AutoMirrored.Filled.FormatAlignRight, "Derecha", block.align == TextAlign.RIGHT, Modifier.weight(1f), "align_right") {
            onUpdateBlock("align", false) { it.copy(align = TextAlign.RIGHT) }
        }
        StyleToggleButton(Icons.Default.FormatAlignJustify, "Justificado", block.align == TextAlign.JUSTIFY, Modifier.weight(1f), "align_justify") {
            onUpdateBlock("align", false) { it.copy(align = TextAlign.JUSTIFY) }
        }
    }

    // Color swatches + hex
    SectionLabel("Color")
    ColorSwatchesRow(
        currentHex = block.color,
        onSelect = { hex ->
            hexInput = hex
            onUpdateBlock("color", false) { it.copy(color = hex) }
        }
    )
    OutlinedTextField(
        value = hexInput,
        onValueChange = { raw ->
            hexInput = raw
            if (raw.matches(Regex("^#[0-9a-fA-F]{6}$"))) {
                onUpdateBlock("color", false) { it.copy(color = raw.uppercase()) }
            }
        },
        label = { Text("Código hex") },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("inspector_color_hex")
    )

    // Line height & letter spacing
    StepperRow(
        label = "Interlineado",
        valueText = String.format(java.util.Locale("es"), "%.2f", block.lineHeight),
        onMinus = { onUpdateBlock("lh", false) { it.copy(lineHeight = (it.lineHeight - 0.05f).coerceAtLeast(0.8f)) } },
        onPlus = { onUpdateBlock("lh", false) { it.copy(lineHeight = (it.lineHeight + 0.05f).coerceAtMost(3f)) } },
        tagPrefix = "inspector_lh"
    )
    StepperRow(
        label = "Espaciado",
        valueText = String.format(java.util.Locale("es"), "%.1f", block.letterSpacing),
        onMinus = { onUpdateBlock("ls", false) { it.copy(letterSpacing = (it.letterSpacing - 0.2f).coerceAtLeast(-2f)) } },
        onPlus = { onUpdateBlock("ls", false) { it.copy(letterSpacing = (it.letterSpacing + 0.2f).coerceAtMost(10f)) } },
        tagPrefix = "inspector_ls"
    )

    // Paragraph operations
    if (canJoin || canSplit) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canJoin) {
                OutlinedButton(
                    onClick = {
                        onUpdateBlock("join", false) { it.copy(text = it.text.replace(Regex("\\s*\\n+\\s*"), " ").trim()) }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PliegoColors.LineStrong)
                ) {
                    Icon(Icons.Default.WrapText, null, tint = PliegoColors.Ink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Unir líneas del párrafo", color = PliegoColors.Ink)
                }
            }
            if (canSplit) {
                OutlinedButton(
                    onClick = onSplit,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inspector_split_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PliegoColors.LineStrong)
                ) {
                    Icon(Icons.Default.CallSplit, null, tint = PliegoColors.Ink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (hasFragment) "Separar selección" else "Separar por líneas", color = PliegoColors.Ink)
                }
            }
        }
    }

    PositionSection(
        page = page,
        block = block,
        expanded = showPosition,
        onToggle = { showPosition = !showPosition },
        onUpdateBlock = onUpdateBlock
    )

    HorizontalDivider(color = PliegoColors.Line)

    // Action buttons
    if (!editing) {
        Button(
            onClick = onEdit,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inspector_edit_text"),
            colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Default.Edit, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Editar texto")
        }
    }

    BlockCommonActions(
        showDuplicate = true,
        showReset = block.native || block.ocr,
        onDuplicate = onDuplicate,
        onReset = onReset,
        onDelete = onDelete
    )
}

@Composable
private fun MarkInspectorContent(
    block: Block,
    onUpdateBlock: (String, Boolean, (Block) -> Block) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    SectionLabel("Color de resaltado")
    ColorSwatchesRow(
        colors = listOf("#FFE234", "#9FF3B2", "#9BD4FF", "#FFB8CE", "#FFD099", "#D7B8FF", "#E54043", "#19A66A"),
        currentHex = block.color,
        onSelect = { hex -> onUpdateBlock("mark_color", false) { it.copy(color = hex) } }
    )
    SectionLabel("Opacidad · ${(block.opacity * 100).roundToInt()}%")
    Slider(
        value = block.opacity,
        onValueChange = { op -> onUpdateBlock("mark_op", false) { it.copy(opacity = op) } },
        valueRange = 0.15f..0.9f,
        colors = SliderDefaults.colors(thumbColor = PliegoColors.Blue, activeTrackColor = PliegoColors.Blue)
    )
    HorizontalDivider(color = PliegoColors.Line)
    BlockCommonActions(
        showDuplicate = true,
        showReset = false,
        onDuplicate = onDuplicate,
        onReset = {},
        onDelete = onDelete
    )
}

@Composable
private fun ImageInspectorContent(
    page: Sheet,
    block: Block,
    onUpdateBlock: (String, Boolean, (Block) -> Block) -> Unit,
    onDuplicate: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit
) {
    var showPosition by remember { mutableStateOf(true) }
    Text(
        text = if (block.embedded) "Imagen incrustada en el PDF" else "Imagen añadida al documento",
        style = MaterialTheme.typography.bodySmall,
        color = PliegoColors.Muted
    )
    PositionSection(
        page = page,
        block = block,
        expanded = showPosition,
        onToggle = { showPosition = !showPosition },
        onUpdateBlock = onUpdateBlock
    )
    HorizontalDivider(color = PliegoColors.Line)
    BlockCommonActions(
        showDuplicate = !block.embedded,
        showReset = block.embedded,
        onDuplicate = onDuplicate,
        onReset = onReset,
        onDelete = onDelete
    )
}

@Composable
private fun PositionSection(
    page: Sheet,
    block: Block,
    expanded: Boolean,
    onToggle: () -> Unit,
    onUpdateBlock: (String, Boolean, (Block) -> Block) -> Unit
) {
    Surface(
        color = PliegoColors.SubtleBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, PliegoColors.Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Posición y tamaño", style = MaterialTheme.typography.labelLarge, color = PliegoColors.Ink)
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Contraer posición" else "Expandir posición",
                    tint = PliegoColors.Muted
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericField("X (pt)", block.x, Modifier.weight(1f)) { v ->
                            onUpdateBlock("pos", false) { it.copy(x = v.coerceIn(0f, page.w - 10f)) }
                        }
                        NumericField("Y (pt)", block.y, Modifier.weight(1f)) { v ->
                            onUpdateBlock("pos", false) { it.copy(y = v.coerceIn(0f, page.h - 10f)) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumericField("Ancho", block.w, Modifier.weight(1f)) { v ->
                            onUpdateBlock("pos", false) { it.copy(w = v.coerceIn(16f, page.w), fixed = true) }
                        }
                        NumericField("Alto", block.h, Modifier.weight(1f)) { v ->
                            onUpdateBlock("pos", false) { it.copy(h = v.coerceIn(12f, page.h)) }
                        }
                    }
                    if (block.kind == BlockKind.TEXT) {
                        NumericField("Rotación (°)", block.angle, Modifier.fillMaxWidth()) { v ->
                            val normalized = ((v % 360f) + 360f) % 360f
                            onUpdateBlock("angle", false) { LayoutEngine.rotateCenter(it, page, normalized) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockCommonActions(
    showDuplicate: Boolean,
    showReset: Boolean,
    onDuplicate: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showDuplicate) {
            OutlinedButton(
                onClick = onDuplicate,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inspector_duplicate"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, PliegoColors.LineStrong)
            ) {
                Icon(Icons.Default.ContentCopy, null, tint = PliegoColors.Ink, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Duplicar", color = PliegoColors.Ink)
            }
        }
        if (showReset) {
            OutlinedButton(
                onClick = onReset,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inspector_reset"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, PliegoColors.LineStrong)
            ) {
                Icon(Icons.Default.Restore, null, tint = PliegoColors.Ink, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Restaurar original", color = PliegoColors.Ink)
            }
        }
        OutlinedButton(
            onClick = onDelete,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inspector_delete"),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, PliegoColors.Danger)
        ) {
            Icon(Icons.Default.DeleteOutline, null, tint = PliegoColors.Danger, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Eliminar", color = PliegoColors.Danger)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = PliegoColors.MutedDark,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun StepperRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    tagPrefix: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        SectionLabel(label)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, PliegoColors.LineStrong, RoundedCornerShape(10.dp))
                .background(PliegoColors.SubtleBg)
        ) {
            IconButton(onClick = onMinus, modifier = Modifier.testTag("${tagPrefix}_minus")) {
                Icon(Icons.Default.Remove, contentDescription = "Reducir $label", modifier = Modifier.size(18.dp))
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = PliegoColors.Ink,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            IconButton(onClick = onPlus, modifier = Modifier.testTag("${tagPrefix}_plus")) {
                Icon(Icons.Default.Add, contentDescription = "Aumentar $label", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun StyleToggleButton(
    icon: ImageVector,
    description: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .height(48.dp)
            .testTag(tag),
        color = if (selected) PliegoColors.BlueSelected else PliegoColors.SubtleBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (selected) PliegoColors.Blue else PliegoColors.Line)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = if (selected) PliegoColors.Blue else PliegoColors.MutedDark,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ColorSwatchesRow(
    colors: List<String> = PALETTE_COLORS,
    currentHex: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        colors.forEach { hex ->
            val selected = currentHex.equals(hex, ignoreCase = true)
            val parsed = Color(LayoutEngine.parseColor(hex))
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onSelect(hex) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(parsed)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) PliegoColors.Blue else PliegoColors.LineStrong,
                            shape = CircleShape
                        )
                )
            }
        }
    }
}

@Composable
private fun NumericField(
    label: String,
    value: Float,
    modifier: Modifier = Modifier,
    onCommit: (Float) -> Unit
) {
    var text by remember(value) { mutableStateOf(value.roundToInt().toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            text = raw
            raw.replace(',', '.').toFloatOrNull()?.let(onCommit)
        },
        label = { Text(label, fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}
