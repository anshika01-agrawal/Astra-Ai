package com.example.aisecretary

import com.example.aisecretary.ai.memory.MemoryManager
import com.example.aisecretary.data.local.database.dao.MemoryDao
import com.example.aisecretary.data.model.MemoryFact
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.*

/**
 * Unit tests for the MemoryManager class.
 * Tests the core functionality of storing, retrieving, and updating memory facts.
 */
class MemoryManagerTest {
    // The main system under test
    private lateinit var memoryManager: MemoryManager
    // Mock dependency for database operations
    private lateinit var mockMemoryDao: MemoryDao

    /**
     * Set up the test environment before each test.
     * Creates a mock MemoryDao and initializes the MemoryManager with it.
     */
    @Before
    fun setup() {
        mockMemoryDao = mockk()
        memoryManager = MemoryManager(mockMemoryDao)
    }

    /**
     * Tests the storage of a new memory fact.
     * Verifies that the fact is correctly passed to the DAO for storage.
     */
    @Test
    fun `test storing new memory fact`() = runBlocking {
        // Given
        val fact = MemoryFact(
            key = "display_mode",
            value = "User prefers dark mode",
            timestamp = System.currentTimeMillis()
        )
        coEvery { mockMemoryDao.insertMemoryFact(fact) } returns 1L

        // When
        memoryManager.storeFact(fact)

        // Then
        coVerify { mockMemoryDao.insertMemoryFact(fact) }
    }

    /**
     * Tests the retrieval of relevant memories based on context.
     * Verifies that:
     * 1. The correct key patterns are used for querying
     * 2. The returned memories match the expected set
     * 3. The memory retrieval flow works correctly
     */
    @Test
    fun `test retrieving relevant memories`() = runBlocking {
        // Given - Set up test data and mock behavior
        val context = "user settings preferences"
        val relevantFacts = listOf(
            MemoryFact(key = "display_mode", value = "User prefers dark mode"),
            MemoryFact(key = "font_size", value = "User uses system font size")
        )
        coEvery { mockMemoryDao.getMemoryFactsByCategory("preferences") } returns flowOf(relevantFacts)

        // When
        val result = memoryManager.retrieveRelevantMemories(context)

        // Then
        assertEquals(relevantFacts, result)
    }

    /**
     * Tests the update functionality for existing memory facts.
     * Verifies that:
     * 1. The update operation is called with the correct memory fact
     * 2. The DAO's updateMemoryFact method is invoked properly
     */
    @Test
    fun `test updating existing memory fact`() = runBlocking {
        // Given - Create a test memory fact with known values
        val fact = MemoryFact(
            id = 1,
            key = "display_mode",
            value = "User prefers light mode",
            timestamp = System.currentTimeMillis()
        )

        // When
        memoryManager.updateFact(fact)

        // Then
        coVerify { mockMemoryDao.updateMemoryFact(fact) }
    }
}
