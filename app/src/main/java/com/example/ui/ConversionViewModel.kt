package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.database.ConversionHistoryItem
import com.example.data.repository.ConversionRepository
import com.example.utils.ExcelWriter
import com.example.utils.FileParser
import com.example.utils.GeminiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

class ConversionViewModel(private val repository: ConversionRepository) : ViewModel() {

    // Retrieve full conversion history reactively
    val history: StateFlow<List<ConversionHistoryItem>> = repository.allHistory
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Current app state
    val isConverting = MutableStateFlow(false)
    val conversionError = MutableStateFlow<String?>(null)

    // Excel editor states
    private val _activePreviewItem = MutableStateFlow<ConversionHistoryItem?>(null)
    val activePreviewItem: StateFlow<ConversionHistoryItem?> = _activePreviewItem

    private val _activeTableData = MutableStateFlow<List<List<String>>?>(null)
    val activeTableData: StateFlow<List<List<String>>?> = _activeTableData

    val isEditing = MutableStateFlow(false)

    /**
     * Loads a specific conversion item for viewing and interactive spreadsheet editing.
     */
    fun loadItemForViewing(item: ConversionHistoryItem) {
        viewModelScope.launch {
            _activePreviewItem.value = item
            try {
                val grid = GeminiService.parseJsonGrid(item.jsonData)
                _activeTableData.value = grid
            } catch (e: Exception) {
                _activeTableData.value = null
                conversionError.value = "Failed to load grid: ${e.localizedMessage}"
            }
        }
    }

    /**
     * Closes the active table viewer.
     */
    fun closeTableViewer() {
        _activePreviewItem.value = null
        _activeTableData.value = null
        isEditing.value = false
    }

    /**
     * Updates a single cell, automatically saves it to the SQLite Room DB,
     * and compiles the updated structure directly back to the physical Excel file.
     */
    fun updateActiveTableCell(rowIndex: Int, colIndex: Int, newValue: String) {
        val currentTable = _activeTableData.value ?: return
        val currentItem = _activePreviewItem.value ?: return

        val mutableTable = currentTable.map { it.toMutableList() }.toMutableList()
        if (rowIndex < mutableTable.size && colIndex < mutableTable[rowIndex].size) {
            mutableTable[rowIndex][colIndex] = newValue
            _activeTableData.value = mutableTable

            viewModelScope.launch(Dispatchers.IO) {
                val file = File(currentItem.outputFilePath)
                // Write back to the physical Excel spreadsheet
                ExcelWriter.writeTableToExcel(file, mutableTable)

                // Generate updated JSON representation
                val jsonArray = JSONArray()
                for (row in mutableTable) {
                    val rowArray = JSONArray()
                    for (cell in row) {
                        rowArray.put(cell)
                    }
                    jsonArray.put(rowArray)
                }

                val updatedItem = currentItem.copy(
                    jsonData = jsonArray.toString(),
                    rowCount = mutableTable.size,
                    columnCount = if (mutableTable.isNotEmpty()) mutableTable[0].size else 0
                )
                repository.update(updatedItem)
                _activePreviewItem.value = updatedItem
            }
        }
    }

    /**
     * Adds a new row to the end of the spreadsheet.
     */
    fun addNewRow() {
        val currentTable = _activeTableData.value ?: return
        val currentItem = _activePreviewItem.value ?: return
        if (currentTable.isEmpty()) return

        val colsCount = currentTable[0].size
        val newRow = List(colsCount) { "" }
        val mutableTable = currentTable.toMutableList()
        mutableTable.add(newRow)

        _activeTableData.value = mutableTable
        saveActiveTableChanges(currentItem, mutableTable)
    }

    /**
     * Adds a new column to the spreadsheet.
     */
    fun addNewColumn(colName: String) {
        val currentTable = _activeTableData.value ?: return
        val currentItem = _activePreviewItem.value ?: return
        if (currentTable.isEmpty()) return

        val mutableTable = currentTable.map { row ->
            val mutableRow = row.toMutableList()
            if (row == currentTable[0]) {
                mutableRow.add(colName.ifBlank { "Column ${row.size + 1}" })
            } else {
                mutableRow.add("")
            }
            mutableRow.toList()
        }.toMutableList()

        _activeTableData.value = mutableTable
        saveActiveTableChanges(currentItem, mutableTable)
    }

    private fun saveActiveTableChanges(currentItem: ConversionHistoryItem, table: List<List<String>>) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = File(currentItem.outputFilePath)
            ExcelWriter.writeTableToExcel(file, table)

            val jsonArray = JSONArray()
            for (row in table) {
                val rowArray = JSONArray()
                for (cell in row) {
                    rowArray.put(cell)
                }
                jsonArray.put(rowArray)
            }

