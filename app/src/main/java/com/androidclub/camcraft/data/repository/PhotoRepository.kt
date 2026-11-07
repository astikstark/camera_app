package com.androidclub.camcraft.data.repository

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.RectF
import android.location.Location
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import androidx.exifinterface.media.ExifInterface
import com.androidclub.camcraft.data.model.AppSettings
import com.androidclub.camcraft.data.model.ExifMetadata
import com.androidclub.camcraft.data.model.ImageFormatOption
import com.androidclub.camcraft.data.model.PhotoItem
import com.androidclub.camcraft.data.model.SaveLocationMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Repository handling all photo I/O across:
 * 1. Public Gallery via MediaStore (Pictures/CamCraft) without broad storage access
 * 2. Custom user-selected folders via Storage Access Framework (SAF DocumentFile)
 * 3. Private internal app storage (context.filesDir/CamCraft)
 *
 * Also manages EXIF metadata (timestamp, GPS geotag, camera info) and Bitmap editing (Crop & Rotate).
 */
class PhotoRepository(private val context: Context) {

    companion object {
        const val PUBLIC_FOLDER_NAME = "CamCraft"
        const val RELATIVE_PICTURES_PATH = "Pictures/$PUBLIC_FOLDER_NAME"
    }

    private val internalDir: File
        get() = File(context.filesDir, PUBLIC_FOLDER_NAME).apply {
            if (!exists()) mkdirs()
        }

    /**
     * Saves a raw captured JPEG file from CameraX into the active storage destination,
     * applying target format conversion (JPEG/PNG/WebP), resolution scaling, and EXIF metadata.
     */
    suspend fun processAndSaveCapturedFile(
        tempCaptureFile: File,
        settings: AppSettings,
        location: Location?,
        lensDescription: String,
        burstIndex: Int? = null
    ): Result<PhotoItem> = withContext(Dispatchers.IO) {
        runCatching {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val suffix = burstIndex?.let { "_BURST$it" } ?: ""
            val fileName = "IMG_${timestamp}${suffix}.${settings.imageFormat.extension}"

            // Read original EXIF orientation from temporary CameraX output
            val rawExif = ExifInterface(tempCaptureFile.absolutePath)
            val orientationDegrees = rawExif.rotationDegrees

            // Decode bitmap, normalize rotation, and scale toward selected resolution if needed
            val rawBitmap = BitmapFactory.decodeFile(tempCaptureFile.absolutePath)
                ?: error("Failed to decode captured image")
            val orientedBitmap = rotateBitmapIfNeeded(rawBitmap, orientationDegrees.toFloat())
            val finalBitmap = scaleBitmapToTarget(
                orientedBitmap,
                settings.resolution.width,
                settings.resolution.height
            )

            val savedItem = when (settings.saveLocationMode) {
                SaveLocationMode.PUBLIC_MEDIASTORE -> {
                    saveToMediaStore(fileName, finalBitmap, settings.imageFormat, location, lensDescription)
                }
                SaveLocationMode.CUSTOM_SAF -> {
                    val safUriStr = settings.customSafUri
                    if (safUriStr != null) {
                        saveToSafFolder(
                            Uri.parse(safUriStr),
                            fileName,
                            finalBitmap,
                            settings.imageFormat,
                            location,
                            lensDescription
                        )
                    } else {
                        saveToMediaStore(fileName, finalBitmap, settings.imageFormat, location, lensDescription)
                    }
                }
                SaveLocationMode.PRIVATE_INTERNAL -> {
                    saveToInternalStorage(fileName, finalBitmap, settings.imageFormat, location, lensDescription)
                }
            }

            tempCaptureFile.delete()
            savedItem
        }
    }

    private fun saveToMediaStore(
        fileName: String,
        bitmap: Bitmap,
        format: ImageFormatOption,
        location: Location?,
        lensDescription: String
    ): PhotoItem {
        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, RELATIVE_PICTURES_PATH)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val itemUri = resolver.insert(collection, contentValues)
            ?: error("Unable to create MediaStore entry")

        resolver.openOutputStream(itemUri)?.use { out ->
            compressBitmap(bitmap, format, out)
        } ?: error("Unable to open MediaStore output stream")

        // Write EXIF metadata (Timestamp, Camera Model, and GPS Geotag)
        resolver.openFileDescriptor(itemUri, "rw")?.use { pfd ->
            val exif = ExifInterface(pfd.fileDescriptor)
            writeExifTags(exif, bitmap.width, bitmap.height, location, lensDescription)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val publishValues = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(itemUri, publishValues, null, null)
        }

