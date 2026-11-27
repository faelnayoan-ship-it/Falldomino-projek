package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import com.example.core.LuauAnalyzer
import com.example.core.ScriptExportHelper
import com.example.data.model.GeneratedScriptArtifact
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusBadge
import com.example.ui.components.copyTextToClipboard
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.viewmodel.WorkspaceViewModel

@Composable
fun CodeEditorScreen(
    viewModel: WorkspaceViewModel
) {
    val context = LocalContext.current
    val editingFile by viewModel.editingFile.collectAsStateWithLifecycle()
    val versions by viewModel.editingFileVersions.collectAsStateWithLifecycle()

    if (editingFile == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            EmptyStatePanel(
                title = "No script selected",
                subtitle = "Open any script from Script Vault or Explore to inspect, edit, export, or restore versions."
            )
        }
        return
    }

    val file = editingFile!!
    val isGeneratedPreview = file.repoId == "__generated__"
    val isOwner = file.ownerUid == viewModel.uid && !isGeneratedPreview
    var codeText by remember(file.id, file.version) { mutableStateOf(file.content) }
    var showCommitDialog by remember { mutableStateOf(false) }
    var commitMessage by remember { mutableStateOf("Update ${file.path.substringAfterLast('/')}") }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showLineNumbers by remember(file.id) { mutableStateOf(isGeneratedPreview) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(file.path, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (isGeneratedPreview) {
                        "${codeText.lines().size} baris • Preview File AI"
                    } else {
                        "Revision v${file.version} • ${codeText.lines().size} lines • ${if (isOwner) "Editable" else "Read-only"}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = { copyTextToClipboard(context, file.path, codeText) },
                modifier = Modifier.testTag("editor_copy_button")
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy script")
            }
            IconButton(
                onClick = {
                    val artifact = GeneratedScriptArtifact(
                        id = file.id,
                        fileName = file.path.substringAfterLast('/'),
                        extension = file.path.substringAfterLast('.', "luau"),
                        language = "luau",
                        content = codeText,
                        lineCount = codeText.lines().size,
                        sizeBytes = codeText.toByteArray(Charsets.UTF_8).size
                    )
                    val res = ScriptExportHelper.downloadSingleArtifact(context, artifact)
                    viewModel.notifyMessage(res.getOrElse { it.localizedMessage ?: "Gagal mengunduh file" })
                },
                modifier = Modifier.testTag("editor_download_button")
            ) {
                Icon(Icons.Outlined.Download, contentDescription = "Download script")
            }
            IconButton(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, file.path)
                        putExtra(Intent.EXTRA_TEXT, codeText)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Export ${file.path}"))
                }
            ) {
                Icon(Icons.Outlined.IosShare, contentDescription = "Export script")
            }
            if (!isGeneratedPreview) {
                IconButton(onClick = { showHistoryDialog = true }) {
                    Icon(Icons.Outlined.History, contentDescription = "Version history")
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { showLineNumbers = !showLineNumbers },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (showLineNumbers) "Switch to Edit" else "Line Gutter View")
            }
            if (isOwner) {
                Button(
                    onClick = { showCommitDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_save_button")
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Commit Save")
                }
            }
        }

        if (showLineNumbers || !isOwner) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                LazyColumn(modifier = Modifier.padding(12.dp)) {
                    item {
                        Text(
                            text = LuauAnalyzer.buildLineNumberedCode(codeText),
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = codeText,
                onValueChange = { codeText = it },
                textStyle = MonoCodeStyle,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("code_editor_input")
            )
        }
    }

    if (showCommitDialog) {
        AlertDialog(
            onDismissRequest = { showCommitDialog = false },
            title = { Text("Save Revision v${file.version + 1}") },
            text = {
                OutlinedTextField(
                    value = commitMessage,
                    onValueChange = { commitMessage = it },
                    label = { Text("Commit message") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveEditorRevision(file, codeText, commitMessage)
                        showCommitDialog = false
                    }
                ) { Text("Commit") }
            },
            dismissButton = {
                TextButton(onClick = { showCommitDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = { Text("Revision History") },
            text = {
                if (versions.isEmpty()) {
                    Text("No saved revisions yet.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(versions, key = { it.id }) { ver ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusBadge(
                                                "v${ver.version}",
                                                MaterialTheme.colorScheme.primaryContainer,
                                                MaterialTheme.colorScheme.primary
                                            )
                                            Text(ver.commitMessage, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                    if (isOwner) {
                                        TextButton(
                                            onClick = {
                                                codeText = ver.content
                                                showHistoryDialog = false
                                            }
                                        ) { Text("Load") }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text("Close") }
            }
        )
    }
}
