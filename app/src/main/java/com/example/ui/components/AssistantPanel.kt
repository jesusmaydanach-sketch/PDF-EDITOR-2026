package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.AiAssistantEngine
import com.example.model.AiResult
import com.example.model.AiScope
import com.example.model.AiSegment
import com.example.model.AiTarget
import com.example.model.AiTask
import com.example.model.BlockKind
import com.example.model.LayoutEngine
import com.example.model.PendingAiRequest
import com.example.model.StructureModel
import com.example.ui.EditorUiState
import com.example.ui.theme.PliegoColors

@Composable
fun AssistantPanel(
    state: EditorUiState,
    onClose: () -> Unit,
    onRefreshCatalog: () -> Unit,
    onUpdateSettings: (String?, String?, String?, String?, String?) -> Unit,
    onSubmit: (PendingAiRequest, Boolean) -> Unit,
    onCancel: () -> Unit,
    onClearResult: () -> Unit,
    onSelectHistory: (AiResult) -> Unit,
    onClearHistory: () -> Unit,
    onClearHits: () -> Unit,
    onSetError: (String) -> Unit,
    onJumpToPage: (Int) -> Unit,
    onApplyReplacement: (AiTarget, String, Float?) -> Unit,
    onInsertNewPage: (String, String) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var showSettings by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showContextPreview by remember { mutableStateOf(false) }
    var task by remember { mutableStateOf(AiTask.ASK) }
    var scope by remember { mutableStateOf(AiScope.DOCUMENT) }
    var rangeInput by remember { mutableStateOf("") }
    var instruction by remember { mutableStateOf("") }
    var editedResponse by remember(state.aiResult) { mutableStateOf(state.aiResult?.text.orEmpty()) }
    var applyFitSize by remember(state.aiResult) { mutableStateOf(true) }

    val providerInfo = state.aiCatalog.providers.find { it.id == state.aiProvider }
    val selectedModel = state.aiModels[state.aiProvider].orEmpty()
        .ifEmpty { providerInfo?.models?.firstOrNull()?.id.orEmpty() }
    val isCloud = state.aiProvider != "ollama" || (providerInfo?.models?.find { it.id == selectedModel }?.cloud == true)
    val viaLan = state.aiProvider == "ollama" &&
        state.aiOllamaHost.trim().let { it.isNotEmpty() && it != "127.0.0.1" && it != "localhost" }

    val connectionLabel = when {
        state.aiProvider != "ollama" -> "Nube"
        viaLan -> "Red local"
        else -> "Local"
    }
    val connectionBg = if (isCloud || viaLan) PliegoColors.CloudBg else PliegoColors.SuccessBg
    val connectionInk = if (isCloud || viaLan) PliegoColors.CloudInk else PliegoColors.Success

    fun buildPacket(): Pair<PendingAiRequest?, String> {
        val pages = state.pages
        if (pages.isEmpty()) return null to "Abre un documento primero."
        if (task != AiTask.SEMANTIC && selectedModel.isBlank()) {
            return null to "Elige o escribe un modelo en Ajustes de IA."
        }
        if (task == AiTask.SEMANTIC && state.aiEmbedModel.isBlank()) {
            return null to "Configura un modelo de embeddings de Ollama para buscar por significado."
        }
        val activeScope = if (task == AiTask.COMPARE && state.diffReport != null) AiScope.COMPARE else scope
        val page = state.currentPage
        val sel = state.selectedBlock
        var target: AiTarget? = null
        val (segments, pageIds, partialFallback) = when (activeScope) {
            AiScope.BLOCK -> {
                if (page == null || sel == null || sel.kind != BlockKind.TEXT) {
                    return null to "Selecciona primero un cuadro de texto."
                }
                val r = state.selectionRange
                val hasSub = state.editing && r.blockId == sel.id && r.end > r.start
                val s = if (hasSub) r.start.coerceIn(0, sel.text.length) else 0
                val e = if (hasSub) r.end.coerceIn(s, sel.text.length) else sel.text.length
                val slice = sel.text.substring(s, e)
                if (task in setOf(AiTask.TRANSLATE, AiTask.REWRITE, AiTask.PROOFREAD, AiTask.SHORTEN)) {
                    target = AiTarget(page.uid, sel.id, sel.text, s, e)
                }
                Triple(listOf(AiSegment(state.pageIndex + 1, slice)), listOf(page.uid), false)
            }
            AiScope.PAGE -> {
                if (page == null) return null to "No hay página activa."
                Triple(StructureModel.chunks(pages, listOf(state.pageIndex)), listOf(page.uid), false)
            }
            AiScope.RANGE -> {
                val idxs = LayoutEngine.parsePageRange(rangeInput, pages.size)
                if (idxs.isEmpty()) return null to "Indica un rango válido (ej. 1-3, 5)."
                Triple(StructureModel.chunks(pages, idxs), idxs.map { pages[it].uid }, false)
            }
            AiScope.HITS -> {
                if (state.aiHits.isEmpty()) return null to "Realiza primero una búsqueda por significado."
                Triple(state.aiHits, state.aiHits.mapNotNull { pages.getOrNull(it.page - 1)?.uid }.distinct(), false)
            }
            AiScope.COMPARE -> {
                val report = state.diffReport ?: return null to "Primero compara dos versiones en Herramientas."
                Triple(listOf(AiSegment(1, report.toPlainText())), emptyList(), report.truncated)
            }
            AiScope.DOCUMENT -> {
                val allIdx = pages.indices.toList()
                Triple(StructureModel.chunks(pages, allIdx), pages.map { it.uid }, false)
            }
        }
        val packet = StructureModel.contextOf(segments, budget = if (isCloud) 24000 else 12000, question = instruction)
        if (packet.context.isBlank()) return null to "No hay texto digital en el ámbito seleccionado."
        val req = PendingAiRequest(
            provider = state.aiProvider,
            model = if (task == AiTask.SEMANTIC) state.aiEmbedModel else selectedModel,
            task = task,
            title = task.label,
            instruction = instruction.trim().ifEmpty { task.label },
            context = packet.context,
            pages = packet.parts.map { it.page }.distinct().sorted(),
            pageIds = pageIds,
            partial = packet.partial || partialFallback,
            cloud = isCloud,
            viaLan = viaLan,
            ollamaHost = if (state.aiProvider == "ollama") state.aiOllamaHost else null,
            searchParts = if (task == AiTask.SEMANTIC) segments.take(40) else null,
            target = target
        )
        return req to ""
    }

    Surface(
        modifier = modifier.fillMaxHeight(),
        color = PliegoColors.White,
        border = BorderStroke(1.dp, PliegoColors.AiPurpleBorder)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(PliegoColors.AiPurpleBg)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, null, tint = PliegoColors.AiPurple, modifier = Modifier.size(18.dp))
                    Text("Asistente IA", style = MaterialTheme.typography.titleSmall, color = PliegoColors.AiPurpleDark)
                    Surface(
                        color = connectionBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.clickable { showSettings = !showSettings; showHistory = false }
                    ) {
                        Text(
                            text = connectionLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = connectionInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showHistory = !showHistory; showSettings = false }) {
                        Icon(Icons.Default.History, "Historial IA", tint = PliegoColors.AiPurpleDark, modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = { showSettings = !showSettings; showHistory = false }) {
                        Icon(Icons.Default.Settings, "Ajustes IA", tint = PliegoColors.AiPurpleDark, modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("ai_close_button")) {
                        Icon(Icons.Default.Close, "Cerrar asistente", tint = PliegoColors.AiPurpleDark, modifier = Modifier.size(19.dp))
                    }
                }
            }
            HorizontalDivider(color = PliegoColors.AiPurpleBorder)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Settings View
                if (showSettings) {
                    AiSettingsCard(
                        state = state,
                        selectedModel = selectedModel,
                        onUpdateSettings = onUpdateSettings,
                        onRefresh = onRefreshCatalog,
                        onDone = { showSettings = false }
                    )
                }

                // History View
                if (showHistory) {
                    AiHistoryCard(
                        history = state.aiHistory,
                        onSelect = { onSelectHistory(it); showHistory = false },
                        onClear = onClearHistory
                    )
                }

                // Pre-send Confirmation Card
                val pending = state.aiPending
                if (pending != null) {
                    Surface(
                        color = PliegoColors.CloudBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFFE7CA8C)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Shield, null, tint = PliegoColors.CloudInk, modifier = Modifier.size(18.dp))
                                Text("Confirmar envío", style = MaterialTheme.typography.titleSmall, color = PliegoColors.CloudInk)
                            }
                            Text(
                                text = "Se enviarán ${pending.context.length} caracteres a ${AiAssistantEngine.providerLabel(pending.provider)} (${pending.model}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = PliegoColors.InkBody
                            )
                            Text(
                                text = pending.context.take(360) + if (pending.context.length > 360) "…" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = PliegoColors.Muted,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White, RoundedCornerShape(6.dp))
                                    .padding(8.dp)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).height(48.dp)) {
                                    Text("Cancelar")
                                }
                                Button(
                                    onClick = { onSubmit(pending, true) },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("ai_confirm_send"),
                                    colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.AiPurple)
                                ) { Text("Enviar") }
                            }
                        }
                    }
                }

                // Busy state
                if (state.aiBusy) {
                    Surface(
                        color = PliegoColors.AiPurpleBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = PliegoColors.AiPurple, strokeWidth = 2.dp)
                            Text("Consultando al modelo…", style = MaterialTheme.typography.bodySmall, color = PliegoColors.AiPurpleDark, modifier = Modifier.weight(1f))
                            TextButton(onClick = onCancel) { Text("Detener") }
                        }
                    }
                }

                if (state.aiError.isNotEmpty()) {
                    Surface(
                        color = PliegoColors.DangerBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFF3C2C6)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(state.aiError, color = PliegoColors.Danger, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }

                // Result View
                val result = state.aiResult
                if (result != null && !state.aiBusy) {
                    Surface(
                        color = PliegoColors.SubtleBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PliegoColors.AiPurpleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(result.title, style = MaterialTheme.typography.titleSmall, color = PliegoColors.AiPurpleDark)
                                Text(result.model, fontSize = 11.sp, color = PliegoColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (result.pages.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    result.pages.forEach { pNum ->
                                        Surface(
                                            color = PliegoColors.AiPurpleSelected,
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.clickable { onJumpToPage(pNum - 1) }
                                        ) {
                                            Text(
                                                "p. $pNum",
                                                fontSize = 11.sp,
                                                color = PliegoColors.AiPurpleDark,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = editedResponse,
                                onValueChange = { editedResponse = it },
                                minLines = 4,
                                maxLines = 10,
                                modifier = Modifier.fillMaxWidth()
                            )
                            val target = result.target
                            if (target != null) {
                                val numChanged = remember(target.before, editedResponse) {
                                    StructureModel.changedNumbers(
                                        target.before.substring(target.start.coerceIn(0, target.before.length), target.end.coerceIn(0, target.before.length)),
                                        editedResponse
                                    )
                                }
                                if (numChanged) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.WarningAmber, null, tint = PliegoColors.Warn, modifier = Modifier.size(16.dp))
                                        Text("Revisa cifras y fechas: hay números distintos al original.", fontSize = 11.sp, color = PliegoColors.Warn)
                                    }
                                }
                                val targetPage = state.pages.find { it.uid == target.pageId }
                                val targetBox = targetPage?.blocks?.find { it.id == target.blockId }
                                val fitSize = if (targetPage != null && targetBox != null) {
                                    remember(editedResponse) {
                                        LayoutEngine.fitSuggestion(targetPage, targetBox, StructureModel.replacedText(target, editedResponse))
                                    }
                                } else null
                                if (fitSize != null && targetBox != null && fitSize < targetBox.size) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = applyFitSize,
                                            onCheckedChange = { applyFitSize = it },
                                            colors = CheckboxDefaults.colors(checkedColor = PliegoColors.AiPurple)
                                        )
                                        Text("Ajustar tamaño a ${String.format(java.util.Locale("es"), "%.1f", fitSize)} pt", fontSize = 12.sp)
                                    }
                                }
                                Button(
                                    onClick = { onApplyReplacement(target, editedResponse, if (applyFitSize) fitSize else null) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.AiPurple)
                                ) { Text("Aplicar al texto original") }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(editedResponse))
                                        onToast("Respuesta copiada.")
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copiar")
                                }
                                OutlinedButton(
                                    onClick = { onInsertNewPage(editedResponse, result.title) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Default.NoteAdd, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Nueva pág.")
                                }
                            }
                            TextButton(onClick = onClearResult, modifier = Modifier.align(Alignment.End)) {
                                Text("Nueva consulta")
                            }
                        }
                    }
                }

                // Semantic hits
                if (state.aiHits.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Fragmentos encontrados (${state.aiHits.size})", style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = onClearHits) { Text("Limpiar") }
                    }
                    state.aiHits.forEach { seg ->
                        Surface(
                            color = PliegoColors.AiPurpleBg,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PliegoColors.AiPurpleBorder),
                            modifier = Modifier.fillMaxWidth().clickable { onJumpToPage(seg.page - 1) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Página ${seg.page}", style = MaterialTheme.typography.labelSmall, color = PliegoColors.AiPurpleDark)
                                Text(seg.text, style = MaterialTheme.typography.bodySmall, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                // Task grid (when not showing settings or busy)
                if (!showSettings) {
                    Text("Tarea", style = MaterialTheme.typography.labelMedium, color = PliegoColors.MutedDark, fontWeight = FontWeight.SemiBold)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AiTask.entries.chunked(2).forEach { pair ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                pair.forEach { t ->
                                    val selected = task == t
                                    Surface(
                                        onClick = { task = t; onSetError("") },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        color = if (selected) PliegoColors.AiPurpleSelected else PliegoColors.SubtleBg,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, if (selected) PliegoColors.AiPurple else PliegoColors.Line)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                            Text(
                                                text = t.label,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (selected) PliegoColors.AiPurpleDark else PliegoColors.InkBody,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    // Scope selector
                    Text("Ámbito", style = MaterialTheme.typography.labelMedium, color = PliegoColors.MutedDark, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            AiScope.DOCUMENT to "Todo",
                            AiScope.PAGE to "Página",
                            AiScope.BLOCK to "Selección",
                            AiScope.RANGE to "Rango"
                        ).forEach { (sc, label) ->
                            FilterChip(
                                selected = scope == sc,
                                onClick = { scope = sc },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PliegoColors.AiPurpleSelected,
                                    selectedLabelColor = PliegoColors.AiPurpleDark
                                )
                            )
                        }
                    }
                    if (scope == AiScope.RANGE) {
                        OutlinedTextField(
                            value = rangeInput,
                            onValueChange = { rangeInput = it },
                            label = { Text("Ej. 1-3, 5") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = instruction,
                        onValueChange = { instruction = it },
                        label = { Text(task.hint) },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("ai_prompt_input")
                    )

                    TextButton(onClick = { showContextPreview = !showContextPreview }) {
                        Text(if (showContextPreview) "Ocultar texto a enviar" else "Ver texto a enviar")
                    }
                    AnimatedVisibility(visible = showContextPreview) {
                        val (previewReq, err) = buildPacket()
                        Surface(
                            color = PliegoColors.SubtleBg,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = previewReq?.context?.take(600) ?: err,
                                fontSize = 11.sp,
                                color = PliegoColors.Muted,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val (req, err) = buildPacket()
                            if (req == null) onSetError(err) else onSubmit(req, false)
                        },
                        enabled = !state.aiBusy,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_send_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = PliegoColors.AiPurple),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (task == AiTask.SEMANTIC) "Buscar" else "Ejecutar")
                    }
                }
            }
        }
    }
}

