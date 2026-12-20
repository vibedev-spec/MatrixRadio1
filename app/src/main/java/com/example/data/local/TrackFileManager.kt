package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TrackFileSyncResult(
  val success: Boolean,
  val displayPath: String,
  val fileSizeBytes: Long,
  val message: String,
)

class TrackFileManager(private val context: Context) {

  private val dateFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

  val internalLogFile: File
    get() = File(context.filesDir, "track_logs").apply { mkdirs() }
      .let { File(it, FILE_NAME) }

  private val externalAppFile: File?
    get() = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
      ?.let { File(it, "MatrixRadio").apply { mkdirs() } }
      ?.let { File(it, FILE_NAME) }

  fun getReadableLocation(): String {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      "Downloads/MatrixRadio/$FILE_NAME"
    } else {
      externalAppFile?.absolutePath ?: internalLogFile.absolutePath
    }
  }

  fun formatTrackLogText(tracks: List<SavedTrackEntity>): String {
    val sb = StringBuilder()
    sb.appendLine("====================================================")
    sb.appendLine("  MATRIXRADIO // SAVED TRACK LOG")
    sb.appendLine("  Generated: ${dateFormatter.format(Date())}")
    sb.appendLine("  Total Entries: ${tracks.size}")
    sb.appendLine("====================================================")
    sb.appendLine()

    if (tracks.isEmpty()) {
      sb.appendLine("[ No saved tracks recorded yet. ]")
      sb.appendLine("[ Tap 'SAVE TRACK' on any live stream to append. ]")
      return sb.toString()
    }

    tracks.forEachIndexed { index, track ->
      val num = (tracks.size - index).toString().padStart(3, '0')
      val timestamp = dateFormatter.format(Date(track.savedAtMillis))
      val titleLine = if (track.artist.isNotBlank()) {
        "${track.artist} - ${track.title}"
      } else {
        track.title.ifBlank { track.rawTitle }
      }
      sb.appendLine("#$num | $timestamp")
      sb.appendLine("  Track   : $titleLine")
      if (track.artist.isNotBlank()) {
        sb.appendLine("  Artist  : ${track.artist}")
        sb.appendLine("  Title   : ${track.title}")
      }
      sb.appendLine("  Station : ${track.stationName}")
      sb.appendLine("  Genre   : ${track.genreLabel} (${track.codec} ${track.bitrateKbps} kbps)")
      if (track.streamUrl.isNotBlank()) {
        sb.appendLine("  Stream  : ${track.streamUrl}")
      }
      sb.appendLine("----------------------------------------------------")
    }
    return sb.toString()
  }

  suspend fun syncToDeviceFiles(
    tracks: List<SavedTrackEntity>,
    publishToDownloads: Boolean = true,
  ): TrackFileSyncResult = withContext(Dispatchers.IO) {
    val content = formatTrackLogText(tracks)
    val bytes = content.toByteArray(Charsets.UTF_8)

    return@withContext try {
      // 1. Always write internal mirror for fast FileProvider sharing
      internalLogFile.writeText(content, Charsets.UTF_8)

      // 2. Write app-specific external file copy
      externalAppFile?.writeText(content, Charsets.UTF_8)

      // 3. Publish/update zero-permission public Downloads/MatrixRadio/matrixradio_saved_tracks.txt on API 29+
      var displayLocation = getReadableLocation()
      if (publishToDownloads && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val downloadsOk = writeToMediaStoreDownloads(content)
        if (!downloadsOk) {
          displayLocation = externalAppFile?.absolutePath ?: internalLogFile.absolutePath
        }
      }

      TrackFileSyncResult(
        success = true,
        displayPath = displayLocation,
        fileSizeBytes = bytes.size.toLong(),
        message = "Saved to $displayLocation",
      )
    } catch (e: Exception) {
      TrackFileSyncResult(
        success = false,
        displayPath = internalLogFile.absolutePath,
        fileSizeBytes = 0L,
        message = "File sync failed: ${e.localizedMessage ?: "unknown error"}",
      )
    }
  }

  private fun writeToMediaStoreDownloads(content: String): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    val resolver = context.contentResolver
    val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/MatrixRadio/"

    val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} = ?"
    val selectionArgs = arrayOf(FILE_NAME, relativePath)

    val existingUri: Uri? = resolver.query(
      MediaStore.Downloads.EXTERNAL_CONTENT_URI,
      arrayOf(MediaStore.Downloads._ID),
      selection,
      selectionArgs,
      null,
    )?.use { cursor ->
      if (cursor.moveToFirst()) {
        val id = cursor.getLong(0)
        Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString())
      } else {
        null
      }
    }

    val targetUri = existingUri ?: run {
      val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, FILE_NAME)
        put(MediaStore.Downloads.MIME_TYPE, "text/plain")
        put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
        put(MediaStore.Downloads.IS_PENDING, 1)
      }
      resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
    } ?: return false

    return try {
      resolver.openOutputStream(targetUri, "wt")?.use { out ->
        out.write(content.toByteArray(Charsets.UTF_8))
        out.flush()
      }
      if (existingUri == null) {
        val finishValues = ContentValues().apply {
          put(MediaStore.Downloads.IS_PENDING, 0)
        }
        resolver.update(targetUri, finishValues, null, null)
      }
      true
    } catch (_: Exception) {
      false
    }
  }

  suspend fun exportToSafUri(uri: Uri, tracks: List<SavedTrackEntity>): Boolean =
    withContext(Dispatchers.IO) {
      val content = formatTrackLogText(tracks)
      return@withContext runCatching {
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
          out.write(content.toByteArray(Charsets.UTF_8))
          out.flush()
        }
        true
      }.getOrDefault(false)
    }

  suspend fun getShareableFileUri(tracks: List<SavedTrackEntity>): Uri =
    withContext(Dispatchers.IO) {
      val content = formatTrackLogText(tracks)
      internalLogFile.writeText(content, Charsets.UTF_8)
      FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        internalLogFile,
      )
    }

  companion object {
    const val FILE_NAME = "matrixradio_saved_tracks.txt"
  }
}