            val updatedItem = currentItem.copy(
                jsonData = jsonArray.toString(),
                rowCount = table.size,
                columnCount = if (table.isNotEmpty()) table[0].size else 0
            )
            repository.update(updatedItem)
            _activePreviewItem.value = updatedItem
        }
    }

    /**
     * Deletes a conversion history record and deletes its corresponding output Excel spreadsheet.
     */
    fun deleteHistoryItem(item: ConversionHistoryItem) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.delete(item.id)
            try {
                val file = File(item.outputFilePath)
                if (file.exists()) {
                    file.delete()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            if (_activePreviewItem.value?.id == item.id) {
                _activePreviewItem.value = null
                _activeTableData.value = null
            }
        }
    }

    /**
     * Clears all history items and deletes local spreadsheet caches.
     */
    fun clearAllHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            _activePreviewItem.value = null
            _activeTableData.value = null
            isEditing.value = false
            
            // Delete files first
            history.value.forEach { item ->
                try {
                    val file = File(item.outputFilePath)
                    if (file.exists()) {
                        file.delete()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            repository.clearAll()
        }
    }

    /**
     * Converts any input file URI (CSV, JSON, TSV, TXT, PDF, Image) into Excel.
     */
    fun convertFile(
        context: Context,
        uri: Uri,
        originalName: String,
        originalSize: Long,
        mimeType: String,
        useAiForTxt: Boolean = false
    ) {
        viewModelScope.launch {
            isConverting.value = true
            conversionError.value = null

            try {
                val ext = originalName.substringAfterLast(".").lowercase()
                var tableData: List<List<String>> = emptyList()

                withContext(Dispatchers.IO) {
                    when {
                        // 1. CSV local parsing
                        ext == "csv" || mimeType == "text/csv" -> {
                            val text = FileParser.readTextFromUri(context, uri)
                            tableData = FileParser.parseCsv(text)
                        }

                        // 2. TSV local parsing
                        ext == "tsv" || ext == "tab" || mimeType == "text/tab-separated-values" -> {
                            val text = FileParser.readTextFromUri(context, uri)
                            tableData = FileParser.parseTsv(text)
                        }

                        // 3. JSON local parsing
                        ext == "json" || mimeType == "application/json" -> {
                            val text = FileParser.readTextFromUri(context, uri)
                            tableData = FileParser.parseJsonText(text)
                        }

                        // 4. Plain text file (TXT)
                        ext == "txt" || mimeType.startsWith("text/") -> {
                            val text = FileParser.readTextFromUri(context, uri)
                            if (useAiForTxt) {
                                // Enlists Gemini API for logs or text files
                                tableData = GeminiService.parseTextWithAI(text)
                            } else {
                                // Default local parser as standard CSV line-by-line fallback
                                tableData = FileParser.parseCsv(text)
                            }
                        }

                        // 5. PDF documents
                        ext == "pdf" || mimeType == "application/pdf" -> {
                            // Render page images from PDF
                            val bitmaps = FileParser.renderPdfToBitmaps(context, uri)
                            if (bitmaps.isEmpty()) {
                                throw Exception("PDF rendered empty pages")
                            }
                            // Process images through Gemini
                            tableData = GeminiService.parseImagesWithAI(bitmaps, "PDF Document")
                        }

                        // 6. Visual images (PNG, JPEG, WebP, BMP)
                        ext == "png" || ext == "jpg" || ext == "jpeg" || ext == "webp" || mimeType.startsWith("image/") -> {
                            val bitmap = FileParser.loadBitmapFromUri(context, uri)
                            tableData = GeminiService.parseImagesWithAI(listOf(bitmap), "Image Table Scan")
                        }

                        else -> {
                            // General fallback: Try loading as a text file and use AI parsing
                            try {
                                val text = FileParser.readTextFromUri(context, uri)
                                tableData = GeminiService.parseTextWithAI(text)
                            } catch (e: Exception) {
                                throw Exception("Unsupported file format '$ext'. Please convert PDF, CSV, JSON, TXT, or Image files.")
                            }
                        }
                    }
                }

                if (tableData.isEmpty() || tableData[0].isEmpty()) {
                    throw Exception("No data could be extracted from this file. Ensure the file is not empty.")
                }

                // Compile into dynamic Excel spreadsheet (.xlsx)
                val outputDirectory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                val cleanBaseName = originalName.substringBeforeLast(".")
                val outputName = "Converted_${System.currentTimeMillis()}_$cleanBaseName.xlsx"
                val outputFile = File(outputDirectory, outputName)

                val success = withContext(Dispatchers.IO) {
                    ExcelWriter.writeTableToExcel(outputFile, tableData)
                }

                if (!success) {
                    throw Exception("Failed to compile Excel file spreadsheet format")
                }

                // Compile database record JSON representation
                val jsonArray = JSONArray()
                for (row in tableData) {
                    val rowArray = JSONArray()
                    for (cell in row) {
                        rowArray.put(cell)
                    }
                    jsonArray.put(rowArray)
                }

                val historyItem = ConversionHistoryItem(
                    originalFileName = originalName,
                    originalFileSize = originalSize,
                    fileType = ext.uppercase(),
                    rowCount = tableData.size,
                    columnCount = tableData[0].size,
                    outputFilePath = outputFile.absolutePath,
                    jsonData = jsonArray.toString()
                )

                val newId = repository.insert(historyItem)
                val savedItem = historyItem.copy(id = newId.toInt())

                // Automatically load for preview
                _activePreviewItem.value = savedItem
                _activeTableData.value = tableData

            } catch (e: Exception) {
                e.printStackTrace()
                conversionError.value = e.localizedMessage ?: "Unknown conversion error occurred"
            } finally {
                isConverting.value = false
            }
        }
    }
}

class ConversionViewModelFactory(private val repository: ConversionRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ConversionViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ConversionViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
