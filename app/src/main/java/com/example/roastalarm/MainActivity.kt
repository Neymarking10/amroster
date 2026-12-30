package com.example.roastalarm

import android.Manifest
import android.app.*
import android.content.*
import android.os.*
import android.view.Gravity
import android.widget.*
import java.util.Calendar

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var picker: TimePicker
    private lateinit var button: Button

    private val refresh = object : Runnable {
        override fun run() {
            val ringing = RoastService.ringing
            picker.visibility = if (ringing) android.view.View.GONE else android.view.View.VISIBLE
            button.visibility = picker.visibility
            if (ringing) status.text = "SHAKE!\n${RoastService.shakes} / 30\n\n${RoastService.line}"
            else if (status.text.startsWith("SHAKE")) status.text = "You're up. Finally."
            handler.postDelayed(this, 200)
        }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        status = TextView(this).apply { textSize = 24f; gravity = Gravity.CENTER; text = "Pick a wake up time" }
        picker = TimePicker(this)
        button = Button(this).apply { text = "Set alarm"; setOnClickListener { schedule() } }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            addView(status); addView(picker); addView(button)
        })
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    private fun schedule() {
        val time = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, picker.hour)
            set(Calendar.MINUTE, picker.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DATE, 1)
        }.timeInMillis
        val fire = PendingIntent.getBroadcast(this, 0, Intent(this, AlarmReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
        val show = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        try {
            getSystemService(AlarmManager::class.java).setAlarmClock(AlarmManager.AlarmClockInfo(time, show), fire)
            status.text = "Alarm set for %02d:%02d".format(picker.hour, picker.minute)
        } catch (_: SecurityException) {
            status.text = "Allow 'Alarms & reminders' for this app in Settings"
        }
    }

    override fun onResume() { super.onResume(); handler.post(refresh) }
    override fun onPause() { super.onPause(); handler.removeCallbacks(refresh) }
}
