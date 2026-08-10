package com.voiceclock.app
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import android.content.Intent

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val btn = Button(this).apply { text = "فعال‌سازی ساعت گویا" }
        setContentView(btn)
        btn.setOnClickListener { sendBroadcast(Intent(this, VoiceAlarmReceiver::class.java)) }
    }
}