@Composable
private fun AiSettingsCard(
    state: EditorUiState,
    selectedModel: String,
    onUpdateSettings: (String?, String?, String?, String?, String?) -> Unit,
    onRefresh: () -> Unit,
    onDone: () -> Unit
) {
    var providerMenu by remember { mutableStateOf(false) }
    var modelMenu by remember { mutableStateOf(false) }
    val providerInfo = state.aiCatalog.providers.find { it.id == state.aiProvider }

    Surface(
        color = PliegoColors.AiPurpleBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, PliegoColors.AiPurpleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Conexión del asistente", style = MaterialTheme.typography.titleSmall, color = PliegoColors.AiPurpleDark)
            Box {
                OutlinedButton(
                    onClick = { providerMenu = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(providerInfo?.name ?: state.aiProvider, color = PliegoColors.Ink)
                }
                DropdownMenu(expanded = providerMenu, onDismissRequest = { providerMenu = false }) {
                    state.aiCatalog.providers.forEach { p ->
                        DropdownMenuItem(
                            text = { Text(p.name) },
                            onClick = {
                                providerMenu = false
                                onUpdateSettings(p.id, null, p.models.firstOrNull()?.id.orEmpty(), null, null)
                            }
                        )
                    }
                }
            }

            if (state.aiProvider == "ollama") {
                OutlinedTextField(
                    value = state.aiOllamaHost,
                    onValueChange = { onUpdateSettings(null, it, null, null, null) },
                    label = { Text("IP local de Ollama (opcional)") },
                    placeholder = { Text("127.0.0.1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = onRefresh,
                    enabled = !state.aiLoadingCatalog,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Refresh, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.aiLoadingCatalog) "Actualizando…" else "Actualizar modelos")
                }
                if (state.aiCatalog.ollamaError.isNotEmpty()) {
                    Text(state.aiCatalog.ollamaError, fontSize = 11.sp, color = PliegoColors.Muted)
                }
            } else {
                OutlinedTextField(
                    value = state.aiKeys[state.aiProvider].orEmpty(),
                    onValueChange = { onUpdateSettings(null, null, null, it, null) },
                    label = { Text("Clave API (solo en esta sesión)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box {
                OutlinedTextField(
                    value = selectedModel,
                    onValueChange = { onUpdateSettings(null, null, it, null, null) },
                    label = { Text("Modelo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().clickable { modelMenu = true }
                )
                if (providerInfo != null && providerInfo.models.isNotEmpty()) {
                    DropdownMenu(expanded = modelMenu, onDismissRequest = { modelMenu = false }) {
                        providerInfo.models.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m.id) },
                                onClick = {
                                    modelMenu = false
                                    onUpdateSettings(null, null, m.id, null, null)
                                }
                            )
                        }
                    }
                }
            }

            if (state.aiProvider == "ollama" && state.aiCatalog.embeddings.isNotEmpty()) {
                Text("Embeddings: ${state.aiEmbedModel}", fontSize = 11.sp, color = PliegoColors.MutedDark)
            }
            TextButton(onClick = onDone, modifier = Modifier.align(Alignment.End)) { Text("Listo") }
        }
    }
}

@Composable
private fun AiHistoryCard(
    history: List<AiResult>,
    onSelect: (AiResult) -> Unit,
    onClear: () -> Unit
) {
    Surface(
        color = PliegoColors.SubtleBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, PliegoColors.Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Historial reciente", style = MaterialTheme.typography.titleSmall)
                if (history.isNotEmpty()) TextButton(onClick = onClear) { Text("Borrar") }
            }
            if (history.isEmpty()) {
                Text("Aún no hay consultas en esta sesión.", style = MaterialTheme.typography.bodySmall, color = PliegoColors.Muted)
            } else {
                history.forEach { entry ->
                    Surface(
                        color = PliegoColors.White,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, PliegoColors.Line),
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(entry) }
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(entry.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text(entry.text, style = MaterialTheme.typography.bodySmall, color = PliegoColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
