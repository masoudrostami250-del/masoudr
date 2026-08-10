package com.voiceclock.app
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val btn = Button(this).apply { text = "شروع ساعت گویا" }
        setContentView(btn)
        btn.setOnClickListener {
            sendBroadcast(Intent(this, VoiceAlarmReceiver::class.java))
        }
    }
}
