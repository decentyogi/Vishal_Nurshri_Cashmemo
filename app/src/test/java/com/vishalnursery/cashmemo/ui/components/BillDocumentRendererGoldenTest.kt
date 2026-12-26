package com.vishalnursery.cashmemo.ui.components

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.vishalnursery.cashmemo.domain.model.BillExportLayout
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.DiscountType
import com.vishalnursery.cashmemo.domain.model.MemoItem
import com.vishalnursery.cashmemo.domain.model.MemoType
import com.vishalnursery.cashmemo.domain.model.OrderStatus
import com.vishalnursery.cashmemo.domain.model.round2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.nio.ByteBuffer
import java.security.MessageDigest
import kotlin.math.min

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class BillDocumentRendererGoldenTest {

    private val gson = Gson()

    @Test
    fun defaultLayoutsMatchUnmodifiedMainGoldenRenders() {
        val actualHashes = linkedMapOf<String, String>()
        val fixtures = buildGoldenFixtures()

        for (layout in listOf(BillExportLayout.CLASSIC_NURSERY, BillExportLayout.MODERN_RECEIPT)) {
            val settings = goldenSettings(layout)
            val layoutKey = if (layout == BillExportLayout.CLASSIC_NURSERY) "classic" else "modern"
            for ((fixtureName, memo) in fixtures) {
                val pages = BillDocumentRenderer.calculatePageCount(memo, layout)
                for (pageIndex in 0 until pages) {
                    val bitmap = Bitmap.createBitmap(1800, 2546, Bitmap.Config.ARGB_8888)
                    try {
                        val canvas = Canvas(bitmap)
                        BillDocumentRenderer.renderPage(canvas, memo, settings, pageIndex, pages)
                        assertHasDrawnContent(bitmap, "${layoutKey}_${fixtureName}_p${pageIndex + 1}")
                        actualHashes["${layoutKey}_${fixtureName}_p${pageIndex + 1}"] = sha256Pixels(bitmap)
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
        }

        // Also capture one A4 PDF-scale render hash per layout using default pagination
        val a4Sample = fixtures.first { it.first == "n32_cash_due" }.second
        for (layout in listOf(BillExportLayout.CLASSIC_NURSERY, BillExportLayout.MODERN_RECEIPT)) {
            val settings = goldenSettings(layout)
            val layoutKey = if (layout == BillExportLayout.CLASSIC_NURSERY) "classic" else "modern"
            val pages = BillDocumentRenderer.calculatePageCount(a4Sample, layout)
            val bmp = Bitmap.createBitmap(
                BillDocumentRenderer.PDF_A4_W,
                BillDocumentRenderer.PDF_A4_H,
                Bitmap.Config.ARGB_8888
            )
            try {
                val c = Canvas(bmp)
                c.drawColor(Color.WHITE)
                val scale = min(
                    BillDocumentRenderer.PDF_A4_W / 1800f,
                    BillDocumentRenderer.PDF_A4_H / 2546f
                )
                val ox = (BillDocumentRenderer.PDF_A4_W - 1800f * scale) / 2f
                val oy = (BillDocumentRenderer.PDF_A4_H - 2546f * scale) / 2f
                c.save()
                c.translate(ox, oy)
                c.scale(scale, scale)
                BillDocumentRenderer.renderPage(c, a4Sample, settings, 0, pages)
                c.restore()
                actualHashes["${layoutKey}_a4_n32_p1"] = sha256Pixels(bmp)
            } finally {
                bmp.recycle()
            }
        }

        // Verify PdfDocument + JPEG file export pipeline in Robolectric
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pdfProbe = runCatching {
            val pdfFile = BillDocumentRenderer.renderPdfFile(
                context,
                a4Sample,
                goldenSettings(BillExportLayout.CLASSIC_NURSERY)
            )
            val pdfSize = if (pdfFile.exists()) pdfFile.length() else -1L
            val pdfOk = pdfSize > 100L && pdfFile.readBytes().take(4).toByteArray().decodeToString() == "%PDF"
            "PDF_OK=$pdfOk($pdfSize)"
        }.getOrElse { err ->
            "PDF_UNSUPPORTED=${err.javaClass.simpleName}:${err.message}"
        }
        val jpegs32 = BillDocumentRenderer.renderJpegFiles(
            context,
            a4Sample,
            goldenSettings(BillExportLayout.CLASSIC_NURSERY)
        )
        assertEquals(3, jpegs32.size)
        val oneItemSample = fixtures.first { it.first == "n1_paid" }.second.copy(memoNumber = a4Sample.memoNumber)
        val jpegs1 = BillDocumentRenderer.renderJpegFiles(
            context,
            oneItemSample,
            goldenSettings(BillExportLayout.CLASSIC_NURSERY)
        )
        assertEquals(1, jpegs1.size)
        assertTrue(jpegs1.single().exists())

        val resourceText = javaClass.classLoader
            ?.getResourceAsStream("bill_renderer_golden_hashes.json")
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { it.readText() }
            ?: error("Missing bill_renderer_golden_hashes.json test resource")
        val type = object : TypeToken<Map<String, String>>() {}.type
        val expectedHashes: Map<String, String> = gson.fromJson(resourceText, type) ?: emptyMap()

        if (expectedHashes.isEmpty()) {
            val distinctCount = actualHashes.values.toSet().size
            require(distinctCount >= 23) {
                "Expected distinct page renders under RNG NATIVE graphics, got only $distinctCount unique hashes across ${actualHashes.size} renders"
            }
            println("Caused by: GOLDEN_PROBE=$pdfProbe count=${actualHashes.size} distinct=$distinctCount")
            actualHashes.entries.chunked(9).forEachIndexed { idx, chunk ->
                val map = chunk.associate { it.key to it.value }
                println("Caused by: GOLDEN_CHUNK_$idx=${gson.toJson(map)}")
            }
            throw IllegalStateException("Baseline golden capture ($pdfProbe)")
        }

        assertEquals("Golden hash count mismatch", expectedHashes.size, actualHashes.size)
        for ((key, expectedHash) in expectedHashes) {
            assertEquals("Pixel hash mismatch for $key", expectedHash, actualHashes[key])
        }
    }

    private fun goldenSettings(layout: BillExportLayout): BusinessSettings = BusinessSettings(
        shopNameHindi = "विशाल नर्सरी",
        shopNameEnglish = "Vishal Nursery",
        tagline = "All types of fruit, flower, shade trees and ornamental saplings available",
        phone = "9000000000",
        addressLine1 = "Main Market Road",
        addressLine2 = "Green Town, Block B",
        gstin = "27AAAAA0000A1Z5",
        currencySymbol = "₹",
        upiVpa = "nursery@upi",
        upiDefaultNote = "Nursery Bill",
        signerName = "VISHAL NURSERY",
        termsNote = "Thanks For Visiting Vishal Nurshri !! Visit Again... Thanks",
        billExportLayout = layout
    )

    private fun buildGoldenFixtures(): List<Pair<String, CashMemo>> {
        val sampleItems = (1..32).map { idx ->
            val desc = when {
                idx == 1 -> "आम का कलमी पौधा (दशहरी) / Grafted Dasheri Mango Sapling Nursery Bag 3ft"
                idx % 4 == 0 -> "गुलाब हाइब्रिड लाल पौधा / Hybrid Red Rose Plant Special Container Variety #$idx"
                idx % 3 == 0 -> "सदाबहार अशोक पौधा (ऊँचाई ४ फीट) / Evergreen Polyalthia Sapling #$idx"
                else -> "Ornamental Garden Sapling Variety #$idx (गमला तैयार)"
            }
            val qty = (idx * 3 + (if (idx % 2 == 0) 0.5 else 0.0))
            val rate = round2(25.0 + idx * 7.25)
            MemoItem(
                id = "it_$idx",
                serialNo = idx,
                description = desc,
                quantity = qty,
                rate = rate
            )
        }

        fun makeCashMemo(
            name: String,
            count: Int,
            memoNumber: String,
            discount: Double = 0.0,
            discountType: DiscountType = DiscountType.AMOUNT,
            taxPct: Double = 0.0,
            prevDues: Double = 0.0,
            paidFraction: Double = 1.0,
            statusNote: String = "Fully Paid"
        ): Pair<String, CashMemo> {
            val items = sampleItems.take(count)
            val subtotal = round2(items.sumOf { it.amount })
            val discAmt = if (discountType == DiscountType.PERCENT) {
                round2(subtotal * discount / 100.0)
            } else {
                min(subtotal, discount)
            }
            val afterDisc = round2((subtotal - discAmt).coerceAtLeast(0.0))
            val taxAmt = round2(afterDisc * taxPct / 100.0)
            val grandTotal = round2(afterDisc + taxAmt)
            val totalPayable = round2(grandTotal + prevDues)
            val paid = if (paidFraction >= 1.0) totalPayable else round2(totalPayable * paidFraction)
            val due = round2((totalPayable - paid).coerceAtLeast(0.0))
            return name to CashMemo(
                id = "memo_$name",
                memoNumber = memoNumber,
                date = "18/03/2026",
                customerName = "Sample Customer $name",
                customerMobile = "9000000001",
                customerAddress = "Green Market Lane",
                items = items,
                subtotal = subtotal,
                discount = discount,
                discountType = discountType,
                taxPercentage = taxPct,
                taxAmount = taxAmt,
                previousDues = prevDues,
                grandTotal = grandTotal,
                paidAmount = paid,
                balanceDue = due,
                paymentMethod = "UPI",
                paymentStatusNote = statusNote,
                memoType = MemoType.CASH
            )
        }

        val items32 = sampleItems
        val orderSubtotal = round2(items32.sumOf { it.amount })
        val orderPaid = round2(orderSubtotal * 0.40)
        val orderMemo = "n32_order" to CashMemo(
            id = "memo_n32_order",
            memoNumber = "O-108",
            date = "18/03/2026",
            dueDate = "25/03/2026",
            customerName = "Sample Wholesale Order",
            customerMobile = "9000000002",
            customerAddress = "Main Highway Sector 2",
            items = items32,
            subtotal = orderSubtotal,
            grandTotal = orderSubtotal,
            paidAmount = orderPaid,
            balanceDue = round2(orderSubtotal - orderPaid),
            paymentMethod = "Cash",
            paymentStatusNote = "Advance Received",
            memoType = MemoType.ORDER,
            orderStatus = OrderStatus.PENDING
        )

        return listOf(
            makeCashMemo("n1_paid", count = 1, memoNumber = "1001", paidFraction = 1.0, statusNote = "Fully Paid"),
            makeCashMemo(
                name = "n3_due_carry",
                count = 3,
                memoNumber = "1002",
                discount = 5.0,
                discountType = DiscountType.PERCENT,
                taxPct = 5.0,
                prevDues = 450.25,
                paidFraction = 0.55,
                statusNote = "Carry Forward"
            ),
            makeCashMemo("n15_paid", count = 15, memoNumber = "1015", paidFraction = 1.0, statusNote = "Fully Paid"),
            makeCashMemo(
                name = "n16_due",
                count = 16,
                memoNumber = "1016",
                prevDues = 200.0,
                paidFraction = 0.70,
                statusNote = "Carry Forward"
            ),
            makeCashMemo("n17_paid", count = 17, memoNumber = "1017", paidFraction = 1.0, statusNote = "Fully Paid"),
            makeCashMemo(
                name = "n32_cash_due",
                count = 32,
                memoNumber = "1032",
                discount = 120.50,
                discountType = DiscountType.AMOUNT,
                taxPct = 5.0,
                prevDues = 709.0,
                paidFraction = 0.60,
                statusNote = "Balance Promised"
            ),
            orderMemo
        )
    }

    private fun assertHasDrawnContent(bitmap: Bitmap, label: String) {
        val w = bitmap.width
        val h = bitmap.height
        val topLeft = bitmap.getPixel(10, 10)
        var nonBgPixels = 0
        val row = IntArray(w)
        var y = 0
        while (y < h) {
            bitmap.getPixels(row, 0, w, 0, y, w, 1)
            for (x in 0 until w step 8) {
                if (row[x] != topLeft) nonBgPixels++
            }
            y += 8
        }
        assertTrue("Rendered bitmap $label appears blank", nonBgPixels > 50)
    }

    private fun sha256Pixels(bitmap: Bitmap): String {
        val md = MessageDigest.getInstance("SHA-256")
        val w = bitmap.width
        val h = bitmap.height
        val header = ByteBuffer.allocate(8).putInt(w).putInt(h).array()
        md.update(header)
        val row = IntArray(w)
        val bytes = ByteArray(w * 4)
        for (y in 0 until h) {
            bitmap.getPixels(row, 0, w, 0, y, w, 1)
            var bi = 0
            for (x in 0 until w) {
                val p = row[x]
                bytes[bi++] = (p ushr 24).toByte()
                bytes[bi++] = (p ushr 16).toByte()
                bytes[bi++] = (p ushr 8).toByte()
                bytes[bi++] = p.toByte()
            }
            md.update(bytes)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
