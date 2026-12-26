package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DeskItemType
import com.example.ui.theme.AccentBook
import com.example.ui.theme.AccentCode
import com.example.ui.theme.AccentList
import com.example.ui.theme.AccentMarkdown
import com.example.ui.theme.AccentNote
import com.example.ui.theme.AccentPdf
import com.example.ui.theme.AccentPhoto
import com.example.ui.theme.AccentSheet
import com.example.ui.theme.AccentSlides
import com.example.ui.theme.AccentVoice
import com.example.ui.theme.AccentWord
import com.example.ui.theme.LocalGlassPalette

enum class TopLevelTab(val labelRes: Int, val tag: String) {
    DESK(R.string.nav_desk, "nav_desk"),
    TABS(R.string.nav_tabs, "nav_tabs"),
    SETTINGS(R.string.nav_settings, "nav_settings")
}

@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalGlassPalette.current
    val bgRes = if (glass.isDark) R.drawable.img_glass_backdrop_dark else R.drawable.img_glass_backdrop_light
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = bgRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Subtle softening veil keeps text contrast ultra crisp in both modes
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (glass.isDark) Color(0x550C1018) else Color(0x50F8FAFC)
                )
        )
        content()
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    tintColor: Color? = null,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalGlassPalette.current
    val baseFill = if (elevated) glass.cardFillElevated else glass.cardFill
    val fill = if (tintColor != null) {
        if (glass.isDark) tintColor.copy(alpha = 0.16f).compositeOverSafe(baseFill)
        else tintColor.copy(alpha = 0.42f).compositeOverSafe(baseFill)
    } else baseFill

    val borderBrush = Brush.linearGradient(
        colors = listOf(glass.borderSpecular, glass.borderSubtle)
    )

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(bounded = true),
            onClick = onClick
        )
    } else Modifier

    Box(
        modifier = modifier
            .shadow(
                elevation = if (elevated) 10.dp else 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (glass.isDark) 0.4f else 0.10f),
                spotColor = Color.Black.copy(alpha = if (glass.isDark) 0.35f else 0.08f)
            )
            .clip(shape)
            .background(fill)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickModifier),
        content = content
    )
}

private fun Color.compositeOverSafe(bg: Color): Color {
    val a = alpha + bg.alpha * (1f - alpha)
    if (a == 0f) return Color.Transparent
    val r = (red * alpha + bg.red * bg.alpha * (1f - alpha)) / a
    val g = (green * alpha + bg.green * bg.alpha * (1f - alpha)) / a
    val b = (blue * alpha + bg.blue * bg.alpha * (1f - alpha)) / a
    return Color(r, g, b, a.coerceIn(0f, 1f))
}

