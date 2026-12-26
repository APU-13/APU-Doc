package com.example.data.model

sealed class ParsedDocument {
    data class TextDoc(
        val content: String,
        val extension: String,
        val isMarkdown: Boolean = false,
        val isHtml: Boolean = false,
        val isDocx: Boolean = false,
        val isEditable: Boolean = true,
        val formatNote: String = ""
    ) : ParsedDocument()

    data class SpreadsheetDoc(
        val sheets: List<SpreadsheetSheet>,
        val isXlsx: Boolean = false,
        val delimiter: Char = ','
    ) : ParsedDocument()

    data class SlideDeckDoc(
        val slides: List<SlidePage>
    ) : ParsedDocument()

    data class BookDoc(
        val title: String,
        val chapters: List<BookChapter>
    ) : ParsedDocument()

    data class BinaryMetaDoc(
        val fileName: String,
        val mimeType: String,
        val sizeBytes: Long,
        val extension: String,
        val previewSnippet: String = ""
    ) : ParsedDocument()
}

data class SpreadsheetSheet(
    val name: String,
    val rows: List<List<String>>
)

data class SlidePage(
    val index: Int,
    val title: String,
    val bodyLines: List<String>,
    val speakerNotes: String = ""
)

data class BookChapter(
    val title: String,
    val text: String
)

data class NormalizedPoint(val x: Float, val y: Float)

fun List<NormalizedPoint>.toCsv(): String =
    joinToString(";") { "%.4f,%.4f".format(java.util.Locale.US, it.x, it.y) }

fun String.parseNormalizedPoints(): List<NormalizedPoint> {
    if (isBlank()) return emptyList()
    return split(";").mapNotNull { token ->
        val parts = token.split(",")
        if (parts.size == 2) {
            val x = parts[0].toFloatOrNull()
            val y = parts[1].toFloatOrNull()
            if (x != null && y != null) NormalizedPoint(x, y) else null
        } else null
    }
}

fun parsePageRotations(csv: String): Map<Int, Int> {
    if (csv.isBlank()) return emptyMap()
    return csv.split(",").mapNotNull { pair ->
        val parts = pair.split(":")
        if (parts.size == 2) {
            val page = parts[0].toIntOrNull()
            val deg = parts[1].toIntOrNull()
            if (page != null && deg != null) page to deg else null
        } else null
    }.toMap()
}

fun Map<Int, Int>.toPageRotationsCsv(): String =
    entries.filter { it.value % 360 != 0 }.joinToString(",") { "${it.key}:${it.value % 360}" }
