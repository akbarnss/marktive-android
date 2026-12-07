package com.aqzey.marktive.ui.screens.camera

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.aqzey.marktive.R
import com.aqzey.marktive.data.model.FlashOption
import com.aqzey.marktive.data.model.LocationStatus
import com.aqzey.marktive.data.model.PhotoSourceType
import com.aqzey.marktive.data.service.WatermarkPayload
import com.aqzey.marktive.data.service.WatermarkRenderer
import com.aqzey.marktive.ui.components.MiniMapView
import com.aqzey.marktive.ui.theme.AmberAccent
import com.aqzey.marktive.ui.theme.ElectricBlue
import com.aqzey.marktive.ui.theme.Navy
import java.io.File
import java.util.TimeZone
import kotlin.math.roundToInt

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    onOpenGallery: () -> Unit,
    onOpenEditor: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val templates by viewModel.templates.collectAsState()
    val activeTemplate by viewModel.activeTemplate.collectAsState()
    val activeProject by viewModel.activeProject.collectAsState()
    val location by viewModel.locationSnapshot.collectAsState()
    val nowMillis by viewModel.nowMillis.collectAsState()
    val latestPhoto by viewModel.latestPhoto.collectAsState()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] == true
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            viewModel.locationService.startTracking()
        }
    }

    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var importTitle by remember { mutableStateOf("") }
    var importNotes by remember { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            importTitle = activeProject?.activityName.orEmpty()
            importNotes = ""
            pendingImportUri = uri
        }
    }

    LaunchedEffect(Unit) {
        viewModel.locationService.startTracking()
    }

    var camera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    LaunchedEffect(hasCameraPermission, uiState.isFrontCamera, uiState.flashOption) {
        if (!hasCameraPermission) return@LaunchedEffect
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            runCatching {
                val provider = cameraProviderFuture.get()
                val selector = if (uiState.isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setFlashMode(
                        when (uiState.flashOption) {
                            FlashOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
                            FlashOption.ON -> ImageCapture.FLASH_MODE_ON
                            FlashOption.OFF -> ImageCapture.FLASH_MODE_OFF
                        }
                    )
                    .build()

                provider.unbindAll()
                camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                imageCapture = capture
            }.onFailure { err ->
                viewModel.reportError(err.message ?: "Camera unavailable")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Top camera control bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Navy)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // GPS status pill
            val gpsColor = when (location.status) {
                LocationStatus.READY -> Color(0xFF16A34A)
                LocationStatus.SEARCHING -> AmberAccent
                else -> Color(0xFFDC2626)
            }
            val gpsLabel = when (location.status) {
                LocationStatus.READY -> "GPS ±${location.accuracyMeters?.roundToInt() ?: 0}m"
                LocationStatus.SEARCHING -> stringResource(R.string.gps_searching)
                LocationStatus.PERMISSION_DENIED -> stringResource(R.string.gps_denied)
                LocationStatus.DISABLED -> stringResource(R.string.gps_disabled)
                LocationStatus.UNAVAILABLE -> stringResource(R.string.gps_unavailable)
            }
            Surface(
                color = Color(0xFF1E293B),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.clickable { viewModel.refreshLocation() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (location.hasFix) Icons.Default.GpsFixed else Icons.Default.GpsOff,
                        contentDescription = gpsLabel,
                        tint = gpsColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(gpsLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.refresh_location), tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.cycleFlash() }) {
                    Icon(
                        imageVector = when (uiState.flashOption) {
                            FlashOption.AUTO -> Icons.Default.FlashAuto
                            FlashOption.ON -> Icons.Default.FlashOn
                            FlashOption.OFF -> Icons.Default.FlashOff
                        },
                        contentDescription = stringResource(R.string.cd_flash),
                        tint = Color.White
                    )
                }
                IconButton(onClick = { viewModel.toggleGrid() }) {
                    Icon(
                        imageVector = if (settings.gridEnabled) Icons.Default.GridOn else Icons.Default.GridOff,
                        contentDescription = stringResource(R.string.cd_grid),
                        tint = if (settings.gridEnabled) AmberAccent else Color.White
                    )
                }
                IconButton(onClick = { viewModel.cycleTimer() }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = stringResource(R.string.cd_timer),
                            tint = if (uiState.timerSeconds > 0) AmberAccent else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        if (uiState.timerSeconds > 0) {
                            Text("${uiState.timerSeconds}s", color = AmberAccent, fontSize = 11.sp)
                        }
                    }
                }
                TextButton(onClick = { viewModel.cycleAspectRatio() }) {
                    Text(settings.aspectRatio.label, color = Color.White, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = { viewModel.toggleMiniMap() }) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = stringResource(R.string.cd_minimap),
                        tint = if (uiState.showMiniMap) AmberAccent else Color.White
                    )
                }
            }
        }

        // Camera viewfinder + Live Watermark Overlay
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (!hasCameraPermission) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.camera_permission_needed),
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.CAMERA,
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }) {
                        Text(stringResource(R.string.grant_permissions))
                    }
                }
            } else {
                val ratio = settings.aspectRatio.widthRatio.toFloat() / settings.aspectRatio.heightRatio.toFloat()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(ratio)
                        .clip(RoundedCornerShape(4.dp))
                        .pointerInput(camera) {
                            detectTransformGestures { _, _, zoomChange, _ ->
                                val cam = camera ?: return@detectTransformGestures
                                val zoomState = cam.cameraInfo.zoomState.value ?: return@detectTransformGestures
                                val target = (zoomState.zoomRatio * zoomChange)
                                    .coerceIn(zoomState.minZoomRatio, zoomState.maxZoomRatio)
                                cam.cameraControl.setZoomRatio(target)
                            }
                        }
                ) {
                    AndroidView(
                        factory = {
                            previewView.setOnTouchListener { v, event ->
                                if (event.action == MotionEvent.ACTION_UP) {
                                    val factory = previewView.meteringPointFactory
                                    val point = factory.createPoint(event.x, event.y)
                                    camera?.cameraControl?.startFocusAndMetering(
                                        FocusMeteringAction.Builder(point).build()
                                    )
                                    focusPoint = Offset(event.x, event.y)
                                    v.performClick()
                                }
                                true
                            }
                            previewView
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (settings.gridEnabled) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val lineColor = Color.White.copy(alpha = 0.45f)
                            drawLine(lineColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1.5f)
                            drawLine(lineColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), 1.5f)
                            drawLine(lineColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), 1.5f)
                            drawLine(lineColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), 1.5f)
                        }
                    }

                    // Live Watermark preview matching the actual bitmap renderer
                    val tpl = activeTemplate
                    if (tpl != null) {
                        val payload = remember(tpl, location, nowMillis, activeProject) {
                            WatermarkPayload(
                                photoId = "PREVIEW",
                                capturedUtcMillis = nowMillis,
                                processedUtcMillis = nowMillis,
                                timezoneId = TimeZone.getDefault().id,
                                timeSource = viewModel.currentTimeSource(),
                                sourceType = PhotoSourceType.CAPTURED,
                                location = location,
                                organizationName = activeProject?.organization?.ifBlank { tpl.organizationName } ?: tpl.organizationName,
                                activityTitle = activeProject?.activityName?.ifBlank { tpl.activityName } ?: tpl.activityName,
                                officerName = activeProject?.officerName?.ifBlank { tpl.officerName } ?: tpl.officerName,
                                notes = tpl.notes,
                                logoUri = activeProject?.logoUri ?: tpl.logoUri
                            )
                        }
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            WatermarkRenderer.drawWatermark(
                                context = context,
                                canvas = drawContext.canvas.nativeCanvas,
                                canvasWidth = size.width,
                                canvasHeight = size.height,
                                template = tpl,
                                payload = payload,
                                settings = settings
                            )
                        }
                    }

                    focusPoint?.let { pt ->
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = AmberAccent,
                                radius = 32f,
                                center = pt,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
                            )
                        }
                    }

                    if (uiState.showMiniMap) {
                        MiniMapView(
                            latitude = location.latitude,
                            longitude = location.longitude,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .size(116.dp)
                        )
                    }

                    if (uiState.countdownRemaining > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = uiState.countdownRemaining.toString(),
                                color = AmberAccent,
                                fontSize = 72.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (uiState.isCapturing) {
                CircularProgressIndicator(color = AmberAccent)
            }

            uiState.statusMessage?.let { msg ->
                Surface(
                    color = ElectricBlue,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .clickable { viewModel.clearMessages() }
                ) {
                    Text(msg, color = Color.White, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), fontSize = 12.sp)
                }
            }

            uiState.errorMessage?.let { err ->
                Surface(
                    color = Color(0xFFDC2626),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .clickable { viewModel.clearMessages() }
                ) {
                    Text(err, color = Color.White, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), fontSize = 12.sp)
                }
            }
        }

        // Template horizontal selector + Edit button
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(Navy)
                .padding(vertical = 6.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(templates, key = { it.id }) { tpl ->
                val selected = tpl.id == activeTemplate?.id
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.selectTemplate(tpl.id) },
                    label = { Text(tpl.name, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricBlue,
                        selectedLabelColor = Color.White,
                        containerColor = Color(0xFF1E293B),
                        labelColor = Color(0xFFCBD5E1)
                    )
                )
            }
            activeTemplate?.let { tpl ->
                item {
                    IconButton(onClick = { onOpenEditor(tpl.id) }) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.edit_watermark), tint = AmberAccent)
                    }
                }
            }
        }

        // Bottom shutter row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Navy)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Gallery shortcut
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.5.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    .clickable { onOpenGallery() },
                contentAlignment = Alignment.Center
            ) {
                if (latestPhoto != null) {
                    AsyncImage(
                        model = File(latestPhoto!!.internalFilePath),
                        contentDescription = stringResource(R.string.nav_gallery),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = stringResource(R.string.nav_gallery), tint = Color.White)
                }
            }

            // Import from gallery button
            IconButton(
                onClick = {
                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = stringResource(R.string.import_photo), tint = Color.White)
            }

            // Large shutter button
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(4.dp, ElectricBlue, CircleShape)
                    .clickable(enabled = hasCameraPermission && !uiState.isCapturing) {
                        val cap = imageCapture ?: return@clickable
                        viewModel.runWithTimer {
                            val tempFile = File.createTempFile("capture_", ".jpg", context.cacheDir)
                            val opts = ImageCapture.OutputFileOptions.Builder(tempFile).build()
                            cap.takePicture(
                                opts,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                        viewModel.processCapturedFile(tempFile)
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        viewModel.reportError(exception.message ?: "Capture failed")
                                        tempFile.delete()
                                    }
                                }
                            )
                        }
                    }
            )

            // Switch camera button
            IconButton(
                onClick = { viewModel.toggleCamera() },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Default.Cameraswitch, contentDescription = stringResource(R.string.cd_switch_camera), tint = Color.White)
            }
        }
    }

    // Import Photo metadata dialog
    pendingImportUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            title = { Text(stringResource(R.string.import_photo_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.import_photo_notice),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = importTitle,
                        onValueChange = { importTitle = it },
                        label = { Text(stringResource(R.string.activity_title)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = importNotes,
                        onValueChange = { importNotes = it },
                        label = { Text(stringResource(R.string.notes)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.importPhoto(uri, importTitle, importNotes)
                    pendingImportUri = null
                }) {
                    Text(stringResource(R.string.apply_watermark))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportUri = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
