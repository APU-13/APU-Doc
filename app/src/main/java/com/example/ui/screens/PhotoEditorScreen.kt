package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.engine.ImageEngine
import com.example.data.engine.PhotoInkStroke
import com.example.data.local.LocalFileStore
import com.example.data.model.CropPreset
import com.example.data.model.DeskItem
import com.example.data.model.NormalizedPoint
import com.example.data.model.PhotoEditState
import com.example.ui.components.GlassCard
import com.example.ui.theme.MarkupColors
import kotlinx.coroutines.launch

@Composable
fun PhotoEditorScreen(
    item: DeskItem,
    fileStore: LocalFileStore,
    onBack: () -> Unit,
    onSaved: (DeskItem) -> Unit,
    onExportImageAsPdf: (imagePath: String, title: String) -> Unit,
    onNotify: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var editState by remember(item.id) { mutableStateOf(PhotoEditState.parse(item.photoEditJson)) }
    var caption by remember(item.id) { mutableStateOf(item.bodyContent) }
    var inkMode by remember { mutableStateOf(false) }
    var inkColor by remember { mutableLongStateOf(0xFFE11D48L) }
    val strokes = remember { mutableStateListOf<PhotoInkStroke>() }
    var currentPts by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }
    var isSaving by remember { mutableStateOf(false) }

    val baseBitmap = remember(item.filePath, item.updatedAt) {
        item.filePath?.let { BitmapFactory.decodeFile(it) }
    }

    val liveColorFilter = remember(editState.exposure, editState.contrast, editState.saturation, editState.warmth) {
        val cm = ImageEngine.buildColorMatrix(editState)
        ColorFilter.colorMatrix(ColorMatrix(cm.array))
    }

    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Toolbar
        GlassCard(shape = RoundedCornerShape(24.dp), elevated = true, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                IconButton(onClick = { inkMode = !inkMode }) {
                    Icon(
                        Icons.Outlined.BorderColor,
                        contentDescription = "Draw on photo",
                        tint = if (inkMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = {
                    editState = PhotoEditState()
                    strokes.clear()
                }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Reset adjustments")
                }
                item.filePath?.let { path ->
                    IconButton(onClick = { onExportImageAsPdf(path, item.title) }) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Export photo as PDF")
                    }
                }
                IconButton(
                    enabled = !isSaving && item.filePath != null,
                    onClick = {
                        val src = item.filePath ?: return@IconButton
                        scope.launch {
                            isSaving = true
                            val outFile = fileStore.createNewFile(fileStore.photosDir, "photo_edit", "jpg")
                            val ok = ImageEngine.renderAndSave(
                                sourcePath = src,
                                outputFile = outFile,
                                editState = editState,
                                strokes = strokes.toList()
                            )
                            isSaving = false
                            if (ok) {
                                onSaved(
                                    item.copy(
                                        filePath = outFile.absolutePath,
                                        fileSizeBytes = outFile.length(),
                                        bodyContent = caption,
                                        snippet = caption.ifBlank { "Edited photo note" },
                                        photoEditJson = "",
                                        updatedAt = System.currentTimeMillis()
                                    )
                                )
                                strokes.clear()
                                editState = PhotoEditState()
                                onNotify("Photo saved!")
                            } else {
                                onNotify("Could not save edited photo")
                            }
                        }
                    },
                    modifier = Modifier.testTag("photo_save_button")
                ) {
                    if (isSaving) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Outlined.Check, contentDescription = "Save photo", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Photo Canvas with Live ColorMatrix Preview
        GlassCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0F172A))
                    .pointerInput(inkMode, inkColor) {
                        if (inkMode) {
                            detectDragGestures(
                                onDragStart = { off ->
                                    currentPts = listOf(NormalizedPoint(off.x / size.width, off.y / size.height))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentPts = currentPts + NormalizedPoint(
                                        (change.position.x / size.width).coerceIn(0f, 1f),
                                        (change.position.y / size.height).coerceIn(0f, 1f)
                                    )
                                },
                                onDragEnd = {
                                    if (currentPts.size >= 2) {
                                        strokes.add(PhotoInkStroke(currentPts, inkColor))
                                    }
                                    currentPts = emptyList()
                                },
                                onDragCancel = { currentPts = emptyList() }
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                if (baseBitmap != null) {
                    Image(
                        bitmap = baseBitmap.asImageBitmap(),
                        contentDescription = item.title,
                        colorFilter = liveColorFilter,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                rotationZ = editState.rotationDegrees.toFloat()
                                scaleX = if (editState.flipHorizontal) -1f else 1f
                                scaleY = if (editState.flipVertical) -1f else 1f
                            }
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val drawS = { pts: List<NormalizedPoint>, col: Long ->
                            if (pts.size >= 2) {
                                val path = Path().apply {
                                    moveTo(pts.first().x * size.width, pts.first().y * size.height)
                                    for (i in 1 until pts.size) {
                                        lineTo(pts[i].x * size.width, pts[i].y * size.height)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = Color(col.toInt()),
                                    style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                        strokes.forEach { drawS(it.points, it.colorArgb) }
                        drawS(currentPts, inkColor)
                    }
                } else {
                    Text("Unable to load image", color = Color.White)
                }
            }
        }

        // Caption note
        OutlinedTextField(
            value = caption,
            onValueChange = { caption = it },
            label = { Text("Photo note / caption") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Editor Controls Glass Panel
        GlassCard(shape = RoundedCornerShape(24.dp), elevated = true, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (inkMode) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(MarkupColors) { argb ->
                            val chosen = argb == inkColor
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable { inkColor = argb },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (chosen) 26.dp else 20.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb.toInt()))
                                        .border(if (chosen) 2.5.dp else 1.dp, Color.White, CircleShape)
                                )
                            }
                        }
                    }
                } else {
                    // Transform & Crop Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(onClick = { editState = editState.copy(rotationDegrees = (editState.rotationDegrees + 90) % 360) }) {
                            Icon(Icons.Outlined.RotateRight, contentDescription = "Rotate 90°")
                        }
                        IconButton(onClick = { editState = editState.copy(flipHorizontal = !editState.flipHorizontal) }) {
                            Icon(Icons.Outlined.Flip, contentDescription = "Flip horizontal")
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(CropPreset.entries) { preset ->
                                FilterChip(
                                    selected = editState.cropPreset == preset,
                                    onClick = { editState = editState.copy(cropPreset = preset) },
                                    label = { Text(preset.label) },
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                    }
                    AdjustSlider("Exposure", editState.exposure, -1f..1f) { editState = editState.copy(exposure = it) }
                    AdjustSlider("Contrast", editState.contrast, 0.5f..1.8f) { editState = editState.copy(contrast = it) }
                    AdjustSlider("Saturation", editState.saturation, 0f..2f) { editState = editState.copy(saturation = it) }
                    AdjustSlider("Warmth", editState.warmth, -1f..1f) { editState = editState.copy(warmth = it) }
                }
            }
        }
    }
}

@Composable
private fun AdjustSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(0.28f))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(0.72f).height(28.dp)
        )
    }
}
