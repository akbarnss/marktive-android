package com.aqzey.marktive.data.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.aqzey.marktive.data.model.AppSettings
import com.aqzey.marktive.data.model.PhotoRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ExportService(private val context: Context) {

    suspend fun exportCsv(
        photos: List<PhotoRecord>,
        outputUri: Uri,
        settings: AppSettings
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val out: OutputStream = context.contentResolver.openOutputStream(outputUri)
                ?: throw IllegalStateException("Cannot open destination URI")
            out.bufferedWriter().use { writer ->
                writer.appendLine(
                    "id,file_name,source_type,integrity_status,captured_utc_ms,timezone,time_source," +
                        "latitude,longitude,accuracy_m,altitude_m,address,activity_title,organization,officer,notes,sha256"
                )
                for (p in photos) {
                    val row = listOf(
                        p.id,
                        p.fileName,
                        p.sourceType.name,
                        p.integrityStatus.name,
                        p.capturedAtUtcMillis.toString(),
                        p.timezoneId,
                        p.timeSource.name,
                        p.latitude?.toString().orEmpty(),
                        p.longitude?.toString().orEmpty(),
                        p.accuracyMeters?.toString().orEmpty(),
                        p.altitudeMeters?.toString().orEmpty(),
                        p.addressLine,
                        p.activityTitle,
                        p.organizationName,
                        p.officerName,
                        p.notes,
                        p.sha256Hash
                    ).joinToString(",") { cell -> "\"${cell.replace("\"", "\"\"")}\"" }
                    writer.appendLine(row)
                }
            }
            photos.size
        }
    }

    suspend fun exportZip(
        photos: List<PhotoRecord>,
        outputUri: Uri,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val out = context.contentResolver.openOutputStream(outputUri)
                ?: throw IllegalStateException("Cannot open destination URI")
            var exported = 0
            ZipOutputStream(out.buffered()).use { zip ->
                val buffer = ByteArray(16 * 1024)
                photos.forEachIndexed { index, photo ->
                    val file = File(photo.internalFilePath)
                    if (file.exists()) {
                        zip.putNextEntry(ZipEntry(photo.fileName))
                        file.inputStream().use { input ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                zip.write(buffer, 0, read)
                            }
                        }
                        zip.closeEntry()
                        exported++
                    }
                    onProgress(index + 1, photos.size)
                }
            }
            exported
        }
    }

    suspend fun exportPdfReport(
        photos: List<PhotoRecord>,
        outputUri: Uri,
        settings: AppSettings,
        reportTitle: String,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val out = context.contentResolver.openOutputStream(outputUri)
                ?: throw IllegalStateException("Cannot open destination URI")
            val pdf = PdfDocument()
            // A4 at 72 dpi: 595 x 842
            val pageW = 595
            val pageH = 842
            val margin = 36f

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 18f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#334155")
                textSize = 10.5f
                typeface = Typeface.SANS_SERIF
            }
            val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2563EB")
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }

            photos.forEachIndexed { index, photo ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create()
                val page = pdf.startPage(pageInfo)
                val canvas = page.canvas

                canvas.drawText(reportTitle.ifBlank { "Marktive Documentation Report" }, margin, margin + 16f, titlePaint)
                canvas.drawText(
                    "Item ${index + 1} of ${photos.size}  |  ID: ${photo.id}",
                    margin,
                    margin + 34f,
                    labelPaint
                )

                val photoTop = margin + 48f
                val maxPhotoH = 420f
                val maxPhotoW = pageW - margin * 2

                decodeSampledBitmap(photo.internalFilePath, 1000, 1000)?.let { bmp ->
                    val scale = minOf(maxPhotoW / bmp.width, maxPhotoH / bmp.height)
                    val drawW = bmp.width * scale
                    val drawH = bmp.height * scale
                    val left = margin + (maxPhotoW - drawW) / 2f
                    val destRect = android.graphics.RectF(left, photoTop, left + drawW, photoTop + drawH)
                    canvas.drawBitmap(bmp, null, destRect, null)
                    bmp.recycle()
                }

                val metaText = buildString {
                    val dateStr = Formatters.formatDate(photo.capturedAtUtcMillis, photo.timezoneId, settings.dateFormat, Locale.getDefault())
                    val timeStr = Formatters.formatTime(photo.capturedAtUtcMillis, photo.timezoneId, settings.timeFormat, Locale.getDefault())
                    appendLine("Activity: ${photo.activityTitle.ifBlank { "-" }}")
                    appendLine("Organization: ${photo.organizationName.ifBlank { "-" }}")
                    appendLine("Officer: ${photo.officerName.ifBlank { "-" }}")
                    appendLine("Date & Time: $dateStr $timeStr (${photo.timezoneId})")
                    appendLine("Time Source: ${photo.timeSource.name}")
                    val coords = Formatters.formatCoordinates(photo.latitude, photo.longitude, settings.coordinateFormat)
                    appendLine("Coordinates: ${coords.ifBlank { "Location Unavailable" }}")
                    appendLine("Address: ${photo.addressLine.ifBlank { "-" }}")
                    appendLine("Source: ${photo.sourceType.name}  |  Status: ${photo.integrityStatus.name}")
                    appendLine("Notes: ${photo.notes.ifBlank { "-" }}")
                    append("SHA-256: ${photo.sha256Hash}")
                }

                val layout = StaticLayout.Builder.obtain(
                    metaText, 0, metaText.length, metaPaint, (pageW - margin * 2).toInt()
                ).setLineSpacing(3f, 1.15f).build()

                canvas.save()
                canvas.translate(margin, photoTop + maxPhotoH + 18f)
                layout.draw(canvas)
                canvas.restore()

                pdf.finishPage(page)
                onProgress(index + 1, photos.size)
            }

            out.use { pdf.writeTo(it) }
            pdf.close()
            photos.size
        }
    }

    private fun decodeSampledBitmap(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        var inSampleSize = 1
        while ((opts.outHeight / inSampleSize) > reqHeight || (opts.outWidth / inSampleSize) > reqWidth) {
            inSampleSize *= 2
        }
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { this.inSampleSize = inSampleSize })
    }
}
