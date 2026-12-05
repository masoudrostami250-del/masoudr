package com.danemadsen.atlas.nav

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.atomic.AtomicLong

/**
 * Connects Atlas directly to the installed AvaCore offline Persian engine.
 * Selects AvaCore's registered Persian voice by its exact engine voice name.
 */
class TtsSpeaker(context: Context) {
    companion object {
        private const val ENGINE_PACKAGE = "com.github.opscalehub.avacore.debug"
        private const val PERSIAN_VOICE = "fa-ir-ava-goftari"
        private const val TAG = "TtsSpeaker"
    }

    private val ready = AtomicBoolean(false)
    private val pendingText = AtomicReference<String?>(null)
    private val sequence = AtomicLong(0L)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    var muted: Boolean = false

    init {
        try {
            val instance = TextToSpeech(
                context.applicationContext,
                { status ->
                    mainHandler.post {
                        val engine = tts ?: return@post
                        if (status != TextToSpeech.SUCCESS) {
                            Log.e(TAG, "AvaCore TTS initialization failed (status=$status)")
                            return@post
                        }

                        val voice = runCatching {
                            engine.voices?.firstOrNull { it.name == PERSIAN_VOICE }
                        }.getOrNull()
                        if (voice == null) {
                            Log.e(TAG, "AvaCore did not expose Persian voice $PERSIAN_VOICE")
                            return@post
                        }

                        val voiceStatus = runCatching { engine.setVoice(voice) }
                            .getOrElse {
                                Log.e(TAG, "Could not select AvaCore Persian voice", it)
                                TextToSpeech.ERROR
                            }
                        val activeVoice = runCatching { engine.voice?.name }.getOrNull()
                        if (voiceStatus != TextToSpeech.SUCCESS || activeVoice != PERSIAN_VOICE) {
                            Log.e(
                                TAG,
                                "AvaCore setVoice failed (status=$voiceStatus, active=$activeVoice)",
                            )
                            return@post
                        }

                        runCatching { engine.setSpeechRate(0.96f) }
                        runCatching { engine.setPitch(1.0f) }
                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                Log.d(TAG, "Persian announcement started: $utteranceId")
                            }

                            override fun onDone(utteranceId: String?) {
                                Log.d(TAG, "Persian announcement completed: $utteranceId")
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                Log.e(TAG, "Persian announcement failed: $utteranceId")
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                Log.e(TAG, "Persian announcement failed: $utteranceId (code=$errorCode)")
                            }
                        })

                        ready.set(true)
                        Log.i(TAG, "AvaCore Persian voice $PERSIAN_VOICE is ready")
                        pendingText.getAndSet(null)?.let { pending ->
                            if (!muted) speakReady(engine, pending)
                        }
                    }
                },
                ENGINE_PACKAGE,
            )
            tts = instance
        } catch (security: SecurityException) {
            Log.e(TAG, "AvaCore TTS service binding was denied", security)
            tts = null
        } catch (failure: RuntimeException) {
            Log.e(TAG, "AvaCore TTS engine is unavailable", failure)
            tts = null
        }
    }

    val available: Boolean
        get() = ready.get() && tts != null

    fun speak(text: String) {
        if (muted || text.isBlank()) return
        val engine = tts ?: return
        if (!ready.get()) {
            pendingText.set(text)
            return
        }
        mainHandler.post {
            if (!muted && ready.get() && tts === engine) speakReady(engine, text)
        }
    }

    private fun speakReady(engine: TextToSpeech, text: String) {
        val utteranceId = "atlas-nav-${sequence.incrementAndGet()}"
        val status = runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }.getOrElse {
            Log.e(TAG, "AvaCore speak() threw an exception", it)
            TextToSpeech.ERROR
        }
        if (status != TextToSpeech.SUCCESS) {
            Log.e(TAG, "AvaCore speak() returned error=$status for $utteranceId")
        }
    }

    fun shutdown() {
        ready.set(false)
        pendingText.set(null)
        val engine = tts
        tts = null
        runCatching { engine?.stop() }
        runCatching { engine?.shutdown() }
    }
}
