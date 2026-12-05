package com.danemadsen.atlas.nav

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Uses the separately installed, patched AvaCore Persian engine.
 * TTS failure is non-fatal: the on-screen turn banner remains available.
 */
class TtsSpeaker(context: Context) {
    companion object {
        private const val ENGINE_PACKAGE = "com.github.opscalehub.avacore.debug"
        private const val TAG = "TtsSpeaker"
    }

    private val ready = AtomicBoolean(false)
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
                    // Queue this after the constructor assigns tts. Android normally
                    // calls back asynchronously, but this also covers fast OEM engines.
                    mainHandler.post {
                        val engine = tts ?: return@post
                        if (status != TextToSpeech.SUCCESS) {
                            android.util.Log.w(TAG, "AvaCore init failed (status=$status)")
                            return@post
                        }

                        val languageStatus = runCatching {
                            engine.setLanguage(Locale("fa", "IR"))
                        }.getOrElse {
                            android.util.Log.w(TAG, "Could not select Persian voice", it)
                            TextToSpeech.LANG_NOT_SUPPORTED
                        }

                        if (languageStatus < TextToSpeech.LANG_AVAILABLE) {
                            android.util.Log.w(
                                TAG,
                                "AvaCore does not report Persian language support (status=$languageStatus)",
                            )
                            return@post
                        }

                        runCatching { engine.setSpeechRate(0.96f) }
                        runCatching { engine.setPitch(1.0f) }
                        ready.set(true)
                        android.util.Log.i(TAG, "Patched AvaCore Persian voice is ready")
                    }
                },
                ENGINE_PACKAGE,
            )
            tts = instance
        } catch (security: SecurityException) {
            android.util.Log.w(TAG, "AvaCore service binding was denied; navigation continues silently", security)
            tts = null
        } catch (failure: RuntimeException) {
            android.util.Log.w(TAG, "AvaCore engine is unavailable; navigation continues silently", failure)
            tts = null
        }
    }

    val available: Boolean
        get() = ready.get() && tts != null

    fun speak(text: String) {
        if (muted || !ready.get()) return
        val engine = tts ?: return
        val utteranceId = "atlas-nav-${announceSeq++}"
        runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }.onFailure {
            android.util.Log.w(TAG, "Persian navigation announcement failed", it)
        }
    }

    fun shutdown() {
        ready.set(false)
        val engine = tts
        tts = null
        runCatching { engine?.stop() }
        runCatching { engine?.shutdown() }
    }

    private var announceSeq = 0
}
