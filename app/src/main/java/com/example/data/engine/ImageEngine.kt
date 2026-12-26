package com.example.data.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import com.example.data.model.CropPreset
import com.example.data.model.NormalizedPoint
import com.example.data.model.PhotoEditState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class PhotoInkStroke(
    val points: List<NormalizedPoint>,
    val colorArgb: Long,
    val widthPx: Float = 8f
)

object ImageEngine {

    fun buildColorMatrix(state: PhotoEditState): ColorMatrix {
        val finalMatrix = ColorMatrix()

        // Saturation
        val sat = ColorMatrix().apply { setSaturation(state.saturation.coerceIn(0f, 2f)) }
        finalMatrix.postConcat(sat)

        // Contrast + Exposure
        val c = state.contrast.coerceIn(0.4f, 2f)
        val expOffset = state.exposure.coerceIn(-1f, 1f) * 80f
        val translate = (-0.5f * c + 0.5f) * 255f + expOffset
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        finalMatrix.postConcat(contrastMatrix)

        // Warmth (shifts R up / B down slightly)
        val w = state.warmth.coerceIn(-1f, 1f)
        val warmMatrix = ColorMatrix(
            floatArrayOf(
                1f + w * 0.14f, 0f, 0f, 0f, w * 14f,
                0f, 1f + w * 0.03f, 0f, 0f, 0f,
                0f, 0f, 1f - w * 0.16f, 0f, -w * 14f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        finalMatrix.postConcat(warmMatrix)

        return finalMatrix
    }

    suspend fun renderAndSave(
        sourcePath: String,
        outputFile: File,
        editState: PhotoEditState,
        strokes: List<PhotoInkStroke> = emptyList()
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val original = BitmapFactory.decodeFile(sourcePath) ?: return@withContext false

            // 1. Rotate & Flip
            val matrix = Matrix().apply {
                val sx = if (editState.flipHorizontal) -1f else 1f
                val sy = if (editState.flipVertical) -1f else 1f
                postScale(sx, sy)
                val rot = ((editState.rotationDegrees % 360) + 360) % 360
                if (rot != 0) postRotate(rot.toFloat())
            }
            val transformed = Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, true)
            if (transformed != original) original.recycle()

            // 2. Center crop to preset ratio
            val targetRatio = editState.cropPreset.ratio
            val cropped = if (targetRatio != null && editState.cropPreset != CropPreset.FREE) {
                val curRatio = transformed.width.toFloat() / transformed.height.coerceAtLeast(1)
                val cropW: Int
                val cropH: Int
                if (curRatio > targetRatio) {
                    cropH = transformed.height
                    cropW = (cropH * targetRatio).toInt().coerceIn(1, transformed.width)
                } else {
                    cropW = transformed.width
                    cropH = (cropW / targetRatio).toInt().coerceIn(1, transformed.height)
                }
                val x = (transformed.width - cropW) / 2
                val y = (transformed.height - cropH) / 2
                Bitmap.createBitmap(transformed, x, y, cropW, cropH).also {
                    if (it != transformed) transformed.recycle()
                }
            } else transformed

            // 3. Apply ColorMatrix & freehand ink strokes
            val output = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(buildColorMatrix(editState))
            }
            canvas.drawBitmap(cropped, 0f, 0f, paint)
            cropped.recycle()

            strokes.forEach { stroke ->
                if (stroke.points.size >= 2) {
                    val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = stroke.colorArgb.toInt()
                        style = Paint.Style.STROKE
                        strokeWidth = stroke.widthPx * (output.width / 800f).coerceAtLeast(1f)
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                    val path = Path().apply {
                        moveTo(stroke.points.first().x * output.width, stroke.points.first().y * output.height)
                        for (i in 1 until stroke.points.size) {
                            lineTo(stroke.points[i].x * output.width, stroke.points[i].y * output.height)
                        }
                    }
                    canvas.drawPath(path, inkPaint)
                }
            }

            FileOutputStream(outputFile).use { fos ->
                output.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
            output.recycle()
            true
        }.getOrDefault(false)
    }

    suspend fun saveSignaturePng(
        outputFile: File,
        strokes: List<List<NormalizedPoint>>,
        colorArgb: Long
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val w = 720
            val h = 280
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = colorArgb.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 9f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            strokes.forEach { pts ->
                if (pts.size >= 2) {
                    val path = Path().apply {
                        moveTo(pts.first().x * w, pts.first().y * h)
                        for (i in 1 until pts.size) {
                            lineTo(pts[i].x * w, pts[i].y * h)
                        }
                    }
                    canvas.drawPath(path, paint)
                } else if (pts.size == 1) {
                    canvas.drawCircle(pts.first().x * w, pts.first().y * h, 4.5f, paint)
                }
            }
            FileOutputStream(outputFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            bmp.recycle()
            true
        }.getOrDefault(false)
    }
}
