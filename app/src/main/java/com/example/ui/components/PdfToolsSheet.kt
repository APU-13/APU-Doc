package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CallMerge
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.DeskItem
import com.example.ui.theme.AccentPdf
import com.example.ui.theme.AccentPhoto
import com.example.ui.theme.AccentWord
import com.example.ui.theme.LocalGlassPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfToolsSheet(
    availablePdfs: List<DeskItem>,
    onDismiss: () -> Unit,
    onCreateBlankPdf: (title: String, pages: Int) -> Unit,
    onMergePdfs: (title: String, selected: List<DeskItem>) -> Unit,
    onConvertImagesToPdf: () -> Unit
) {
    val glass = LocalGlassPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showMergePicker by remember { mutableStateOf(false) }
    var showBlankCreator by remember { mutableStateOf(false) }
    var blankTitle by remember { mutableStateOf("Blank Document") }
    var blankPages by remember { mutableIntStateOf(2) }
    var mergeTitle by remember { mutableStateOf("Merged PDF") }
    val selectedForMerge = remember { mutableStateListOf<DeskItem>() }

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
                text = "Offline PDF Tools",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            when {
                showBlankCreator -> {
                    OutlinedTextField(
                        value = blankTitle,
                        onValueChange = { blankTitle = it },
                        label = { Text("PDF title") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Pages: $blankPages", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { if (blankPages > 1) blankPages-- }) { Text("−1") }
                            TextButton(onClick = { if (blankPages < 20) blankPages++ }) { Text("+1") }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        TextButton(
                            onClick = { showBlankCreator = false },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Back") }
                        Button(
                            onClick = {
                                onCreateBlankPdf(blankTitle.ifBlank { "Blank PDF" }, blankPages)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Create PDF") }
                    }
                }

                showMergePicker -> {
                    Text(
                        text = "Select 2 or more PDFs to merge in order",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = mergeTitle,
                        onValueChange = { mergeTitle = it },
                        label = { Text("Output filename") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (availablePdfs.size < 2) {
                        Text(
                            text = "Import at least two PDFs onto your Desk first to merge them.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().height(200.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(availablePdfs, key = { it.id }) { pdf ->
                                val checked = pdf in selectedForMerge
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (checked) selectedForMerge.remove(pdf)
                                            else selectedForMerge.add(pdf)
                                        }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            if (it) selectedForMerge.add(pdf)
                                            else selectedForMerge.remove(pdf)
                                        }
                                    )
                                    Text(
                                        text = pdf.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        TextButton(
                            onClick = { showMergePicker = false },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Back") }
                        Button(
                            onClick = {
                                onMergePdfs(mergeTitle.ifBlank { "Merged PDF" }, selectedForMerge.toList())
                                onDismiss()
                            },
                            enabled = selectedForMerge.size >= 2,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Merge (${selectedForMerge.size})") }
                    }
                }

                else -> {
                    GlassCard(
                        tintColor = AccentPdf,
                        onClick = { onDismiss(); onConvertImagesToPdf() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = AccentPdf, modifier = Modifier.size(26.dp))
                            Column {
                                Text("Images to PDF", style = MaterialTheme.typography.titleMedium)
                                Text("Combine photos into a single clean PDF", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    GlassCard(
                        tintColor = AccentWord,
                        onClick = { showMergePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(Icons.Outlined.CallMerge, contentDescription = null, tint = AccentWord, modifier = Modifier.size(26.dp))
                            Column {
                                Text("Merge PDFs", style = MaterialTheme.typography.titleMedium)
                                Text("Join multiple local PDF files together", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    GlassCard(
                        tintColor = AccentPhoto,
                        onClick = { showBlankCreator = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(Icons.Outlined.AddBox, contentDescription = null, tint = AccentPhoto, modifier = Modifier.size(26.dp))
                            Column {
                                Text("Create Blank PDF", style = MaterialTheme.typography.titleMedium)
                                Text("Fresh canvas for sketching, notes & signing", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}
