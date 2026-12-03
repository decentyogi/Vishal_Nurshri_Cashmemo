package com.vishalnursery.cashmemo.ui.screens

import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerPayment
import com.vishalnursery.cashmemo.domain.model.CustomerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class CustomerMatchingAndCacheRegressionTest {

    @Test
    fun sameNameDifferentPhoneCustomersNeverBleedBillsOrPayments() {
        val customerA = CustomerProfile(
            id = "cust_a",
            name = "Same Name Nursery",
            phoneNumber = "9000000001"
        )
        val billForCustomerA = CashMemo(
            id = "b_a",
            memoNumber = "1001",
            customerName = "Same Name Nursery",
            customerMobile = "9000000001",
            createdAt = 100L
        )
        val billForCustomerB = CashMemo(
            id = "b_b",
            memoNumber = "1002",
            customerName = "Same Name Nursery",
            customerMobile = "9000000099",
            createdAt = 200L
        )
        val filteredBills = filterBillsForCustomer(customerA, listOf(billForCustomerA, billForCustomerB))
        assertEquals(listOf("b_a"), filteredBills.map { it.id })

        val payForA = CustomerPayment(
            id = "p_a",
            customerId = "cust_a",
            customerName = "Same Name Nursery",
            customerMobile = "9000000001",
            amount = 200.0,
            createdAt = 150L
        )
        val payForB = CustomerPayment(
            id = "p_b",
            customerId = "cust_b",
            customerName = "Same Name Nursery",
            customerMobile = "9000000099",
            amount = 500.0,
            createdAt = 250L
        )
        val filteredPays = filterPaymentsForCustomer(customerA, listOf(payForA, payForB))
        assertEquals(listOf("p_a"), filteredPays.map { it.id })
    }

    @Test
    fun createScanCacheFileUsesScansSubdirAndPrunesLegacyAndStaleFiles() {
        val cacheDir = Files.createTempDirectory("scan_cache_test_").toFile()
        try {
            val legacyRootScan = File(cacheDir, "scan_1000.jpg").apply { writeText("old") }
            val scansDir = File(cacheDir, "scans").apply { mkdirs() }
            val veryOld = File(scansDir, "scan_1.jpg").apply {
                writeText("stale")
                setLastModified(1_000L)
            }
            val recent1 = File(scansDir, "scan_2.jpg").apply {
                writeText("r1")
                setLastModified(100_000_000_000L)
            }

            val next = createScanCacheFile(
                cacheDir = cacheDir,
                nowMs = 100_000_001_000L,
                maxAgeMs = 24L * 60L * 60L * 1000L,
                maxKeep = 2
            )
            assertEquals("scans", next.parentFile?.name)
            assertFalse(legacyRootScan.exists())
            assertFalse(veryOld.exists())
            assertTrue(recent1.exists())
        } finally {
            cacheDir.deleteRecursively()
        }
    }
}
