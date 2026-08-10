package com.voiceclock.app

import android.content.*
import android.app.AlarmManager
import android.app.PendingIntent
import android.os.Build
import java.util.*

class VoiceAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val min = calendar.get(Calendar.MINUTE)

        if (hour !in 0..7) {
            val text = "ساعت  و  می‌باشد"
            val serviceIntent = Intent(context, VoiceService::class.java).apply {
                putExtra("text", text)
            }
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val nextIntent = Intent(context, VoiceAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context, 0, nextIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        // تنظیم برای تست: فعلاً بگذار ۵ دقیقه دیگر (برای تست سریع‌تر)
        // بعداً می‌توانی به (2 * 60 * 60 * 1000) برگردانی
        val triggerTime = System.currentTimeMillis() + (5 * 60 * 1000) 
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
            }
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
        }
    }
}
