package com.aqzey.marktive.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "photos")
data class PhotoRecord(
    @PrimaryKey val id: String,
    val fileName: String,
    val mediaStoreUri: String,
    val internalFilePath: String,
    val capturedAtUtcMillis: Long,
    val processedAtUtcMillis: Long,
    val timezoneId: String,
    val timeSource: TimeSourceType,
    val latitude: Double?,
    val longitude: Double?,
    val accuracyMeters: Float?,
    val altitudeMeters: Double?,
    val compassDegrees: Float?,
    val locationAgeMillis: Long?,
    val addressLine: String,
    val village: String,
    val district: String,
    val city: String,
    val province: String,
    val country: String,
    val postalCode: String,
    val sourceType: PhotoSourceType,
    val integrityStatus: IntegrityStatus,
    val sha256Hash: String,
    val projectId: String?,
    val templateId: String,
    val activityTitle: String,
    val organizationName: String,
    val officerName: String,
    val notes: String,
    val fileSizeBytes: Long,
    val width: Int,
    val height: Int
)
