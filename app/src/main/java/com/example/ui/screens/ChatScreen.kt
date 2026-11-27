package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ScriptExportHelper
import com.example.data.model.AiModelOption
import com.example.data.model.ChatMessage
import com.example.data.model.ChatPresetRole
import com.example.data.model.GeneratedScriptArtifact
import com.example.data.model.LuauProject
import com.example.data.model.UiState
import com.example.ui.components.FormattedMarkdownMessage
import com.example.ui.components.StatusBadge
import com.example.ui.viewmodel.WorkspaceViewModel

private val QUICK_PROMPTS = listOf(
    "Buatkan sistem Combat melee + hitbox raycast server-authoritative",
    "Audit keamanan RemoteEvent & anti-exploit cooldown check",
    "Arsitektur DataStoreSession dengan auto-save & BindToClose",
    "Buatkan GUI Shop & Inventory Roblox modern dengan preview visual"
)

@Composable
fun ChatScreen(
    viewModel: WorkspaceViewModel,
    onOpenBilling: () -> Unit,
    onOpenEditor: () -> Unit = {},
    onOpenImageStudio: () -> Unit = {}
) {
    val context = LocalContext.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isChatGenerating.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val speakingTargetId by viewModel.speakingTargetId.collectAsStateWithLifecycle()
    val ttsLoadingTargetId by viewModel.ttsLoadingTargetId.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var selectedModel by remember(profile?.preferredModel) {
        mutableStateOf(AiModelOption.fromModelId(profile?.preferredModel))
    }
    var selectedRole by remember { mutableStateOf(ChatPresetRole.GENERAL) }
    var showProjectMenu by remember { mutableStateOf(false) }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val listState = rememberLazyListState()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                val decoded = ImageDecoder.decodeBitmap(source)
                attachedBitmap = Bitmap.createScaledBitmap(
                    decoded,
                    decoded.width.coerceAtMost(1024),
                    decoded.height.coerceAtMost(1024),
                    true
                )
            }
        }
    }

    LaunchedEffect(messages.size, streamingReply) {
        val total = messages.size + if (streamingReply != null) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
    ) {
        if (!appConfig.announcementBanner.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = appConfig.announcementBanner!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Top controls strip: Model, Role, RAG Project, New Chat, Quota
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistChip(
                onClick = { viewModel.startNewChat() },
                label = { Text("New Chat") },
                leadingIcon = {
                    Icon(Icons.Outlined.AddComment, contentDescription = "New chat", Modifier.size(16.dp))
                },
                modifier = Modifier.testTag("new_chat_chip")
            )

            AiModelOption.entries.forEach { option ->
                FilterChip(
                    selected = selectedModel == option,
                    onClick = { selectedModel = option },
                    label = { Text(option.displayName) },
                    modifier = Modifier.testTag("model_chip_${option.name.lowercase()}")
                )
            }

            Box {
                val activeProject: LuauProject? = projects.firstOrNull { it.id == selectedProjectId }
                FilterChip(
                    selected = activeProject != null,
                    onClick = { showProjectMenu = true },
                    label = { Text(activeProject?.name ?: "RAG: None") },
                    leadingIcon = {
                        Icon(Icons.Outlined.FolderSpecial, contentDescription = "RAG Project", Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("rag_project_selector")
                )
                DropdownMenu(
                    expanded = showProjectMenu,
                    onDismissRequest = { showProjectMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("No Project Context") },
                        onClick = {
                            viewModel.selectProject(null)
                            showProjectMenu = false
                        }
                    )
                    projects.forEach { proj ->
                        DropdownMenuItem(
                            text = { Text("${proj.name} (${proj.fileCount} files)") },
                            onClick = {
                                viewModel.selectProject(proj.id)
                                showProjectMenu = false
                            }
                        )
                    }
                }
            }

            if (profile != null) {
                Surface(
                    onClick = onOpenBilling,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = "${profile.plan.uppercase()} • ${profile.dailyUsedCount}/${profile.dailyLimit}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Role preset strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChatPresetRole.entries.forEach { role ->
                FilterChip(
                    selected = selectedRole == role,
                    onClick = { selectedRole = role },
                    label = { Text(role.label) },
                    modifier = Modifier.testTag("role_chip_${role.id}")
                )
            }
        }

        // Messages area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty() && streamingReply == null) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "NexCode Luau Workspace",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Tanya arsitektur Roblox Studio, script Luau lengkap, preview GUI, atau lampirkan screenshot.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(QUICK_PROMPTS) { starter ->
                        Surface(
                            onClick = { inputText = starter },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_prompt_card"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = starter,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        ChatBubbleItem(
                            message = msg,
                            isSpeaking = speakingTargetId == msg.id,
                            isTtsLoading = ttsLoadingTargetId == msg.id,
                            onToggleTts = { textToRead ->
                                viewModel.toggleTtsPlayback(msg.id, textToRead)
                            },
                            onOpenArtifact = { artifact ->
                                viewModel.openGeneratedArtifactInEditor(artifact)
                                onOpenEditor()
                            },
                            onDownloadArtifact = { artifact ->
                                val res = ScriptExportHelper.downloadSingleArtifact(context, artifact)
                                viewModel.notifyMessage(
                                    res.getOrElse { it.localizedMessage ?: "Gagal mengunduh file." }
                                )
                            },
                            onDownloadZip = { artifacts ->
                                val res = ScriptExportHelper.downloadArtifactsAsZip(context, artifacts)
                                viewModel.notifyMessage(
                                    res.getOrElse { it.localizedMessage ?: "Gagal membuat arsip ZIP." }
                                )
                            },
                            onGenerateGuiConceptImage = { conceptPrompt ->
                                viewModel.prepareGuiConceptImage(conceptPrompt)
                                onOpenImageStudio()
                            }
                        )
                    }
                    if (streamingReply != null) {
                        item(key = "streaming_reply") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "${selectedModel.displayName} berpikir & menulis...",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    if (streamingReply!!.isNotBlank()) {
                                        FormattedMarkdownMessage(content = streamingReply!!)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!chatError.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
            ) {
                Text(
                    text = chatError!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        if (attachedBitmap != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    bitmap = attachedBitmap!!.asImageBitmap(),
                    contentDescription = "Attached image preview",
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Image attached for multimodal analysis",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { attachedBitmap = null }) {
                    Icon(Icons.Outlined.Close, contentDescription = "Remove image")
                }
            }
        }

        // Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("chat_attach_image_button")
            ) {
                Icon(Icons.Outlined.AttachFile, contentDescription = "Attach screenshot")
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Tanya Roblox Luau / GUI / debugging...") },
                maxLines = 4,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_message_input")
            )

            IconButton(
                onClick = {
                    if (isGenerating) {
                        viewModel.stopChatGeneration()
                    } else {
                        val prompt = inputText
                        val img = attachedBitmap
                        inputText = ""
                        attachedBitmap = null
                        viewModel.sendChatMessage(
                            prompt = prompt,
                            modelName = selectedModel.modelId,
                            presetRole = selectedRole.id,
                            projectId = selectedProjectId,
                            attachedBitmap = img
                        )
                    }
                },
                enabled = isGenerating || inputText.isNotBlank(),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isGenerating) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("chat_send_button")
            ) {
                Icon(
                    imageVector = if (isGenerating) Icons.Outlined.Stop else Icons.AutoMirrored.Outlined.Send,
                    contentDescription = if (isGenerating) "Stop generation" else "Send message"
                )
            }
        }
    }
}

