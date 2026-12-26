package com.example.data.repository

import android.net.Uri
import com.example.data.engine.DocumentEngine
import com.example.data.local.DeskDao
import com.example.data.local.LocalFileStore
import com.example.data.model.ChecklistEntry
import com.example.data.model.DeskItem
import com.example.data.model.DeskItemType
import com.example.data.model.OpenTab
import com.example.data.model.PdfAnnotation
import com.example.data.model.SavedSignature
import kotlinx.coroutines.flow.Flow
import java.io.File

class DeskRepository(
    private val dao: DeskDao,
    val fileStore: LocalFileStore,
    val documentEngine: DocumentEngine
) {
    val allItems: Flow<List<DeskItem>> = dao.observeAllItems()
    val pdfItems: Flow<List<DeskItem>> = dao.observePdfItems()
    val openTabs: Flow<List<OpenTab>> = dao.observeOpenTabs()
    val allChecklistEntries: Flow<List<ChecklistEntry>> = dao.observeAllChecklistEntries()
    val signatures: Flow<List<SavedSignature>> = dao.observeSignatures()

    fun observeItem(id: Long): Flow<DeskItem?> = dao.observeItem(id)
    suspend fun getItem(id: Long): DeskItem? = dao.getItemById(id)

    fun observeChecklistEntries(itemId: Long): Flow<List<ChecklistEntry>> =
        dao.observeChecklistEntries(itemId)

    fun observeAnnotations(itemId: Long): Flow<List<PdfAnnotation>> =
        dao.observeAnnotations(itemId)

    suspend fun getAnnotations(itemId: Long): List<PdfAnnotation> =
        dao.getAnnotations(itemId)

    suspend fun importDocument(uri: Uri): DeskItem {
        val info = fileStore.importFromUri(uri)
        val pages = if (info.itemType == DeskItemType.PDF) {
            documentEngine.getPdfPageCount(info.privatePath)
        } else 0
        val snippet = when (info.itemType) {
            DeskItemType.PDF -> if (pages > 0) "$pages page${if (pages == 1) "" else "s"}" else "PDF document"
            DeskItemType.DOCX -> "Word document • ${LocalFileStore.formatFileSize(info.sizeBytes)}"
            DeskItemType.SPREADSHEET -> "Spreadsheet • ${LocalFileStore.formatFileSize(info.sizeBytes)}"
            DeskItemType.SLIDES -> "Presentation • ${LocalFileStore.formatFileSize(info.sizeBytes)}"
            DeskItemType.CSV -> "Tabular CSV • ${LocalFileStore.formatFileSize(info.sizeBytes)}"
            DeskItemType.EBOOK -> "E-Book • ${LocalFileStore.formatFileSize(info.sizeBytes)}"
            DeskItemType.PHOTO -> "Image • ${LocalFileStore.formatFileSize(info.sizeBytes)}"
            DeskItemType.VOICE_MEMO -> "Audio • ${LocalFileStore.formatFileSize(info.sizeBytes)}"
            else -> runCatching {
                val txt = File(info.privatePath).readText(Charsets.UTF_8)
                txt.lineSequence().firstOrNull { it.isNotBlank() }?.take(120).orEmpty()
            }.getOrDefault(LocalFileStore.formatFileSize(info.sizeBytes))
        }
        val item = DeskItem(
            type = info.itemType.name,
            title = info.displayName,
            filePath = info.privatePath,
            sourceUri = uri.toString(),
            mimeType = info.mimeType,
            snippet = snippet,
            pageCount = pages,
            fileSizeBytes = info.sizeBytes
        )
        val id = dao.insertItem(item)
        return item.copy(id = id)
    }

    suspend fun importPhoto(uri: Uri): DeskItem {
        val info = fileStore.importFromUri(uri, fileStore.photosDir)
        val item = DeskItem(
            type = DeskItemType.PHOTO.name,
            title = info.displayName.substringBeforeLast('.').ifBlank { "Photo Note" },
            filePath = info.privatePath,
            sourceUri = uri.toString(),
            mimeType = info.mimeType,
            snippet = "Photo note • Tap to edit & adjust",
            fileSizeBytes = info.sizeBytes
        )
        val id = dao.insertItem(item)
        return item.copy(id = id)
    }

    suspend fun createNote(title: String = "Untitled Note", body: String = "", colorTint: Long = 0L): DeskItem {
        val item = DeskItem(
            type = DeskItemType.NOTE.name,
            title = title,
            bodyContent = body,
            snippet = body.take(120),
            colorTintHex = colorTint
        )
        val id = dao.insertItem(item)
        return item.copy(id = id)
    }

    suspend fun createChecklist(title: String = "New Checklist", colorTint: Long = 0L): DeskItem {
        val item = DeskItem(
            type = DeskItemType.CHECKLIST.name,
            title = title,
            snippet = "0 items",
            colorTintHex = colorTint
        )
        val id = dao.insertItem(item)
        return item.copy(id = id)
    }

    suspend fun createVoiceMemoPlaceholder(title: String = "Voice Memo"): DeskItem {
        val item = DeskItem(
            type = DeskItemType.VOICE_MEMO.name,
            title = title,
            mimeType = "audio/mp4",
            snippet = "Tap record to capture audio"
        )
        val id = dao.insertItem(item)
        return item.copy(id = id)
    }

    suspend fun saveItem(item: DeskItem) {
        dao.updateItem(item.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun insertItem(item: DeskItem): Long = dao.insertItem(item)

    suspend fun deleteItem(item: DeskItem) {
        fileStore.deleteFileQuietly(item.filePath)
        dao.deleteItemById(item.id)
    }

    suspend fun togglePin(item: DeskItem) = dao.setPinned(item.id, !item.pinned)
    suspend fun renameItem(id: Long, newTitle: String) = dao.renameItem(id, newTitle)

    // Checklists
    suspend fun addChecklistEntry(itemId: Long, text: String, sortOrder: Int) {
        dao.insertChecklistEntry(ChecklistEntry(itemId = itemId, text = text, sortOrder = sortOrder))
        refreshChecklistSnippet(itemId)
    }

    suspend fun toggleChecklistEntry(entry: ChecklistEntry) {
        dao.updateChecklistEntry(entry.copy(isChecked = !entry.isChecked))
        refreshChecklistSnippet(entry.itemId)
    }

    suspend fun updateChecklistEntry(entry: ChecklistEntry) {
        dao.updateChecklistEntry(entry)
    }

    suspend fun deleteChecklistEntry(entry: ChecklistEntry) {
        dao.deleteChecklistEntry(entry.id)
        refreshChecklistSnippet(entry.itemId)
    }

    suspend fun clearCompletedChecklistEntries(itemId: Long) {
        dao.deleteCompletedEntries(itemId)
        refreshChecklistSnippet(itemId)
    }

    private suspend fun refreshChecklistSnippet(itemId: Long) {
        val item = dao.getItemById(itemId) ?: return
        val entries = dao.getChecklistEntries(itemId)
        val done = entries.count { it.isChecked }
        dao.updateItem(
            item.copy(
                snippet = if (entries.isEmpty()) "No items yet" else "$done of ${entries.size} completed",
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    // Tabs
    suspend fun openOrFocusTab(itemId: Long): OpenTab {
        val existing = dao.getTabForItem(itemId)
        if (existing != null) {
            val updated = existing.copy(lastOpenedAt = System.currentTimeMillis())
            dao.updateTab(updated)
            return updated
        }
        val tab = OpenTab(itemId = itemId, lastOpenedAt = System.currentTimeMillis())
        val id = dao.insertTab(tab)
        return tab.copy(id = id)
    }

    suspend fun updateTab(tab: OpenTab) = dao.updateTab(tab)
    suspend fun closeTab(itemId: Long) = dao.closeTabByItemId(itemId)
    suspend fun clearAllTabs() = dao.clearAllTabs()

    // Annotations
    suspend fun addAnnotation(annotation: PdfAnnotation): Long = dao.insertAnnotation(annotation)
    suspend fun updateAnnotation(annotation: PdfAnnotation) = dao.updateAnnotation(annotation)
    suspend fun deleteAnnotation(id: Long) = dao.deleteAnnotationById(id)
    suspend fun clearPageAnnotations(itemId: Long, pageIndex: Int) =
        dao.clearAnnotationsOnPage(itemId, pageIndex)

    // Signatures
    suspend fun saveSignature(signature: SavedSignature): Long = dao.insertSignature(signature)
    suspend fun deleteSignature(sig: SavedSignature) {
        fileStore.deleteFileQuietly(sig.imagePath)
        dao.deleteSignatureById(sig.id)
    }
}
