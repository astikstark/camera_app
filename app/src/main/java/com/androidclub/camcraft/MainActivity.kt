package com.androidclub.camcraft

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.androidclub.camcraft.ui.screens.CameraScreen
import com.androidclub.camcraft.ui.screens.GalleryScreen
import com.androidclub.camcraft.ui.screens.LandingScreen
import com.androidclub.camcraft.ui.screens.PhotoDetailAndEditScreen
import com.androidclub.camcraft.ui.screens.SettingsSheet
import com.androidclub.camcraft.ui.theme.CamCraftTheme
import com.androidclub.camcraft.ui.viewmodel.CamCraftViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as CamCraftApplication
        val factory = CamCraftViewModel.Factory(
            settingsRepository = app.settingsRepository,
            photoRepository = app.photoRepository,
            locationRepository = app.locationRepository
        )

        setContent {
            val viewModel: CamCraftViewModel = viewModel(factory = factory)
            val settings by viewModel.settings.collectAsState()

            CamCraftTheme(themeMode = settings.themeMode) {
                CamCraftApp(viewModel = viewModel)
            }
        }
    }
}

private object Routes {
    const val LANDING = "landing"
    const val CAMERA = "camera"
    const val GALLERY = "gallery"
    const val PHOTO_DETAIL = "photo_detail"
}

@Composable
fun CamCraftApp(viewModel: CamCraftViewModel) {
    val navController = rememberNavController()
    val context = LocalContext.current

    val settings by viewModel.settings.collectAsState()
    val cameraUiState by viewModel.cameraUiState.collectAsState()
    val photos by viewModel.photos.collectAsState()
    val selectedPhoto by viewModel.selectedPhoto.collectAsState()
    val selectedExif by viewModel.selectedExif.collectAsState()
    val isSavingEdit by viewModel.isSavingEdit.collectAsState()

    var showSettingsSheet by remember { mutableStateOf(false) }

    NavHost(
        navController = navController,
        startDestination = Routes.LANDING
    ) {
        composable(Routes.LANDING) {
            LandingScreen(
                settings = settings,
                photos = photos,
                onOpenCamera = { navController.navigate(Routes.CAMERA) },
                onOpenGallery = {
                    viewModel.refreshGallery()
                    navController.navigate(Routes.GALLERY)
                },
                onOpenSettings = { showSettingsSheet = true },
                onToggleTheme = { viewModel.cycleThemeMode() }
            )
        }

        composable(Routes.CAMERA) {
            CameraScreen(
                settings = settings,
                cameraUiState = cameraUiState,
                latestPhoto = photos.firstOrNull(),
                onBack = { navController.popBackStack() },
                onCapture = { imageCapture ->
                    viewModel.capturePhoto(context, imageCapture)
                },
                onToggleLens = { viewModel.toggleLensFacing() },
                onCycleFlash = { viewModel.cycleFlashMode() },
                onCycleTimer = { viewModel.cycleSelfTimer() },
                onToggleGrid = { viewModel.toggleGridOverlay() },
                onToggleBurst = { viewModel.toggleBurstMode() },
                onOpenSettings = { showSettingsSheet = true },
                onOpenLatestPhoto = { latest ->
                    viewModel.selectPhoto(latest)
                    navController.navigate(Routes.PHOTO_DETAIL)
                },
                onOpenGallery = {
                    viewModel.refreshGallery()
                    navController.navigate(Routes.GALLERY)
                }
            )
        }

        composable(Routes.GALLERY) {
            GalleryScreen(
                photos = photos,
                onBack = { navController.popBackStack() },
                onOpenCamera = { navController.navigate(Routes.CAMERA) },
                onRefresh = { viewModel.refreshGallery() },
                onSelectPhoto = { item ->
                    viewModel.selectPhoto(item)
                    navController.navigate(Routes.PHOTO_DETAIL)
                }
            )
        }

        composable(Routes.PHOTO_DETAIL) {
            val activePhoto = selectedPhoto ?: photos.firstOrNull()
            if (activePhoto != null) {
                PhotoDetailAndEditScreen(
                    photo = activePhoto,
                    exif = selectedExif,
                    isSavingEdit = isSavingEdit,
                    onBack = { navController.popBackStack() },
                    onShare = { item ->
                        context.startActivity(viewModel.buildShareIntent(item))
                    },
                    onDelete = { item ->
                        viewModel.deletePhoto(item) {
                            navController.popBackStack()
                        }
                    },
                    onSaveEdit = { rotation, flipH, rect ->
                        viewModel.applyCropAndRotate(
                            photo = activePhoto,
                            rotationDegrees = rotation,
                            flipHorizontal = flipH,
                            cropRect = rect
                        ) {
                            // Selection automatically updated to newly saved edited image
                        }
                    }
                )
            }
        }
    }

    if (showSettingsSheet) {
        SettingsSheet(
            settings = settings,
            onDismiss = { showSettingsSheet = false },
            onSelectSaveMode = { viewModel.setSaveLocationMode(it) },
            onSelectCustomSafUri = { viewModel.setCustomSafFolder(it) },
            onSelectFormat = { viewModel.setImageFormat(it) },
            onSelectResolution = { viewModel.setResolution(it) },
            onToggleGeotagging = { viewModel.setGeotagging(it) },
            onSelectTheme = { viewModel.setThemeMode(it) }
        )
    }
}
