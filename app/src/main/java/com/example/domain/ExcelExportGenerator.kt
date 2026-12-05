package com.example.domain

import com.example.data.local.BatchWithCount
import com.example.data.local.CylinderScanEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Lightweight, zero-dependency Office Open XML (.xlsx) workbook generator.
 * Produces standards-compliant Excel spreadsheets readable by Microsoft Excel,
 * Google Sheets, and LibreOffice Calc completely offline.
 */
object ExcelExportGenerator {

    fun writeBatchWorkbook(
        targetFile: File,
        batch: BatchWithCount,
        scans: List<CylinderScanEntity>
    ) {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

        ZipOutputStream(FileOutputStream(targetFile)).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", contentTypesXml())
            writeZipEntry(zip, "_rels/.rels", rootRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", workbookXml())
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeZipEntry(zip, "xl/styles.xml", stylesXml())
            writeZipEntry(
                zip,
                "xl/worksheets/sheet1.xml",
                worksheetXml(batch, scans, dateFormat)
            )
        }
    }

    private fun writeZipEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
          <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
          <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
        </Types>
    """.trimIndent()

    private fun rootRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
        </Relationships>
    """.trimIndent()

    private fun workbookXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                  xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets>
            <sheet name="Cylinder Log" sheetId="1" r:id="rId1"/>
          </sheets>
        </workbook>
    """.trimIndent()

    private fun workbookRelsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
          <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
        </Relationships>
    """.trimIndent()

    private fun stylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <fonts count="2">
            <font>
              <sz val="11"/>
              <name val="Calibri"/>
            </font>
            <font>
              <b/>
              <sz val="11"/>
              <color rgb="FFFFFFFF"/>
              <name val="Calibri"/>
            </font>
          </fonts>
          <fills count="3">
            <fill><patternFill patternType="none"/></fill>
            <fill><patternFill patternType="gray125"/></fill>
            <fill>
              <patternFill patternType="solid">
                <fgColor rgb="FF0F4C81"/>
                <bgColor indexed="64"/>
              </patternFill>
            </fill>
          </fills>
          <borders count="2">
            <border><left/><right/><top/><bottom/><diagonal/></border>
            <border>
              <left style="thin"><color rgb="FFD0D7DE"/></left>
              <right style="thin"><color rgb="FFD0D7DE"/></right>
              <top style="thin"><color rgb="FFD0D7DE"/></top>
              <bottom style="thin"><color rgb="FFD0D7DE"/></bottom>
              <diagonal/>
            </border>
          </borders>
          <cellStyleXfs count="1">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
          </cellStyleXfs>
          <cellXfs count="2">
            <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"/>
            <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
          </cellXfs>
          <cellStyles count="1">
            <cellStyle name="Normal" xfId="0" builtinId="0"/>
          </cellStyles>
        </styleSheet>
    """.trimIndent()

    private fun worksheetXml(
        batch: BatchWithCount,
        scans: List<CylinderScanEntity>,
        dateFormat: SimpleDateFormat
    ): String {
        val sb = StringBuilder()
        sb.appendLine("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.appendLine("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.appendLine("  <cols>")
        sb.appendLine("""    <col min="1" max="1" width="10" customWidth="1"/>""")
        sb.appendLine("""    <col min="2" max="2" width="26" customWidth="1"/>""")
        sb.appendLine("""    <col min="3" max="3" width="22" customWidth="1"/>""")
        sb.appendLine("""    <col min="4" max="4" width="22" customWidth="1"/>""")
        sb.appendLine("""    <col min="5" max="5" width="24" customWidth="1"/>""")
        sb.appendLine("  </cols>")
        sb.appendLine("  <sheetData>")

        // Header row (Row 1, style index 1 = bold white on cobalt)
        sb.appendLine("""    <row r="1">""")
        sb.appendLine(inlineStrCell("A1", "Sr. No.", style = 1))
        sb.appendLine(inlineStrCell("B1", "Serial Number", style = 1))
        sb.appendLine(inlineStrCell("C1", "Material", style = 1))
        sb.appendLine(inlineStrCell("D1", "Batch Number", style = 1))
        sb.appendLine(inlineStrCell("E1", "Scanned At", style = 1))
        sb.appendLine("    </row>")

        // Data rows sorted chronologically (oldest -> newest) for clean audit trail
        val orderedScans = scans.sortedWith(compareBy<CylinderScanEntity> { it.scannedAt }.thenBy { it.id })
        orderedScans.forEachIndexed { index, scan ->
            val rowNum = index + 2
            val formattedDate = dateFormat.format(Date(scan.scannedAt))
            sb.appendLine("""    <row r="$rowNum">""")
            sb.appendLine(numberCell("A$rowNum", index + 1, style = 0))
            sb.appendLine(inlineStrCell("B$rowNum", scan.serialNumber, style = 0))
            sb.appendLine(inlineStrCell("C$rowNum", batch.material, style = 0))
            sb.appendLine(inlineStrCell("D$rowNum", batch.batchNumber, style = 0))
            sb.appendLine(inlineStrCell("E$rowNum", formattedDate, style = 0))
            sb.appendLine("    </row>")
        }

        sb.appendLine("  </sheetData>")
        sb.appendLine("</worksheet>")
        return sb.toString()
    }

    private fun numberCell(ref: String, value: Int, style: Int): String =
        """      <c r="$ref" s="$style"><v>$value</v></c>"""

    private fun inlineStrCell(ref: String, value: String, style: Int): String =
        """      <c r="$ref" s="$style" t="inlineStr"><is><t>${escapeXml(value)}</t></is></c>"""

    private fun escapeXml(input: String): String {
        val out = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> out.append("&amp;")
                '<' -> out.append("&lt;")
                '>' -> out.append("&gt;")
                '"' -> out.append("&quot;")
                '\'' -> out.append("&apos;")
                else -> out.append(ch)
            }
        }
        return out.toString()
    }
}
