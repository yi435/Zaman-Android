package com.studytimer.app.data.os

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.studytimer.app.domain.model.computeScaledBitmapDimensions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Stores an optional user-selected full-screen clock background inside app-private storage
 * (`filesDir/clock_background.jpg`).
 *
 * - Uses Android's system document picker (`OpenDocument`), requiring zero storage permissions.
 * - Uses `ImageDecoder` on API 28+ for automatic EXIF orientation handling and bounded target sizing,
 *   with a safe two-pass `BitmapFactory` fallback on API 26–27.
 * - Writes to a temporary file and atomically replaces the target file without deleting any
 *   previously saved background first, so failed imports never lose an existing photo.
 */
object ClockBackgroundStorage {
    private const val FILE_NAME = "clock_background.jpg"
    private const val TEMP_FILE_NAME = "clock_background.tmp"
    private const val MAX_DIMENSION_PX = 1920

    fun backgroundFile(context: Context): File =
        File(context.applicationContext.filesDir, FILE_NAME)

    fun exists(context: Context): Boolean {
        val file = backgroundFile(context)
        return file.exists() && file.length() > 0L
    }

    suspend fun importFromUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val tempFile = File(appContext.filesDir, TEMP_FILE_NAME)
        val targetFile = backgroundFile(appContext)

        runCatching {
            val bitmap = decodeScaledBitmap(appContext, uri) ?: return@runCatching false
            try {
                FileOutputStream(tempFile).use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)) {
                        return@runCatching false
                    }
                    out.flush()
                    runCatching { out.fd.sync() }
                }
                replaceAtomically(tempFile, targetFile)
                true
            } finally {
                bitmap.recycle()
                if (tempFile.exists()) {
                    tempFile.delete()
                }
            }
        }.getOrElse {
            if (tempFile.exists()) {
                tempFile.delete()
            }
            false
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Platform ImageDecoder automatically applies EXIF rotation and scales during decode.
            val source = ImageDecoder.createSource(resolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scaled = computeScaledBitmapDimensions(
                    rawWidth = info.size.width,
                    rawHeight = info.size.height,
                    maxEdgePx = MAX_DIMENSION_PX,
                )
                if (scaled != null) {
                    decoder.setTargetSize(scaled.first, scaled.second)
                }
            }
        } else {
            // API 26–27 fallback: guard the stream itself; decodeStream returns null by design with inJustDecodeBounds=true.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsStream = resolver.openInputStream(uri) ?: return null
            boundsStream.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val rawW = bounds.outWidth
            val rawH = bounds.outHeight
            if (rawW <= 0 || rawH <= 0) return null

            var sampleSize = 1
            while ((rawW / sampleSize) > MAX_DIMENSION_PX || (rawH / sampleSize) > MAX_DIMENSION_PX) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decodeStream = resolver.openInputStream(uri) ?: return null
            decodeStream.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }
    }

    private fun replaceAtomically(tempFile: File, targetFile: File) {
        val src = tempFile.toPath()
        val dst = targetFile.toPath()
        try {
            Files.move(
                src,
                dst,
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(src, dst, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    suspend fun loadBitmap(context: Context): Bitmap? = withContext(Dispatchers.IO) {
        val file = backgroundFile(context)
        if (!file.exists() || file.length() <= 0L) return@withContext null
        runCatching {
            BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()
    }

    suspend fun clear(context: Context): Boolean = withContext(Dispatchers.IO) {
        val file = backgroundFile(context)
        if (!file.exists()) true else file.delete()
    }
}
