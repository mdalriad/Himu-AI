package com.himu.ai.data

import com.himu.ai.ai.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ChatRepository(
    private val dao: HimuDao,
    private val gemini: GeminiClient,
    private val keys: SecureKeyStore,
    private val settings: SettingsStore,
    private val memory: MemoryManager
) {
    fun conversations(): Flow<List<ConversationEntity>> = dao.conversations()
    fun messages(id: Long): Flow<List<MessageEntity>> = dao.messages(id)
    suspend fun exists(id: Long) = dao.conversationExists(id) > 0

    suspend fun newConversation(mode: String, firstText: String): Long =
        dao.insertConversation(
            ConversationEntity(
                title = firstText.replace("\n", " ").take(40).ifBlank { "নতুন চ্যাট" },
                mode = mode, updatedAt = System.currentTimeMillis()
            )
        )

    suspend fun addMessage(cid: Long, role: String, text: String, image: String? = null): Long {
        val now = System.currentTimeMillis()
        val id = dao.insertMessage(MessageEntity(conversationId = cid, role = role, text = text, imageBase64 = image, createdAt = now))
        dao.touch(cid, now)
        return id
    }

    suspend fun lastMessage(cid: Long) = dao.lastMessage(cid)
    suspend fun deleteMessage(id: Long) = dao.deleteMessage(id)
    suspend fun deleteConversation(id: Long) = dao.deleteConversation(id)
    suspend fun deleteAllConversations() = dao.deleteAllConversations()

    /** Streams Yesmin's reply for the conversation's current history. */
    fun generate(cid: Long, mode: String): Flow<String> = flow {
        val key = keys.load() ?: throw GeminiException(
            "🔑 Gemini API key সেট করা নেই। Settings → AI Brain থেকে key যোগ করো।"
        )
        val s = settings.snapshot()
        val msgs = dao.messagesOnce(cid).takeLast(30)
        val sys = YesminPrompt.build(Persona.from(s.persona), s.language, memory.activeMemories(), mode)
        val imageIdx = msgs.indices.filter { msgs[it].imageBase64 != null }.takeLast(3).toSet()

        val contents = msgs.mapIndexed { i, m ->
            val parts = mutableListOf<Part>()
            if (i in imageIdx) parts += Part(inlineData = InlineData("image/jpeg", m.imageBase64!!))
            if (m.text.isNotBlank()) parts += Part(text = m.text)
            if (parts.isEmpty()) parts += Part(text = "(ছবি)")
            Content(role = if (m.role == "user") "user" else "model", parts = parts)
        }.dropWhile { it.role != "user" }

        if (contents.isEmpty()) throw GeminiException("কোনো বার্তা পাওয়া যায়নি।")

        val req = GenRequest(
            contents = contents,
            systemInstruction = Content(parts = listOf(Part(text = sys))),
            generationConfig = GenConfig(s.temperature, s.maxTokens)
        )
        emitAll(gemini.stream(key, s.model, req))
    }

    suspend fun exportText(cid: Long): String {
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        return dao.messagesOnce(cid).joinToString("\n\n") {
            val who = if (it.role == "user") "আমি" else "Yesmin"
            "[$who • ${df.format(Date(it.createdAt))}]\n${it.text.ifBlank { "(ছবি)" }}"
        }
    }
}
