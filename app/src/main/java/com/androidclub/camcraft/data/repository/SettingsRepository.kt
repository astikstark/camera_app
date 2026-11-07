package com.androidclub.camcraft.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.documentfile.provider.DocumentFile
import com.androidclub.camcraft.data.model.AppSettings
import com.androidclub.camcraft.data.model.FlashModeOption
import com.androidclub.camcraft.data.model.ImageFormatOption
import com.androidclub.camcraft.data.model.ResolutionOption
import com.androidclub.camcraft.data.model.SaveLocationMode
import com.androidclub.camcraft.data.model.SelfTimerOption
import com.androidclub.camcraft.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "camcraft_settings")

/**
 * Repository managing persistent camera, storage, and UI preferences via Jetpack DataStore.
 */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val SAVE_LOCATION_MODE = stringPreferencesKey("save_location_mode")
        val CUSTOM_SAF_URI = stringPreferencesKey("custom_saf_uri")
        val CUSTOM_SAF_NAME = stringPreferencesKey("custom_saf_name")
        val IMAGE_FORMAT = stringPreferencesKey("image_format")
        val RESOLUTION = stringPreferencesKey("resolution")
        val FLASH_MODE = stringPreferencesKey("flash_mode")
        val SELF_TIMER = stringPreferencesKey("self_timer")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val BURST_MODE = booleanPreferencesKey("burst_mode")
        val GEOTAGGING = booleanPreferencesKey("geotagging")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            saveLocationMode = prefs[Keys.SAVE_LOCATION_MODE]?.let {
                runCatching { SaveLocationMode.valueOf(it) }.getOrNull()
            } ?: SaveLocationMode.PUBLIC_MEDIASTORE,
            customSafUri = prefs[Keys.CUSTOM_SAF_URI],
            customSafDisplayName = prefs[Keys.CUSTOM_SAF_NAME],
            imageFormat = prefs[Keys.IMAGE_FORMAT]?.let {
                runCatching { ImageFormatOption.valueOf(it) }.getOrNull()
            } ?: ImageFormatOption.JPEG,
            resolution = prefs[Keys.RESOLUTION]?.let {
                runCatching { ResolutionOption.valueOf(it) }.getOrNull()
            } ?: ResolutionOption.FHD_1080P,
            flashMode = prefs[Keys.FLASH_MODE]?.let {
                runCatching { FlashModeOption.valueOf(it) }.getOrNull()
            } ?: FlashModeOption.AUTO,
            SelfTimerOption.entries.find { it.name == prefs[Keys.SELF_TIMER] } ?: SelfTimerOption.OFF,
            showGrid = prefs[Keys.SHOW_GRID] ?: true,
            burstModeEnabled = prefs[Keys.BURST_MODE] ?: false,
            geotaggingEnabled = prefs[Keys.GEOTAGGING] ?: false,
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.DARK
        )
    }

    suspend fun setSaveLocationMode(mode: SaveLocationMode) {
        context.dataStore.edit { it[Keys.SAVE_LOCATION_MODE] = mode.name }
    }

    suspend fun setCustomSafFolder(treeUri: Uri) {
        // Persist read/write permission across device reboots
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        val docFile = DocumentFile.fromTreeUri(context, treeUri)
        val folderName = docFile?.name ?: treeUri.lastPathSegment ?: "Custom Folder"

        context.dataStore.edit { prefs ->
            prefs[Keys.CUSTOM_SAF_URI] = treeUri.toString()
            prefs[Keys.CUSTOM_SAF_NAME] = folderName
            prefs[Keys.SAVE_LOCATION_MODE] = SaveLocationMode.CUSTOM_SAF.name
        }
    }

    suspend fun setImageFormat(format: ImageFormatOption) {
        context.dataStore.edit { it[Keys.IMAGE_FORMAT] = format.name }
    }

    suspend fun setResolution(resolution: ResolutionOption) {
        context.dataStore.edit { it[Keys.RESOLUTION] = resolution.name }
    }

    suspend fun setFlashMode(flashMode: FlashModeOption) {
        context.dataStore.edit { it[Keys.FLASH_MODE] = flashMode.name }
    }

    suspend fun setSelfTimer(timer: SelfTimerOption) {
        context.dataStore.edit { it[Keys.SELF_TIMER] = timer.name }
    }

    suspend fun setShowGrid(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_GRID] = show }
    }

    suspend fun setBurstMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BURST_MODE] = enabled }
    }

    suspend fun setGeotagging(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GEOTAGGING] = enabled }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = themeMode.name }
    }
}
