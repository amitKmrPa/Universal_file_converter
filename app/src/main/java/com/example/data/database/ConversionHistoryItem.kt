package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversion_history")
data class ConversionHistoryItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val originalFileName: String,
    val originalFileSize: Long,
    val fileType: String,
    val timestamp: Long = System.currentTimeMillis(),
    val rowCount: Int,
    val columnCount: Int,
    val outputFilePath: String,
    val jsonData: String // JSON array of arrays string representing the parsed table
)
