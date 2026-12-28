package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign as ComposeAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Block
import com.example.model.BlockKind
import com.example.model.EditorMode
import com.example.model.LayoutEngine
import com.example.model.Sheet
import com.example.model.TextAlign
import com.example.model.TextSelectionRange
import com.example.model.ZoomSpec
import com.example.ui.EditorUiState
import com.example.ui.theme.PliegoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun PdfWorkspaceCanvas(
    state: EditorUiState,
    renderPage: (String, Int, Int) -> Bitmap?,
    onEffectiveZoom: (Float) -> Unit,
    onPinchZoom: (Float) -> Unit,
    onSelectBlock: (String?, Boolean) -> Unit,
    onUpdateBlock: (String, Boolean, (Block) -> Block) -> Unit,
    onSelectionRange: (TextSelectionRange) -> Unit,
    onDrawCreate: (Float, Float, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val page = state.currentPage ?: return
    val doc = state.doc ?: return
    val density = LocalDensity.current
    val preview = state.mode == EditorMode.PREVIEW

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(PliegoColors.CanvasBg)
            .pointerInput(state.mode, state.effectivePercent) {
                if (state.mode == EditorMode.EDIT || state.mode == EditorMode.PREVIEW) {
                    detectTransformGestures { _, _, zoomChange, _ ->
                        if (abs(zoomChange - 1f) > 0.015f) {
                            onPinchZoom(state.effectivePercent * zoomChange)
                        }
                    }
                }
            }
    ) {
        val availW = max(120f, with(density) { maxWidth.toPx() } - with(density) { 28.dp.toPx() })
        val availH = max(120f, with(density) { maxHeight.toPx() } - with(density) { 28.dp.toPx() })
        val widthZoom = (availW * 75f) / max(1f, page.w * density.density)
        val fitPageZoom = min(widthZoom, (availH * 75f) / max(1f, page.h * density.density))
        val targetPercent = when (val z = state.zoom) {
            is ZoomSpec.Percent -> z.value
            ZoomSpec.Width -> widthZoom
            ZoomSpec.Page -> fitPageZoom
            ZoomSpec.Auto -> min(100f, widthZoom)
        }.coerceIn(15f, 400f)
        LaunchedEffect(targetPercent) { onEffectiveZoom(targetPercent) }

        val scaleDp = (targetPercent / 75f)
        val pageWidthDp = (page.w * scaleDp).dp
        val pageHeightDp = (page.h * scaleDp).dp
        val renderWidthPx = (with(density) { pageWidthDp.toPx() } * 1.15f).roundToInt().coerceIn(240, 1800)

        var bitmap by remember(doc.key, page.src, page.uid) { mutableStateOf<Bitmap?>(null) }
        var loading by remember(doc.key, page.src, page.uid) { mutableStateOf(page.src != null) }

        LaunchedEffect(doc.key, page.src, renderWidthPx / 120) {
            val src = page.src
            if (src == null) {
                bitmap = null
                loading = false
            } else {
                loading = bitmap == null
                val rendered = withContext(Dispatchers.IO) { renderPage(doc.key, src, renderWidthPx) }
                bitmap = rendered
                loading = false
            }
        }

        val vScroll = rememberScrollState()
        val hScroll = rememberScrollState()
        var drawStart by remember { mutableStateOf<Offset?>(null) }
        var drawEnd by remember { mutableStateOf<Offset?>(null) }
        val pxPerPt = with(density) { scaleDp.dp.toPx() }.coerceAtLeast(0.05f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(vScroll)
                .horizontalScroll(hScroll)
                .padding(14.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .size(pageWidthDp, pageHeightDp)
                    .shadow(4.dp, RoundedCornerShape(2.dp))
                    .background(Color.White)
                    .border(1.dp, PliegoColors.LineStrong)
                    .clickable(enabled = state.mode == EditorMode.EDIT) { onSelectBlock(null, false) }
                    .let { mod ->
                        if (state.mode == EditorMode.TEXT || state.mode == EditorMode.MARK) {
                            mod.pointerInput(state.mode, pxPerPt) {
                                detectDragGestures(
                                    onDragStart = { pos -> drawStart = pos; drawEnd = pos },
                                    onDrag = { change, _ -> change.consume(); drawEnd = change.position },
                                    onDragEnd = {
                                        val s = drawStart; val e = drawEnd
                                        drawStart = null; drawEnd = null
                                        if (s != null && e != null) {
                                            val x = min(s.x, e.x) / pxPerPt
                                            val y = min(s.y, e.y) / pxPerPt
                                            val w = max(24f, abs(e.x - s.x) / pxPerPt)
                                            val h = max(14f, abs(e.y - s.y) / pxPerPt)
                                            onDrawCreate(x, y, w, h)
                                        }
                                    },
                                    onDragCancel = { drawStart = null; drawEnd = null }
                                )
                            }
                        } else mod
                    }
                    .testTag("pdf_page_surface")
            ) {
                // Base rendered PDF bitmap
                bitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Página ${state.pageIndex + 1}",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (loading) {
                    CircularProgressIndicator(
                        color = PliegoColors.Blue,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.align(Alignment.Center).size(28.dp)
                    )
                }

                // Cover removed/edited native blocks & moved/deleted embedded images with white overlay.
                Canvas(modifier = Modifier.fillMaxSize()) {
                    page.hidden.forEach { hiddenId ->
                        page.blocks.find { it.id == hiddenId && it.native }?.let { h ->
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(h.x * pxPerPt - 1f, h.y * pxPerPt - 1f),
                                size = androidx.compose.ui.geometry.Size(h.w * pxPerPt + 2f, h.h * pxPerPt + 2f)
                            )
                        }
                    }
                    LayoutEngine.imageEdits(page).forEach { (imgId, _) ->
                        page.images.find { it.id == imgId }?.let { orig ->
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(orig.x * pxPerPt, orig.y * pxPerPt),
                                size = androidx.compose.ui.geometry.Size(orig.w * pxPerPt, orig.h * pxPerPt)
                            )
                        }
                    }
                }

                // Overlay blocks (text, marks, images)
                val matchIds = remember(state.searchHits, state.pageIndex) {
                    state.searchHits.filter { it.pageIndex == state.pageIndex }.map { it.blockId }.toSet()
                }
                page.blocks.forEach { block ->
                    val isSelected = !preview && state.selectedId == block.id
                    val isEditing = isSelected && state.editing
                    val isMatch = block.id in matchIds
                    val showVisual = block.changed || block.kind == BlockKind.MARK || (block.kind == BlockKind.IMAGE && !block.embedded)
                    if (preview && !showVisual) return@forEach

                    BlockOverlay(
                        block = block,
                        page = page,
                        pxPerPt = pxPerPt,
                        scaleDp = scaleDp,
                        isSelected = isSelected,
                        isEditing = isEditing,
                        isMatch = isMatch,
                        interactive = !preview && state.mode == EditorMode.EDIT,
                        showVisual = showVisual,
                        onSelect = { edit -> onSelectBlock(block.id, edit) },
                        onUpdate = onUpdateBlock,
                        onSelectionRange = onSelectionRange
                    )
                }

                // Drag creation rectangle
                val ds = drawStart; val de = drawEnd
                if (ds != null && de != null) {
                    val left = min(ds.x, de.x).roundToInt()
                    val top = min(ds.y, de.y).roundToInt()
                    val w = max(2f, abs(de.x - ds.x))
                    val h = max(2f, abs(de.y - ds.y))
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(left, top) }
                            .size(with(density) { w.toDp() }, with(density) { h.toDp() })
                            .background(if (state.mode == EditorMode.MARK) Color(0x4DFFEB39) else Color(0x183566F5))
                            .border(1.5.dp, if (state.mode == EditorMode.MARK) Color(0xFFE5C400) else PliegoColors.Blue)
                    )
                }

                // Mode hint pill at bottom of sheet
                if (state.mode == EditorMode.TEXT || state.mode == EditorMode.MARK) {
                    Surface(
                        color = PliegoColors.ToastBg.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)
                    ) {
                        Text(
                            if (state.mode == EditorMode.MARK) "Arrastra para resaltar un área"
                            else "Arrastra sobre la página para crear un cuadro de texto",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockOverlay(
    block: Block,
    page: Sheet,
    pxPerPt: Float,
    scaleDp: Float,
    isSelected: Boolean,
    isEditing: Boolean,
    isMatch: Boolean,
    interactive: Boolean,
    showVisual: Boolean,
    onSelect: (Boolean) -> Unit,
    onUpdate: (String, Boolean, (Block) -> Block) -> Unit,
    onSelectionRange: (TextSelectionRange) -> Unit
) {
    val xDp = (block.x * scaleDp).dp
    val yDp = (block.y * scaleDp).dp
    val wDp = max(12f, block.w * scaleDp).dp
    val hDp = max(12f, block.h * scaleDp).dp
    val hasIssue = isSelected && LayoutEngine.blockIssue(page, block).isNotEmpty()

    val outlineColor = when {
        hasIssue -> PliegoColors.Danger
        isSelected -> PliegoColors.Blue
        isMatch -> PliegoColors.MatchStroke
        else -> Color.Transparent
    }

    Box(
        modifier = Modifier
            .offset(xDp, yDp)
            .size(wDp, hDp)
            .graphicsLayer { rotationZ = block.angle }
            .background(if (isMatch && !isSelected) PliegoColors.MatchFill else Color.Transparent)
            .border(if (isSelected) 1.6.dp else if (isMatch) 1.dp else 0.dp, outlineColor)
            .let { mod ->
                if (interactive && !isEditing) {
                    mod
                        .clickable {
                            if (isSelected && block.kind == BlockKind.TEXT) onSelect(true)
                            else onSelect(false)
                        }
                        .pointerInput(block.id, isSelected, pxPerPt) {
                            if (isSelected) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    val dxPt = drag.x / pxPerPt
                                    val dyPt = drag.y / pxPerPt
                                    onUpdate("move", false) { cur ->
                                        LayoutEngine.keepOnPage(cur.copy(x = cur.x + dxPt, y = cur.y + dyPt), page)
                                    }
                                }
                            }
                        }
                } else mod
            }
    ) {
        when (block.kind) {
            BlockKind.MARK -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.38f)
                        .background(Color(LayoutEngine.parseColor(block.color, 0xFFFFE234.toInt())))
                )
            }
            BlockKind.IMAGE -> {
                val decoded = remember(block.imageBytesBase64) {
                    block.imageBytesBase64?.let { b64 ->
                        try {
                            val raw = Base64.decode(b64, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(raw, 0, raw.size)
                        } catch (_: Exception) { null }
                    }
                }
                if (decoded != null) {
                    Image(
                        bitmap = decoded.asImageBitmap(),
                        contentDescription = "Imagen insertada",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (block.embedded && isSelected) {
                    Box(Modifier.fillMaxSize().background(PliegoColors.Blue.copy(alpha = 0.08f)))
                }
            }
            BlockKind.TEXT -> {
                val fontFam = when (block.font.lowercase()) {
                    "times new roman", "georgia", "serif" -> FontFamily.Serif
                    "courier new", "monospace" -> FontFamily.Monospace
                    else -> FontFamily.SansSerif
                }
                val decorations = buildList {
                    if (block.underline) add(TextDecoration.Underline)
                    if (block.strike) add(TextDecoration.LineThrough)
                }
                val textStyle = TextStyle(
                    fontFamily = fontFam,
                    fontSize = max(5f, block.size * scaleDp).sp,
                    lineHeight = max(6f, block.size * block.lineHeight * scaleDp).sp,
                    letterSpacing = (block.letterSpacing * scaleDp).sp,
                    color = Color(LayoutEngine.parseColor(block.color)),
                    fontWeight = if (block.bold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (block.italic) FontStyle.Italic else FontStyle.Normal,
                    textDecoration = if (decorations.isEmpty()) TextDecoration.None else TextDecoration.combine(decorations),
                    textAlign = when (block.align) {
                        TextAlign.CENTER -> ComposeAlign.Center
                        TextAlign.RIGHT -> ComposeAlign.End
                        TextAlign.JUSTIFY -> ComposeAlign.Justify
                        TextAlign.LEFT -> ComposeAlign.Start
                    }
                )
                if (isEditing) {
                    var tfv by remember(block.id) { mutableStateOf(TextFieldValue(block.text)) }
                    BasicTextField(
                        value = tfv,
                        onValueChange = { next ->
                            tfv = next
                            onSelectionRange(TextSelectionRange(block.id, next.selection.start, next.selection.end))
                            if (next.text != block.text) {
                                onUpdate("text", true) { it.copy(text = next.text) }
                            }
                        },
                        textStyle = textStyle,
                        cursorBrush = SolidColor(PliegoColors.Blue),
                        modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.86f))
                    )
                } else if (showVisual) {
                    Text(
                        text = block.text,
                        style = textStyle,
                        modifier = Modifier.fillMaxSize().alpha(block.opacity)
                    )
                }
            }
        }

        // Bottom-right resize handle for selected block
        if (isSelected && !isEditing) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 6.dp, y = 6.dp)
                    .size(14.dp)
                    .background(Color.White, RoundedCornerShape(3.dp))
                    .border(2.dp, PliegoColors.Blue, RoundedCornerShape(3.dp))
                    .pointerInput(block.id, pxPerPt) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            val dw = drag.x / pxPerPt
                            val dh = drag.y / pxPerPt
                            onUpdate("resize", false) { cur ->
                                if (cur.kind == BlockKind.TEXT) {
                                    cur.copy(w = (cur.w + dw).coerceIn(24f, page.w - cur.x), fixed = true)
                                } else {
                                    cur.copy(
                                        w = (cur.w + dw).coerceIn(16f, page.w - cur.x),
                                        h = (cur.h + dh).coerceIn(10f, page.h - cur.y)
                                    )
                                }
                            }
                        }
                    }
            )
        }
    }
}
