package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.ExportFormat
import com.example.model.LayoutEngine
import com.example.ui.EditorUiState
import com.example.ui.ModalState
import com.example.ui.theme.PliegoColors

@Composable
fun EditorModals(
    state: EditorUiState,
    onDismiss: () -> Unit,
    onUpdateExport: (ExportFormat?, String?, String?, Boolean?, Int?) -> Unit,
    onRunExport: () -> Unit,
    onExportPdf: (Boolean, Boolean) -> Unit,
    onSubmitPassword: (String) -> Unit,
    onRename: (String) -> Unit,
    onUpdateOcr: (String?, String?, Boolean?) -> Unit,
    onRunOcr: () -> Unit,
    onConfirmDiscard: () -> Unit,
    onPreviewMode: () -> Unit
) {
    when (val modal = state.modal) {
        ModalState.Convert -> ConvertExportDialog(
            state = state,
            onDismiss = onDismiss,
            onUpdate = onUpdateExport,
            onExport = onRunExport
        )
        ModalState.Password -> PasswordDialog(
            error = state.passwordError,
            onDismiss = onDismiss,
            onSubmit = onSubmitPassword
        )
        ModalState.Rename -> RenameDialog(
            currentName = state.doc?.name.orEmpty().replace(Regex("\\.pdf$", RegexOption.IGNORE_CASE), ""),
            onDismiss = onDismiss,
            onConfirm = onRename
        )
        ModalState.Ocr -> OcrDialog(
            state = state,
            onDismiss = onDismiss,
            onUpdate = onUpdateOcr,
            onRun = onRunOcr
        )
        ModalState.Help -> HelpDialog(onDismiss = onDismiss)
        ModalState.Discard -> DiscardDialog(
            onDismiss = onDismiss,
            onSaveProject = { onExportPdf(true, true) },
            onDiscard = onConfirmDiscard
        )
        is ModalState.Warning -> AlertDialog(
            onDismissRequest = onDismiss,
            icon = { Icon(Icons.Default.WarningAmber, null, tint = PliegoColors.Warn) },
            title = { Text("Revisar antes de exportar") },
            text = { Text(modal.message) },
            confirmButton = {
                Button(
                    onClick = { onExportPdf(modal.asProject, true) },
                    colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue),
                    modifier = Modifier.testTag("modal_warning_continue")
                ) { Text("Exportar de todos modos") }
            },
            dismissButton = {
                TextButton(onClick = { onDismiss(); onPreviewMode() }) { Text("Revisar en vista previa") }
            }
        )
        is ModalState.Error -> AlertDialog(
            onDismissRequest = onDismiss,
            icon = { Icon(Icons.Default.ErrorOutline, null, tint = PliegoColors.Danger) },
            title = { Text("No se pudo completar") },
            text = { Text(modal.message) },
            confirmButton = {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue)
                ) { Text("Entendido") }
            }
        )
        null -> Unit
    }
}

