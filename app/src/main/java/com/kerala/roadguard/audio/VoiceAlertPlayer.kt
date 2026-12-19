package com.kerala.roadguard.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.util.Log
import com.kerala.roadguard.R
import java.util.concurrent.atomic.AtomicInteger

/**
 * Pure, JVM-testable selector mapping camera events to real ElevenLabs clips
 * located in app/src/main/res/raw/.
 */
class VoiceClipSelector(
    private val alertPoolResIds: List<Int>,
    private val aiCameraSpecificResId: Int? = null,
    private val clearedResId: Int? = null
) {
    private val nextIndex = AtomicInteger(0)

    fun selectAlertClipResId(cameraType: String): Int? {
        if (cameraType == "AI_CAMERA" && aiCameraSpecificResId != null) {
            return aiCameraSpecificResId
        }
        if (alertPoolResIds.isEmpty()) return null
        val index = Math.floorMod(nextIndex.getAndIncrement(), alertPoolResIds.size)
        return alertPoolResIds[index]
    }

    fun selectClearedClipResId(): Int? = clearedResId

    fun selectPreviewClipResId(): Int? {
        if (alertPoolResIds.isEmpty()) return aiCameraSpecificResId
        val index = Math.floorMod(nextIndex.getAndIncrement(), alertPoolResIds.size)
        return alertPoolResIds[index]
    }
}

/**
 * Plays pre-loaded ElevenLabs .mp3 voice clips with navigation-guidance
 * transient audio ducking so Google Maps / music duck cleanly and resume.
 */
class VoiceAlertPlayer(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    // Exact mapping to every existing real ElevenLabs MP3 clip in app/src/main/res/raw/
    val alertPoolResIds: List<Int> = listOf(
        R.raw.camera_ahead,
        R.raw.camera_ahead_2,
        R.raw.camera_ahead_3,
        R.raw.camera_ahead_4,
        R.raw.camera_ahead_5,
        R.raw.camera_ahead_6
    )

    // Dynamically resolved optional clips (used automatically if added to res/raw later).
    private val aiCameraSpecificResId: Int? = resolveOptionalRaw("ai_camera_ahead")
    private val clearedResId: Int? = resolveOptionalRaw("camera_cleared")

    private val selector = VoiceClipSelector(
        alertPoolResIds = alertPoolResIds,
        aiCameraSpecificResId = aiCameraSpecificResId,
        clearedResId = clearedResId
    )

    private var activePlayer: MediaPlayer? = null
    private var activeFocusRequest: AudioFocusRequest? = null
    private val lock = Any()

    fun playCameraAlert(cameraType: String) {
        val resId = selector.selectAlertClipResId(cameraType) ?: return
        playRawClip(resId)
    }

    fun playCameraCleared() {
        val resId = selector.selectClearedClipResId() ?: return
        playRawClip(resId)
    }

    /**
     * Cycles through the real ElevenLabs alert clips so Settings can audition
     * voice playback and audio ducking at any time.
     */
    fun previewVoice() {
        val resId = selector.selectPreviewClipResId() ?: return
        playRawClip(resId)
    }

    fun stopAndRelease() {
        synchronized(lock) {
            releaseCurrentLocked()
        }
    }

    private fun playRawClip(resId: Int) {
        synchronized(lock) {
            releaseCurrentLocked()

            val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(audioAttributes)
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener { change ->
                    if (change == AudioManager.AUDIOFOCUS_LOSS ||
                        change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                    ) {
                        stopAndRelease()
                    }
                }
                .build()

            val focusResult = audioManager.requestAudioFocus(focusRequest)
            if (focusResult != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                Log.w(TAG, "Audio focus not granted for clip resId=$resId (result=$focusResult)")
                return
            }

            try {
                val afd = appContext.resources.openRawResourceFd(resId)
                val player = MediaPlayer().apply {
                    setAudioAttributes(audioAttributes)
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                    setOnCompletionListener {
                        synchronized(lock) {
                            releaseCurrentLocked()
                        }
                    }
                    setOnErrorListener { _, what, extra ->
                        Log.e(TAG, "MediaPlayer error what=$what extra=$extra resId=$resId")
                        synchronized(lock) {
                            releaseCurrentLocked()
                        }
                        true
                    }
                    prepare()
                    start()
                }
                activeFocusRequest = focusRequest
                activePlayer = player
            } catch (t: Throwable) {
                Log.e(TAG, "Failed playing voice clip resId=$resId", t)
                audioManager.abandonAudioFocusRequest(focusRequest)
                activeFocusRequest = null
                activePlayer = null
            }
        }
    }

    private fun releaseCurrentLocked() {
        activePlayer?.let { player ->
            try {
                if (player.isPlaying) {
                    player.stop()
                }
            } catch (_: IllegalStateException) {
                // Player may already be stopped/unprepared.
            } finally {
                player.release()
            }
        }
        activePlayer = null

        activeFocusRequest?.let { request ->
            audioManager.abandonAudioFocusRequest(request)
        }
        activeFocusRequest = null
    }

    private fun resolveOptionalRaw(entryName: String): Int? {
        val id = appContext.resources.getIdentifier(entryName, "raw", appContext.packageName)
        return id.takeIf { it != 0 }
    }

    companion object {
        private const val TAG = "VoiceAlertPlayer"
    }
}
