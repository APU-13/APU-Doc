package com.example.data.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Xml
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.AnnotationKind
import com.example.data.model.BookChapter
import com.example.data.model.DeskItemType
import com.example.data.model.ParsedDocument
import com.example.data.model.PdfAnnotation
import com.example.data.model.SavedSignature
import com.example.data.model.SlidePage
import com.example.data.model.SpreadsheetSheet
import com.example.data.model.parseNormalizedPoints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class DocumentEngine(private val context: Context) {

    // ───────────────────────── PDF READING & EXPORT ─────────────────────────

    suspend fun getPdfPageCount(filePath: String): Int = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists()) return@withContext 0
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        }.getOrDefault(0)
    }

    suspend fun renderPdfPage(
        filePath: String,
        pageIndex: Int,
        targetWidthPx: Int = 1080,
        rotationDegrees: Int = 0
    ): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists()) return@withContext null
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return@withContext null
                    renderer.openPage(pageIndex).use { page ->
                        val width = targetWidthPx.coerceIn(240, 2200)
                        val scale = width.toFloat() / page.width.coerceAtLeast(1)
                        val height = (page.height * scale).toInt().coerceIn(200, 3400)
                        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val normalizedRot = ((rotationDegrees % 360) + 360) % 360
                        if (normalizedRot == 0) {
                            bmp
                        } else {
                            val matrix = Matrix().apply { postRotate(normalizedRot.toFloat()) }
                            val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                            if (rotated != bmp) bmp.recycle()
                            rotated
                        }
                    }
                }
            }
        }.getOrNull()
    }

    suspend fun exportAnnotatedPdf(
        sourcePath: String,
        outputStream: OutputStream,
        annotations: List<PdfAnnotation>,
        signatures: Map<Long, SavedSignature>,
        pageRotations: Map<Int, Int>
    ): Boolean = withContext(Dispatchers.IO) {
        val file = File(sourcePath)
        if (!file.exists()) return@withContext false
        val signatureTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.dancing_script)
        }.getOrNull() ?: Typeface.create(Typeface.SERIF, Typeface.ITALIC)

        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val outDoc = PdfDocument()
                    val byPage = annotations.groupBy { it.pageIndex }
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            val rot = (((pageRotations[i] ?: 0) % 360) + 360) % 360
                            val renderW = (page.width * 2).coerceIn(612, 1600)
                            val renderH = (page.height * 2).coerceIn(792, 2200)
                            val baseBmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                            baseBmp.eraseColor(Color.WHITE)
                            page.render(baseBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            val finalBmp = if (rot == 0) {
                                baseBmp
                            } else {
                                val m = Matrix().apply { postRotate(rot.toFloat()) }
                                val r = Bitmap.createBitmap(baseBmp, 0, 0, baseBmp.width, baseBmp.height, m, true)
                                if (r != baseBmp) baseBmp.recycle()
                                r
                            }

                            val outW = if (rot == 90 || rot == 270) page.height else page.width
                            val outH = if (rot == 90 || rot == 270) page.width else page.height
                            val info = PdfDocument.PageInfo.Builder(outW.coerceAtLeast(1), outH.coerceAtLeast(1), i + 1).create()
                            val outPage = outDoc.startPage(info)
                            val canvas = outPage.canvas
                            val dest = RectF(0f, 0f, outW.toFloat(), outH.toFloat())
                            canvas.drawBitmap(finalBmp, null, dest, null)
                            finalBmp.recycle()

                            // Draw annotations normalized to page size
                            drawAnnotationsOnCanvas(
                                canvas = canvas,
                                pageW = outW.toFloat(),
                                pageH = outH.toFloat(),
                                annotations = byPage[i].orEmpty(),
                                signatures = signatures,
                                signatureTypeface = signatureTypeface
                            )
                            outDoc.finishPage(outPage)
                        }
                    }
                    outDoc.writeTo(outputStream)
                    outDoc.close()
                }
            }
            true
        }.getOrDefault(false)
    }

    private fun drawAnnotationsOnCanvas(
        canvas: Canvas,
        pageW: Float,
        pageH: Float,
        annotations: List<PdfAnnotation>,
        signatures: Map<Long, SavedSignature>,
        signatureTypeface: Typeface
    ) {
        annotations.forEach { ann ->
            val argb = ann.colorArgb.toInt()
            when (ann.annotationKind) {
                AnnotationKind.HIGHLIGHT -> {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = argb
                        alpha = 95
                        style = Paint.Style.FILL
                    }
                    val left = minOf(ann.x1, ann.x2) * pageW
                    val top = minOf(ann.y1, ann.y2) * pageH
                    val right = maxOf(ann.x1, ann.x2) * pageW
                    val bottom = maxOf(ann.y1, ann.y2) * pageH
                    canvas.drawRoundRect(RectF(left, top, right, bottom), 3f, 3f, paint)
                }

                AnnotationKind.UNDERLINE, AnnotationKind.STRIKEOUT -> {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = argb
                        strokeWidth = (ann.strokeWidth * 0.6f).coerceAtLeast(1.8f)
                        strokeCap = Paint.Cap.ROUND
                    }
                    val y = ann.y1 * pageH
                    canvas.drawLine(ann.x1 * pageW, y, ann.x2 * pageW, y, paint)
                }

                AnnotationKind.RECT -> {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = argb
                        style = Paint.Style.STROKE
                        strokeWidth = (ann.strokeWidth * 0.55f).coerceAtLeast(1.8f)
                    }
                    val left = minOf(ann.x1, ann.x2) * pageW
                    val top = minOf(ann.y1, ann.y2) * pageH
                    val right = maxOf(ann.x1, ann.x2) * pageW
                    val bottom = maxOf(ann.y1, ann.y2) * pageH
                    canvas.drawRoundRect(RectF(left, top, right, bottom), 4f, 4f, paint)
                }

                AnnotationKind.INK -> {
                    val pts = ann.pointsCsv.parseNormalizedPoints()
                    if (pts.size >= 2) {
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = argb
                            style = Paint.Style.STROKE
                            strokeWidth = (ann.strokeWidth * 0.55f).coerceAtLeast(1.5f)
                            strokeCap = Paint.Cap.ROUND
                            strokeJoin = Paint.Join.ROUND
                        }
                        val path = Path().apply {
                            moveTo(pts.first().x * pageW, pts.first().y * pageH)
                            for (k in 1 until pts.size) {
                                lineTo(pts[k].x * pageW, pts[k].y * pageH)
                            }
                        }
                        canvas.drawPath(path, paint)
                    }
                }

                AnnotationKind.TEXT_NOTE -> {
                    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(232, 254, 249, 195)
                        style = Paint.Style.FILL
                    }
                    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = argb
                        style = Paint.Style.STROKE
                        strokeWidth = 1.2f
                    }
                    val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(15, 23, 42)
                        textSize = 11f
                    }
                    val x = (ann.x1 * pageW).coerceIn(8f, (pageW - 140f).coerceAtLeast(8f))
                    val y = (ann.y1 * pageH).coerceIn(8f, (pageH - 40f).coerceAtLeast(8f))
                    val boxW = 132
                    val layout = StaticLayout.Builder.obtain(
                        ann.textPayload,
                        0,
                        ann.textPayload.length,
                        textPaint,
                        boxW - 12
                    ).build()
                    val rect = RectF(x, y, x + boxW, y + layout.height + 12f)
                    canvas.drawRoundRect(rect, 5f, 5f, bg)
                    canvas.drawRoundRect(rect, 5f, 5f, border)
                    canvas.save()
                    canvas.translate(x + 6f, y + 6f)
                    layout.draw(canvas)
                    canvas.restore()
                }

                AnnotationKind.SIGNATURE -> {
                    val left = minOf(ann.x1, ann.x2) * pageW
                    val top = minOf(ann.y1, ann.y2) * pageH
                    val right = maxOf(ann.x1, ann.x2) * pageW
                    val bottom = maxOf(ann.y1, ann.y2) * pageH
                    val rect = RectF(left, top, right, bottom)
                    val sig = ann.signatureId?.let { signatures[it] }
                    if (sig != null && !sig.isTyped && !sig.imagePath.isNullOrBlank()) {
                        val bmp = BitmapFactory.decodeFile(sig.imagePath)
                        if (bmp != null) {
                            canvas.drawBitmap(bmp, null, rect, null)
                            bmp.recycle()
                        }
                    } else {
                        val text = sig?.typedText?.ifBlank { ann.textPayload } ?: ann.textPayload
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = (sig?.inkColorArgb ?: ann.colorArgb).toInt()
                            typeface = signatureTypeface
                            textSize = (rect.height() * 0.65f).coerceIn(14f, 44f)
                        }
                        canvas.drawText(text, rect.left + 4f, rect.centerY() + paint.textSize * 0.3f, paint)
                    }
                }
            }
        }
    }

    suspend fun createBlankPdf(outputFile: File, pageCount: Int = 1): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val doc = PdfDocument()
            repeat(pageCount.coerceIn(1, 20)) { idx ->
                val info = PdfDocument.PageInfo.Builder(595, 842, idx + 1).create()
                val page = doc.startPage(info)
                page.canvas.drawColor(Color.WHITE)
                doc.finishPage(page)
            }
            FileOutputStream(outputFile).use { doc.writeTo(it) }
            doc.close()
            true
        }.getOrDefault(false)
    }

    suspend fun createTextPdf(title: String, body: String, outputFile: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val pageW = 595
            val pageH = 842
            val margin = 48
            val contentW = pageW - margin * 2
            val doc = PdfDocument()

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 20f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(51, 65, 85)
                textSize = 11.5f
                typeface = Typeface.SANS_SERIF
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(148, 163, 184)
                textSize = 9f
            }

            val cleanBody = body.ifBlank { " " }
            val fullLayout = StaticLayout.Builder.obtain(cleanBody, 0, cleanBody.length, bodyPaint, contentW)
                .setLineSpacing(4f, 1.15f)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()

            var lineIdx = 0
            var pageNum = 1
            while (lineIdx < fullLayout.lineCount) {
                val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
                val page = doc.startPage(info)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                var yCursor = margin.toFloat()

                if (pageNum == 1) {
                    val tLayout = StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, contentW).build()
                    canvas.save()
                    canvas.translate(margin.toFloat(), yCursor)
                    tLayout.draw(canvas)
                    canvas.restore()
                    yCursor += tLayout.height + 10f
                    val rule = Paint().apply { color = Color.rgb(226, 232, 240); strokeWidth = 1f }
                    canvas.drawLine(margin.toFloat(), yCursor, (pageW - margin).toFloat(), yCursor, rule)
                    yCursor += 18f
                }

                val maxY = (pageH - margin - 24).toFloat()
                while (lineIdx < fullLayout.lineCount) {
                    val lineTop = fullLayout.getLineTop(lineIdx)
                    val lineBottom = fullLayout.getLineBottom(lineIdx)
                    val lineH = (lineBottom - lineTop).toFloat()
                    if (yCursor + lineH > maxY && yCursor > margin + 30f) break
                    val lineStart = fullLayout.getLineStart(lineIdx)
                    val lineEnd = fullLayout.getLineEnd(lineIdx)
                    val lineText = cleanBody.substring(lineStart, lineEnd).trimEnd('\n')
                    canvas.drawText(lineText, margin.toFloat(), yCursor + fullLayout.getLineBaseline(lineIdx) - lineTop, bodyPaint)
                    yCursor += lineH
                    lineIdx++
                }

                canvas.drawText("APU DocDesk  •  Page $pageNum", margin.toFloat(), (pageH - 22).toFloat(), footerPaint)
                doc.finishPage(page)
                pageNum++
            }
            FileOutputStream(outputFile).use { doc.writeTo(it) }
            doc.close()
            true
        }.getOrDefault(false)
    }

    suspend fun createPdfFromImages(imagePaths: List<String>, outputFile: File): Boolean = withContext(Dispatchers.IO) {
        if (imagePaths.isEmpty()) return@withContext false
        runCatching {
            val doc = PdfDocument()
            imagePaths.forEachIndexed { idx, path ->
                val bmp = BitmapFactory.decodeFile(path) ?: return@forEachIndexed
                val isLandscape = bmp.width > bmp.height
                val pageW = if (isLandscape) 842 else 595
                val pageH = if (isLandscape) 595 else 842
                val info = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                val page = doc.startPage(info)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                val pad = 28f
                val availW = pageW - pad * 2
                val availH = pageH - pad * 2
                val ratio = minOf(availW / bmp.width, availH / bmp.height)
                val drawW = bmp.width * ratio
                val drawH = bmp.height * ratio
                val left = (pageW - drawW) / 2f
                val top = (pageH - drawH) / 2f
                canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
                bmp.recycle()
                doc.finishPage(page)
            }
            FileOutputStream(outputFile).use { doc.writeTo(it) }
            doc.close()
            true
        }.getOrDefault(false)
    }

    suspend fun mergePdfs(sourcePaths: List<String>, outputFile: File): Boolean = withContext(Dispatchers.IO) {
        if (sourcePaths.isEmpty()) return@withContext false
        runCatching {
            val outDoc = PdfDocument()
            var globalPage = 1
            sourcePaths.forEach { path ->
                val file = File(path)
                if (!file.exists()) return@forEach
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { page ->
                                val bmp = Bitmap.createBitmap(
                                    (page.width * 2).coerceIn(595, 1600),
                                    (page.height * 2).coerceIn(792, 2200),
                                    Bitmap.Config.ARGB_8888
                                )
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                val info = PdfDocument.PageInfo.Builder(page.width, page.height, globalPage++).create()
                                val outPage = outDoc.startPage(info)
                                outPage.canvas.drawBitmap(bmp, null, RectF(0f, 0f, page.width.toFloat(), page.height.toFloat()), null)
                                bmp.recycle()
                                outDoc.finishPage(outPage)
                            }
                        }
                    }
                }
            }
            if (globalPage == 1) {
                outDoc.close()
                return@withContext false
            }
            FileOutputStream(outputFile).use { outDoc.writeTo(it) }
            outDoc.close()
            true
        }.getOrDefault(false)
    }

    // ─────────────────── UNIVERSAL DOCUMENT PARSING ───────────────────

    suspend fun parseDocument(filePath: String, itemType: DeskItemType, mimeType: String): ParsedDocument =
        withContext(Dispatchers.IO) {
            val file = File(filePath)
            if (!file.exists()) {
                return@withContext ParsedDocument.BinaryMetaDoc(
                    fileName = file.name,
                    mimeType = mimeType,
                    sizeBytes = 0L,
                    extension = file.extension
                )
            }
            val ext = file.extension.lowercase(Locale.US)
            runCatching {
                when {
                    ext == "docx" -> parseDocx(file)
                    ext == "odt" -> parseOdt(file)
                    ext == "rtf" -> parseRtf(file)
                    ext == "xlsx" -> parseXlsx(file)
                    ext == "ods" -> parseOds(file)
                    ext == "csv" || ext == "tsv" || itemType == DeskItemType.CSV -> {
                        val delimiter = if (ext == "tsv") '\t' else ','
                        parseCsv(file, delimiter)
                    }
                    ext == "pptx" || itemType == DeskItemType.SLIDES -> parsePptx(file)
                    ext == "epub" || itemType == DeskItemType.EBOOK -> parseEpub(file)
                    ext in setOf("md", "markdown") || itemType == DeskItemType.MARKDOWN -> {
                        ParsedDocument.TextDoc(
                            content = file.readText(Charsets.UTF_8),
                            extension = ext.ifBlank { "md" },
                            isMarkdown = true
                        )
                    }
                    ext in setOf("html", "htm") -> {
                        ParsedDocument.TextDoc(
                            content = file.readText(Charsets.UTF_8),
                            extension = ext,
                            isHtml = true
                        )
                    }
                    itemType == DeskItemType.TEXT || itemType == DeskItemType.CODE ||
                        ext in setOf(
                            "txt", "log", "json", "xml", "yaml", "yml", "toml", "ini",
                            "kt", "java", "py", "js", "ts", "css", "sql", "sh", "c", "cpp", "rs", "go", "gradle"
                        ) -> {
                        ParsedDocument.TextDoc(
                            content = file.readText(Charsets.UTF_8),
                            extension = ext.ifBlank { "txt" }
                        )
                    }
                    else -> ParsedDocument.BinaryMetaDoc(
                        fileName = file.name,
                        mimeType = mimeType,
                        sizeBytes = file.length(),
                        extension = ext,
                        previewSnippet = tryPeekText(file)
                    )
                }
            }.getOrElse {
                ParsedDocument.BinaryMetaDoc(
                    fileName = file.name,
                    mimeType = mimeType,
                    sizeBytes = file.length(),
                    extension = ext,
                    previewSnippet = tryPeekText(file)
                )
            }
        }

    private fun tryPeekText(file: File): String = runCatching {
        if (file.length() > 256 * 1024) return ""
        val bytes = file.inputStream().use { it.readBytes() }
        val printable = bytes.count { it in 32..126 || it == 9.toByte() || it == 10.toByte() || it == 13.toByte() }
        if (bytes.isNotEmpty() && printable.toFloat() / bytes.size > 0.85f) {
            String(bytes, Charsets.UTF_8).take(1200)
        } else ""
    }.getOrDefault("")

    private fun parseDocx(file: File): ParsedDocument.TextDoc {
        val entries = readZipEntries(file, setOf("word/document.xml"))
        val xmlBytes = entries["word/document.xml"]
            ?: return ParsedDocument.TextDoc("", "docx", isDocx = true, formatNote = "Empty DOCX file")
        val sb = StringBuilder()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var inText = false
        var event = parser.eventType
        var isHeading = false
        var paragraphStart = true
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.substringAfter(':')) {
                        "p" -> {
                            isHeading = false
                            paragraphStart = true
                        }
                        "pStyle" -> {
                            val v = parser.getAttributeValue(null, "w:val")
                                ?: parser.getAttributeValue(null, "val") ?: ""
                            if (v.startsWith("Heading", true) || v.equals("Title", true)) {
                                isHeading = true
                            }
                        }
                        "t" -> inText = true
                        "tab" -> sb.append("\t")
                        "br" -> sb.append("\n")
                    }
                }
                XmlPullParser.TEXT -> if (inText) {
                    if (paragraphStart && isHeading) {
                        sb.append("## ")
                    }
                    paragraphStart = false
                    sb.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name.substringAfter(':')) {
                        "t" -> inText = false
                        "p" -> sb.append("\n\n")
                        "tc" -> sb.append("  |  ")
                        "tr" -> sb.append("\n")
                    }
                }
            }
            event = parser.next()
        }
        return ParsedDocument.TextDoc(
            content = sb.toString().trim(),
            extension = "docx",
            isMarkdown = true,
            isDocx = true,
            formatNote = "Word document (saves back as .docx or exports to PDF)"
        )
    }

    private fun parseOdt(file: File): ParsedDocument.TextDoc {
        val entries = readZipEntries(file, setOf("content.xml"))
        val xmlBytes = entries["content.xml"] ?: return ParsedDocument.TextDoc("", "odt")
        val sb = StringBuilder()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var inPara = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name.substringAfter(':')
                    if (name == "h") { sb.append("## "); inPara = true }
                    if (name == "p") inPara = true
                }
                XmlPullParser.TEXT -> if (inPara) sb.append(parser.text)
                XmlPullParser.END_TAG -> {
                    val name = parser.name.substringAfter(':')
                    if (name == "p" || name == "h") {
                        sb.append("\n\n")
                        inPara = false
                    }
                }
            }
            event = parser.next()
        }
        return ParsedDocument.TextDoc(
            content = sb.toString().trim(),
            extension = "odt",
            isMarkdown = true,
            formatNote = "OpenDocument text (exports as .docx, .txt, or PDF)"
        )
    }

    private fun parseRtf(file: File): ParsedDocument.TextDoc {
        val raw = file.readText(Charsets.UTF_8)
        val cleaned = raw
            .replace(Regex("\\\\par[d]?\\b"), "\n")
            .replace(Regex("\\\\line\\b"), "\n")
            .replace(Regex("\\\\tab\\b"), "\t")
            .replace(Regex("\\{\\\\[^{}]+\\}"), "")
            .replace(Regex("\\\\[a-zA-Z]+-?\\d* ?"), "")
            .replace("{", "")
            .replace("}", "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
        return ParsedDocument.TextDoc(
            content = cleaned,
            extension = "rtf",
            formatNote = "Rich Text preview (editable & exportable)"
        )
    }

    private fun parseCsv(file: File, delimiter: Char): ParsedDocument.SpreadsheetDoc {
        val lines = file.readLines(Charsets.UTF_8).filter { it.isNotBlank() }
        val rows = lines.map { parseCsvLine(it, delimiter) }
        val normalizedRows = normalizeGrid(rows)
        return ParsedDocument.SpreadsheetDoc(
            sheets = listOf(SpreadsheetSheet(file.nameWithoutExtension.ifBlank { "Sheet1" }, normalizedRows)),
            isXlsx = false,
            delimiter = delimiter
        )
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else inQuotes = !inQuotes
                }
                c == delimiter && !inQuotes -> {
                    result.add(cur.toString().trim())
                    cur.clear()
                }
                else -> cur.append(c)
            }
            i++
        }
        result.add(cur.toString().trim())
        return result
    }

    private fun parseXlsx(file: File): ParsedDocument.SpreadsheetDoc {
        val allEntries = readAllZipEntriesMatching(file) { name ->
            name == "xl/sharedStrings.xml" ||
                name == "xl/workbook.xml" ||
                (name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml"))
        }
        val sharedStrings = allEntries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) }.orEmpty()
        val sheetNames = allEntries["xl/workbook.xml"]?.let { parseWorkbookSheetNames(it) }.orEmpty()

        val sheetEntries = allEntries.entries
            .filter { it.key.startsWith("xl/worksheets/sheet") && it.key.endsWith(".xml") }
            .sortedBy { it.key.removePrefix("xl/worksheets/sheet").removeSuffix(".xml").toIntOrNull() ?: 99 }

        val sheets = sheetEntries.mapIndexed { idx, entry ->
            val rows = parseWorksheetRows(entry.value, sharedStrings)
            val name = sheetNames.getOrNull(idx) ?: "Sheet ${idx + 1}"
            SpreadsheetSheet(name = name, rows = normalizeGrid(rows))
        }.ifEmpty {
            listOf(SpreadsheetSheet("Sheet 1", listOf(listOf(""))))
        }
        return ParsedDocument.SpreadsheetDoc(sheets = sheets, isXlsx = true)
    }

    private fun parseOds(file: File): ParsedDocument.SpreadsheetDoc {
        val entries = readZipEntries(file, setOf("content.xml"))
        val xmlBytes = entries["content.xml"]
            ?: return ParsedDocument.SpreadsheetDoc(listOf(SpreadsheetSheet("Sheet 1", listOf(listOf("")))), false)
        val sheets = mutableListOf<SpreadsheetSheet>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var currentSheetName = "Sheet 1"
        var currentRows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        var inText = false
        val cellText = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name.substringAfter(':')) {
                    "table" -> {
                        currentSheetName = parser.getAttributeValue(null, "table:name")
                            ?: "Sheet ${sheets.size + 1}"
                        currentRows = mutableListOf()
                    }
                    "table-row" -> currentRow = mutableListOf()
                    "table-cell" -> cellText.clear()
                    "p" -> inText = true
                }
                XmlPullParser.TEXT -> if (inText) cellText.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name.substringAfter(':')) {
                    "p" -> inText = false
                    "table-cell" -> currentRow.add(cellText.toString().trim())
                    "table-row" -> if (currentRow.any { it.isNotBlank() }) currentRows.add(currentRow.toList())
                    "table" -> if (currentRows.isNotEmpty()) {
                        sheets.add(SpreadsheetSheet(currentSheetName, normalizeGrid(currentRows)))
                    }
                }
            }
            event = parser.next()
        }
        return ParsedDocument.SpreadsheetDoc(
            sheets = sheets.ifEmpty { listOf(SpreadsheetSheet("Sheet 1", listOf(listOf("")))) },
            isXlsx = false
        )
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var inSi = false
        var inT = false
        val sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name.substringAfter(':')) {
                    "si" -> { inSi = true; sb.clear() }
                    "t" -> if (inSi) inT = true
                }
                XmlPullParser.TEXT -> if (inT) sb.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name.substringAfter(':')) {
                    "t" -> inT = false
                    "si" -> { list.add(sb.toString()); inSi = false }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorkbookSheetNames(bytes: ByteArray): List<String> {
        val names = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name.substringAfter(':') == "sheet") {
                val n = parser.getAttributeValue(null, "name")
                if (!n.isNullOrBlank()) names.add(n)
            }
            event = parser.next()
        }
        return names
    }

    private fun parseWorksheetRows(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var curRow = mutableMapOf<Int, String>()
        var cellType = ""
        var colIdx = 0
        var inValue = false
        val valBuf = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name.substringAfter(':')) {
                    "row" -> { curRow = mutableMapOf(); colIdx = 0 }
                    "c" -> {
                        cellType = parser.getAttributeValue(null, "t") ?: ""
                        val ref = parser.getAttributeValue(null, "r") ?: ""
                        colIdx = excelColIndex(ref).takeIf { it >= 0 } ?: colIdx
                        valBuf.clear()
                    }
                    "v", "t" -> inValue = true
                }
                XmlPullParser.TEXT -> if (inValue) valBuf.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name.substringAfter(':')) {
                    "v", "t" -> inValue = false
                    "c" -> {
                        val raw = valBuf.toString().trim()
                        val resolved = if (cellType == "s") {
                            raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                        } else raw
                        curRow[colIdx] = resolved
                        colIdx++
                    }
                    "row" -> {
                        if (curRow.isNotEmpty()) {
                            val maxCol = (curRow.keys.maxOrNull() ?: 0).coerceAtMost(40)
                            val rowList = (0..maxCol).map { curRow[it].orEmpty() }
                            rows.add(rowList)
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun excelColIndex(ref: String): Int {
        val letters = ref.takeWhile { it.isLetter() }.uppercase(Locale.US)
        if (letters.isEmpty()) return -1
        var idx = 0
        for (ch in letters) {
            idx = idx * 26 + (ch - 'A' + 1)
        }
        return idx - 1
    }

    private fun normalizeGrid(rows: List<List<String>>): List<List<String>> {
        if (rows.isEmpty()) return listOf(listOf("", "", ""), listOf("", "", ""))
        val maxCols = rows.maxOf { it.size }.coerceIn(1, 30)
        return rows.map { r ->
            if (r.size >= maxCols) r.take(maxCols)
            else r + List(maxCols - r.size) { "" }
        }
    }

    private fun parsePptx(file: File): ParsedDocument.SlideDeckDoc {
        val allEntries = readAllZipEntriesMatching(file) { name ->
            (name.startsWith("ppt/slides/slide") && name.endsWith(".xml")) ||
                (name.startsWith("ppt/notesSlides/notesSlide") && name.endsWith(".xml"))
        }
        val slideEntries = allEntries.entries
            .filter { it.key.startsWith("ppt/slides/slide") && it.key.endsWith(".xml") }
            .sortedBy { it.key.removePrefix("ppt/slides/slide").removeSuffix(".xml").toIntOrNull() ?: 99 }

        val slides = slideEntries.mapIndexed { idx, entry ->
            val slideNum = entry.key.removePrefix("ppt/slides/slide").removeSuffix(".xml")
            val paras = extractDrawingXmlParagraphs(entry.value)
            val notesBytes = allEntries["ppt/notesSlides/notesSlide$slideNum.xml"]
            val notes = notesBytes?.let { extractDrawingXmlParagraphs(it).joinToString("\n") }.orEmpty()
            val title = paras.firstOrNull().orEmpty().ifBlank { "Slide ${idx + 1}" }
            val body = if (paras.size > 1) paras.drop(1) else emptyList()
            SlidePage(index = idx, title = title, bodyLines = body, speakerNotes = notes)
        }.ifEmpty {
            listOf(SlidePage(0, "Empty Presentation", listOf("No readable text found in slides.")))
        }
        return ParsedDocument.SlideDeckDoc(slides)
    }

    private fun extractDrawingXmlParagraphs(bytes: ByteArray): List<String> {
        val paras = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var inText = false
        val sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name.substringAfter(':')) {
                    "p" -> sb.clear()
                    "t" -> inText = true
                }
                XmlPullParser.TEXT -> if (inText) sb.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name.substringAfter(':')) {
                    "t" -> inText = false
                    "p" -> {
                        val line = sb.toString().trim()
                        if (line.isNotEmpty()) paras.add(line)
                    }
                }
            }
            event = parser.next()
        }
        return paras
    }

    private fun parseEpub(file: File): ParsedDocument.BookDoc {
        val htmlEntries = readAllZipEntriesMatching(file) { name ->
            val lower = name.lowercase(Locale.US)
            lower.endsWith(".xhtml") || lower.endsWith(".html") || lower.endsWith(".htm")
        }.entries.sortedBy { it.key }

        val chapters = htmlEntries.mapIndexedNotNull { idx, entry ->
            val raw = String(entry.value, Charsets.UTF_8)
            val title = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(raw)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                .ifBlank { "Chapter ${idx + 1}" }
            val text = stripHtml(raw)
            if (text.length < 10) null else BookChapter(title, text)
        }.ifEmpty {
            listOf(BookChapter("Content", "No readable chapters were found in this EPUB."))
        }
        return ParsedDocument.BookDoc(title = file.nameWithoutExtension, chapters = chapters)
    }

    fun stripHtml(raw: String): String {
        return raw
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<(br|p|div|li|h[1-6]|tr)[^>]*>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    // ─────────────────── UNIVERSAL DOCUMENT WRITING ───────────────────

    suspend fun saveTextFile(filePath: String, content: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            File(filePath).writeText(content, Charsets.UTF_8)
            true
        }.getOrDefault(false)
    }

    suspend fun saveCsvFile(filePath: String, rows: List<List<String>>, delimiter: Char = ','): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val text = rows.joinToString("\n") { row ->
                    row.joinToString(delimiter.toString()) { cell ->
                        if (cell.contains(delimiter) || cell.contains('"') || cell.contains('\n')) {
                            "\"${cell.replace("\"", "\"\"")}\""
                        } else cell
                    }
                }
                File(filePath).writeText(text, Charsets.UTF_8)
                true
            }.getOrDefault(false)
        }

    suspend fun writeMinimalDocx(outputFile: File, content: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val contentTypes = """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
                </Types>
            """.trimIndent()
            val rels = """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
                </Relationships>
            """.trimIndent()
            val paragraphsXml = content.split("\n").joinToString("") { line ->
                val isHeading = line.startsWith("# ") || line.startsWith("## ")
                val clean = line.removePrefix("## ").removePrefix("# ")
                val escaped = escapeXml(clean)
                if (isHeading) {
                    "<w:p><w:pPr><w:pStyle w:val=\"Heading1\"/></w:pPr><w:r><w:rPr><w:b/></w:rPr><w:t xml:space=\"preserve\">$escaped</w:t></w:r></w:p>"
                } else {
                    "<w:p><w:r><w:t xml:space=\"preserve\">$escaped</w:t></w:r></w:p>"
                }
            }
            val documentXml = """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                  <w:body>$paragraphsXml<w:sectPr/></w:body>
                </w:document>
            """.trimIndent()

            ZipOutputStream(FileOutputStream(outputFile)).use { zip ->
                writeZipEntry(zip, "[Content_Types].xml", contentTypes)
                writeZipEntry(zip, "_rels/.rels", rels)
                writeZipEntry(zip, "word/document.xml", documentXml)
            }
            true
        }.getOrDefault(false)
    }

    suspend fun writeMinimalXlsx(outputFile: File, sheets: List<SpreadsheetSheet>): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeSheets = sheets.ifEmpty { listOf(SpreadsheetSheet("Sheet1", listOf(listOf("")))) }
                val contentTypes = buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
                    append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
                    append("""<Default Extension="xml" ContentType="application/xml"/>""")
                    append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
                    safeSheets.forEachIndexed { idx, _ ->
                        append("""<Override PartName="/xl/worksheets/sheet${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
                    }
                    append("</Types>")
                }
                val rootRels = """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                    </Relationships>
                """.trimIndent()
                val wbRels = buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                    safeSheets.forEachIndexed { idx, _ ->
                        append("""<Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${idx + 1}.xml"/>""")
                    }
                    append("</Relationships>")
                }
                val workbookXml = buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
                    safeSheets.forEachIndexed { idx, sheet ->
                        append("""<sheet name="${escapeXml(sheet.name.take(30))}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
                    }
                    append("</sheets></workbook>")
                }

                ZipOutputStream(FileOutputStream(outputFile)).use { zip ->
                    writeZipEntry(zip, "[Content_Types].xml", contentTypes)
                    writeZipEntry(zip, "_rels/.rels", rootRels)
                    writeZipEntry(zip, "xl/_rels/workbook.xml.rels", wbRels)
                    writeZipEntry(zip, "xl/workbook.xml", workbookXml)
                    safeSheets.forEachIndexed { idx, sheet ->
                        val sheetXml = buildString {
                            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                            sheet.rows.forEachIndexed { rIdx, row ->
                                append("""<row r="${rIdx + 1}">""")
                                row.forEachIndexed { cIdx, cell ->
                                    if (cell.isNotEmpty()) {
                                        val ref = "${colLetter(cIdx)}${rIdx + 1}"
                                        val num = cell.toDoubleOrNull()
                                        if (num != null && !cell.startsWith("0")) {
                                            append("""<c r="$ref"><v>$cell</v></c>""")
                                        } else {
                                            append("""<c r="$ref" t="inlineStr"><is><t>${escapeXml(cell)}</t></is></c>""")
                                        }
                                    }
                                }
                                append("</row>")
                            }
                            append("</sheetData></worksheet>")
                        }
                        writeZipEntry(zip, "xl/worksheets/sheet${idx + 1}.xml", sheetXml)
                    }
                }
                true
            }.getOrDefault(false)
        }

    private fun colLetter(index: Int): String {
        var i = index
        val sb = StringBuilder()
        while (i >= 0) {
            sb.insert(0, ('A' + (i % 26)))
            i = (i / 26) - 1
        }
        return sb.toString()
    }

    private fun escapeXml(s: String): String =
        s.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun readZipEntries(file: File, wanted: Set<String>): Map<String, ByteArray> =
        readAllZipEntriesMatching(file) { it in wanted }

    private fun readAllZipEntriesMatching(
        file: File,
        predicate: (String) -> Boolean
    ): Map<String, ByteArray> {
        val result = mutableMapOf<String, ByteArray>()
        ZipInputStream(FileInputStream(file)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && predicate(entry.name)) {
                    val out = ByteArrayOutputStream()
                    zip.copyTo(out)
                    result[entry.name] = out.toByteArray()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return result
    }
}
