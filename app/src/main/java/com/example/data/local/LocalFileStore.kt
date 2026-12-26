package com.example.data.local

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.model.DeskItemType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

data class ImportedFileInfo(
    val displayName: String,
    val mimeType: String,
    val extension: String,
    val privatePath: String,
    val sizeBytes: Long,
    val itemType: DeskItemType
)

class LocalFileStore(private val context: Context) {
    val docsDir: File get() = File(context.filesDir, "documents").apply { mkdirs() }
    val photosDir: File get() = File(context.filesDir, "photos").apply { mkdirs() }
    val memosDir: File get() = File(context.filesDir, "voice_memos").apply { mkdirs() }
    val signaturesDir: File get() = File(context.filesDir, "signatures").apply { mkdirs() }

    suspend fun importFromUri(uri: Uri, targetSubdir: File = docsDir): ImportedFileInfo =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            var displayName = "Document_${System.currentTimeMillis()}"
            var reportedSize = 0L
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        reportedSize = cursor.getLong(sizeIdx)
                    }
                }
            }
            val mimeType = resolver.getType(uri) ?: guessMimeFromName(displayName)
            val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
                .ifBlank { extensionFromMime(mimeType) }

            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val destFile = File(targetSubdir, "${UUID.randomUUID().toString().take(8)}_$safeName")
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to open selected file")

            val actualSize = if (destFile.length() > 0) destFile.length() else reportedSize
            ImportedFileInfo(
                displayName = displayName,
                mimeType = mimeType,
                extension = ext,
                privatePath = destFile.absolutePath,
                sizeBytes = actualSize,
                itemType = classifyType(ext, mimeType)
            )
        }

    fun createNewFile(subdir: File, prefix: String, extension: String): File {
        val cleanExt = extension.trimStart('.')
        return File(subdir, "${prefix}_${System.currentTimeMillis()}.$cleanExt")
    }

    fun deleteFileQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists() && file.canonicalPath.startsWith(context.filesDir.canonicalPath)) {
                file.delete()
            }
        }
    }

    fun totalStorageBytes(): Long {
        fun dirSize(dir: File): Long =
            dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return dirSize(docsDir) + dirSize(photosDir) + dirSize(memosDir) + dirSize(signaturesDir)
    }

    fun openExternally(path: String, mimeType: String): Boolean {
        return runCatching {
            val file = File(path)
            if (!file.exists()) return false
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open with"))
            true
        }.getOrDefault(false)
    }

    fun shareFile(path: String, mimeType: String, title: String): Boolean {
        return runCatching {
            val file = File(path)
            if (!file.exists()) return false
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share $title").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    companion object {
        fun classifyType(ext: String, mimeType: String): DeskItemType {
            val e = ext.lowercase(Locale.US)
            val m = mimeType.lowercase(Locale.US)
            return when {
                e == "pdf" || m == "application/pdf" -> DeskItemType.PDF
                e in setOf("docx", "doc", "odt", "rtf") -> DeskItemType.DOCX
                e in setOf("xlsx", "xls", "ods") -> DeskItemType.SPREADSHEET
                e in setOf("pptx", "ppt", "odp") -> DeskItemType.SLIDES
                e in setOf("csv", "tsv") || m == "text/csv" -> DeskItemType.CSV
                e in setOf("md", "markdown") || m == "text/markdown" -> DeskItemType.MARKDOWN
                e in setOf("epub", "fb2") -> DeskItemType.EBOOK
                e in setOf(
                    "json", "xml", "html", "htm", "yaml", "yml", "toml", "ini",
                    "kt", "java", "py", "js", "ts", "css", "sql", "sh", "c", "cpp", "rs", "go", "gradle"
                ) -> DeskItemType.CODE
                e in setOf("txt", "log") || m.startsWith("text/") -> DeskItemType.TEXT
                e in setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic") || m.startsWith("image/") -> DeskItemType.PHOTO
                e in setOf("m4a", "mp3", "wav", "ogg", "aac", "amr") || m.startsWith("audio/") -> DeskItemType.VOICE_MEMO
                else -> DeskItemType.OTHER
            }
        }

        fun guessMimeFromName(name: String): String {
            return when (name.substringAfterLast('.', "").lowercase(Locale.US)) {
                "pdf" -> "application/pdf"
                "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                "csv" -> "text/csv"
                "md" -> "text/markdown"
                "txt", "log" -> "text/plain"
                "json" -> "application/json"
                "xml" -> "application/xml"
                "html", "htm" -> "text/html"
                "epub" -> "application/epub+zip"
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "m4a" -> "audio/mp4"
                "mp3" -> "audio/mpeg"
                "wav" -> "audio/wav"
                else -> "application/octet-stream"
            }
        }

        private fun extensionFromMime(mimeType: String): String {
            return when (mimeType.lowercase(Locale.US)) {
                "application/pdf" -> "pdf"
                "text/plain" -> "txt"
                "text/markdown" -> "md"
                "text/csv" -> "csv"
                "application/json" -> "json"
                "image/png" -> "png"
                "image/webp" -> "webp"
                "image/jpeg" -> "jpg"
                "audio/mp4" -> "m4a"
                "audio/mpeg" -> "mp3"
                else -> "bin"
            }
        }

        fun formatFileSize(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val units = arrayOf("B", "KB", "MB", "GB")
            var value = bytes.toDouble()
            var idx = 0
            while (value >= 1024 && idx < units.lastIndex) {
                value /= 1024
                idx++
            }
            return if (idx == 0) "${value.toInt()} B" else String.format(Locale.US, "%.1f %s", value, units[idx])
        }
    }
}
