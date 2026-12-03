package com.notevora.notely.core.audio.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.notevora.notely.core.security.vault.VaultCryptoManager
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Background Media3 MediaSessionService for encrypted audio playback with lock-screen
 * and notification media controls.
 */
@AndroidEntryPoint
class NotelyMediaPlaybackService : MediaSessionService() {

    @Inject
    lateinit var vaultCryptoManager: VaultCryptoManager

    private var mediaSession: MediaSession? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val audioDir = File(filesDir, "vault_audio")
        val attachmentsDir = File(filesDir, "vault_attachments")
        val dataSourceFactory = EncryptedAudioDataSource.Factory(vaultCryptoManager) { uri ->
            val fileName = uri.lastPathSegment ?: uri.toString()
            if (uri.host == "vault_attachments") {
                File(attachmentsDir, fileName)
            } else {
                File(audioDir, fileName)
            }
        }
        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }
}

data class AudioPlaybackState(
    val recordingId: String? = null,
    val title: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
)

@Singleton
class AudioPlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var controller: MediaController? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private fun ensureController(onReady: (MediaController) -> Unit) {
        controller?.let {
            onReady(it)
            return
        }
        val token = SessionToken(context, ComponentName(context, NotelyMediaPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            runCatching {
                val ctrl = future.get()
                controller = ctrl
                attachListener(ctrl)
                onReady(ctrl)
            }
        }, MoreExecutors.directExecutor())
    }

    private fun attachListener(ctrl: MediaController) {
        ctrl.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) startProgressPolling(ctrl) else progressJob?.cancel()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val dur = ctrl.duration.takeIf { it != C.TIME_UNSET } ?: _state.value.durationMs
                _state.update { it.copy(durationMs = dur, positionMs = ctrl.currentPosition.coerceAtLeast(0L)) }
            }
        })
    }

    private fun startProgressPolling(ctrl: MediaController) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive && ctrl.isPlaying) {
                val dur = ctrl.duration.takeIf { it != C.TIME_UNSET } ?: _state.value.durationMs
                _state.update {
                    it.copy(
                        positionMs = ctrl.currentPosition.coerceAtLeast(0L),
                        durationMs = dur,
                    )
                }
                delay(120L)
            }
        }
    }

    fun playRecording(
        recordingId: String,
        encryptedFileName: String,
        title: String,
        knownDurationMs: Long,
        hideSensitiveMetadata: Boolean = true,
        vaultFolder: String = "vault_audio",
    ) {
        ensureController { ctrl ->
            val currentId = _state.value.recordingId
            if (currentId == recordingId && ctrl.mediaItemCount > 0) {
                if (!ctrl.isPlaying) ctrl.play()
                return@ensureController
            }
            val uri = Uri.parse("notely://$vaultFolder/$encryptedFileName")
            val displayTitle = if (hideSensitiveMetadata) "Encrypted Voice Note" else title
            val item = MediaItem.Builder()
                .setMediaId(recordingId)
                .setUri(uri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(displayTitle)
                        .setArtist("Notevora")
                        .build(),
                )
                .build()
            ctrl.setMediaItem(item)
            ctrl.prepare()
            ctrl.play()
            _state.value = AudioPlaybackState(
                recordingId = recordingId,
                title = title,
                isPlaying = true,
                positionMs = 0L,
                durationMs = knownDurationMs,
                speed = _state.value.speed,
            )
        }
    }

    @OptIn(UnstableApi::class)
    fun buildEncryptedVideoPlayer(
        encryptedFileName: String,
        vaultCryptoManager: VaultCryptoManager,
    ): ExoPlayer {
        val attachmentsDir = File(context.filesDir, "vault_attachments")
        val audioDir = File(context.filesDir, "vault_audio")
        val factory = EncryptedAudioDataSource.Factory(vaultCryptoManager) { uri ->
            val name = uri.lastPathSegment ?: uri.toString()
            if (uri.host == "vault_attachments") File(attachmentsDir, name) else File(audioDir, name)
        }
        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(factory))
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(Uri.parse("notely://vault_attachments/$encryptedFileName")))
                prepare()
                playWhenReady = true
            }
    }

    fun togglePlayPause() {
        ensureController { ctrl ->
            if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
        }
    }

    fun pause() {
        controller?.pause()
    }

    fun seekTo(positionMs: Long) {
        ensureController { ctrl ->
            val clamped = positionMs.coerceAtLeast(0L)
            ctrl.seekTo(clamped)
            _state.update { it.copy(positionMs = clamped) }
        }
    }

    fun skipBy(deltaMs: Long) {
        ensureController { ctrl ->
            val target = (ctrl.currentPosition + deltaMs).coerceAtLeast(0L)
            ctrl.seekTo(target)
            _state.update { it.copy(positionMs = target) }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        ensureController { ctrl ->
            ctrl.playbackParameters = PlaybackParameters(clamped)
            _state.update { it.copy(speed = clamped) }
        }
    }

    fun stopAndRelease() {
        progressJob?.cancel()
        controller?.stop()
        controller?.clearMediaItems()
        _state.value = AudioPlaybackState()
    }
}
