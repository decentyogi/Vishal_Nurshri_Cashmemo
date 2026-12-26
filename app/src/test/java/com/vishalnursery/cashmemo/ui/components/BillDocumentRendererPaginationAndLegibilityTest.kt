package com.vishalnursery.cashmemo.ui.components

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.test.core.app.ApplicationProvider
import com.vishalnursery.cashmemo.domain.model.BillExportLayout
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.MemoItem
import com.vishalnursery.cashmemo.domain.model.round2
import com.vishalnursery.cashmemo.domain.util.BillPagination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
class BillDocumentRendererPaginationAndLegibilityTest {

    private val probePerPageValues = listOf(5, 8, 10, 12, 15, 16, 17, 18, 20, 22, 25)

    private fun fixture32(tweak16thItem: Boolean = false): CashMemo = fixtureWithCount(32, tweak16thItem)

    private fun fixtureWithCount(count: Int, tweak16thItem: Boolean = false): CashMemo {
        val items = (1..count).map { idx ->
            val desc = when {
                idx % 5 == 1 -> "आम का कलमी पौधा (दशहरी) / Grafted Dasheri Mango Sapling Nursery Bag 3ft"
                idx % 4 == 0 -> "गुलाब हाइब्रिड लाल पौधा / Hybrid Red Rose Plant Special Variety #$idx"
                idx % 3 == 0 -> "सदाबहार अशोक पौधा (ऊँचाई ४ फीट) / Evergreen Polyalthia Sapling #$idx"
                else -> "Ornamental Garden Sapling Variety #$idx (गमला तैयार)"
            }
            val qty = idx * 10.0 + if (idx % 2 == 0) 0.5 else 0.0
            val rate = if (tweak16thItem && idx == 16) 999.75 else round2(35.0 + idx * 12.25)
            MemoItem(id = "it_$idx", serialNo = idx, description = desc, quantity = qty, rate = rate)
        }
        val subtotal = round2(items.sumOf { it.amount })
        val paid = round2(subtotal * 0.65)
        return CashMemo(
            id = "memo_leg_32",
            memoNumber = "2032",
            date = "18/03/2026",
            customerName = "Sample Nursery Buyer",
            customerMobile = "9000000001",
            customerAddress = "Main Nursery Avenue, Block B",
            items = items,
            subtotal = subtotal,
            discount = 150.50,
            taxPercentage = 5.0,
            taxAmount = round2((subtotal - 150.50) * 0.05),
            previousDues = 450.0,
            grandTotal = round2((subtotal - 150.50) * 1.05),
            paidAmount = paid,
            balanceDue = round2((subtotal - 150.50) * 1.05 + 450.0 - paid),
            paymentMethod = "UPI",
            paymentStatusNote = "Carry Forward"
        )
    }

    private fun testSettings(layout: BillExportLayout, itemsPerPage: Int?): BusinessSettings = BusinessSettings(
        shopNameHindi = "विशाल नर्सरी",
        shopNameEnglish = "Vishal Nursery",
        tagline = "All varieties of ornamental and fruit saplings available",
        phone = "9000000000",
        addressLine1 = "Main Market Road",
        addressLine2 = "Green Town",
        gstin = "27AAAAA0000A1Z5",
        upiVpa = "nursery@upi",
        billExportLayout = layout,
        itemsPerPage = itemsPerPage
    )

    @Test
    fun nonDefaultPerPageSplitsPagesSubtotalAndCleansStaleJpegs() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val memoBase = fixture32(tweak16thItem = false)
        val memoTweaked16th = fixture32(tweak16thItem = true)

        // At 15 items/page, 32 items -> [15, 15, 2], so page 1 does NOT include 16th item
        assertEquals(3, BillDocumentRenderer.calculatePageCount(memoBase, BillExportLayout.CLASSIC_NURSERY, 15))
        // At 16 items/page, 32 items -> [16, 16] (2 pages), so page 1 DOES include 16th item + Carried Over P2 subtotal
        assertEquals(2, BillDocumentRenderer.calculatePageCount(memoBase, BillExportLayout.CLASSIC_NURSERY, 16))

