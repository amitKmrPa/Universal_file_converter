package com.example.data.repository

import com.example.data.database.ConversionHistoryDao
import com.example.data.database.ConversionHistoryItem
import kotlinx.coroutines.flow.Flow

class ConversionRepository(private val dao: ConversionHistoryDao) {
    val allHistory: Flow<List<ConversionHistoryItem>> = dao.getAllItems()

    suspend fun getItemById(id: Int): ConversionHistoryItem? {
        return dao.getItemById(id)
    }

    suspend fun insert(item: ConversionHistoryItem): Long {
        return dao.insertItem(item)
    }

    suspend fun update(item: ConversionHistoryItem) {
        dao.updateItem(item)
    }

    suspend fun delete(id: Int) {
        dao.deleteItemById(id)
    }

    suspend fun clearAll() {
        dao.clearAll()
    }
}
