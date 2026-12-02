package com.vishalnursery.cashmemo.data.local

import com.vishalnursery.cashmemo.domain.model.FontCatalogEntry
import com.vishalnursery.cashmemo.domain.model.FontCategory
import com.vishalnursery.cashmemo.domain.util.FontValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest

class FontCatalogAndDownloaderTest {

    private lateinit var fontsRoot: File
    private lateinit var sampleTtfBytes: ByteArray
    private lateinit var sampleSha256: String

    @Before
    fun setUp() {
        fontsRoot = Files.createTempDirectory("fonts_test_").toFile()
        val fontFile = listOf(
            File("src/main/res/font/poppins_regular.ttf"),
            File("app/src/main/res/font/poppins_regular.ttf")
        ).first { it.exists() }
        sampleTtfBytes = fontFile.readBytes()
        sampleSha256 = sha256Hex(sampleTtfBytes)
    }

    @After
    fun tearDown() {
        fontsRoot.deleteRecursively()
    }

    @Test
    fun bundledFontCatalogAssetPassesAllValidationCriteria() {
        val assetFile = listOf(
            File("src/main/assets/font_catalog.json"),
            File("app/src/main/assets/font_catalog.json")
        ).first { it.exists() }

        val doc = FontCatalogRepository.parseCatalogJson(assetFile.readText(Charsets.UTF_8))
        assertTrue("Expected at least 100 fonts, found ${doc.fonts.size}", doc.fonts.size >= 100)
        assertTrue("Expected 150-200 fonts, found ${doc.fonts.size}", doc.fonts.size in 150..200)

        val hindiCount = doc.fonts.count { it.hasDevanagari }
        assertTrue("Expected at least 25 Devanagari fonts, found $hindiCount", hindiCount >= 25)

        val uniqueIds = doc.fonts.map { it.id }.toSet()
        assertEquals(doc.fonts.size, uniqueIds.size)

        val allowedLicenses = setOf("OFL-1.1", "Apache-2.0", "UFL-1.0")
        val categoriesPresent = mutableSetOf<FontCategory>()
        for (entry in doc.fonts) {
            assertTrue("Invalid license on ${entry.id}: ${entry.license}", entry.license in allowedLicenses)
            assertTrue("Untrusted regularUrl on ${entry.id}", FontCatalogRepository.isAllowedUrl(entry.regularUrl))
            if (entry.boldUrl != null) {
                assertTrue("Untrusted boldUrl on ${entry.id}", FontCatalogRepository.isAllowedUrl(entry.boldUrl))
                assertEquals("Missing boldSha256 on ${entry.id}", 64, entry.boldSha256?.length ?: 0)
            }
            assertEquals("Bad sha256 on ${entry.id}", 64, entry.sha256.length)
            assertTrue("Non-positive sizeBytes on ${entry.id}", entry.sizeBytes > 0L)
            categoriesPresent.add(entry.parsedCategory)
        }
        assertEquals(FontCategory.entries.toSet(), categoriesPresent)
    }

    @Test
    fun urlAllowListEnforcesHttpsAndAllowedHostsOnly() {
        assertTrue(FontCatalogRepository.isAllowedUrl("https://raw.githubusercontent.com/google/fonts/main/ofl/inter/Inter.ttf"))
        assertTrue(FontCatalogRepository.isAllowedUrl("https://fonts.gstatic.com/s/inter/v1/Inter.ttf"))
        assertFalse(FontCatalogRepository.isAllowedUrl("http://raw.githubusercontent.com/google/fonts/main/ofl/inter/Inter.ttf"))
        assertFalse(FontCatalogRepository.isAllowedUrl("https://example.com/font.ttf"))
        assertFalse(FontCatalogRepository.isAllowedUrl("file:///sdcard/font.ttf"))
        assertFalse(FontCatalogRepository.isAllowedUrl(""))
    }