        val p1BaseAt15 = renderToHash(memoBase, testSettings(BillExportLayout.CLASSIC_NURSERY, 15), 0, 3)
        val p1TweakAt15 = renderToHash(memoTweaked16th, testSettings(BillExportLayout.CLASSIC_NURSERY, 15), 0, 3)
        assertEquals("Item 16 must not affect Page 1 when perPage=15", p1BaseAt15, p1TweakAt15)

        val p1BaseAt16 = renderToHash(memoBase, testSettings(BillExportLayout.CLASSIC_NURSERY, 16), 0, 2)
        val p1TweakAt16 = renderToHash(memoTweaked16th, testSettings(BillExportLayout.CLASSIC_NURSERY, 16), 0, 2)
        assertNotEquals("Item 16 must update Page 1 row & Carried Over P2 subtotal when perPage=16", p1BaseAt16, p1TweakAt16)

        // JPEG count drops cleanly from 3 to 2 and deletes orphan P3 file
        val jpegsAt15 = BillDocumentRenderer.renderJpegFiles(
            context,
            memoBase,
            testSettings(BillExportLayout.CLASSIC_NURSERY, 15)
        )
        assertEquals(3, jpegsAt15.size)
        val orphanP3 = jpegsAt15[2]
        assertTrue(orphanP3.exists())

