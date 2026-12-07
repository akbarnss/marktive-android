package com.aqzey.marktive.data.service

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.aqzey.marktive.data.model.AppSettings
import com.aqzey.marktive.data.model.IntegrityStatus
import com.aqzey.marktive.data.model.LocationSnapshot
import com.aqzey.marktive.data.model.LocationStatus
import com.aqzey.marktive.data.model.PhotoRecord
import com.aqzey.marktive.data.model.PhotoSourceType
import com.aqzey.marktive.data.model.TimeSourceType
import com.aqzey.marktive.data.model.WatermarkTemplate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class PhotoStorageService(private val context: Context) {

    private val internalPhotosDir: File by lazy {
        File(context.filesDir, "photos").apply { mkdirs() }
    }

    suspend fun saveCapturedPhoto(
        rawBitmap: Bitmap,
        exifOrientation: Int,
        isFrontCamera: Boolean,
        template: WatermarkTemplate,
        location: LocationSnapshot,
        timestamp: TimestampSnapshot,
        settings: AppSettings,
        projectId: String?,
        organizationName: String,
        activityTitle: String,
        officerName: String,
        notes: String,
        logoUri: String?
    ): PhotoRecord = withContext(Dispatchers.IO) {
        val photoId = UUID.randomUUID().toString()
        val prepared = WatermarkRenderer.prepareBitmap(
            source = rawBitmap,
            exifOrientation = exifOrientation,
            isFrontCamera = isFrontCamera,
            aspectRatio = settings.aspectRatio,
            maxDimension = settings.photoQuality.maxDimension
        )
        val payload = WatermarkPayload(
            photoId = photoId,
            capturedUtcMillis = timestamp.utcMillis,
            processedUtcMillis = timestamp.utcMillis,
            timezoneId = timestamp.timezoneId,
            timeSource = timestamp.timeSource,
            sourceType = PhotoSourceType.CAPTURED,
            location = location,
            organizationName = organizationName,
            activityTitle = activityTitle,
            officerName = officerName,
            notes = notes,
            logoUri = logoUri ?: template.logoUri
        )
        val watermarked = WatermarkRenderer.renderOntoBitmap(context, prepared, template, payload, settings)
        if (prepared !== rawBitmap) prepared.recycle()

        val integrity = when {
            !location.hasFix -> IntegrityStatus.LOCATION_UNAVAILABLE
            timestamp.timeSource == TimeSourceType.NETWORK_SYNCED -> IntegrityStatus.NETWORK_TIME_SYNCHRONIZED
            else -> IntegrityStatus.CAPTURED_IN_MARKTIVE
        }

        persistBitmapAndBuildRecord(
            bitmap = watermarked,
            photoId = photoId,
            capturedUtcMillis = timestamp.utcMillis,
            processedUtcMillis = timestamp.utcMillis,
            timezoneId = timestamp.timezoneId,
            timeSource = timestamp.timeSource,
            location = location,
            sourceType = PhotoSourceType.CAPTURED,
            integrityStatus = integrity,
            projectId = projectId,
            templateId = template.id,
            activityTitle = activityTitle,
            organizationName = organizationName,
            officerName = officerName,
            notes = notes,
            settings = settings
        )
    }

    suspend fun importAndWatermarkPhoto(
        sourceUri: Uri,
        template: WatermarkTemplate,
        settings: AppSettings,
        projectId: String?,
        organizationName: String,
        activityTitle: String,
        officerName: String,
        notes: String,
        logoUri: String?
    ): Result<PhotoRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val fileDescriptor = context.contentResolver.openFileDescriptor(sourceUri, "r")
                ?: throw IllegalStateException("Unable to open selected image")
            val sizeBytes = fileDescriptor.statSize
            fileDescriptor.close()
            require(sizeBytes <= 35L * 1024L * 1024L) { "Imported file exceeds 35 MB limit" }

            var exifOrientation = ExifInterface.ORIENTATION_NORMAL
            var exifUtcMillis: Long? = null
            var exifLat: Double? = null
            var exifLon: Double? = null

            context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                val exif = ExifInterface(stream)
                exifOrientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)?.let { rawDate ->
                    runCatching {
                        SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).parse(rawDate)?.time
                    }.getOrNull()?.let { exifUtcMillis = it }
                }
                exif.latLong?.let {
                    exifLat = it[0]
                    exifLon = it[1]
                }
            }

            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            }
            val maxDim = maxOf(options.outWidth, options.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > settings.photoQuality.maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: throw IllegalStateException("Failed to decode image")

            val photoId = UUID.randomUUID().toString()
            val nowUtc = System.currentTimeMillis()
            val capturedUtc = exifUtcMillis ?: nowUtc
            val timeSource = if (exifUtcMillis != null) TimeSourceType.EXIF_ORIGINAL else TimeSourceType.IMPORTED_TIME

            val location = if (exifLat != null && exifLon != null) {
                LocationSnapshot(
                    latitude = exifLat,
                    longitude = exifLon,
                    fixTimestampMillis = capturedUtc,
                    provider = "EXIF",
                    status = LocationStatus.READY
                )
            } else {
                LocationSnapshot(status = LocationStatus.UNAVAILABLE)
            }

            val prepared = WatermarkRenderer.prepareBitmap(
                source = rawBitmap,
                exifOrientation = exifOrientation,
                isFrontCamera = false,
                aspectRatio = settings.aspectRatio,
                maxDimension = settings.photoQuality.maxDimension
            )

            val payload = WatermarkPayload(
                photoId = photoId,
                capturedUtcMillis = capturedUtc,
                processedUtcMillis = nowUtc,
                timezoneId = TimeZone.getDefault().id,
                timeSource = timeSource,
                sourceType = PhotoSourceType.IMPORTED,
                location = location,
                organizationName = organizationName,
                activityTitle = activityTitle,
                officerName = officerName,
                notes = notes,
                logoUri = logoUri ?: template.logoUri
            )
            val watermarked = WatermarkRenderer.renderOntoBitmap(context, prepared, template, payload, settings)
            if (prepared !== rawBitmap) prepared.recycle()
            if (rawBitmap !== watermarked) rawBitmap.recycle()

            persistBitmapAndBuildRecord(
                bitmap = watermarked,
                photoId = photoId,
                capturedUtcMillis = capturedUtc,
                processedUtcMillis = nowUtc,
                timezoneId = TimeZone.getDefault().id,
                timeSource = timeSource,
                location = location,
                sourceType = PhotoSourceType.IMPORTED,
                integrityStatus = IntegrityStatus.IMPORTED_PHOTO,
                projectId = projectId,
                templateId = template.id,
                activityTitle = activityTitle,
                organizationName = organizationName,
                officerName = officerName,
                notes = notes,
                settings = settings
            )
        }
    }

    private fun persistBitmapAndBuildRecord(
        bitmap: Bitmap,
        photoId: String,
        capturedUtcMillis: Long,
        processedUtcMillis: Long,
        timezoneId: String,
        timeSource: TimeSourceType,
        location: LocationSnapshot,
        sourceType: PhotoSourceType,
        integrityStatus: IntegrityStatus,
        projectId: String?,
        templateId: String,
        activityTitle: String,
        organizationName: String,
        officerName: String,
        notes: String,
        settings: AppSettings
    ): PhotoRecord {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(capturedUtcMillis))
        val prefix = if (sourceType == PhotoSourceType.IMPORTED) "Marktive_IMP" else "Marktive"
        val fileName = "${prefix}_${stamp}_${photoId.take(6)}.${settings.storageFormat.extension}"

        val baos = ByteArrayOutputStream()
        val compressFormat = when (settings.storageFormat) {
            com.aqzey.marktive.data.model.StorageFormat.JPEG -> Bitmap.CompressFormat.JPEG
            com.aqzey.marktive.data.model.StorageFormat.PNG -> Bitmap.CompressFormat.PNG
        }
        bitmap.compress(compressFormat, settings.photoQuality.jpegQuality, baos)
        val finalBytes = baos.toByteArray()
        val sha256 = Formatters.sha256Hex(finalBytes)

        val internalFile = File(internalPhotosDir, fileName)
        internalFile.writeBytes(finalBytes)

        val mediaUri = saveToMediaStore(fileName, settings.storageFormat.mimeType, finalBytes)
            ?: FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", internalFile)

        val width = bitmap.width
        val height = bitmap.height
        bitmap.recycle()

        return PhotoRecord(
            id = photoId,
            fileName = fileName,
            mediaStoreUri = mediaUri.toString(),
            internalFilePath = internalFile.absolutePath,
            capturedAtUtcMillis = capturedUtcMillis,
            processedAtUtcMillis = processedUtcMillis,
            timezoneId = timezoneId,
            timeSource = timeSource,
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = location.accuracyMeters,
            altitudeMeters = location.altitudeMeters,
            compassDegrees = location.compassDegrees,
            locationAgeMillis = location.ageMillis(capturedUtcMillis),
            addressLine = location.addressLine,
            village = location.village,
            district = location.district,
            city = location.city,
            province = location.province,
            country = location.country,
            postalCode = location.postalCode,
            sourceType = sourceType,
            integrityStatus = integrityStatus,
            sha256Hash = sha256,
            projectId = projectId,
            templateId = templateId,
            activityTitle = activityTitle,
            organizationName = organizationName,
            officerName = officerName,
            notes = notes,
            fileSizeBytes = finalBytes.size.toLong(),
            width = width,
            height = height
        )
    }

    private fun saveToMediaStore(fileName: String, mimeType: String, bytes: ByteArray): Uri? {
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Marktive")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }.getOrNull()
    }

    suspend fun verifyIntegrity(record: PhotoRecord): Boolean = withContext(Dispatchers.IO) {
        val file = File(record.internalFilePath)
        if (!file.exists()) return@withContext false
        val currentHash = Formatters.sha256Hex(file.readBytes())
        currentHash == record.sha256Hash
    }

    fun getShareUri(record: PhotoRecord): Uri {
        val file = File(record.internalFilePath)
        return if (file.exists()) {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } else {
            Uri.parse(record.mediaStoreUri)
        }
    }

    fun deleteFiles(record: PhotoRecord) {
        runCatching { File(record.internalFilePath).delete() }
        runCatching { context.contentResolver.delete(Uri.parse(record.mediaStoreUri), null, null) }
    }
}