@Composable
private fun ChatBubbleItem(
    message: ChatMessage,
    isSpeaking: Boolean,
    isTtsLoading: Boolean,
    onToggleTts: (String) -> Unit,
    onOpenArtifact: (GeneratedScriptArtifact) -> Unit,
    onDownloadArtifact: (GeneratedScriptArtifact) -> Unit,
    onDownloadZip: (List<GeneratedScriptArtifact>) -> Unit,
    onGenerateGuiConceptImage: (String) -> Unit
) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 580.dp),
            shape = RoundedCornerShape(16.dp),
            color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                1.dp,
                if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline
            )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusBadge(
                        text = if (isUser) "YOU" else (message.model ?: "GEMINI").uppercase(),
                        containerColor = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                    )
                    if (!isUser) {
                        IconButton(
                            onClick = { onToggleTts(message.content) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_tts_speaker_button")
                        ) {
                            if (isTtsLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = if (isSpeaking) {
                                        Icons.AutoMirrored.Outlined.VolumeOff
                                    } else {
                                        Icons.AutoMirrored.Outlined.VolumeUp
                                    },
                                    contentDescription = if (isSpeaking) "Hentikan suara" else "Bacakan jawaban AI",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (isUser) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                } else {
                    FormattedMarkdownMessage(
                        content = message.content,
                        onOpenArtifact = onOpenArtifact,
                        onDownloadArtifact = onDownloadArtifact,
                        onDownloadZip = onDownloadZip,
                        onGenerateGuiConceptImage = onGenerateGuiConceptImage
                    )
                }
            }
        }
    }
}
