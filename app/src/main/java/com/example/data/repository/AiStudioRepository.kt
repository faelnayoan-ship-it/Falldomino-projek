package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.core.LuauAnalyzer
import com.example.data.model.ChatMessage
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.FinishReason
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "AiStudioRepository"
private const val MAX_AUTO_CONTINUATIONS = 4
private const val FULL_HISTORY_MAX_MESSAGES = 40
private const val FULL_HISTORY_MAX_CHARS = 45_000
private const val RECENT_VERBATIM_COUNT = 24

class AiStudioRepository {

    private fun isCodingOrDebugRequest(presetRole: String, prompt: String): Boolean {
        if (presetRole in listOf("architect", "auditor", "debugger")) return true
        val lower = prompt.lowercase()
        val codingKeywords = listOf(
            "script", "luau", "lua", "code", "coding", "koding", "bug", "error", "fix",
            "perbaiki", "gui", "screengui", "ui", "datastore", "remoteevent", "modulescript",
            "localscript", "serverscript", "raycast", "tween", "function", "workspace",
            "replicatedstorage", "game:getservice", "--!strict", "local ", "debug"
        )
        return codingKeywords.any { lower.contains(it) } ||
            lower.contains("()") ||
            lower.contains("::")
    }

    private fun buildTextModel(
        modelName: String,
        roleInstruction: String?,
        topicSummary: String? = null,
        earlyHistoryDigest: String? = null,
        enableThinking: Boolean,
        thinkingBudgetTokens: Int = 8192,
        enableGoogleSearch: Boolean = false
    ) = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            maxOutputTokens = 65536
            if (enableThinking) {
                thinkingConfig = thinkingConfig {
                    thinkingBudget = thinkingBudgetTokens
                    includeThoughts = false
                }
            }
        },
        tools = if (enableGoogleSearch) listOf(Tool.googleSearch()) else null,
        systemInstruction = content {
            text(
                buildString {
                    appendLine(LuauAnalyzer.NEXCODE_SYSTEM_PROMPT.trim())
                    if (!roleInstruction.isNullOrBlank()) {
                        appendLine()
                        appendLine(roleInstruction)
                    }
                    if (!topicSummary.isNullOrBlank()) {
                        appendLine()
                        appendLine("=== RINGKASAN TOPIK OBROLAN SEBELUMNYA (topicSummary) ===")
                        appendLine(topicSummary.trim())
                    }
                    if (!earlyHistoryDigest.isNullOrBlank()) {
                        appendLine()
                        appendLine("=== RIWAYAT PESAN AWAL OBROLAN ===")
                        appendLine(earlyHistoryDigest.trim())
                    }
                }
            )
        }
    )

    private fun buildHistoryAndDigest(history: List<ChatMessage>): Pair<List<ChatMessage>, String?> {
        if (history.isEmpty()) return emptyList<ChatMessage>() to null
        val totalChars = history.sumOf { it.content.length }
        if (history.size <= FULL_HISTORY_MAX_MESSAGES && totalChars <= FULL_HISTORY_MAX_CHARS) {
            return history to null
        }

        val splitIndex = (history.size - RECENT_VERBATIM_COUNT).coerceAtLeast(0)
        val earlyMessages = history.take(splitIndex)
        val recentMessages = history.drop(splitIndex)

        val digest = if (earlyMessages.isNotEmpty()) {
            buildString {
                earlyMessages.forEachIndexed { idx, msg ->
                    val speaker = if (msg.role == "model") "AI" else "User"
                    val compact = msg.content.replace(Regex("""\s+"""), " ").trim().take(260)
                    appendLine("[#${idx + 1} $speaker]: $compact")
                    if (length >= 12_000) return@buildString
                }
            }.trim().take(12_000)
        } else null

        return recentMessages to digest
    }

    fun streamChatReply(
        modelName: String,
        presetRole: String,
        history: List<ChatMessage>,
        topicSummary: String? = null,
        userPrompt: String,
        ragContext: String?,
        attachedImage: Bitmap?
    ): Flow<String> = flow {
        val roleInstruction = LuauAnalyzer.CHAT_ROLE_INSTRUCTIONS[presetRole]
        val isCoding = isCodingOrDebugRequest(presetRole, userPrompt)
        val budget = when {
            isCoding && modelName == "gemini-3.5-flash-lite" -> 4096
            isCoding -> 8192
            modelName == "gemini-3.5-flash-lite" -> 1024
            else -> 2048
        }

        val (verbatimHistory, earlyDigest) = buildHistoryAndDigest(history)
        val sdkHistory = verbatimHistory.map { msg ->
            content(if (msg.role == "model") "model" else "user") {
                text(msg.content)
            }
        }

        val fullPrompt = buildString {
            if (!ragContext.isNullOrBlank()) {
                appendLine(ragContext)
                appendLine()
            }
            append(userPrompt)
        }

        val initialInput = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(fullPrompt)
        }

        val accumulated = StringBuilder()

        suspend fun runStreamWithModel(thinkingEnabled: Boolean, googleSearchEnabled: Boolean) {
            val model = buildTextModel(
                modelName = modelName,
                roleInstruction = roleInstruction,
                topicSummary = topicSummary,
                earlyHistoryDigest = earlyDigest,
                enableThinking = thinkingEnabled,
                thinkingBudgetTokens = budget,
                enableGoogleSearch = googleSearchEnabled
            )
            val chat = model.startChat(history = sdkHistory)

            var continuationIndex = 0
            var nextPromptContent = initialInput

            while (continuationIndex <= MAX_AUTO_CONTINUATIONS) {
                var lastFinishReason: FinishReason? = null
                withTimeout(60_000L) {
                    chat.sendMessageStream(nextPromptContent).collect { chunk ->
                        val chunkFinish = chunk.candidates.firstOrNull()?.finishReason
                        if (chunkFinish != null) {
                            lastFinishReason = chunkFinish
                        }
                        val chunkText = chunk.text.orEmpty()
                        if (chunkText.isNotEmpty()) {
                            accumulated.append(chunkText)
                            emit(accumulated.toString())
                        }
                    }
                }

                if (lastFinishReason == FinishReason.MAX_TOKENS && continuationIndex < MAX_AUTO_CONTINUATIONS) {
                    continuationIndex++
                    Log.i(TAG, "Response hit MAX_TOKENS; auto-continuing (pass $continuationIndex)")
                    nextPromptContent = content("user") {
                        text("Lanjutkan tepat dari karakter terakhir yang terpotong tanpa mengulang bagian sebelumnya dan tanpa menutup blok secara prematur.")
                    }
                } else {
                    break
                }
            }
        }

        try {
            runStreamWithModel(thinkingEnabled = true, googleSearchEnabled = true)
        } catch (e: CancellationException) {
            throw e
        } catch (firstErr: Exception) {
            if (accumulated.isNotEmpty()) throw firstErr
            Log.w(TAG, "Retrying chat without thinkingBudget (keep Google Search): ${firstErr.message}")
            try {
                runStreamWithModel(thinkingEnabled = false, googleSearchEnabled = true)
            } catch (e: CancellationException) {
                throw e
            } catch (secondErr: Exception) {
                if (accumulated.isNotEmpty()) throw secondErr
                Log.w(TAG, "Retrying chat without Google Search grounding: ${secondErr.message}")
                runStreamWithModel(thinkingEnabled = false, googleSearchEnabled = false)
            }
        }
    }

    suspend fun updateTopicSummary(
        previousSummary: String?,
        userPrompt: String,
        modelReply: String
    ): String {
        val compactPrompt = userPrompt.replace(Regex("""\s+"""), " ").trim().take(500)
        val compactReply = modelReply
            .replace(Regex("""```[\s\S]*?```"""), " [kode/preview] ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(500)

        val fallbackSummary = buildString {
            if (!previousSummary.isNullOrBlank()) {
                appendLine(previousSummary.trim().take(1200))
            }
            append("- User: $compactPrompt")
            if (compactReply.isNotBlank()) {
                append(" | AI: ${compactReply.take(220)}")
            }
        }.trim().take(2000)

        return try {
            val summarizer = Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                generationConfig = generationConfig {
                    maxOutputTokens = 512
                }
            )
            val prompt = buildString {
                appendLine("Perbarui ringkasan topik obrolan berikut secara sangat singkat (maksimal 6 baris, bahasa Indonesia).")
                appendLine("Simpan daftar topik yang pernah dibahas, topik aktif terbaru, dan arti singkatan/istilah yang sudah disepakati agar obrolan panjang tetap nyambung meski ganti topik.")
                appendLine()
                if (!previousSummary.isNullOrBlank()) {
                    appendLine("Ringkasan sebelumnya:")
                    appendLine(previousSummary.take(1500))
                    appendLine()
                }
                appendLine("Pesan user terbaru: $compactPrompt")
                appendLine("Jawaban AI terbaru: $compactReply")
            }
            val response = withTimeout(18_000L) {
                summarizer.generateContent(prompt)
            }
            response.text?.trim()?.take(2000)?.ifBlank { fallbackSummary } ?: fallbackSummary
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Fallback local topicSummary used: ${e.message}")
            fallbackSummary
        }
    }

    @OptIn(PublicPreviewAPI::class)
    suspend fun synthesizeSpeech(
        textToRead: String,
        voiceName: String
    ): Result<Pair<ByteArray, String>> {
        return try {
            val cleanText = textToRead
                .replace(Regex("""```[\s\S]*?```"""), " Kode program terlampir di chat. ")
                .replace(Regex("""[*_`#>]+"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
                .take(1800)
                .ifBlank { "Tidak ada teks untuk dibacakan." }

            val ttsModel = Firebase.ai.generativeModel(
                modelName = "gemini-3.1-flash-tts-preview",
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(Voice(voiceName), "id-ID")
                }
            )
            val prompt = "Bacakan teks berikut dalam Bahasa Indonesia dengan natural, jelas, dan nyaman didengar:\n\n$cleanText"
            val response = withTimeout(45_000L) {
                ttsModel.generateContent(prompt)
            }
            val audioPart = response.inlineDataParts.firstOrNull {
                it.mimeType.startsWith("audio/", ignoreCase = true)
            } ?: response.inlineDataParts.firstOrNull()

            if (audioPart != null && audioPart.inlineData.isNotEmpty()) {
                Result.success(audioPart.inlineData to audioPart.mimeType)
            } else {
                Result.failure(IllegalStateException("Gemini TTS tidak mengembalikan audio."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini TTS timed out", e)
            Result.failure(IllegalStateException("Sintesis suara Gemini TTS timeout."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini TTS synthesis failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzeProjectArchitecture(
        projectName: String,
        filesSummary: String
    ): Result<String> {
        return try {
            val model = buildTextModel(
                modelName = "gemini-3.8-flash",
                roleInstruction = LuauAnalyzer.CHAT_ROLE_INSTRUCTIONS["architect"],
                enableThinking = true,
                thinkingBudgetTokens = 8192
            )
            val prompt = """
                Analyze this Roblox Studio Luau project "$projectName" and provide:
                1. Architecture overview & client-server boundary assessment
                2. Potential exploit/RemoteEvent security gaps
                3. Performance & DataStore reliability recommendations
                4. Next suggested refactoring steps

                $filesSummary
            """.trimIndent()
            val response = withTimeout(60_000L) {
                model.generateContent(prompt)
            }
            val text = response.text?.trim().orEmpty()
            if (text.isBlank()) {
                Result.failure(IllegalStateException("Model returned an empty architecture summary."))
            } else {
                Result.success(text)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Project analysis timed out", e)
            Result.failure(IllegalStateException("Analysis timed out after 60 seconds. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Project analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateVoiceReply(
        presetRole: String,
        transcriptHistory: String,
        spokenInput: String
    ): Result<String> {
        return try {
            val roleInst = LuauAnalyzer.CHAT_ROLE_INSTRUCTIONS[presetRole]
            val model = buildTextModel(
                modelName = "gemini-3.8-flash",
                roleInstruction = "${roleInst.orEmpty()}\nKeep your voice reply concise, conversational (2-4 sentences), without markdown code fences so it sounds great read aloud.",
                enableThinking = false
            )
            val prompt = buildString {
                if (transcriptHistory.isNotBlank()) {
                    appendLine("Recent conversation:")
                    appendLine(transcriptHistory.takeLast(1600))
                    appendLine()
                }
                append("Developer said: ")
                append(spokenInput)
            }
            val response = withTimeout(45_000L) {
                model.generateContent(prompt)
            }
            val reply = response.text?.trim().orEmpty()
            if (reply.isBlank()) {
                Result.failure(IllegalStateException("Empty voice response from Gemini."))
            } else {
                Result.success(reply)
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("Voice reply timed out. Please speak again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Voice reply failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateOrEditStudioImage(
        modelName: String,
        prompt: String,
        aspectRatioLabel: String,
        resolutionLabel: String,
        referenceBitmap: Bitmap?
    ): Result<Bitmap> {
        return try {
            val aspect = when (aspectRatioLabel) {
                "16:9" -> AspectRatio.LANDSCAPE_16x9
                "9:16" -> AspectRatio.PORTRAIT_9x16
                "4:3" -> AspectRatio.LANDSCAPE_4x3
                "3:4" -> AspectRatio.PORTRAIT_3x4
                else -> AspectRatio.SQUARE_1x1
            }
            val size = when (resolutionLabel) {
                "2K" -> ImageSize.SIZE_2K
                "4K" -> ImageSize.SIZE_4K
                else -> ImageSize.SIZE_1K
            }
            val config = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(aspect)
                    .setImageSize(size)
                    .build()
            }
            val imageModel = Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = config
            )
            val response = withTimeout(60_000L) {
                if (referenceBitmap != null) {
                    imageModel.generateContent(
                        content {
                            image(referenceBitmap)
                            text(prompt)
                        }
                    )
                } else {
                    imageModel.generateContent(prompt)
                }
            }
            val bitmap = response.candidates.firstOrNull()
                ?.content?.parts
                ?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                Result.failure(IllegalStateException("No image was returned by the model."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out", e)
            Result.failure(IllegalStateException("Image generation timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            Result.failure(e)
        }
    }
}
