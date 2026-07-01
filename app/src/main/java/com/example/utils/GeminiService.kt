package com.example.utils

import android.graphics.Bitmap
import android.util.Base64
import com.example.BuildConfig
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

object GeminiService {

    private const val MODEL_NAME = "gemini-3.5-flash"
    private const val API_URL = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:generateContent"

    private val client = OkHttpClient.Builder()
        .connectTimeout(90, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()

    // Helper to convert Bitmap to Base64 JPEG
    private fun Bitmap.toBase64(): String {
        val outputStream = ByteArrayOutputStream()
        compress(Bitmap.CompressFormat.JPEG, 75, outputStream)
        return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
    }

    /**
     * Sends raw text to Gemini and asks it to parse it into a clean list of rows.
     */
    suspend fun parseTextWithAI(rawText: String): List<List<String>> {
        val prompt = """
            You are a highly advanced data extraction engine.
            Your task is to extract all structured, tabular data from the provided raw text and format it into a valid JSON array of arrays representing a spreadsheet grid.
            
            Rules:
            1. The output MUST be a valid JSON array of arrays: [["Header1", "Header2"], ["Value1", "Value2"]].
            2. Do not include any markdown format like ```json ... ```, and do not include any other conversational text or explanations. Only return raw, clean JSON.
            3. The first inner array MUST represent the column headers. Infer logical headers if they are missing.
            4. Make sure every row (inner array) has the exact same number of elements as the headers array. Fill in missing values with empty strings "".
            
            Raw text to parse:
            $rawText
        """.trimIndent()

        return executeGeminiRequest(prompt, emptyList())
    }

    /**
     * Sends images (or rendered PDF pages) to Gemini for visual table extraction.
     */
    suspend fun parseImagesWithAI(bitmaps: List<Bitmap>, originalType: String): List<List<String>> {
        val prompt = """
            You are a highly advanced visual data extraction engine.
            Your task is to analyze the provided page images from a $originalType and extract all structured table data into a valid JSON array of arrays representing a spreadsheet grid.
            
            Rules:
            1. The output MUST be a valid JSON array of arrays: [["Header1", "Header2"], ["Value1", "Value2"]].
            2. Do not include any markdown formatting like ```json ... ```, and do not include any other conversational text or explanations. Only return raw, clean JSON.
            3. The first inner array MUST represent the column headers. Infer logical headers if they are missing.
            4. Extract all text accurately, preserving row-by-row structure of the spreadsheet or document table.
            5. If there are multiple separate tables, merge them logically or extract the primary data table visible.
            6. Make sure every row (inner array) has the exact same number of elements as the headers array. Fill in missing values with empty strings "".
        """.trimIndent()

        return executeGeminiRequest(prompt, bitmaps)
    }

    private fun executeGeminiRequest(prompt: String, bitmaps: List<Bitmap>): List<List<String>> {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            throw IllegalStateException("Gemini API key is not configured. Please enter your Gemini API key in the Secrets panel.")
        }

        try {
            // Build request json structure using org.json
            val requestJson = JSONObject()
            val contentsArray = JSONArray()
            val contentObj = JSONObject()
            val partsArray = JSONArray()

            // 1. Prompt part
            val promptPart = JSONObject().put("text", prompt)
            partsArray.put(promptPart)

            // 2. Multimodal bitmap parts
            for (bitmap in bitmaps) {
                val inlineDataObj = JSONObject()
                    .put("mimeType", "image/jpeg")
                    .put("data", bitmap.toBase64())
                
                val imagePart = JSONObject().put("inlineData", inlineDataObj)
                partsArray.put(imagePart)
            }

            contentObj.put("parts", partsArray)
            contentsArray.put(contentObj)
            requestJson.put("contents", contentsArray)

            // Generation config to enforce JSON format
            val generationConfig = JSONObject()
                .put("responseMimeType", "application/json")
            requestJson.put("generationConfig", generationConfig)

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val requestBody = requestJson.toString().toRequestBody(mediaType)

            val requestUrl = "$API_URL?key=$apiKey"
            val request = Request.Builder()
                .url(requestUrl)
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw Exception("API call failed with code ${response.code}: ${response.message}")
                }

                val responseBodyStr = response.body?.string() ?: throw Exception("Empty response body")
                val responseJson = JSONObject(responseBodyStr)
                
                val candidates = responseJson.optJSONArray("candidates")
                if (candidates == null || candidates.length() == 0) {
                    throw Exception("No text candidates returned by Gemini")
                }
                
                val content = candidates.getJSONObject(0).optJSONObject("content")
                val parts = content?.optJSONArray("parts")
                if (parts == null || parts.length() == 0) {
                    throw Exception("No parts content found in candidates")
                }

                val textResponse = parts.getJSONObject(0).getString("text")
                return parseJsonGrid(textResponse)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            throw e
        }
    }

    /**
     * Parses the JSON array of arrays string returned by Gemini into a Kotlin list of lists.
     */
    fun parseJsonGrid(jsonStr: String): List<List<String>> {
        val result = mutableListOf<List<String>>()
        try {
            // Trim whitespace/newlines or extra text if any
            var cleanedJson = jsonStr.trim()
            if (cleanedJson.startsWith("```json")) {
                cleanedJson = cleanedJson.removePrefix("```json")
            }
            if (cleanedJson.endsWith("```")) {
                cleanedJson = cleanedJson.removeSuffix("```")
            }
            cleanedJson = cleanedJson.trim()

            val rootArray = JSONArray(cleanedJson)
            for (i in 0 until rootArray.length()) {
                val rowArray = rootArray.getJSONArray(i)
                val rowList = mutableListOf<String>()
                for (j in 0 until rowArray.length()) {
                    rowList.add(rowArray.optString(j, ""))
                }
                result.add(rowList)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback: If it's a general JSON object, try to convert it or return simple grid
            try {
                val rootObject = JSONObject(jsonStr)
                // Just put it in a 2x column key-value list
                val header = listOf("Field", "Value")
                result.add(header)
                val keys = rootObject.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = rootObject.optString(key, "")
                    result.add(listOf(key, value))
                }
            } catch (innerEx: Exception) {
                innerEx.printStackTrace()
                throw Exception("Failed to parse Gemini output as a spreadsheet grid: ${e.message}")
            }
        }
        return result
    }
}
