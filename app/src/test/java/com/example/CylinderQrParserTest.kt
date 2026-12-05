package com.example

import com.example.domain.CylinderQrParser
import com.example.domain.QrParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CylinderQrParserTest {

    @Test
    fun `extracts only serial number from json payload`() {
        val raw = """{"serial_number":"cyl-90421","manufacturing_number":"MFG-2021","hst_due_date":"2028-05"}"""
        val result = CylinderQrParser.extractSerialNumber(raw)
        assertEquals(QrParseResult.Success("CYL-90421"), result)
    }

    @Test
    fun `extracts only serial number from multiline key value payload`() {
        val raw = """
            Manufacturing No: MFG-8821
            Serial Number: O2-77412
            HST Due Date: 2029-11
        """.trimIndent()
        val result = CylinderQrParser.extractSerialNumber(raw)
        assertEquals(QrParseResult.Success("O2-77412"), result)
    }

    @Test
    fun `extracts only serial number from semicolon or pipe delimited payload`() {
        val raw = "SN=N2-55019;MFG=9910;HST=08/2028"
        val result = CylinderQrParser.extractSerialNumber(raw)
        assertEquals(QrParseResult.Success("N2-55019"), result)

        val positional = "AR-33108|MFG-440|2027-06"
        assertEquals(QrParseResult.Success("AR-33108"), CylinderQrParser.extractSerialNumber(positional))
    }

    @Test
    fun `extracts serial from query param url`() {
        val raw = "https://plant.example.com/cyl?mfg=101&sn=CO2-1190&hst=2027-01"
        assertEquals(QrParseResult.Success("CO2-1190"), CylinderQrParser.extractSerialNumber(raw))
    }

    @Test
    fun `rejects empty or date only payloads`() {
        assertTrue(CylinderQrParser.extractSerialNumber("   ") is QrParseResult.Invalid)
        assertTrue(CylinderQrParser.extractSerialNumber("2027-05-12") is QrParseResult.Invalid)
        assertTrue(
            CylinderQrParser.extractSerialNumber("MFG: 9912\nHST Due: 2028-04") is QrParseResult.Invalid
        )
    }
}