    @Test
    fun downloaderVerifiesHashStoresAtomicFilesReportsProgressAndCleansUp() = runBlocking {
        val regUrl = "https://raw.githubusercontent.com/google/fonts/main/sample/Regular.ttf"
        val boldUrl = "https://raw.githubusercontent.com/google/fonts/main/sample/Bold.ttf"

        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val url = chain.request().url.toString()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(sampleTtfBytes.toResponseBody("font/ttf".toMediaType()))
                    .build()
                    .also { require(url == regUrl || url == boldUrl) }
            })
            .build()

        val downloader = FontDownloader(
            fontsRoot = fontsRoot,
            client = client,
            typefaceLoadCheck = { true }
        )

        val entry = FontCatalogEntry(
            id = "sample_sans",
            family = "Sample Sans",
            category = FontCategory.SANS_SERIF.key,
            hasDevanagari = true,
            license = "OFL-1.1",
            regularUrl = regUrl,
            boldUrl = boldUrl,
            sizeBytes = sampleTtfBytes.size.toLong() * 2L,
            sha256 = sampleSha256,
            boldSha256 = sampleSha256
        )

        val progressEvents = mutableListOf<Long>()
        val outcome = downloader.downloadFont(entry) { read, _ ->
            progressEvents.add(read)
        }
        assertTrue(outcome is FontDownloader.DownloadOutcome.Success)
        assertTrue(progressEvents.isNotEmpty())
        assertTrue(FontCatalogRepository.isFontDownloadedValid(fontsRoot, entry))
        assertFalse(File(FontCatalogRepository.fontDirFor(fontsRoot, entry.id), "regular.ttf.part").exists())
        assertFalse(File(FontCatalogRepository.fontDirFor(fontsRoot, entry.id), "bold.ttf.part").exists())
        assertEquals(setOf("sample_sans"), FontCatalogRepository.listDownloadedIds(fontsRoot))

        val (count, bytes) = FontCatalogRepository.computeDownloadedStats(fontsRoot)
        assertEquals(1, count)
        assertEquals(sampleTtfBytes.size.toLong() * 2L, bytes)

        val desc = FontCatalogRepository.resolveDownloadedDescriptor(fontsRoot, "sample_sans")
        assertNotNull(desc)
        assertNotNull(desc?.boldFile)

        FontCatalogRepository.deleteDownloadedFont(fontsRoot, "sample_sans")
        assertNull(FontCatalogRepository.resolveDownloadedDescriptor(fontsRoot, "sample_sans"))
        assertEquals(0, FontCatalogRepository.computeDownloadedStats(fontsRoot).first)
    }

    @Test
    fun downloaderRejectsHashMismatchSizeCapDisallowedUrlAndIoErrorsWithoutLeavingArtifacts() = runBlocking {
        // 1. Checksum mismatch
        val wrongHashClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(sampleTtfBytes.toResponseBody("font/ttf".toMediaType()))
                    .build()
            }
            .build()
        val wrongHashDownloader = FontDownloader(fontsRoot, wrongHashClient) { true }
        val badEntry = FontCatalogEntry(
            id = "bad_hash_font",
            family = "Bad Hash",
            category = FontCategory.SANS_SERIF.key,
            license = "OFL-1.1",
            regularUrl = "https://raw.githubusercontent.com/google/fonts/main/bad.ttf",
            sizeBytes = sampleTtfBytes.size.toLong(),
            sha256 = "0".repeat(64)
        )
        val mismatchOutcome = wrongHashDownloader.downloadFont(badEntry) { _, _ -> }
        assertTrue(mismatchOutcome is FontDownloader.DownloadOutcome.Failed)
        assertFalse(FontCatalogRepository.regularFileFor(fontsRoot, "bad_hash_font").exists())
        assertFalse(File(FontCatalogRepository.fontDirFor(fontsRoot, "bad_hash_font"), "regular.ttf.part").exists())

        // 2. Size > 8 MB rejection
        val oversizeClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val tooBig = ByteArray((FontValidator.MAX_DOWNLOAD_FONT_BYTES + 1024L).toInt())
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(tooBig.toResponseBody("font/ttf".toMediaType()))
                    .build()
            }
            .build()
        val oversizeDownloader = FontDownloader(fontsRoot, oversizeClient) { true }
        val bigOutcome = oversizeDownloader.downloadFont(badEntry.copy(id = "too_big")) { _, _ -> }
        assertTrue(bigOutcome is FontDownloader.DownloadOutcome.Failed)
        assertFalse(FontCatalogRepository.regularFileFor(fontsRoot, "too_big").exists())
        assertFalse(File(FontCatalogRepository.fontDirFor(fontsRoot, "too_big"), "regular.ttf.part").exists())

        // 3. Disallowed HTTP URL
        val httpOutcome = wrongHashDownloader.downloadFont(
            badEntry.copy(id = "http_font", regularUrl = "http://raw.githubusercontent.com/google/fonts/main/a.ttf")
        ) { _, _ -> }
        assertTrue(httpOutcome is FontDownloader.DownloadOutcome.Failed)

        // 4. Network IO failure
        val offlineClient = OkHttpClient.Builder()
            .addInterceptor { throw IOException("No network") }
            .build()
        val offlineDownloader = FontDownloader(fontsRoot, offlineClient) { true }
        val offlineOutcome = offlineDownloader.downloadFont(badEntry.copy(id = "offline_font")) { _, _ -> }
        assertTrue(offlineOutcome is FontDownloader.DownloadOutcome.Failed)
        assertFalse(FontCatalogRepository.regularFileFor(fontsRoot, "offline_font").exists())
    }

    @Test
    fun cancelledDownloadCleansPartFilesCleanly() = runBlocking {
        val cancellingClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val mediaType = "font/ttf".toMediaType()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(object : okhttp3.ResponseBody() {
                        override fun contentType() = mediaType
                        override fun contentLength() = sampleTtfBytes.size.toLong()
                        override fun source(): BufferedSource = Buffer().write(sampleTtfBytes)
                    })
                    .build()
            }
            .build()
        val downloader = FontDownloader(fontsRoot, cancellingClient) { true }
        val entry = FontCatalogEntry(
            id = "cancel_font",
            family = "Cancel Font",
            category = FontCategory.SANS_SERIF.key,
            license = "OFL-1.1",
            regularUrl = "https://raw.githubusercontent.com/google/fonts/main/cancel.ttf",
            sizeBytes = sampleTtfBytes.size.toLong(),
            sha256 = sampleSha256
        )

        var deferred: kotlinx.coroutines.Deferred<FontDownloader.DownloadOutcome>? = null
        deferred = async {
            downloader.downloadFont(entry) { _, _ ->
                deferred?.cancel(CancellationException("User cancelled"))
            }
        }
        val cancelled = try {
            deferred.await()
            false
        } catch (_: CancellationException) {
            true
        }
        assertTrue(cancelled)
        assertFalse(File(FontCatalogRepository.fontDirFor(fontsRoot, "cancel_font"), "regular.ttf.part").exists())
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
