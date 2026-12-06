package com.danemadsen.atlas.nav

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.atomic.AtomicLong

/**
 * Uses the phone's selected TTS engine (AvaCore in the Varamin setup).
 * Do not bind to a hard-coded package: Android's preferred engine is the
 * engine the user has already tested successfully in system TTS settings.
 */
class TtsSpeaker(context: Context) {
    companion object {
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
            // Let Android connect to the preferred engine selected in system settings.
            val instance = TextToSpeech(context.applicationContext, { status ->
                mainHandler.post {
                    val engine = tts ?: return@post
                    if (status != TextToSpeech.SUCCESS) {
                        Log.e(TAG, "Preferred TTS engine initialization failed (status=$status)")
                        return@post
                    }

                    runCatching {
                        engine.setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                    }.onFailure { Log.e(TAG, "Could not set navigation audio attributes", it) }

                    val voices = runCatching { engine.voices.orEmpty() }
                        .onFailure { Log.e(TAG, "Could not list TTS voices", it) }
                        .getOrDefault(emptySet())
                    val exactVoice = voices.firstOrNull { it.name.equals(PERSIAN_VOICE, ignoreCase = true) }
                    val selected = if (exactVoice != null) {
                        val result = runCatching { engine.setVoice(exactVoice) }
                            .getOrElse {
                                Log.e(TAG, "Could not select AvaCore Persian voice", it)
                                TextToSpeech.ERROR
                            }
                        result == TextToSpeech.SUCCESS
                    } else {
                        false
                    }

                    if (!selected) {
                        // Fallback to the Persian locale exposed by the selected engine.
                        val languageStatus = runCatching {
                            engine.setLanguage(Locale("fa", "IR"))
                        }.getOrElse {
                            Log.e(TAG, "Could not select Persian locale", it)
                            TextToSpeech.LANG_NOT_SUPPORTED
                        }
                        if (languageStatus == TextToSpeech.LANG_MISSING_DATA ||
                            languageStatus == TextToSpeech.LANG_NOT_SUPPORTED) {
                            Log.e(TAG, "Selected TTS engine has no usable Persian voice; voices=${voices.map { it.name }}")
                            return@post
                        }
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
                    Log.i(TAG, "Preferred TTS engine ready; selected voice=${runCatching { engine.voice?.name }.getOrNull()}")
                    pendingText.getAndSet(null)?.let { pending ->
                        if (!muted) speakReady(engine, pending)
                    }
                }
            })
            tts = instance
        } catch (security: SecurityException) {
            Log.e(TAG, "TTS service binding was denied", security)
            tts = null
        } catch (failure: RuntimeException) {
            Log.e(TAG, "TTS engine is unavailable", failure)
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
            engine.speak(text, TextToSpeech.QUEUE_ADD, null, utteranceId)
        }.getOrElse {
            Log.e(TAG, "TTS speak() threw an exception", it)
            TextToSpeech.ERROR
        }
        if (status != TextToSpeech.SUCCESS) {
            Log.e(TAG, "TTS speak() returned error=$status for $utteranceId")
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
