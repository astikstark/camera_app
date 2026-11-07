package com.androidclub.camcraft.data.model

import android.net.Uri

/**
 * Represents a captured photo stored in MediaStore, a custom SAF directory, or internal storage.
 */
data class PhotoItem(
    val id: String,
    val uri: Uri,
    val displayName: String,
    val dateAddedMillis: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val storageSource: SaveLocationMode,
    val relativePath: String
)

/**
 * Parsed EXIF metadata for display in the Photo Detail & Editor screen.
 */
data class ExifMetadata(
    val dateTimeOriginal: String = "Unavailable",
    val resolution: String = "Unknown",
    val cameraModel: String = "CamCraft CameraX",
    val orientationDegrees: Int = 0,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val iso: String? = null,
    val exposureTime: String? = null,
    val focalLength: String? = null
) {
    val hasGeotag: Boolean
        get() = latitude != null && longitude != null

    val formattedGeotag: String
        get() = if (latitude != null && longitude != null) {
            String.format("%.5f°, %.5f°", latitude, longitude)
        } else {
            "No GPS geotag recorded"
        }
}

/**
 * Aspect ratio presets for cropping images.
 */
enum class CropAspectPreset(val label: String, val ratio: Float?) {
    FREE("Free", null),
    SQUARE_1_1("1:1", 1f),
    PORTRAIT_3_4("3:4", 3f / 4f),
    LANDSCAPE_4_3("4:3", 4f / 3f),
    WIDE_16_9("16:9", 16f / 9f)
}
