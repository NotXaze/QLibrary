package com.example.qlibrary.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.qlibrary.data.remote.NetworkClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

object CoverImageStorage {
    private const val COVERS_DIR = "covers"
    private const val CAMERA_CACHE_DIR = "camera_covers"
    private const val MAX_DIMENSION_PX = 1200
    private const val JPEG_QUALITY = 88
    internal const val MAX_REMOTE_IMAGE_BYTES = 10L * 1024L * 1024L

    internal fun isRemoteHttpUrl(coverUrl: String?): Boolean {
        val trimmed = coverUrl?.trim() ?: return false
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }

    internal fun normalizeRemoteUrl(coverUrl: String): String {
        val trimmed = coverUrl.trim()
        return if (trimmed.startsWith("http://", ignoreCase = true)) {
            "https://${trimmed.substring(7)}"
        } else {
            trimmed
        }
    }

    /**
     * Downloads a remote HTTP(S) cover image and saves it locally in `filesDir/covers/`
     * using the same bounded decode + JPEG compression as [saveFromUri].
     * Returns the `file://` URI string on success, or `null` on failure.
     */
    suspend fun downloadAndSave(
        context: Context,
        remoteUrl: String,
        client: OkHttpClient = NetworkClient.okHttpClient,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    ): String? = withContext(ioDispatcher) {
        if (!isRemoteHttpUrl(remoteUrl)) return@withContext null
        val appContext = context.applicationContext
        val cacheDir = File(appContext.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
        val tempFile = File(cacheDir, "remote_${System.currentTimeMillis()}_${UUID.randomUUID()}.tmp")
        try {
            val request = Request.Builder()
                .url(normalizeRemoteUrl(remoteUrl))
                .get()
                .build()

            val downloaded = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use false
                val body = response.body ?: return@use false
                val declaredLength = body.contentLength()
                if (declaredLength > MAX_REMOTE_IMAGE_BYTES) return@use false

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(8 * 1024)
                        var total = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > MAX_REMOTE_IMAGE_BYTES) return@use false
                            output.write(buffer, 0, read)
                        }
                    }
                }
                tempFile.length() > 0L
            }

            if (!downloaded) return@withContext null
            saveFromUri(appContext, Uri.fromFile(tempFile), ioDispatcher)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            deleteTempFile(tempFile)
        }
    }

    fun createTempCameraUri(context: Context): Pair<File, Uri> {
        val cacheDir = File(context.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
        val tempFile = File(cacheDir, "capture_${System.currentTimeMillis()}_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return tempFile to uri
    }

    suspend fun saveFromUri(
        context: Context,
        sourceUri: Uri,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    ): String? = withContext(ioDispatcher) {
        var bitmap: Bitmap? = null
        var destFile: File? = null
        try {
            val appContext = context.applicationContext
            bitmap = decodeBoundedBitmap(appContext, sourceUri, MAX_DIMENSION_PX) ?: return@withContext null

            val coversDir = File(appContext.filesDir, COVERS_DIR).apply { mkdirs() }
            val targetFile = File(coversDir, "cover_${System.currentTimeMillis()}_${UUID.randomUUID()}.jpg")
            destFile = targetFile

            FileOutputStream(targetFile).use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) {
                    throw IllegalStateException("Compression JPEG impossible")
                }
            }
            Uri.fromFile(targetFile).toString()
        } catch (e: CancellationException) {
            deleteTempFile(destFile)
            throw e
        } catch (_: OutOfMemoryError) {
            deleteTempFile(destFile)
            null
        } catch (_: Exception) {
            deleteTempFile(destFile)
            null
        } finally {
            if (bitmap != null && !bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    private fun decodeBoundedBitmap(context: Context, sourceUri: Uri, maxDimensionPx: Int): Bitmap? {
        val decodedWithImageDecoder = runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, sourceUri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.memorySizePolicy = ImageDecoder.MEMORY_POLICY_LOW_RAM
                val width = info.size.width
                val height = info.size.height
                val largest = max(width, height)
                if (largest > maxDimensionPx && width > 0 && height > 0) {
                    val scale = maxDimensionPx.toFloat() / largest.toFloat()
                    val targetWidth = (width * scale).roundToInt().coerceAtLeast(1)
                    val targetHeight = (height * scale).roundToInt().coerceAtLeast(1)
                    decoder.setTargetSize(targetWidth, targetHeight)
                }
            }
        }.getOrNull()

        if (decodedWithImageDecoder != null) {
            return decodedWithImageDecoder
        }

        // Fallback using BitmapFactory with inJustDecodeBounds + inSampleSize to prevent OOM
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        } ?: return null

        val srcWidth = boundsOptions.outWidth
        val srcHeight = boundsOptions.outHeight
        if (srcWidth <= 0 || srcHeight <= 0) return null

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(srcWidth, srcHeight, maxDimensionPx)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val sampled = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val largest = max(sampled.width, sampled.height)
        if (largest <= maxDimensionPx) {
            return sampled
        }

        val scale = maxDimensionPx.toFloat() / largest.toFloat()
        val targetW = (sampled.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (sampled.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(sampled, targetW, targetH, true)
        if (scaled !== sampled) {
            sampled.recycle()
        }
        return scaled
    }

    internal fun calculateInSampleSize(width: Int, height: Int, maxDimensionPx: Int): Int {
        if (width <= 0 || height <= 0 || maxDimensionPx <= 0) return 1
        var inSampleSize = 1
        var halfWidth = width / 2
        var halfHeight = height / 2
        while (max(halfWidth / inSampleSize, halfHeight / inSampleSize) >= maxDimensionPx) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    fun deleteTempFile(file: File?) {
        runCatching {
            if (file != null && file.exists()) {
                file.delete()
            }
        }
    }

    fun deleteIfLocalCover(context: Context, coverUrl: String?) {
        if (coverUrl.isNullOrBlank()) return
        runCatching {
            val uri = Uri.parse(coverUrl)
            if (uri.scheme != "file") return
            val path = uri.path ?: return
            val file = File(path).canonicalFile
            val coversDir = File(context.applicationContext.filesDir, COVERS_DIR).canonicalFile
            if (file.path.startsWith(coversDir.path + File.separator) && file.exists()) {
                file.delete()
            }
        }
    }
}
