package com.androidclub.camcraft.data.model

import android.util.Size
import androidx.camera.core.ImageCapture

/**
 * Storage destination options for captured photos.
 */
enum class SaveLocationMode(val label: String, val description: String) {
    PUBLIC_MEDIASTORE(
        label = "Public Gallery (MediaStore)",
        description = "Pictures/CamCraft (Visible in system gallery without broad storage permission)"
    ),
    CUSTOM_SAF(
        label = "Custom Folder (SAF)",
        description = "User-selected directory via Storage Access Framework"
    ),
    PRIVATE_INTERNAL(
        label = "Private App Folder",
        description = "Internal app sandbox (Hidden from public gallery)"
    )
}

/**
 * Output image encoding formats.
 */
enum class ImageFormatOption(
    val label: String,
    val extension: String,
    val mimeType: String
) {
    JPEG("JPEG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png"),
    WEBP("WebP", "webp", "image/webp")
}

/**
 * Target capture resolutions.
 */
enum class ResolutionOption(
    val label: String,
    val width: Int,
    val height: Int
) {
    HD_720P("HD (1280 × 720)", 1280, 720),
    FHD_1080P("Full HD (1920 × 1080)", 1920, 1080),
    UHD_4K("4K UHD (3840 × 2160)", 3840, 2160);

    fun toSize(): Size = Size(width, height)
}

/**
 * Camera flash modes mapped to CameraX ImageCapture constants.
 */
enum class FlashModeOption(val label: String, val cameraXMode: Int) {
    AUTO("Auto", ImageCapture.FLASH_MODE_AUTO),
    ON("On", ImageCapture.FLASH_MODE_ON),
    OFF("Off", ImageCapture.FLASH_MODE_OFF);

    fun next(): FlashModeOption = when (this) {
        AUTO -> ON
        ON -> OFF
        OFF -> AUTO
    }
}

/**
 * App-wide Light / Dark theme preference.
 */
enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light Theme"),
    DARK("Dark Theme");

    fun next(): ThemeMode = when (this) {
        SYSTEM -> DARK
        DARK -> LIGHT
        LIGHT -> SYSTEM
    }
}

/**
 * Self-timer options in seconds before shutter fires.
 */
enum class SelfTimerOption(val seconds: Int, val label: String) {
    OFF(0, "Off"),
    THREE_SEC(3, "3s"),
    FIVE_SEC(5, "5s"),
    TEN_SEC(10, "10s");

    fun next(): SelfTimerOption = when (this) {
        OFF -> THREE_SEC
        THREE_SEC -> FIVE_SEC
        FIVE_SEC -> TEN_SEC
        TEN_SEC -> OFF
    }
}

/**
 * Immutable state snapshot of all user-configurable settings.
 */
data class AppSettings(
    val saveLocationMode: SaveLocationMode = SaveLocationMode.PUBLIC_MEDIASTORE,
    val customSafUri: String? = null,
    val customSafDisplayName: String? = null,
    val imageFormat: ImageFormatOption = ImageFormatOption.JPEG,
    val resolution: ResolutionOption = ResolutionOption.FHD_1080P,
    val flashMode: FlashModeOption = FlashModeOption.AUTO,
    val selfTimer: SelfTimerOption = SelfTimerOption.OFF,
    val showGrid: Boolean = true,
    val burstModeEnabled: Boolean = false,
    val burstCount: Int = 4,
    val geotaggingEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK
)
