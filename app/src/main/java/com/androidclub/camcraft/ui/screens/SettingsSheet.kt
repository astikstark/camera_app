package com.androidclub.camcraft.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.androidclub.camcraft.data.model.AppSettings
import com.androidclub.camcraft.data.model.ImageFormatOption
import com.androidclub.camcraft.data.model.ResolutionOption
import com.androidclub.camcraft.data.model.SaveLocationMode
import com.androidclub.camcraft.data.model.ThemeMode

/**
 * Settings Sheet allowing users to configure:
 * - Save Location (MediaStore > Pictures > CamCraft, Custom SAF folder, or Private Internal folder)
 * - Image Format (JPEG, PNG, WebP)
 * - Capture Resolution (720p, 1080p, 4K)
 * - GPS Geotagging & Theme Mode
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSelectSaveMode: (SaveLocationMode) -> Unit,
    onSelectCustomSafUri: (Uri) -> Unit,
    onSelectFormat: (ImageFormatOption) -> Unit,
    onSelectResolution: (ResolutionOption) -> Unit,
    onToggleGeotagging: (Boolean) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            onSelectCustomSafUri(treeUri)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Camera & Storage Settings",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            // 1. Save Location Options
            Text(
                text = "Save Location",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            SaveLocationMode.entries.forEach { mode ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = settings.saveLocationMode == mode,
                        onClick = { onSelectSaveMode(mode) }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = mode.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { safFolderLauncher.launch(null) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp)
                )
                val folderText = settings.customSafDisplayName?.let {
                    "Custom SAF Folder: $it (Tap to Change)"
                } ?: "Choose Custom Folder via SAF"
                Text(folderText)
            }

            HorizontalDivider()

            // 2. Image Format
            Text(
                text = "Image Format",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ImageFormatOption.entries.forEach { format ->
                    FilterChip(
                        selected = settings.imageFormat == format,
                        onClick = { onSelectFormat(format) },
                        label = { Text("${format.label} (.${format.extension})") }
                    )
                }
            }

            HorizontalDivider()

            // 3. Capture Resolution
            Text(
                text = "Target Capture Resolution",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ResolutionOption.entries.forEach { res ->
                    FilterChip(
                        selected = settings.resolution == res,
                        onClick = { onSelectResolution(res) },
                        label = { Text(res.label) }
                    )
                }
            }

            HorizontalDivider()

            // 4. GPS Geotagging
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GPS EXIF Geotagging",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Embed latitude & longitude coordinates in photo EXIF metadata",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.geotaggingEnabled,
                    onCheckedChange = onToggleGeotagging
                )
            }

            HorizontalDivider()

            // 5. Light / Dark Theme
            Text(
                text = "Theme Appearance",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemeMode.entries.forEach { theme ->
                    FilterChip(
                        selected = settings.themeMode == theme,
                        onClick = { onSelectTheme(theme) },
                        label = { Text(theme.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
