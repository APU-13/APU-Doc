package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DeskItem
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.NoteTintOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NoteEditorScreen(
    item: DeskItem,
    onBack: (DeskItem) -> Unit,
    onSave: (DeskItem) -> Unit,
    onExportPdf: (title: String, body: String) -> Unit
) {
    val glass = LocalGlassPalette.current
    var title by remember(item.id) { mutableStateOf(item.title) }
    var body by remember(item.id) { mutableStateOf(item.bodyContent) }
    var colorTint by remember(item.id) { mutableLongStateOf(item.colorTintHex) }
    var pinned by remember(item.id) { mutableStateOf(item.pinned) }

    fun currentItem() = item.copy(
        title = title.ifBlank { "Untitled Note" },
        bodyContent = body,
        snippet = body.lineSequence().firstOrNull { it.isNotBlank() }?.take(120).orEmpty(),
        colorTintHex = colorTint,
        pinned = pinned
    )

    BackHandler { onBack(currentItem()) }

    val words = remember(body) { body.trim().split(Regex("\\s+")).count { it.isNotBlank() } }
    val tint = if (colorTint != 0L) Color(colorTint.toInt()) else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Glass Toolbar
        GlassCard(shape = RoundedCornerShape(24.dp), elevated = true, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onBack(currentItem()) }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Text(
                    text = "$words word${if (words == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { pinned = !pinned }) {
                    Icon(
                        imageVector = if (pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = stringResource(R.string.cd_pin),
                        tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { onExportPdf(title.ifBlank { "Note" }, body) }) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Export as PDF")
                }
                IconButton(
                    onClick = { onSave(currentItem()) },
                    modifier = Modifier.testTag("note_save_button")
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = "Save note", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Main Writing Surface
        GlassCard(
            tintColor = tint,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box {
                    if (title.isEmpty()) {
                        Text(
                            text = "Note title",
                            style = MaterialTheme.typography.headlineSmall,
                            color = glass.mutedText
                        )
                    }
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.headlineSmall.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("note_title_input")
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(glass.borderSubtle)
                )
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    if (body.isEmpty()) {
                        Text(
                            text = "Start writing… supports quick headings, bullets, and bold markers.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = glass.mutedText
                        )
                    }
                    BasicTextField(
                        value = body,
                        onValueChange = { body = it },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("note_body_input")
                    )
                }
            }
        }

        // Bottom Formatting & Tint Bar
        GlassCard(shape = RoundedCornerShape(24.dp), elevated = true, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { body = if (body.isBlank()) "# " else "$body\n## " }) {
                        Icon(Icons.Outlined.Title, contentDescription = "Add heading")
                    }
                    IconButton(onClick = { body += "**bold**" }) {
                        Icon(Icons.Outlined.FormatBold, contentDescription = "Bold marker")
                    }
                    IconButton(onClick = { body = if (body.isBlank()) "• " else "$body\n• " }) {
                        Icon(Icons.Outlined.FormatListBulleted, contentDescription = "Add bullet")
                    }
                    IconButton(onClick = {
                        val stamp = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date())
                        body = if (body.isBlank()) stamp else "$body\n$stamp"
                    }) {
                        Icon(Icons.Outlined.Schedule, contentDescription = "Insert timestamp")
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NoteTintOptions.forEach { (hex, name) ->
                        val chosen = hex == colorTint
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clickable { colorTint = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (chosen) 22.dp else 17.dp)
                                    .clip(CircleShape)
                                    .background(if (hex == 0L) glass.cardFill else Color(hex.toInt()))
                                    .border(
                                        width = if (chosen) 2.dp else 1.dp,
                                        color = if (chosen) MaterialTheme.colorScheme.primary else glass.borderSubtle,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
    }
}
