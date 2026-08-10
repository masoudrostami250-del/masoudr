package com.voiceclock.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.AlarmManager
import android.app.PendingIntent
import android.speech.tts.TextToSpeech
import java.util.*

class VoiceAlarmReceiver : BroadcastReceiver() {
    
    // تعریف یک متغیر برای جلوگیری از Memory Leak
    private var tts: TextToSpeech? = null

    override fun onReceive(context: Context, intent: Intent) {
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)

        // اگر ساعت بین 0 تا 7 بود (زمان استراحت) چیزی نگو
        if (hour !in 0..7) {
            val min = calendar.get(Calendar.MINUTE)
            val text = "ساعت  و  می‌باشد"

            // ایجاد شیء TTS به روش صحیح
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val result = tts?.setLanguage(Locale("fa"))
                    if (result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "id1")
                    }
                }
            }
        }

        // تنظیم برای تکرار هر ۲ ساعت
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val nextIntent = Intent(context, VoiceAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context, 
            0, 
            nextIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        val triggerTime = System.currentTimeMillis() + (2 * 60 * 60 * 1000)
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
    }
}
