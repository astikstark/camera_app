package com.androidclub.camcraft.ui.screens

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Rotate90DegreesCcw
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.androidclub.camcraft.data.model.CropAspectPreset
import com.androidclub.camcraft.data.model.ExifMetadata
import com.androidclub.camcraft.data.model.PhotoItem

/**
 * Extra Functional Requirement: Image Editing & Sharing + EXIF Data Display
 * - Crop (Aspect Ratio presets + custom inset controls)
 * - Rotate (-90°, +90°, Flip Horizontal)
 * - Share captured/edited images via Android Share Sheet
 * - Display EXIF metadata (timestamp, GPS geotag, resolution, storage path, camera model)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PhotoDetailAndEditScreen(
    photo: PhotoItem,
    exif: ExifMetadata,
    isSavingEdit: Boolean,
    onBack: () -> Unit,
    onShare: (PhotoItem) -> Unit,
    onDelete: (PhotoItem) -> Unit,
    onSaveEdit: (rotationDegrees: Float, flipHorizontal: Boolean, cropRect: RectF) -> Unit
) {
    var rotationDegrees by remember(photo.id) { mutableFloatStateOf(0f) }
    var flipHorizontal by remember(photo.id) { mutableStateOf(false) }
    var selectedAspect by remember(photo.id) { mutableStateOf(CropAspectPreset.FREE) }
    var cropMargin by remember(photo.id) { mutableFloatStateOf(0f) }
    var showExifCard by remember { mutableStateOf(true) }

    val normalizedCropRect = remember(selectedAspect, cropMargin) {
        computeCropRect(selectedAspect, cropMargin)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = photo.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = photo.relativePath,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showExifCard = !showExifCard }) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Toggle EXIF Info"
                        )
                    }
                    IconButton(onClick = { onShare(photo) }) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share Image"
                        )
                    }
                    IconButton(onClick = { onDelete(photo) }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Image",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Interactive Image Preview with Live Rotation, Flip & Crop Frame Overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = photo.uri,
                    contentDescription = photo.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationZ = rotationDegrees
                            scaleX = if (flipHorizontal) -1f else 1f
                        }
                )

                // Visual Crop Frame Overlay
                if (selectedAspect != CropAspectPreset.FREE || cropMargin > 0f) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val left = normalizedCropRect.left * size.width
                        val top = normalizedCropRect.top * size.height
                        val width = normalizedCropRect.width() * size.width
                        val height = normalizedCropRect.height() * size.height

                        drawRect(
                            color = Color(0xFF3DDC84),
                            topLeft = Offset(left, top),
                            size = Size(width, height),
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                }
            }

            // 2. EXIF Data Display Card (Timestamp, GPS Geotag, Resolution, Camera Info)
            if (showExifCard) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "EXIF Metadata & Storage Info",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Timestamp: ${exif.dateTimeOriginal}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "GPS Geotag: ${exif.formattedGeotag}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (exif.hasGeotag) FontWeight.SemiBold else FontWeight.Normal
                        )
                        Text(
                            text = "Dimensions: ${exif.resolution} • Size: ${photo.sizeBytes / 1024} KB",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Camera: ${exif.cameraModel} • Path: ${photo.relativePath}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // 3. Rotate & Flip Controls
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Rotate & Flip",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { rotationDegrees = (rotationDegrees - 90f) % 360f },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Rotate90DegreesCcw, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("-90°")
                        }
                        OutlinedButton(
                            onClick = { rotationDegrees = (rotationDegrees + 90f) % 360f },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Rotate90DegreesCw, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("+90°")
                        }
                        OutlinedButton(
                            onClick = { flipHorizontal = !flipHorizontal },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Flip, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Mirror")
                        }
                    }

                    // 4. Crop Aspect Ratio & Inset Controls
                    Text(
                        text = "Crop Aspect Ratio & Framing",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CropAspectPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = selectedAspect == preset,
                                onClick = { selectedAspect = preset },
                                label = { Text(preset.label) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Crop,
                                        contentDescription = null
                                    )
                                }
                            )
                        }
                    }

                    Text(
                        text = "Crop Zoom / Inset: ${(cropMargin * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        value = cropMargin,
                        onValueChange = { cropMargin = it },
                        valueRange = 0f..0.35f
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                rotationDegrees = 0f
                                flipHorizontal = false
                                selectedAspect = CropAspectPreset.FREE
                                cropMargin = 0f
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Reset")
                        }

                        Button(
                            onClick = {
                                onSaveEdit(rotationDegrees, flipHorizontal, normalizedCropRect)
                            },
                            enabled = !isSavingEdit,
                            modifier = Modifier.weight(1.5f)
                        ) {
                            if (isSavingEdit) {
                                CircularProgressIndicator(
                                    modifier = Modifier.height(18.dp).width(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.Save, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Save Edited Copy")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

private fun computeCropRect(preset: CropAspectPreset, margin: Float): RectF {
    val baseLeft = margin
    val baseTop = margin
    val baseRight = 1f - margin
    val baseBottom = 1f - margin
    val availableW = baseRight - baseLeft
    val availableH = baseBottom - baseTop

    val ratio = preset.ratio ?: return RectF(baseLeft, baseTop, baseRight, baseBottom)

    val boxW: Float
    val boxH: Float
    if (ratio >= 1f) {
        boxW = availableW
        boxH = (availableW / ratio).coerceAtMost(availableH)
    } else {
        boxH = availableH
        boxW = (availableH * ratio).coerceAtMost(availableW)
    }

    val centerX = 0.5f
    val centerY = 0.5f
    return RectF(
        centerX - boxW / 2f,
        centerY - boxH / 2f,
        centerX + boxW / 2f,
        centerY + boxH / 2f
    )
}
