package com.androidclub.camcraft.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BurstMode
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.androidclub.camcraft.data.model.AppSettings
import com.androidclub.camcraft.data.model.FlashModeOption
import com.androidclub.camcraft.data.model.PhotoItem
import com.androidclub.camcraft.ui.viewmodel.CameraUiState
import java.util.concurrent.TimeUnit

/**
 * Core Feature #2: Camera Capture Flow using CameraX PreviewView
 * - Requests runtime permissions (Camera, Storage, optional GPS)
 * - Toggle Front/Back Camera
 * - Flash Mode (Auto / On / Off)
 * - Capture Button (Single & Burst Mode)
 * - Thumbnail of Last Image
 * - Settings (Save Location, Image Format, Resolution)
 * - Optional Add-Ons: Self-Timer (3s, 5s, 10s), Rule-of-Thirds Grid Overlay, Burst Mode
 */
@Composable
fun CameraScreen(
    settings: AppSettings,
    cameraUiState: CameraUiState,
    latestPhoto: PhotoItem?,
    onBack: () -> Unit,
    onCapture: (ImageCapture) -> Unit,
    onToggleLens: () -> Unit,
    onCycleFlash: () -> Unit,
    onCycleTimer: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleBurst: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLatestPhoto: (PhotoItem) -> Unit,
    onOpenGallery: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionsToRequest = remember {
        buildList {
            add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            } else {
                add(Manifest.permission.READ_MEDIA_IMAGES)
            }
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCameraPermission = result[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(permissionsToRequest)
        }
    }

    if (!hasCameraPermission) {
        PermissionRationaleView(
            onRequestPermissions = { permissionLauncher.launch(permissionsToRequest) },
            onBack = onBack
        )
        return
    }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }

    // Re-bind CameraX use cases whenever lens facing, target resolution, or flash mode changes
    DisposableEffect(
        cameraUiState.lensFacing,
        settings.resolution,
        settings.flashMode
    ) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)

        val listener = Runnable {
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            val resolutionSelector = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(
                        settings.resolution.toSize(),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                    )
                )
                .build()

            val captureUseCase = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setFlashMode(settings.flashMode.cameraXMode)
                .setResolutionSelector(resolutionSelector)
                .build()

            val cameraSelector = CameraSelector.Builder()
                .requireLensFacing(cameraUiState.lensFacing)
                .build()

            runCatching {
                cameraProvider.unbindAll()
                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    captureUseCase
                )
                imageCapture = captureUseCase

                // Tap-to-focus support on PreviewView
                previewView.setOnTouchListener { view, event ->
                    val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                    val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                        .build()
                    camera.cameraControl.startFocusAndMetering(action)
                    view.performClick()
                    false
                }
            }
        }

        cameraProviderFuture.addListener(listener, executor)

        onDispose {
            runCatching { cameraProviderFuture.get().unbindAll() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. Live CameraX PreviewView
        AndroidView(
            factory = { previewView },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        focusPoint = offset
                    }
                }
        )

        // 2. Optional Rule-of-Thirds Grid Overlay
        if (settings.showGrid) {
            RuleOfThirdsGridOverlay(modifier = Modifier.fillMaxSize())
        }

        // 3. Top Control Bar (Back, Flash, Timer, Grid, Burst, Settings)
        Surface(
            color = Color.Black.copy(alpha = 0.55f),
            shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                // Flash Mode (Auto / On / Off)
                IconButton(onClick = onCycleFlash) {
                    val flashIcon = when (settings.flashMode) {
                        FlashModeOption.AUTO -> Icons.Default.FlashAuto
                        FlashModeOption.ON -> Icons.Default.FlashOn
                        FlashModeOption.OFF -> Icons.Default.FlashOff
                    }
                    Icon(
                        imageVector = flashIcon,
                        contentDescription = "Flash Mode: ${settings.flashMode.label}",
                        tint = if (settings.flashMode == FlashModeOption.ON) Color(0xFFFFD54F) else Color.White
                    )
                }

                // Self-Timer (Off / 3s / 5s / 10s)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onCycleTimer)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = "Self-Timer",
                        tint = if (settings.selfTimer.seconds > 0) Color(0xFF3DDC84) else Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    if (settings.selfTimer.seconds > 0) {
                        Text(
                            text = settings.selfTimer.label,
                            color = Color(0xFF3DDC84),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }

                // Framing Grid Toggle
                IconButton(onClick = onToggleGrid) {
                    Icon(
                        imageVector = if (settings.showGrid) Icons.Default.GridOn else Icons.Default.GridOff,
                        contentDescription = "Grid Overlay",
                        tint = if (settings.showGrid) Color(0xFF3DDC84) else Color.White
                    )
                }

                // Burst Mode Toggle
                IconButton(onClick = onToggleBurst) {
                    Icon(
                        imageVector = Icons.Default.BurstMode,
                        contentDescription = "Burst Mode",
                        tint = if (settings.burstModeEnabled) Color(0xFFFF8A3D) else Color.White
                    )
                }

                // Settings Sheet Button
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Camera Settings",
                        tint = Color.White
                    )
                }
            }
        }

        // 4. Self-Timer Countdown Overlay
        AnimatedVisibility(
            visible = cameraUiState.countdownSeconds > 0,
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(130.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = cameraUiState.countdownSeconds.toString(),
                    color = Color(0xFF3DDC84),
                    fontSize = 64.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // 5. Status / Burst Progress Pill
        val bannerText = cameraUiState.burstProgress ?: cameraUiState.statusBanner
        AnimatedVisibility(
            visible = bannerText != null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 80.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(50),
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Text(
                    text = bannerText.orEmpty(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }

        // 6. Bottom Camera Bar (Thumbnail of Last Image, Capture Button, Front/Back Toggle)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Active specs indicator pill
            Text(
                text = "${settings.saveLocationMode.label} • ${settings.imageFormat.label} • ${settings.resolution.label}",
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(bottom = 14.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Thumbnail of Last Image
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(2.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                        .background(Color.DarkGray)
                        .clickable {
                            if (latestPhoto != null) {
                                onOpenLatestPhoto(latestPhoto)
                            } else {
                                onOpenGallery()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (latestPhoto != null) {
                        AsyncImage(
                            model = latestPhoto.uri,
                            contentDescription = "Last Captured Photo Thumbnail",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "Open Gallery",
                            tint = Color.White
                        )
                    }
                }

                // Shutter / Capture Button
                Box(
                    modifier = Modifier
                        .size(82.dp)
                        .clip(CircleShape)
                        .border(
                            width = 4.dp,
                            color = if (settings.burstModeEnabled) Color(0xFFFF8A3D) else Color.White,
                            shape = CircleShape
                        )
                        .padding(7.dp)
                        .clip(CircleShape)
                        .background(
                            if (cameraUiState.isCapturing) Color.Gray else Color(0xFF3DDC84)
                        )
                        .clickable(enabled = !cameraUiState.isCapturing) {
                            imageCapture?.let { onCapture(it) }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (cameraUiState.isCapturing && cameraUiState.countdownSeconds == 0) {
                        CircularProgressIndicator(
                            color = Color.Black,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                // Toggle Front / Back Camera
                IconButton(
                    onClick = onToggleLens,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Cameraswitch,
                        contentDescription = "Switch Front/Back Camera",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RuleOfThirdsGridOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.dp.toPx()
        val gridColor = Color.White.copy(alpha = 0.38f)

        val thirdW = size.width / 3f
        val thirdH = size.height / 3f

        // Vertical lines
        drawLine(
            color = gridColor,
            start = Offset(thirdW, 0f),
            end = Offset(thirdW, size.height),
            strokeWidth = strokeWidth
        )
        drawLine(
            color = gridColor,
            start = Offset(thirdW * 2, 0f),
            end = Offset(thirdW * 2, size.height),
            strokeWidth = strokeWidth
        )

        // Horizontal lines
        drawLine(
            color = gridColor,
            start = Offset(0f, thirdH),
            end = Offset(size.width, thirdH),
            strokeWidth = strokeWidth
        )
        drawLine(
            color = gridColor,
            start = Offset(0f, thirdH * 2),
            end = Offset(size.width, thirdH * 2),
            strokeWidth = strokeWidth
        )
    }
}

@Composable
private fun PermissionRationaleView(
    onRequestPermissions: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Camera Permission Required",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "CamCraft needs Camera access to show the live CameraX preview and capture photos. MediaStore saving works automatically without broad storage access.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onRequestPermissions) {
            Text("Grant Camera Permission")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = onBack) {
            Text("Return to Landing Page")
        }
    }
}
