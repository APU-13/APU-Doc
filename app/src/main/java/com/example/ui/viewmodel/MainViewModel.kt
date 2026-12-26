package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.engine.DocumentEngine
import com.example.data.engine.ImageEngine
import com.example.data.local.AppDatabase
import com.example.data.local.LocalFileStore
import com.example.data.local.PreferencesStore
import com.example.data.model.AppThemeMode
import com.example.data.model.ChecklistEntry
import com.example.data.model.DeskItem
import com.example.data.model.DeskItemType
import com.example.data.model.DeskItemWithMeta
import com.example.data.model.FilterCategory
import com.example.data.model.NormalizedPoint
import com.example.data.model.OpenTab
import com.example.data.model.OpenTabWithItem
import com.example.data.model.PdfAnnotation
import com.example.data.model.SavedSignature
import com.example.data.model.SortOption
import com.example.data.repository.DeskRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class ActiveRoute {
    data object Home : ActiveRoute()
    data class PdfReader(val itemId: Long) : ActiveRoute()
    data class UniversalDoc(val itemId: Long) : ActiveRoute()
    data class NoteEditor(val itemId: Long) : ActiveRoute()
    data class ChecklistEditor(val itemId: Long) : ActiveRoute()
    data class VoiceMemo(val itemId: Long) : ActiveRoute()
    data class PhotoEditor(val itemId: Long) : ActiveRoute()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    val fileStore = LocalFileStore(application)
    val documentEngine = DocumentEngine(application)
    private val prefs = PreferencesStore(application)
    private val repo = DeskRepository(db.deskDao(), fileStore, documentEngine)

    val themeMode: StateFlow<AppThemeMode> = prefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppThemeMode.SYSTEM)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow(FilterCategory.ALL)
    val selectedCategory: StateFlow<FilterCategory> = _selectedCategory.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.RECENT)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _activeRoute = MutableStateFlow<ActiveRoute>(ActiveRoute.Home)
    val activeRoute: StateFlow<ActiveRoute> = _activeRoute.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _storageBytes = MutableStateFlow(0L)
    val storageBytes: StateFlow<Long> = _storageBytes.asStateFlow()

    val allItems: StateFlow<List<DeskItem>> = repo.allItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pdfItems: StateFlow<List<DeskItem>> = repo.pdfItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedSignatures: StateFlow<List<SavedSignature>> = repo.signatures
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val openTabsWithItems: StateFlow<List<OpenTabWithItem>> = combine(
        repo.openTabs,
        repo.allItems
    ) { tabs, items ->
        val map = items.associateBy { it.id }
        tabs.mapNotNull { tab -> map[tab.itemId]?.let { OpenTabWithItem(tab, it) } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val deskItems: StateFlow<List<DeskItemWithMeta>> = combine(
        repo.allItems,
        repo.allChecklistEntries,
        repo.openTabs,
        _searchQuery,
        combine(_selectedCategory, _sortOption) { c, s -> c to s }
    ) { items, entries, tabs, query, (category, sort) ->
        val entriesByItem = entries.groupBy { it.itemId }
        val openSet = tabs.map { it.itemId }.toSet()

        val filtered = items.filter { item ->
            val matchesCat = when (category) {
                FilterCategory.ALL -> true
                FilterCategory.PDF -> item.itemType == DeskItemType.PDF
                FilterCategory.DOCS -> item.itemType in setOf(
                    DeskItemType.DOCX, DeskItemType.SLIDES, DeskItemType.TEXT,
                    DeskItemType.MARKDOWN, DeskItemType.CODE, DeskItemType.EBOOK, DeskItemType.OTHER
                )
                FilterCategory.SHEETS -> item.itemType in setOf(DeskItemType.SPREADSHEET, DeskItemType.CSV)
                FilterCategory.NOTES -> item.itemType == DeskItemType.NOTE
                FilterCategory.LISTS -> item.itemType == DeskItemType.CHECKLIST
                FilterCategory.PHOTOS -> item.itemType == DeskItemType.PHOTO
                FilterCategory.VOICE -> item.itemType == DeskItemType.VOICE_MEMO
            }
            val matchesQuery = query.isBlank() ||
                item.title.contains(query, ignoreCase = true) ||
                item.snippet.contains(query, ignoreCase = true) ||
                item.bodyContent.contains(query, ignoreCase = true) ||
                entriesByItem[item.id].orEmpty().any { it.text.contains(query, ignoreCase = true) }
            matchesCat && matchesQuery
        }

        val sorted = when (sort) {
            SortOption.RECENT -> filtered.sortedWith(compareByDescending<DeskItem> { it.pinned }.thenByDescending { it.updatedAt })
            SortOption.TITLE -> filtered.sortedWith(compareByDescending<DeskItem> { it.pinned }.thenBy { it.title.lowercase() })
            SortOption.TYPE -> filtered.sortedWith(compareByDescending<DeskItem> { it.pinned }.thenBy { it.type }.thenByDescending { it.updatedAt })
        }

        sorted.map { item ->
            DeskItemWithMeta(
                item = item,
                checklistEntries = entriesByItem[item.id].orEmpty(),
                isOpenInTab = item.id in openSet
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeChecklistEntries: StateFlow<List<ChecklistEntry>> = _activeRoute.flatMapLatest { route ->
        if (route is ActiveRoute.ChecklistEditor) repo.observeChecklistEntries(route.itemId)
        else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeAnnotations: StateFlow<List<PdfAnnotation>> = _activeRoute.flatMapLatest { route ->
        if (route is ActiveRoute.PdfReader) repo.observeAnnotations(route.itemId)
        else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshStorageUsage()
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            _storageBytes.value = fileStore.totalStorageBytes()
        }
    }

    fun notify(message: String) {
        _messages.tryEmit(message)
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setCategory(c: FilterCategory) { _selectedCategory.value = c }
    fun setSortOption(s: SortOption) { _sortOption.value = s }

    fun navigateHome() {
        _activeRoute.value = ActiveRoute.Home
        refreshStorageUsage()
    }

    fun openDeskItem(item: DeskItem) {
        viewModelScope.launch {
            when (item.itemType) {
                DeskItemType.PDF -> {
                    repo.openOrFocusTab(item.id)
                    _activeRoute.value = ActiveRoute.PdfReader(item.id)
                }
                DeskItemType.NOTE -> _activeRoute.value = ActiveRoute.NoteEditor(item.id)
                DeskItemType.CHECKLIST -> _activeRoute.value = ActiveRoute.ChecklistEditor(item.id)
                DeskItemType.VOICE_MEMO -> _activeRoute.value = ActiveRoute.VoiceMemo(item.id)
                DeskItemType.PHOTO -> _activeRoute.value = ActiveRoute.PhotoEditor(item.id)
                else -> {
                    repo.openOrFocusTab(item.id)
                    _activeRoute.value = ActiveRoute.UniversalDoc(item.id)
                }
            }
        }
    }

    fun importFileUri(uri: Uri) {
        viewModelScope.launch {
            runCatching { repo.importDocument(uri) }
                .onSuccess { item ->
                    refreshStorageUsage()
                    openDeskItem(item)
                }
                .onFailure { notify("Could not import selected file") }
        }
    }

    fun importPhotoUri(uri: Uri) {
        viewModelScope.launch {
            runCatching { repo.importPhoto(uri) }
                .onSuccess { item ->
                    refreshStorageUsage()
                    _activeRoute.value = ActiveRoute.PhotoEditor(item.id)
                }
                .onFailure { notify("Could not import photo") }
        }
    }

    fun importImagesToPdf(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                val paths = uris.map { uri -> fileStore.importFromUri(uri, fileStore.photosDir).privatePath }
                val outFile = fileStore.createNewFile(fileStore.docsDir, "images_pdf", "pdf")
                val ok = documentEngine.createPdfFromImages(paths, outFile)
                paths.forEach { fileStore.deleteFileQuietly(it) }
                if (!ok) error("Conversion failed")
                val pages = documentEngine.getPdfPageCount(outFile.absolutePath)
                val item = DeskItem(
                    type = DeskItemType.PDF.name,
                    title = "Scanned_Photos_${System.currentTimeMillis() % 10000}.pdf",
                    filePath = outFile.absolutePath,
                    mimeType = "application/pdf",
                    snippet = "$pages page${if (pages == 1) "" else "s"} from photos",
                    pageCount = pages,
                    fileSizeBytes = outFile.length()
                )
                val id = repo.insertItem(item)
                item.copy(id = id)
            }.onSuccess { pdf ->
                refreshStorageUsage()
                notify("Created PDF from ${uris.size} photo${if (uris.size == 1) "" else "s"}")
                openDeskItem(pdf)
            }.onFailure {
                notify("Could not convert photos to PDF")
            }
        }
    }

    fun createBlankPdf(title: String, pages: Int) {
        viewModelScope.launch {
            val outFile = fileStore.createNewFile(fileStore.docsDir, "blank", "pdf")
            val ok = documentEngine.createBlankPdf(outFile, pages)
            if (ok) {
                val item = DeskItem(
                    type = DeskItemType.PDF.name,
                    title = if (title.endsWith(".pdf", true)) title else "$title.pdf",
                    filePath = outFile.absolutePath,
                    mimeType = "application/pdf",
                    snippet = "$pages blank page${if (pages == 1) "" else "s"}",
                    pageCount = pages,
                    fileSizeBytes = outFile.length()
                )
                val id = repo.insertItem(item)
                refreshStorageUsage()
                openDeskItem(item.copy(id = id))
            } else {
                notify("Failed to create blank PDF")
            }
        }
    }

    fun mergePdfs(title: String, selected: List<DeskItem>) {
        viewModelScope.launch {
            val paths = selected.mapNotNull { it.filePath }
            if (paths.size < 2) return@launch
            val outFile = fileStore.createNewFile(fileStore.docsDir, "merged", "pdf")
            val ok = documentEngine.mergePdfs(paths, outFile)
            if (ok) {
                val pages = documentEngine.getPdfPageCount(outFile.absolutePath)
                val item = DeskItem(
                    type = DeskItemType.PDF.name,
                    title = if (title.endsWith(".pdf", true)) title else "$title.pdf",
                    filePath = outFile.absolutePath,
                    mimeType = "application/pdf",
                    snippet = "$pages pages (merged)",
                    pageCount = pages,
                    fileSizeBytes = outFile.length()
                )
                val id = repo.insertItem(item)
                refreshStorageUsage()
                notify("Merged ${selected.size} PDFs")
                openDeskItem(item.copy(id = id))
            } else {
                notify("Could not merge PDFs")
            }
        }
    }

    fun exportTextAsPdf(title: String, body: String) {
        viewModelScope.launch {
            val outFile = fileStore.createNewFile(fileStore.docsDir, "export", "pdf")
            val ok = documentEngine.createTextPdf(title, body, outFile)
            if (ok) {
                val pages = documentEngine.getPdfPageCount(outFile.absolutePath)
                val item = DeskItem(
                    type = DeskItemType.PDF.name,
                    title = "${title.take(40).ifBlank { "Export" }}.pdf",
                    filePath = outFile.absolutePath,
                    mimeType = "application/pdf",
                    snippet = "$pages page${if (pages == 1) "" else "s"} exported",
                    pageCount = pages,
                    fileSizeBytes = outFile.length()
                )
                val id = repo.insertItem(item)
                refreshStorageUsage()
                notify("Saved PDF to your Desk")
                openDeskItem(item.copy(id = id))
            } else {
                notify("Could not export PDF")
            }
        }
    }

    fun exportSingleImageAsPdf(imagePath: String, title: String) {
        viewModelScope.launch {
            val outFile = fileStore.createNewFile(fileStore.docsDir, "photo_pdf", "pdf")
            val ok = documentEngine.createPdfFromImages(listOf(imagePath), outFile)
            if (ok) {
                val item = DeskItem(
                    type = DeskItemType.PDF.name,
                    title = "${title.take(40).ifBlank { "Photo" }}.pdf",
                    filePath = outFile.absolutePath,
                    mimeType = "application/pdf",
                    snippet = "1 page from photo",
                    pageCount = 1,
                    fileSizeBytes = outFile.length()
                )
                val id = repo.insertItem(item)
                refreshStorageUsage()
                notify("Exported photo to PDF")
                openDeskItem(item.copy(id = id))
            } else {
                notify("Failed to convert photo to PDF")
            }
        }
    }

    fun createNewNote() {
        viewModelScope.launch {
            val item = repo.createNote()
            _activeRoute.value = ActiveRoute.NoteEditor(item.id)
        }
    }

    fun createNewChecklist() {
        viewModelScope.launch {
            val item = repo.createChecklist()
            _activeRoute.value = ActiveRoute.ChecklistEditor(item.id)
        }
    }

    fun createNewVoiceMemo() {
        viewModelScope.launch {
            val item = repo.createVoiceMemoPlaceholder()
            _activeRoute.value = ActiveRoute.VoiceMemo(item.id)
        }
    }

    fun saveItem(item: DeskItem, showToast: Boolean = false) {
        viewModelScope.launch {
            repo.saveItem(item)
            refreshStorageUsage()
            if (showToast) notify("Saved")
        }
    }

    fun deleteItem(item: DeskItem) {
        viewModelScope.launch {
            repo.deleteItem(item)
            refreshStorageUsage()
            notify("Deleted \"${item.title}\"")
        }
    }

    fun togglePin(item: DeskItem) {
        viewModelScope.launch { repo.togglePin(item) }
    }

    fun renameItem(id: Long, newTitle: String) {
        viewModelScope.launch { repo.renameItem(id, newTitle) }
    }

    // Checklists
    fun addChecklistEntry(itemId: Long, text: String, sortOrder: Int) {
        viewModelScope.launch { repo.addChecklistEntry(itemId, text, sortOrder) }
    }

    fun toggleChecklistEntry(entry: ChecklistEntry) {
        viewModelScope.launch { repo.toggleChecklistEntry(entry) }
    }

    fun deleteChecklistEntry(entry: ChecklistEntry) {
        viewModelScope.launch { repo.deleteChecklistEntry(entry) }
    }

    fun clearCompletedChecklistEntries(itemId: Long) {
        viewModelScope.launch { repo.clearCompletedChecklistEntries(itemId) }
    }

    // Tabs
    fun closeTab(itemId: Long) {
        viewModelScope.launch {
            repo.closeTab(itemId)
            val route = _activeRoute.value
            if ((route is ActiveRoute.PdfReader && route.itemId == itemId) ||
                (route is ActiveRoute.UniversalDoc && route.itemId == itemId)
            ) {
                _activeRoute.value = ActiveRoute.Home
            }
        }
    }

    fun clearAllTabs() {
        viewModelScope.launch { repo.clearAllTabs() }
    }

    fun updateTabSession(tab: OpenTab) {
        viewModelScope.launch { repo.updateTab(tab) }
    }

    // PDF annotations
    fun addAnnotation(annotation: PdfAnnotation, onInserted: (Long) -> Unit) {
        viewModelScope.launch {
            val id = repo.addAnnotation(annotation)
            onInserted(id)
        }
    }

    fun deleteAnnotation(id: Long) {
        viewModelScope.launch { repo.deleteAnnotation(id) }
    }

    // Signatures
    fun createDrawnSignature(
        label: String,
        strokes: List<List<NormalizedPoint>>,
        colorArgb: Long,
        onCreated: (SavedSignature) -> Unit = {}
    ) {
        viewModelScope.launch {
            val file = fileStore.createNewFile(fileStore.signaturesDir, "sig", "png")
            val ok = ImageEngine.saveSignaturePng(file, strokes, colorArgb)
            if (ok) {
                val sig = SavedSignature(
                    label = label,
                    isTyped = false,
                    imagePath = file.absolutePath,
                    inkColorArgb = colorArgb
                )
                val id = repo.saveSignature(sig)
                onCreated(sig.copy(id = id))
                notify("Signature saved locally")
            }
        }
    }

    fun createTypedSignature(
        label: String,
        text: String,
        colorArgb: Long,
        onCreated: (SavedSignature) -> Unit = {}
    ) {
        viewModelScope.launch {
            val sig = SavedSignature(
                label = label,
                isTyped = true,
                typedText = text,
                inkColorArgb = colorArgb
            )
            val id = repo.saveSignature(sig)
            onCreated(sig.copy(id = id))
            notify("Signature saved locally")
        }
    }

    fun deleteSignature(sig: SavedSignature) {
        viewModelScope.launch { repo.deleteSignature(sig) }
    }
}
