package com.vishalnursery.cashmemo.data.local

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import com.vishalnursery.cashmemo.domain.util.CustomerPhotoCodec
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CustomerPhotoProcessorTest {

    @Test
    fun inSampleSizeDownsamplesLargeInputsSensibly() {
        assertEquals(1, CustomerPhotoCodec.calculateInSampleSize(400, 300))
        assertEquals(2, CustomerPhotoCodec.calculateInSampleSize(1200, 1200))
        assertEquals(4, CustomerPhotoCodec.calculateInSampleSize(4000, 3000))
    }

    @Test
    fun base64RoundTripAndCorruptRejection() {
        val sample = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(),
            1, 2, 3, 4, 5, 6, 7, 8, 9, 10
        )
        val encoded = CustomerPhotoCodec.encodeBase64(sample)
        val decoded = CustomerPhotoCodec.decodeValidSyncedPhotoBytes(encoded)
        assertTrue(decoded != null && decoded.contentEquals(sample))

        assertNull(CustomerPhotoCodec.decodeBase64("not-valid-base64!!!"))
        assertNull(CustomerPhotoCodec.decodeValidSyncedPhotoBytes(CustomerPhotoCodec.encodeBase64("plain text not image".toByteArray())))
        val tooBig = ByteArray(CustomerPhotoCodec.MAX_PHOTO_BYTES + 1).also {
            it[0] = 0xFF.toByte()
            it[1] = 0xD8.toByte()
            it[2] = 0xFF.toByte()
        }
        assertNull(CustomerPhotoCodec.decodeValidSyncedPhotoBytes(CustomerPhotoCodec.encodeBase64(tooBig)))
    }

    @Test
    fun processUriCropsAppliesExifStripsGpsAndEnforcesSizeAndSquareCap() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val srcFile = File(context.cacheDir, "test_photo_exif_src.jpg")
        try {
            // Rectangular 600x400 bitmap with distinct top half (red) and bottom half (green)
            val src = Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888)
            for (x in 0 until 600) {
                for (y in 0 until 400) {
                    src.setPixel(x, y, if (y < 200) Color.RED else Color.GREEN)
                }
            }
            FileOutputStream(srcFile).use { fos ->
                src.compress(Bitmap.CompressFormat.JPEG, 95, fos)
            }
            src.recycle()

            // Attach EXIF orientation ROTATE_90 plus GPS tags that must be stripped on re-encode
            val exif = ExifInterface(srcFile.absolutePath)
            exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, "28/1,36/1,0/1")
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, "N")
            exif.saveAttributes()

            val result = CustomerPhotoProcessor.processUri(context, Uri.fromFile(srcFile))
            assertTrue("Expected image processing to succeed", result.isSuccess)
            val jpegBytes = result.getOrThrow()

            assertTrue(jpegBytes.isNotEmpty())
            assertTrue("Expected <= 40 KB, got ${jpegBytes.size}", jpegBytes.size <= CustomerPhotoCodec.MAX_PHOTO_BYTES)
            assertTrue(CustomerPhotoCodec.hasValidImageBytesHeader(jpegBytes))

            val decodedOut = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
            assertEquals(256, decodedOut.width)
            assertEquals(256, decodedOut.height)

            // Verify EXIF GPS & rotation tags were stripped in re-encoded bytes
            val outExif = ExifInterface(jpegBytes.inputStream())
            assertNull(outExif.getAttribute(ExifInterface.TAG_GPS_LATITUDE))
            val outOrientation = outExif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
            assertTrue(
                outOrientation == ExifInterface.ORIENTATION_UNDEFINED ||
                    outOrientation == ExifInterface.ORIENTATION_NORMAL
            )
            decodedOut.recycle()
        } finally {
            srcFile.delete()
        }
    }

    @Test
    fun processUriRejectsNonImageTextFileCleanly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val badFile = File(context.cacheDir, "not_an_image.txt")
        try {
            badFile.writeText("This is definitely not a JPEG image", Charsets.UTF_8)
            val result = CustomerPhotoProcessor.processUri(context, Uri.fromFile(badFile))
            assertFalse(result.isSuccess)
        } finally {
            badFile.delete()
        }
    }
}
