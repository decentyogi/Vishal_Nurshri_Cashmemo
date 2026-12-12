package com.vishalnursery.cashmemo.domain.util

import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin helpers for validating, downsampling, and compact Base64 encoding of
 * synced/persisted customer avatar photos (<= 40 KB square JPEG).
 */
object CustomerPhotoCodec {

    const val TARGET_SIZE_PX = 256
    const val MAX_PHOTO_BYTES = 40 * 1024 // 40 KB hard cap
    const val INITIAL_JPEG_QUALITY = 80

    private const val BASE64_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    private val BASE64_REVERSE = IntArray(128) { -1 }.apply {
        BASE64_ALPHABET.forEachIndexed { idx, ch -> this[ch.code] = idx }
    }

    /**
     * Computes power-of-two BitmapFactory inSampleSize so the shorter image dimension
     * stays at least [targetMinSide] when possible, reducing memory before center-crop.
     */
    fun calculateInSampleSize(
        width: Int,
        height: Int,
        targetMinSide: Int = TARGET_SIZE_PX * 2
    ): Int {
        if (width <= 0 || height <= 0 || targetMinSide <= 0) return 1
        var inSampleSize = 1
        val minDim = min(width, height)
        val maxDim = max(width, height)
        // Downsample while half-dimensions still satisfy target resolution or max dimension is huge
        while ((minDim / (inSampleSize * 2) >= targetMinSide) ||
            (maxDim / inSampleSize > 2048 && minDim / (inSampleSize * 2) >= TARGET_SIZE_PX)
        ) {
            inSampleSize *= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }

    /**
     * Checks leading magic bytes for decoded/compressed Android images (JPEG, PNG, WebP, GIF, BMP, HEIF/AVIF)
     * before passing arbitrary content streams to BitmapFactory.
     */
    fun hasSupportedInputImageHeader(bytes: ByteArray?): Boolean {
        if (bytes == null || bytes.size < 3) return false
        val isJpeg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        if (isJpeg) return true
        if (bytes.size >= 4 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        ) return true
        if (bytes.size >= 4 &&
            bytes[0] == 'G'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == '8'.code.toByte()
        ) return true
        if (bytes.size >= 2 &&
            bytes[0] == 'B'.code.toByte() &&
            bytes[1] == 'M'.code.toByte()
        ) return true
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) return true
        if (bytes.size >= 12 &&
            bytes[4] == 'f'.code.toByte() &&
            bytes[5] == 't'.code.toByte() &&
            bytes[6] == 'y'.code.toByte() &&
            bytes[7] == 'p'.code.toByte()
        ) return true
        return false
    }

    /**
     * Checks leading magic bytes for JPEG/PNG/WebP and enforces the 40 KB cap.
     */
    fun hasValidImageBytesHeader(bytes: ByteArray?): Boolean {
        if (bytes == null || bytes.size < 12 || bytes.size > MAX_PHOTO_BYTES) return false
        val isJpeg = bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        if (isJpeg) return true

        val isPng = bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        if (isPng) return true

        val isWebp = bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        return isWebp
    }

    fun decodeValidSyncedPhotoBytes(base64: String?): ByteArray? {
        if (base64.isNullOrBlank()) return null
        val decoded = decodeBase64(base64) ?: return null
        return decoded.takeIf { hasValidImageBytesHeader(it) }
    }

    fun encodeBase64(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2

            out.append(BASE64_ALPHABET[(triple ushr 18) and 0x3F])
            out.append(BASE64_ALPHABET[(triple ushr 12) and 0x3F])
            out.append(if (hasB1) BASE64_ALPHABET[(triple ushr 6) and 0x3F] else '=')
            out.append(if (hasB2) BASE64_ALPHABET[triple and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    fun decodeBase64(input: String): ByteArray? {
        val compact = buildString(input.length) {
            for (ch in input) {
                if (!ch.isWhitespace()) append(ch)
            }
        }
        if (compact.isEmpty() || compact.length % 4 != 0) return null

        val padding = when {
            compact.endsWith("==") -> 2
            compact.endsWith("=") -> 1
            else -> 0
        }
        val out = ByteArray((compact.length / 4) * 3 - padding)
        var outIdx = 0
        var i = 0
        while (i < compact.length) {
            val c0 = compact[i]
            val c1 = compact[i + 1]
            val c2 = compact[i + 2]
            val c3 = compact[i + 3]

            val v0 = if (c0.code < 128) BASE64_REVERSE[c0.code] else -1
            val v1 = if (c1.code < 128) BASE64_REVERSE[c1.code] else -1
            if (v0 < 0 || v1 < 0) return null

            val isLastQuad = i + 4 == compact.length
            val v2 = when {
                c2 == '=' && isLastQuad && c3 == '=' -> -2
                c2 == '=' -> return null
                c2.code < 128 -> BASE64_REVERSE[c2.code]
                else -> -1
            }
            val v3 = when {
                c3 == '=' && isLastQuad -> -2
                c3 == '=' -> return null
                c3.code < 128 -> BASE64_REVERSE[c3.code]
                else -> -1
            }
            if (v2 == -1 || v3 == -1) return null

            val b0 = (v0 shl 2) or (v1 ushr 4)
            out[outIdx++] = b0.toByte()
            if (v2 >= 0) {
                val b1 = ((v1 and 0x0F) shl 4) or (v2 ushr 2)
                if (outIdx < out.size) out[outIdx++] = b1.toByte()
                if (v3 >= 0) {
                    val b2 = ((v2 and 0x03) shl 6) or v3
                    if (outIdx < out.size) out[outIdx++] = b2.toByte()
                }
            }
            i += 4
        }
        return out
    }
}
