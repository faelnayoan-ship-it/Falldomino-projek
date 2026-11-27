package com.example.ui.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.AppContainer
import com.example.core.LuauAnalyzer
import com.example.data.model.AppConfig
import com.example.data.model.BillingRequest
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.CodeRepository
import com.example.data.model.GeneratedScriptArtifact
import com.example.data.model.LuauProject
import com.example.data.model.ProjectFile
import com.example.data.model.RepoFile
import com.example.data.model.RepoFileVersion
import com.example.data.model.StudioSnapshot
import com.example.data.model.TtsVoiceOption
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VoiceEntry(val speaker: String, val text: String)

@OptIn(ExperimentalCoroutinesApi::class)
class WorkspaceViewModel(
    val uid: String,
    private val container: AppContainer
) : ViewModel() {

    private fun <T> Flow<T>.toSafeStateFlow(
        fallbackMessage: String,
        initial: UiState<T> = UiState.Loading
    ): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(UiState.Error((fsErr ?: error).message ?: fallbackMessage))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initial)

    val profileState: StateFlow<UiState<UserProfile?>> =
        container.chatRepo.observeProfile(uid)
            .toSafeStateFlow("Failed to load user profile")

    val appConfig: StateFlow<AppConfig> =
        container.adminRepo.observeAppConfig(uid)
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(AppConfig())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppConfig())

    val chatsState: StateFlow<UiState<List<ChatThread>>> =
        container.chatRepo.observeChats(uid)
            .toSafeStateFlow("Failed to load chats")

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    val activeMessages: StateFlow<List<ChatMessage>> =
        _activeChatId.flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) flowOf(emptyList())
            else container.chatRepo.observeMessages(uid, chatId).catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(emptyList())
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val projectsState: StateFlow<UiState<List<LuauProject>>> =
        container.chatRepo.observeProjects(uid)
            .toSafeStateFlow("Failed to load RAG projects")

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    val selectedProjectFiles: StateFlow<List<ProjectFile>> =
        _selectedProjectId.flatMapLatest { projectId ->
            if (projectId.isNullOrBlank()) flowOf(emptyList())
            else container.chatRepo.observeProjectFiles(uid, projectId).catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(emptyList())
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myReposState: StateFlow<UiState<List<CodeRepository>>> =
        container.vaultRepo.observeMyRepositories(uid)
            .toSafeStateFlow("Failed to load Script Vault")

    val publicReposState: StateFlow<UiState<List<CodeRepository>>> =
        container.vaultRepo.observePublicRepositories(uid)
            .toSafeStateFlow("Failed to load Explore repositories")

    val studioSnapshotsState: StateFlow<UiState<List<StudioSnapshot>>> =
        container.chatRepo.observeStudioSnapshots(uid)
            .toSafeStateFlow("Failed to load Studio snapshots")

    val myBillingRequests: StateFlow<List<BillingRequest>> =
        container.adminRepo.observeMyBillingRequests(uid)
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Editor & Repo Detail tracking
    private val _selectedRepo = MutableStateFlow<CodeRepository?>(null)
    val selectedRepo: StateFlow<CodeRepository?> = _selectedRepo.asStateFlow()

    val selectedRepoFiles: StateFlow<List<RepoFile>> =
        _selectedRepo.flatMapLatest { repo ->
            if (repo == null) flowOf(emptyList())
            else container.vaultRepo.observeRepoFiles(repo.id, uid).catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(emptyList())
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _editingFile = MutableStateFlow<RepoFile?>(null)
    val editingFile: StateFlow<RepoFile?> = _editingFile.asStateFlow()

    val editingFileVersions: StateFlow<List<RepoFileVersion>> =
        _editingFile.flatMapLatest { file ->
            if (file == null) flowOf(emptyList())
            else container.vaultRepo.observeFileVersions(file.repoId, file.id, uid).catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(emptyList())
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Streaming AI Chat State
    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _isChatGenerating = MutableStateFlow(false)
    val isChatGenerating: StateFlow<Boolean> = _isChatGenerating.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private var chatJob: Job? = null

    // Image Studio State
    private val _imageStudioState = MutableStateFlow<UiState<Bitmap>>(UiState.Idle)
    val imageStudioState: StateFlow<UiState<Bitmap>> = _imageStudioState.asStateFlow()

    // Voice Live State
    private val _voiceTranscript = MutableStateFlow<List<VoiceEntry>>(emptyList())
    val voiceTranscript: StateFlow<List<VoiceEntry>> = _voiceTranscript.asStateFlow()

    private val _voiceLoading = MutableStateFlow(false)
    val voiceLoading: StateFlow<Boolean> = _voiceLoading.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    // Transient action feedback
    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    // Gemini TTS State
    private val _speakingTargetId = MutableStateFlow<String?>(null)
    val speakingTargetId: StateFlow<String?> = _speakingTargetId.asStateFlow()

    private val _ttsLoadingTargetId = MutableStateFlow<String?>(null)
    val ttsLoadingTargetId: StateFlow<String?> = _ttsLoadingTargetId.asStateFlow()

    private var ttsJob: Job? = null

    // GUI Preview -> Image Studio handoff
    private val _pendingImagePrompt = MutableStateFlow<String?>(null)
    val pendingImagePrompt: StateFlow<String?> = _pendingImagePrompt.asStateFlow()

    // Admin Data (loaded lazily when admin accesses dashboard)
    private val _adminEnabled = MutableStateFlow(false)
    val allUsersAdmin: StateFlow<List<UserProfile>> =
        _adminEnabled.flatMapLatest { enabled ->
            if (!enabled) flowOf(emptyList())
            else container.adminRepo.observeAllUsers(uid).catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(emptyList())
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allBillingAdmin: StateFlow<List<BillingRequest>> =
        _adminEnabled.flatMapLatest { enabled ->
            if (!enabled) flowOf(emptyList())
            else container.adminRepo.observeAllBillingRequests(uid).catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(emptyList())
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun notifyMessage(message: String) {
        _actionMessage.value = message
    }

    fun selectChat(chatId: String?) {
        _activeChatId.value = chatId
        _chatError.value = null
    }

    fun selectProject(projectId: String?) {
        _selectedProjectId.value = projectId
    }

    fun selectRepo(repo: CodeRepository?) {
        _selectedRepo.value = repo
    }

    fun openFileInEditor(file: RepoFile) {
        _editingFile.value = file
    }

    fun openGeneratedArtifactInEditor(artifact: GeneratedScriptArtifact) {
        _editingFile.value = RepoFile(
            id = artifact.id,
            ownerUid = uid,
            visibility = "private",
            repoId = "__generated__",
            path = artifact.fileName,
            content = artifact.content,
            version = 1L
        )
    }

    fun prepareGuiConceptImage(prompt: String) {
        _pendingImagePrompt.value = prompt
    }

    fun clearPendingImagePrompt() {
        _pendingImagePrompt.value = null
    }

    fun stopTtsPlayback() {
        ttsJob?.cancel()
        ttsJob = null
        container.ttsPlayer.stop()
        _ttsLoadingTargetId.value = null
        _speakingTargetId.value = null
    }

    fun toggleTtsPlayback(
        targetId: String,
        text: String,
        overrideVoice: String? = null,
        overrideSpeed: Float? = null
    ) {
        if (_speakingTargetId.value == targetId || _ttsLoadingTargetId.value == targetId) {
            stopTtsPlayback()
            return
        }
        stopTtsPlayback()

        val profile = (profileState.value as? UiState.Success)?.data
        val voice = TtsVoiceOption.fromVoiceName(overrideVoice ?: profile?.ttsVoice).voiceName
        val speed = (overrideSpeed ?: profile?.ttsSpeed?.toFloat() ?: 1.0f).coerceIn(0.6f, 1.8f)

        _ttsLoadingTargetId.value = targetId
        ttsJob = viewModelScope.launch {
            try {
                val res = container.aiRepo.synthesizeSpeech(text, voice)
                if (res.isSuccess) {
                    val (bytes, mime) = res.getOrThrow()
                    _ttsLoadingTargetId.value = null
                    _speakingTargetId.value = targetId
                    container.ttsPlayer.playAudioBytes(
                        rawBytes = bytes,
                        mimeType = mime,
                        speed = speed,
                        onComplete = {
                            if (_speakingTargetId.value == targetId) {
                                _speakingTargetId.value = null
                            }
                        },
                        onError = {
                            _speakingTargetId.value = targetId
                            container.ttsPlayer.speakFallbackDeviceTts(text, speed) {
                                if (_speakingTargetId.value == targetId) {
                                    _speakingTargetId.value = null
                                }
                            }
                        }
                    )
                } else {
                    _ttsLoadingTargetId.value = null
                    _speakingTargetId.value = targetId
                    _actionMessage.value = "Gemini TTS gagal, memakai suara perangkat sebagai cadangan."
                    container.ttsPlayer.speakFallbackDeviceTts(text, speed) {
                        if (_speakingTargetId.value == targetId) {
                            _speakingTargetId.value = null
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _ttsLoadingTargetId.value = null
                _speakingTargetId.value = targetId
                container.ttsPlayer.speakFallbackDeviceTts(text, speed) {
                    if (_speakingTargetId.value == targetId) {
                        _speakingTargetId.value = null
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        container.ttsPlayer.release()
    }

    fun enableAdminStreams(enabled: Boolean) {
        _adminEnabled.value = enabled
    }

    fun startNewChat() {
        _activeChatId.value = null
        _streamingReply.value = null
        _chatError.value = null
    }

    fun stopChatGeneration() {
        chatJob?.cancel()
        chatJob = null
        _isChatGenerating.value = false
    }

    fun sendChatMessage(
        prompt: String,
        modelName: String,
        presetRole: String,
        projectId: String?,
        attachedBitmap: Bitmap?
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty() || _isChatGenerating.value) return
        val profile = (profileState.value as? UiState.Success)?.data
        if (profile != null && profile.dailyUsedCount >= profile.dailyLimit) {
            _chatError.value = "Kuota harian tercapai (${profile.dailyUsedCount}/${profile.dailyLimit}). Upgrade plan di Billing."
            return
        }

        _chatError.value = null
        _isChatGenerating.value = true
        _streamingReply.value = ""

        chatJob = viewModelScope.launch {
            try {
                var chatId = _activeChatId.value
                if (chatId.isNullOrBlank()) {
                    val created = container.chatRepo.createChat(
                        title = cleanPrompt.take(48),
                        presetRole = presetRole,
                        model = modelName,
                        projectId = projectId
                    )
                    chatId = created.getOrThrow()
                    _activeChatId.value = chatId
                }

                val historySnapshot = activeMessages.value
                val currentThread = (chatsState.value as? UiState.Success)
                    ?.data
                    ?.firstOrNull { it.id == chatId }
                val existingSummary = currentThread?.topicSummary

                container.chatRepo.appendMessage(chatId, "user", cleanPrompt, modelName).getOrThrow()

                val ragFiles = if (projectId != null && projectId == _selectedProjectId.value) {
                    selectedProjectFiles.value
                } else emptyList()
                val ragContext = LuauAnalyzer.buildRagContext(cleanPrompt, ragFiles)

                var finalReply = ""
                container.aiRepo.streamChatReply(
                    modelName = modelName,
                    presetRole = presetRole,
                    history = historySnapshot,
                    topicSummary = existingSummary,
                    userPrompt = cleanPrompt,
                    ragContext = ragContext.ifBlank { null },
                    attachedImage = attachedBitmap
                ).collect { partial ->
                    finalReply = partial
                    _streamingReply.value = partial
                }

                if (finalReply.isNotBlank()) {
                    container.chatRepo.appendMessage(chatId, "model", finalReply, modelName)
                    container.chatRepo.incrementDailyUsage()
                    val activeChatIdForSummary = chatId
                    viewModelScope.launch {
                        val updatedSummary = container.aiRepo.updateTopicSummary(
                            previousSummary = existingSummary,
                            userPrompt = cleanPrompt,
                            modelReply = finalReply
                        )
                        container.chatRepo.updateChatTopicSummary(activeChatIdForSummary, updatedSummary)
                    }
                } else {
                    _chatError.value = "Gemini returned an empty response."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _chatError.value = e.localizedMessage ?: "Failed to generate reply."
            } finally {
                _streamingReply.value = null
                _isChatGenerating.value = false
            }
        }
    }

    fun renameChat(chatId: String, newTitle: String) {
        viewModelScope.launch {
            val res = container.chatRepo.renameOrUpdateChat(chatId, title = newTitle)
            _actionMessage.value = if (res.isSuccess) "Chat renamed" else res.exceptionOrNull()?.message
        }
    }

    fun deleteChat(chatId: String) {
        viewModelScope.launch {
            if (_activeChatId.value == chatId) _activeChatId.value = null
            val res = container.chatRepo.deleteChat(chatId)
            _actionMessage.value = if (res.isSuccess) "Chat deleted" else res.exceptionOrNull()?.message
        }
    }

    fun createProject(name: String, description: String?) {
        viewModelScope.launch {
            val res = container.chatRepo.createProject(name, description)
            if (res.isSuccess) {
                _selectedProjectId.value = res.getOrNull()
                _actionMessage.value = "Project created"
            } else {
                _actionMessage.value = res.exceptionOrNull()?.message
            }
        }
    }

    fun addProjectFile(projectId: String, filePath: String, content: String) {
        viewModelScope.launch {
            val res = container.chatRepo.addProjectFile(projectId, filePath, content)
            _actionMessage.value = if (res.isSuccess) "Script indexed for RAG" else res.exceptionOrNull()?.message
        }
    }

    fun analyzeProject(project: LuauProject, files: List<ProjectFile>) {
        viewModelScope.launch {
            _actionMessage.value = "Analyzing project architecture..."
            val summaryInput = files.joinToString("\n\n") {
                "File: ${it.path}\n${it.content.take(1600)}"
            }.ifBlank { "No files uploaded yet." }
            val aiRes = container.aiRepo.analyzeProjectArchitecture(project.name, summaryInput)
            if (aiRes.isSuccess) {
                container.chatRepo.saveProjectArchitectureSummary(project.id, aiRes.getOrThrow())
                _actionMessage.value = "Architecture analysis updated"
            } else {
                _actionMessage.value = aiRes.exceptionOrNull()?.message ?: "Analysis failed"
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            if (_selectedProjectId.value == projectId) _selectedProjectId.value = null
            val res = container.chatRepo.deleteProject(projectId)
            _actionMessage.value = if (res.isSuccess) "Project deleted" else res.exceptionOrNull()?.message
        }
    }

    fun createRepository(name: String, description: String?, category: String, visibility: String) {
        val username = (profileState.value as? UiState.Success)?.data?.username ?: "developer"
        viewModelScope.launch {
            val res = container.vaultRepo.createRepository(username, name, description, category, visibility)
            _actionMessage.value = if (res.isSuccess) "Repository created" else res.exceptionOrNull()?.message
        }
    }

    fun toggleRepoVisibility(repo: CodeRepository) {
        viewModelScope.launch {
            val res = container.vaultRepo.toggleVisibility(repo)
            _actionMessage.value = if (res.isSuccess) "Visibility updated" else res.exceptionOrNull()?.message
        }
    }

    fun generateShareToken(repoId: String) {
        viewModelScope.launch {
            val res = container.vaultRepo.generateShareToken(repoId)
            _actionMessage.value = if (res.isSuccess) "Share link generated: nexcode://share/${res.getOrNull()}" else res.exceptionOrNull()?.message
        }
    }

    fun addRepoFile(repo: CodeRepository, filePath: String, content: String) {
        viewModelScope.launch {
            val res = container.vaultRepo.addRepoFile(repo, filePath, content)
            _actionMessage.value = if (res.isSuccess) "Script added to Vault" else res.exceptionOrNull()?.message
        }
    }

    fun saveEditorRevision(file: RepoFile, newContent: String, commitMessage: String) {
        viewModelScope.launch {
            val res = container.vaultRepo.saveRepoFileRevision(file, newContent, commitMessage)
            _actionMessage.value = if (res.isSuccess) "Saved revision v${file.version + 1}" else res.exceptionOrNull()?.message
        }
    }

    fun starPublicRepo(repoId: String) {
        viewModelScope.launch {
            val res = container.vaultRepo.starPublicRepository(repoId)
            _actionMessage.value = if (res.isSuccess) "Starred repository" else res.exceptionOrNull()?.message
        }
    }

    fun forkPublicRepo(repo: CodeRepository) {
        val username = (profileState.value as? UiState.Success)?.data?.username ?: "developer"
        viewModelScope.launch {
            val res = container.vaultRepo.forkPublicRepository(repo, username)
            _actionMessage.value = if (res.isSuccess) "Forked to your Script Vault" else res.exceptionOrNull()?.message
        }
    }

    fun deleteRepository(repoId: String) {
        viewModelScope.launch {
            if (_selectedRepo.value?.id == repoId) _selectedRepo.value = null
            val res = container.vaultRepo.deleteRepository(repoId)
            _actionMessage.value = if (res.isSuccess) "Repository deleted" else res.exceptionOrNull()?.message
        }
    }

    fun generateStudioImage(
        modelName: String,
        prompt: String,
        aspectRatio: String,
        resolution: String,
        referenceBitmap: Bitmap?
    ) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _imageStudioState.value = UiState.Loading
            val res = container.aiRepo.generateOrEditStudioImage(
                modelName, prompt.trim(), aspectRatio, resolution, referenceBitmap
            )
            if (res.isSuccess) {
                _imageStudioState.value = UiState.Success(res.getOrThrow())
                container.chatRepo.saveStudioSnapshot(
                    type = "image_prompt",
                    title = prompt.trim().take(60),
                    summary = "$aspectRatio | $resolution | $prompt",
                    model = modelName,
                    tags = listOf(aspectRatio, resolution)
                )
            } else {
                _imageStudioState.value = UiState.Error(res.exceptionOrNull()?.localizedMessage ?: "Image generation failed")
            }
        }
    }

    fun sendVoiceTurn(presetRole: String, spokenText: String, onReply: (String) -> Unit) {
        val clean = spokenText.trim()
        if (clean.isBlank() || _voiceLoading.value) return
        _voiceError.value = null
        _voiceLoading.value = true
        _voiceTranscript.value = _voiceTranscript.value + VoiceEntry("You", clean)
        viewModelScope.launch {
            try {
                val historyText = _voiceTranscript.value.takeLast(8).joinToString("\n") { "${it.speaker}: ${it.text}" }
                val res = container.aiRepo.generateVoiceReply(presetRole, historyText, clean)
                if (res.isSuccess) {
                    val reply = res.getOrThrow()
                    _voiceTranscript.value = _voiceTranscript.value + VoiceEntry("NexCode AI", reply)
                    onReply(reply)
                } else {
                    _voiceError.value = res.exceptionOrNull()?.localizedMessage ?: "Voice reply failed"
                }
            } finally {
                _voiceLoading.value = false
            }
        }
    }

    fun saveVoiceTranscriptSnapshot() {
        val entries = _voiceTranscript.value
        if (entries.isEmpty()) return
        viewModelScope.launch {
            val summary = entries.joinToString("\n") { "${it.speaker}: ${it.text}" }
            val res = container.chatRepo.saveStudioSnapshot(
                type = "voice_note",
                title = "Voice Session (${entries.size} turns)",
                summary = summary,
                model = "gemini-3.8-flash",
                tags = listOf("voice_live")
            )
            _actionMessage.value = if (res.isSuccess) "Voice transcript saved to cloud" else res.exceptionOrNull()?.message
        }
    }

    fun save3DPresetSnapshot(modelName: String, finish: String, lighting: String, exploded: Float) {
        viewModelScope.launch {
            val res = container.chatRepo.saveStudioSnapshot(
                type = "3d_preset",
                title = "$modelName ($finish)",
                summary = "Lighting=$lighting, Exploded=${"%.2f".format(exploded)}",
                model = "three_native",
                tags = listOf(finish.lowercase(), lighting.lowercase())
            )
            _actionMessage.value = if (res.isSuccess) "3D preset saved" else res.exceptionOrNull()?.message
        }
    }

    fun updateUserSettings(
        displayName: String?,
        username: String,
        preferredModel: String,
        theme: String,
        ttsEnabled: Boolean,
        ttsVoice: String,
        ttsSpeed: Double,
        webSearchEnabled: Boolean
    ) {
        viewModelScope.launch {
            val res = container.chatRepo.updateSettings(
                displayName, username, preferredModel, theme, ttsEnabled, ttsVoice, ttsSpeed, webSearchEnabled
            )
            _actionMessage.value = if (res.isSuccess) "Settings saved" else res.exceptionOrNull()?.message
        }
    }

    fun submitBillingUpgrade(targetPlan: String, method: String, amountIdr: Long, note: String) {
        val email = (profileState.value as? UiState.Success)?.data?.email ?: return
        viewModelScope.launch {
            val res = container.adminRepo.submitBillingRequest(email, targetPlan, method, amountIdr, note)
            _actionMessage.value = if (res.isSuccess) "Upgrade request submitted for verification" else res.exceptionOrNull()?.message
        }
    }

    fun adminProcessBilling(request: BillingRequest, approve: Boolean) {
        viewModelScope.launch {
            val res = container.adminRepo.adminProcessBillingRequest(request, approve)
            _actionMessage.value = if (res.isSuccess) {
                if (approve) "Payment approved & user upgraded" else "Payment rejected"
            } else res.exceptionOrNull()?.message
        }
    }

    fun adminUpdateUser(targetUid: String, role: String, plan: String) {
        viewModelScope.launch {
            val res = container.adminRepo.adminUpdateUserRoleAndPlan(targetUid, role, plan)
            _actionMessage.value = if (res.isSuccess) "User updated" else res.exceptionOrNull()?.message
        }
    }

    fun adminSaveGlobalConfig(
        banner: String,
        maintenance: Boolean,
        dana: String,
        gopay: String,
        proPrice: Long,
        ultraPrice: Long
    ) {
        viewModelScope.launch {
            val res = container.adminRepo.adminSaveAppConfig(banner, maintenance, dana, gopay, proPrice, ultraPrice)
            _actionMessage.value = if (res.isSuccess) "Global configuration saved" else res.exceptionOrNull()?.message
        }
    }

    companion object {
        fun provideFactory(uid: String, container: AppContainer): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { WorkspaceViewModel(uid, container) }
            }
    }
}
