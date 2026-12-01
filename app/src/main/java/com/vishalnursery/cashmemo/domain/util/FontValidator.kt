package com.vishalnursery.cashmemo.domain.util

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure Kotlin SFNT header + cmap inspector used to validate custom font files
 * and check Devanagari Unicode block coverage without external dependencies.
 */
object FontValidator {

    private val SFNT_MAGICS = setOf(
        0x00010000, // TrueType TTF / OpenType TTF
        0x4F54544F, // 'OTTO' CFF OpenType
        0x74727565, // 'true' Apple TrueType
        0x74797031, // 'typ1'
        0x74746366  // 'ttcf' TrueType Collection
    )

    fun hasValidFontHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val magic = ByteBuffer.wrap(bytes, 0, 4).order(ByteOrder.BIG_ENDIAN).int
        return magic in SFNT_MAGICS
    }

    fun hasValidFontFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < 64L || file.length() > 25L * 1024L * 1024L) {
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
     * Checks whether an SFNT TTF/OTF file maps basic Devanagari letters (e.g. U+0915 'क' and U+0905 'अ')
     * inside its 'cmap' table. Returns false on unreadable, collection without parsed font, or Latin-only fonts.
     */
    fun hasDevanagariCoverage(bytes: ByteArray): Boolean {
        if (!hasValidFontHeader(bytes) || bytes.size < 16) return false
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val sfnt = buf.getInt(0)
        // Only inspect single SFNT table directory directly; fallback callers can also use Android Paint.hasGlyph
        if (sfnt == 0x74746366) return false
        val numTables = buf.getShort(4).toInt() and 0xFFFF
        if (numTables <= 0 || bytes.size < 12 + numTables * 16) return false

        var cmapOffset = -1
        for (i in 0 until numTables) {
            val entryOff = 12 + i * 16
            val tag = buf.getInt(entryOff)
            if (tag == 0x636D6170) { // 'cmap'
                cmapOffset = buf.getInt(entryOff + 8)
                break
            }
        }
        if (cmapOffset < 0 || cmapOffset + 4 > bytes.size) return false
        val numSubtables = buf.getShort(cmapOffset + 2).toInt() and 0xFFFF
        if (cmapOffset + 4 + numSubtables * 8 > bytes.size) return false

        var hasKa = false
        var hasA = false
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
                    if (0x0915 in startCode..endCode) hasKa = true
                    if (0x0905 in startCode..endCode) hasA = true
                    if (hasKa && hasA) return true
                }
            } else if (fmt == 12) {
                val nGroups = buf.getInt(subOff + 12)
                val gOff = subOff + 16
                if (nGroups <= 0 || gOff + nGroups.toLong() * 12L > bytes.size) continue
                for (g in 0 until nGroups) {
                    val startChar = buf.getInt(gOff + g * 12)
                    val endChar = buf.getInt(gOff + g * 12 + 4)
                    if (0x0915 in startChar..endChar) hasKa = true
                    if (0x0905 in startChar..endChar) hasA = true
                    if (hasKa && hasA) return true
                }
            }
        }
        return hasKa && hasA
    }
}
