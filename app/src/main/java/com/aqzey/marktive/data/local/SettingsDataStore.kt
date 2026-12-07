package com.aqzey.marktive.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aqzey.marktive.data.model.AppLanguage
import com.aqzey.marktive.data.model.AppSettings
import com.aqzey.marktive.data.model.AspectRatioOption
import com.aqzey.marktive.data.model.CoordinateFormat
import com.aqzey.marktive.data.model.DateFormatPattern
import com.aqzey.marktive.data.model.PhotoQuality
import com.aqzey.marktive.data.model.StorageFormat
import com.aqzey.marktive.data.model.ThemeMode
import com.aqzey.marktive.data.model.TimeFormatMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "marktive_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TIME_FORMAT = stringPreferencesKey("time_format")
        val DATE_FORMAT = stringPreferencesKey("date_format")
        val PHOTO_QUALITY = stringPreferencesKey("photo_quality")
        val STORAGE_FORMAT = stringPreferencesKey("storage_format")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val COORDINATE_FORMAT = stringPreferencesKey("coordinate_format")
        val GPS_ENABLED = booleanPreferencesKey("gps_enabled")
        val GEOCODING_ENABLED = booleanPreferencesKey("geocoding_enabled")
        val NETWORK_TIME_ENABLED = booleanPreferencesKey("network_time_enabled")
        val GRID_ENABLED = booleanPreferencesKey("grid_enabled")
        val DEFAULT_TEMPLATE_ID = stringPreferencesKey("default_template_id")
        val ACTIVE_PROJECT_ID = stringPreferencesKey("active_project_id")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            language = prefs[Keys.LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: AppLanguage.SYSTEM,
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            timeFormat = prefs[Keys.TIME_FORMAT]?.let { runCatching { TimeFormatMode.valueOf(it) }.getOrNull() } ?: TimeFormatMode.H24,
            dateFormat = prefs[Keys.DATE_FORMAT]?.let { runCatching { DateFormatPattern.valueOf(it) }.getOrNull() } ?: DateFormatPattern.DD_MMM_YYYY,
            photoQuality = prefs[Keys.PHOTO_QUALITY]?.let { runCatching { PhotoQuality.valueOf(it) }.getOrNull() } ?: PhotoQuality.HIGH,
            storageFormat = prefs[Keys.STORAGE_FORMAT]?.let { runCatching { StorageFormat.valueOf(it) }.getOrNull() } ?: StorageFormat.JPEG,
            aspectRatio = prefs[Keys.ASPECT_RATIO]?.let { runCatching { AspectRatioOption.valueOf(it) }.getOrNull() } ?: AspectRatioOption.RATIO_4_3,
            coordinateFormat = prefs[Keys.COORDINATE_FORMAT]?.let { runCatching { CoordinateFormat.valueOf(it) }.getOrNull() } ?: CoordinateFormat.DECIMAL,
            gpsEnabled = prefs[Keys.GPS_ENABLED] ?: true,
            geocodingEnabled = prefs[Keys.GEOCODING_ENABLED] ?: true,
            networkTimeEnabled = prefs[Keys.NETWORK_TIME_ENABLED] ?: true,
            gridEnabled = prefs[Keys.GRID_ENABLED] ?: false,
            defaultTemplateId = prefs[Keys.DEFAULT_TEMPLATE_ID] ?: "tpl_professional_timestamp",
            activeProjectId = prefs[Keys.ACTIVE_PROJECT_ID],
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = settingsFlow.first()
            val updated = transform(current)
            prefs[Keys.LANGUAGE] = updated.language.name
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.TIME_FORMAT] = updated.timeFormat.name
            prefs[Keys.DATE_FORMAT] = updated.dateFormat.name
            prefs[Keys.PHOTO_QUALITY] = updated.photoQuality.name
            prefs[Keys.STORAGE_FORMAT] = updated.storageFormat.name
            prefs[Keys.ASPECT_RATIO] = updated.aspectRatio.name
            prefs[Keys.COORDINATE_FORMAT] = updated.coordinateFormat.name
            prefs[Keys.GPS_ENABLED] = updated.gpsEnabled
            prefs[Keys.GEOCODING_ENABLED] = updated.geocodingEnabled
            prefs[Keys.NETWORK_TIME_ENABLED] = updated.networkTimeEnabled
            prefs[Keys.GRID_ENABLED] = updated.gridEnabled
            prefs[Keys.DEFAULT_TEMPLATE_ID] = updated.defaultTemplateId
            if (updated.activeProjectId != null) {
                prefs[Keys.ACTIVE_PROJECT_ID] = updated.activeProjectId
            } else {
                prefs.remove(Keys.ACTIVE_PROJECT_ID)
            }
            prefs[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
        }
    }

    suspend fun exportJson(): String {
        val s = settingsFlow.first()
        return JSONObject().apply {
            put("app", "Marktive")
            put("schemaVersion", 1)
            put("language", s.language.name)
            put("themeMode", s.themeMode.name)
            put("timeFormat", s.timeFormat.name)
            put("dateFormat", s.dateFormat.name)
            put("photoQuality", s.photoQuality.name)
            put("storageFormat", s.storageFormat.name)
            put("aspectRatio", s.aspectRatio.name)
            put("coordinateFormat", s.coordinateFormat.name)
            put("gpsEnabled", s.gpsEnabled)
            put("geocodingEnabled", s.geocodingEnabled)
            put("networkTimeEnabled", s.networkTimeEnabled)
            put("gridEnabled", s.gridEnabled)
            put("defaultTemplateId", s.defaultTemplateId)
        }.toString(2)
    }

    suspend fun importJson(rawJson: String): Result<Unit> = runCatching {
        val obj = JSONObject(rawJson)
        require(obj.optString("app") == "Marktive") { "Invalid backup file format" }
        update { current ->
            current.copy(
                language = obj.optString("language").let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: current.language,
                themeMode = obj.optString("themeMode").let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: current.themeMode,
                timeFormat = obj.optString("timeFormat").let { runCatching { TimeFormatMode.valueOf(it) }.getOrNull() } ?: current.timeFormat,
                dateFormat = obj.optString("dateFormat").let { runCatching { DateFormatPattern.valueOf(it) }.getOrNull() } ?: current.dateFormat,
                photoQuality = obj.optString("photoQuality").let { runCatching { PhotoQuality.valueOf(it) }.getOrNull() } ?: current.photoQuality,
                storageFormat = obj.optString("storageFormat").let { runCatching { StorageFormat.valueOf(it) }.getOrNull() } ?: current.storageFormat,
                aspectRatio = obj.optString("aspectRatio").let { runCatching { AspectRatioOption.valueOf(it) }.getOrNull() } ?: current.aspectRatio,
                coordinateFormat = obj.optString("coordinateFormat").let { runCatching { CoordinateFormat.valueOf(it) }.getOrNull() } ?: current.coordinateFormat,
                gpsEnabled = obj.optBoolean("gpsEnabled", current.gpsEnabled),
                geocodingEnabled = obj.optBoolean("geocodingEnabled", current.geocodingEnabled),
                networkTimeEnabled = obj.optBoolean("networkTimeEnabled", current.networkTimeEnabled),
                gridEnabled = obj.optBoolean("gridEnabled", current.gridEnabled),
                defaultTemplateId = obj.optString("defaultTemplateId", current.defaultTemplateId)
            )
        }
    }
}
