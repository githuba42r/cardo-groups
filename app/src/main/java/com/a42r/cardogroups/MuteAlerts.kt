package com.a42r.cardogroups

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Spoken prompts and the reminder beep for the mute buttons. They play on the phone, so they reach the rider only when
 * the headset is the phone's audio device (phone media); otherwise they come out of the phone's speaker.
 */
class MuteAlerts(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private val pending = ArrayDeque<String>()

    fun speak(text: String) {
        if (!CardoDevices.voicePrompts(context)) return
        val engine = tts
        if (engine != null && ready) {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "mute")
            return
        }
        pending.addLast(text)
        if (engine == null) {
            tts = TextToSpeech(context.applicationContext) { status ->
                val t = tts
                if (status == TextToSpeech.SUCCESS && t != null) {
                    t.language = Locale.getDefault()
                    t.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    ready = true
                    while (pending.isNotEmpty()) t.speak(pending.removeFirst(), TextToSpeech.QUEUE_ADD, null, "mute")
                } else {
                    pending.clear()
                }
            }
        }
    }

    /** One short beep for a muted microphone, two for a muted group. */
    fun beep(group: Boolean) {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 50)
            tone.startTone(if (group) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP, 200)
            // Release once the tone has played.
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ tone.release() }, 600)
        }
    }

    fun shutdown() {
        tts?.shutdown()
        tts = null
        ready = false
    }
}
