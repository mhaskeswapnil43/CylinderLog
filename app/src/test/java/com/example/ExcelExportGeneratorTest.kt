package com.example

import com.example.data.local.BatchWithCount
import com.example.data.local.CylinderScanEntity
import com.example.domain.ExcelExportGenerator
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.zip.ZipFile

class ExcelExportGeneratorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `generates valid xlsx archive containing batch and serial data`() {
        val outFile = tempFolder.newFile("test_batch.xlsx")
        val batch = BatchWithCount(
            id = 1L,
            material = "Oxygen (O2)",
            batchNumber = "B-2026-42",
            createdAt = 1700000000000L,
            updatedAt = 1700000001000L,
            scanCount = 2,
            lastScannedAt = 1700000001000L
        )
        val scans = listOf(
            CylinderScanEntity(id = 1L, batchId = 1L, serialNumber = "CYL-1001", scannedAt = 1700000000000L),
            CylinderScanEntity(id = 2L, batchId = 1L, serialNumber = "CYL-1002", scannedAt = 1700000001000L)
        )

        ExcelExportGenerator.writeBatchWorkbook(outFile, batch, scans)

        ZipFile(outFile).use { zip ->
            val entries = zip.entries().toList().map { it.name }.toSet()
            assertTrue(entries.contains("[Content_Types].xml"))
            assertTrue(entries.contains("xl/workbook.xml"))
            assertTrue(entries.contains("xl/styles.xml"))
            assertTrue(entries.contains("xl/worksheets/sheet1.xml"))

            val sheetXml = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml"))
                .bufferedReader()
                .readText()
            assertTrue(sheetXml.contains("Serial Number"))
            assertTrue(sheetXml.contains("CYL-1001"))
            assertTrue(sheetXml.contains("CYL-1002"))
            assertTrue(sheetXml.contains("Oxygen (O2)"))
            assertTrue(sheetXml.contains("B-2026-42"))
        }
    }
}
