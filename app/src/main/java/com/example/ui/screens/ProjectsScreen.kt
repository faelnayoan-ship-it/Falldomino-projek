package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FormattedMarkdownMessage
import com.example.ui.components.StatusBadge
import com.example.ui.viewmodel.WorkspaceViewModel

@Composable
fun ProjectsScreen(
    viewModel: WorkspaceViewModel,
    onUseProjectInChat: (String) -> Unit
) {
    val context = LocalContext.current
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val projectFiles by viewModel.selectedProjectFiles.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }
    var newProjName by remember { mutableStateOf("") }
    var newProjDesc by remember { mutableStateOf("") }

    var showAddFileDialog by remember { mutableStateOf(false) }
    var newFilePath by remember { mutableStateOf("ServerScriptService/GameLoop.server.luau") }
    var newFileContent by remember { mutableStateOf("") }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val targetProjId = selectedProjectId ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: return@runCatching
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "ImportedScript.luau"
                viewModel.addProjectFile(targetProjId, name, text)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("RAG Workspace Projects", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Index .luau scripts & extract symbols for AI context",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("create_project_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "New Project")
                Spacer(Modifier.width(6.dp))
                Text("New")
            }
        }

        when (val state = projectsState) {
            is UiState.Loading, UiState.Idle -> CircularProgressIndicator()
            is UiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
            is UiState.Success -> {
                val projects = state.data
                if (projects.isEmpty()) {
                    EmptyStatePanel(
                        title = "No RAG projects yet",
                        subtitle = "Create a Roblox game workspace and upload .luau scripts for intelligent symbol indexing."
                    )
                } else {
                    val activeProject = projects.firstOrNull { it.id == selectedProjectId } ?: projects.first()
                    if (selectedProjectId != activeProject.id) {
                        viewModel.selectProject(activeProject.id)
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(projects, key = { it.id }) { proj ->
                            val isSelected = proj.id == activeProject.id
                            Surface(
                                onClick = { viewModel.selectProject(proj.id) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("project_card")
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(proj.name, style = MaterialTheme.typography.titleMedium)
                                            if (!proj.description.isNullOrBlank()) {
                                                Text(
                                                    proj.description,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        IconButton(onClick = { viewModel.deleteProject(proj.id) }) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "Delete project",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StatusBadge(
                                            "${proj.fileCount} files",
                                            MaterialTheme.colorScheme.surfaceVariant,
                                            MaterialTheme.colorScheme.primary
                                        )
                                        StatusBadge(
                                            "${proj.symbolCount} symbols",
                                            MaterialTheme.colorScheme.surfaceVariant,
                                            MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        "Active Workspace: ${activeProject.name}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { showAddFileDialog = true },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("add_project_script_button")
                                        ) {
                                            Icon(Icons.Outlined.Add, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text("Paste Luau")
                                        }
                                        OutlinedButton(
                                            onClick = { filePicker.launch(arrayOf("text/*", "application/*")) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.UploadFile, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text("Import File")
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { viewModel.analyzeProject(activeProject, projectFiles) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("analyze_project_button")
                                        ) {
                                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text("AI Audit")
                                        }
                                        Button(
                                            onClick = { onUseProjectInChat(activeProject.id) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Open Chat")
                                        }
                                    }

                                    if (!activeProject.architectureSummary.isNullOrBlank()) {
                                        Text("AI Architecture Analysis", style = MaterialTheme.typography.labelLarge)
                                        FormattedMarkdownMessage(activeProject.architectureSummary)
                                    }
                                }
                            }
                        }

                        items(projectFiles, key = { it.id }) { file ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(file.path, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        "${file.symbolsCount} symbols • ${file.symbols.take(5).joinToString(", ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create RAG Project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newProjName,
                        onValueChange = { newProjName = it },
                        label = { Text("Project Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newProjDesc,
                        onValueChange = { newProjDesc = it },
                        label = { Text("Description (optional)") }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createProject(newProjName, newProjDesc)
                        newProjName = ""
                        newProjDesc = ""
                        showCreateDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddFileDialog && selectedProjectId != null) {
        AlertDialog(
            onDismissRequest = { showAddFileDialog = false },
            title = { Text("Add Luau Script") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newFilePath,
                        onValueChange = { newFilePath = it },
                        label = { Text("Script Path") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newFileContent,
                        onValueChange = { newFileContent = it },
                        label = { Text("Luau Source") },
                        minLines = 5,
                        maxLines = 8
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addProjectFile(selectedProjectId!!, newFilePath, newFileContent)
                        newFileContent = ""
                        showAddFileDialog = false
                    }
                ) { Text("Index Script") }
            },
            dismissButton = {
                TextButton(onClick = { showAddFileDialog = false }) { Text("Cancel") }
            }
        )
    }
}
