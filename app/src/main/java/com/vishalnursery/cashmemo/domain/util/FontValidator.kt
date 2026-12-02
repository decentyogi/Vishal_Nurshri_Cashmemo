package com.vishalnursery.cashmemo.domain.util

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure Kotlin SFNT header + cmap/fvar inspector used to validate downloaded & custom font files
 * and check Latin / Devanagari coverage and variable 'wght' axis support.
 */
object FontValidator {

    const val MAX_DOWNLOAD_FONT_BYTES: Long = 8L * 1024L * 1024L

    private val SFNT_MAGICS = setOf(
        0x00010000, // TrueType TTF / OpenType TTF
        0x4F54544F, // 'OTTO' CFF OpenType
        0x74727565, // 'true' Apple TrueType
        0x74797031, // 'typ1'
        0x74746366  // 'ttcf' TrueType Collection
    )

    private const val TAG_CMAP = 0x636D6170 // 'cmap'
    private const val TAG_FVAR = 0x66766172 // 'fvar'
    private const val TAG_WGHT = 0x77676874 // 'wght'

    fun hasValidFontHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val magic = ByteBuffer.wrap(bytes, 0, 4).order(ByteOrder.BIG_ENDIAN).int
        return magic in SFNT_MAGICS
    }

    fun hasValidFontFile(file: File, maxBytes: Long = 25L * 1024L * 1024L): Boolean {
        if (!file.exists() || !file.isFile || file.length() < 64L || file.length() > maxBytes) {
            return false
        }
        return runCatching {
            val header = ByteArray(12)
            file.inputStream().use { stream ->
                val read = stream.read(header)
                read >= 12 && hasValidFontHeader(header)
            }
        }.getOrDefault(false)
    }

    /**
     * Checks whether a single SFNT font binary maps basic Latin glyphs ('A', 'a', '0', '9').
     */
    fun hasLatinCoverage(bytes: ByteArray): Boolean {
        return hasCodepoints(bytes, intArrayOf(0x0041, 0x0061, 0x0030, 0x0039))
    }

    /**
     * Checks whether an SFNT TTF/OTF file maps basic Devanagari letters (U+0915 'क' and U+0905 'अ')
     * inside its 'cmap' table. Returns false on unreadable, collection, or Latin-only fonts.
     */
    fun hasDevanagariCoverage(bytes: ByteArray): Boolean {
        return hasCodepoints(bytes, intArrayOf(0x0915, 0x0905))
    }

    /**
     * Checks whether an SFNT font binary contains an 'fvar' table declaring a 'wght' variation axis.
     */
    fun hasVariableWeightAxis(bytes: ByteArray): Boolean {
        if (!hasValidFontHeader(bytes) || bytes.size < 16) return false
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val sfnt = buf.getInt(0)
        if (sfnt == 0x74746366) return false
        val numTables = buf.getShort(4).toInt() and 0xFFFF
        if (numTables <= 0 || bytes.size < 12 + numTables * 16) return false

        var fvarOffset = -1
        var fvarLength = 0
        for (i in 0 until numTables) {
            val entryOff = 12 + i * 16
            if (buf.getInt(entryOff) == TAG_FVAR) {
                fvarOffset = buf.getInt(entryOff + 8)
                fvarLength = buf.getInt(entryOff + 12)
                break
            }
        }
        if (fvarOffset < 0 || fvarLength < 16 || fvarOffset + 16 > bytes.size) return false
        val axesArrayOffset = buf.getShort(fvarOffset + 4).toInt() and 0xFFFF
        val axisCount = buf.getShort(fvarOffset + 8).toInt() and 0xFFFF
        val axisSize = buf.getShort(fvarOffset + 10).toInt() and 0xFFFF
        if (axisCount <= 0 || axisSize < 20) return false
        val startAxes = fvarOffset + axesArrayOffset
        for (i in 0 until axisCount) {
            val off = startAxes + i * axisSize
            if (off + 4 > bytes.size) break
            if (buf.getInt(off) == TAG_WGHT) return true
        }
        return false
    }

    fun isFileVariableWeight(file: File): Boolean {
        if (!hasValidFontFile(file)) return false
        return runCatching { hasVariableWeightAxis(file.readBytes()) }.getOrDefault(false)
    }

    private fun hasCodepoints(bytes: ByteArray, requiredCodepoints: IntArray): Boolean {
        if (!hasValidFontHeader(bytes) || bytes.size < 16) return false
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val sfnt = buf.getInt(0)
        if (sfnt == 0x74746366) return false
        val numTables = buf.getShort(4).toInt() and 0xFFFF
        if (numTables <= 0 || bytes.size < 12 + numTables * 16) return false

        var cmapOffset = -1
        for (i in 0 until numTables) {
            val entryOff = 12 + i * 16
            if (buf.getInt(entryOff) == TAG_CMAP) {
                cmapOffset = buf.getInt(entryOff + 8)
                break
            }
        }
        if (cmapOffset < 0 || cmapOffset + 4 > bytes.size) return false
        val numSubtables = buf.getShort(cmapOffset + 2).toInt() and 0xFFFF
        if (cmapOffset + 4 + numSubtables * 8 > bytes.size) return false

        val matched = BooleanArray(requiredCodepoints.size)
        for (i in 0 until numSubtables) {
            val recOff = cmapOffset + 4 + i * 8
            val subRel = buf.getInt(recOff + 4)
            val subOff = cmapOffset + subRel
            if (subOff < 0 || subOff + 16 > bytes.size) continue
            val fmt = buf.getShort(subOff).toInt() and 0xFFFF
            if (fmt == 4) {
                val segCountX2 = buf.getShort(subOff + 6).toInt() and 0xFFFF
                val segCount = segCountX2 / 2
                val endOffset = subOff + 14
                val startOffset = endOffset + segCountX2 + 2
                if (startOffset + segCountX2 > bytes.size) continue
                for (s in 0 until segCount) {
                    val endCode = buf.getShort(endOffset + s * 2).toInt() and 0xFFFF
                    val startCode = buf.getShort(startOffset + s * 2).toInt() and 0xFFFF
                    if (endCode == 0xFFFF && startCode == 0xFFFF) break
                    for (k in requiredCodepoints.indices) {
                        if (!matched[k] && requiredCodepoints[k] in startCode..endCode) {
                            matched[k] = true
                        }
                    }
                    if (matched.all { it }) return true
                }
            } else if (fmt == 12) {
                val nGroups = buf.getInt(subOff + 12)
                val gOff = subOff + 16
                if (nGroups <= 0 || gOff + nGroups.toLong() * 12L > bytes.size) continue
                for (g in 0 until nGroups) {
                    val startChar = buf.getInt(gOff + g * 12)
                    val endChar = buf.getInt(gOff + g * 12 + 4)
                    for (k in requiredCodepoints.indices) {
                        if (!matched[k] && requiredCodepoints[k] in startChar..endChar) {
                            matched[k] = true
                        }
                    }
                    if (matched.all { it }) return true
                }
            }
        }
        return matched.all { it }
    }
}
