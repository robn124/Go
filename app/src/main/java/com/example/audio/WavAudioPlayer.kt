package com.example.audio

import android.media.MediaPlayer
import android.media.PlaybackParams
import android.util.Log
import com.example.model.PlayerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "WavAudioPlayer"

class WavAudioPlayer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    fun loadFile(filePath: String, autoPlay: Boolean = false) {
        stopProgressPolling()
        releasePlayer()

        try {
            val currentSpeed = _state.value.playbackSpeed
            val player = MediaPlayer().apply {
                setDataSource(filePath)
                prepare()
                playbackParams = PlaybackParams().setSpeed(currentSpeed)
                setOnCompletionListener {
                    stopProgressPolling()
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            currentPositionMs = 0,
                        )
                    }
                    try {
                        seekTo(0)
                    } catch (_: IllegalStateException) {
                    }
                }
                setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "MediaPlayer error: what=$what extra=$extra")
                    stopProgressPolling()
                    _state.update { it.copy(isPlaying = false) }
                    true
                }
            }
            mediaPlayer = player
            _state.value = PlayerState(
                isReady = true,
                isPlaying = false,
                currentPositionMs = 0,
                durationMs = player.duration.coerceAtLeast(0),
                playbackSpeed = currentSpeed,
            )
            if (autoPlay) {
                play()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load WAV file: $filePath", e)
            _state.value = PlayerState()
        }
    }

    fun togglePlayPause() {
        val player = mediaPlayer ?: return
        if (player.isPlaying) {
            pause()
        } else {
            play()
        }
    }

    fun play() {
        val player = mediaPlayer ?: return
        try {
            player.playbackParams = PlaybackParams().setSpeed(_state.value.playbackSpeed)
            player.start()
            _state.update { it.copy(isPlaying = true) }
            startProgressPolling()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start playback", e)
        }
    }

    fun pause() {
        val player = mediaPlayer ?: return
        try {
            if (player.isPlaying) {
                player.pause()
            }
            stopProgressPolling()
            _state.update {
                it.copy(
                    isPlaying = false,
                    currentPositionMs = player.currentPosition.coerceAtLeast(0),
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to pause playback", e)
        }
    }

    fun seekTo(positionMs: Int) {
        val player = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0, _state.value.durationMs.coerceAtLeast(0))
        try {
            player.seekTo(clamped)
            _state.update { it.copy(currentPositionMs = clamped) }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to seek", e)
        }
    }

    fun cyclePlaybackSpeed() {
        val speeds = listOf(1.0f, 1.25f, 1.5f, 0.75f)
        val current = _state.value.playbackSpeed
        val nextIndex = (speeds.indexOfFirst { it == current } + 1) % speeds.size
        val nextSpeed = speeds[nextIndex]
        _state.update { it.copy(playbackSpeed = nextSpeed) }
        val player = mediaPlayer ?: return
        try {
            if (player.isPlaying) {
                player.playbackParams = PlaybackParams().setSpeed(nextSpeed)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply playback speed", e)
        }
    }

    private fun startProgressPolling() {
        stopProgressPolling()
        progressJob = scope.launch {
            while (true) {
                val player = mediaPlayer
                if (player == null || !player.isPlaying) break
                _state.update {
                    it.copy(
                        currentPositionMs = player.currentPosition.coerceAtLeast(0),
                        durationMs = player.duration.coerceAtLeast(it.durationMs),
                    )
                }
                delay(120L)
            }
        }
    }

    private fun stopProgressPolling() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun releasePlayer() {
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    fun release() {
        stopProgressPolling()
        releasePlayer()
        scope.cancel()
    }
}
