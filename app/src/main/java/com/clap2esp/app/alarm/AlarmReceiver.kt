package com.clap2esp.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.net.HttpURLConnection
import java.net.URL

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val id = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
        if (id < 0L) return

        val pendingResult = goAsync()
        Thread {
            try {
                val repository = AlarmRepository(context)
                val alarm = repository.load().firstOrNull { it.id == id && it.enabled }
                    ?: return@Thread

                // Schedule the next occurrence before making the network request.
                if (alarm.days.isNotEmpty()) {
                    AlarmScheduler(context).schedule(alarm)
                } else {
                    repository.save(repository.load().map {
                        if (it.id == id) it.copy(enabled = false) else it
                    })
                }

                val requestUrl = AlarmUrl.build(alarm.address, alarm.command)
                val connection = URL(requestUrl).openConnection() as HttpURLConnection
                try {
                    connection.requestMethod = "GET"
                    connection.connectTimeout = 5000
                    connection.readTimeout = 5000
                    connection.instanceFollowRedirects = true
                    connection.responseCode
                } finally {
                    connection.disconnect()
                }
            } catch (_: Exception) {
                // The alarm event is consumed; a future retry policy can be added separately.
            } finally {
                pendingResult.finish()
            }
        }.start()
    }

    companion object {
        const val ACTION_FIRE = "com.clap2esp.app.alarm.FIRE"
        const val EXTRA_ALARM_ID = "alarm_id"
    }
}
