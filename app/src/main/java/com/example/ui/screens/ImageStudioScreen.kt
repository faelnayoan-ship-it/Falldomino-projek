package com.example.ui.screens

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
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
import com.example.data.model.ImageModelOption
import com.example.data.model.UiState
import com.example.ui.components.StatusBadge
import com.example.ui.viewmodel.WorkspaceViewModel

private val ROBLOX_PRESETS = listOf(
    "Low-Poly Cyber Sword" to "Stylized low-poly Roblox game weapon icon, glowing cyan plasma katana blade on dark slate background, clean game UI render",
    "RPG Inventory Badge" to "Vibrant stylized 3D game icon of an arcane sapphire mana potion flask, crisp rim lighting, centered",
    "Anime Combat Arena" to "Stylized Roblox anime fighting game arena courtyard at dusk with glowing neon torii gates and energy aura",
    "Space Tycoon Hangar" to "Colorful stylized sci-fi Roblox tycoon hangar interior with glowing blue conveyor pads and hover drone"
)

private val ASPECT_RATIOS = listOf("1:1", "16:9", "9:16", "4:3", "3:4")
private val RESOLUTIONS = listOf("1K", "2K", "4K")

private fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Boolean {
    return runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "nexcode_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NexCodeStudio")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return false
        context.contentResolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        true
    }.getOrDefault(false)
}

@Composable
fun ImageStudioScreen(
    viewModel: WorkspaceViewModel
) {
    val context = LocalContext.current
    val imageState by viewModel.imageStudioState.collectAsStateWithLifecycle()
    val snapshotsState by viewModel.studioSnapshotsState.collectAsStateWithLifecycle()
    val pendingImagePrompt by viewModel.pendingImagePrompt.collectAsStateWithLifecycle()
    val imageSnapshots = (snapshotsState as? UiState.Success)?.data
        ?.filter { it.type == "image_prompt" }.orEmpty()

    var selectedModel by remember { mutableStateOf(ImageModelOption.NANO_BANANA) }
    var aspectRatio by remember { mutableStateOf("1:1") }
    var resolution by remember { mutableStateOf("1K") }
    var promptText by remember { mutableStateOf("") }
    var referenceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var saveMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pendingImagePrompt) {
        val pending = pendingImagePrompt
        if (!pending.isNullOrBlank()) {
            promptText = pending
            aspectRatio = "16:9"
            viewModel.clearPendingImagePrompt()
            viewModel.generateStudioImage(
                selectedModel.modelId,
                pending,
                "16:9",
                resolution,
                null
            )
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                val decoded = ImageDecoder.decodeBitmap(source)
                referenceBitmap = Bitmap.createScaledBitmap(
                    decoded,
                    decoded.width.coerceAtMost(1024),
                    decoded.height.coerceAtMost(1024),
                    true
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("AI Image & Asset Studio", style = MaterialTheme.typography.titleLarge)
        Text(
            "Generate Roblox UI badges, textures, or edit reference assets with Gemini Nano Banana.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ImageModelOption.entries.forEach { opt ->
                FilterChip(
                    selected = selectedModel == opt,
                    onClick = { selectedModel = opt },
                    label = { Text(opt.displayName) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ASPECT_RATIOS.forEach { ar ->
                FilterChip(
                    selected = aspectRatio == ar,
                    onClick = { aspectRatio = ar },
                    label = { Text(ar) }
                )
            }
            RESOLUTIONS.forEach { res ->
                FilterChip(
                    selected = resolution == res,
                    onClick = { resolution = res },
                    label = { Text(res) }
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ROBLOX_PRESETS.forEach { (label, presetPrompt) ->
                OutlinedButton(onClick = { promptText = presetPrompt }) {
                    Text(label)
                }
            }
        }

        OutlinedTextField(
            value = promptText,
            onValueChange = { promptText = it },
            label = { Text("Asset or texture prompt") },
            minLines = 3,
            maxLines = 5,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("image_prompt_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.Image, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (referenceBitmap == null) "Reference Image" else "Change Ref")
            }

            Button(
                onClick = {
                    saveMessage = null
                    viewModel.generateStudioImage(
                        selectedModel.modelId,
                        promptText,
                        aspectRatio,
                        resolution,
                        referenceBitmap
                    )
                },
                enabled = promptText.isNotBlank() && imageState !is UiState.Loading,
                modifier = Modifier
                    .weight(1f)
                    .testTag("generate_image_button")
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (referenceBitmap == null) "Generate" else "Edit Image")
            }
        }

        if (referenceBitmap != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    bitmap = referenceBitmap!!.asImageBitmap(),
                    contentDescription = "Reference image",
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(10.dp))
                Text("Reference image loaded for editing", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { referenceBitmap = null }) {
                    Icon(Icons.Outlined.Close, contentDescription = "Clear reference")
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when (val state = imageState) {
                    is UiState.Idle -> Text(
                        "Enter a prompt and tap Generate (30-60s synthesis).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                    is UiState.Loading -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(10.dp))
                        Text("Synthesizing asset (may take 30-60s)...")
                    }
                    is UiState.Error -> Text(
                        text = state.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp)
                    )
                    is UiState.Success -> {
                        Image(
                            bitmap = state.data.asImageBitmap(),
                            contentDescription = "Generated studio asset",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            }
        }

        val currentBitmap = (imageState as? UiState.Success)?.data
        if (currentBitmap != null) {
            OutlinedButton(
                onClick = {
                    val ok = saveBitmapToGallery(context, currentBitmap)
                    saveMessage = if (ok) "Saved PNG to Pictures/NexCodeStudio" else "Failed to save PNG"
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Save Asset to Gallery")
            }
            if (!saveMessage.isNullOrBlank()) {
                Text(saveMessage!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
            }
        }

        if (imageSnapshots.isNotEmpty()) {
            Text("Recent Prompt History", style = MaterialTheme.typography.titleMedium)
            imageSnapshots.take(6).forEach { snap ->
                Surface(
                    onClick = { promptText = snap.summary.substringAfterLast(" | ") },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(snap.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        if (snap.tags.isNotEmpty()) {
                            StatusBadge(
                                snap.tags.joinToString(" "),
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
