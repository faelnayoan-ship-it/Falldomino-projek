package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChatPresetRole
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.NexCyan
import com.example.ui.viewmodel.WorkspaceViewModel
import java.util.Locale

@Composable
fun VoiceLiveScreen(
    viewModel: WorkspaceViewModel
) {
    val context = LocalContext.current
    val transcript by viewModel.voiceTranscript.collectAsStateWithLifecycle()
    val voiceLoading by viewModel.voiceLoading.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()

    var selectedRole by remember { mutableStateOf(ChatPresetRole.GENERAL) }
    var isListening by remember { mutableStateOf(false) }
    var speakerMuted by remember { mutableStateOf(false) }
    var manualInput by remember { mutableStateOf("") }
    var permissionDeniedMsg by remember { mutableStateOf<String?>(null) }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        lateinit var tts: TextToSpeech
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts.language = Locale.forLanguageTag("id-ID")
            }
        }
        ttsEngine = tts
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) { isListening = false }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onResults(results: Bundle?) {
                isListening = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    viewModel.sendVoiceTurn(selectedRole.id, spoken) { reply ->
                        if (!speakerMuted) {
                            ttsEngine?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "nex_voice")
                        }
                    }
                }
            }
        })
        onDispose {
            speechRecognizer?.destroy()
        }
    }

    val startVoiceCapture: () -> Unit = {
        if (speechRecognizer != null) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            speechRecognizer.startListening(intent)
        } else {
            permissionDeniedMsg = "On-device speech recognizer unavailable; use text turn below."
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            permissionDeniedMsg = null
            startVoiceCapture()
        } else {
            permissionDeniedMsg = "Microphone permission denied. Enable RECORD_AUDIO or type below."
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "voice_pulse")
    val pulseRadius by pulseTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_radius"
    )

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
                Text("Voice Live Studio", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Hands-free Gemini Luau brainstorming & spoken feedback",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = {
                    speakerMuted = !speakerMuted
                    if (speakerMuted) ttsEngine?.stop()
                },
                modifier = Modifier.testTag("voice_speaker_toggle")
            ) {
                Icon(
                    imageVector = if (speakerMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                    contentDescription = if (speakerMuted) "Unmute speaker" else "Mute speaker"
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChatPresetRole.entries.forEach { role ->
                FilterChip(
                    selected = selectedRole == role,
                    onClick = { selectedRole = role },
                    label = { Text(role.label) }
                )
            }
        }

        // Visualizer orb
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(130.dp)) {
                val baseRadius = size.minDimension / 2f
                val activeScale = if (isListening || voiceLoading) pulseRadius else 0.72f
                drawCircle(
                    color = NexCyan.copy(alpha = 0.16f),
                    radius = baseRadius * activeScale
                )
                drawCircle(
                    color = NexCyan,
                    radius = baseRadius * 0.56f,
                    style = Stroke(width = 3.dp.toPx())
                )
            }
            if (voiceLoading) {
                CircularProgressIndicator(modifier = Modifier.size(36.dp))
            } else {
                Icon(
                    imageVector = if (isListening) Icons.Outlined.Mic else Icons.Outlined.MicOff,
                    contentDescription = "Microphone state",
                    tint = NexCyan,
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    if (isListening) {
                        speechRecognizer?.stopListening()
                        isListening = false
                    } else if (hasAudioPermission) {
                        startVoiceCapture()
                    } else {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("voice_mic_button")
            ) {
                Icon(if (isListening) Icons.Outlined.MicOff else Icons.Outlined.Mic, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (isListening) "Stop Mic" else "Speak Now")
            }

            OutlinedButton(
                onClick = { viewModel.saveVoiceTranscriptSnapshot() },
                enabled = transcript.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.CloudUpload, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Save Note")
            }
        }

        if (!permissionDeniedMsg.isNullOrBlank()) {
            Text(permissionDeniedMsg!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        if (!voiceError.isNullOrBlank()) {
            Text(voiceError!!, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }

        // Live transcript
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (transcript.isEmpty()) {
                EmptyStatePanel(
                    title = "Ready for Voice Live",
                    subtitle = "Tap Speak Now or type a quick question below to brainstorm with NexCode AI."
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(transcript) { entry ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (entry.speaker == "You") MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    entry.speaker,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(entry.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        // Optional text turn injection (mirrors web VoiceLivePage)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = manualInput,
                onValueChange = { manualInput = it },
                placeholder = { Text("Inject text turn...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("voice_text_input")
            )
            IconButton(
                onClick = {
                    val text = manualInput
                    manualInput = ""
                    viewModel.sendVoiceTurn(selectedRole.id, text) { reply ->
                        if (!speakerMuted) {
                            ttsEngine?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "nex_voice")
                        }
                    }
                },
                enabled = manualInput.isNotBlank() && !voiceLoading
            ) {
                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send voice text turn")
            }
        }
    }
}
