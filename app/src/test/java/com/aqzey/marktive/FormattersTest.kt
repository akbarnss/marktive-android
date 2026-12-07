package com.aqzey.marktive

import com.aqzey.marktive.data.model.CoordinateFormat
import com.aqzey.marktive.data.model.DateFormatPattern
import com.aqzey.marktive.data.model.TimeFormatMode
import com.aqzey.marktive.data.service.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class FormattersTest {

    @Test
    fun `formatCoordinates decimal returns 6 decimal places`() {
        val result = Formatters.formatCoordinates(-6.2088, 106.8456, CoordinateFormat.DECIMAL)
        assertEquals("-6.208800, 106.845600", result)
    }

    @Test
    fun `formatCoordinates dms handles south and east hemispheres`() {
        val result = Formatters.formatCoordinates(-6.2088, 106.8456, CoordinateFormat.DMS)
        assertTrue(result.contains("6°12'"))
        assertTrue(result.contains("S"))
        assertTrue(result.contains("106°50'"))
        assertTrue(result.contains("E"))
    }

    @Test
    fun `formatCoordinates null returns empty string`() {
        assertEquals("", Formatters.formatCoordinates(null, 106.8456, CoordinateFormat.DECIMAL))
        assertEquals("", Formatters.formatCoordinates(-6.2088, null, CoordinateFormat.DMS))
    }

    @Test
    fun `formatCompass maps cardinal directions`() {
        assertEquals("0° N", Formatters.formatCompass(0f))
        assertEquals("90° E", Formatters.formatCompass(90f))
        assertEquals("180° S", Formatters.formatCompass(180f))
        assertEquals("270° W", Formatters.formatCompass(-90f))
    }

    @Test
    fun `formatDate and formatTime respect UTC timezone`() {
        val utcMillis = 1796601600000L // 2026-12-07 00:00:00 UTC
        val dateStr = Formatters.formatDate(utcMillis, "UTC", DateFormatPattern.YYYY_MM_DD, Locale.US)
        val timeStr = Formatters.formatTime(utcMillis, "UTC", TimeFormatMode.H24, Locale.US)
        assertEquals("2026-12-07", dateStr)
        assertEquals("00:00:00", timeStr)
    }

    @Test
    fun `sha256Hex matches known digest`() {
        val digest = Formatters.sha256Hex("marktive".toByteArray())
        assertEquals(64, digest.length)
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", Formatters.sha256Hex(ByteArray(0)))
    }
}
