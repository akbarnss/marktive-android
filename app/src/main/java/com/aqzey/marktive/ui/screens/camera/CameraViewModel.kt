package com.aqzey.marktive.ui.screens.camera

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aqzey.marktive.MarktiveApp
import com.aqzey.marktive.data.model.AppSettings
import com.aqzey.marktive.data.model.AspectRatioOption
import com.aqzey.marktive.data.model.FlashOption
import com.aqzey.marktive.data.model.LocationSnapshot
import com.aqzey.marktive.data.model.PhotoRecord
import com.aqzey.marktive.data.model.ProjectEntity
import com.aqzey.marktive.data.model.WatermarkTemplate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class CameraUiState(
    val isFrontCamera: Boolean = false,
    val flashOption: FlashOption = FlashOption.AUTO,
    val timerSeconds: Int = 0,
    val countdownRemaining: Int = 0,
    val isCapturing: Boolean = false,
    val showMiniMap: Boolean = false,
    val lastCapturedPhoto: PhotoRecord? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class CameraViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MarktiveApp
    private val db = app.database
    private val settingsStore = app.settingsDataStore
    val locationService = app.locationService
    private val timeSyncService = app.timeSyncService
    private val storageService = app.photoStorageService

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val templates: StateFlow<List<WatermarkTemplate>> = db.templateDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val projects: StateFlow<List<ProjectEntity>> = db.projectDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val locationSnapshot: StateFlow<LocationSnapshot> = locationService.snapshot

    val activeProject: StateFlow<ProjectEntity?> = combine(settings, projects) { s, list ->
        list.find { it.id == s.activeProjectId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeTemplate: StateFlow<WatermarkTemplate?> = combine(settings, templates, activeProject) { s, list, proj ->
        val targetId = proj?.defaultTemplateId ?: s.defaultTemplateId
        list.find { it.id == targetId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val latestPhoto: StateFlow<PhotoRecord?> = db.photoDao().observeAll()
        .combine(_uiState) { photos, _ -> photos.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        viewModelScope.launch {
            settings.collect { s ->
                locationService.updateSettings(s.gpsEnabled, s.geocodingEnabled)
                if (s.networkTimeEnabled) {
                    timeSyncService.syncIfNeeded(true)
                }
            }
        }
        viewModelScope.launch {
            while (true) {
                val snap = timeSyncService.nowSnapshot(settings.value.networkTimeEnabled)
                _nowMillis.value = snap.utcMillis
                delay(1000L)
            }
        }
    }

    fun toggleCamera() {
        _uiState.value = _uiState.value.copy(isFrontCamera = !_uiState.value.isFrontCamera)
    }

    fun cycleFlash() {
        val next = when (_uiState.value.flashOption) {
            FlashOption.AUTO -> FlashOption.ON
            FlashOption.ON -> FlashOption.OFF
            FlashOption.OFF -> FlashOption.AUTO
        }
        _uiState.value = _uiState.value.copy(flashOption = next)
    }

    fun cycleTimer() {
        val next = when (_uiState.value.timerSeconds) {
            0 -> 3
            3 -> 5
            5 -> 10
            else -> 0
        }
        _uiState.value = _uiState.value.copy(timerSeconds = next)
    }

    fun toggleGrid() {
        viewModelScope.launch {
            settingsStore.update { it.copy(gridEnabled = !it.gridEnabled) }
        }
    }

    fun cycleAspectRatio() {
        val next = when (settings.value.aspectRatio) {
            AspectRatioOption.RATIO_4_3 -> AspectRatioOption.RATIO_16_9
            AspectRatioOption.RATIO_16_9 -> AspectRatioOption.RATIO_1_1
            AspectRatioOption.RATIO_1_1 -> AspectRatioOption.RATIO_4_3
        }
        viewModelScope.launch {
            settingsStore.update { it.copy(aspectRatio = next) }
        }
    }

    fun toggleMiniMap() {
        _uiState.value = _uiState.value.copy(showMiniMap = !_uiState.value.showMiniMap)
    }

    fun selectTemplate(templateId: String) {
        viewModelScope.launch {
            settingsStore.update { it.copy(defaultTemplateId = templateId) }
        }
    }

    fun refreshLocation() {
        locationService.refreshNow()
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(statusMessage = null, errorMessage = null)
    }

    fun runWithTimer(onTriggerCapture: () -> Unit) {
        val sec = _uiState.value.timerSeconds
        if (sec <= 0) {
            onTriggerCapture()
            return
        }
        viewModelScope.launch {
            for (i in sec downTo 1) {
                _uiState.value = _uiState.value.copy(countdownRemaining = i)
                delay(1000L)
            }
            _uiState.value = _uiState.value.copy(countdownRemaining = 0)
            onTriggerCapture()
        }
    }

    fun processCapturedFile(tempFile: File) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isCapturing = true, errorMessage = null)
            runCatching {
                val exif = ExifInterface(tempFile.absolutePath)
                val orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
                val rawBitmap: Bitmap = BitmapFactory.decodeFile(tempFile.absolutePath)
                    ?: throw IllegalStateException("Failed to decode captured photo")
                val currentSettings = settings.value
                val template = activeTemplate.value ?: throw IllegalStateException("No watermark template available")
                val project = activeProject.value
                val timestamp = timeSyncService.nowSnapshot(currentSettings.networkTimeEnabled)
                val loc = locationSnapshot.value

                val record = storageService.saveCapturedPhoto(
                    rawBitmap = rawBitmap,
                    exifOrientation = orientation,
                    isFrontCamera = _uiState.value.isFrontCamera,
                    template = template,
                    location = loc,
                    timestamp = timestamp,
                    settings = currentSettings,
                    projectId = project?.id,
                    organizationName = project?.organization?.ifBlank { template.organizationName } ?: template.organizationName,
                    activityTitle = project?.activityName?.ifBlank { template.activityName } ?: template.activityName,
                    officerName = project?.officerName?.ifBlank { template.officerName } ?: template.officerName,
                    notes = template.notes,
                    logoUri = project?.logoUri ?: template.logoUri
                )
                rawBitmap.recycle()
                db.photoDao().insert(record)
                record
            }.onSuccess { record ->
                _uiState.value = _uiState.value.copy(
                    isCapturing = false,
                    lastCapturedPhoto = record,
                    statusMessage = "Saved: ${record.fileName}"
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isCapturing = false,
                    errorMessage = err.message ?: "Capture failed"
                )
            }
            runCatching { tempFile.delete() }
        }
    }

    fun importPhoto(
        uri: Uri,
        activityTitle: String,
        notes: String
    ) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isCapturing = true, errorMessage = null)
            val currentSettings = settings.value
            val template = activeTemplate.value ?: return@launch
            val project = activeProject.value
            val result = storageService.importAndWatermarkPhoto(
                sourceUri = uri,
                template = template,
                settings = currentSettings,
                projectId = project?.id,
                organizationName = project?.organization?.ifBlank { template.organizationName } ?: template.organizationName,
                activityTitle = activityTitle.ifBlank { project?.activityName ?: template.activityName },
                officerName = project?.officerName?.ifBlank { template.officerName } ?: template.officerName,
                notes = notes.ifBlank { template.notes },
                logoUri = project?.logoUri ?: template.logoUri
            )
            result.onSuccess { record ->
                db.photoDao().insert(record)
                _uiState.value = _uiState.value.copy(
                    isCapturing = false,
                    lastCapturedPhoto = record,
                    statusMessage = "Imported: ${record.fileName}"
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isCapturing = false,
                    errorMessage = err.message ?: "Import failed"
                )
            }
        }
    }

    fun reportError(msg: String) {
        _uiState.value = _uiState.value.copy(isCapturing = false, errorMessage = msg)
    }

    fun currentTimeSource() = timeSyncService.nowSnapshot(settings.value.networkTimeEnabled).timeSource
}
