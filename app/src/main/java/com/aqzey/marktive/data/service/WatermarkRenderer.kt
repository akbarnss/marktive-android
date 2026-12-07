package com.aqzey.marktive.data.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.aqzey.marktive.data.model.AppSettings
import com.aqzey.marktive.data.model.AspectRatioOption
import com.aqzey.marktive.data.model.LocationSnapshot
import com.aqzey.marktive.data.model.PhotoSourceType
import com.aqzey.marktive.data.model.TimeSourceType
import com.aqzey.marktive.data.model.WatermarkFontFamily
import com.aqzey.marktive.data.model.WatermarkStyleKind
import com.aqzey.marktive.data.model.WatermarkTemplate
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

data class WatermarkPayload(
    val photoId: String,
    val capturedUtcMillis: Long,
    val processedUtcMillis: Long,
    val timezoneId: String,
    val timeSource: TimeSourceType,
    val sourceType: PhotoSourceType,
    val location: LocationSnapshot,
    val organizationName: String,
    val activityTitle: String,
    val officerName: String,
    val notes: String,
    val logoUri: String?
)

object WatermarkRenderer {

    fun prepareBitmap(
        source: Bitmap,
        exifOrientation: Int,
        isFrontCamera: Boolean,
        aspectRatio: AspectRatioOption,
        maxDimension: Int
    ): Bitmap {
        val matrix = Matrix()
        when (exifOrientation) {
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            androidx.exifinterface.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        }
        if (isFrontCamera) {
            matrix.postScale(-1f, 1f)
        }

        val oriented = if (!matrix.isIdentity) {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        } else {
            source
        }

        val targetRatio = aspectRatio.widthRatio.toFloat() / aspectRatio.heightRatio.toFloat()
        val currentRatio = oriented.width.toFloat() / oriented.height.toFloat()
        val (cropW, cropH) = if (currentRatio > targetRatio) {
            (oriented.height * targetRatio).roundToInt() to oriented.height
        } else {
            oriented.width to (oriented.width / targetRatio).roundToInt()
        }
        val cropX = ((oriented.width - cropW) / 2).coerceAtLeast(0)
        val cropY = ((oriented.height - cropH) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(oriented, cropX, cropY, cropW.coerceAtLeast(1), cropH.coerceAtLeast(1))
        if (oriented !== source && oriented !== cropped) oriented.recycle()

        val maxSide = maxOf(cropped.width, cropped.height)
        return if (maxSide > maxDimension) {
            val scale = maxDimension.toFloat() / maxSide.toFloat()
            val scaled = Bitmap.createScaledBitmap(
                cropped,
                (cropped.width * scale).roundToInt().coerceAtLeast(1),
                (cropped.height * scale).roundToInt().coerceAtLeast(1),
                true
            )
            if (cropped !== source) cropped.recycle()
            scaled
        } else {
            cropped
        }
    }

    fun renderOntoBitmap(
        context: Context,
        baseBitmap: Bitmap,
        template: WatermarkTemplate,
        payload: WatermarkPayload,
        settings: AppSettings,
        locale: Locale = Locale.getDefault()
    ): Bitmap {
        val result = baseBitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        drawWatermark(context, canvas, result.width.toFloat(), result.height.toFloat(), template, payload, settings, locale)
        return result
    }

    fun drawWatermark(
        context: Context,
        canvas: Canvas,
        canvasWidth: Float,
        canvasHeight: Float,
        template: WatermarkTemplate,
        payload: WatermarkPayload,
        settings: AppSettings,
        locale: Locale = Locale.getDefault()
    ) {
        val unit = min(canvasWidth, canvasHeight) / 1000f
        val scale = template.scale.coerceIn(0.6f, 1.5f)
        val pad = 22f * unit * scale
        val spacing = template.itemSpacingDp * 2.2f * unit * scale

        val boxWidth = (canvasWidth * template.widthFraction.coerceIn(0.45f, 0.96f))
        val textColor = parseColorSafe(template.textColorHex, Color.WHITE)
        val accentColor = parseColorSafe(template.accentColorHex, Color.parseColor("#F59E0B"))
        val bgBaseColor = parseColorSafe(template.backgroundColorHex, Color.parseColor("#0F172A"))
        val bgAlpha = (template.opacity.coerceIn(0f, 1f) * 255).roundToInt()
        val bgColor = Color.argb(bgAlpha, Color.red(bgBaseColor), Color.green(bgBaseColor), Color.blue(bgBaseColor))

        val typeface = when (template.fontFamily) {
            WatermarkFontFamily.SANS -> Typeface.SANS_SERIF
            WatermarkFontFamily.SERIF -> Typeface.SERIF
            WatermarkFontFamily.MONOSPACE -> Typeface.MONOSPACE
        }

        val timeText = Formatters.formatTime(payload.capturedUtcMillis, payload.timezoneId, settings.timeFormat, locale)
        val dateText = Formatters.formatDate(payload.capturedUtcMillis, payload.timezoneId, settings.dateFormat, locale)
        val tzShort = Formatters.formatTimezoneShort(payload.capturedUtcMillis, payload.timezoneId)

        val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = when (template.styleKind) {
                WatermarkStyleKind.MINIMAL_CORNER -> 34f * unit * scale
                WatermarkStyleKind.GOVERNMENT_OFFICIAL -> 40f * unit * scale
                else -> 48f * unit * scale
            }
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
        }

        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 22f * unit * scale
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
        }

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 20f * unit * scale
            this.typeface = typeface
        }

        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, Color.red(textColor), Color.green(textColor), Color.blue(textColor))
            textSize = 17f * unit * scale
            this.typeface = typeface
        }

        val qrSize = if (template.showQrCode) (96f * unit * scale).roundToInt().coerceAtLeast(36) else 0
        val logoSize = if (template.showLogo && !payload.logoUri.isNullOrBlank()) (64f * unit * scale).roundToInt().coerceAtLeast(24) else 0
        val rightReserved = (if (qrSize > 0) qrSize + pad else 0f) + (if (logoSize > 0) logoSize + pad * 0.6f else 0f)
        val textContentWidth = (boxWidth - pad * 2f - rightReserved).roundToInt().coerceAtLeast(120)

        val lines = buildList {
            if (payload.sourceType == PhotoSourceType.IMPORTED) {
                add("IMPORTED PHOTO / FOTO IMPOR" to headerPaint)
            }
            val org = payload.organizationName.ifBlank { template.organizationName }
            if (template.showOrganization && org.isNotBlank()) {
                add(org.uppercase(locale) to headerPaint)
            }
            val activity = payload.activityTitle.ifBlank { template.activityName }
            if (template.showActivity && activity.isNotBlank()) {
                add(activity to bodyPaint)
            }
            if (template.showCoordinates) {
                val coords = Formatters.formatCoordinates(
                    payload.location.latitude,
                    payload.location.longitude,
                    settings.coordinateFormat
                )
                if (coords.isNotBlank()) {
                    val acc = payload.location.accuracyMeters?.let { " (±${it.roundToInt()}m)" }.orEmpty()
                    add("GPS: $coords$acc" to bodyPaint)
                } else {
                    add("GPS: Location Unavailable" to subPaint)
                }
            }
            if (template.showAltitude || template.showCompass) {
                val parts = buildList {
                    if (template.showAltitude && payload.location.altitudeMeters != null) {
                        add("Alt: ${payload.location.altitudeMeters.roundToInt()}m")
                    }
                    if (template.showCompass && payload.location.compassDegrees != null) {
                        add("Dir: ${Formatters.formatCompass(payload.location.compassDegrees)}")
                    }
                }
                if (parts.isNotEmpty()) add(parts.joinToString("  |  ") to subPaint)
            }
            if (template.showAddress && payload.location.addressLine.isNotBlank()) {
                add(payload.location.addressLine to subPaint)
            }
            val officer = payload.officerName.ifBlank { template.officerName }
            if (template.showOfficer && officer.isNotBlank()) {
                add("Officer: $officer" to subPaint)
            }
            val notes = payload.notes.ifBlank { template.notes }
            if (template.showNotes && notes.isNotBlank()) {
                add("Note: $notes" to subPaint)
            }
            val sourceTag = when (payload.timeSource) {
                TimeSourceType.NETWORK_SYNCED -> "Network Time Synced"
                TimeSourceType.DEVICE_ONLY -> "Device Time Only"
                TimeSourceType.EXIF_ORIGINAL -> "EXIF Original Time"
                TimeSourceType.IMPORTED_TIME -> "Imported Time"
            }
            add("ID: ${payload.photoId.take(8)}  |  $sourceTag" to subPaint)
        }

        val layouts = lines.map { (text, paint) ->
            StaticLayout.Builder.obtain(text, 0, text.length, paint, textContentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f * unit, 1.05f)
                .build()
        }

        val timeRowHeight = if (template.showTimestamp || template.showDate) {
            timePaint.fontMetrics.let { it.descent - it.ascent } + spacing
        } else 0f

        val bodyHeight = layouts.sumOf { it.height } + (layouts.size * spacing).toInt()
        val totalHeight = maxOf(
            pad * 2f + timeRowHeight + bodyHeight,
            pad * 2f + maxOf(qrSize.toFloat(), logoSize.toFloat())
        )

        val left = (canvasWidth * template.offsetX).coerceIn(0f, (canvasWidth - boxWidth).coerceAtLeast(0f))
        val top = (canvasHeight * template.offsetY).coerceIn(0f, (canvasHeight - totalHeight).coerceAtLeast(0f))
        val rect = RectF(left, top, left + boxWidth, top + totalHeight)

        val radius = template.borderRadiusDp * 2f * unit
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        // Vertical accent bar on the left edge for structured templates
        if (template.styleKind != WatermarkStyleKind.MINIMAL_CORNER &&
            template.styleKind != WatermarkStyleKind.TRAVEL_JOURNAL
        ) {
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
            val barWidth = 6f * unit * scale
            canvas.drawRoundRect(
                RectF(left + pad * 0.45f, top + pad * 0.6f, left + pad * 0.45f + barWidth, top + totalHeight - pad * 0.6f),
                barWidth / 2f,
                barWidth / 2f,
                accentPaint
            )
        }

        var cursorY = top + pad
        val contentLeft = left + pad + (if (template.styleKind != WatermarkStyleKind.MINIMAL_CORNER) 10f * unit else 0f)

        // Large clock + vertical accent divider + date/timezone beside it
        if (template.showTimestamp || template.showDate) {
            val baseline = cursorY - timePaint.fontMetrics.ascent
            var xOffset = contentLeft
            if (template.showTimestamp) {
                canvas.drawText(timeText, xOffset, baseline, timePaint)
                xOffset += timePaint.measureText(timeText) + 14f * unit * scale
            }
            if (template.showDate) {
                val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    strokeWidth = 3f * unit * scale
                }
                canvas.drawLine(xOffset, cursorY + 4f * unit, xOffset, cursorY + timeRowHeight - spacing - 2f * unit, divPaint)
                xOffset += 12f * unit * scale
                val dateLine = if (template.showTimezone) "$dateText\n$tzShort" else dateText
                val dateLayout = StaticLayout.Builder.obtain(
                    dateLine, 0, dateLine.length, bodyPaint,
                    (textContentWidth - (xOffset - contentLeft).roundToInt()).coerceAtLeast(60)
                ).build()
                canvas.save()
                canvas.translate(xOffset, cursorY + 2f * unit)
                dateLayout.draw(canvas)
                canvas.restore()
            }
            cursorY += timeRowHeight
        }

        for (layout in layouts) {
            canvas.save()
            canvas.translate(contentLeft, cursorY)
            layout.draw(canvas)
            canvas.restore()
            cursorY += layout.height + spacing
        }

        // Right-aligned QR code and optional organization logo
        var rightCursor = left + boxWidth - pad
        if (qrSize > 0) {
            val qrContent = "MARKTIVE|${payload.photoId}|${payload.capturedUtcMillis}|${payload.location.latitude ?: 0.0},${payload.location.longitude ?: 0.0}|${payload.sourceType.name}"
            val qrBitmap = generateQrBitmap(qrContent, qrSize)
            if (qrBitmap != null) {
                rightCursor -= qrSize
                canvas.drawBitmap(qrBitmap, rightCursor, top + pad, null)
                qrBitmap.recycle()
                rightCursor -= pad * 0.5f
            }
        }
        if (logoSize > 0 && !payload.logoUri.isNullOrBlank()) {
            loadLogoBitmap(context, payload.logoUri, logoSize)?.let { logoBmp ->
                rightCursor -= logoSize
                canvas.drawBitmap(logoBmp, rightCursor, top + pad, null)
                logoBmp.recycle()
            }
        }
    }

    private fun generateQrBitmap(content: String, sizePx: Int): Bitmap? {
        return runCatching {
            val hints = mapOf(EncodeHintType.MARGIN to 1)
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }

    private fun loadLogoBitmap(context: Context, uriString: String, targetSize: Int): Bitmap? {
        return runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream) ?: return null
                Bitmap.createScaledBitmap(raw, targetSize, targetSize, true).also {
                    if (it !== raw) raw.recycle()
                }
            }
        }.getOrNull()
    }

    private fun parseColorSafe(hex: String, fallback: Int): Int {
        return runCatching { Color.parseColor(hex) }.getOrDefault(fallback)
    }
}
