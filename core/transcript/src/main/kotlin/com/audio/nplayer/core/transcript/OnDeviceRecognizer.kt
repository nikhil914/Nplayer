package com.audio.nplayer.core.transcript

import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.coroutines.resume

/** Whether this phone can transcribe offline in [TranscriptLanguage.current]. */
sealed interface TranscriptSupport {
    /** Android 12 or older: the recogniser can't take audio from a file. */
    data object NeedsNewerAndroid : TranscriptSupport
    /** No on-device recogniser (e.g. no Google / Samsung speech services). */
    data object NoRecognizer : TranscriptSupport
    /** The recogniser exists but the language pack isn't installed yet. */
    data class NeedsLanguagePack(val language: String) : TranscriptSupport
    data class LanguageUnsupported(val language: String) : TranscriptSupport
    data class Ready(val language: String) : TranscriptSupport
}

object TranscriptLanguage {
    fun current(): String = Locale.getDefault().toLanguageTag()
}

/** Outcome of recognising one chunk. */
sealed interface Recognition {
    data class Text(val text: String) : Recognition
    data class Failed(val error: Int) : Recognition
}

/**
 * Android's on-device speech recogniser, fed audio from the book through a pipe
 * (RecognizerIntent.EXTRA_AUDIO_SOURCE, Android 13+). Nothing is recorded and nothing leaves
 * the phone. Must be created and driven on the main thread.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class OnDeviceRecognizer(private val context: Context, private val language: String) {
    private var recognizer: SpeechRecognizer? = null

    suspend fun recognize(chunk: SpeechChunk, scope: CoroutineScope): Recognition = withContext(Dispatchers.Main) {
        val r = recognizer ?: SpeechRecognizer.createOnDeviceSpeechRecognizer(context).also { recognizer = it }
        val timeout = chunk.durationMs * TIMEOUT_FACTOR + TIMEOUT_SLACK_MS
        withTimeoutOrNull(timeout) { listenOnce(r, chunk, scope) } ?: run {
            r.cancel()
            Recognition.Failed(SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
        }
    }

    fun release() {
        recognizer?.destroy()
        recognizer = null
    }

    private suspend fun listenOnce(r: SpeechRecognizer, chunk: SpeechChunk, scope: CoroutineScope): Recognition =
        suspendCancellableCoroutine { cont ->
            val (read, write) = ParcelFileDescriptor.createPipe().let { it[0] to it[1] }
            r.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle) {
                    val text = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (cont.isActive) cont.resume(Recognition.Text(text))
                    read.close()
                }

                override fun onError(error: Int) {
                    val outcome = if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                        Recognition.Text("") // no speech in this chunk
                    } else {
                        Recognition.Failed(error)
                    }
                    if (cont.isActive) cont.resume(outcome)
                    read.close()
                }

                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            r.startListening(intent(read, chunk.sampleRate))
            // Feed the chunk plus a little silence (so the end of speech is detected), then close.
            scope.launch(Dispatchers.IO) {
                runCatching {
                    FileOutputStream(write.fileDescriptor).use { out ->
                        out.write(chunk.samples.toLittleEndian())
                        out.write(ByteArray(chunk.sampleRate * 2 * TAIL_MS / 1_000))
                    }
                }
                runCatching { write.close() }
            }
            cont.invokeOnCancellation { runCatching { r.cancel() } }
        }

    private fun intent(source: ParcelFileDescriptor, rate: Int) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, source)
        putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
        putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
        putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, rate)
        putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, TAIL_MS.toLong() / 2)
    }

    private fun ShortArray.toLittleEndian(): ByteArray {
        val buffer = ByteBuffer.allocate(size * 2).order(ByteOrder.LITTLE_ENDIAN)
        forEach { buffer.putShort(it) }
        return buffer.array()
    }

    private companion object {
        const val TAIL_MS = 1_200
        const val TIMEOUT_FACTOR = 3
        const val TIMEOUT_SLACK_MS = 10_000L
    }
}

/** Checks the recogniser and the installed / downloadable on-device languages. */
internal object RecognizerSupport {
    suspend fun check(context: Context, language: String): TranscriptSupport = withContext(Dispatchers.Main) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@withContext TranscriptSupport.NeedsNewerAndroid
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) return@withContext TranscriptSupport.NoRecognizer
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        try {
            val support = withTimeoutOrNull(SUPPORT_TIMEOUT_MS) { checkSupport(r, language) } ?: return@withContext TranscriptSupport.NoRecognizer
            TranscriptLanguages.classify(language, support.installedOnDeviceLanguages, support.pendingOnDeviceLanguages + support.supportedOnDeviceLanguages)
        } finally {
            r.destroy()
        }
    }

    /** Asks the system to download the language pack (the system downloads it, not Chapter). */
    suspend fun downloadLanguage(context: Context, language: String) = withContext(Dispatchers.Main) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return@withContext
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        runCatching { r.triggerModelDownload(languageIntent(language)) }
        r.destroy()
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private suspend fun checkSupport(r: SpeechRecognizer, language: String): RecognitionSupport? = suspendCancellableCoroutine { cont ->
        r.checkRecognitionSupport(
            languageIntent(language),
            { it.run() },
            object : RecognitionSupportCallback {
                override fun onSupportResult(recognitionSupport: RecognitionSupport) {
                    if (cont.isActive) cont.resume(recognitionSupport)
                }

                override fun onError(error: Int) {
                    if (cont.isActive) cont.resume(null)
                }
            },
        )
    }

    private fun languageIntent(language: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    }

    private const val SUPPORT_TIMEOUT_MS = 5_000L
}

/** Matches "en-AE" against recogniser languages such as "en-US" (same language counts). */
object TranscriptLanguages {
    fun classify(language: String, installed: List<String>, downloadable: List<String>): TranscriptSupport {
        installed.bestMatch(language)?.let { return TranscriptSupport.Ready(it) }
        downloadable.bestMatch(language)?.let { return TranscriptSupport.NeedsLanguagePack(it) }
        return TranscriptSupport.LanguageUnsupported(language)
    }

    private fun List<String>.bestMatch(language: String): String? {
        val wanted = Locale.forLanguageTag(language)
        return firstOrNull { it.equals(language, ignoreCase = true) }
            ?: firstOrNull { Locale.forLanguageTag(it).language == wanted.language }
    }
}
