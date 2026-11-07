package com.androidclub.camcraft.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.graphics.RectF
import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.androidclub.camcraft.data.model.AppSettings
import com.androidclub.camcraft.data.model.ExifMetadata
import com.androidclub.camcraft.data.model.FlashModeOption
import com.androidclub.camcraft.data.model.ImageFormatOption
import com.androidclub.camcraft.data.model.PhotoItem
import com.androidclub.camcraft.data.model.ResolutionOption
import com.androidclub.camcraft.data.model.SaveLocationMode
import com.androidclub.camcraft.data.model.SelfTimerOption
import com.androidclub.camcraft.data.model.ThemeMode
import com.androidclub.camcraft.data.repository.LocationRepository
import com.androidclub.camcraft.data.repository.PhotoRepository
import com.androidclub.camcraft.data.repository.SettingsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

data class CameraUiState(
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val isCapturing: Boolean = false,
    val countdownSeconds: Int = 0,
    val burstProgress: String? = null,
    val statusBanner: String? = null
)

class CamCraftViewModel(
    private val settingsRepository: SettingsRepository,
    private val photoRepository: PhotoRepository,
    private val locationRepository: LocationRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings()
    )

    private val _cameraUiState = MutableStateFlow(CameraUiState())
    val cameraUiState: StateFlow<CameraUiState> = _cameraUiState.asStateFlow()

    private val _photos = MutableStateFlow<List<PhotoItem>>(emptyList())
    val photos: StateFlow<List<PhotoItem>> = _photos.asStateFlow()

    private val _selectedPhoto = MutableStateFlow<PhotoItem?>(null)
    val selectedPhoto: StateFlow<PhotoItem?> = _selectedPhoto.asStateFlow()

    private val _selectedExif = MutableStateFlow(ExifMetadata())
    val selectedExif: StateFlow<ExifMetadata> = _selectedExif.asStateFlow()

    private val _isSavingEdit = MutableStateFlow(false)
    val isSavingEdit: StateFlow<Boolean> = _isSavingEdit.asStateFlow()

    init {
        refreshGallery()
    }

    fun refreshGallery() {
        viewModelScope.launch {
            val currentSaf = settings.value.customSafUri
            val loaded = photoRepository.loadAllPhotos(currentSaf)
            _photos.value = loaded
            if (_selectedPhoto.value == null && loaded.isNotEmpty()) {
                _selectedPhoto.value = loaded.first()
            }
        }
    }

    fun selectPhoto(photo: PhotoItem) {
        _selectedPhoto.value = photo
        viewModelScope.launch {
            _selectedExif.value = photoRepository.readExifMetadata(photo)
        }
    }

    fun toggleLensFacing() {
        val current = _cameraUiState.value.lensFacing
        val next = if (current == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        _cameraUiState.value = _cameraUiState.value.copy(lensFacing = next)
    }

    fun cycleFlashMode() {
        viewModelScope.launch {
            settingsRepository.setFlashMode(settings.value.flashMode.next())
        }
    }

    fun cycleSelfTimer() {
        viewModelScope.launch {
            settingsRepository.setSelfTimer(settings.value.selfTimer.next())
        }
    }

    fun toggleGridOverlay() {
        viewModelScope.launch {
            settingsRepository.setShowGrid(!settings.value.showGrid)
        }
    }

    fun toggleBurstMode() {
        viewModelScope.launch {
            settingsRepository.setBurstMode(!settings.value.burstModeEnabled)
        }
    }

    fun cycleThemeMode() {
        viewModelScope.launch {
            settingsRepository.setThemeMode(settings.value.themeMode.next())
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
        }
    }

    fun setSaveLocationMode(mode: SaveLocationMode) {
        viewModelScope.launch {
            settingsRepository.setSaveLocationMode(mode)
            refreshGallery()
        }
    }

    fun setCustomSafFolder(uri: Uri) {
        viewModelScope.launch {
            settingsRepository.setCustomSafFolder(uri)
            refreshGallery()
            postBanner("Custom SAF save folder updated")
        }
    }

    fun setImageFormat(format: ImageFormatOption) {
        viewModelScope.launch {
            settingsRepository.setImageFormat(format)
        }
    }

    fun setResolution(resolution: ResolutionOption) {
        viewModelScope.launch {
            settingsRepository.setResolution(resolution)
        }
    }

    fun setGeotagging(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setGeotagging(enabled)
        }
    }

    /**
     * Triggers photo capture with optional Self-Timer countdown (3s/5s/10s),
     * Burst Mode continuous capture, and GPS geotagging.
     */
    fun capturePhoto(context: Context, imageCapture: ImageCapture) {
        if (_cameraUiState.value.isCapturing) return

        viewModelScope.launch {
            val activeSettings = settings.value
            _cameraUiState.value = _cameraUiState.value.copy(isCapturing = true)

            // 1. Optional Self-Timer Countdown
            val timerSec = activeSettings.selfTimer.seconds
            if (timerSec > 0) {
                for (remaining in timerSec downTo 1) {
                    _cameraUiState.value = _cameraUiState.value.copy(countdownSeconds = remaining)
                    delay(1000L)
                }
                _cameraUiState.value = _cameraUiState.value.copy(countdownSeconds = 0)
            }

            // 2. Fetch GPS coordinates if geotagging is enabled
            val location = if (activeSettings.geotaggingEnabled) {
                locationRepository.getCurrentLocation()
            } else null

            val lensLabel = if (_cameraUiState.value.lensFacing == CameraSelector.LENS_FACING_FRONT) {
                "Front Lens"
            } else {
                "Back Lens"
            }

            // 3. Single shot or Burst Mode capture loop
            val shots = if (activeSettings.burstModeEnabled) activeSettings.burstCount else 1
            var lastSaved: PhotoItem? = null

            for (shotIndex in 1..shots) {
                if (shots > 1) {
                    _cameraUiState.value = _cameraUiState.value.copy(
                        burstProgress = "Burst $shotIndex / $shots"
                    )
                }

                val tempFile = File.createTempFile("camcraft_raw_", ".jpg", context.cacheDir)
                val capturedOk = takeSinglePictureToTempFile(context, imageCapture, tempFile)

                if (capturedOk) {
                    val result = photoRepository.processAndSaveCapturedFile(
                        tempCaptureFile = tempFile,
                        settings = activeSettings,
                        location = location,
                        lensDescription = lensLabel,
                        burstIndex = if (shots > 1) shotIndex else null
                    )
                    result.onSuccess { item ->
                        lastSaved = item
                    }.onFailure { err ->
                        postBanner("Save error: ${err.localizedMessage ?: "Unknown"}")
                    }
                } else {
                    tempFile.delete()
                }

                if (shots > 1 && shotIndex < shots) {
                    delay(160L)
                }
            }

            _cameraUiState.value = _cameraUiState.value.copy(
                isCapturing = false,
                burstProgress = null
            )

            refreshGallery()
            lastSaved?.let { saved ->
                _selectedPhoto.value = saved
                val msg = if (shots > 1) {
                    "Saved $shots burst photos (${activeSettings.saveLocationMode.label})"
                } else {
                    "Saved ${saved.displayName}"
                }
                postBanner(msg)
            }
        }
    }

    private suspend fun takeSinglePictureToTempFile(
        context: Context,
        imageCapture: ImageCapture,
        tempFile: File
    ): Boolean = suspendCancellableCoroutine { cont ->
        val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    if (cont.isActive) cont.resume(true)
                }

                override fun onError(exception: ImageCaptureException) {
                    if (cont.isActive) cont.resume(false)
                }
            }
        )
    }

    fun applyCropAndRotate(
        photo: PhotoItem,
        rotationDegrees: Float,
        flipHorizontal: Boolean,
        cropRect: RectF,
        onComplete: (PhotoItem) -> Unit
    ) {
        viewModelScope.launch {
            _isSavingEdit.value = true
            val result = photoRepository.saveEditedPhoto(
                sourcePhoto = photo,
                rotationDegrees = rotationDegrees,
                flipHorizontal = flipHorizontal,
                normalizedCropRect = cropRect,
                settings = settings.value
            )
            _isSavingEdit.value = false
            result.onSuccess { editedItem ->
                refreshGallery()
                selectPhoto(editedItem)
                postBanner("Saved edited image: ${editedItem.displayName}")
                onComplete(editedItem)
            }.onFailure { err ->
                postBanner("Edit failed: ${err.localizedMessage}")
            }
        }
    }

    fun deletePhoto(photo: PhotoItem, onDeleted: () -> Unit) {
        viewModelScope.launch {
            val ok = photoRepository.deletePhoto(photo)
            if (ok) {
                refreshGallery()
                onDeleted()
                postBanner("Deleted ${photo.displayName}")
            }
        }
    }

    fun buildShareIntent(photo: PhotoItem): Intent {
        return photoRepository.createShareIntent(photo)
    }

    fun clearBanner() {
        _cameraUiState.value = _cameraUiState.value.copy(statusBanner = null)
    }

    private fun postBanner(message: String) {
        viewModelScope.launch {
            _cameraUiState.value = _cameraUiState.value.copy(statusBanner = message)
            delay(3200L)
            if (_cameraUiState.value.statusBanner == message) {
                _cameraUiState.value = _cameraUiState.value.copy(statusBanner = null)
            }
        }
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val photoRepository: PhotoRepository,
        private val locationRepository: LocationRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CamCraftViewModel(
                settingsRepository = settingsRepository,
                photoRepository = photoRepository,
                locationRepository = locationRepository
            ) as T
        }
    }
}