@Composable
fun GlassBottomNavBar(
    selectedTab: TopLevelTab,
    openTabCount: Int,
    onSelectTab: (TopLevelTab) -> Unit,
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Floating pill nav bar
        Row(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .weight(1f)
                .shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(32.dp),
                    ambientColor = Color.Black.copy(alpha = if (glass.isDark) 0.5f else 0.14f)
                )
                .clip(RoundedCornerShape(32.dp))
                .background(glass.pillFill)
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(listOf(glass.borderSpecular, glass.borderSubtle)),
                    shape = RoundedCornerShape(32.dp)
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TopLevelTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val pillBg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f)
                    else Color.Transparent,
                    animationSpec = spring(stiffness = 500f),
                    label = "navPill"
                )
                val contentTint by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "navTint"
                )
                val icon = when (tab) {
                    TopLevelTab.DESK -> if (selected) Icons.Rounded.Workspaces else Icons.Outlined.Workspaces
                    TopLevelTab.TABS -> if (selected) Icons.Rounded.Tab else Icons.Outlined.Tab
                    TopLevelTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(pillBg)
                        .clickable { onSelectTab(tab) }
                        .testTag(tab.tag),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box {
                            Icon(
                                imageVector = icon,
                                contentDescription = stringResource(tab.labelRes),
                                tint = contentTint,
                                modifier = Modifier.size(20.dp)
                            )
                            if (tab == TopLevelTab.TABS && openTabCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(start = 10.dp)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (openTabCount > 9) "9+" else openTabCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                        if (selected) {
                            Text(
                                text = stringResource(tab.labelRes),
                                style = MaterialTheme.typography.labelMedium,
                                color = contentTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Floating glass + button
        Surface(
            onClick = onCreateClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = 12.dp,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
            modifier = Modifier
                .size(56.dp)
                .testTag("fab_create")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_create_button),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
fun GlassNavRail(
    selectedTab: TopLevelTab,
    openTabCount: Int,
    onSelectTab: (TopLevelTab) -> Unit,
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(88.dp)
            .background(glass.pillFill)
            .border(
                width = 1.dp,
                color = glass.borderSubtle,
                shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(vertical = 20.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            onClick = onCreateClick,
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = 6.dp,
            modifier = Modifier
                .size(52.dp)
                .testTag("rail_create")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_create_button),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        TopLevelTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            val icon = when (tab) {
                TopLevelTab.DESK -> if (selected) Icons.Rounded.Workspaces else Icons.Outlined.Workspaces
                TopLevelTab.TABS -> if (selected) Icons.Rounded.Tab else Icons.Outlined.Tab
                TopLevelTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer
                        else Color.Transparent
                    )
                    .clickable { onSelectTab(tab) }
                    .padding(vertical = 10.dp)
                    .testTag("${tab.tag}_rail"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box {
                    Icon(
                        imageVector = icon,
                        contentDescription = stringResource(tab.labelRes),
                        tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    if (tab == TopLevelTab.TABS && openTabCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = openTabCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(tab.labelRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

fun fileTypeAccent(type: DeskItemType): Color = when (type) {
    DeskItemType.PDF -> AccentPdf
    DeskItemType.DOCX -> AccentWord
    DeskItemType.SPREADSHEET -> AccentSheet
    DeskItemType.SLIDES -> AccentSlides
    DeskItemType.CSV -> AccentSheet
    DeskItemType.MARKDOWN -> AccentMarkdown
    DeskItemType.TEXT -> AccentWord
    DeskItemType.CODE -> AccentCode
    DeskItemType.EBOOK -> AccentBook
    DeskItemType.NOTE -> AccentNote
    DeskItemType.CHECKLIST -> AccentList
    DeskItemType.PHOTO -> AccentPhoto
    DeskItemType.VOICE_MEMO -> AccentVoice
    DeskItemType.OTHER -> Color(0xFF64748B)
}

fun fileTypeIcon(type: DeskItemType): ImageVector = when (type) {
    DeskItemType.PDF -> Icons.Outlined.PictureAsPdf
    DeskItemType.DOCX -> Icons.Outlined.Description
    DeskItemType.SPREADSHEET, DeskItemType.CSV -> Icons.Outlined.TableChart
    DeskItemType.SLIDES -> Icons.Outlined.Slideshow
    DeskItemType.MARKDOWN, DeskItemType.TEXT -> Icons.Outlined.Description
    DeskItemType.CODE -> Icons.Outlined.Code
    DeskItemType.EBOOK -> Icons.Outlined.MenuBook
    DeskItemType.NOTE -> Icons.Outlined.StickyNote2
    DeskItemType.CHECKLIST -> Icons.Outlined.Checklist
    DeskItemType.PHOTO -> Icons.Outlined.Image
    DeskItemType.VOICE_MEMO -> Icons.Outlined.AudioFile
    DeskItemType.OTHER -> Icons.Outlined.InsertDriveFile
}

@Composable
fun FileTypeBadge(
    type: DeskItemType,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val accent = fileTypeAccent(type)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = fileTypeIcon(type),
            contentDescription = type.label,
            tint = accent,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

@Composable
fun OfflinePrivacyPill(modifier: Modifier = Modifier) {
    val secondary = MaterialTheme.colorScheme.secondary
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(secondary.copy(alpha = 0.12f))
            .border(1.dp, secondary.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = secondary,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = stringResource(R.string.offline_badge),
            style = MaterialTheme.typography.labelSmall,
            color = secondary,
            maxLines = 1
        )
    }
}

@Composable
fun EmptyDeskView(
    onImportClick: () -> Unit,
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlassCard(
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .widthIn(max = 280.dp)
                .fillMaxWidth()
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_desk),
                contentDescription = stringResource(R.string.cd_empty_desk_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            )
        }
        Text(
            text = stringResource(R.string.empty_desk_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = stringResource(R.string.empty_desk_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(max = 320.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onImportClick,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_import_button")
            ) {
                Text(stringResource(R.string.action_import_file))
            }
            Button(
                onClick = onCreateClick,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_create_button")
            ) {
                Text(stringResource(R.string.action_create))
            }
        }
    }
}
