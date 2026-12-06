package com.example.ui.components

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object BeepAlertPlayer {
    private val playerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun playLeaveAlertBeep(context: Context) {
        val appContext = context.applicationContext
        playerScope.launch {
            var generator: ToneGenerator? = null
            try {
                val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                val stream = if (audioManager != null &&
                    audioManager.getStreamVolume(AudioManager.STREAM_NOTIFICATION) <= 0
                ) {
                    AudioManager.STREAM_MUSIC
                } else {
                    AudioManager.STREAM_NOTIFICATION
                }
                generator = ToneGenerator(stream, 95)
                generator.startTone(ToneGenerator.TONE_PROP_BEEP2, 420)
                delay(520L)
                generator.startTone(ToneGenerator.TONE_PROP_BEEP, 220)
                delay(320L)
            } catch (t: Throwable) {
                Log.w("BeepAlertPlayer", "Could not play leave notification beep", t)
            } finally {
                try {
                    generator?.release()
                } catch (_: Throwable) {
                }
            }
        }
    }
}
