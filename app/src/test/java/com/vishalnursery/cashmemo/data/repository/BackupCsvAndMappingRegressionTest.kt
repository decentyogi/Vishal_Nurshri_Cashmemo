package com.vishalnursery.cashmemo.data.repository

import com.google.gson.Gson
import com.vishalnursery.cashmemo.data.remote.dto.BillDto
import com.vishalnursery.cashmemo.data.remote.dto.CustomerDto
import com.vishalnursery.cashmemo.data.remote.dto.NoteDto
import com.vishalnursery.cashmemo.data.remote.dto.PaymentAllocationDto
import com.vishalnursery.cashmemo.data.remote.dto.PaymentDto
import com.vishalnursery.cashmemo.data.remote.dto.PlantRateDto
import com.vishalnursery.cashmemo.data.remote.dto.TodoDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCsvAndMappingRegressionTest {

    private val gson = Gson()

    @Test
    fun escapeCsvCellNeutralizesFormulaInjectionAndEscapesQuotes() {
        assertEquals("\"'=SUM(A1:A2)\"", escapeCsvCell("=SUM(A1:A2)"))
        assertEquals("\"'+cmd|' /C calc'!A0\"", escapeCsvCell("+cmd|' /C calc'!A0"))
        assertEquals("\"'-10+20\"", escapeCsvCell("-10+20"))
        assertEquals("\"'@SUM(1,2)\"", escapeCsvCell("@SUM(1,2)"))
        assertEquals("\"'\t=1\"", escapeCsvCell("\t=1"))
        assertEquals("\"'\r=1\"", escapeCsvCell("\r=1"))
        assertEquals("\"'  =HYPERLINK()\"", escapeCsvCell("  =HYPERLINK()"))
        assertEquals("\"He said \"\"Hello\"\"\"", escapeCsvCell("He said \"Hello\""))
        assertEquals("\"Mango Sapling\"", escapeCsvCell("Mango Sapling"))
    }

    @Test
    fun parseValidatedBackupJsonRejectsEmptyUnrecognizedOrMalformedPayloads() {
        assertThrows(IllegalArgumentException::class.java) { parseValidatedBackupJson(gson, "") }
        assertThrows(IllegalArgumentException::class.java) { parseValidatedBackupJson(gson, "[]") }
        assertThrows(IllegalArgumentException::class.java) { parseValidatedBackupJson(gson, "{}") }
        assertThrows(IllegalArgumentException::class.java) { parseValidatedBackupJson(gson, "{\"foo\":123}") }
        assertThrows(IllegalArgumentException::class.java) { parseValidatedBackupJson(gson, "{broken") }

        val valid = parseValidatedBackupJson(gson, """{"version":7,"bills":[],"customers":[]}""")
        assertEquals(7, valid.version)
        assertTrue(valid.bills.orSafeNonNull().isEmpty())
    }

    @Test
    fun blankIdsGenerateDistinctUniqueIdsAcrossRapidBatchImports() {
        val customers = (1..10).map { CustomerDto(id = "", name = "Buyer $it").toDomain() }
        val rates = (1..10).map { PlantRateDto(id = "", name = "Plant $it").toDomain() }
        val payments = (1..10).map {
            PaymentDto(
                id = "",
                customerName = "Buyer $it",
                allocations = listOf(PaymentAllocationDto(id = "", memoId = "m$it", amount = 100.0))
            ).toDomain()
        }
        val notes = (1..10).map { NoteDto(id = "", title = "Note $it").toDomain() }
        val todos = (1..10).map { TodoDto(id = "", title = "Todo $it").toDomain() }
        val bills = (1..10).map { BillDto(id = "", memoNumber = "${1000 + it}", customerName = "Buyer $it").toDomain() }

        assertEquals(10, customers.map { it.id }.toSet().size)
        assertEquals(10, rates.map { it.id }.toSet().size)
        assertEquals(10, payments.map { it.id }.toSet().size)
        assertEquals(10, payments.map { it.allocations.first().id }.toSet().size)
        assertEquals(10, notes.map { it.id }.toSet().size)
        assertEquals(10, todos.map { it.id }.toSet().size)
        assertEquals(10, bills.map { it.id }.toSet().size)
    }

    @Test
    fun orSafeNonNullFiltersOutGsonNullArrayElementsWithoutNpe() {
        val raw = listOf("ok", null, "two")
        @Suppress("UNCHECKED_CAST")
        val typed = raw as List<String>?
        assertEquals(listOf("ok", "two"), typed.orSafeNonNull())
    }
}
