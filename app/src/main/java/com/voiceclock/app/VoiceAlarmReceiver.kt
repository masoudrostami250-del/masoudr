package com.voiceclock.app
import android.content.*
import android.speech.tts.TextToSpeech
import java.util.*

class VoiceAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        
        // اگر ساعت بین 0 تا 7 بود (زمان استراحت) چیزی نگو
        if (hour !in 0..7) {
            val min = calendar.get(Calendar.MINUTE)
            val text = "ساعت $hour و $min می‌باشد"

            TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    it.language = Locale("fa")
                    it.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
                }
            }
        }

        // تنظیم برای تکرار هر ۲ ساعت
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val pendingIntent = android.app.PendingIntent.getBroadcast(
            context, 0, Intent(context, VoiceAlarmReceiver::class.java), 
            android.app.PendingIntent.FLAG_IMMUTABLE
        )
        val triggerTime = System.currentTimeMillis() + (2 * 60 * 60 * 1000)
        alarmManager.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
    }
}
