package com.voiceclock.app
import android.content.*
import android.speech.tts.TextToSpeech
import java.util.*

class VoiceAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (h !in 0..7) {
            TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) it.speak("ساعت $h می‌باشد", 0, null, null)
            }
        }
        val am = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val pi = android.app.PendingIntent.getBroadcast(context, 0, Intent(context, VoiceAlarmReceiver::class.java), android.app.PendingIntent.FLAG_IMMUTABLE)
        am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 7200000, pi)
    }
}
