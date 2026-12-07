package com.aqzey.marktive.ui.screens.gallery

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.aqzey.marktive.R
import com.aqzey.marktive.data.model.PhotoRecord
import com.aqzey.marktive.data.model.PhotoSourceType
import com.aqzey.marktive.data.service.Formatters
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(viewModel: GalleryViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val photos by viewModel.filteredPhotos.collectAsState()
    val projects by viewModel.projects.collectAsState()
    val settings by viewModel.settings.collectAsState()

    var activeDetail by remember { mutableStateOf<PhotoRecord?>(null) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var confirmSingleDelete by remember { mutableStateOf<PhotoRecord?>(null) }

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> if (uri != null) viewModel.exportBatchPdf(uri) }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) viewModel.exportBatchCsv(uri) }

    val zipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> if (uri != null) viewModel.exportBatchZip(uri) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (uiState.selectedIds.isNotEmpty()) {
                        Text("${uiState.selectedIds.size} selected")
                    } else {
                        Text(stringResource(R.string.nav_gallery))
                    }
                },
                actions = {
                    if (uiState.selectedIds.isNotEmpty()) {
                        IconButton(onClick = { viewModel.clearSelection() }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.clear_selection))
                        }
                        IconButton(onClick = { confirmBatchDelete = true }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                    IconButton(onClick = { pdfLauncher.launch("Marktive_Report.pdf") }) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = stringResource(R.string.export_pdf))
                    }
                    IconButton(onClick = { csvLauncher.launch("Marktive_Metadata.csv") }) {
                        Icon(Icons.Default.TableChart, contentDescription = stringResource(R.string.export_csv))
                    }
                    IconButton(onClick = { zipLauncher.launch("Marktive_Photos.zip") }) {
                        Icon(Icons.Default.FolderZip, contentDescription = stringResource(R.string.export_zip))
                    }
                    IconButton(onClick = { viewModel.toggleViewMode() }) {
                        Icon(
                            imageVector = if (uiState.isGridView) Icons.Default.ViewList else Icons.Default.GridView,
                            contentDescription = stringResource(R.string.toggle_view)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (uiState.isExporting) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                uiState.exportProgressText?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                }
            }
            uiState.message?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { viewModel.clearBanner() }) { Text("OK") }
                    }
                }
            }
            uiState.error?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(err, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { viewModel.clearBanner() }) { Text("OK") }
                    }
                }
            }

            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = { Text(stringResource(R.string.search_photos_hint)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = uiState.selectedSourceType == null,
                        onClick = { viewModel.setSourceFilter(null) },
                        label = { Text(stringResource(R.string.filter_all)) }
                    )
                }
                item {
                    FilterChip(
                        selected = uiState.selectedSourceType == PhotoSourceType.CAPTURED,
                        onClick = { viewModel.setSourceFilter(PhotoSourceType.CAPTURED) },
                        label = { Text(stringResource(R.string.filter_captured)) }
                    )
                }
                item {
                    FilterChip(
                        selected = uiState.selectedSourceType == PhotoSourceType.IMPORTED,
                        onClick = { viewModel.setSourceFilter(PhotoSourceType.IMPORTED) },
                        label = { Text(stringResource(R.string.filter_imported)) }
                    )
                }
                items(projects, key = { it.id }) { proj ->
                    FilterChip(
                        selected = uiState.selectedProjectId == proj.id,
                        onClick = {
                            viewModel.setProjectFilter(if (uiState.selectedProjectId == proj.id) null else proj.id)
                        },
                        label = { Text(proj.name) }
                    )
                }
            }

            if (photos.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.gallery_empty_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.gallery_empty_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (uiState.isGridView) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(photos, key = { it.id }) { photo ->
                        val isSelected = photo.id in uiState.selectedIds
                        val file = File(photo.internalFilePath)
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isSelected) 3.dp else 0.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .combinedClickable(
                                    onClick = {
                                        if (uiState.selectedIds.isNotEmpty()) {
                                            viewModel.toggleSelection(photo.id)
                                        } else {
                                            activeDetail = photo
                                        }
                                    },
                                    onLongClick = { viewModel.toggleSelection(photo.id) }
                                )
                        ) {
                            if (file.exists()) {
                                AsyncImage(
                                    model = file,
                                    contentDescription = photo.fileName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(
                                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Missing", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (photo.sourceType == PhotoSourceType.IMPORTED) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiary,
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                ) {
                                    Text(
                                        text = "IMP",
                                        color = MaterialTheme.colorScheme.onTertiary,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(photos, key = { it.id }) { photo ->
                        val isSelected = photo.id in uiState.selectedIds
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        if (uiState.selectedIds.isNotEmpty()) {
                                            viewModel.toggleSelection(photo.id)
                                        } else {
                                            activeDetail = photo
                                        }
                                    },
                                    onLongClick = { viewModel.toggleSelection(photo.id) }
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = File(photo.internalFilePath),
                                    contentDescription = photo.fileName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = photo.activityTitle.ifBlank { photo.fileName },
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${Formatters.formatDate(photo.capturedAtUtcMillis, photo.timezoneId, settings.dateFormat, Locale.getDefault())} " +
                                            Formatters.formatTime(photo.capturedAtUtcMillis, photo.timezoneId, settings.timeFormat, Locale.getDefault()),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = photo.addressLine.ifBlank {
                                            Formatters.formatCoordinates(photo.latitude, photo.longitude, settings.coordinateFormat)
                                                .ifBlank { "Location Unavailable" }
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeDetail?.let { photo ->
        val verified = uiState.verifiedMap[photo.id]
        Dialog(
            onDismissRequest = { activeDetail = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(photo.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        navigationIcon = {
                            IconButton(onClick = { activeDetail = null }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
                            }
                        },
                        actions = {
                            IconButton(onClick = {
                                val uri = viewModel.getShareUri(photo)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/*"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_photo)))
                            }) {
                                Icon(Icons.Default.Share, contentDescription = stringResource(R.string.share_photo))
                            }
                            IconButton(onClick = { confirmSingleDelete = photo }) {
                                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                            }
                        }
                    )
                }
            ) { innerPad ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPad)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AsyncImage(
                        model = File(photo.internalFilePath),
                        contentDescription = photo.fileName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.verifyPhotoIntegrity(photo) }) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.verify_integrity))
                        }
                        if (verified != null) {
                            OutlinedButton(onClick = {}) {
                                Text(if (verified) stringResource(R.string.integrity_match) else stringResource(R.string.integrity_failed))
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.integrity_disclaimer),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    MetadataLine("Photo ID", photo.id)
                    MetadataLine("Source", photo.sourceType.name)
                    MetadataLine("Status", photo.integrityStatus.name)
                    MetadataLine("Time Source", photo.timeSource.name)
                    MetadataLine(
                        "Captured",
                        "${Formatters.formatDate(photo.capturedAtUtcMillis, photo.timezoneId, settings.dateFormat)} " +
                            "${Formatters.formatTime(photo.capturedAtUtcMillis, photo.timezoneId, settings.timeFormat)} (${photo.timezoneId})"
                    )
                    MetadataLine(
                        "Coordinates",
                        Formatters.formatCoordinates(photo.latitude, photo.longitude, settings.coordinateFormat)
                            .ifBlank { "Location Unavailable" }
                    )
                    MetadataLine("Address", photo.addressLine.ifBlank { "-" })
                    MetadataLine("Organization", photo.organizationName.ifBlank { "-" })
                    MetadataLine("Activity", photo.activityTitle.ifBlank { "-" })
                    MetadataLine("Officer", photo.officerName.ifBlank { "-" })
                    MetadataLine("Notes", photo.notes.ifBlank { "-" })
                    MetadataLine("SHA-256", photo.sha256Hash)
                }
            }
        }
    }

    if (confirmBatchDelete) {
        AlertDialog(
            onDismissRequest = { confirmBatchDelete = false },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_batch_confirm, uiState.selectedIds.size)) },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteSelected()
                    confirmBatchDelete = false
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmBatchDelete = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    confirmSingleDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmSingleDelete = null },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(target.fileName) },
            confirmButton = {
                Button(onClick = {
                    viewModel.deletePhoto(target)
                    confirmSingleDelete = null
                    activeDetail = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSingleDelete = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun MetadataLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
