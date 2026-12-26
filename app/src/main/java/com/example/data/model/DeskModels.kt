package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class DeskItemType(val label: String, val extHint: String) {
    PDF("PDF", "pdf"),
    DOCX("Word", "docx"),
    SPREADSHEET("Sheet", "xlsx"),
    SLIDES("Slides", "pptx"),
    TEXT("Text", "txt"),
    MARKDOWN("Markdown", "md"),
    CSV("CSV", "csv"),
    CODE("Code", "json"),
    EBOOK("Book", "epub"),
    NOTE("Note", "note"),
    CHECKLIST("List", "list"),
    PHOTO("Photo", "jpg"),
    VOICE_MEMO("Voice", "m4a"),
    OTHER("File", "bin")
}

enum class FilterCategory(val label: String) {
    ALL("All"),
    PDF("PDF"),
    DOCS("Docs"),
    SHEETS("Sheets"),
    NOTES("Notes"),
    LISTS("Lists"),
    PHOTOS("Photos"),
    VOICE("Voice")
}

enum class SortOption(val label: String) {
    RECENT("Recent"),
    TITLE("Name"),
    TYPE("Type")
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class AnnotationKind {
    HIGHLIGHT,
    UNDERLINE,
    STRIKEOUT,
    INK,
    RECT,
    TEXT_NOTE,
    SIGNATURE
}

@Entity(tableName = "desk_items")
data class DeskItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val title: String,
    val filePath: String? = null,
    val sourceUri: String? = null,
    val mimeType: String = "application/octet-stream",
    val snippet: String = "",
    val bodyContent: String = "",
    val colorTintHex: Long = 0L,
    val pinned: Boolean = false,
    val pageCount: Int = 0,
    val durationMs: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val waveformCsv: String = "",
    val photoEditJson: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val itemType: DeskItemType
        get() = runCatching { DeskItemType.valueOf(type) }.getOrDefault(DeskItemType.OTHER)
}

@Entity(
    tableName = "open_tabs",
    foreignKeys = [
        ForeignKey(
            entity = DeskItem::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["itemId"], unique = true)]
)
data class OpenTab(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val sortOrder: Int = 0,
    val lastPageIndex: Int = 0,
    val zoomScale: Float = 1f,
    val scrollOffset: Int = 0,
    val pageRotationsCsv: String = "",
    val lastOpenedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "pdf_annotations",
    foreignKeys = [
        ForeignKey(
            entity = DeskItem::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["itemId", "pageIndex"])]
)
data class PdfAnnotation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val pageIndex: Int,
    val kind: String,
    val colorArgb: Long,
    val strokeWidth: Float = 4f,
    val x1: Float = 0f,
    val y1: Float = 0f,
    val x2: Float = 0f,
    val y2: Float = 0f,
    val pointsCsv: String = "",
    val textPayload: String = "",
    val signatureId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val annotationKind: AnnotationKind
        get() = runCatching { AnnotationKind.valueOf(kind) }.getOrDefault(AnnotationKind.INK)
}

@Entity(tableName = "saved_signatures")
data class SavedSignature(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val isTyped: Boolean = false,
    val typedText: String = "",
    val imagePath: String? = null,
    val inkColorArgb: Long = 0xFF0F172A,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "checklist_entries",
    foreignKeys = [
        ForeignKey(
            entity = DeskItem::class,
            parentColumns = ["id"],
            childColumns = ["itemId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["itemId"])]
)
data class ChecklistEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val text: String,
    val isChecked: Boolean = false,
    val sortOrder: Int = 0
)

data class PhotoEditState(
    val exposure: Float = 0f,      // -1f..1f
    val contrast: Float = 1f,      // 0.5f..1.8f
    val saturation: Float = 1f,    // 0f..2f
    val warmth: Float = 0f,        // -1f..1f
    val rotationDegrees: Int = 0,  // 0, 90, 180, 270
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropPreset: CropPreset = CropPreset.FREE
) {
    fun serialize(): String =
        "$exposure|$contrast|$saturation|$warmth|$rotationDegrees|$flipHorizontal|$flipVertical|${cropPreset.name}"

    companion object {
        fun parse(raw: String): PhotoEditState {
            if (raw.isBlank()) return PhotoEditState()
            val p = raw.split("|")
            return runCatching {
                PhotoEditState(
                    exposure = p.getOrNull(0)?.toFloat() ?: 0f,
                    contrast = p.getOrNull(1)?.toFloat() ?: 1f,
                    saturation = p.getOrNull(2)?.toFloat() ?: 1f,
                    warmth = p.getOrNull(3)?.toFloat() ?: 0f,
                    rotationDegrees = p.getOrNull(4)?.toInt() ?: 0,
                    flipHorizontal = p.getOrNull(5)?.toBoolean() ?: false,
                    flipVertical = p.getOrNull(6)?.toBoolean() ?: false,
                    cropPreset = p.getOrNull(7)?.let { runCatching { CropPreset.valueOf(it) }.getOrNull() }
                        ?: CropPreset.FREE
                )
            }.getOrDefault(PhotoEditState())
        }
    }
}

enum class CropPreset(val label: String, val ratio: Float?) {
    FREE("Free", null),
    SQUARE("1:1", 1f),
    FOUR_THREE("4:3", 4f / 3f),
    SIXTEEN_NINE("16:9", 16f / 9f)
}

data class DeskItemWithMeta(
    val item: DeskItem,
    val checklistEntries: List<ChecklistEntry> = emptyList(),
    val isOpenInTab: Boolean = false
)

data class OpenTabWithItem(
    val tab: OpenTab,
    val item: DeskItem
)
