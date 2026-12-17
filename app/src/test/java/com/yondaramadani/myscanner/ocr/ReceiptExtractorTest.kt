package com.yondaramadani.myscanner.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptExtractorTest {
    @Test
    fun readsMerchantDateAndTotalFromIndonesianReceipt() {
        val text = """
            TOKO MAJU JAYA
            Jl. Melati 12
            17/12/2026 14.05
            Kopi susu     18.000
            Roti bakar    12.000
            TOTAL         Rp 30.000
            Terima kasih
        """.trimIndent()
        val fields = ReceiptExtractor.extract(text)
        assertEquals("TOKO MAJU JAYA", fields.merchant)
        assertEquals("17/12/2026", fields.date)
        assertTrue(fields.total!!.contains("30.000"))
    }

    @Test
    fun readsNamedMonthDate() {
        val fields = ReceiptExtractor.extract("Warung Sari\n12 Januari 2026\nJumlah 45.500")
        assertEquals("Warung Sari", fields.merchant)
        assertEquals("12 Januari 2026", fields.date)
        assertTrue(fields.total!!.contains("45.500"))
    }
}
