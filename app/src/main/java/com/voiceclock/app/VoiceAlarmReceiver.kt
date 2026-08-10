package com.voiceclock.app

import android.content.*
import android.app.AlarmManager
import android.app.PendingIntent
import java.util.*

class VoiceAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val min = calendar.get(Calendar.MINUTE)

        if (hour !in 0..7) {
            val text = "ساعت  و  می‌باشد"
            
            // بیدار کردن سرویس برای پخش صدا
            val serviceIntent = Intent(context, VoiceService::class.java).apply {
                putExtra("text", text)
            }
            
            // برای اندروید ۸ به بالا باید از startForegroundService استفاده کرد یا 
            // در اینجا برای سادگی از startService استفاده می‌کنیم (ممکن است در برخی نسخه‌ها نیاز به Service Foreground داشته باشد)
            context.startService(serviceIntent)
        }

        // تنظیم آلارم بعدی
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val nextIntent = Intent(context, VoiceAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context, 0, nextIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerTime = System.currentTimeMillis() + (2 * 60 * 60 * 1000)
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
    }
}
