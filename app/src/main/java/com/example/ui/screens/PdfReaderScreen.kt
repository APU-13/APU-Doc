package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Highlight
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.engine.DocumentEngine
import com.example.data.model.AnnotationKind
import com.example.data.model.DeskItem
import com.example.data.model.NormalizedPoint
import com.example.data.model.OpenTab
import com.example.data.model.OpenTabWithItem
import com.example.data.model.PdfAnnotation
import com.example.data.model.SavedSignature
import com.example.data.model.parseNormalizedPoints
import com.example.data.model.parsePageRotations
import com.example.data.model.toCsv
import com.example.data.model.toPageRotationsCsv
import com.example.ui.components.GlassCard
import com.example.ui.components.SignatureStudioSheet
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.MarkupColors
import com.example.ui.theme.SignatureFontFamily
import kotlinx.coroutines.launch

enum class PdfTool(val label: String, val icon: ImageVector) {
    READ("Read", Icons.Outlined.PanTool),
    HIGHLIGHT("Highlight", Icons.Outlined.Highlight),
    UNDERLINE("Underline", Icons.Outlined.FormatUnderlined),
    STRIKEOUT("Strike", Icons.Outlined.FormatStrikethrough),
    INK("Ink", Icons.Outlined.BorderColor),
    RECT("Box", Icons.Outlined.CropSquare),
    NOTE("Note", Icons.Outlined.StickyNote2),
    SIGN("Sign", Icons.Outlined.Draw)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    item: DeskItem,
    tab: OpenTab,
    openTabs: List<OpenTabWithItem>,
    annotations: List<PdfAnnotation>,
    savedSignatures: List<SavedSignature>,
    documentEngine: DocumentEngine,
    onBack: () -> Unit,
    onSwitchTab: (DeskItem) -> Unit,
    onCloseTab: (Long) -> Unit,
    onUpdateTabSession: (OpenTab) -> Unit,
    onAddAnnotation: (PdfAnnotation, (Long) -> Unit) -> Unit,
    onDeleteAnnotation: (Long) -> Unit,
    onCreateDrawnSignature: (String, List<List<NormalizedPoint>>, Long, (SavedSignature) -> Unit) -> Unit,
    onCreateTypedSignature: (String, String, Long, (SavedSignature) -> Unit) -> Unit,
    onDeleteSignature: (SavedSignature) -> Unit,
    onOpenExternally: (String, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val glass = LocalGlassPalette.current

    var pageCount by remember(item.id) { mutableIntStateOf(item.pageCount.coerceAtLeast(0)) }
    var activeTool by remember { mutableStateOf(PdfTool.READ) }
    var selectedColor by remember { mutableLongStateOf(MarkupColors.first()) }
    var strokeWidth by remember { mutableFloatStateOf(6f) }
    var zoomScale by remember(tab.id) { mutableFloatStateOf(tab.zoomScale.coerceIn(1f, 2.6f)) }
    var showPageSheet by remember { mutableStateOf(false) }
    var showSignatureSheet by remember { mutableStateOf(false) }
    var pendingSignature by remember { mutableStateOf<SavedSignature?>(null) }
    var pendingNoteTarget by remember { mutableStateOf<Pair<Int, NormalizedPoint>?>(null) }
    var isExporting by remember { mutableStateOf(false) }

    val pageRotations = remember(tab.id) {
        mutableStateMapOf<Int, Int>().apply { putAll(parsePageRotations(tab.pageRotationsCsv)) }
    }
    val undoStack = remember(item.id) { mutableStateListOf<PdfAnnotation>() }
    val redoStack = remember(item.id) { mutableStateListOf<PdfAnnotation>() }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = tab.lastPageIndex.coerceAtLeast(0))
    val currentPageIndex by remember { derivedStateOf { listState.firstVisibleItemIndex } }
    val sigMap = remember(savedSignatures) { savedSignatures.associateBy { it.id } }

    LaunchedEffect(item.filePath) {
        val path = item.filePath ?: return@LaunchedEffect
        val count = documentEngine.getPdfPageCount(path)
        if (count > 0) pageCount = count
    }

    fun persistSession() {
        onUpdateTabSession(
            tab.copy(
                lastPageIndex = currentPageIndex,
                zoomScale = zoomScale,
                pageRotationsCsv = pageRotations.toPageRotationsCsv(),
                lastOpenedAt = System.currentTimeMillis()
            )
        )
    }

