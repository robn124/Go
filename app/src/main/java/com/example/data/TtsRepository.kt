@file:OptIn(PublicPreviewAPI::class)

package com.example.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.example.model.ArabicDialect
import com.example.model.DeliveryTone
import com.example.model.GeneratedAudioResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream

private const val TAG = "TtsRepository"
private const val PRIMARY_TTS_MODEL = "gemini-3.8-flash-tts"
private const val FALLBACK_TTS_MODEL = "gemini-3.8-flash-lite-tts"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class TtsRepository(private val context: Context) {

    private val ai by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
    }

    private fun createTtsModel(
        modelName: String,
        voiceName: String,
    ): GenerativeModel {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.AUDIO)
            speechConfig = SpeechConfig(
                voice = Voice(voiceName),
                languageCode = "ar-XA",
            )
        }
        return ai.generativeModel(
            modelName = modelName,
            generationConfig = config,
        )
    }

    suspend fun synthesizeSpeech(
        text: String,
        voiceName: String,
        dialect: ArabicDialect,
        tone: DeliveryTone,
        onChunkProgress: (current: Int, total: Int) -> Unit,
    ): GeneratedAudioResult = withContext(Dispatchers.IO) {
        val chunks = WavUtils.splitTextIntoChunks(text)
        require(chunks.isNotEmpty()) { "النص فارغ." }

        val primaryModel = createTtsModel(PRIMARY_TTS_MODEL, voiceName)
        val fallbackModel = createTtsModel(FALLBACK_TTS_MODEL, voiceName)
        val combinedStyle = "${dialect.styleHint}. ${tone.styleInstruction}."

        val audioSegments = mutableListOf<ByteArray>()
        chunks.forEachIndexed { index, chunkText ->
            onChunkProgress(index + 1, chunks.size)
            val wavBytes = runWithFallback(primaryModel, fallbackModel) { model ->
                val prompt = content {
                    text(
                        text = chunkText,
                        speechMetadata = SpeechMetadata(style = combinedStyle),
                    )
                }
                val response = model.generateContent(prompt)
                val audioPart = response.candidates
                    .firstOrNull()
                    ?.content
                    ?.parts
                    ?.filterIsInstance<InlineDataPart>()
                    ?.firstOrNull()
                    ?: throw IllegalStateException("لم يُرجع النموذج أي بيانات صوتية.")
                audioPart.inlineData
            }
            audioSegments.add(wavBytes)
        }

        val finalWavBytes = WavUtils.mergeWavFiles(audioSegments)
        val audioDir = File(context.cacheDir, "generated_audio").apply { mkdirs() }
        val outputFile = File(audioDir, "sawt-audio.wav")
        FileOutputStream(outputFile).use { stream ->
            stream.write(finalWavBytes)
        }

        GeneratedAudioResult(
            filePath = outputFile.absolutePath,
            voiceName = voiceName,
            dialectLabel = dialect.label,
            dialectEmoji = dialect.emoji,
            chunksCount = chunks.size,
            charactersCount = text.length,
        )
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary TTS model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary TTS model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    suspend fun saveAudioToDownloads(sourcePath: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFile = File(sourcePath)
            require(sourceFile.exists()) { "الملف الصوتي غير موجود." }
            val fileName = "sawt-audio-${System.currentTimeMillis() / 1000}.wav"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "audio/wav")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Sawt")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("تعذر إنشاء ملف في التنزيلات.")
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        sourceFile.inputStream().use { input -> input.copyTo(out) }
                    } ?: throw IllegalStateException("تعذر فتح مسار الحفظ.")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (e: Exception) {
                    resolver.delete(uri, null, null)
                    throw e
                }
                fileName
            } else {
                val appMusicDir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
                    ?: context.filesDir
                val targetFile = File(appMusicDir, fileName)
                sourceFile.copyTo(targetFile, overwrite = true)
                fileName
            }
        }
    }

    fun getShareUri(filePath: String): Uri {
        val file = File(filePath)
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }
}
