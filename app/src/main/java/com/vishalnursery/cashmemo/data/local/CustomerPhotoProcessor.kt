package com.vishalnursery.cashmemo.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.vishalnursery.cashmemo.domain.util.CustomerPhotoCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Decodes, rotates via EXIF, center-crops to a square, scales to 256x256, and re-encodes
 * customer profile photos as stripped JPEGs <= 40 KB off the main thread.
 */
object CustomerPhotoProcessor {

    const val TEMP_PHOTO_SUBDIR = "customer_photos"

    suspend fun processUri(context: Context, uri: Uri): Result<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.applicationContext.contentResolver
            val header = ByteArray(16)
            val headerLen = resolver.openInputStream(uri)?.use { stream ->
                var total = 0
                while (total < header.size) {
                    val read = stream.read(header, total, header.size - total)
                    if (read <= 0) break
                    total += read
                }
                total
            } ?: return@withContext Result.failure(IllegalArgumentException("Could not open selected image"))

            if (headerLen <= 0 || !CustomerPhotoCodec.hasSupportedInputImageHeader(header.copyOf(headerLen))) {
                return@withContext Result.failure(IllegalArgumentException("Selected file is not a supported image"))
            }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return@withContext Result.failure(IllegalArgumentException("Could not open selected image"))

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@withContext Result.failure(IllegalArgumentException("Selected file is not a supported image"))
            }

            val orientation = resolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            var sampleSize = CustomerPhotoCodec.calculateInSampleSize(bounds.outWidth, bounds.outHeight)
            var decoded: Bitmap? = null
            var lastOom: OutOfMemoryError? = null
            for (attempt in 0 until 3) {
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                try {
                    decoded = resolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                    if (decoded != null) break
                } catch (oom: OutOfMemoryError) {
                    lastOom = oom
                    sampleSize *= 2
                }
            }

            val rawBitmap = decoded
                ?: return@withContext Result.failure(
                    lastOom ?: IllegalArgumentException("Could not decode selected image")
                )

            var oriented: Bitmap? = null
            var square: Bitmap? = null
            try {
                oriented = applyExifOrientation(rawBitmap, orientation)
                square = centerCropAndScaleSquare(oriented, CustomerPhotoCodec.TARGET_SIZE_PX)
                val encoded = compressSquareJpegWithCap(square, CustomerPhotoCodec.MAX_PHOTO_BYTES)
                Result.success(encoded)
            } catch (oom: OutOfMemoryError) {
                Result.failure(IllegalStateException("Image is too large to process", oom))
            } finally {
                if (square != null && square !== oriented && square !== rawBitmap) square.recycle()
                if (oriented != null && oriented !== rawBitmap) oriented.recycle()
                rawBitmap.recycle()
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun centerCropAndScaleSquare(source: Bitmap, targetSize: Int = CustomerPhotoCodec.TARGET_SIZE_PX): Bitmap {
        val side = min(source.width, source.height).coerceAtLeast(1)
        val x = ((source.width - side) / 2).coerceAtLeast(0)
        val y = ((source.height - side) / 2).coerceAtLeast(0)
        val cropped = if (source.width == source.height && x == 0 && y == 0) {
            source
        } else {
            Bitmap.createBitmap(source, x, y, side, side)
        }
        return if (cropped.width == targetSize && cropped.height == targetSize) {
            cropped
        } else {
            val scaled = Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
            if (cropped !== source && scaled !== cropped) {
                cropped.recycle()
            }
            scaled
        }
    }

    fun compressSquareJpegWithCap(
        squareBitmap: Bitmap,
        maxBytes: Int = CustomerPhotoCodec.MAX_PHOTO_BYTES
    ): ByteArray {
        val stream = ByteArrayOutputStream()
        var currentBitmap = squareBitmap
        val qualities = intArrayOf(80, 72, 64, 56, 48, 40, 32, 24, 16, 10, 5)
        try {
            for (passSize in intArrayOf(squareBitmap.width, 192, 128, 96)) {
                if (currentBitmap.width > passSize) {
                    val down = Bitmap.createScaledBitmap(currentBitmap, passSize, passSize, true)
                    if (currentBitmap !== squareBitmap) currentBitmap.recycle()
                    currentBitmap = down
                }
                for (q in qualities) {
                    stream.reset()
                    currentBitmap.compress(Bitmap.CompressFormat.JPEG, q, stream)
                    val bytes = stream.toByteArray()
                    if (bytes.isNotEmpty() && bytes.size <= maxBytes) {
                        return bytes
                    }
                }
            }
            throw IllegalStateException("Photo exceeds maximum compressed size limit")
        } finally {
            if (currentBitmap !== squareBitmap) {
                currentBitmap.recycle()
            }
        }
    }

    fun decodeDisplayBitmap(bytes: ByteArray): Bitmap? = runCatching {
        if (bytes.isEmpty() || bytes.size > CustomerPhotoCodec.MAX_PHOTO_BYTES * 2) return null
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()

    fun isValidImageFile(file: File?): Boolean {
        if (file == null || !file.exists() || !file.isFile) return false
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(file.absolutePath, opts) }
        return opts.outWidth > 0 && opts.outHeight > 0
    }

    fun tempDir(context: Context): File =
        File(context.applicationContext.cacheDir, TEMP_PHOTO_SUBDIR).apply { mkdirs() }

    fun newCaptureFile(context: Context, customerId: String): File {
        val safeId = customerId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32).ifEmpty { "cust" }
        return File(tempDir(context), "cap_${safeId}_${System.currentTimeMillis()}.jpg")
    }

    fun writePreviewTempFile(context: Context, customerId: String, bytes: ByteArray): File? = runCatching {
        val safeId = customerId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32).ifEmpty { "cust" }
        val file = File(tempDir(context), "prev_${safeId}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { it.write(bytes) }
        file
    }.getOrNull()

    fun deleteFileQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }

    fun pruneStaleTempFiles(context: Context, maxAgeMs: Long = 24L * 60L * 60L * 1000L) {
        runCatching {
            val cutoff = System.currentTimeMillis() - maxAgeMs
            tempDir(context).listFiles()?.forEach { f ->
                if (f.isFile && f.lastModified() < cutoff) {
                    runCatching { f.delete() }
                }
            }
        }
    }
}
