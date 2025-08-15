package com.example.aisecretary.data.local.database.dao

import androidx.room.*
import com.example.aisecretary.data.model.MemoryFact
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object (DAO) for memory-related database operations.
 * Provides methods to interact with the memory_facts table in the database.
 * Uses Flow to enable reactive data updates and Kotlin Coroutines for asynchronous operations.
 */
@Dao
interface MemoryDao {
    /**
     * Retrieves all memory facts from the database.
     * @return A Flow emitting a list of all memory facts, ordered by timestamp.
     */
    @Query("SELECT * FROM memory_facts ORDER BY timestamp DESC")
    fun getAllMemoryFacts(): Flow<List<MemoryFact>>

    /**
     * Retrieves memory facts by key pattern.
     * @param keyPattern The pattern to match against the key field
     * @return A Flow emitting a list of memory facts with matching keys
     */
    @Query("SELECT * FROM memory_facts WHERE key LIKE :keyPattern ORDER BY timestamp DESC")
    fun getMemoryFactsByKeyPattern(keyPattern: String): Flow<List<MemoryFact>>

    /**
     * Inserts a new memory fact into the database.
     * Uses REPLACE strategy for conflict resolution to ensure upsert behavior.
     * 
     * @param memoryFact The memory fact to insert
     * @return The row ID of the inserted memory fact
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemoryFact(memoryFact: MemoryFact): Long

    /**
     * Updates an existing memory fact in the database.
     * @param memoryFact The memory fact to update
     */
    @Update
    suspend fun updateMemoryFact(memoryFact: MemoryFact)

    /**
     * Deletes a memory fact from the database.
     * @param memoryFact The memory fact to delete
     */
    @Delete
    suspend fun deleteMemoryFact(memoryFact: MemoryFact)

    /**
     * Deletes a memory fact by its ID.
     * @param id The ID of the memory fact to delete
     */
    @Query("DELETE FROM memory_facts WHERE id = :id")
    suspend fun deleteMemoryFactById(id: Long)
}
