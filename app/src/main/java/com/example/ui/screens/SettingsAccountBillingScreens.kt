package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.AiModelOption
import com.example.data.model.TtsVoiceOption
import com.example.data.model.UiState
import com.example.data.repository.AuthRepository
import com.example.ui.components.StatusBadge
import com.example.ui.viewmodel.WorkspaceViewModel
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: WorkspaceViewModel
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val speakingTargetId by viewModel.speakingTargetId.collectAsStateWithLifecycle()
    val ttsLoadingTargetId by viewModel.ttsLoadingTargetId.collectAsStateWithLifecycle()

    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    var username by remember(profile?.username) { mutableStateOf(profile?.username ?: "developer") }
    var darkTheme by remember(profile?.theme) { mutableStateOf((profile?.theme ?: "dark") == "dark") }
    var preferredModel by remember(profile?.preferredModel) {
        mutableStateOf(AiModelOption.fromModelId(profile?.preferredModel))
    }
    var ttsEnabled by remember(profile?.ttsEnabled) { mutableStateOf(profile?.ttsEnabled ?: true) }
    var selectedTtsVoice by remember(profile?.ttsVoice) {
        mutableStateOf(TtsVoiceOption.fromVoiceName(profile?.ttsVoice))
    }
    var ttsSpeed by remember(profile?.ttsSpeed) {
        mutableFloatStateOf((profile?.ttsSpeed?.toFloat() ?: 1.0f).coerceIn(0.75f, 1.50f))
    }
    var webSearchEnabled by remember(profile?.webSearchEnabled) { mutableStateOf(profile?.webSearchEnabled ?: false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Workspace Settings", style = MaterialTheme.typography.titleLarge)

        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it },
            label = { Text("Display Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text("Developer Handle (username)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Default AI Model", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiModelOption.entries.forEach { option ->
                FilterChip(
                    selected = preferredModel == option,
                    onClick = { preferredModel = option },
                    label = { Text(option.displayName) }
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingToggleRow("Dark Workspace Theme", darkTheme) { darkTheme = it }
                SettingToggleRow("Voice / TTS Readout", ttsEnabled) { ttsEnabled = it }
                SettingToggleRow("Web Context Hints", webSearchEnabled) { webSearchEnabled = it }
            }
        }

        // Gemini TTS Voice Picker & Speed Slider
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Pilihan Suara Gemini TTS (Bahasa Indonesia)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Dipakai pada tombol Speaker di semua jawaban AI. Otomatis beralih ke TTS perangkat jika Gemini TTS gagal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                TtsVoiceOption.entries.forEach { voice ->
                    val testId = "test_voice_${voice.voiceName}"
                    val isPlaying = speakingTargetId == testId
                    val isLoading = ttsLoadingTargetId == testId
                    val selected = selectedTtsVoice == voice

                    Surface(
                        onClick = { selectedTtsVoice = voice },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { selectedTtsVoice = voice }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(voice.displayName, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    voice.descriptionId,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    selectedTtsVoice = voice
                                    viewModel.toggleTtsPlayback(
                                        targetId = testId,
                                        text = "Halo! Saya ${voice.displayName}, siap membacakan kode dan penjelasan Luau dari NexCode Studio dalam bahasa Indonesia.",
                                        overrideVoice = voice.voiceName,
                                        overrideSpeed = ttsSpeed
                                    )
                                },
                                modifier = Modifier.testTag("test_voice_button_${voice.voiceName.lowercase()}")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(if (isPlaying) "Stop" else "Tes suara")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Kecepatan Baca", style = MaterialTheme.typography.labelLarge)
                    Text(
                        String.format(Locale.US, "%.2fx", ttsSpeed),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = ttsSpeed,
                    onValueChange = { ttsSpeed = it },
                    valueRange = 0.75f..1.50f,
                    modifier = Modifier.testTag("tts_speed_slider")
                )
            }
        }

        Button(
            onClick = {
                viewModel.updateUserSettings(
                    displayName = displayName.ifBlank { null },
                    username = username,
                    preferredModel = preferredModel.modelId,
                    theme = if (darkTheme) "dark" else "light",
                    ttsEnabled = ttsEnabled,
                    ttsVoice = selectedTtsVoice.voiceName,
                    ttsSpeed = ttsSpeed.toDouble(),
                    webSearchEnabled = webSearchEnabled
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("save_settings_button")
        ) {
            Text("Save Settings")
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun AccountScreen(
    viewModel: WorkspaceViewModel,
    authRepo: AuthRepository,
    onOpenBilling: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Developer Account", style = MaterialTheme.typography.titleLarge)

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!profile?.photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = profile!!.photoUrl,
                        contentDescription = "Profile photo",
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(60.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Person,
                            contentDescription = "Avatar",
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        profile?.displayName ?: profile?.username ?: "Developer",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        profile?.email.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge(
                            (profile?.plan ?: "free").uppercase(),
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.primary
                        )
                        StatusBadge(
                            (profile?.role ?: "user").uppercase(),
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
        }

        if (profile != null) {
            val ratio = (profile.dailyUsedCount.toFloat() / profile.dailyLimit.toFloat()).coerceIn(0f, 1f)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Daily AI Quota", style = MaterialTheme.typography.titleMedium)
                    LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth())
                    Text(
                        "${profile.dailyUsedCount} / ${profile.dailyLimit} prompts used today",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Button(
            onClick = onOpenBilling,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.Upgrade, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Manage Plan & Billing")
        }

        if (profile?.adminAccess == true) {
            OutlinedButton(
                onClick = onOpenAdmin,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_admin_console_button")
            ) {
                Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Owner Admin Console")
            }
        }

        OutlinedButton(
            onClick = {
                authRepo.signOut(credentialManager, scope, onSignedOut)
            },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Sign Out")
        }
    }
}

@Composable
fun BillingScreen(
    viewModel: WorkspaceViewModel
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
    val requests by viewModel.myBillingRequests.collectAsStateWithLifecycle()

    var selectedPlan by remember { mutableStateOf("pro") }
    var selectedMethod by remember { mutableStateOf("DANA") }
    var referenceNote by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Plans & Billing", style = MaterialTheme.typography.titleLarge)
        Text(
            "Current Plan: ${(profile?.plan ?: "free").uppercase()} • Manual transfer verification (TODO automated payment gateway).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlanTierCard("Free", "30/day", "Rp 0", profile?.plan == "free", Modifier.weight(1f)) {}
            PlanTierCard("Pro", "250/day", "Rp ${appConfig.proPriceIdr}", selectedPlan == "pro", Modifier.weight(1f)) {
                selectedPlan = "pro"
            }
            PlanTierCard("Ultra", "1000/day", "Rp ${appConfig.ultraPriceIdr}", selectedPlan == "ultra", Modifier.weight(1f)) {
                selectedPlan = "ultra"
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Payment Instructions", style = MaterialTheme.typography.titleMedium)
                Text("DANA: ${appConfig.danaNumber} • GoPay: ${appConfig.gopayNumber}", style = MaterialTheme.typography.bodyMedium)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = selectedMethod == "DANA", onClick = { selectedMethod = "DANA" }, label = { Text("DANA") })
                    FilterChip(selected = selectedMethod == "GoPay", onClick = { selectedMethod = "GoPay" }, label = { Text("GoPay") })
                }

                OutlinedTextField(
                    value = referenceNote,
                    onValueChange = { referenceNote = it },
                    label = { Text("Transfer Reference / Sender Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val amount = if (selectedPlan == "ultra") appConfig.ultraPriceIdr else appConfig.proPriceIdr
                        viewModel.submitBillingUpgrade(selectedPlan, selectedMethod, amount, referenceNote)
                        referenceNote = ""
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("submit_billing_button")
                ) {
                    Text("Submit ${selectedPlan.uppercase()} Upgrade Request")
                }
            }
        }

        if (requests.isNotEmpty()) {
            Text("My Verification History", style = MaterialTheme.typography.titleMedium)
            requests.forEach { req ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("${req.targetPlan.uppercase()} via ${req.paymentMethod}", style = MaterialTheme.typography.labelLarge)
                            Text("Rp ${req.amountIdr} • ${req.referenceNote ?: "No ref"}", style = MaterialTheme.typography.bodyMedium)
                        }
                        StatusBadge(
                            req.status.uppercase(),
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanTierCard(
    title: String,
    quota: String,
    price: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(quota, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text(price, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
