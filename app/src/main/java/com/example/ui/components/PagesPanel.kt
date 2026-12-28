package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BlockKind
import com.example.model.Sheet
import com.example.ui.theme.PliegoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PagesPanel(
    sessionKey: String,
    pages: List<Sheet>,
    currentIndex: Int,
    renderThumbnail: (String, Int, Int) -> Bitmap?,
    onSelectPage: (Int) -> Unit,
    onArrangePage: (String, Int, Int) -> Unit,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(currentIndex) {
        if (currentIndex in pages.indices) {
            listState.animateScrollToItem(currentIndex)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .background(PliegoColors.White),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Páginas",
                        style = MaterialTheme.typography.titleSmall,
                        color = PliegoColors.Ink
                    )
                    Surface(
                        color = PliegoColors.SubtleBg,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = pages.size.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = PliegoColors.MutedDark,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                if (onClose != null) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("pages_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar páginas",
                            tint = PliegoColors.Muted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = PliegoColors.Line)

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(pages, key = { _, p -> p.uid }) { idx, page ->
                    PageThumbnailCard(
                        sessionKey = sessionKey,
                        index = idx,
                        total = pages.size,
                        page = page,
                        selected = idx == currentIndex,
                        renderThumbnail = renderThumbnail,
                        onSelect = { onSelectPage(idx) },
                        onArrange = { action, target -> onArrangePage(action, idx, target) }
                    )
                }
            }

            HorizontalDivider(color = PliegoColors.Line)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                OutlinedButton(
                    onClick = { onArrangePage("add", (pages.lastIndex).coerceAtLeast(0), pages.size) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_page_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PliegoColors.LineStrong)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = PliegoColors.Blue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Añadir página",
                        style = MaterialTheme.typography.labelLarge,
                        color = PliegoColors.Ink
                    )
                }
            }
        }
    }
}

@Composable
private fun PageThumbnailCard(
    sessionKey: String,
    index: Int,
    total: Int,
    page: Sheet,
    selected: Boolean,
    renderThumbnail: (String, Int, Int) -> Bitmap?,
    onSelect: () -> Unit,
    onArrange: (String, Int) -> Unit
) {
    var bmp by remember(sessionKey, page.src, page.uid) { mutableStateOf<Bitmap?>(null) }
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(sessionKey, page.src) {
        val src = page.src
        if (src != null) {
            bmp = withContext(Dispatchers.IO) {
                renderThumbnail(sessionKey, src, 220)
            }
        } else {
            bmp = null
        }
    }

    val aspect = (page.w / page.h.coerceAtLeast(1f)).coerceIn(0.5f, 1.8f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) PliegoColors.BlueLight else PliegoColors.SubtleBg)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) PliegoColors.Blue else PliegoColors.Line,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onSelect)
            .padding(8.dp)
            .testTag("page_thumb_${index + 1}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .aspectRatio(aspect)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White)
                .border(1.dp, PliegoColors.LineStrong, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center
        ) {
            val bitmap = bmp
            if (bitmap != null && !bitmap.isRecycled) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Miniatura de página ${index + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(6.dp)
                ) {
                    Text(
                        text = if (page.blank) "En blanco" else "${index + 1}",
                        fontSize = 10.sp,
                        color = PliegoColors.Muted
                    )
                    val textCount = page.blocks.count { it.kind == BlockKind.TEXT }
                    if (textCount > 0) {
                        Text(
                            text = "$textCount cuadros",
                            fontSize = 9.sp,
                            color = PliegoColors.Muted
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Página ${index + 1}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) PliegoColors.Blue else PliegoColors.InkBody,
                modifier = Modifier.padding(start = 4.dp)
            )
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.testTag("page_menu_${index + 1}")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription = "Opciones de página ${index + 1}",
                        tint = PliegoColors.Muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Subir") },
                        enabled = index > 0,
                        leadingIcon = { Icon(Icons.Default.ArrowUpward, null, Modifier.size(18.dp)) },
                        onClick = { menuOpen = false; onArrange("move", index - 1) }
                    )
                    DropdownMenuItem(
                        text = { Text("Bajar") },
                        enabled = index < total - 1,
                        leadingIcon = { Icon(Icons.Default.ArrowDownward, null, Modifier.size(18.dp)) },
                        onClick = { menuOpen = false; onArrange("move", index + 1) }
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicar") },
                        enabled = page.fields.isEmpty(),
                        leadingIcon = { Icon(Icons.Default.ContentCopy, null, Modifier.size(18.dp)) },
                        onClick = { menuOpen = false; onArrange("copy", index + 1) }
                    )
                    DropdownMenuItem(
                        text = { Text("Añadir en blanco") },
                        leadingIcon = { Icon(Icons.Default.NoteAdd, null, Modifier.size(18.dp)) },
                        onClick = { menuOpen = false; onArrange("add", index + 1) }
                    )
                    DropdownMenuItem(
                        text = { Text("Eliminar", color = PliegoColors.Danger) },
                        enabled = total > 1 && page.fields.isEmpty(),
                        leadingIcon = {
                            Icon(
                                Icons.Default.DeleteOutline,
                                null,
                                tint = if (total > 1 && page.fields.isEmpty()) PliegoColors.Danger else PliegoColors.Muted,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = { menuOpen = false; onArrange("remove", index) }
                    )
                }
            }
        }
    }
}
