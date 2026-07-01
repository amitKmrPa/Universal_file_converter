package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

object FileParser {

    /**
     * Parse a CSV line, respecting double-quoted values containing commas.
     */
    fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        var inQuotes = false
        val current = StringBuilder()
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '\"') {
                inQuotes = !inQuotes
            } else if (c == ',' && !inQuotes) {
                result.add(current.toString().trim().removeSurrounding("\""))
                current.setLength(0)
            } else {
                current.append(c)
            }
            i++
        }
        result.add(current.toString().trim().removeSurrounding("\""))
        return result
    }

    /**
     * Parses simple CSV text.
     */
    fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        text.lineSequence().forEach { line ->
            if (line.isNotBlank()) {
                rows.add(parseCsvLine(line))
            }
        }
        return rows
    }

    /**
     * Parse a TSV line.
     */
    fun parseTsvLine(line: String): List<String> {
        return line.split("\t").map { it.trim().removeSurrounding("\"") }
    }

    /**
     * Parses simple TSV text.
     */
    fun parseTsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        text.lineSequence().forEach { line ->
            if (line.isNotBlank()) {
                rows.add(parseTsvLine(line))
            }
        }
        return rows
    }

    /**
     * Parses structured JSON text.
     * Supports JSON Array of Objects, JSON Array of Arrays, and standard key-value Objects.
     */
    fun parseJsonText(jsonStr: String): List<List<String>> {
        val result = mutableListOf<List<String>>()
        val trimmed = jsonStr.trim()
        if (trimmed.startsWith("[")) {
            val array = JSONArray(trimmed)
            if (array.length() == 0) return emptyList()

            // 1. Array of objects
            val keys = LinkedHashSet<String>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i)
                if (obj != null) {
                    val iter = obj.keys()
                    while (iter.hasNext()) {
                        keys.add(iter.next())
                    }
                }
            }

            val headerList = keys.toList()
            if (headerList.isEmpty()) {
                // Check if it's an array of arrays
                val firstRow = array.optJSONArray(0)
                if (firstRow != null) {
                    for (i in 0 until array.length()) {
                        val rowArr = array.getJSONArray(i)
                        val row = mutableListOf<String>()
                        for (j in 0 until rowArr.length()) {
                            row.add(rowArr.optString(j, ""))
                        }
                        result.add(row)
                    }
                    return result
                } else {
                    // Array of primitives
                    result.add(listOf("Value"))
                    for (i in 0 until array.length()) {
                        result.add(listOf(array.optString(i, "")))
                    }
                    return result
                }
            }

            // Headers row
            result.add(headerList)

            // Value rows
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i)
                val row = mutableListOf<String>()
                if (obj != null) {
                    for (key in headerList) {
                        row.add(obj.optString(key, ""))
                    }
                } else {
                    row.add(array.optString(i, ""))
                    while (row.size < headerList.size) {
                        row.add("")
                    }
                }
                result.add(row)
            }
        } else if (trimmed.startsWith("{")) {
            val obj = JSONObject(trimmed)
            result.add(listOf("Field", "Value"))
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = obj.optString(key, "")
                result.add(listOf(key, value))
            }
        } else {
            throw Exception("Invalid JSON formatting. Must start with '[' or '{'")
        }
        return result
    }

    /**
     * Reads text file content from URI.
     */
    fun readTextFromUri(context: Context, uri: Uri): String {
        val stringBuilder = StringBuilder()
        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            BufferedReader(InputStreamReader(inputStream)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    stringBuilder.append(line).append("\n")
                }
            }
        }
        return stringBuilder.toString()
    }

    /**
     * Renders a PDF's pages to Bitmaps using native PdfRenderer.
     * Renders up to 3 pages to avoid memory pressure and large AI payloads.
     */
    fun renderPdfToBitmaps(context: Context, uri: Uri): List<Bitmap> {
        val bitmaps = mutableListOf<Bitmap>()
        var fileDescriptor: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            fileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
            if (fileDescriptor != null) {
                renderer = PdfRenderer(fileDescriptor)
                val pageCount = renderer.pageCount.coerceAtMost(3)
                for (i in 0 until pageCount) {
                    val page = renderer.openPage(i)
                    
                    // Render page at highly legible resolution
                    val targetWidth = 1000
                    val targetHeight = (targetWidth * page.height) / page.width
                    
                    val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                    
                    // Pre-fill with White to avoid black transparency backgrounds
                    val canvas = android.graphics.Canvas(bitmap)
                    canvas.drawColor(android.graphics.Color.WHITE)
                    
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmaps.add(bitmap)
                    page.close()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            throw Exception("Failed to parse/render PDF: ${e.localizedMessage}")
        } finally {
            try {
                renderer?.close()
                fileDescriptor?.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return bitmaps
    }

    /**
     * Decodes an image URI into a Bitmap.
     */
    fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap {
        context.contentResolver.openInputStream(uri).use { inputStream ->
            return BitmapFactory.decodeStream(inputStream)
                ?: throw Exception("Could not decode image bitmap from selected file")
        }
    }
}
