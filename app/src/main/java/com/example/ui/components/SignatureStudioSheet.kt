package com.example.ui.components

import android.graphics.BitmapFactory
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.NormalizedPoint
import com.example.data.model.SavedSignature
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.SignatureFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignatureStudioSheet(
    savedSignatures: List<SavedSignature>,
    onDismiss: () -> Unit,
    onSelectSignature: (SavedSignature) -> Unit,
    onCreateDrawn: (label: String, strokes: List<List<NormalizedPoint>>, colorArgb: Long) -> Unit,
    onCreateTyped: (label: String, text: String, colorArgb: Long) -> Unit,
    onDeleteSignature: (SavedSignature) -> Unit
) {
    val glass = LocalGlassPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isTypedMode by remember { mutableStateOf(false) }
    var typedName by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var selectedColor by remember { mutableLongStateOf(0xFF0F172AL) }
    val strokes = remember { mutableStateListOf<List<NormalizedPoint>>() }
    var currentStroke by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }

    val sigColors = listOf(0xFF0F172AL, 0xFF1D4ED8L, 0xFF0F766EL, 0xFFBE123CL)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = glass.cardFillElevated,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Signature Studio",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Saved signatures strip
            if (savedSignatures.isNotEmpty()) {
                Text(
                    text = "Saved Signatures — tap to place",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(savedSignatures, key = { it.id }) { sig ->
                        Box(
                            modifier = Modifier
                                .width(156.dp)
                                .height(68.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                .clickable { onSelectSignature(sig); onDismiss() }
                                .padding(8.dp)
                        ) {
                            if (!sig.isTyped && !sig.imagePath.isNullOrBlank()) {
                                val bmp = remember(sig.imagePath) { BitmapFactory.decodeFile(sig.imagePath) }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = sig.label,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            } else {
                                Text(
                                    text = sig.typedText.ifBlank { sig.label },
                                    fontFamily = SignatureFontFamily,
                                    fontSize = 24.sp,
                                    color = Color(sig.inkColorArgb.toInt()),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteSignature(sig) },
                                modifier = Modifier.align(Alignment.TopEnd)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete signature",
                                    tint = Color(0xFF64748B),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Create new toggle
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !isTypedMode,
                    onClick = { isTypedMode = false },
                    label = { Text("Draw") },
                    modifier = Modifier.height(48.dp)
                )
                FilterChip(
                    selected = isTypedMode,
                    onClick = { isTypedMode = true },
                    label = { Text("Type") },
                    modifier = Modifier.height(48.dp)
                )
                Spacer(modifier = Modifier.weight(1f))
                sigColors.forEach { argb ->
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
                                    color = if (chosen) MaterialTheme.colorScheme.primary else Color.White,
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }

            if (!isTypedMode) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White)
                        .border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        val nx = (offset.x / size.width).coerceIn(0f, 1f)
                                        val ny = (offset.y / size.height).coerceIn(0f, 1f)
                                        currentStroke = listOf(NormalizedPoint(nx, ny))
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                        val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                        currentStroke = currentStroke + NormalizedPoint(nx, ny)
                                    },
                                    onDragEnd = {
                                        if (currentStroke.isNotEmpty()) {
                                            strokes.add(currentStroke)
                                            currentStroke = emptyList()
                                        }
                                    },
                                    onDragCancel = { currentStroke = emptyList() }
                                )
                            }
                    ) {
                        // Subtle baseline guide
                        val guideY = size.height * 0.72f
                        drawLine(
                            color = Color(0xFFE2E8F0),
                            start = androidx.compose.ui.geometry.Offset(32f, guideY),
                            end = androidx.compose.ui.geometry.Offset(size.width - 32f, guideY),
                            strokeWidth = 2f
                        )
                        val drawStroke = { pts: List<NormalizedPoint> ->
                            if (pts.size >= 2) {
                                val path = Path().apply {
                                    moveTo(pts.first().x * size.width, pts.first().y * size.height)
                                    for (i in 1 until pts.size) {
                                        lineTo(pts[i].x * size.width, pts[i].y * size.height)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = Color(selectedColor.toInt()),
                                    style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                        strokes.forEach { drawStroke(it) }
                        drawStroke(currentStroke)
                    }
                    if (strokes.isEmpty() && currentStroke.isEmpty()) {
                        Text(
                            text = "Sign here with finger or stylus",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    IconButton(
                        onClick = { strokes.clear(); currentStroke = emptyList() },
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Clear,
                            contentDescription = "Clear canvas",
                            tint = Color(0xFF64748B)
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = typedName,
                    onValueChange = { typedName = it },
                    label = { Text("Type your signature") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = typedName.ifBlank { "Your Name" },
                        fontFamily = SignatureFontFamily,
                        fontSize = 40.sp,
                        color = if (typedName.isBlank()) Color(0xFFCBD5E1) else Color(selectedColor.toInt()),
                        maxLines = 1
                    )
                }
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Label (optional)") },
                placeholder = { Text("e.g., Personal Signature") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        if (!isTypedMode && strokes.isNotEmpty()) {
                            onCreateDrawn(label.ifBlank { "Drawn Signature" }, strokes.toList(), selectedColor)
                            onDismiss()
                        } else if (isTypedMode && typedName.isNotBlank()) {
                            onCreateTyped(label.ifBlank { typedName }, typedName.trim(), selectedColor)
                            onDismiss()
                        }
                    },
                    enabled = if (!isTypedMode) strokes.isNotEmpty() else typedName.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_signature_button")
                ) {
                    Text("Save & Use")
                }
            }
        }
    }
}
