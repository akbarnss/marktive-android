package com.aqzey.marktive

import android.app.Application
import com.aqzey.marktive.data.local.MarktiveDatabase
import com.aqzey.marktive.data.local.SettingsDataStore
import com.aqzey.marktive.data.service.ExportService
import com.aqzey.marktive.data.service.LocationService
import com.aqzey.marktive.data.service.PhotoStorageService
import com.aqzey.marktive.data.service.TimeSyncService
import org.osmdroid.config.Configuration
import java.io.File

class MarktiveApp : Application() {

    lateinit var database: MarktiveDatabase
        private set
    lateinit var settingsDataStore: SettingsDataStore
        private set
    lateinit var locationService: LocationService
        private set
    lateinit var timeSyncService: TimeSyncService
        private set
    lateinit var photoStorageService: PhotoStorageService
        private set
    lateinit var exportService: ExportService
        private set

    override fun onCreate() {
        super.onCreate()
        // OSMDroid requires an explicit User-Agent and bounded cache path to respect tile server policies.
        Configuration.getInstance().apply {
            userAgentValue = "${BuildConfig.APPLICATION_ID}/${BuildConfig.VERSION_NAME}"
            osmdroidBasePath = File(cacheDir, "osmdroid")
            osmdroidTileCache = File(cacheDir, "osmdroid/tiles")
        }

        database = MarktiveDatabase.getInstance(this)
        settingsDataStore = SettingsDataStore(this)
        locationService = LocationService(this)
        timeSyncService = TimeSyncService()
        photoStorageService = PhotoStorageService(this)
        exportService = ExportService(this)
    }
}
