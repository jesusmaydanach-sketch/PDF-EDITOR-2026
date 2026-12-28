package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.DiffReport
import com.example.model.Sheet
import com.example.model.StructureModel
import com.example.model.ToolAction
import com.example.ui.theme.PliegoColors
import kotlin.math.roundToInt

@Composable
fun ToolboxDialog(
    action: ToolAction,
    docName: String,
    pages: List<Sheet>,
    diffReport: DiffReport?,
    extraPdfUri: Uri?,
    extraPdfName: String,
    onPickExtraPdf: () -> Unit,
    onDismiss: () -> Unit,
    onRun: (
        applyToDoc: Boolean,
        range: String,
        degrees: Int,
        startNum: Int,
        position: String,
        markText: String,
        opacity: Float,
        newPassword: String
    ) -> Unit,
    onSaveDiffTxt: (String) -> Unit,
    onDiscussDiffInAi: () -> Unit,
    onToast: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var range by remember(action, pages.size) { mutableStateOf("1-${pages.size.coerceAtLeast(1)}") }
    var degrees by remember { mutableIntStateOf(90) }
    var startNum by remember { mutableStateOf("1") }
    var position by remember { mutableStateOf("bottom-right") }
    var markText by remember { mutableStateOf("BORRADOR") }
    var opacity by remember { mutableFloatStateOf(0.22f) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf("") }

    val extractedText = remember(action, pages) {
        if (action == ToolAction.TXT) {
            pages.mapIndexed { idx, p ->
                "Página ${idx + 1}\n\n" + StructureModel.readingOrder(p).joinToString("\n") { it.text }
            }.joinToString("\n\n")
        } else ""
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp),
            color = PliegoColors.White,
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 12.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(action.title, style = MaterialTheme.typography.titleMedium, color = PliegoColors.Ink)
                        Text(action.description, style = MaterialTheme.typography.bodySmall, color = PliegoColors.Muted)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("tool_close")) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar herramienta", tint = PliegoColors.Muted)
                    }
                }
                HorizontalDivider(color = PliegoColors.Line)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (action) {
                        ToolAction.MERGE, ToolAction.COMPARE -> {
                            Text(
                                text = if (action == ToolAction.MERGE) "PDF a añadir al final" else "Versión con la que comparar",
                                style = MaterialTheme.typography.labelLarge
                            )
                            OutlinedButton(
                                onClick = onPickExtraPdf,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("tool_pick_pdf"),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (extraPdfUri != null) PliegoColors.Blue else PliegoColors.LineStrong)
                            ) {
                                Icon(Icons.Default.FolderOpen, null, tint = PliegoColors.Blue, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = extraPdfName.ifEmpty { "Elegir archivo PDF…" },
                                    color = if (extraPdfUri != null) PliegoColors.Ink else PliegoColors.Muted
                                )
                            }
                            if (action == ToolAction.COMPARE && diffReport != null) {
                                DiffReportView(
                                    report = diffReport,
                                    onSaveTxt = { onSaveDiffTxt(diffReport.toPlainText()) },
                                    onDiscussInAi = onDiscussDiffInAi
                                )
                            }
                        }

                        ToolAction.EXTRACT -> {
                            OutlinedTextField(
                                value = range,
                                onValueChange = { range = it; localError = "" },
                                label = { Text("Páginas (ej. 1-3, 5)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("tool_range_input")
                            )
                            Text(
                                text = "Total actual: ${pages.size} páginas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PliegoColors.Muted
                            )
                        }

                        ToolAction.ROTATE -> {
                            OutlinedTextField(
                                value = range,
                                onValueChange = { range = it; localError = "" },
                                label = { Text("Páginas a girar") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Ángulo", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(90 to "90° derecha", 180 to "180°", -90 to "90° izquierda").forEach { (deg, label) ->
                                    FilterChip(
                                        selected = degrees == deg,
                                        onClick = { degrees = deg },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        ToolAction.NUMBER -> {
                            OutlinedTextField(
                                value = range,
                                onValueChange = { range = it; localError = "" },
                                label = { Text("Páginas a numerar") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = startNum,
                                onValueChange = { startNum = it.filter(Char::isDigit) },
                                label = { Text("Número inicial") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Posición al pie", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("bottom-left" to "Izquierda", "bottom-center" to "Centro", "bottom-right" to "Derecha").forEach { (id, label) ->
                                    FilterChip(
                                        selected = position == id,
                                        onClick = { position = id },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        ToolAction.WATERMARK -> {
                            OutlinedTextField(
                                value = range,
                                onValueChange = { range = it; localError = "" },
                                label = { Text("Páginas") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = markText,
                                onValueChange = { markText = it; localError = "" },
                                label = { Text("Texto de la marca de agua") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("tool_watermark_input")
                            )
                            Text("Opacidad · ${(opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = opacity,
                                onValueChange = { opacity = it },
                                valueRange = 0.08f..0.7f,
                                colors = SliderDefaults.colors(thumbColor = PliegoColors.Blue, activeTrackColor = PliegoColors.Blue)
                            )
                        }

                        ToolAction.PROTECT -> {
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it; localError = "" },
                                label = { Text("Contraseña de apertura") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth().testTag("tool_password_input")
                            )
                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it; localError = "" },
                                label = { Text("Repite la contraseña") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        ToolAction.COMPRESS -> {
                            Text(
                                text = "Optimiza las imágenes embebidas y reduce el peso de \"$docName\" conservando el texto vectorial.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PliegoColors.MutedDark
                            )
                        }

                        ToolAction.TXT -> {
                            Surface(
                                color = PliegoColors.SubtleBg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, PliegoColors.Line),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 300.dp)
                            ) {
                                Text(
                                    text = extractedText.ifBlank { "No se encontró texto digital en este documento." },
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = PliegoColors.InkBody,
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(12.dp)
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(extractedText))
                                    onToast("Texto copiado al portapapeles.")
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copiar texto")
                            }
                        }
                    }

                    if (localError.isNotEmpty()) {
                        Text(localError, color = PliegoColors.Danger, style = MaterialTheme.typography.bodySmall)
                    }
                }

                HorizontalDivider(color = PliegoColors.Line)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    fun validate(): Boolean {
                        localError = when {
                            action == ToolAction.MERGE && extraPdfUri == null -> "Selecciona el PDF que quieres añadir."
                            action == ToolAction.COMPARE && extraPdfUri == null -> "Selecciona la versión con la que comparar."
                            action == ToolAction.WATERMARK && markText.isBlank() -> "Escribe el texto de la marca de agua."
                            action == ToolAction.PROTECT && password.length < 4 -> "La contraseña debe tener al menos 4 caracteres."
                            action == ToolAction.PROTECT && password != confirmPassword -> "Las contraseñas no coinciden."
                            else -> ""
                        }
                        return localError.isEmpty()
                    }

                    when (action) {
                        ToolAction.TXT -> {
                            Button(
                                onClick = { onRun(false, range, degrees, startNum.toIntOrNull() ?: 1, position, markText, opacity, password) },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("tool_download_txt"),
                                colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Download, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Guardar .txt")
                            }
                        }
                        ToolAction.COMPARE -> {
                            Button(
                                onClick = {
                                    if (validate()) onRun(false, range, degrees, 1, position, markText, opacity, "")
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("tool_compare_run"),
                                colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(if (diffReport == null) "Comparar" else "Volver a comparar")
                            }
                        }
                        else -> {
                            OutlinedButton(
                                onClick = {
                                    if (validate()) onRun(false, range, degrees, startNum.toIntOrNull() ?: 1, position, markText, opacity, password)
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("tool_download_copy"),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, PliegoColors.LineStrong)
                            ) {
                                Text("Descargar copia", color = PliegoColors.Ink)
                            }
                            Button(
                                onClick = {
                                    if (validate()) onRun(true, range, degrees, startNum.toIntOrNull() ?: 1, position, markText, opacity, password)
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("tool_apply"),
                                colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.Blue),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Aplicar al PDF")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiffReportView(
    report: DiffReport,
    onSaveTxt: () -> Unit,
    onDiscussInAi: () -> Unit
) {
    Surface(
        color = PliegoColors.SubtleBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, PliegoColors.Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Comparado con ${report.otherName} · ${report.total} diferencias",
                style = MaterialTheme.typography.titleSmall,
                color = PliegoColors.Ink
            )
            if (report.truncated) {
                Text(
                    text = "Se muestran las primeras diferencias por longitud del documento.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PliegoColors.Warn
                )
            }
            if (report.pages.isEmpty()) {
                Text("No se encontraron diferencias de texto.", style = MaterialTheme.typography.bodySmall, color = PliegoColors.Success)
            } else {
                report.pages.forEach { dp ->
                    Surface(
                        color = PliegoColors.White,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, PliegoColors.Line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Página ${dp.number}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            dp.removed.forEach { line ->
                                Text(
                                    text = "− $line",
                                    color = PliegoColors.Danger,
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(PliegoColors.DangerBg, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            dp.added.forEach { line ->
                                Text(
                                    text = "+ $line",
                                    color = PliegoColors.Success,
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(PliegoColors.SuccessBg, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onSaveTxt,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Guardar TXT")
                    }
                    Button(
                        onClick = onDiscussInAi,
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.AiPurple)
                    ) {
                        Icon(Icons.Default.AutoAwesome, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Analizar IA", color = Color.White)
                    }
                }
            }
        }
    }
}
