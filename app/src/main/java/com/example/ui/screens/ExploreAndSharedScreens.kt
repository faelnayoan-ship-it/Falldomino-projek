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
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
fun ExploreScreen(
    viewModel: WorkspaceViewModel,
    onOpenEditor: (RepoFile) -> Unit
) {
    val reposState by viewModel.publicReposState.collectAsStateWithLifecycle()
    val selectedRepo by viewModel.selectedRepo.collectAsStateWithLifecycle()
    val repoFiles by viewModel.selectedRepoFiles.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Explore public Roblox Luau repositories...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("explore_search_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", *RepoCategory.entries.map { it.value }.toTypedArray()).forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) }
                )
            }
        }

        when (val state = reposState) {
            is UiState.Loading, UiState.Idle -> CircularProgressIndicator()
            is UiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
            is UiState.Success -> {
                val filtered = state.data.filter { repo ->
                    (selectedCategory == "All" || repo.category == selectedCategory) &&
                        (searchQuery.isBlank() || repo.name.contains(searchQuery, true) || repo.ownerUsername.contains(searchQuery, true))
                }
                if (filtered.isEmpty()) {
                    EmptyStatePanel(
                        title = "No public repositories match",
                        subtitle = "Publish a repository from Script Vault to share Roblox Luau modules with the community."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { repo ->
                            val expanded = selectedRepo?.id == repo.id
                            Surface(
                                onClick = { viewModel.selectRepo(if (expanded) null else repo) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("explore_repo_card")
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        "${repo.ownerUsername} / ${repo.name}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    if (!repo.description.isNullOrBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            repo.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StatusBadge(repo.category, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                                        StatusBadge("★ ${repo.starsCount}", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.tertiary)
                                        StatusBadge("Forks ${repo.forksCount}", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { viewModel.starPublicRepo(repo.id) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.StarOutline, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text("Star")
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.forkPublicRepo(repo) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.AutoMirrored.Outlined.CallSplit, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text("Fork")
                                        }
                                    }

                                    if (expanded && repoFiles.isNotEmpty()) {
                                        Spacer(Modifier.height(10.dp))
                                        repoFiles.forEach { rf ->
                                            Surface(
                                                onClick = { onOpenEditor(rf) },
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 3.dp)
                                            ) {
                                                Text(
                                                    "${rf.path} (v${rf.version})",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    modifier = Modifier.padding(10.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SharedProjectsScreen(
    viewModel: WorkspaceViewModel
) {
    val context = LocalContext.current
    val myReposState by viewModel.myReposState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Shared & Public Links", style = MaterialTheme.typography.titleLarge)
        Text(
            "Manage repositories shared publicly or via unique share tokens.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        when (val state = myReposState) {
            is UiState.Loading, UiState.Idle -> CircularProgressIndicator()
            is UiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
            is UiState.Success -> {
                val shared = state.data.filter { it.visibility == "public" || !it.shareToken.isNullOrBlank() }
                if (shared.isEmpty()) {
                    EmptyStatePanel(
                        title = "No shared repositories yet",
                        subtitle = "Generate a share link or toggle a repository to Public inside Script Vault."
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(shared, key = { it.id }) { repo ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(repo.name, style = MaterialTheme.typography.titleMedium)
                                        StatusBadge(
                                            repo.visibility.uppercase(),
                                            MaterialTheme.colorScheme.primaryContainer,
                                            MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (!repo.shareToken.isNullOrBlank()) {
                                        val link = "nexcode://share/${repo.shareToken}"
                                        OutlinedButton(
                                            onClick = { copyTextToClipboard(context, "Share link", link) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(link)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
