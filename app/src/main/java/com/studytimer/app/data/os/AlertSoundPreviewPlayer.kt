package com.studytimer.app.data.os

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.studytimer.app.domain.model.AlertChannelResolver
import com.studytimer.app.domain.model.CompletionSound

/**
 * Plays short, bounded audible previews for built-in completion sounds and user-imported local
 * sounds in Settings. Always stops prior playback before starting a new preview and auto-stops
 * after [MAX_PREVIEW_DURATION_MS] so long audio clips never keep looping.
 */
class AlertSoundPreviewPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var ringtone: Ringtone? = null
    private val autoStopRunnable = Runnable { stop() }

    fun playPreview(
        sound: CompletionSound,
        customSoundFileName: String? = null,
        onError: (String) -> Unit = {},
    ) {
        stop()
        if (sound == CompletionSound.SILENT) return

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        when (sound) {
            CompletionSound.SYSTEM_DEFAULT -> {
                val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                if (defaultUri == null) {
                    onError("No system default notification sound is configured.")
                    return
                }
                val r = runCatching { RingtoneManager.getRingtone(appContext, defaultUri) }.getOrNull()
                if (r == null) {
                    onError("Unable to preview the system notification sound.")
                    return
                }
                runCatching {
                    r.audioAttributes = audioAttributes
                    ringtone = r
                    r.play()
                    mainHandler.postDelayed(autoStopRunnable, MAX_PREVIEW_DURATION_MS)
                }.onFailure {
                    stop()
                    onError("Unable to play system sound preview.")
                }
            }

            CompletionSound.GENTLE_CHIME, CompletionSound.SOFT_BELL -> {
                val uriStr = AlertChannelResolver.bundledSoundUriString(appContext.packageName, sound)
                if (uriStr == null) {
                    onError("Sound resource unavailable.")
                    return
                }
                playWithMediaPlayer(
                    audioAttributes = audioAttributes,
                    configureDataSource = { it.setDataSource(appContext, Uri.parse(uriStr)) },
                    onError = onError,
                )
            }

            CompletionSound.CUSTOM -> {
                val file = CustomSoundStorage.soundFile(appContext, customSoundFileName)
                if (file == null) {
                    onError("No imported sound file available to preview.")
                    return
                }
                playWithMediaPlayer(
                    audioAttributes = audioAttributes,
                    configureDataSource = { it.setDataSource(file.absolutePath) },
                    onError = onError,
                )
            }

            CompletionSound.SILENT -> Unit
        }
    }

    private fun playWithMediaPlayer(
        audioAttributes: AudioAttributes,
        configureDataSource: (MediaPlayer) -> Unit,
        onError: (String) -> Unit,
    ) {
        val player = MediaPlayer()
        try {
            player.setAudioAttributes(audioAttributes)
            configureDataSource(player)
            player.setOnCompletionListener { stop() }
            player.setOnErrorListener { _, _, _ ->
                stop()
                true
            }
            player.prepare()
            mediaPlayer = player
            player.start()
            mainHandler.postDelayed(autoStopRunnable, MAX_PREVIEW_DURATION_MS)
        } catch (t: Throwable) {
            runCatching { player.release() }
            stop()
            onError(t.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to preview sound.")
        }
    }

    fun stop() {
        mainHandler.removeCallbacks(autoStopRunnable)
        ringtone?.let { r ->
            runCatching { if (r.isPlaying) r.stop() }
        }
        ringtone = null
        mediaPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        mediaPlayer = null
    }

    companion object {
        private const val MAX_PREVIEW_DURATION_MS = 4_000L
    }
}
