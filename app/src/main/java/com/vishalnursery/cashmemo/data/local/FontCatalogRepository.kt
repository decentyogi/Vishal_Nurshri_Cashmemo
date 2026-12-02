package com.vishalnursery.cashmemo.data.local

import android.content.Context
import com.google.gson.Gson
import com.vishalnursery.cashmemo.domain.model.FontCatalogDocument
import com.vishalnursery.cashmemo.domain.model.FontCatalogEntry
import com.vishalnursery.cashmemo.domain.model.FontCategory
import com.vishalnursery.cashmemo.domain.util.FontValidator
import com.vishalnursery.cashmemo.ui.theme.FontDescriptor
import java.io.File

/**
 * Loads the verified bundled Google Fonts catalog (`assets/font_catalog.json`)
 * and inspects device-local downloaded font files under `filesDir/fonts/`.
 */
object FontCatalogRepository {

    private const val ASSET_FILE = "font_catalog.json"
    private const val FONTS_DIR = "fonts"
    private const val META_FILE = "meta.json"
    private const val REGULAR_FILE = "regular.ttf"
    private const val BOLD_FILE = "bold.ttf"

    private val ALLOWED_LICENSES = setOf("OFL-1.1", "Apache-2.0", "UFL-1.0")
    private val ALLOWED_HOSTS = setOf("raw.githubusercontent.com", "fonts.gstatic.com")

    private val gson = Gson()

    fun fontsRootDir(context: Context): File = File(context.applicationContext.filesDir, FONTS_DIR)

    fun fontDirFor(fontsRoot: File, fontId: String): File = File(fontsRoot, sanitizeId(fontId))

    fun regularFileFor(fontsRoot: File, fontId: String): File = File(fontDirFor(fontsRoot, fontId), REGULAR_FILE)

    fun boldFileFor(fontsRoot: File, fontId: String): File = File(fontDirFor(fontsRoot, fontId), BOLD_FILE)

    fun metaFileFor(fontsRoot: File, fontId: String): File = File(fontDirFor(fontsRoot, fontId), META_FILE)

    fun isAllowedUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false
        val host = trimmed.removePrefix("https://")
            .removePrefix("HTTPS://")
            .substringBefore('/')
            .substringBefore(':')
            .lowercase()
        return host in ALLOWED_HOSTS
    }

    fun loadCatalogFromAssets(context: Context): FontCatalogDocument {
        val json = runCatching {
            context.assets.open(ASSET_FILE).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull() ?: return FontCatalogDocument()
        return parseCatalogJson(json)
    }

    fun parseCatalogJson(json: String): FontCatalogDocument {
        val parsed = runCatching {
            gson.fromJson(json, FontCatalogDocument::class.java)
        }.getOrNull() ?: return FontCatalogDocument()

        val seenIds = HashSet<String>()
        val validEntries = parsed.fonts.filter { entry ->
            val id = entry.id.trim()
            val valid = id.isNotBlank() &&
                seenIds.add(id) &&
                entry.family.isNotBlank() &&
                entry.license in ALLOWED_LICENSES &&
                isAllowedUrl(entry.regularUrl) &&
                (entry.boldUrl == null || isAllowedUrl(entry.boldUrl)) &&
                entry.sizeBytes > 0L &&
                entry.sha256.length == 64 &&
                runCatching { FontCategory.valueOf(entry.category) }.isSuccess
            valid
        }
        return parsed.copy(fonts = validEntries)
    }

    fun writeDownloadedMeta(fontsRoot: File, entry: FontCatalogEntry) {
        val dir = fontDirFor(fontsRoot, entry.id)
        dir.mkdirs()
        val tmp = File(dir, "$META_FILE.part")
        tmp.writeText(gson.toJson(entry), Charsets.UTF_8)
        val target = File(dir, META_FILE)
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    fun readDownloadedMeta(fontsRoot: File, fontId: String): FontCatalogEntry? {
        val metaFile = metaFileFor(fontsRoot, fontId)
        if (!metaFile.exists() || !metaFile.isFile) return null
        return runCatching {
            gson.fromJson(metaFile.readText(Charsets.UTF_8), FontCatalogEntry::class.java)
        }.getOrNull()
    }

    fun isFontDownloadedValid(fontsRoot: File, entry: FontCatalogEntry): Boolean {
        val regFile = regularFileFor(fontsRoot, entry.id)
        if (!FontValidator.hasValidFontFile(regFile, FontValidator.MAX_DOWNLOAD_FONT_BYTES)) {
            return false
        }
        if (entry.boldUrl != null) {
            val boldFile = boldFileFor(fontsRoot, entry.id)
            if (!FontValidator.hasValidFontFile(boldFile, FontValidator.MAX_DOWNLOAD_FONT_BYTES)) {
                return false
            }
        }
        return true
    }

    fun resolveDownloadedDescriptor(fontsRoot: File, fontId: String): FontDescriptor? {
        val regFile = regularFileFor(fontsRoot, fontId)
        if (!FontValidator.hasValidFontFile(regFile, FontValidator.MAX_DOWNLOAD_FONT_BYTES)) {
            return null
        }
        val boldFile = boldFileFor(fontsRoot, fontId).takeIf {
            it.exists() && FontValidator.hasValidFontFile(it, FontValidator.MAX_DOWNLOAD_FONT_BYTES)
        }
        val meta = readDownloadedMeta(fontsRoot, fontId)
        val isVar = when {
            boldFile != null -> false
            meta != null -> meta.isVariable || FontValidator.isFileVariableWeight(regFile)
            else -> FontValidator.isFileVariableWeight(regFile)
        }
        return FontDescriptor(
            regularFile = regFile,
            boldFile = boldFile,
            isVariableWeight = isVar
        )
    }

    fun listDownloadedIds(fontsRoot: File): Set<String> {
        if (!fontsRoot.exists() || !fontsRoot.isDirectory) return emptySet()
        return fontsRoot.listFiles()
            ?.filter { dir ->
                dir.isDirectory && FontValidator.hasValidFontFile(
                    File(dir, REGULAR_FILE),
                    FontValidator.MAX_DOWNLOAD_FONT_BYTES
                )
            }
            ?.map { it.name }
            ?.toSet()
            ?: emptySet()
    }

    /**
     * Returns (downloadedFontCount, totalBytesOnDisk) under [fontsRoot].
     */
    fun computeDownloadedStats(fontsRoot: File): Pair<Int, Long> {
        if (!fontsRoot.exists() || !fontsRoot.isDirectory) return 0 to 0L
        var count = 0
        var totalBytes = 0L
        fontsRoot.listFiles()?.forEach { dir ->
            if (!dir.isDirectory) return@forEach
            val reg = File(dir, REGULAR_FILE)
            if (FontValidator.hasValidFontFile(reg, FontValidator.MAX_DOWNLOAD_FONT_BYTES)) {
                count++
                totalBytes += reg.length()
                val bold = File(dir, BOLD_FILE)
                if (bold.exists() && bold.isFile) {
                    totalBytes += bold.length()
                }
            }
        }
        return count to totalBytes
    }

    fun deleteDownloadedFont(fontsRoot: File, fontId: String) {
        runCatching {
            fontDirFor(fontsRoot, fontId).deleteRecursively()
        }
    }

    fun deleteAllDownloadedFonts(fontsRoot: File) {
        runCatching {
            if (fontsRoot.exists()) {
                fontsRoot.listFiles()?.forEach { it.deleteRecursively() }
            }
        }
    }

    private fun sanitizeId(raw: String): String {
        return raw.replace(Regex("[^a-z0-9_\\-]"), "_")
    }
}
