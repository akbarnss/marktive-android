package com.aqzey.marktive.ui.screens.editor

import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aqzey.marktive.MarktiveApp
import com.aqzey.marktive.R
import com.aqzey.marktive.data.model.AppSettings
import com.aqzey.marktive.data.model.DefaultTemplates
import com.aqzey.marktive.data.model.LocationSnapshot
import com.aqzey.marktive.data.model.LocationStatus
import com.aqzey.marktive.data.model.PhotoSourceType
import com.aqzey.marktive.data.model.TimeSourceType
import com.aqzey.marktive.data.model.WatermarkFontFamily
import com.aqzey.marktive.data.model.WatermarkTemplate
import com.aqzey.marktive.data.service.WatermarkPayload
import com.aqzey.marktive.data.service.WatermarkRenderer
import kotlinx.coroutines.launch
import java.util.TimeZone
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatermarkEditorScreen(
    templateId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as MarktiveApp
    val scope = rememberCoroutineScope()
    val settings by app.settingsDataStore.settingsFlow.collectAsState(initial = AppSettings())

    var draft by remember { mutableStateOf<WatermarkTemplate?>(null) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(templateId) {
        draft = app.database.templateDao().getById(templateId)
            ?: DefaultTemplates.all.firstOrNull { it.id == templateId }
            ?: DefaultTemplates.all.first()
    }

    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            draft = draft?.copy(logoUri = uri.toString())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.watermark_editor)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val current = draft ?: return@IconButton
                        val copy = current.copy(
                            id = "tpl_custom_${UUID.randomUUID().toString().take(6)}",
                            name = "${current.name} (Copy)",
                            isBuiltIn = false
                        )
                        scope.launch {
                            app.database.templateDao().upsert(copy)
                            app.settingsDataStore.update { it.copy(defaultTemplateId = copy.id) }
                            draft = copy
                            statusMsg = "Duplicated as ${copy.name}"
                        }
                    }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.duplicate_template))
                    }
                    IconButton(onClick = {
                        val current = draft ?: return@IconButton
                        val original = DefaultTemplates.all.find { it.id == current.id }
                        if (original != null) {
                            draft = original
                            statusMsg = "Reset to default"
                        }
                    }) {
                        Icon(Icons.Default.RestartAlt, contentDescription = stringResource(R.string.reset_default))
                    }
                    IconButton(onClick = {
                        val current = draft ?: return@IconButton
                        scope.launch {
                            app.database.templateDao().upsert(current)
                            app.settingsDataStore.update { it.copy(defaultTemplateId = current.id) }
                            statusMsg = "Template saved"
                        }
                    }) {
                        Icon(Icons.Default.Save, contentDescription = stringResource(R.string.save))
                    }
                }
            )
        }
    ) { padding ->
        val tpl = draft
        if (tpl == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.loading))
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            statusMsg?.let { msg ->
                Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            }

            // Interactive drag-and-drop preview canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E293B))
                    .pointerInput(tpl.id) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val current = draft ?: return@detectDragGestures
                            val dx = dragAmount.x / size.width.toFloat()
                            val dy = dragAmount.y / size.height.toFloat()
                            draft = current.copy(
                                offsetX = (current.offsetX + dx).coerceIn(0f, 0.5f),
                                offsetY = (current.offsetY + dy).coerceIn(0f, 0.85f)
                            )
                        }
                    }
            ) {
                val previewPayload = remember(tpl) {
                    WatermarkPayload(
                        photoId = "SAMPLE01",
                        capturedUtcMillis = System.currentTimeMillis(),
                        processedUtcMillis = System.currentTimeMillis(),
                        timezoneId = TimeZone.getDefault().id,
                        timeSource = TimeSourceType.DEVICE_ONLY,
                        sourceType = PhotoSourceType.CAPTURED,
                        location = LocationSnapshot(
                            latitude = -6.2088,
                            longitude = 106.8456,
                            accuracyMeters = 5.0f,
                            altitudeMeters = 12.0,
                            compassDegrees = 45f,
                            addressLine = "Jl. Medan Merdeka Selatan, Jakarta",
                            status = LocationStatus.READY
                        ),
                        organizationName = tpl.organizationName.ifBlank { "Aqzey Field Unit" },
                        activityTitle = tpl.activityName.ifBlank { "Site Inspection" },
                        officerName = tpl.officerName.ifBlank { "Field Officer" },
                        notes = tpl.notes,
                        logoUri = tpl.logoUri
                    )
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    WatermarkRenderer.drawWatermark(
                        context = context,
                        canvas = drawContext.canvas.nativeCanvas,
                        canvasWidth = size.width,
                        canvasHeight = size.height,
                        template = tpl,
                        payload = previewPayload,
                        settings = settings
                    )
                }
            }
            Text(
                text = stringResource(R.string.drag_watermark_hint),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = tpl.name,
                onValueChange = { draft = tpl.copy(name = it) },
                label = { Text(stringResource(R.string.template_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = tpl.organizationName,
                onValueChange = { draft = tpl.copy(organizationName = it) },
                label = { Text(stringResource(R.string.organization_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = tpl.activityName,
                onValueChange = { draft = tpl.copy(activityName = it) },
                label = { Text(stringResource(R.string.activity_title)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = tpl.officerName,
                onValueChange = { draft = tpl.copy(officerName = it) },
                label = { Text(stringResource(R.string.officer_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = tpl.notes,
                onValueChange = { draft = tpl.copy(notes = it) },
                label = { Text(stringResource(R.string.notes)) },
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                ) {
                    Text(stringResource(R.string.upload_logo))
                }
                if (!tpl.logoUri.isNullOrBlank()) {
                    OutlinedButton(onClick = { draft = tpl.copy(logoUri = null) }) {
                        Text(stringResource(R.string.remove_logo))
                    }
                }
            }

            // HEX color fields
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = tpl.textColorHex,
                    onValueChange = { draft = tpl.copy(textColorHex = it) },
                    label = { Text("Text HEX") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = tpl.accentColorHex,
                    onValueChange = { draft = tpl.copy(accentColorHex = it) },
                    label = { Text("Accent HEX") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = tpl.backgroundColorHex,
                    onValueChange = { draft = tpl.copy(backgroundColorHex = it) },
                    label = { Text("BG HEX") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // Font family
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WatermarkFontFamily.entries.forEach { family ->
                    FilterChip(
                        selected = tpl.fontFamily == family,
                        onClick = { draft = tpl.copy(fontFamily = family) },
                        label = { Text(family.name) }
                    )
                }
            }

            // Sliders
            Text("Scale: ${"%.2f".format(tpl.scale)}")
            Slider(value = tpl.scale, onValueChange = { draft = tpl.copy(scale = it) }, valueRange = 0.6f..1.4f)

            Text("Opacity: ${(tpl.opacity * 100).toInt()}%")
            Slider(value = tpl.opacity, onValueChange = { draft = tpl.copy(opacity = it) }, valueRange = 0f..1f)

            Text("Corner Radius: ${tpl.borderRadiusDp.toInt()}dp")
            Slider(value = tpl.borderRadiusDp, onValueChange = { draft = tpl.copy(borderRadiusDp = it) }, valueRange = 0f..24f)

            Text("Element Spacing: ${tpl.itemSpacingDp.toInt()}dp")
            Slider(value = tpl.itemSpacingDp, onValueChange = { draft = tpl.copy(itemSpacingDp = it) }, valueRange = 2f..14f)

            // Element visibility toggles
            ToggleRow("Timestamp", tpl.showTimestamp) { draft = tpl.copy(showTimestamp = it) }
            ToggleRow("Date", tpl.showDate) { draft = tpl.copy(showDate = it) }
            ToggleRow("Timezone", tpl.showTimezone) { draft = tpl.copy(showTimezone = it) }
            ToggleRow("GPS Coordinates", tpl.showCoordinates) { draft = tpl.copy(showCoordinates = it) }
            ToggleRow("Address", tpl.showAddress) { draft = tpl.copy(showAddress = it) }
            ToggleRow("Altitude", tpl.showAltitude) { draft = tpl.copy(showAltitude = it) }
            ToggleRow("Compass", tpl.showCompass) { draft = tpl.copy(showCompass = it) }
            ToggleRow("QR Code", tpl.showQrCode) { draft = tpl.copy(showQrCode = it) }
            ToggleRow("Logo", tpl.showLogo) { draft = tpl.copy(showLogo = it) }

            Button(
                onClick = {
                    scope.launch {
                        app.database.templateDao().upsert(tpl)
                        app.settingsDataStore.update { it.copy(defaultTemplateId = tpl.id) }
                        onBack()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.save_and_apply))
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
