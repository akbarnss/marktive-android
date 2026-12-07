package com.aqzey.marktive.data.model

data class AppSettings(
    val language: AppLanguage = AppLanguage.SYSTEM,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val timeFormat: TimeFormatMode = TimeFormatMode.H24,
    val dateFormat: DateFormatPattern = DateFormatPattern.DD_MMM_YYYY,
    val photoQuality: PhotoQuality = PhotoQuality.HIGH,
    val storageFormat: StorageFormat = StorageFormat.JPEG,
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_4_3,
    val coordinateFormat: CoordinateFormat = CoordinateFormat.DECIMAL,
    val gpsEnabled: Boolean = true,
    val geocodingEnabled: Boolean = true,
    val networkTimeEnabled: Boolean = true,
    val gridEnabled: Boolean = false,
    val defaultTemplateId: String = "tpl_professional_timestamp",
    val activeProjectId: String? = null,
    val onboardingCompleted: Boolean = false
)

data class LocationSnapshot(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val altitudeMeters: Double? = null,
    val compassDegrees: Float? = null,
    val fixTimestampMillis: Long? = null,
    val addressLine: String = "",
    val village: String = "",
    val district: String = "",
    val city: String = "",
    val province: String = "",
    val country: String = "",
    val postalCode: String = "",
    val provider: String = "",
    val status: LocationStatus = LocationStatus.SEARCHING
) {
    val hasFix: Boolean get() = latitude != null && longitude != null
    fun ageMillis(nowMillis: Long): Long? = fixTimestampMillis?.let { (nowMillis - it).coerceAtLeast(0L) }
}

enum class LocationStatus {
    SEARCHING,
    READY,
    PERMISSION_DENIED,
    DISABLED,
    UNAVAILABLE
}
