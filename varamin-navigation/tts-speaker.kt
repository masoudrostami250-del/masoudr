package com.danemadsen.atlas.nav

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Best-effort platform TTS. An unavailable or restricted TTS engine must
 * never prevent navigation from starting; the navigation banner remains
 * available when speech cannot be initialized.
 */
class TtsSpeaker(context: Context) {
    private val ready = AtomicBoolean(false)
    @Volatile var muted: Boolean = false

    private val tts: TextToSpeech? = try {
        TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready.set(true)
                android.util.Log.i("TtsSpeaker", "TTS engine initialized")
            } else {
                android.util.Log.w(
                    "TtsSpeaker",
                    "TTS initialization failed (status=$status); continuing without voice guidance",
                )
            }
        }
    } catch (security: SecurityException) {
        android.util.Log.w(
            "TtsSpeaker",
            "TTS service binding was denied; continuing without voice guidance",
            security,
        )
        null
    } catch (failure: RuntimeException) {
        android.util.Log.w(
            "TtsSpeaker",
            "TTS engine is unavailable; continuing without voice guidance",
            failure,
        )
        null
    }

    val available: Boolean get() = ready.get() && tts != null

    fun speak(text: String) {
        if (muted || !ready.get()) return
        val engine = tts ?: return
        runCatching { engine.setSpeechRate(1.0f) }
        runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "atlas-nav-$announceSeq")
        }.onFailure {
            android.util.Log.w("TtsSpeaker", "TTS speak failed; navigation continues", it)
        }
        announceSeq++
    }

    fun shutdown() {
        ready.set(false)
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
    }

    private var announceSeq = 0
}
