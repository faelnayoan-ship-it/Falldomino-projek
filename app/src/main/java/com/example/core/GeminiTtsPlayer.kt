package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

private const val TAG = "GeminiTtsPlayer"

class GeminiTtsPlayer(context: Context) {
    private val appContext = context.applicationContext
    private var mediaPlayer: MediaPlayer? = null
    private var fallbackTts: TextToSpeech? = null
    private var ttsReady = false
    private var activeTempFile: File? = null

    init {
        fallbackTts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                fallbackTts?.language = Locale.forLanguageTag("id-ID")
                ttsReady = true
            }
        }
    }

    fun stop() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        runCatching { fallbackTts?.stop() }
        runCatching { activeTempFile?.delete() }
        activeTempFile = null
    }

    fun release() {
        stop()
        runCatching { fallbackTts?.shutdown() }
        fallbackTts = null
    }

    suspend fun playAudioBytes(
        rawBytes: ByteArray,
        mimeType: String,
        speed: Float,
        onComplete: () -> Unit,
        onError: (Throwable) -> Unit
    ) {
        stop()
        val safeSpeed = speed.coerceIn(0.6f, 1.8f)
        try {
            val (playableBytes, ext) = withContext(Dispatchers.Default) {
                preparePlayableAudio(rawBytes, mimeType)
            }
            val tempFile = withContext(Dispatchers.IO) {
                File.createTempFile("nex_tts_", ".$ext", appContext.cacheDir).apply {
                    writeBytes(playableBytes)
                }
            }
            activeTempFile = tempFile

            withContext(Dispatchers.Main) {
                val mp = MediaPlayer()
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                mp.setDataSource(tempFile.absolutePath)
                mp.setOnPreparedListener { player ->
                    runCatching {
                        player.playbackParams = PlaybackParams().setSpeed(safeSpeed)
                    }
                    player.start()
                }
                mp.setOnCompletionListener {
                    stop()
                    onComplete()
                }
                mp.setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "MediaPlayer playback error what=$what extra=$extra")
                    stop()
                    onError(IllegalStateException("Audio playback error ($what)"))
                    true
                }
                mediaPlayer = mp
                mp.prepareAsync()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play Gemini TTS audio", e)
            stop()
            onError(e)
        }
    }

    fun speakFallbackDeviceTts(
        text: String,
        speed: Float,
        onComplete: () -> Unit
    ) {
        stop()
        val tts = fallbackTts
        if (tts == null || !ttsReady) {
            onComplete()
            return
        }
        tts.language = Locale.forLanguageTag("id-ID")
        tts.setSpeechRate(speed.coerceIn(0.6f, 1.8f))
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                onComplete()
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                onComplete()
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                onComplete()
            }
        })
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nex_fallback_tts")
    }

    private fun preparePlayableAudio(rawBytes: ByteArray, mimeType: String): Pair<ByteArray, String> {
        val hasRiffHeader = rawBytes.size >= 4 &&
            rawBytes[0] == 'R'.code.toByte() &&
            rawBytes[1] == 'I'.code.toByte() &&
            rawBytes[2] == 'F'.code.toByte() &&
            rawBytes[3] == 'F'.code.toByte()
        if (hasRiffHeader || mimeType.contains("wav", ignoreCase = true)) {
            return rawBytes to "wav"
        }
        if (mimeType.contains("mpeg", ignoreCase = true) || mimeType.contains("mp3", ignoreCase = true)) {
            return rawBytes to "mp3"
        }
        if (mimeType.contains("ogg", ignoreCase = true)) {
            return rawBytes to "ogg"
        }
        if (mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("aac", ignoreCase = true)) {
            return rawBytes to "m4a"
        }

        // Default: Gemini TTS typically returns linear PCM (audio/L16;rate=24000)
        val sampleRate = Regex("""rate=(\d+)""").find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000
        return wrapPcmAsWav(rawBytes, sampleRate, channels = 1, bitsPerSample = 16) to "wav"
    }

    private fun wrapPcmAsWav(
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val dataSize = pcmData.size
        val chunkSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(chunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM subchunk size
            putShort(1.toShort()) // AudioFormat = 1 (PCM)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        return ByteArrayOutputStream(44 + dataSize).apply {
            write(header)
            write(pcmData)
        }.toByteArray()
    }
}
