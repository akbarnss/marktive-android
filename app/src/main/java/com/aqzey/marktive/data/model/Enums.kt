package com.aqzey.marktive.data.model

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    INDONESIAN("id"),
    ENGLISH("en")
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class TimeFormatMode {
    H24,
    H12
}

enum class DateFormatPattern(val pattern: String, val label: String) {
    DD_MMM_YYYY("dd MMM yyyy", "07 Dec 2026"),
    DD_MM_YYYY("dd/MM/yyyy", "07/12/2026"),
    YYYY_MM_DD("yyyy-MM-dd", "2026-12-07"),
    EEEE_DD_MMMM_YYYY("EEEE, dd MMMM yyyy", "Monday, 07 December 2026")
}

enum class PhotoQuality(val jpegQuality: Int, val maxDimension: Int) {
    HIGH(95, 4096),
    MEDIUM(85, 2560),
    LOW(75, 1600)
}

enum class StorageFormat(val extension: String, val mimeType: String) {
    JPEG("jpg", "image/jpeg"),
    PNG("png", "image/png")
}

enum class AspectRatioOption(val widthRatio: Int, val heightRatio: Int, val label: String) {
    RATIO_4_3(4, 3, "4:3"),
    RATIO_16_9(16, 9, "16:9"),
    RATIO_1_1(1, 1, "1:1")
}

enum class CoordinateFormat {
    DECIMAL,
    DMS
}

enum class FlashOption {
    AUTO,
    ON,
    OFF
}

enum class PhotoSourceType {
    CAPTURED,
    IMPORTED
}

enum class TimeSourceType {
    NETWORK_SYNCED,
    DEVICE_ONLY,
    EXIF_ORIGINAL,
    IMPORTED_TIME
}

enum class IntegrityStatus {
    CAPTURED_IN_MARKTIVE,
    IMPORTED_PHOTO,
    LOCATION_UNAVAILABLE,
    DEVICE_TIME_ONLY,
    NETWORK_TIME_SYNCHRONIZED,
    INTEGRITY_CHECK_FAILED
}

enum class WatermarkFontFamily {
    SANS,
    SERIF,
    MONOSPACE
}

enum class WatermarkStyleKind {
    CLASSIC_SPLIT_BAR,
    MINIMAL_CORNER,
    MAP_CARD,
    GOVERNMENT_OFFICIAL,
    FIELD_INSPECTION,
    ATTENDANCE_BADGE,
    CONSTRUCTION_LOG,
    AGRICULTURE_SURVEY,
    TRAVEL_JOURNAL,
    CUSTOM
}
