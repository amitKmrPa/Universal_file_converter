package com.example.utils

import org.apache.poi.ss.usermodel.FillPatternType
import org.apache.poi.ss.usermodel.IndexedColors
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.File
import java.io.FileOutputStream

object ExcelWriter {

    /**
     * Writes table data (list of rows) into a modern, beautifully styled Excel (.xlsx) file.
     * Generates a highlighted bold header row with professional styling and auto-fits columns.
     */
    fun writeTableToExcel(file: File, tableData: List<List<String>>): Boolean {
        if (tableData.isEmpty()) return false
        var workbook: XSSFWorkbook? = null
        try {
            workbook = XSSFWorkbook()
            val sheet = workbook.createSheet("Sheet1")

            // Create professional header cell styles
            val headerFont = workbook.createFont().apply {
                bold = true
                color = IndexedColors.WHITE.getIndex()
                fontHeightInPoints = 11.toShort()
            }
            val headerStyle = workbook.createCellStyle().apply {
                setFont(headerFont)
                fillForegroundColor = IndexedColors.CORNFLOWER_BLUE.getIndex()
                fillPattern = FillPatternType.SOLID_FOREGROUND
            }

            // Create standard data row styles (e.g., standard font)
            val dataFont = workbook.createFont().apply {
                fontHeightInPoints = 10.toShort()
            }
            val dataStyle = workbook.createCellStyle().apply {
                setFont(dataFont)
            }

            // Populate rows
            for (r in tableData.indices) {
                val rowData = tableData[r]
                val row = sheet.createRow(r)
                
                for (c in rowData.indices) {
                    val cell = row.createCell(c)
                    cell.setCellValue(rowData[c])
                    
                    if (r == 0) {
                        cell.cellStyle = headerStyle
                    } else {
                        cell.cellStyle = dataStyle
                    }
                }
            }

            // Auto-size columns to fit data beautifully
            if (tableData.isNotEmpty()) {
                val maxCols = tableData.maxOf { it.size }
                for (c in 0 until maxCols) {
                    try {
                        sheet.autoSizeColumn(c)
                        // Add a little padding to the auto-sized column for clean aesthetics
                        val currentWidth = sheet.getColumnWidth(c)
                        sheet.setColumnWidth(c, (currentWidth + 1200).coerceAtMost(20000))
                    } catch (e: Exception) {
                        // Ignore auto-size failures for specific columns if any
                    }
                }
            }

            // Write to destination file
            FileOutputStream(file).use { out ->
                workbook.write(out)
            }
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        } finally {
            try {
                workbook?.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
