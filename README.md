# CamCraft — Full-Featured CameraX & Photo Studio Application

**CamCraft** (`com.androidclub.camcraft`) is an Android camera and photo-editing application built with **Kotlin**, **CameraX**, **Jetpack Compose (Material 3)**, and the **MVVM + Repository** architecture. It implements every core requirement, storage/permission rule, EXIF & image editing capability, and optional add-on feature from the Android Club project specification.

## Features Implemented

### 1. Core Features
- **Landing Page (`LandingScreen.kt`)**:
  - **1. Open Camera**: Launches the live CameraX viewfinder with active resolution and image format badges.
  - **2. Saved Photos**: Opens the in-app gallery displaying all previously captured and edited images across storage locations.
  - Quick top-bar controls for toggling **Light / Dark / System Theme** and opening the **Camera & Storage Settings** sheet.
- **Camera Capture Flow (`CameraScreen.kt`)**:
  - **Runtime Permissions**: Requests `CAMERA`, scoped media read access, and optional `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` with a clean permission rationale screen.
  - **Live CameraX PreviewView**: Full-bleed viewfinder supporting **tap-to-focus** (`FocusMeteringAction`).
  - **Toggle Front / Back Camera**: Instant lens switching (`LENS_FACING_BACK` / `LENS_FACING_FRONT`).
  - **Flash Mode Toggle**: Cycles between **Auto**, **On**, and **Off** (`ImageCapture.FLASH_MODE_*`).
  - **Thumbnail of Last Captured Image**: Live bottom-left preview thumbnail that jumps directly to the photo detail & editor view.
  - **Settings Modal (`SettingsSheet.kt`)**: Configure **Save Location**, **Image Format** (`JPEG`, `PNG`, `WebP`), and **Target Resolution** (`720p HD`, `1080p Full HD`, `4K UHD`).
- **Save Location Options (`PhotoRepository.kt`)**:
  - **Default Public Path (`MediaStore > Pictures > CamCraft`)**: Uses scoped `MediaStore` with `RELATIVE_PATH = "Pictures/CamCraft"` and `IS_PENDING` without requiring broad storage permissions.
  - **Custom Folder via SAF (`DocumentFile`)**: Uses `ActivityResultContracts.OpenDocumentTree` and `takePersistableUriPermission` so users can save directly into any custom folder on the device.
  - **Private Internal App Folder (`filesDir/CamCraft`)**: Stores photos privately inside the application sandbox (hidden from the public gallery) while still allowing secure sharing via `FileProvider`.

### 2. Extra Functional Requirements
- **Storage & Permissions**: Zero reliance on deprecated broad storage permissions on Android 10+; seamless `MediaStore` + `Storage Access Framework (SAF)` integration.
- **Image Editing & Sharing (`PhotoDetailAndEditScreen.kt`)**:
  - **Crop**: Aspect ratio presets (**Free**, **1:1 Square**, **3:4**, **4:3**, **16:9**) plus an interactive crop inset slider and live on-canvas frame preview.
  - **Rotate & Mirror**: `-90°`, `+90°`, and horizontal flip transformations via Android `Matrix` & `Bitmap` processing.
  - **EXIF Metadata Inspector**: Reads and writes `ExifInterface` attributes including **Original Timestamp** (`TAG_DATETIME_ORIGINAL`), **GPS Geotag Coordinates** (`latLong`), **Resolution**, **Camera Lens/Model**, and **Storage Path**.
  - **Share**: Launches the native Android share sheet (`Intent.ACTION_SEND`) with `FLAG_GRANT_READ_URI_PERMISSION`.

### 3. Optional Add-On Features (All Included)
- **Self-Timer**: Configurable **Off**, **3s**, **5s**, or **10s** countdown delay with an animated center-screen timer overlay before shutter capture.
- **Light / Dark Theme Toggle**: Persisted theme mode (**System**, **Light**, **Dark**) powered by Material 3 color schemes and DataStore.
- **Grid Overlay for Framing**: Toggleable **3×3 Rule-of-Thirds** framing grid rendered over the `PreviewView`.
- **Burst Mode / Continuous Capture**: Rapid multi-shot burst mode (**4x continuous capture**) with live progress indicator.
- **GPS-Based Geotagging**: Embeds live GPS latitude and longitude coordinates into saved photo EXIF headers via `LocationRepository`.

## Tech Stack & Architecture

| Layer | Technology Used |
| :--- | :--- |
| **Language** | Kotlin 2.0 (`jvmTarget = 17`) |
| **Camera Engine** | AndroidX CameraX (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`) |
| **UI Toolkit** | Jetpack Compose + Material 3 + Navigation Compose + Coil (`AsyncImage`) |
| **State Management** | MVVM with `CamCraftViewModel` + Kotlin Coroutines & `StateFlow` |
| **Repositories** | `PhotoRepository`, `SettingsRepository` (Jetpack DataStore), `LocationRepository` |
| **Storage APIs** | `MediaStore` (`Pictures/CamCraft`), `DocumentFile` (SAF), Internal `filesDir` + `FileProvider` |
| **Image Editing & EXIF** | Android `Bitmap` / `Matrix` transformation + `androidx.exifinterface:exifinterface` |

## Project Folder Structure

```text
CamCraft/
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

## Getting Started in Android Studio

1. **Extract the Project Archive**:
   Unzip `CamCraft-Android-Project.zip` to a local folder.
2. **Open in Android Studio**:
   Launch **Android Studio Ladybug (2024.2.1)** or newer, select **Open**, and choose the `CamCraft` root directory.
3. **Sync Gradle & Run**:
   Allow Android Studio to download the Gradle distribution and sync dependencies from `gradle/libs.versions.toml`, then select a physical Android device or emulator (API 26+) and click **Run (`Shift + F10`)**.
