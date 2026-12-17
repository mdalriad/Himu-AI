package com.himu.ai.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val mode: String, // chat | voice | code
    val updatedAt: Long
)

@Entity(
    tableName = "messages",
    foreignKeys = [ForeignKey(
        entity = ConversationEntity::class,
        parentColumns = ["id"], childColumns = ["conversationId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("conversationId")]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val role: String, // user | model
    val text: String,
    val imageBase64: String? = null,
    val createdAt: Long
)

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val createdAt: Long
)

@Entity(tableName = "saved_code")
data class SavedCodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val language: String,
    val code: String,
    val createdAt: Long
)

@Dao
interface HimuDao {
    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    fun conversations(): Flow<List<ConversationEntity>>

    @Query("SELECT COUNT(*) FROM conversations WHERE id = :id")
    suspend fun conversationExists(id: Long): Int

    @Insert suspend fun insertConversation(c: ConversationEntity): Long

    @Query("UPDATE conversations SET updatedAt = :t WHERE id = :id")
    suspend fun touch(id: Long, t: Long)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversation(id: Long)

    @Query("DELETE FROM conversations")
    suspend fun deleteAllConversations()

    @Query("SELECT * FROM messages WHERE conversationId = :id ORDER BY id")
    fun messages(id: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :id ORDER BY id")
    suspend fun messagesOnce(id: Long): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE conversationId = :id ORDER BY id DESC LIMIT 1")
    suspend fun lastMessage(id: Long): MessageEntity?

    @Insert suspend fun insertMessage(m: MessageEntity): Long

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteMessage(id: Long)

    @Query("SELECT * FROM memories ORDER BY id DESC")
    fun memories(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY id")
    suspend fun memoriesOnce(): List<MemoryEntity>

    @Insert suspend fun insertMemory(m: MemoryEntity): Long

    @Query("UPDATE memories SET text = :text WHERE id = :id")
    suspend fun updateMemory(id: Long, text: String)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteMemory(id: Long)

    @Query("DELETE FROM memories")
    suspend fun deleteAllMemories()

    @Query("SELECT * FROM saved_code ORDER BY id DESC")
    fun savedCode(): Flow<List<SavedCodeEntity>>

    @Insert suspend fun insertCode(c: SavedCodeEntity): Long

    @Query("DELETE FROM saved_code WHERE id = :id")
    suspend fun deleteCode(id: Long)
}

@Database(
    entities = [ConversationEntity::class, MessageEntity::class, MemoryEntity::class, SavedCodeEntity::class],
    version = 1,
    exportSchema = false
)
abstract class HimuDatabase : RoomDatabase() {
    abstract fun dao(): HimuDao
}
