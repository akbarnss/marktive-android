package com.aqzey.marktive.data.service

import android.os.SystemClock
import com.aqzey.marktive.data.model.TimeSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.TimeZone

data class TimestampSnapshot(
    val utcMillis: Long,
    val timezoneId: String,
    val timeSource: TimeSourceType,
    val syncLabel: String
)

class TimeSyncService {

    @Volatile
    private var syncedOffsetMillis: Long? = null

    @Volatile
    private var lastSyncElapsedMillis: Long = 0L

    /**
     * Checks HTTPS Date header to estimate network time offset without claiming cryptographic proof.
     */
    suspend fun syncIfNeeded(networkTimeEnabled: Boolean): Boolean {
        if (!networkTimeEnabled) {
            syncedOffsetMillis = null
            return false
        }
        val elapsedNow = SystemClock.elapsedRealtime()
        if (syncedOffsetMillis != null && elapsedNow - lastSyncElapsedMillis < 10 * 60 * 1000L) {
            return true
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val url = URL("https://cloudflare.com/cdn-cgi/trace")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "HEAD"
                    connectTimeout = 2500
                    readTimeout = 2500
                    instanceFollowRedirects = false
                }
                val serverDate = conn.headerFields["Date"]?.firstOrNull()?.let {
                    @Suppress("DEPRECATION")
                    java.util.Date.parse(it)
                } ?: conn.date.takeIf { it > 0L }
                conn.disconnect()
                if (serverDate != null && serverDate > 0L) {
                    val deviceNow = System.currentTimeMillis()
                    syncedOffsetMillis = serverDate - deviceNow
                    lastSyncElapsedMillis = SystemClock.elapsedRealtime()
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
        }
    }

    fun nowSnapshot(networkTimeEnabled: Boolean): TimestampSnapshot {
        val tzId = TimeZone.getDefault().id
        val offset = if (networkTimeEnabled) syncedOffsetMillis else null
        return if (offset != null) {
            TimestampSnapshot(
                utcMillis = System.currentTimeMillis() + offset,
                timezoneId = tzId,
                timeSource = TimeSourceType.NETWORK_SYNCED,
                syncLabel = "HTTPS Date Sync"
            )
        } else {
            TimestampSnapshot(
                utcMillis = System.currentTimeMillis(),
                timezoneId = tzId,
                timeSource = TimeSourceType.DEVICE_ONLY,
                syncLabel = "Device Clock"
            )
        }
    }
}