    BackHandler {
        persistSession()
        onBack()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val path = item.filePath ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isExporting = true
            val ok = context.contentResolver.openOutputStream(uri)?.use { out ->
                documentEngine.exportAnnotatedPdf(
                    sourcePath = path,
                    outputStream = out,
                    annotations = annotations,
                    signatures = sigMap,
                    pageRotations = pageRotations.toMap()
                )
            } ?: false
            isExporting = false
            onNotify(if (ok) "Signed & annotated PDF exported!" else "Could not export PDF")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Persistent Multi-Tab Strip
        if (openTabs.size > 1) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(openTabs, key = { it.tab.id }) { entry ->
                    val active = entry.item.id == item.id
                    GlassCard(
                        shape = RoundedCornerShape(16.dp),
                        elevated = active,
                        tintColor = if (active) MaterialTheme.colorScheme.primary else null,
                        onClick = {
                            if (!active) {
                                persistSession()
                                onSwitchTab(entry.item)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = entry.item.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(108.dp)
                            )
                            IconButton(onClick = { onCloseTab(entry.item.id) }) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = "Close tab",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Liquid Glass Reader Chrome
        GlassCard(
            shape = RoundedCornerShape(24.dp),
            elevated = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { persistSession(); onBack() }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (pageCount > 0) "Page ${currentPageIndex + 1} / $pageCount  •  ${(zoomScale * 100).toInt()}%"
                        else "Loading PDF…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    enabled = undoStack.isNotEmpty() || annotations.isNotEmpty(),
                    onClick = {
                        val last = undoStack.removeLastOrNull() ?: annotations.lastOrNull()
                        if (last != null) {
                            redoStack.add(last)
                            onDeleteAnnotation(last.id)
                        }
                    }
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = stringResource(R.string.cd_undo))
                }
                IconButton(
                    enabled = redoStack.isNotEmpty(),
                    onClick = {
                        val restored = redoStack.removeLastOrNull() ?: return@IconButton
                        onAddAnnotation(restored.copy(id = 0L)) { newId ->
                            undoStack.add(restored.copy(id = newId))
                        }
                    }
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = stringResource(R.string.cd_redo))
                }
                IconButton(onClick = {
                    val next = ((pageRotations[currentPageIndex] ?: 0) + 90) % 360
                    pageRotations[currentPageIndex] = next
                    persistSession()
                }) {
                    Icon(Icons.Outlined.RotateRight, contentDescription = stringResource(R.string.cd_rotate))
                }
                IconButton(onClick = { showPageSheet = true }) {
                    Icon(Icons.Outlined.GridView, contentDescription = stringResource(R.string.cd_pages))
                }
                IconButton(
                    onClick = {
                        val outName = item.title.removeSuffix(".pdf") + "_signed.pdf"
                        exportLauncher.launch(outName)
                    },
                    modifier = Modifier.testTag("pdf_export_button")
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            Icons.Outlined.SaveAlt,
                            contentDescription = stringResource(R.string.cd_export),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Signature Placement Banner
        AnimatedVisibility(visible = activeTool == PdfTool.SIGN && pendingSignature != null) {
            GlassCard(
                tintColor = MaterialTheme.colorScheme.secondary,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Tap anywhere on a page to place \"${pendingSignature?.label}\"",
                        style = MaterialTheme.typography.labelMedium
                    )
                    TextButton(onClick = { pendingSignature = null; activeTool = PdfTool.READ }) {
                        Text("Done")
                    }
                }
            }
        }

        // Scrollable PDF Pages Area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val filePath = item.filePath
            if (filePath.isNullOrBlank() || pageCount == 0) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Unable to render PDF pages", style = MaterialTheme.typography.titleMedium)
                        if (!filePath.isNullOrBlank()) {
                            TextButton(onClick = { onOpenExternally(filePath, item.mimeType) }) {
                                Icon(Icons.Outlined.OpenInNew, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Open with external app")
                            }
                        }
                    }
                }
            } else {
                val pagesByIndex = remember(annotations) { annotations.groupBy { it.pageIndex } }
                LazyColumn(
                    state = listState,
                    userScrollEnabled = activeTool == PdfTool.READ || activeTool == PdfTool.SIGN || activeTool == PdfTool.NOTE,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items((0 until pageCount).toList(), key = { "${item.id}_p_$it" }) { pageIdx ->
                        val rot = pageRotations[pageIdx] ?: 0
                        PdfPageView(
                            itemId = item.id,
                            filePath = filePath,
                            pageIndex = pageIdx,
                            rotationDegrees = rot,
                            zoomScale = zoomScale,
                            annotations = pagesByIndex[pageIdx].orEmpty(),
                            signatures = sigMap,
                            activeTool = activeTool,
                            selectedColor = selectedColor,
                            strokeWidth = strokeWidth,
                            documentEngine = documentEngine,
                            onCreateAnnotation = { ann ->
                                redoStack.clear()
                                onAddAnnotation(ann) { newId ->
                                    undoStack.add(ann.copy(id = newId))
                                }
                            },
                            onTapForSignature = { pt ->
                                val sig = pendingSignature
                                if (sig != null) {
                                    val halfW = 0.16f
                                    val halfH = 0.048f
                                    val ann = PdfAnnotation(
                                        itemId = item.id,
                                        pageIndex = pageIdx,
                                        kind = AnnotationKind.SIGNATURE.name,
                                        colorArgb = sig.inkColorArgb,
                                        x1 = (pt.x - halfW).coerceIn(0f, 0.68f),
                                        y1 = (pt.y - halfH).coerceIn(0f, 0.90f),
                                        x2 = (pt.x + halfW).coerceIn(0.32f, 1f),
                                        y2 = (pt.y + halfH).coerceIn(0.10f, 1f),
                                        textPayload = sig.typedText,
                                        signatureId = sig.id
                                    )
                                    redoStack.clear()
                                    onAddAnnotation(ann) { newId ->
                                        undoStack.add(ann.copy(id = newId))
                                    }
                                    onNotify("Signature placed on page ${pageIdx + 1}")
                                    pendingSignature = null
                                    activeTool = PdfTool.READ
                                } else {
                                    showSignatureSheet = true
                                }
                            },
                            onTapForNote = { pt ->
                                pendingNoteTarget = pageIdx to pt
                            }
                        )
                    }
                }
            }

            // Zoom Pill Overlay
            GlassCard(
                shape = RoundedCornerShape(22.dp),
                elevated = true,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { zoomScale = (zoomScale - 0.25f).coerceAtLeast(1f) }) {
                        Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { zoomScale = (zoomScale + 0.25f).coerceAtMost(2.5f) }) {
                        Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in", modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Markup Style Strip (Color + Stroke width)
        AnimatedVisibility(
            visible = activeTool in setOf(
                PdfTool.HIGHLIGHT, PdfTool.UNDERLINE, PdfTool.STRIKEOUT, PdfTool.INK, PdfTool.RECT
            )
        ) {
            GlassCard(
                shape = RoundedCornerShape(22.dp),
                elevated = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(MarkupColors) { argb ->
                            val chosen = argb == selectedColor
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable { selectedColor = argb },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (chosen) 26.dp else 20.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb.toInt()))
                                        .border(
                                            width = if (chosen) 2.5.dp else 1.dp,
                                            color = if (chosen) MaterialTheme.colorScheme.onSurface else Color.White,
                                            shape = CircleShape
                                        )
                                )
                            }
                        }
                    }
                    if (activeTool == PdfTool.INK || activeTool == PdfTool.RECT) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Text("Stroke", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = strokeWidth,
                                onValueChange = { strokeWidth = it },
                                valueRange = 2f..18f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Floating Liquid Glass Markup Dock
        GlassCard(
            shape = RoundedCornerShape(28.dp),
            elevated = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                items(PdfTool.entries) { tool ->
                    val active = tool == activeTool
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                if (active) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent
                            )
                            .clickable {
                                if (tool == PdfTool.SIGN) {
                                    activeTool = PdfTool.SIGN
                                    showSignatureSheet = true
                                } else {
                                    activeTool = tool
                                    pendingSignature = null
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("pdf_tool_${tool.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = tool.icon,
                            contentDescription = tool.label,
                            tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = tool.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // Add Sticky Text Note Dialog
    pendingNoteTarget?.let { (pageIdx, pt) ->
        var noteText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingNoteTarget = null },
            title = { Text("Add Text Note (Page ${pageIdx + 1})") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = { Text("Enter comment or markup note…") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (noteText.isNotBlank()) {
                            val ann = PdfAnnotation(
                                itemId = item.id,
                                pageIndex = pageIdx,
                                kind = AnnotationKind.TEXT_NOTE.name,
                                colorArgb = 0xFFF59E0BL,
                                x1 = pt.x.coerceIn(0.02f, 0.72f),
                                y1 = pt.y.coerceIn(0.02f, 0.88f),
                                textPayload = noteText.trim()
                            )
                            redoStack.clear()
                            onAddAnnotation(ann) { newId -> undoStack.add(ann.copy(id = newId)) }
                        }
                        pendingNoteTarget = null
                    }
                ) { Text("Place Note") }
            },
            dismissButton = {
                TextButton(onClick = { pendingNoteTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Page Jump & Thumbnail Sheet
    if (showPageSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPageSheet = false },
            sheetState = sheetState,
            containerColor = glass.cardFillElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Jump to Page ($pageCount)", style = MaterialTheme.typography.headlineSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items((0 until pageCount).toList()) { idx ->
                        val active = idx == currentPageIndex
                        GlassCard(
                            tintColor = if (active) MaterialTheme.colorScheme.primary else null,
                            shape = RoundedCornerShape(14.dp),
                            onClick = {
                                showPageSheet = false
                                scope.launch { listState.animateScrollToItem(idx) }
                            },
                            modifier = Modifier
                                .width(84.dp)
                                .height(112.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSignatureSheet) {
        SignatureStudioSheet(
            savedSignatures = savedSignatures,
            onDismiss = { showSignatureSheet = false },
            onSelectSignature = { sig ->
                pendingSignature = sig
                activeTool = PdfTool.SIGN
            },
            onCreateDrawn = { lbl, strokes, color ->
                onCreateDrawnSignature(lbl, strokes, color) { created ->
                    pendingSignature = created
                    activeTool = PdfTool.SIGN
                }
            },
            onCreateTyped = { lbl, text, color ->
                onCreateTypedSignature(lbl, text, color) { created ->
                    pendingSignature = created
                    activeTool = PdfTool.SIGN
                }
            },
            onDeleteSignature = onDeleteSignature
        )
    }
}

@Composable
private fun PdfPageView(
    itemId: Long,
    filePath: String,
    pageIndex: Int,
    rotationDegrees: Int,
    zoomScale: Float,
    annotations: List<PdfAnnotation>,
    signatures: Map<Long, SavedSignature>,
    activeTool: PdfTool,
    selectedColor: Long,
    strokeWidth: Float,
    documentEngine: DocumentEngine,
    onCreateAnnotation: (PdfAnnotation) -> Unit,
    onTapForSignature: (NormalizedPoint) -> Unit,
    onTapForNote: (NormalizedPoint) -> Unit
) {
    var pageBitmap by remember(filePath, pageIndex, rotationDegrees) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(filePath, pageIndex, rotationDegrees) {
        pageBitmap = documentEngine.renderPdfPage(
            filePath = filePath,
            pageIndex = pageIndex,
            targetWidthPx = 1120,
            rotationDegrees = rotationDegrees
        )
    }

    val aspect = pageBitmap?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: 0.707f
    var livePoints by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
    var dragStart by remember { mutableStateOf<NormalizedPoint?>(null) }
    var dragCurrent by remember { mutableStateOf<NormalizedPoint?>(null) }

    val pageItemId = itemId

    Box(
        modifier = Modifier
            .fillMaxWidth(zoomScale.coerceIn(1f, 2.5f))
            .aspectRatio(aspect)
            .shadow(6.dp, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White)
    ) {
        val bmp = pageBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "PDF page ${pageIndex + 1}",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }

        // Non-destructive annotation & interaction overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(activeTool, selectedColor, strokeWidth, pageIndex) {
                    when (activeTool) {
                        PdfTool.SIGN -> detectTapGestures { offset ->
                            onTapForSignature(
                                NormalizedPoint(
                                    (offset.x / size.width).coerceIn(0f, 1f),
                                    (offset.y / size.height).coerceIn(0f, 1f)
                                )
                            )
                        }
                        PdfTool.NOTE -> detectTapGestures { offset ->
                            onTapForNote(
                                NormalizedPoint(
                                    (offset.x / size.width).coerceIn(0f, 1f),
                                    (offset.y / size.height).coerceIn(0f, 1f)
                                )
                            )
                        }
                        PdfTool.INK -> detectDragGestures(
                            onDragStart = { off ->
                                livePoints = listOf(NormalizedPoint(off.x / size.width, off.y / size.height))
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                livePoints = livePoints + NormalizedPoint(
                                    (change.position.x / size.width).coerceIn(0f, 1f),
                                    (change.position.y / size.height).coerceIn(0f, 1f)
                                )
                            },
                            onDragEnd = {
                                if (livePoints.size >= 2) {
                                    onCreateAnnotation(
                                        PdfAnnotation(
                                            itemId = pageItemId,
                                            pageIndex = pageIndex,
                                            kind = AnnotationKind.INK.name,
                                            colorArgb = selectedColor,
                                            strokeWidth = strokeWidth,
                                            pointsCsv = livePoints.toCsv()
                                        )
                                    )
                                }
                                livePoints = emptyList()
                            },
                            onDragCancel = { livePoints = emptyList() }
                        )
                        PdfTool.HIGHLIGHT, PdfTool.UNDERLINE, PdfTool.STRIKEOUT, PdfTool.RECT -> detectDragGestures(
                            onDragStart = { off ->
                                val pt = NormalizedPoint(
                                    (off.x / size.width).coerceIn(0f, 1f),
                                    (off.y / size.height).coerceIn(0f, 1f)
                                )
                                dragStart = pt
                                dragCurrent = pt
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                dragCurrent = NormalizedPoint(
                                    (change.position.x / size.width).coerceIn(0f, 1f),
                                    (change.position.y / size.height).coerceIn(0f, 1f)
                                )
                            },
                            onDragEnd = {
                                val s = dragStart
                                val e = dragCurrent
                                if (s != null && e != null) {
                                    val kind = when (activeTool) {
                                        PdfTool.HIGHLIGHT -> AnnotationKind.HIGHLIGHT
                                        PdfTool.UNDERLINE -> AnnotationKind.UNDERLINE
                                        PdfTool.STRIKEOUT -> AnnotationKind.STRIKEOUT
                                        else -> AnnotationKind.RECT
                                    }
                                    onCreateAnnotation(
                                        PdfAnnotation(
                                            itemId = pageItemId,
                                            pageIndex = pageIndex,
                                            kind = kind.name,
                                            colorArgb = selectedColor,
                                            strokeWidth = strokeWidth,
                                            x1 = s.x, y1 = s.y, x2 = e.x, y2 = e.y
                                        )
                                    )
                                }
                                dragStart = null
                                dragCurrent = null
                            },
                            onDragCancel = { dragStart = null; dragCurrent = null }
                        )
                        PdfTool.READ -> Unit
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                annotations.forEach { ann ->
                    val col = Color(ann.colorArgb.toInt())
                    when (ann.annotationKind) {
                        AnnotationKind.HIGHLIGHT -> {
                            val l = minOf(ann.x1, ann.x2) * w
                            val t = minOf(ann.y1, ann.y2) * h
                            val rw = kotlin.math.abs(ann.x2 - ann.x1) * w
                            val rh = (kotlin.math.abs(ann.y2 - ann.y1) * h).coerceAtLeast(18f)
                            drawRoundRect(
                                color = col.copy(alpha = 0.36f),
                                topLeft = Offset(l, t),
                                size = Size(rw, rh),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                        }
                        AnnotationKind.UNDERLINE, AnnotationKind.STRIKEOUT -> {
                            drawLine(
                                color = col,
                                start = Offset(ann.x1 * w, ann.y1 * h),
                                end = Offset(ann.x2 * w, ann.y1 * h),
                                strokeWidth = ann.strokeWidth.coerceAtLeast(3f),
                                cap = StrokeCap.Round
                            )
                        }
                        AnnotationKind.RECT -> {
                            val l = minOf(ann.x1, ann.x2) * w
                            val t = minOf(ann.y1, ann.y2) * h
                            drawRoundRect(
                                color = col,
                                topLeft = Offset(l, t),
                                size = Size(kotlin.math.abs(ann.x2 - ann.x1) * w, kotlin.math.abs(ann.y2 - ann.y1) * h),
                                cornerRadius = CornerRadius(8f, 8f),
                                style = Stroke(width = ann.strokeWidth)
                            )
                        }
                        AnnotationKind.INK -> {
                            val pts = ann.pointsCsv.parseNormalizedPoints()
                            if (pts.size >= 2) {
                                val path = Path().apply {
                                    moveTo(pts.first().x * w, pts.first().y * h)
                                    for (k in 1 until pts.size) lineTo(pts[k].x * w, pts[k].y * h)
                                }
                                drawPath(
                                    path = path,
                                    color = col,
                                    style = Stroke(width = ann.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                        else -> Unit
                    }
                }

                // Live ink preview
                if (livePoints.size >= 2) {
                    val path = Path().apply {
                        moveTo(livePoints.first().x * w, livePoints.first().y * h)
                        for (k in 1 until livePoints.size) lineTo(livePoints[k].x * w, livePoints[k].y * h)
                    }
                    drawPath(
                        path = path,
                        color = Color(selectedColor.toInt()),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                // Live drag highlight/rect preview
                val ds = dragStart
                val dc = dragCurrent
                if (ds != null && dc != null) {
                    val col = Color(selectedColor.toInt())
                    when (activeTool) {
                        PdfTool.HIGHLIGHT -> drawRoundRect(
                            color = col.copy(alpha = 0.36f),
                            topLeft = Offset(minOf(ds.x, dc.x) * w, minOf(ds.y, dc.y) * h),
                            size = Size(kotlin.math.abs(dc.x - ds.x) * w, kotlin.math.abs(dc.y - ds.y) * h),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        PdfTool.UNDERLINE, PdfTool.STRIKEOUT -> drawLine(
                            color = col,
                            start = Offset(ds.x * w, ds.y * h),
                            end = Offset(dc.x * w, ds.y * h),
                            strokeWidth = 4f
                        )
                        PdfTool.RECT -> drawRoundRect(
                            color = col,
                            topLeft = Offset(minOf(ds.x, dc.x) * w, minOf(ds.y, dc.y) * h),
                            size = Size(kotlin.math.abs(dc.x - ds.x) * w, kotlin.math.abs(dc.y - ds.y) * h),
                            cornerRadius = CornerRadius(8f, 8f),
                            style = Stroke(width = strokeWidth)
                        )
                        else -> Unit
                    }
                }
            }

            // Render Text Notes & Signatures as crisp layered Compose widgets
            androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val cw = maxWidth
                val ch = maxHeight
                annotations.forEach { ann ->
                    when (ann.annotationKind) {
                        AnnotationKind.TEXT_NOTE -> {
                            Box(
                                modifier = Modifier
                                    .padding(start = cw * ann.x1, top = ch * ann.y1)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xE8FEF9C3))
                                    .border(1.dp, Color(ann.colorArgb.toInt()), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = ann.textPayload,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF0F172A),
                                    maxLines = 4
                                )
                            }
                        }
                        AnnotationKind.SIGNATURE -> {
                            val sig = ann.signatureId?.let { signatures[it] }
                            val boxW = (cw * (ann.x2 - ann.x1)).coerceAtLeast(80.dp)
                            val boxH = (ch * (ann.y2 - ann.y1)).coerceAtLeast(32.dp)
                            Box(
                                modifier = Modifier
                                    .padding(start = cw * ann.x1, top = ch * ann.y1)
                                    .size(boxW, boxH),
                                contentAlignment = Alignment.Center
                            ) {
                                if (sig != null && !sig.isTyped && !sig.imagePath.isNullOrBlank()) {
                                    val bmp = remember(sig.imagePath) { BitmapFactory.decodeFile(sig.imagePath) }
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Placed signature",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                } else {
                                    Text(
                                        text = sig?.typedText?.ifBlank { ann.textPayload } ?: ann.textPayload,
                                        fontFamily = SignatureFontFamily,
                                        fontSize = 22.sp,
                                        color = Color((sig?.inkColorArgb ?: ann.colorArgb).toInt()),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }

        // Subtle page badge
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(text = "${pageIndex + 1}", style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
    }
}
