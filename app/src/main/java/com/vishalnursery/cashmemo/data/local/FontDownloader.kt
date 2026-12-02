package com.vishalnursery.cashmemo.data.local

import android.content.Context
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.vishalnursery.cashmemo.domain.model.FontCatalogEntry
import com.vishalnursery.cashmemo.domain.util.FontValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * HTTPS-only OkHttp font downloader with host allow-listing, size caps,
 * SHA-256 verification, SFNT+Latin validation, cancellation cleanup,
 * and atomic rename into device-local `filesDir/fonts/`.
 */
class FontDownloader(
    private val fontsRoot: File,
    private val client: OkHttpClient = defaultClient(),
    private val typefaceLoadCheck: (File) -> Boolean = defaultAndroidTypefaceCheck
) {

    sealed interface DownloadOutcome {
        data class Success(val entry: FontCatalogEntry) : DownloadOutcome
        data class Failed(val message: String) : DownloadOutcome
        object Cancelled : DownloadOutcome
    }

    suspend fun downloadFont(
        entry: FontCatalogEntry,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): DownloadOutcome = withContext(Dispatchers.IO) {
        val targetDir = FontCatalogRepository.fontDirFor(fontsRoot, entry.id)
        val regularPart = File(targetDir, "regular.ttf.part")
        val boldPart = File(targetDir, "bold.ttf.part")
        val regularFinal = FontCatalogRepository.regularFileFor(fontsRoot, entry.id)
        val boldFinal = FontCatalogRepository.boldFileFor(fontsRoot, entry.id)

        try {
            if (!FontCatalogRepository.isAllowedUrl(entry.regularUrl)) {
                return@withContext DownloadOutcome.Failed("Untrusted or non-HTTPS font URL.")
            }
            if (entry.boldUrl != null && !FontCatalogRepository.isAllowedUrl(entry.boldUrl)) {
                return@withContext DownloadOutcome.Failed("Untrusted or non-HTTPS bold font URL.")
            }
            if (entry.sha256.length != 64) {
                return@withContext DownloadOutcome.Failed("Missing font verification digest.")
            }

            targetDir.mkdirs()
            cleanPartFiles(regularPart, boldPart)

            val expectedTotal = entry.sizeBytes.coerceAtLeast(1L)
            var baseRead = 0L

            downloadSingleFile(
                url = entry.regularUrl,
                expectedSha256 = entry.sha256,
                partFile = regularPart,
                onChunk = { fileRead ->
                    onProgress(baseRead + fileRead, expectedTotal)
                }
            )
            baseRead += regularPart.length()

            if (!entry.boldUrl.isNullOrBlank()) {
                val expectedBoldSha = entry.boldSha256?.takeIf { it.length == 64 }
                    ?: error("Missing bold font verification digest.")
                downloadSingleFile(
                    url = entry.boldUrl,
                    expectedSha256 = expectedBoldSha,
                    partFile = boldPart,
                    onChunk = { fileRead ->
                        onProgress(baseRead + fileRead, expectedTotal)
                    }
                )
            }

            // Atomic swaps after full verification of both files
            atomicReplace(regularPart, regularFinal)
            if (boldPart.exists()) {
                atomicReplace(boldPart, boldFinal)
            } else if (boldFinal.exists()) {
                boldFinal.delete()
            }
            FontCatalogRepository.writeDownloadedMeta(fontsRoot, entry)
            onProgress(expectedTotal, expectedTotal)
            DownloadOutcome.Success(entry)
        } catch (ce: CancellationException) {
            cleanPartFiles(regularPart, boldPart)
            throw ce
        } catch (err: Throwable) {
            cleanPartFiles(regularPart, boldPart)
            DownloadOutcome.Failed(err.localizedMessage ?: "Download failed.")
        }
    }

    private suspend fun downloadSingleFile(
        url: String,
        expectedSha256: String,
        partFile: File,
        onChunk: (bytesRead: Long) -> Unit
    ) {
        val request = Request.Builder()
            .url(url)
            .get()
            .build()
        val call = client.newCall(request)
        try {
            val response = call.execute()
            response.use { resp ->
                if (!resp.isSuccessful) {
                    error("Server returned HTTP ${resp.code}.")
                }
                val body = resp.body ?: error("Empty response from server.")
                val declaredLength = body.contentLength()
                if (declaredLength > FontValidator.MAX_DOWNLOAD_FONT_BYTES) {
                    error("Font file exceeds 8 MB limit.")
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var totalRead = 0L
                val buffer = ByteArray(16 * 1024)

                FileOutputStream(partFile).use { fos ->
                    body.byteStream().use { input ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            if (n == 0) continue
                            totalRead += n
                            if (totalRead > FontValidator.MAX_DOWNLOAD_FONT_BYTES) {
                                error("Font file exceeds 8 MB limit.")
                            }
                            fos.write(buffer, 0, n)
                            digest.update(buffer, 0, n)
                            onChunk(totalRead)
                        }
                    }
                    fos.fd.sync()
                }

                if (totalRead < 64L) {
                    error("Downloaded file is too small to be a valid font.")
                }

                val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualSha.equals(expectedSha256, ignoreCase = true)) {
                    error("Font checksum verification failed.")
                }

                val bytes = partFile.readBytes()
                if (!FontValidator.hasValidFontHeader(bytes)) {
                    error("Downloaded file is not a valid SFNT font.")
                }
                if (!FontValidator.hasLatinCoverage(bytes)) {
                    error("Downloaded font does not support basic Latin characters.")
                }
                if (!typefaceLoadCheck(partFile)) {
                    error("Font file could not be loaded.")
                }
            }
        } catch (ce: CancellationException) {
            runCatching { call.cancel() }
            throw ce
        }
    }

    private fun atomicReplace(partFile: File, targetFile: File) {
        if (targetFile.exists()) {
            targetFile.delete()
        }
        if (!partFile.renameTo(targetFile)) {
            partFile.copyTo(targetFile, overwrite = true)
            partFile.delete()
        }
    }

    private fun cleanPartFiles(vararg files: File) {
        files.forEach { file ->
            runCatching {
                if (file.exists()) file.delete()
            }
        }
    }

    companion object {
        fun defaultClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .followRedirects(false)
                .build()
        }

        val defaultAndroidTypefaceCheck: (File) -> Boolean = { file ->
            runCatching { Typeface.createFromFile(file) != null }.getOrDefault(false)
        }

        fun isNetworkOnline(context: Context): Boolean {
            return try {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    ?: return true
                val net = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(net) ?: return false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            } catch (_: Throwable) {
                true
            }
        }
    }
}
