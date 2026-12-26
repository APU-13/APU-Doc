package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.CreateActionSheet
import com.example.ui.components.GlassBottomNavBar
import com.example.ui.components.GlassNavRail
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.PdfToolsSheet
import com.example.ui.components.SignatureStudioSheet
import com.example.ui.components.TopLevelTab
import com.example.ui.screens.ChecklistEditorScreen
import com.example.ui.screens.DeskScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.PdfReaderScreen
import com.example.ui.screens.PhotoEditorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TabsScreen
import com.example.ui.screens.UniversalDocScreen
import com.example.ui.screens.VoiceMemoScreen
import com.example.ui.theme.ApuDocDeskTheme
import com.example.ui.viewmodel.ActiveRoute
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            ApuDocDeskTheme(themeMode = themeMode) {
                ApuDocDeskApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri -> viewModel.importFileUri(uri) }
        }
    }
}

@Composable
private fun ApuDocDeskApp(viewModel: MainViewModel) {
    val activeRoute by viewModel.activeRoute.collectAsStateWithLifecycle()
    val deskItems by viewModel.deskItems.collectAsStateWithLifecycle()
    val allItems by viewModel.allItems.collectAsStateWithLifecycle()
    val pdfItems by viewModel.pdfItems.collectAsStateWithLifecycle()
    val openTabs by viewModel.openTabsWithItems.collectAsStateWithLifecycle()
    val savedSignatures by viewModel.savedSignatures.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val storageBytes by viewModel.storageBytes.collectAsStateWithLifecycle()
    val activeChecklistEntries by viewModel.activeChecklistEntries.collectAsStateWithLifecycle()
    val activeAnnotations by viewModel.activeAnnotations.collectAsStateWithLifecycle()

    var selectedTopTab by remember { mutableStateOf(TopLevelTab.DESK) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var showPdfToolsSheet by remember { mutableStateOf(false) }
    var showSettingsSignatureSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Zero-permission SAF Document Picker (accepts ALL file types!)
    val importFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importFileUri(uri)
    }

    // Zero-permission Android Photo Picker (single photo note)
    val importPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.importPhotoUri(uri)
    }

    // Zero-permission Android Photo Picker (multiple images -> PDF)
    val imagesToPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importImagesToPdf(uris)
    }

    LiquidGlassBackdrop {
        when (val route = activeRoute) {
            is ActiveRoute.Home -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isWideScreen = maxWidth >= 600.dp
                    if (isWideScreen) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            GlassNavRail(
                                selectedTab = selectedTopTab,
                                openTabCount = openTabs.size,
                                onSelectTab = { selectedTopTab = it },
                                onCreateClick = { showCreateSheet = true }
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                when (selectedTopTab) {
                                    TopLevelTab.DESK -> DeskScreen(
                                        items = deskItems,
                                        totalItemCount = allItems.size,
                                        searchQuery = searchQuery,
                                        selectedCategory = selectedCategory,
                                        sortOption = sortOption,
                                        onSearchChange = viewModel::setSearchQuery,
                                        onCategoryChange = viewModel::setCategory,
                                        onSortChange = viewModel::setSortOption,
                                        onItemClick = viewModel::openDeskItem,
                                        onTogglePin = viewModel::togglePin,
                                        onRenameItem = viewModel::renameItem,
                                        onDeleteItem = viewModel::deleteItem,
                                        onToggleChecklistEntry = viewModel::toggleChecklistEntry,
                                        onImportFile = { importFileLauncher.launch(arrayOf("*/*")) },
                                        onOpenCreateSheet = { showCreateSheet = true },
                                        onOpenPdfTools = { showPdfToolsSheet = true },
                                        bottomContentPadding = 28.dp
                                    )
                                    TopLevelTab.TABS -> TabsScreen(
                                        openTabs = openTabs,
                                        onOpenTab = viewModel::openDeskItem,
                                        onCloseTab = viewModel::closeTab,
                                        onClearAll = viewModel::clearAllTabs,
                                        onImportFile = { importFileLauncher.launch(arrayOf("*/*")) },
                                        bottomContentPadding = 28.dp
                                    )
                                    TopLevelTab.SETTINGS -> SettingsScreen(
                                        themeMode = themeMode,
                                        savedSignatures = savedSignatures,
                                        storageBytes = storageBytes,
                                        totalItems = allItems.size,
                                        onThemeModeChange = viewModel::setThemeMode,
                                        onAddSignatureClick = { showSettingsSignatureSheet = true },
                                        onDeleteSignature = viewModel::deleteSignature,
                                        bottomContentPadding = 28.dp
                                    )
                                }
                            }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            when (selectedTopTab) {
                                TopLevelTab.DESK -> DeskScreen(
                                    items = deskItems,
                                    totalItemCount = allItems.size,
                                    searchQuery = searchQuery,
                                    selectedCategory = selectedCategory,
                                    sortOption = sortOption,
                                    onSearchChange = viewModel::setSearchQuery,
                                    onCategoryChange = viewModel::setCategory,
                                    onSortChange = viewModel::setSortOption,
                                    onItemClick = viewModel::openDeskItem,
                                    onTogglePin = viewModel::togglePin,
                                    onRenameItem = viewModel::renameItem,
                                    onDeleteItem = viewModel::deleteItem,
                                    onToggleChecklistEntry = viewModel::toggleChecklistEntry,
                                    onImportFile = { importFileLauncher.launch(arrayOf("*/*")) },
                                    onOpenCreateSheet = { showCreateSheet = true },
                                    onOpenPdfTools = { showPdfToolsSheet = true }
                                )
                                TopLevelTab.TABS -> TabsScreen(
                                    openTabs = openTabs,
                                    onOpenTab = viewModel::openDeskItem,
                                    onCloseTab = viewModel::closeTab,
                                    onClearAll = viewModel::clearAllTabs,
                                    onImportFile = { importFileLauncher.launch(arrayOf("*/*")) }
                                )
                                TopLevelTab.SETTINGS -> SettingsScreen(
                                    themeMode = themeMode,
                                    savedSignatures = savedSignatures,
                                    storageBytes = storageBytes,
                                    totalItems = allItems.size,
                                    onThemeModeChange = viewModel::setThemeMode,
                                    onAddSignatureClick = { showSettingsSignatureSheet = true },
                                    onDeleteSignature = viewModel::deleteSignature
                                )
                            }
                            GlassBottomNavBar(
                                selectedTab = selectedTopTab,
                                openTabCount = openTabs.size,
                                onSelectTab = { selectedTopTab = it },
                                onCreateClick = { showCreateSheet = true },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }

            is ActiveRoute.PdfReader -> {
                val item = allItems.find { it.id == route.itemId }
                val tab = openTabs.find { it.item.id == route.itemId }?.tab
                if (item != null && tab != null) {
                    PdfReaderScreen(
                        item = item,
                        tab = tab,
                        openTabs = openTabs,
                        annotations = activeAnnotations,
                        savedSignatures = savedSignatures,
                        documentEngine = viewModel.documentEngine,
                        onBack = viewModel::navigateHome,
                        onSwitchTab = viewModel::openDeskItem,
                        onCloseTab = viewModel::closeTab,
                        onUpdateTabSession = viewModel::updateTabSession,
                        onAddAnnotation = viewModel::addAnnotation,
                        onDeleteAnnotation = viewModel::deleteAnnotation,
                        onCreateDrawnSignature = viewModel::createDrawnSignature,
                        onCreateTypedSignature = viewModel::createTypedSignature,
                        onDeleteSignature = viewModel::deleteSignature,
                        onOpenExternally = { path, mime ->
                            if (!viewModel.fileStore.openExternally(path, mime)) {
                                viewModel.notify("No external app found for this file")
                            }
                        },
                        onNotify = viewModel::notify
                    )
                } else {
                    LaunchedEffect(Unit) { viewModel.navigateHome() }
                }
            }

            is ActiveRoute.UniversalDoc -> {
                val item = allItems.find { it.id == route.itemId }
                if (item != null) {
                    UniversalDocScreen(
                        item = item,
                        openTabs = openTabs,
                        documentEngine = viewModel.documentEngine,
                        onBack = viewModel::navigateHome,
                        onSwitchTab = viewModel::openDeskItem,
                        onCloseTab = viewModel::closeTab,
                        onItemUpdated = { viewModel.saveItem(it, showToast = false) },
                        onExportPdf = viewModel::exportTextAsPdf,
                        onOpenExternally = { path, mime ->
                            if (!viewModel.fileStore.openExternally(path, mime)) {
                                viewModel.notify("No external app found for this file")
                            }
                        },
                        onNotify = viewModel::notify
                    )
                } else {
                    LaunchedEffect(Unit) { viewModel.navigateHome() }
                }
            }

            is ActiveRoute.NoteEditor -> {
                val item = allItems.find { it.id == route.itemId }
                if (item != null) {
                    NoteEditorScreen(
                        item = item,
                        onBack = { updated ->
                            viewModel.saveItem(updated)
                            viewModel.navigateHome()
                        },
                        onSave = { updated -> viewModel.saveItem(updated, showToast = true) },
                        onExportPdf = viewModel::exportTextAsPdf
                    )
                }
            }

            is ActiveRoute.ChecklistEditor -> {
                val item = allItems.find { it.id == route.itemId }
                if (item != null) {
                    ChecklistEditorScreen(
                        item = item,
                        entries = activeChecklistEntries,
                        onBack = { viewModel.navigateHome() },
                        onRename = viewModel::renameItem,
                        onAddEntry = viewModel::addChecklistEntry,
                        onToggleEntry = viewModel::toggleChecklistEntry,
                        onDeleteEntry = viewModel::deleteChecklistEntry,
                        onClearCompleted = viewModel::clearCompletedChecklistEntries,
                        onExportPdf = viewModel::exportTextAsPdf
                    )
                }
            }

            is ActiveRoute.VoiceMemo -> {
                val item = allItems.find { it.id == route.itemId }
                if (item != null) {
                    VoiceMemoScreen(
                        item = item,
                        fileStore = viewModel.fileStore,
                        onBack = { updated ->
                            viewModel.saveItem(updated)
                            viewModel.navigateHome()
                        },
                        onSave = { updated -> viewModel.saveItem(updated, showToast = true) },
                        onShare = { path, mime, title ->
                            viewModel.fileStore.shareFile(path, mime, title)
                        }
                    )
                }
            }

            is ActiveRoute.PhotoEditor -> {
                val item = allItems.find { it.id == route.itemId }
                if (item != null) {
                    PhotoEditorScreen(
                        item = item,
                        fileStore = viewModel.fileStore,
                        onBack = viewModel::navigateHome,
                        onSaved = { updated -> viewModel.saveItem(updated) },
                        onExportImageAsPdf = viewModel::exportSingleImageAsPdf,
                        onNotify = viewModel::notify
                    )
                }
            }
        }

        // Global Snackbar
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = if (activeRoute is ActiveRoute.Home) 88.dp else 16.dp)
        )
    }

    if (showCreateSheet) {
        CreateActionSheet(
            onDismiss = { showCreateSheet = false },
            onImportFile = { importFileLauncher.launch(arrayOf("*/*")) },
            onImportPhoto = {
                importPhotoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onNewNote = viewModel::createNewNote,
            onNewChecklist = viewModel::createNewChecklist,
            onNewVoiceMemo = viewModel::createNewVoiceMemo,
            onOpenPdfTools = { showPdfToolsSheet = true }
        )
    }

    if (showPdfToolsSheet) {
        PdfToolsSheet(
            availablePdfs = pdfItems,
            onDismiss = { showPdfToolsSheet = false },
            onCreateBlankPdf = viewModel::createBlankPdf,
            onMergePdfs = viewModel::mergePdfs,
            onConvertImagesToPdf = {
                imagesToPdfLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
    }

    if (showSettingsSignatureSheet) {
        SignatureStudioSheet(
            savedSignatures = savedSignatures,
            onDismiss = { showSettingsSignatureSheet = false },
            onSelectSignature = {},
            onCreateDrawn = { lbl, strokes, color ->
                viewModel.createDrawnSignature(lbl, strokes, color)
            },
            onCreateTyped = { lbl, text, color ->
                viewModel.createTypedSignature(lbl, text, color)
            },
            onDeleteSignature = viewModel::deleteSignature
        )
    }
}
