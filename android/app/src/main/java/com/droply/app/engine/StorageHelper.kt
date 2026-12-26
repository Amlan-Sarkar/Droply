package com.droply.app.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.droply.app.data.models.DownloadTaskProgress
import com.droply.app.data.models.isAudioMedia
import java.io.File
import java.io.FileInputStream

object StorageHelper {
    private const val TAG = "StorageHelper"

    fun getTempDownloadDir(context: Context): File {
        val dir = File(context.cacheDir, "droply_downloads")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /**
     * Publishes a completed temporary media file into Android's public MediaStore
     * (Movies/Droply or Music/Droply) so it appears immediately in Gallery, Music, VLC, and Files.
     */
    fun saveToPublicMedia(
        context: Context,
        sourceFile: File,
        title: String,
        isAudio: Boolean
    ): Uri? {
        if (!sourceFile.exists()) {
            Log.e(TAG, "Source file does not exist: ${sourceFile.absolutePath}")
            return null
        }

        val resolver = context.contentResolver
        val fileName = sourceFile.name
        val ext = sourceFile.extension.lowercase()
        val isAudioActual = isAudio || ext in setOf("mp3", "m4a", "opus", "flac", "wav", "aac", "ogg")
        val mimeType = when (ext) {
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "opus" -> "audio/opus"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "aac" -> "audio/aac"
            "ogg" -> "audio/ogg"
            "webm" -> if (isAudioActual) "audio/webm" else "video/webm"
            "mkv" -> "video/x-matroska"
            "mp4" -> "video/mp4"
            else -> if (isAudioActual) "audio/mpeg" else "video/mp4"
        }

        return try {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.TITLE, title)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val relativeDir = if (isAudioActual) {
                        "${Environment.DIRECTORY_MUSIC}/Droply"
                    } else {
                        "${Environment.DIRECTORY_MOVIES}/Droply"
                    }
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }

                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            }

            val collectionUri = if (isAudioActual) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
            }

            val destinationUri = resolver.insert(collectionUri, contentValues)
                ?: throw IllegalStateException("Failed to create MediaStore entry")

            resolver.openOutputStream(destinationUri)?.use { outStream ->
                FileInputStream(sourceFile).use { inStream ->
                    inStream.copyTo(outStream)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(destinationUri, contentValues, null, null)
            }

            Log.i(TAG, "Successfully exported media to MediaStore: $destinationUri")
            destinationUri
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save media to MediaStore: ${e.message}", e)
            null
        }
    }

    fun findMediaStoreUriByTitle(context: Context, title: String, isAudio: Boolean): Uri? {
        val collection = if (isAudio) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
        }

        val cleanTitle = title.replace(Regex("""\.[a-zA-Z0-9]+$"""), "").trim()
        if (cleanTitle.isBlank()) return null

        val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? OR ${MediaStore.MediaColumns.TITLE} LIKE ?"
        val selectionArgs = arrayOf("%$cleanTitle%", "%$cleanTitle%")
        val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"

        return try {
            context.contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
                    android.content.ContentUris.withAppendedId(collection, id)
                } else null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error querying MediaStore for $title: ${e.message}")
            null
        }
    }

    fun resolveMediaUri(
        context: Context,
        uriString: String?,
        title: String,
        isAudio: Boolean
    ): Uri? {
        if (!uriString.isNullOrBlank()) {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "content") {
                try {
                    context.contentResolver.openFileDescriptor(uri, "r")?.use {
                        return uri
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Direct content URI verify notice: ${e.message}")
                    return uri
                }
            } else if (uri.scheme == "file" || uriString.startsWith("/")) {
                val filePath = if (uri.scheme == "file") uri.path ?: uriString else uriString
                val file = File(filePath)
                if (file.exists()) {
                    return try {
                        androidx.core.content.FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.provider",
                            file
                        )
                    } catch (e: Exception) {
                        Uri.fromFile(file)
                    }
                }
            }
        }
        return findMediaStoreUriByTitle(context, title, isAudio)
    }

    fun resolveMimeType(context: Context, uri: Uri, isAudio: Boolean): String {
        try {
            val detected = context.contentResolver.getType(uri)
            if (!detected.isNullOrBlank() && (detected.startsWith("audio/") || detected.startsWith("video/"))) {
                return detected
            }
        } catch (e: Exception) {
            Log.w(TAG, "MIME resolution notice: ${e.message}")
        }
        return if (isAudio) "audio/*" else "video/*"
    }

    fun getOpenMediaIntent(
        context: Context,
        uriString: String?,
        title: String,
        isAudio: Boolean
    ): Intent? {
        val targetUri = resolveMediaUri(context, uriString, title, isAudio) ?: return null
        val mimeType = resolveMimeType(context, targetUri, isAudio)

        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(targetUri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = android.content.ClipData.newRawUri(title, targetUri)
        }

        val chooserPrompt = if (isAudio) "Open audio with..." else "Open video with..."
        return Intent.createChooser(viewIntent, chooserPrompt).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun openMedia(
        context: Context,
        uriString: String?,
        title: String,
        isAudio: Boolean
    ) {
        val chooserIntent = getOpenMediaIntent(context, uriString, title, isAudio)
        if (chooserIntent != null) {
            try {
                context.startActivity(chooserIntent)
                return
            } catch (e: Exception) {
                Log.w(TAG, "Media chooser launch error: ${e.message}")
            }
        }

        val typeName = if (isAudio) "Audio" else "Video"
        val folderName = if (isAudio) "Music/Droply" else "Movies/Droply"
        android.widget.Toast.makeText(
            context,
            "$typeName saved in $folderName. Launching media browser...",
            android.widget.Toast.LENGTH_SHORT
        ).show()

        try {
            val fallbackUri = if (isAudio) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
            }
            val intent = Intent(Intent.ACTION_VIEW, fallbackUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open with..."))
        } catch (e: Exception) {
            Log.w(TAG, "Fallback collection open error: ${e.message}")
        }
    }

    fun openMedia(context: Context, task: DownloadTaskProgress) {
        openMedia(
            context = context,
            uriString = task.savedFilePath,
            title = task.currentTitle,
            isAudio = task.isAudioMedia
        )
    }
}