@Composable
private fun ConvertExportDialog(
    state: EditorUiState,
    onDismiss: () -> Unit,
    onUpdate: (ExportFormat?, String?, String?, Boolean?, Int?) -> Unit,
    onExport: () -> Unit
) {
    val isImage = state.exportFormat == ExportFormat.PNG || state.exportFormat == ExportFormat.JPG
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Exportar el documento", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Formato", style = MaterialTheme.typography.labelLarge, color = PliegoColors.Ink)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ExportFormat.entries.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { fmt ->
                                FilterChip(
                                    selected = state.exportFormat == fmt,
                                    onClick = { onUpdate(fmt, null, null, null, null) },
                                    label = { Text(fmt.ext.uppercase(), fontWeight = FontWeight.Medium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PliegoColors.BlueLight,
                                        selectedLabelColor = PliegoColors.Blue
                                    )
                                )
                            }
                        }
                    }
                }

                Text("Páginas", style = MaterialTheme.typography.labelLarge, color = PliegoColors.Ink)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("all" to "Todas", "current" to "Actual", "custom" to "Rango").forEach { (id, label) ->
                        FilterChip(
                            selected = state.exportScope == id,
                            onClick = { onUpdate(null, id, null, null, null) },
                            label = { Text(label) }
                        )
                    }
                }
                if (state.exportScope == "custom") {
                    OutlinedTextField(
                        value = state.exportRange,
                        onValueChange = { onUpdate(null, null, it, null, null) },
                        label = { Text("Ej. 1-3, 5") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("export_range_input")
                    )
                }

                if (state.exportFormat == ExportFormat.DOCX) {
                    Text("Estructura Word", style = MaterialTheme.typography.labelLarge, color = PliegoColors.Ink)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { onUpdate(null, null, null, false, null) }
                    ) {
                        RadioButton(selected = !state.exportWordLayout, onClick = { onUpdate(null, null, null, false, null) })
                        Text("Texto y tablas editables", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { onUpdate(null, null, null, true, null) }
                    ) {
                        RadioButton(selected = state.exportWordLayout, onClick = { onUpdate(null, null, null, true, null) })
                        Text("Conservar diseño visual (imagen)", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                if (isImage) {
                    Text("Resolución", style = MaterialTheme.typography.labelLarge, color = PliegoColors.Ink)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(96, 150, 220).forEach { dpi ->
                            FilterChip(
                                selected = state.exportDpi == dpi,
                                onClick = { onUpdate(null, null, null, null, dpi) },
                                label = { Text("$dpi ppp") }
                            )
                        }
                    }
                }

                if (state.exportError.isNotEmpty()) {
                    Text(state.exportError, color = PliegoColors.Danger, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onExport,
                colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue),
                modifier = Modifier.testTag("export_confirm_button")
            ) { Text("Exportar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun PasswordDialog(
    error: String,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var pwd by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PDF protegido") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Este documento requiere una contraseña para abrirse.")
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    label = { Text("Contraseña") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().testTag("password_input")
                )
                if (error.isNotEmpty()) {
                    Text(error, color = PliegoColors.Danger, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(pwd) },
                enabled = pwd.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue),
                modifier = Modifier.testTag("password_submit")
            ) { Text("Abrir") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun RenameDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(currentName) { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nombre del documento") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Nombre del archivo") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("rename_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text) },
                enabled = text.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue),
                modifier = Modifier.testTag("rename_confirm")
            ) { Text("Guardar nombre") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun OcrDialog(
    state: EditorUiState,
    onDismiss: () -> Unit,
    onUpdate: (String?, String?, Boolean?) -> Unit,
    onRun: () -> Unit
) {
    val scanCount = state.pages.count { LayoutEngine.scanCandidate(it) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reconocer texto (OCR)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Convierte texto en imágenes y escaneos en cuadros editables. Se ejecuta sin conexión en este dispositivo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PliegoColors.Muted
                )
                Text("Idioma de referencia", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("spa+eng" to "ES + EN", "spa" to "Español", "eng" to "Inglés").forEach { (id, lbl) ->
                        FilterChip(
                            selected = state.ocrLang == id,
                            onClick = { onUpdate(id, null, null) },
                            label = { Text(lbl) }
                        )
                    }
                }
                Text("Tipo de imagen", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("auto" to "Auto", "paper" to "Papel", "photo" to "Foto").forEach { (id, lbl) ->
                        FilterChip(
                            selected = state.ocrMode == id,
                            onClick = { onUpdate(null, id, null) },
                            label = { Text(lbl) }
                        )
                    }
                }
                if (scanCount > 1) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { onUpdate(null, null, !state.ocrWholeScan) }
                    ) {
                        Checkbox(
                            checked = state.ocrWholeScan,
                            onCheckedChange = { onUpdate(null, null, it) },
                            colors = CheckboxDefaults.colors(checkedColor = PliegoColors.Blue)
                        )
                        Text("Procesar las $scanCount páginas escaneadas")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onRun,
                colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue),
                modifier = Modifier.testTag("ocr_confirm")
            ) { Text("Reconocer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun DiscardDialog(
    onDismiss: () -> Unit,
    onSaveProject: () -> Unit,
    onDiscard: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cambiar de documento") },
        text = { Text("Tienes cambios sin guardar. ¿Quieres guardar un proyecto editable antes de salir?") },
        confirmButton = {
            Button(
                onClick = onDiscard,
                colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Danger),
                modifier = Modifier.testTag("discard_confirm")
            ) { Text("Descartar y abrir") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDismiss) { Text("Cancelar") }
                OutlinedButton(onClick = onSaveProject) { Text("Guardar .pliego") }
            }
        }
    )
}

@Composable
private fun HelpDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cómo editar en Pliego") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HelpRow("Editar texto", "Toca un cuadro para seleccionarlo y vuelve a tocarlo para escribir directamente en la página.")
                HelpRow("Mover y redimensionar", "Arrastra cualquier cuadro para moverlo o tira de la esquina inferior derecha para cambiar el ancho.")
                HelpRow("Estructura avanzada", "Usa Columnas, Tablas y Formularios para reordenar el flujo de lectura, editar celdas o rellenar campos.")
                HelpRow("OCR sin conexión", "Reconoce texto en páginas escaneadas o fotografías directamente en el dispositivo.")
                HelpRow("Guardar proyecto (.pliego)", "Conserva el PDF base y tus cuadros editables para seguir trabajando más tarde.")
                HelpRow("Privacidad IA", "El asistente es opcional: funciona en local con Ollama o con tu propia clave en sesión, pidiendo confirmación antes de enviar.")
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue)
            ) { Text("Entendido") }
        }
    )
}

@Composable
private fun HelpRow(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = PliegoColors.Ink)
        Text(body, style = MaterialTheme.typography.bodySmall, color = PliegoColors.Muted)
    }
}

@Composable
fun BusyOverlay(message: String) {
    if (message.isEmpty()) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66182235))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = PliegoColors.White,
            shape = RoundedCornerShape(14.dp),
            shadowElevation = 10.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = PliegoColors.Blue,
                    strokeWidth = 2.5.dp
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PliegoColors.Ink
                )
            }
        }
    }
}

@Composable
fun ToastPill(message: String, modifier: Modifier = Modifier) {
    if (message.isEmpty()) return
    Surface(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        color = PliegoColors.ToastBg,
        shape = RoundedCornerShape(12.dp),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = Color(0xFF7BE4B8),
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White
            )
        }
    }
}
