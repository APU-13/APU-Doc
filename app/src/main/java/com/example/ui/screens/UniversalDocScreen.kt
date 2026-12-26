package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.engine.DocumentEngine
import com.example.data.local.LocalFileStore
import com.example.data.model.DeskItem
import com.example.data.model.OpenTabWithItem
import com.example.data.model.ParsedDocument
import com.example.data.model.SpreadsheetSheet
import com.example.ui.components.FileTypeBadge
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

@Composable
fun UniversalDocScreen(
    item: DeskItem,
    openTabs: List<OpenTabWithItem>,
    documentEngine: DocumentEngine,
    onBack: () -> Unit,
    onSwitchTab: (DeskItem) -> Unit,
    onCloseTab: (Long) -> Unit,
    onItemUpdated: (DeskItem) -> Unit,
    onExportPdf: (title: String, body: String) -> Unit,
    onOpenExternally: (String, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val glass = LocalGlassPalette.current

    var parsed by remember(item.id, item.filePath) { mutableStateOf<ParsedDocument?>(null) }
    var isEditing by remember(item.id) { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    // Editable states
    var textBuffer by remember(item.id) { mutableStateOf("") }
    var sheetIndex by remember(item.id) { mutableIntStateOf(0) }
    val editableSheets = remember(item.id) { mutableStateListOf<SpreadsheetSheet>() }
    var selectedCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var chapterIndex by remember(item.id) { mutableIntStateOf(0) }

    LaunchedEffect(item.id, item.filePath) {
        val path = item.filePath ?: return@LaunchedEffect
        val doc = documentEngine.parseDocument(path, item.itemType, item.mimeType)
        parsed = doc
        when (doc) {
            is ParsedDocument.TextDoc -> textBuffer = doc.content
            is ParsedDocument.SpreadsheetDoc -> {
                editableSheets.clear()
                editableSheets.addAll(doc.sheets)
            }
            else -> Unit
        }
    }

    BackHandler { onBack() }

    fun saveCurrentEdits() {
        val path = item.filePath ?: return
        val doc = parsed ?: return
        scope.launch {
            val ok = when (doc) {
                is ParsedDocument.TextDoc -> {
                    if (doc.isDocx) {
                        documentEngine.writeMinimalDocx(java.io.File(path), textBuffer)
                    } else {
                        documentEngine.saveTextFile(path, textBuffer)
                    }
                }
                is ParsedDocument.SpreadsheetDoc -> {
                    if (doc.isXlsx) {
                        documentEngine.writeMinimalXlsx(java.io.File(path), editableSheets.toList())
                    } else {
                        val rows = editableSheets.getOrNull(0)?.rows.orEmpty()
                        documentEngine.saveCsvFile(path, rows, doc.delimiter)
                    }
                }
                else -> false
            }
            if (ok) {
                val snippet = when (doc) {
                    is ParsedDocument.TextDoc -> textBuffer.lineSequence().firstOrNull { it.isNotBlank() }?.take(120).orEmpty()
                    is ParsedDocument.SpreadsheetDoc -> "${editableSheets.size} sheet(s) • ${editableSheets.firstOrNull()?.rows?.size ?: 0} rows"
                    else -> item.snippet
                }
                onItemUpdated(
                    item.copy(
                        snippet = snippet,
                        fileSizeBytes = java.io.File(path).length(),
                        updatedAt = System.currentTimeMillis()
                    )
                )
                onNotify("Saved changes to ${item.title}")
            } else {
                onNotify("Unable to save changes to this format")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
    ) {
        // Multi-Tab Switcher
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
                        onClick = { if (!active) onSwitchTab(entry.item) }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = entry.item.title,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(104.dp)
                            )
                            IconButton(onClick = { onCloseTab(entry.item.id) }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Close tab", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // Top Liquid Glass Bar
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
                IconButton(onClick = onBack) {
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
                        text = "${item.itemType.label}  •  ${LocalFileStore.formatFileSize(item.fileSizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (parsed is ParsedDocument.TextDoc || parsed is ParsedDocument.SlideDeckDoc || parsed is ParsedDocument.BookDoc) {
                    IconButton(onClick = { showSearch = !showSearch }) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search in document")
                    }
                }
                if (parsed is ParsedDocument.TextDoc) {
                    IconButton(
                        onClick = { isEditing = !isEditing },
                        modifier = Modifier.testTag("doc_toggle_edit")
                    ) {
                        Icon(
                            imageVector = if (isEditing) Icons.Outlined.Visibility else Icons.Outlined.Edit,
                            contentDescription = if (isEditing) "Preview mode" else "Edit mode",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (parsed is ParsedDocument.TextDoc || parsed is ParsedDocument.SpreadsheetDoc) {
                    IconButton(
                        onClick = { saveCurrentEdits() },
                        modifier = Modifier.testTag("doc_save_button")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = "Save document", tint = MaterialTheme.colorScheme.secondary)
                    }
                }
                IconButton(onClick = {
                    val exportBody = when (val d = parsed) {
                        is ParsedDocument.TextDoc -> textBuffer
                        is ParsedDocument.SpreadsheetDoc -> editableSheets.joinToString("\n\n") { s ->
                            "## ${s.name}\n" + s.rows.joinToString("\n") { it.joinToString(" | ") }
                        }
                        is ParsedDocument.SlideDeckDoc -> d.slides.joinToString("\n\n") { s ->
                            "## Slide ${s.index + 1}: ${s.title}\n" + s.bodyLines.joinToString("\n• ", prefix = if (s.bodyLines.isNotEmpty()) "• " else "")
                        }
                        is ParsedDocument.BookDoc -> d.chapters.getOrNull(chapterIndex)?.text.orEmpty()
                        else -> item.snippet
                    }
                    onExportPdf(item.title.substringBeforeLast('.'), exportBody)
                }) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Export to PDF")
                }
                item.filePath?.let { path ->
                    IconButton(onClick = { onOpenExternally(path, item.mimeType) }) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = stringResource(R.string.cd_share))
                    }
                }
            }
        }

        // In-Document Search Bar
        AnimatedVisibility(visible = showSearch) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Find in document…") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            )
        }

        // Main Content Area
        when (val doc = parsed) {
            null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is ParsedDocument.TextDoc -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (doc.formatNote.isNotBlank()) {
                        Text(
                            text = doc.formatNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                    GlassCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                        if (isEditing) {
                            BasicTextField(
                                value = textBuffer,
                                onValueChange = { textBuffer = it },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontFamily = if (!doc.isMarkdown && !doc.isDocx) MonoFontFamily
                                    else MaterialTheme.typography.bodyMedium.fontFamily
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp)
                                    .testTag("doc_editor_input")
                            )
                        } else {
                            val displayLines = remember(textBuffer, searchQuery, doc.isHtml) {
                                val base = if (doc.isHtml) documentEngine.stripHtml(textBuffer) else textBuffer
                                val all = base.split("\n")
                                if (searchQuery.isBlank()) all
                                else all.filter { it.contains(searchQuery, ignoreCase = true) }
                            }
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(displayLines) { line ->
                                    when {
                                        doc.isMarkdown && line.startsWith("# ") -> Text(
                                            text = line.removePrefix("# "),
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                        )
                                        doc.isMarkdown && line.startsWith("## ") -> Text(
                                            text = line.removePrefix("## "),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(top = 6.dp, bottom = 1.dp)
                                        )
                                        doc.isMarkdown && (line.startsWith("- ") || line.startsWith("* ")) -> Text(
                                            text = "• ${line.drop(2)}",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(start = 10.dp)
                                        )
                                        else -> Text(
                                            text = line,
                                            style = if (!doc.isMarkdown && !doc.isDocx) MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily)
                                            else MaterialTheme.typography.bodyLarge,
                                            color = if (searchQuery.isNotBlank() && line.contains(searchQuery, ignoreCase = true)) {
                                                MaterialTheme.colorScheme.primary
                                            } else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                    val words = remember(textBuffer) { textBuffer.trim().split(Regex("\\s+")).count { it.isNotBlank() } }
                    Text(
                        text = "$words words  •  ${textBuffer.length} chars  •  .${doc.extension}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }

            is ParsedDocument.SpreadsheetDoc -> {
                val curSheet = editableSheets.getOrNull(sheetIndex)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Sheet tabs + Add Row button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            itemsIndexed(editableSheets) { idx, sheet ->
                                FilterChip(
                                    selected = idx == sheetIndex,
                                    onClick = { sheetIndex = idx },
                                    label = { Text(sheet.name, maxLines = 1) },
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }
                        TextButton(onClick = {
                            if (curSheet != null) {
                                val cols = curSheet.rows.firstOrNull()?.size ?: 3
                                editableSheets[sheetIndex] = curSheet.copy(
                                    rows = curSheet.rows + listOf(List(cols) { "" })
                                )
                            }
                        }) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Row")
                        }
                    }

                    if (curSheet != null) {
                        GlassCard(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .horizontalScroll(rememberScrollState())
                                    .verticalScroll(rememberScrollState())
                                    .padding(10.dp)
                            ) {
                                Column {
                                    curSheet.rows.forEachIndexed { rIdx, row ->
                                        val isHeader = rIdx == 0
                                        Row {
                                            // Row number gutter
                                            Box(
                                                modifier = Modifier
                                                    .width(38.dp)
                                                    .height(40.dp)
                                                    .background(glass.pillFill)
                                                    .border(0.5.dp, glass.borderSubtle),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${rIdx + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            row.forEachIndexed { cIdx, cellValue ->
                                                Box(
                                                    modifier = Modifier
                                                        .width(126.dp)
                                                        .height(40.dp)
                                                        .background(
                                                            if (isHeader) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                                            else Color.Transparent
                                                        )
                                                        .border(0.5.dp, glass.borderSubtle)
                                                        .clickable { selectedCell = rIdx to cIdx }
                                                        .padding(horizontal = 8.dp),
                                                    contentAlignment = Alignment.CenterStart
                                                ) {
                                                    Text(
                                                        text = cellValue,
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal
                                                        ),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Text(
                            text = "Tap any cell to edit  •  ${curSheet.rows.size} rows × ${curSheet.rows.firstOrNull()?.size ?: 0} cols",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
            }

            is ParsedDocument.SlideDeckDoc -> {
                val filtered = remember(doc.slides, searchQuery) {
                    if (searchQuery.isBlank()) doc.slides
                    else doc.slides.filter { s ->
                        s.title.contains(searchQuery, true) ||
                            s.bodyLines.any { it.contains(searchQuery, true) } ||
                            s.speakerNotes.contains(searchQuery, true)
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.index }) { slide ->
                        GlassCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "SLIDE ${slide.index + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = slide.title,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                slide.bodyLines.forEach { line ->
                                    Text(
                                        text = "• $line",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (slide.speakerNotes.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(glass.pillFill)
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = "Notes: ${slide.speakerNotes}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            is ParsedDocument.BookDoc -> {
                val ch = doc.chapters.getOrNull(chapterIndex) ?: doc.chapters.first()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(doc.chapters) { idx, c ->
                            FilterChip(
                                selected = idx == chapterIndex,
                                onClick = { chapterIndex = idx },
                                label = { Text(c.title.take(18), maxLines = 1) },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                    GlassCard(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(ch.title, style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = ch.text,
                                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp)
                            )
                        }
                    }
                }
            }

            is ParsedDocument.BinaryMetaDoc -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    GlassCard(shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FileTypeBadge(type = item.itemType, size = 64.dp)
                            Text(doc.fileName, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = "${doc.mimeType}  •  ${LocalFileStore.formatFileSize(doc.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (doc.previewSnippet.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(glass.pillFill)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = doc.previewSnippet,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                        maxLines = 8,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            item.filePath?.let { path ->
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = { onOpenExternally(path, item.mimeType) },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Outlined.OpenInNew, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open with installed app")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Spreadsheet cell editor dialog
    selectedCell?.let { (rIdx, cIdx) ->
        val sheet = editableSheets.getOrNull(sheetIndex)
        val initial = sheet?.rows?.getOrNull(rIdx)?.getOrNull(cIdx).orEmpty()
        var cellVal by remember(rIdx, cIdx) { mutableStateOf(initial) }
        AlertDialog(
            onDismissRequest = { selectedCell = null },
            title = { Text("Edit Cell R${rIdx + 1}C${cIdx + 1}") },
            text = {
                OutlinedTextField(
                    value = cellVal,
                    onValueChange = { cellVal = it },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val cur = editableSheets.getOrNull(sheetIndex)
                    if (cur != null) {
                        val updatedRows = cur.rows.toMutableList()
                        val updatedRow = updatedRows[rIdx].toMutableList()
                        updatedRow[cIdx] = cellVal
                        updatedRows[rIdx] = updatedRow
                        editableSheets[sheetIndex] = cur.copy(rows = updatedRows)
                    }
                    selectedCell = null
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { selectedCell = null }) { Text("Cancel") }
            }
        )
    }
}
