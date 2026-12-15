package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.WavAudioPlayer
import com.example.data.PreferencesRepository
import com.example.data.TtsRepository
import com.example.data.UserPreferences
import com.example.model.DeliveryTone
import com.example.model.PlayerState
import com.example.model.TtsCatalog
import com.example.model.TtsUiState
import com.example.model.VoiceGender
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "TtsViewModel"

class TtsViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PreferencesRepository(application.applicationContext)
    private val ttsRepo = TtsRepository(application.applicationContext)
    private val audioPlayer = WavAudioPlayer()

    val userPreferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UserPreferences(),
    )

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private val _genderFilter = MutableStateFlow(VoiceGender.ALL)
    val genderFilter: StateFlow<VoiceGender> = _genderFilter.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _uiState = MutableStateFlow<TtsUiState>(TtsUiState.Idle)
    val uiState: StateFlow<TtsUiState> = _uiState.asStateFlow()

    val playerState: StateFlow<PlayerState> = audioPlayer.state

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    fun completeWelcome() {
        viewModelScope.launch {
            prefsRepo.setHasStarted(true)
        }
    }

    fun updateText(newText: String) {
        _inputText.value = newText.take(TtsCatalog.MAX_CHARACTERS)
        if (_uiState.value is TtsUiState.Error) {
            _uiState.value = TtsUiState.Idle
        }
    }

    fun clearText() {
        _inputText.value = ""
        if (_uiState.value is TtsUiState.Error) {
            _uiState.value = TtsUiState.Idle
        }
    }

    fun fillSampleTextForCurrentDialect() {
        val dialect = TtsCatalog.findDialect(userPreferences.value.selectedDialectCode)
        _inputText.value = dialect.sampleText
        if (_uiState.value is TtsUiState.Error) {
            _uiState.value = TtsUiState.Idle
        }
    }

    fun setSettingsOpen(open: Boolean) {
        _showSettings.value = open
    }

    fun selectDialect(code: String) {
        viewModelScope.launch {
            prefsRepo.setDialectCode(code)
        }
    }

    fun selectVoice(voiceName: String) {
        viewModelScope.launch {
            prefsRepo.setVoiceName(voiceName)
        }
    }

    fun selectTone(tone: DeliveryTone) {
        viewModelScope.launch {
            prefsRepo.setToneId(tone.id)
        }
    }

    fun setGenderFilter(filter: VoiceGender) {
        _genderFilter.value = filter
    }

    fun consumeActionMessage() {
        _actionMessage.value = null
    }

    fun generateSpeech() {
        val trimmed = _inputText.value.trim()
        if (trimmed.isEmpty()) {
            _uiState.value = TtsUiState.Error("اكتب النص الذي تريد تحويله إلى صوت أولاً.")
            return
        }
        if (trimmed.length > TtsCatalog.MAX_CHARACTERS) {
            _uiState.value = TtsUiState.Error("النص أطول من الحد المسموح: 5,000 حرف.")
            return
        }

        val prefs = userPreferences.value
        val dialect = TtsCatalog.findDialect(prefs.selectedDialectCode)
        val tone = TtsCatalog.findTone(prefs.selectedToneId)
        val voice = prefs.selectedVoiceName

        audioPlayer.pause()
        viewModelScope.launch {
            _uiState.value = TtsUiState.Generating(currentChunk = 1, totalChunks = 1)
            try {
                val result = ttsRepo.synthesizeSpeech(
                    text = trimmed,
                    voiceName = voice,
                    dialect = dialect,
                    tone = tone,
                    onChunkProgress = { current, total ->
                        _uiState.value = TtsUiState.Generating(currentChunk = current, totalChunks = total)
                    },
                )
                audioPlayer.loadFile(result.filePath, autoPlay = false)
                val notice = if (result.chunksCount > 1) {
                    "تم تجهيز النص على ${result.chunksCount} مقاطع ودمجها بصوت واحد."
                } else {
                    "تم تجهيز الصوت. اضغط تشغيل للاستماع."
                }
                _uiState.value = TtsUiState.Success(result = result, notice = notice)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Speech synthesis timed out after fallback", e)
                _uiState.value = TtsUiState.Error("انتهت مهلة توليد الصوت. يرجى المحاولة مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Speech synthesis failed", e)
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "تعذر توليد الصوت حالياً. تحقق من الاتصال وحاول مجدداً."
                _uiState.value = TtsUiState.Error(detail)
            }
        }
    }

    fun togglePlayPause() {
        audioPlayer.togglePlayPause()
    }

    fun seekTo(positionMs: Int) {
        audioPlayer.seekTo(positionMs)
    }

    fun cyclePlaybackSpeed() {
        audioPlayer.cyclePlaybackSpeed()
    }

    fun downloadCurrentAudio() {
        val current = (_uiState.value as? TtsUiState.Success)?.result ?: return
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val saveResult = ttsRepo.saveAudioToDownloads(current.filePath)
            _isSaving.value = false
            saveResult
                .onSuccess { fileName ->
                    _actionMessage.value = "تم حفظ الملف الصوتي ($fileName) في مجلد التنزيلات."
                }
                .onFailure { err ->
                    Log.e(TAG, "Failed saving audio to downloads", err)
                    _actionMessage.value = err.localizedMessage ?: "تعذر حفظ الملف الصوتي."
                }
        }
    }

    fun getShareUriForCurrentAudio(): Uri? {
        val current = (_uiState.value as? TtsUiState.Success)?.result ?: return null
        return runCatching { ttsRepo.getShareUri(current.filePath) }.getOrNull()
    }

    override fun onCleared() {
        super.onCleared()
        audioPlayer.release()
    }
}
