package com.workoutlog.app.timer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.annotation.RawRes
import com.workoutlog.app.R

enum class RestSound(val label: String, @RawRes val res: Int?) {
    CHIME("Chime", R.raw.rest_chime),
    DING("Double ding", R.raw.rest_ding),
    BEEPS("Gym beeps", R.raw.rest_beeps),
    MARIMBA("Marimba", R.raw.rest_marimba),
    NONE("None (vibrate only)", null);

    companion object {
        fun from(name: String?) = entries.firstOrNull { it.name == name } ?: CHIME
    }
}

object RestSoundPlayer {
    /** Players still sounding, held so they aren't garbage collected mid-sound. */
    private val playing = mutableSetOf<MediaPlayer>()

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    /**
     * Plays the sound once. Music in your earbuds dips briefly instead of stopping. Stays quiet when
     * the phone is on silent or vibrate unless [force] is set (used for the preview in Settings).
     */
    fun play(context: Context, sound: RestSound, force: Boolean = false) {
        val res = sound.res ?: return
        val audio = context.getSystemService(AudioManager::class.java)
        if (!force && audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes)
            .build()
        val player = MediaPlayer()
        fun done() {
            synchronized(playing) { playing.remove(player) }
            player.release()
            audio.abandonAudioFocusRequest(focus)
        }
        try {
            context.resources.openRawResourceFd(res).use { afd ->
                player.setAudioAttributes(attributes)
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            player.setOnCompletionListener { done() }
            player.setOnErrorListener { _, _, _ -> done(); true }
            player.prepare()
            synchronized(playing) { playing.add(player) }
            audio.requestAudioFocus(focus)
            player.start()
        } catch (e: Exception) {
            done()
        }
    }
}