        return PhotoItem(
            id = itemUri.toString(),
            uri = itemUri,
            displayName = fileName,
            dateAddedMillis = System.currentTimeMillis(),
            sizeBytes = queryUriSize(itemUri),
            mimeType = format.mimeType,
            storageSource = SaveLocationMode.PUBLIC_MEDIASTORE,
            relativePath = RELATIVE_PICTURES_PATH
        )
    }

    private fun saveToSafFolder(
        treeUri: Uri,
        fileName: String,
        bitmap: Bitmap,
        format: ImageFormatOption,
        location: Location?,
        lensDescription: String
    ): PhotoItem {
        val treeDoc = DocumentFile.fromTreeUri(context, treeUri)
            ?: error("Selected custom folder is no longer accessible")
        val targetDoc = treeDoc.createFile(format.mimeType, fileName)
            ?: error("Could not create file in custom SAF folder")

        context.contentResolver.openOutputStream(targetDoc.uri)?.use { out ->
            compressBitmap(bitmap, format, out)
        }

        context.contentResolver.openFileDescriptor(targetDoc.uri, "rw")?.use { pfd ->
            runCatching {
                val exif = ExifInterface(pfd.fileDescriptor)
                writeExifTags(exif, bitmap.width, bitmap.height, location, lensDescription)
            }
        }

        return PhotoItem(
            id = targetDoc.uri.toString(),
            uri = targetDoc.uri,
            displayName = targetDoc.name ?: fileName,
            dateAddedMillis = System.currentTimeMillis(),
            sizeBytes = targetDoc.length(),
            mimeType = format.mimeType,
            storageSource = SaveLocationMode.CUSTOM_SAF,
            relativePath = "SAF/${treeDoc.name ?: "Custom"}"
        )
    }

    private fun saveToInternalStorage(
        fileName: String,
        bitmap: Bitmap,
        format: ImageFormatOption,
        location: Location?,
        lensDescription: String
    ): PhotoItem {
        val destFile = File(internalDir, fileName)
        FileOutputStream(destFile).use { out ->
            compressBitmap(bitmap, format, out)
        }

        runCatching {
            val exif = ExifInterface(destFile.absolutePath)
            writeExifTags(exif, bitmap.width, bitmap.height, location, lensDescription)
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            destFile
        )

        return PhotoItem(
            id = destFile.absolutePath,
            uri = uri,
            displayName = destFile.name,
            dateAddedMillis = destFile.lastModified(),
            sizeBytes = destFile.length(),
            mimeType = format.mimeType,
            storageSource = SaveLocationMode.PRIVATE_INTERNAL,
            relativePath = "Internal/CamCraft"
        )
    }

    /**
     * Loads all captured photos across MediaStore (Pictures/CamCraft), custom SAF directory,
     * and internal private app storage, sorted newest first.
     */
    suspend fun loadAllPhotos(customSafUriStr: String?): List<PhotoItem> = withContext(Dispatchers.IO) {
        val allPhotos = mutableListOf<PhotoItem>()
        allPhotos.addAll(loadMediaStorePhotos())
        if (!customSafUriStr.isNullOrBlank()) {
            allPhotos.addAll(loadSafPhotos(Uri.parse(customSafUriStr)))
        }
        allPhotos.addAll(loadInternalPhotos())
        allPhotos.sortedByDescending { it.dateAddedMillis }
    }

    private fun loadMediaStorePhotos(): List<PhotoItem> {
        val list = mutableListOf<PhotoItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.MIME_TYPE
        )

        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
        } else {
            "${MediaStore.Images.Media.DATA} LIKE ?"
        }
        val selectionArgs = arrayOf("%$PUBLIC_FOLDER_NAME%")
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    list.add(
                        PhotoItem(
                            id = contentUri.toString(),
                            uri = contentUri,
                            displayName = cursor.getString(nameCol) ?: "Photo_$id",
                            dateAddedMillis = cursor.getLong(dateCol) * 1000L,
                            sizeBytes = cursor.getLong(sizeCol),
                            mimeType = cursor.getString(mimeCol) ?: "image/jpeg",
                            storageSource = SaveLocationMode.PUBLIC_MEDIASTORE,
                            relativePath = RELATIVE_PICTURES_PATH
                        )
                    )
                }
            }
        }
        return list
    }

    private fun loadSafPhotos(treeUri: Uri): List<PhotoItem> {
        val list = mutableListOf<PhotoItem>()
        runCatching {
            val treeDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
            val folderName = treeDoc.name ?: "Custom"
            for (file in treeDoc.listFiles()) {
                val mime = file.type ?: continue
                if (file.isFile && mime.startsWith("image/")) {
                    list.add(
                        PhotoItem(
                            id = file.uri.toString(),
                            uri = file.uri,
                            displayName = file.name ?: "SAF_Photo",
                            dateAddedMillis = file.lastModified(),
                            sizeBytes = file.length(),
                            mimeType = mime,
                            storageSource = SaveLocationMode.CUSTOM_SAF,
                            relativePath = "SAF/$folderName"
                        )
                    )
                }
            }
        }
        return list
    }

    private fun loadInternalPhotos(): List<PhotoItem> {
        val files = internalDir.listFiles() ?: return emptyList()
        return files.filter { it.isFile }.map { file ->
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val ext = file.extension.lowercase(Locale.US)
            val mime = when (ext) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                else -> "image/jpeg"
            }
            PhotoItem(
                id = file.absolutePath,
                uri = uri,
                displayName = file.name,
                dateAddedMillis = file.lastModified(),
                sizeBytes = file.length(),
                mimeType = mime,
                storageSource = SaveLocationMode.PRIVATE_INTERNAL,
                relativePath = "Internal/CamCraft"
            )
        }
    }

    /**
     * Reads EXIF metadata (timestamp, GPS geotag, camera info, resolution) from any PhotoItem URI.
     */
    suspend fun readExifMetadata(photo: PhotoItem): ExifMetadata = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(photo.uri)?.use { inputStream ->
                val exif = ExifInterface(inputStream)
                val dateTime = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                    ?: SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)
                        .format(Date(photo.dateAddedMillis))

                val width = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
                val height = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)
                val make = exif.getAttribute(ExifInterface.TAG_MAKE) ?: "AndroidClub"
                val model = exif.getAttribute(ExifInterface.TAG_MODEL) ?: "CamCraft CameraX"
                val latLong = exif.latLong

                ExifMetadata(
                    dateTimeOriginal = dateTime,
                    resolution = if (width > 0 && height > 0) "${width} × ${height} px" else "Standard",
                    cameraModel = "$make • $model",
                    orientationDegrees = exif.rotationDegrees,
                    latitude = latLong?.getOrNull(0),
                    longitude = latLong?.getOrNull(1),
                    iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY),
                    exposureTime = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME),
                    focalLength = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)
                )
            } ?: ExifMetadata()
        }.getOrDefault(ExifMetadata())
    }

    /**
     * Crops and/or rotates a PhotoItem using normalized crop rectangle [0f..1f] and rotation degrees,
     * saving a new edited image in the same storage location while preserving EXIF metadata.
     */
    suspend fun saveEditedPhoto(
        sourcePhoto: PhotoItem,
        rotationDegrees: Float,
        flipHorizontal: Boolean,
        normalizedCropRect: RectF,
        settings: AppSettings
    ): Result<PhotoItem> = withContext(Dispatchers.IO) {
        runCatching {
            val originalExif = readExifMetadata(sourcePhoto)
            val sourceBitmap = context.contentResolver.openInputStream(sourcePhoto.uri)?.use {
                BitmapFactory.decodeStream(it)
            } ?: error("Unable to decode image for editing")

            // 1. Apply rotation and horizontal mirror
            val matrix = Matrix().apply {
                if (rotationDegrees != 0f) {
                    postRotate(rotationDegrees)
                }
                if (flipHorizontal) {
                    postScale(-1f, 1f)
                }
            }
            val transformed = Bitmap.createBitmap(
                sourceBitmap,
                0,
                0,
                sourceBitmap.width,
                sourceBitmap.height,
                matrix,
                true
            )

            // 2. Apply normalized crop rectangle
            val left = (normalizedCropRect.left.coerceIn(0f, 0.95f) * transformed.width).toInt()
            val top = (normalizedCropRect.top.coerceIn(0f, 0.95f) * transformed.height).toInt()
            val right = (normalizedCropRect.right.coerceIn(0.05f, 1f) * transformed.width).toInt()
            val bottom = (normalizedCropRect.bottom.coerceIn(0.05f, 1f) * transformed.height).toInt()
            val cropWidth = (right - left).coerceAtLeast(32).coerceAtMost(transformed.width - left)
            val cropHeight = (bottom - top).coerceAtLeast(32).coerceAtMost(transformed.height - top)

            val editedBitmap = Bitmap.createBitmap(
                transformed,
                left,
                top,
                cropWidth,
                cropHeight
            )

            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val editedName = "EDIT_${timestamp}.${settings.imageFormat.extension}"

            val syntheticLocation = if (originalExif.latitude != null && originalExif.longitude != null) {
                Location("EXIF").apply {
                    latitude = originalExif.latitude
                    longitude = originalExif.longitude
                }
            } else null

            when (sourcePhoto.storageSource) {
                SaveLocationMode.PUBLIC_MEDIASTORE -> saveToMediaStore(
                    editedName,
                    editedBitmap,
                    settings.imageFormat,
                    syntheticLocation,
                    "Edited in CamCraft"
                )
                SaveLocationMode.CUSTOM_SAF -> {
                    val safUri = settings.customSafUri?.let { Uri.parse(it) }
                    if (safUri != null) {
                        saveToSafFolder(
                            safUri,
                            editedName,
                            editedBitmap,
                            settings.imageFormat,
                            syntheticLocation,
                            "Edited in CamCraft"
                        )
                    } else {
                        saveToMediaStore(
                            editedName,
                            editedBitmap,
                            settings.imageFormat,
                            syntheticLocation,
                            "Edited in CamCraft"
                        )
                    }
                }
                SaveLocationMode.PRIVATE_INTERNAL -> saveToInternalStorage(
                    editedName,
                    editedBitmap,
                    settings.imageFormat,
                    syntheticLocation,
                    "Edited in CamCraft"
                )
            }
        }
    }

    /**
     * Deletes a photo from its underlying storage medium.
     */
    suspend fun deletePhoto(photo: PhotoItem): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            when (photo.storageSource) {
                SaveLocationMode.PUBLIC_MEDIASTORE -> {
                    context.contentResolver.delete(photo.uri, null, null) > 0
                }
                SaveLocationMode.CUSTOM_SAF -> {
                    DocumentFile.fromSingleUri(context, photo.uri)?.delete() ?: false
                }
                SaveLocationMode.PRIVATE_INTERNAL -> {
                    File(photo.id).delete()
                }
            }
        }.getOrDefault(false)
    }

    /**
     * Creates an Android Share Sheet intent for sharing any captured or edited image.
     */
    fun createShareIntent(photo: PhotoItem): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = photo.mimeType
            putExtra(Intent.EXTRA_STREAM, photo.uri)
            putExtra(Intent.EXTRA_SUBJECT, photo.displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Share Photo via")
    }

    private fun compressBitmap(bitmap: Bitmap, format: ImageFormatOption, out: OutputStream) {
        val compressFormat = when (format) {
            ImageFormatOption.JPEG -> Bitmap.CompressFormat.JPEG
            ImageFormatOption.PNG -> Bitmap.CompressFormat.PNG
            ImageFormatOption.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
        }
        bitmap.compress(compressFormat, 95, out)
    }

    private fun writeExifTags(
        exif: ExifInterface,
        width: Int,
        height: Int,
        location: Location?,
        lensDescription: String
    ) {
        val nowStr = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(Date())
        exif.setAttribute(ExifInterface.TAG_DATETIME, nowStr)
        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, nowStr)
        exif.setAttribute(ExifInterface.TAG_MAKE, "AndroidClub")
        exif.setAttribute(ExifInterface.TAG_MODEL, "CamCraft ($lensDescription)")
        exif.setAttribute(ExifInterface.TAG_IMAGE_WIDTH, width.toString())
        exif.setAttribute(ExifInterface.TAG_IMAGE_LENGTH, height.toString())
        exif.setAttribute(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL.toString()
        )
        if (location != null) {
            exif.setLatLong(location.latitude, location.longitude)
        }
        exif.saveAttributes()
    }

    private fun rotateBitmapIfNeeded(source: Bitmap, degrees: Float): Bitmap {
        if (degrees == 0f) return source
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun scaleBitmapToTarget(source: Bitmap, targetLongEdge: Int, targetShortEdge: Int): Bitmap {
        val isPortrait = source.height >= source.width
        val maxW = if (isPortrait) targetShortEdge else targetLongEdge
        val maxH = if (isPortrait) targetLongEdge else targetShortEdge

        if (source.width <= maxW && source.height <= maxH) return source

        val ratio = minOf(maxW.toFloat() / source.width, maxH.toFloat() / source.height)
        val newW = (source.width * ratio).toInt().coerceAtLeast(1)
        val newH = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    private fun queryUriSize(uri: Uri): Long {
        return runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
        }.getOrDefault(0L)
    }
}
