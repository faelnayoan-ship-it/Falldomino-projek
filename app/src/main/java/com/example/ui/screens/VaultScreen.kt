package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import com.example.data.model.RepoCategory
import com.example.data.model.RepoFile
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusBadge
import com.example.ui.components.copyTextToClipboard
import com.example.ui.viewmodel.WorkspaceViewModel

@Composable
fun VaultScreen(
    viewModel: WorkspaceViewModel,
    onOpenEditor: (RepoFile) -> Unit
) {
    val context = LocalContext.current
    val reposState by viewModel.myReposState.collectAsStateWithLifecycle()
    val selectedRepo by viewModel.selectedRepo.collectAsStateWithLifecycle()
    val repoFiles by viewModel.selectedRepoFiles.collectAsStateWithLifecycle()

    var showCreateRepo by remember { mutableStateOf(false) }
    var repoName by remember { mutableStateOf("") }
    var repoDesc by remember { mutableStateOf("") }
    var repoCat by remember { mutableStateOf(RepoCategory.SYSTEMS) }
    var repoPublic by remember { mutableStateOf(false) }

    var showAddFile by remember { mutableStateOf(false) }
    var filePath by remember { mutableStateOf("src/CombatHandler.luau") }
    var fileContent by remember { mutableStateOf("--!strict\nlocal Module = {}\n\nfunction Module.Init()\n\tprint(\"Initialized\")\nend\n\nreturn Module") }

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
                Text("Script Vault", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Cloud Luau repositories with revision history & share links",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { showCreateRepo = true },
                modifier = Modifier.testTag("create_repo_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Create repository")
                Spacer(Modifier.width(4.dp))
                Text("Repo")
            }
        }

        when (val state = reposState) {
            is UiState.Loading, UiState.Idle -> CircularProgressIndicator()
            is UiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
            is UiState.Success -> {
                val repos = state.data
                if (repos.isEmpty()) {
                    EmptyStatePanel(
                        title = "Your Script Vault is empty",
                        subtitle = "Create a Luau repository to store versioned scripts and share them publicly or privately."
                    )
                } else {
                    val active = repos.firstOrNull { it.id == selectedRepo?.id } ?: repos.first()
                    if (selectedRepo?.id != active.id) {
                        viewModel.selectRepo(active)
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(repos, key = { it.id }) { repo ->
                            val isSelected = repo.id == active.id
                            Surface(
                                onClick = { viewModel.selectRepo(repo) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vault_repo_card")
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (repo.visibility == "public") Icons.Outlined.Public else Icons.Outlined.Lock,
                                            contentDescription = repo.visibility,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(repo.name, style = MaterialTheme.typography.titleMedium)
                                            if (!repo.description.isNullOrBlank()) {
                                                Text(
                                                    repo.description,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        IconButton(onClick = { viewModel.deleteRepository(repo.id) }) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "Delete repository",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StatusBadge(
                                            repo.category,
                                            MaterialTheme.colorScheme.surfaceVariant,
                                            MaterialTheme.colorScheme.primary
                                        )
                                        StatusBadge(
                                            repo.visibility.uppercase(),
                                            MaterialTheme.colorScheme.surfaceVariant,
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        StatusBadge(
                                            "★ ${repo.starsCount}",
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
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Repository Actions • ${active.name}", style = MaterialTheme.typography.titleMedium)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { showAddFile = true },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("add_repo_file_button")
                                        ) {
                                            Icon(Icons.Outlined.Add, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text("New Script")
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.toggleRepoVisibility(active) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(if (active.visibility == "public") "Make Private" else "Make Public")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (!active.shareToken.isNullOrBlank()) {
                                                copyTextToClipboard(context, "Share Token", "nexcode://share/${active.shareToken}")
                                            }
                                            viewModel.generateShareToken(active.id)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (active.shareToken.isNullOrBlank()) "Generate Share Link"
                                            else "Copy / Rotate Share Link (${active.shareToken})"
                                        )
                                    }
                                }
                            }
                        }

                        items(repoFiles, key = { it.id }) { file ->
                            Surface(
                                onClick = { onOpenEditor(file) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vault_file_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.Code,
                                        contentDescription = "Script file",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(file.path, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "v${file.version} • ${file.content.lines().size} lines",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusBadge(
                                        "EDIT",
                                        MaterialTheme.colorScheme.primaryContainer,
                                        MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateRepo) {
        AlertDialog(
            onDismissRequest = { showCreateRepo = false },
            title = { Text("Create Vault Repository") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = repoName,
                        onValueChange = { repoName = it },
                        label = { Text("Repository Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = repoDesc,
                        onValueChange = { repoDesc = it },
                        label = { Text("Description") }
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RepoCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = repoCat == cat,
                                onClick = { repoCat = cat },
                                label = { Text(cat.value) }
                            )
                        }
                    }
                    FilterChip(
                        selected = repoPublic,
                        onClick = { repoPublic = !repoPublic },
                        label = { Text(if (repoPublic) "Public (Explore)" else "Private Vault") }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createRepository(
                            repoName,
                            repoDesc,
                            repoCat.value,
                            if (repoPublic) "public" else "private"
                        )
                        repoName = ""
                        repoDesc = ""
                        showCreateRepo = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateRepo = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddFile && selectedRepo != null) {
        AlertDialog(
            onDismissRequest = { showAddFile = false },
            title = { Text("New Script in ${selectedRepo!!.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = filePath,
                        onValueChange = { filePath = it },
                        label = { Text("Path") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = fileContent,
                        onValueChange = { fileContent = it },
                        label = { Text("Luau Source") },
                        minLines = 5,
                        maxLines = 8
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addRepoFile(selectedRepo!!, filePath, fileContent)
                        showAddFile = false
                    }
                ) { Text("Save Script") }
            },
            dismissButton = {
                TextButton(onClick = { showAddFile = false }) { Text("Cancel") }
            }
        )
    }
}
