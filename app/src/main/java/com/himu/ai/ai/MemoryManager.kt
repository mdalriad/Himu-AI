package com.himu.ai.ai

import com.himu.ai.data.HimuDao
import com.himu.ai.data.MemoryEntity
import com.himu.ai.data.SettingsStore
import kotlinx.coroutines.flow.Flow

/** Local-only memory. Nothing leaves the device except the memories injected into the prompt when enabled. */
class MemoryManager(private val dao: HimuDao, private val settings: SettingsStore) {
    fun all(): Flow<List<MemoryEntity>> = dao.memories()
    suspend fun isEnabled() = settings.snapshot().memoryEnabled
    suspend fun activeMemories(): List<String> =
        if (isEnabled()) dao.memoriesOnce().map { it.text } else emptyList()

    suspend fun add(text: String) {
        if (text.isNotBlank()) dao.insertMemory(MemoryEntity(text = text.trim(), createdAt = System.currentTimeMillis()))
    }
    suspend fun update(id: Long, text: String) { if (text.isNotBlank()) dao.updateMemory(id, text.trim()) }
    suspend fun delete(id: Long) = dao.deleteMemory(id)
    suspend fun clear() = dao.deleteAllMemories()
}
