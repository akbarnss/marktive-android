package com.aqzey.marktive.ui.screens.gallery

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aqzey.marktive.MarktiveApp
import com.aqzey.marktive.data.model.AppSettings
import com.aqzey.marktive.data.model.IntegrityStatus
import com.aqzey.marktive.data.model.PhotoRecord
import com.aqzey.marktive.data.model.PhotoSourceType
import com.aqzey.marktive.data.model.ProjectEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GalleryUiState(
    val searchQuery: String = "",
    val selectedProjectId: String? = null,
    val selectedSourceType: PhotoSourceType? = null,
    val isGridView: Boolean = true,
    val selectedIds: Set<String> = emptySet(),
    val isExporting: Boolean = false,
    val exportProgressText: String? = null,
    val message: String? = null,
    val error: String? = null,
    val verifiedMap: Map<String, Boolean> = emptyMap()
)

class GalleryViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MarktiveApp
    private val db = app.database
    private val storageService = app.photoStorageService
    private val exportService = app.exportService

    private val _uiState = MutableStateFlow(GalleryUiState())
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    val settings: StateFlow<AppSettings> = app.settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val projects: StateFlow<List<ProjectEntity>> = db.projectDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPhotos: StateFlow<List<PhotoRecord>> = db.photoDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredPhotos: StateFlow<List<PhotoRecord>> = combine(allPhotos, _uiState) { list, state ->
        list.filter { p ->
            val matchesQuery = state.searchQuery.isBlank() ||
                p.activityTitle.contains(state.searchQuery, ignoreCase = true) ||
                p.addressLine.contains(state.searchQuery, ignoreCase = true) ||
                p.notes.contains(state.searchQuery, ignoreCase = true) ||
                p.fileName.contains(state.searchQuery, ignoreCase = true)
            val matchesProject = state.selectedProjectId == null || p.projectId == state.selectedProjectId
            val matchesSource = state.selectedSourceType == null || p.sourceType == state.selectedSourceType
            matchesQuery && matchesProject && matchesSource
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(q: String) {
        _uiState.value = _uiState.value.copy(searchQuery = q)
    }

    fun setProjectFilter(projectId: String?) {
        _uiState.value = _uiState.value.copy(selectedProjectId = projectId)
    }

    fun setSourceFilter(sourceType: PhotoSourceType?) {
        _uiState.value = _uiState.value.copy(selectedSourceType = sourceType)
    }

    fun toggleViewMode() {
        _uiState.value = _uiState.value.copy(isGridView = !_uiState.value.isGridView)
    }

    fun toggleSelection(id: String) {
        val current = _uiState.value.selectedIds
        val updated = if (id in current) current - id else current + id
        _uiState.value = _uiState.value.copy(selectedIds = updated)
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(selectedIds = emptySet())
    }

    fun deletePhoto(photo: PhotoRecord) {
        viewModelScope.launch {
            storageService.deleteFiles(photo)
            db.photoDao().delete(photo)
            _uiState.value = _uiState.value.copy(message = "Deleted ${photo.fileName}")
        }
    }

    fun deleteSelected() {
        viewModelScope.launch {
            val ids = _uiState.value.selectedIds.toList()
            val records = db.photoDao().getByIds(ids)
            records.forEach { storageService.deleteFiles(it) }
            db.photoDao().deleteByIds(ids)
            _uiState.value = _uiState.value.copy(
                selectedIds = emptySet(),
                message = "Deleted ${records.size} photos"
            )
        }
    }

    fun verifyPhotoIntegrity(photo: PhotoRecord) {
        viewModelScope.launch {
            val ok = storageService.verifyIntegrity(photo)
            val updatedMap = _uiState.value.verifiedMap + (photo.id to ok)
            if (!ok && photo.integrityStatus != IntegrityStatus.INTEGRITY_CHECK_FAILED) {
                db.photoDao().update(photo.copy(integrityStatus = IntegrityStatus.INTEGRITY_CHECK_FAILED))
            }
            _uiState.value = _uiState.value.copy(verifiedMap = updatedMap)
        }
    }

    fun getShareUri(photo: PhotoRecord): Uri = storageService.getShareUri(photo)

    fun exportBatchPdf(outputUri: Uri) {
        viewModelScope.launch {
            val targets = resolveExportTargets()
            if (targets.isEmpty()) return@launch
            _uiState.value = _uiState.value.copy(isExporting = true, error = null)
            exportService.exportPdfReport(targets, outputUri, settings.value, "Marktive Field Report") { done, total ->
                _uiState.value = _uiState.value.copy(exportProgressText = "PDF $done / $total")
            }.onSuccess { count ->
                _uiState.value = _uiState.value.copy(
                    isExporting = false,
                    exportProgressText = null,
                    message = "Exported PDF ($count photos)"
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isExporting = false,
                    exportProgressText = null,
                    error = err.message ?: "PDF export failed"
                )
            }
        }
    }

    fun exportBatchCsv(outputUri: Uri) {
        viewModelScope.launch {
            val targets = resolveExportTargets()
            if (targets.isEmpty()) return@launch
            _uiState.value = _uiState.value.copy(isExporting = true, error = null)
            exportService.exportCsv(targets, outputUri, settings.value).onSuccess { count ->
                _uiState.value = _uiState.value.copy(isExporting = false, message = "Exported CSV ($count rows)")
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(isExporting = false, error = err.message ?: "CSV export failed")
            }
        }
    }

    fun exportBatchZip(outputUri: Uri) {
        viewModelScope.launch {
            val targets = resolveExportTargets()
            if (targets.isEmpty()) return@launch
            _uiState.value = _uiState.value.copy(isExporting = true, error = null)
            exportService.exportZip(targets, outputUri) { done, total ->
                _uiState.value = _uiState.value.copy(exportProgressText = "ZIP $done / $total")
            }.onSuccess { count ->
                _uiState.value = _uiState.value.copy(
                    isExporting = false,
                    exportProgressText = null,
                    message = "Exported ZIP ($count photos)"
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isExporting = false,
                    exportProgressText = null,
                    error = err.message ?: "ZIP export failed"
                )
            }
        }
    }

    private fun resolveExportTargets(): List<PhotoRecord> {
        val ids = _uiState.value.selectedIds
        val current = filteredPhotos.value
        return if (ids.isEmpty()) current else current.filter { it.id in ids }
    }

    fun clearBanner() {
        _uiState.value = _uiState.value.copy(message = null, error = null)
    }
}
