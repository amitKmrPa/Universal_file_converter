package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversionHistoryDao {
    @Query("SELECT * FROM conversion_history ORDER BY timestamp DESC")
    fun getAllItems(): Flow<List<ConversionHistoryItem>>

    @Query("SELECT * FROM conversion_history WHERE id = :id")
    suspend fun getItemById(id: Int): ConversionHistoryItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: ConversionHistoryItem): Long

    @Update
    suspend fun updateItem(item: ConversionHistoryItem)

    @Query("DELETE FROM conversion_history WHERE id = :id")
    suspend fun deleteItemById(id: Int)

    @Query("DELETE FROM conversion_history")
    suspend fun clearAll()
}