        val jpegsAt16 = BillDocumentRenderer.renderJpegFiles(
            context,
            memoBase,
            testSettings(BillExportLayout.CLASSIC_NURSERY, 16)
        )
        assertEquals(2, jpegsAt16.size)
        assertTrue(jpegsAt16.all { it.exists() })
        assertTrue("Stale P3 file should be cleaned up", !orphanP3.exists())
    }

    @Test
    fun legibilityCheckAcrossLayoutsAndPerPageRange() {
        val memo = fixture32()
        val longestHindiEnglish = memo.items.first().description.trim()
        val metricsSummary = mutableListOf<String>()
        val classicWidth = (992f - 196f - 30f).toInt() // 766px
        val modernWidth = (978f - 198f - 28f).toInt()  // 752px

        for (perPage in BillPagination.MIN_ITEMS_PER_PAGE..BillPagination.MAX_ITEMS_PER_PAGE) {
            if (perPage !in probePerPageValues) continue

            // Classic legibility metrics
            val cRowH = BillPagination.rowHeightPx(BillExportLayout.CLASSIC_NURSERY, perPage)
            val cScale = if (cRowH < 78f) cRowH / 78f else 1f
            val cPropPt = (25f * cScale) * (842f / 2546f)
            val cRenderedMinPt = maxOf(20f, 25f * cScale) * (842f / 2546f)
            val cBoxH = if (cRowH < 78f) cRowH - 2f * (4f * cScale).coerceAtLeast(1.5f) else cRowH - 8f
            val cFit = probeDescriptionFit(
                text = longestHindiEnglish,
                width = classicWidth,
                boxHeight = cBoxH,
                initialSize = maxOf(20f, 25f * cScale),
                minSize = 20f
            )

            // Modern legibility metrics
            val mRowH = BillPagination.rowHeightPx(BillExportLayout.MODERN_RECEIPT, perPage)
            val mScale = if (mRowH < 72f) mRowH / 72f else 1f
            val mPropPt = (25f * mScale) * (842f / 2546f)
            val mBoxH = if (mRowH < 72f) mRowH - 2f * (4f * mScale).coerceAtLeast(1.5f) else mRowH - 8f
            val mFit = probeDescriptionFit(
                text = longestHindiEnglish,
                width = modernWidth,
                boxHeight = mBoxH,
                initialSize = maxOf(20f, 25f * mScale),
                minSize = 20f
            )

            // Verify rendered Classic seam pixels & Modern footer gap pixels at 1800x2546 and 595x842 A4 scale
            val cOverlap = hasClassicRowDividerCollision(memo, perPage)
            val mFullFinalMemo = fixtureWithCount(perPage * 2)
            val mFooterOverlap = hasModernFooterCollision(mFullFinalMemo, perPage)
            val a4ClassicNonBlank = rendersNonBlankAtA4(memo, BillExportLayout.CLASSIC_NURSERY, perPage)
            val a4ModernNonBlank = rendersNonBlankAtA4(mFullFinalMemo, BillExportLayout.MODERN_RECEIPT, perPage)
            assertTrue("Classic A4 scale render blank at perPage=$perPage", a4ClassicNonBlank)
            assertTrue("Modern A4 scale render blank at perPage=$perPage", a4ModernNonBlank)

            assertTrue(
                "Classic proportional/rendered font below ~6.5pt at perPage=$perPage (rendered=${"%.2f".format(cRenderedMinPt)}pt)",
                cRenderedMinPt >= 6.5f
            )
            assertTrue(
                "Modern rendered font below ~6.5pt at perPage=$perPage",
                (maxOf(20f, 25f * mScale) * (842f / 2546f)) >= 6.5f
            )
            assertTrue(
                "Classic row text touched divider at perPage=$perPage",
                !cOverlap
            )
            assertTrue(
                "Modern table collided with footer at perPage=$perPage",
                !mFooterOverlap
            )

            // Record diagnostic summary so we can verify whether any value dropped to 1-line ellipsis or <6.5pt proportional
            metricsSummary += "p=$perPage:C(h=${cRowH.toInt()},propPt=${"%.1f".format(cPropPt)},fit=${cFit}) M(h=${mRowH.toInt()},propPt=${"%.1f".format(mPropPt)},fit=${mFit})"
        }

        // Every value in allowed range [MIN, MAX] must render 2-line Hindi+English item names WITHOUT forced 1-line ellipsis
        // AND without proportional font falling below ~6.5pt at A4.
        println("Caused by: LEGIBILITY_MATRIX=${metricsSummary.joinToString(" ; ")}")
        for (perPage in listOf(5, 8, 10, 12, 15, 16, 17, 18, 20, 22, 25)) {
            if (perPage !in BillPagination.MIN_ITEMS_PER_PAGE..BillPagination.MAX_ITEMS_PER_PAGE) continue
            val cRowH = BillPagination.rowHeightPx(BillExportLayout.CLASSIC_NURSERY, perPage)
            val cScale = if (cRowH < 78f) cRowH / 78f else 1f
            val cBoxH = if (cRowH < 78f) cRowH - 2f * (4f * cScale).coerceAtLeast(1.5f) else cRowH - 8f
            val cFit = probeDescriptionFit(
                text = longestHindiEnglish,
                width = classicWidth,
                boxHeight = cBoxH,
                initialSize = maxOf(20f, 25f * cScale),
                minSize = 20f
            )
            if (cFit == "ELLIP" || cFit.startsWith("1L") || (25f * cScale) * (842f / 2546f) < 6.45f) {
                throw IllegalStateException(
                    "Upper bound probe at perPage=$perPage failed clean 2-line >=6.5pt check",
                    AssertionError("LEGIBILITY_REPORT=${metricsSummary.joinToString(" ; ")}")
                )
            }
        }
    }

    private fun probeDescriptionFit(
        text: String,
        width: Int,
        boxHeight: Float,
        initialSize: Float,
        minSize: Float
    ): String {
        fun build(size: Float, maxLines: Int): StaticLayout {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(true)
                .setMaxLines(maxLines)
                .build()
        }
        var s = initialSize
        while (s >= minSize - 0.01f) {
            val sz = s.coerceAtLeast(minSize)
            val l = build(sz, 2)
            if (l.lineCount <= 2 && l.getLineEnd(l.lineCount - 1) == text.length && l.height <= boxHeight) {
                return "${l.lineCount}L@${sz.toInt()}"
            }
            s -= 0.5f
        }
        s = initialSize
        while (s >= minSize - 0.01f) {
            val sz = s.coerceAtLeast(minSize)
            val l = build(sz, 1)
            if (l.lineCount == 1 && l.getLineEnd(0) == text.length && l.height <= boxHeight) {
                return "1L@${sz.toInt()}"
            }
            s -= 0.5f
        }
        return "ELLIP"
    }

    private fun hasClassicRowDividerCollision(memo: CashMemo, perPage: Int): Boolean {
        val bitmap = Bitmap.createBitmap(1800, 2546, Bitmap.Config.ARGB_8888)
        return try {
            val settings = testSettings(BillExportLayout.CLASSIC_NURSERY, perPage)
            val pages = BillDocumentRenderer.calculatePageCount(memo, settings.billExportLayout, perPage)
            BillDocumentRenderer.renderPage(Canvas(bitmap), memo, settings, 0, pages)
            val rowHeight = BillPagination.rowHeightPx(BillExportLayout.CLASSIC_NURSERY, perPage)
            val row = IntArray(700)
            // Check horizontal strip right above/below each row divider line inside description box (excluding column lines & subtle watermark tint #E9E2DC)
            for (r in 1 until minOf(perPage, memo.items.size)) {
                val ry = (BillPagination.CLASSIC_ROWS_TOP + r * rowHeight).toInt()
                // Text dark ink has low brightness; divider is #DFC1C6 (avg ~203), watermark is #E9E2DC (~228). Ink <= 110 brightness indicates glyph pixel on seam.
                for (y in listOf(ry, ry - 1, ry + 1)) {
                    bitmap.getPixels(row, 0, 700, 210, y, 700, 1)
                    for (px in row) {
                        val lum = (Color.red(px) + Color.green(px) + Color.blue(px)) / 3
                        if (lum < 110) return true
                    }
                }
            }
            false
        } finally {
            bitmap.recycle()
        }
    }

    private fun rendersNonBlankAtA4(memo: CashMemo, layout: BillExportLayout, perPage: Int): Boolean {
        val bmp = Bitmap.createBitmap(BillDocumentRenderer.PDF_A4_W, BillDocumentRenderer.PDF_A4_H, Bitmap.Config.ARGB_8888)
        return try {
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.WHITE)
            val scale = min(BillDocumentRenderer.PDF_A4_W / 1800f, BillDocumentRenderer.PDF_A4_H / 2546f)
            canvas.save()
            canvas.translate(
                (BillDocumentRenderer.PDF_A4_W - 1800f * scale) / 2f,
                (BillDocumentRenderer.PDF_A4_H - 2546f * scale) / 2f
            )
            canvas.scale(scale, scale)
            val settings = testSettings(layout, perPage)
            val pages = BillDocumentRenderer.calculatePageCount(memo, layout, perPage)
            BillDocumentRenderer.renderPage(canvas, memo, settings, 0, pages)
            canvas.restore()
            val bg = bmp.getPixel(5, 5)
            var nonBg = 0
            for (y in 20 until BillDocumentRenderer.PDF_A4_H - 20 step 8) {
                for (x in 20 until BillDocumentRenderer.PDF_A4_W - 20 step 8) {
                    if (bmp.getPixel(x, y) != bg) nonBg++
                }
            }
            nonBg > 40
        } finally {
            bmp.recycle()
        }
    }

    private fun hasModernFooterCollision(memo: CashMemo, perPage: Int): Boolean {
        val bitmap = Bitmap.createBitmap(1800, 2546, Bitmap.Config.ARGB_8888)
        return try {
            val settings = testSettings(BillExportLayout.MODERN_RECEIPT, perPage)
            val pages = BillDocumentRenderer.calculatePageCount(memo, settings.billExportLayout, perPage)
            // Check both non-final page 0 (if > 1) and final page (last page with full-ish rows if 2-page 32/16)
            for (pageIdx in setOf(0, pages - 1)) {
                val sliceSize = BillPagination.pageSlice(pageIdx, perPage, memo.items.size).count()
                if (sliceSize == 0) continue
                BillDocumentRenderer.renderPage(Canvas(bitmap), memo, settings, pageIdx, pages)
                val rowHeight = BillPagination.rowHeightPx(BillExportLayout.MODERN_RECEIPT, perPage)
                val rowsBottom = (BillPagination.MODERN_ROWS_TOP + sliceSize * rowHeight).toInt()
                // Gap below table frame (2px stroke) up to footerTop (rowsBottom + 36) must be blank cream
                val gapTop = rowsBottom + 5
                val gapBottom = rowsBottom + 30
                val row = IntArray(1560)
                val bg = Color.parseColor("#FFFDF9")
                for (y in gapTop..gapBottom) {
                    bitmap.getPixels(row, 0, 1560, 120, y, 1560, 1)
                    for (px in row) {
                        if (px != bg) return true
                    }
                }
            }
            false
        } finally {
            bitmap.recycle()
        }
    }

    private fun rendersNonBlankAtA4(memo: CashMemo, layout: BillExportLayout, perPage: Int): Boolean {
        val bmp = Bitmap.createBitmap(BillDocumentRenderer.PDF_A4_W, BillDocumentRenderer.PDF_A4_H, Bitmap.Config.ARGB_8888)
        return try {
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.WHITE)
            val scale = min(BillDocumentRenderer.PDF_A4_W / 1800f, BillDocumentRenderer.PDF_A4_H / 2546f)
            canvas.save()
            canvas.translate(
                (BillDocumentRenderer.PDF_A4_W - 1800f * scale) / 2f,
                (BillDocumentRenderer.PDF_A4_H - 2546f * scale) / 2f
            )
            canvas.scale(scale, scale)
            val settings = testSettings(layout, perPage)
            val pages = BillDocumentRenderer.calculatePageCount(memo, layout, perPage)
            BillDocumentRenderer.renderPage(canvas, memo, settings, 0, pages)
            canvas.restore()
            val bg = bmp.getPixel(5, 5)
            var nonBg = 0
            for (y in 20 until BillDocumentRenderer.PDF_A4_H - 20 step 8) {
                for (x in 20 until BillDocumentRenderer.PDF_A4_W - 20 step 8) {
                    if (bmp.getPixel(x, y) != bg) nonBg++
                }
            }
            nonBg > 40
        } finally {
            bmp.recycle()
        }
    }

    private fun renderToHash(
        memo: CashMemo,
        settings: BusinessSettings,
        pageIndex: Int,
        totalPages: Int
    ): String {
        val bitmap = Bitmap.createBitmap(1800, 2546, Bitmap.Config.ARGB_8888)
        return try {
            BillDocumentRenderer.renderPage(Canvas(bitmap), memo, settings, pageIndex, totalPages)
            val md = MessageDigest.getInstance("SHA-256")
            md.update(ByteBuffer.allocate(8).putInt(1800).putInt(2546).array())
            val row = IntArray(1800)
            val bytes = ByteArray(1800 * 4)
            for (y in 0 until 2546) {
                bitmap.getPixels(row, 0, 1800, 0, y, 1800, 1)
                var bi = 0
                for (x in 0 until 1800) {
                    val p = row[x]
                    bytes[bi++] = (p ushr 24).toByte()
                    bytes[bi++] = (p ushr 16).toByte()
                    bytes[bi++] = (p ushr 8).toByte()
                    bytes[bi++] = p.toByte()
                }
                md.update(bytes)
            }
            md.digest().joinToString("") { "%02x".format(it) }
        } finally {
            bitmap.recycle()
        }
    }
}
