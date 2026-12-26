package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AccentList
import com.example.ui.theme.AccentNote
import com.example.ui.theme.AccentPdf
import com.example.ui.theme.AccentPhoto
import com.example.ui.theme.AccentVoice
import com.example.ui.theme.AccentWord
import com.example.ui.theme.LocalGlassPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateActionSheet(
    onDismiss: () -> Unit,
    onImportFile: () -> Unit,
    onImportPhoto: () -> Unit,
    onNewNote: () -> Unit,
    onNewChecklist: () -> Unit,
    onNewVoiceMemo: () -> Unit,
    onOpenPdfTools: () -> Unit
) {
    val glass = LocalGlassPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                text = "Add to your Desk",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "PDF, Word, Excel, PowerPoint, CSV, Markdown, Code, EPUB, Photos & Voice — all offline.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ActionTile(
                    icon = Icons.Outlined.FolderOpen,
                    title = "Import File",
                    subtitle = "Any document",
                    accent = AccentWord,
                    tag = "action_import_file",
                    onClick = { onDismiss(); onImportFile() },
                    modifier = Modifier.weight(1f)
                )
                ActionTile(
                    icon = Icons.Outlined.PhotoLibrary,
                    title = "Photo Note",
                    subtitle = "Pick & edit",
                    accent = AccentPhoto,
                    tag = "action_import_photo",
                    onClick = { onDismiss(); onImportPhoto() },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ActionTile(
                    icon = Icons.Outlined.StickyNote2,
                    title = "New Note",
                    subtitle = "Rich text",
                    accent = AccentNote,
                    tag = "action_new_note",
                    onClick = { onDismiss(); onNewNote() },
                    modifier = Modifier.weight(1f)
                )
                ActionTile(
                    icon = Icons.Outlined.Checklist,
                    title = "Checklist",
                    subtitle = "Tasks & lists",
                    accent = AccentList,
                    tag = "action_new_checklist",
                    onClick = { onDismiss(); onNewChecklist() },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ActionTile(
                    icon = Icons.Outlined.Mic,
                    title = "Voice Memo",
                    subtitle = "Live waveform",
                    accent = AccentVoice,
                    tag = "action_new_voice",
                    onClick = { onDismiss(); onNewVoiceMemo() },
                    modifier = Modifier.weight(1f)
                )
                ActionTile(
                    icon = Icons.Outlined.AutoAwesomeMosaic,
                    title = "PDF Tools",
                    subtitle = "Merge & create",
                    accent = AccentPdf,
                    tag = "action_pdf_tools",
                    onClick = { onDismiss(); onOpenPdfTools() },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .height(92.dp)
            .testTag(tag),
        shape = RoundedCornerShape(20.dp),
        tintColor = accent,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.Start
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(24.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
