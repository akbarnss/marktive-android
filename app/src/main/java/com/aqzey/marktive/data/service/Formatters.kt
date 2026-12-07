package com.aqzey.marktive.data.service

import com.aqzey.marktive.data.model.CoordinateFormat
import com.aqzey.marktive.data.model.DateFormatPattern
import com.aqzey.marktive.data.model.TimeFormatMode
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object Formatters {

    fun formatCoordinates(
        latitude: Double?,
        longitude: Double?,
        format: CoordinateFormat
    ): String {
        if (latitude == null || longitude == null) return ""
        return when (format) {
            CoordinateFormat.DECIMAL -> String.format(Locale.US, "%.6f, %.6f", latitude, longitude)
            CoordinateFormat.DMS -> "${toDms(latitude, isLat = true)}  ${toDms(longitude, isLat = false)}"
        }
    }

    private fun toDms(value: Double, isLat: Boolean): String {
        val hemisphere = when {
            isLat && value >= 0 -> "N"
            isLat -> "S"
            value >= 0 -> "E"
            else -> "W"
        }
        val absVal = abs(value)
        val degrees = absVal.toInt()
        val minutesFull = (absVal - degrees) * 60.0
        val minutes = minutesFull.toInt()
        val seconds = (minutesFull - minutes) * 60.0
        return String.format(Locale.US, "%d°%02d'%05.2f\"%s", degrees, minutes, seconds, hemisphere)
    }

    fun formatTime(
        utcMillis: Long,
        timezoneId: String,
        mode: TimeFormatMode,
        locale: Locale = Locale.getDefault()
    ): String {
        val pattern = if (mode == TimeFormatMode.H24) "HH:mm:ss" else "hh:mm:ss a"
        return SimpleDateFormat(pattern, locale).apply {
            timeZone = TimeZone.getTimeZone(timezoneId)
        }.format(Date(utcMillis))
    }

    fun formatDate(
        utcMillis: Long,
        timezoneId: String,
        pattern: DateFormatPattern,
        locale: Locale = Locale.getDefault()
    ): String {
        return SimpleDateFormat(pattern.pattern, locale).apply {
            timeZone = TimeZone.getTimeZone(timezoneId)
        }.format(Date(utcMillis))
    }

    fun formatTimezoneShort(utcMillis: Long, timezoneId: String): String {
        val tz = TimeZone.getTimeZone(timezoneId)
        return tz.getDisplayName(tz.inDaylightTime(Date(utcMillis)), TimeZone.SHORT)
    }

    fun formatCompass(degrees: Float?): String {
        if (degrees == null) return ""
        val normalized = ((degrees % 360f) + 360f) % 360f
        val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val index = ((normalized + 22.5f) / 45f).toInt() % 8
        return "${normalized.toInt()}° ${dirs[index]}"
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
