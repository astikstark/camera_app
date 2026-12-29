# CamCraft

**CamCraft** (`com.androidclub.camcraft`) is an Android camera and photo editor app built with Kotlin, CameraX, Jetpack Compose (Material 3), and an MVVM + Repository structure.

## Features

### Home & Navigation (`LandingScreen.kt`)
- **Open Camera**: Opens the CameraX viewfinder with the active resolution and format displayed.
- **Saved Photos**: Opens the gallery showing images saved across all configured storage locations.
- Top-bar controls for switching **Light / Dark / System** theme and opening **Settings**.

### Camera Viewfinder (`CameraScreen.kt`)
- **Permissions**: Requests `CAMERA`, scoped media read access, and optional `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` with a rationale prompt.
- **CameraX Preview**: Full-screen `PreviewView` with tap-to-focus (`FocusMeteringAction`).
- **Front / Back Toggle**: Switches between `LENS_FACING_BACK` and `LENS_FACING_FRONT`.
- **Flash Mode**: Cycles through Auto, On, and Off (`ImageCapture.FLASH_MODE_*`).
- **Last Photo Thumbnail**: Bottom-left preview thumbnail linking to the detail and edit screen.
- **Settings Sheet (`SettingsSheet.kt`)**: Sets save location, image format (`JPEG`, `PNG`, `WebP`), and target resolution (`720p HD`, `1080p Full HD`, `4K UHD`).
- **Self-Timer**: Off, 3s, 5s, or 10s countdown overlay before capture.
- **Framing Grid**: Toggleable 3x3 rule-of-thirds overlay on `PreviewView`.
- **Burst Mode**: 4-shot continuous capture with progress indicator.
- **GPS Geotagging**: Writes latitude and longitude into photo EXIF headers via `LocationRepository`.

### Storage (`PhotoRepository.kt`)
- **Public Gallery (`MediaStore > Pictures > CamCraft`)**: Writes via scoped `MediaStore` (`RELATIVE_PATH = "Pictures/CamCraft"` and `IS_PENDING`) without legacy broad storage permissions on Android 10+.
- **Custom Folder via SAF (`DocumentFile`)**: Uses `ActivityResultContracts.OpenDocumentTree` and `takePersistableUriPermission` to save into a user-chosen folder.
- **Private App Folder (`filesDir/CamCraft`)**: Keeps photos inside app storage (hidden from the system gallery) and shares via `FileProvider`.

### Image Editing & EXIF (`PhotoDetailAndEditScreen.kt`)
- **Crop**: Presets (**Free**, **1:1**, **3:4**, **4:3**, **16:9**) with an inset slider and frame preview.
- **Rotate & Mirror**: `-90°`, `+90°`, and horizontal flip using Android `Matrix` and `Bitmap`.
- **EXIF Metadata**: Reads and writes `ExifInterface` fields including timestamp (`TAG_DATETIME_ORIGINAL`), GPS coordinates (`latLong`), resolution, camera model, and file path.
- **Share**: Opens the Android share sheet (`Intent.ACTION_SEND`) with `FLAG_GRANT_READ_URI_PERMISSION`.

### Theme Persistence
- Stores System, Light, or Dark theme choice in DataStore and applies Material 3 color schemes.

## Tech Stack

| Layer | Libraries / APIs |
| :--- | :--- |
| **Language** | Kotlin 2.0 (`jvmTarget = 17`) |
| **Camera** | AndroidX CameraX (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`) |
| **UI** | Jetpack Compose, Material 3, Navigation Compose, Coil (`AsyncImage`) |
| **State** | `CamCraftViewModel` with Kotlin Coroutines and `StateFlow` |
| **Data** | `PhotoRepository`, `SettingsRepository` (DataStore), `LocationRepository` |
| **Storage** | `MediaStore` (`Pictures/CamCraft`), `DocumentFile` (SAF), `filesDir` + `FileProvider` |
| **Editing & EXIF** | Android `Bitmap` / `Matrix` and `androidx.exifinterface:exifinterface` |

## Project Structure

```text
camera_app/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
│       └── gradle-wrapper.properties
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── java/com/androidclub/camcraft/
        │   │   ├── CamCraftApplication.kt
        │   │   ├── MainActivity.kt
        │   │   ├── data/
        │   │   │   ├── model/
        │   │   │   │   ├── AppSettings.kt
        │   │   │   │   └── PhotoItem.kt
        │   │   │   └── repository/
        │   │   │       ├── LocationRepository.kt
        │   │   │       ├── PhotoRepository.kt
        │   │   │       └── SettingsRepository.kt
        │   │   └── ui/
        │   │       ├── screens/
        │   │       │   ├── CameraScreen.kt
        │   │       │   ├── GalleryScreen.kt
        │   │       │   ├── LandingScreen.kt
        │   │       │   ├── PhotoDetailAndEditScreen.kt
        │   │       │   └── SettingsSheet.kt
        │   │       ├── theme/
        │   │       │   ├── Color.kt
        │   │       │   └── Theme.kt
        │   │       └── viewmodel/
        │   │           └── CamCraftViewModel.kt
        │   └── res/
        │       ├── drawable/
        │       │   └── ic_launcher_foreground.xml
        │       ├── values/
        │       │   ├── strings.xml
        │       │   └── themes.xml
        │       └── xml/
        │           └── file_paths.xml
        └── test/java/com/androidclub/camcraft/
            └── AppSettingsTest.kt
```

## Running in Android Studio

1. Clone this repository (or extract the project folder locally).
2. Open **Android Studio Ladybug (2024.2.1)** or newer, click **Open**, and select the project root directory.
3. Let Gradle sync from `gradle/libs.versions.toml`, pick a device or emulator (API 26+), and run (`Shift + F10`).
