package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LocalFileStore
import com.example.data.model.ChecklistEntry
import com.example.data.model.DeskItem
import com.example.data.model.DeskItemType
import com.example.data.model.DeskItemWithMeta
import com.example.data.model.FilterCategory
import com.example.data.model.SortOption
import com.example.ui.components.EmptyDeskView
import com.example.ui.components.FileTypeBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.OfflinePrivacyPill
import com.example.ui.components.fileTypeAccent
import com.example.ui.theme.AccentVoice
import com.example.ui.theme.LocalGlassPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DeskScreen(
    items: List<DeskItemWithMeta>,
    totalItemCount: Int,
    searchQuery: String,
    selectedCategory: FilterCategory,
    sortOption: SortOption,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (FilterCategory) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onItemClick: (DeskItem) -> Unit,
    onTogglePin: (DeskItem) -> Unit,
    onRenameItem: (Long, String) -> Unit,
    onDeleteItem: (DeskItem) -> Unit,
    onToggleChecklistEntry: (ChecklistEntry) -> Unit,
    onImportFile: () -> Unit,
    onOpenCreateSheet: () -> Unit,
    onOpenPdfTools: () -> Unit,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 104.dp,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DeskItem?>(null) }
    var deleteTarget by remember { mutableStateOf<DeskItem?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Editorial Liquid Glass Header
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.app_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OfflinePrivacyPill()
                    IconButton(
                        onClick = onOpenPdfTools,
                        modifier = Modifier.testTag("header_pdf_tools")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesomeMosaic,
                            contentDescription = "Offline PDF tools",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Translucent Search Pill + Sort
        item(key = "search_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassCard(
                    shape = RoundedCornerShape(26.dp),
                    elevated = true,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_desk_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("desk_search_input")
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                Box {
                    GlassCard(
                        shape = CircleShape,
                        elevated = true,
                        onClick = { sortMenuExpanded = true },
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("desk_sort_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Sort,
                            contentDescription = "Sort items",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.align(Alignment.Center).size(22.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        SortOption.entries.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text("Sort: ${opt.label}") },
                                onClick = {
                                    onSortChange(opt)
                                    sortMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Filter Chips
        item(key = "filter_chips") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(FilterCategory.entries) { cat ->
                    val selected = cat == selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = { onCategoryChange(cat) },
                        label = {
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = glass.cardFill,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = glass.borderSubtle,
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("filter_${cat.name.lowercase()}")
                    )
                }
            }
        }

        // Empty State vs Desk Items
        if (items.isEmpty()) {
            item(key = "empty_state") {
                if (totalItemCount == 0) {
                    EmptyDeskView(
                        onImportClick = onImportFile,
                        onCreateClick = onOpenCreateSheet
                    )
                } else {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("No matching items", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Try a different search term or clear your active filter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = {
                                onSearchChange("")
                                onCategoryChange(FilterCategory.ALL)
                            }) {
                                Text("Clear filters")
                            }
                        }
                    }
                }
            }
        } else {
            val pinned = items.filter { it.item.pinned }
            val others = items.filterNot { it.item.pinned }

            if (pinned.isNotEmpty()) {
                item(key = "pinned_label") {
                    Text(
                        text = "PINNED",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                    )
                }
                items(pinned, key = { "pin_${it.item.id}" }) { meta ->
                    DeskItemCard(
                        meta = meta,
                        onClick = { onItemClick(meta.item) },
                        onTogglePin = { onTogglePin(meta.item) },
                        onRename = { renameTarget = meta.item },
                        onDelete = { deleteTarget = meta.item },
                        onToggleChecklistEntry = onToggleChecklistEntry
                    )
                }
                if (others.isNotEmpty()) {
                    item(key = "all_label") {
                        Text(
                            text = "ON YOUR DESK",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 6.dp, top = 6.dp)
                        )
                    }
                }
            }

            items(others, key = { "item_${it.item.id}" }) { meta ->
                DeskItemCard(
                    meta = meta,
                    onClick = { onItemClick(meta.item) },
                    onTogglePin = { onTogglePin(meta.item) },
                    onRename = { renameTarget = meta.item },
                    onDelete = { deleteTarget = meta.item },
                    onToggleChecklistEntry = onToggleChecklistEntry
                )
            }
        }
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (text.isNotBlank()) onRenameItem(target.id, text.trim())
                        renameTarget = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete item?") },
            text = { Text("\"${target.title}\" will be permanently removed from your device.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteItem(target)
                    deleteTarget = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DeskItemCard(
    meta: DeskItemWithMeta,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onToggleChecklistEntry: (ChecklistEntry) -> Unit
) {
    val item = meta.item
    val type = item.itemType
    val tint = if (item.colorTintHex != 0L) Color(item.colorTintHex.toInt()) else null
    var menuExpanded by remember { mutableStateOf(false) }

    GlassCard(
        tintColor = tint,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("desk_card_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (type == DeskItemType.PHOTO && !item.filePath.isNullOrBlank()) {
                    val thumb = remember(item.filePath, item.updatedAt) {
                        runCatching {
                            val opts = BitmapFactory.Options().apply { inSampleSize = 6 }
                            BitmapFactory.decodeFile(item.filePath, opts)
                        }.getOrNull()
                    }
                    if (thumb != null) {
                        Image(
                            bitmap = thumb.asImageBitmap(),
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        FileTypeBadge(type = type, size = 46.dp)
                    }
                } else {
                    FileTypeBadge(type = type, size = 46.dp)
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.pinned) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Pinned",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = type.label.uppercase(Locale.US),
                            style = MaterialTheme.typography.labelSmall,
                            color = fileTypeAccent(type)
                        )
                        Text(
                            text = formatRelativeTime(item.updatedAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (meta.isOpenInTab) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "OPEN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "More options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = if (item.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = null
                                )
                            },
                            text = { Text(if (item.pinned) "Unpin" else "Pin to top") },
                            onClick = { menuExpanded = false; onTogglePin() }
                        )
                        DropdownMenuItem(
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            text = { Text("Rename") },
                            onClick = { menuExpanded = false; onRename() }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }

            // Inline Checklist Preview directly checkable from Desk!
            if (type == DeskItemType.CHECKLIST && meta.checklistEntries.isNotEmpty()) {
                val done = meta.checklistEntries.count { it.isChecked }
                val total = meta.checklistEntries.size
                LinearProgressIndicator(
                    progress = { done.toFloat() / total.coerceAtLeast(1) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    meta.checklistEntries.take(3).forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onToggleChecklistEntry(entry) }
                                .padding(vertical = 4.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (entry.isChecked) Icons.Outlined.CheckCircle
                                else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = if (entry.isChecked) "Checked" else "Unchecked",
                                tint = if (entry.isChecked) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = entry.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (entry.isChecked) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurface,
                                textDecoration = if (entry.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (total > 3) {
                        Text(
                            text = "+${total - 3} more item${if (total - 3 == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 28.dp)
                        )
                    }
                }
            } else if (type == DeskItemType.VOICE_MEMO && item.waveformCsv.isNotBlank()) {
                val bars = remember(item.waveformCsv) {
                    item.waveformCsv.split(",").mapNotNull { it.toFloatOrNull() }.take(38)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MiniWaveformBars(bars = bars, color = AccentVoice, modifier = Modifier.weight(1f).height(26.dp))
                    Text(
                        text = formatDuration(item.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = AccentVoice
                    )
                }
            } else if (item.snippet.isNotBlank()) {
                Text(
                    text = item.snippet,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (item.fileSizeBytes > 0L) {
                Text(
                    text = LocalFileStore.formatFileSize(item.fileSizeBytes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun MiniWaveformBars(bars: List<Float>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (bars.isEmpty()) return@Canvas
        val count = bars.size
        val step = size.width / count
        val barW = (step * 0.58f).coerceAtLeast(3f)
        bars.forEachIndexed { idx, amp ->
            val h = (amp.coerceIn(0.12f, 1f) * size.height)
            val x = idx * step + (step - barW) / 2f
            val y = (size.height - h) / 2f
            drawRoundRect(
                color = color.copy(alpha = 0.72f),
                topLeft = Offset(x, y),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", min, sec)
}

private fun formatRelativeTime(timestamp: Long): String {
    val diff = System.currentTimeMillis() - timestamp
    return when {
        diff < 60_000L -> "Just now"
        diff < 3_600_000L -> "${diff / 60_000L}m ago"
        diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
        else -> SimpleDateFormat("MMM d", Locale.US).format(Date(timestamp))
    }
}
