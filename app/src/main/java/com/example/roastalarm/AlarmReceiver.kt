package com.example.roastalarm

import android.content.*

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        context.startForegroundService(Intent(context, RoastService::class.java))
    }
}
