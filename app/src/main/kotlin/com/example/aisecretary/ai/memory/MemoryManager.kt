package com.example.aisecretary.ai.memory

import com.example.aisecretary.data.local.database.dao.MemoryDao
import com.example.aisecretary.data.local.database.dao.MessageDao
import com.example.aisecretary.data.model.MemoryFact
import com.example.aisecretary.data.model.Message
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.util.regex.Pattern
import javax.inject.Inject

/**
 * Manages the storage and retrieval of memory facts for the AI assistant.
 * This component handles persisting user preferences, conversation history,
 * and learned information to provide context-aware responses.
 *
 * @property memoryDao Data access object for memory-related database operations
 * @property messageDao Optional data access object for message history
 */
class MemoryManager @Inject constructor(
    private val memoryDao: MemoryDao,
    private val messageDao: MessageDao? = null // Optional message history support
) {
    // Enhanced retriever for context-aware memory retrieval
    private val memoryRetriever = MemoryRetriever()
    
    // Patterns to detect memory statements in natural language
    private val rememberPatterns = listOf(
        Pattern.compile("(?i)remember that (?:my|the) (.+?) (?:is|are) (.+)"),
        Pattern.compile("(?i)save (.+?) as (.+)"),
        Pattern.compile("(?i)store (.+?) as (.+)"),
        Pattern.compile("(?i)note that (?:my|the) (.+?) (?:is|are) (.+)"),
        Pattern.compile("(?i)my (.+?) (?:is|are) (.+)")
    )
    
    // Pattern to detect JSON objects in text
    private val jsonPattern = Pattern.compile("\\{(?:[^{}]|\\{[^{}]*\\})*\\}")

    // Detect and extract memory from user message
    suspend fun detectAndExtractMemory(message: String): MemoryDetectionResult {
        for (pattern in rememberPatterns) {
            val matcher = pattern.matcher(message)
            if (matcher.find()) {
                val key = matcher.group(1)?.trim() ?: continue
                val value = matcher.group(2)?.trim() ?: continue
                
                val memoryFact = MemoryFact(
                    key = key,
                    value = value
                )
                
                // Save to database
                memoryDao.insertMemoryFact(memoryFact)
                
                return MemoryDetectionResult(
                    wasMemoryDetected = true,
                    memoryKey = key,
                    memoryValue = value
                )
            }
        }
        
        return MemoryDetectionResult(wasMemoryDetected = false)
    }
    
    /**
     * Store a new memory fact in the database.
     * @param fact The memory fact to store
     * @return The ID of the newly stored fact
     */
    suspend fun storeFact(fact: MemoryFact): Long {
        return memoryDao.insertMemoryFact(fact)
    }

    /**
     * Update an existing memory fact.
     * @param fact The memory fact to update
     */
    suspend fun updateFact(fact: MemoryFact) {
        memoryDao.updateMemoryFact(fact)
    }
    
    // Detect and extract memory from LLM response
    suspend fun detectAndExtractMemoryFromResponse(response: String): MemoryDetectionResult {
        // First try to extract JSON content
        val jsonMemory = extractJsonMemory(response)
        if (jsonMemory != null) {
            val (key, value) = jsonMemory
            
            val memoryFact = MemoryFact(
                key = key,
                value = value
            )
            
            // Save to database
            memoryDao.insertMemoryFact(memoryFact)
            
            return MemoryDetectionResult(
                wasMemoryDetected = true,
                memoryKey = key,
                memoryValue = value,
                isFromJson = true
            )
        }
        
        // Fallback to regex patterns if no JSON is found
        for (pattern in rememberPatterns) {
            val matcher = pattern.matcher(response)
            if (matcher.find()) {
                val key = matcher.group(1)?.trim() ?: continue
                val value = matcher.group(2)?.trim() ?: continue
                
                val memoryFact = MemoryFact(
                    key = key,
                    value = value
                )
                
                // Save to database
                memoryDao.insertMemoryFact(memoryFact)
                
                return MemoryDetectionResult(
                    wasMemoryDetected = true,
                    memoryKey = key,
                    memoryValue = value
                )
            }
        }
        
        return MemoryDetectionResult(wasMemoryDetected = false)
    }
    
    // Extract memory from JSON in the response
    private fun extractJsonMemory(response: String): Pair<String, String>? {
        try {
            // Find potential JSON objects
            val matcher = jsonPattern.matcher(response)
            while (matcher.find()) {
                val jsonString = matcher.group(0) ?: continue
                try {
                    val jsonObject = JSONObject(jsonString)
                    
                    // Check if this JSON is a memory entry
                    if (jsonObject.has("memory") || 
                        jsonObject.has("remember") || 
                        jsonObject.has("store")) {
                        
                        // Extract memory data
                        val memoryObj = when {
                            jsonObject.has("memory") -> jsonObject.optJSONObject("memory")
                            jsonObject.has("remember") -> jsonObject.optJSONObject("remember")
                            jsonObject.has("store") -> jsonObject.optJSONObject("store")
                            else -> null
                        }
                        
                        if (memoryObj != null && memoryObj.has("key") && memoryObj.has("value")) {
                            val key = memoryObj.optString("key", "")
                            val value = memoryObj.optString("value", "")
                            if (key.isNotEmpty() && value.isNotEmpty()) {
                                return Pair(key, value)
                            }
                        } else if (jsonObject.has("key") && jsonObject.has("value")) {
                            // Direct key-value format
                            val key = jsonObject.optString("key", "")
                            val value = jsonObject.optString("value", "")
                            if (key.isNotEmpty() && value.isNotEmpty()) {
                                return Pair(key, value)
                            }
                        }
                    }
                } catch (e: Exception) {
                    // Invalid JSON, continue searching
                    continue
                }
            }
        } catch (e: Exception) {
            // Error in JSON parsing, return null
            return null
        }
        return null
    }

    /**
     * Get all memory facts stored in the database.
     * @return List of all memory facts
     */
    suspend fun getAllMemory(): List<MemoryFact> {
        return memoryDao.getAllMemoryFacts().first()
    }

    /**
     * Get memory facts relevant to a given query.
     * Uses semantic search and conversation context for enhanced retrieval.
     * 
     * @param query The search query
     * @return List of relevant memory facts
     */
    suspend fun getRelevantMemory(query: String): List<MemoryFact> {
        val allMemory = getAllMemory()
        
        // Get recent messages for context if messageDao is available
        val recentMessages = messageDao?.let {
            it.getAllMessages().first().takeLast(10)
        } ?: emptyList()
        
        return memoryRetriever.retrieveRelevantMemory(
            query = query,
            allMemoryFacts = allMemory,
            recentMessages = recentMessages
        )
    }

    /**
     * Search memory facts by key pattern.
     * @param query The search pattern to match against memory fact keys
     * @return List of matching memory facts
     */
    suspend fun searchMemory(query: String): List<MemoryFact> {
        return memoryDao.getMemoryFactsByKeyPattern("%$query%").first()
    }

    /**
     * Delete a specific memory fact by ID.
     * @param id The ID of the memory fact to delete
     */
    suspend fun deleteMemory(id: Long) {
        memoryDao.deleteMemoryFactById(id)
    }
}

data class MemoryDetectionResult(
    val wasMemoryDetected: Boolean,
    val memoryKey: String = "",
    val memoryValue: String = "",
    val isFromJson: Boolean = false
)