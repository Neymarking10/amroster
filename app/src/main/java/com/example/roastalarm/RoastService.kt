package com.example.roastalarm

import android.app.*
import android.content.*
import android.hardware.*
import android.media.*
import android.os.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlin.math.sqrt

class RoastService : Service(), SensorEventListener {
    companion object {
        var ringing = false
        var shakes = 0
        var line = ""
    }

    private val handler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ringtone: Ringtone? = null
    private var wake: PowerManager.WakeLock? = null
    private var deck = ROASTS.shuffled()
    private var next = 0
    private var lastShake = 0L
    private val alarmAudio = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (ringing) return START_NOT_STICKY
        ringing = true
        shakes = 0
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("alarm", "Alarm", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        startForeground(1, Notification.Builder(this, "alarm")
            .setContentTitle("WAKE UP").setContentText("Shake 30 times to stop")
            .setSmallIcon(R.drawable.icon).setContentIntent(open)
            .setFullScreenIntent(open, true).setCategory(Notification.CATEGORY_ALARM).build())

        wake = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "roast:alarm").apply { acquire(10 * 60 * 1000L) }
        val sensors = getSystemService(SensorManager::class.java)
        sensors.registerListener(this, sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), SensorManager.SENSOR_DELAY_GAME)

        tts = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) {
                tts?.setAudioAttributes(alarmAudio)
                tts?.setPitch(0.8f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { handler.postDelayed({ roast() }, 2000) }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) { handler.post { beep() } }
                })
                roast()
            } else beep()
        }
        handler.postDelayed({ stopSelf() }, 10 * 60 * 1000L) // safety cut-off
        return START_NOT_STICKY
    }

    private fun roast() {
        if (!ringing) return
        if (next == deck.size) { deck = ROASTS.shuffled(); next = 0 }
        line = deck[next++]
        tts?.speak(line, TextToSpeech.QUEUE_FLUSH, null, "roast")
    }

    private fun beep() {
        ringtone = RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
        ringtone?.audioAttributes = alarmAudio
        ringtone?.play()
    }

    override fun onSensorChanged(e: SensorEvent) {
        val (x, y, z) = e.values
        val g = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
        val now = SystemClock.elapsedRealtime()
        if (g > 2.2f && now - lastShake > 300) {
            lastShake = now
            if (++shakes >= 30) stopSelf()
        }
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    override fun onDestroy() {
        ringing = false
        handler.removeCallbacksAndMessages(null)
        getSystemService(SensorManager::class.java).unregisterListener(this)
        tts?.shutdown()
        ringtone?.stop()
        if (wake?.isHeld == true) wake?.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
