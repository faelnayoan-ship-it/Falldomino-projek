package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AiModelOption(val modelId: String, val displayName: String, val badge: String) {
    FLASH("gemini-3.8-flash", "Gemini 3.8 Flash", "Default"),
    LITE("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", "Fast"),
    ARGON("gemini-4-argon", "Gemini 4 Argon", "Reasoning");

    companion object {
        fun fromModelId(raw: String?): AiModelOption =
            entries.firstOrNull { it.modelId == raw } ?: FLASH
    }
}

enum class ImageModelOption(val modelId: String, val displayName: String) {
    NANO_BANANA("gemini-nano-banana-2.1", "Nano Banana 2.1"),
    FLASH_LITE_IMAGE("gemini-3.1-flash-lite-image", "Flash-Lite Image"),
    PRO_IMAGE("gemini-3-pro-image", "Nano Banana Pro");

    companion object {
        fun fromModelId(raw: String?): ImageModelOption =
            entries.firstOrNull { it.modelId == raw } ?: NANO_BANANA
    }
}

enum class ChatPresetRole(val id: String, val label: String) {
    GENERAL("general", "General"),
    ARCHITECT("architect", "Architect"),
    AUDITOR("auditor", "Security Auditor"),
    DEBUGGER("debugger", "Debugger");

    companion object {
        fun fromId(raw: String?): ChatPresetRole =
            entries.firstOrNull { it.id == raw } ?: GENERAL
    }
}

enum class RepoCategory(val value: String) {
    SYSTEMS("Systems"),
    UI("UI"),
    DATASTORE("DataStore"),
    COMBAT("Combat"),
    ECONOMY("Economy");

    companion object {
        fun fromValue(raw: String?): RepoCategory =
            entries.firstOrNull { it.value == raw } ?: SYSTEMS
    }
}

enum class TtsVoiceOption(
    val voiceName: String,
    val displayName: String,
    val descriptionId: String
) {
    KORE("Kore", "Kore", "Jelas & Profesional"),
    PUCK("Puck", "Puck", "Energik & Santai"),
    CHARON("Charon", "Charon", "Dalam & Tenang"),
    AOEDE("Aoede", "Aoede", "Hangat & Ramah"),
    FENRIR("Fenrir", "Fenrir", "Tegas & Dinamis"),
    ZEPHYR("Zephyr", "Zephyr", "Ringan & Jernih");

    companion object {
        fun fromVoiceName(raw: String?): TtsVoiceOption =
            entries.firstOrNull { it.voiceName.equals(raw, ignoreCase = true) } ?: KORE
    }
}

data class GeneratedScriptArtifact(
    val id: String,
    val fileName: String,
    val extension: String,
    val language: String,
    val content: String,
    val lineCount: Int,
    val sizeBytes: Int
)

data class GuiPreviewSpec(
    val title: String,
    val htmlOrSvg: String,
    val conceptPrompt: String
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String? = null,
    val username: String = "developer",
    val photoUrl: String? = null,
    val role: String = "user",
    val plan: String = "free",
    val preferredModel: String = AiModelOption.FLASH.modelId,
    val theme: String = "dark",
    val ttsEnabled: Boolean = true,
    val ttsVoice: String = "Kore",
    val ttsSpeed: Double = 1.0,
    val webSearchEnabled: Boolean = false,
    val dailyUsedCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val dailyLimit: Int
        get() = when (plan) {
            "ultra" -> 1000
            "pro" -> 250
            else -> 30
        }

    val adminAccess: Boolean
        get() = role == "admin" || role == "owner" || email.equals("neonj3193@gmail.com", ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class StudioSnapshot(
    @DocumentId val id: String = "",
    val uid: String = "",
    val type: String = "chat_note",
    val title: String = "",
    val summary: String = "",
    val model: String? = null,
    val tags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val uid: String = "",
    val title: String = "New Luau Session",
    val topicSummary: String? = null,
    val presetRole: String = "general",
    val projectId: String? = null,
    val model: String = AiModelOption.FLASH.modelId,
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val uid: String = "",
    val chatId: String = "",
    val role: String = "user",
    val content: String = "",
    val model: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LuauProject(
    @DocumentId val id: String = "",
    val uid: String = "",
    val name: String = "",
    val description: String? = null,
    val fileCount: Long = 0L,
    val symbolCount: Long = 0L,
    val architectureSummary: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectFile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val projectId: String = "",
    val path: String = "",
    val content: String = "",
    val symbolsCount: Long = 0L,
    val symbols: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CodeRepository(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerUsername: String = "",
    val name: String = "",
    val slug: String = "",
    val description: String? = null,
    val category: String = "Systems",
    val visibility: String = "private",
    val shareToken: String? = null,
    val starsCount: Long = 0L,
    val forksCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RepoFile(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val visibility: String = "private",
    val repoId: String = "",
    val path: String = "",
    val content: String = "",
    val version: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RepoFileVersion(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val visibility: String = "private",
    val repoId: String = "",
    val fileId: String = "",
    val path: String = "",
    val content: String = "",
    val version: Long = 1L,
    val commitMessage: String = "Initial commit",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BillingRequest(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val targetPlan: String = "pro",
    val paymentMethod: String = "DANA",
    val amountIdr: Long = 49000L,
    val referenceNote: String? = null,
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "global",
    val announcementBanner: String? = null,
    val maintenanceMode: Boolean = false,
    val danaNumber: String = "0812-0000-0000",
    val gopayNumber: String = "0812-0000-0000",
    val proPriceIdr: Long = 49000L,
    val ultraPriceIdr: Long = 149000L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
