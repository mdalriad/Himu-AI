package com.himu.ai.coding

import com.himu.ai.data.HimuDao
import com.himu.ai.data.SavedCodeEntity
import kotlinx.coroutines.flow.Flow

class CodeRepository(private val dao: HimuDao) {
    fun saved(): Flow<List<SavedCodeEntity>> = dao.savedCode()
    suspend fun save(title: String, lang: String, code: String) {
        dao.insertCode(SavedCodeEntity(title = title.ifBlank { "untitled" }, language = lang, code = code, createdAt = System.currentTimeMillis()))
    }
    suspend fun delete(id: Long) = dao.deleteCode(id)

    companion object {
        val languages = listOf("kotlin", "java", "python", "javascript", "html", "css", "json", "bash", "cpp", "other")
        fun extension(lang: String) = when (lang) {
            "kotlin" -> "kt"; "java" -> "java"; "python" -> "py"; "javascript" -> "js"
            "html" -> "html"; "css" -> "css"; "json" -> "json"; "bash" -> "sh"; "cpp" -> "cpp"
            else -> "txt"
        }
    }
}
