package com.clap2esp.app.alarm

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class AlarmRepository(context: Context) {
    private val prefs = context.getSharedPreferences("clap2esp_alarms", Context.MODE_PRIVATE)

    fun load(): List<AlarmItem> {
        val raw = prefs.getString("items", "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val daysArray = item.optJSONArray("days") ?: JSONArray()
                val days = (0 until daysArray.length()).map { daysArray.getInt(it) }.toSet()
                AlarmItem(
                    id = item.getLong("id"),
                    hour = item.getInt("hour"),
                    minute = item.getInt("minute"),
                    days = days,
                    address = item.optString("address"),
                    command = item.optString("command"),
                    enabled = item.optBoolean("enabled", true)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(items: List<AlarmItem>) {
        val array = JSONArray()
        items.forEach { alarm ->
            val days = JSONArray()
            alarm.days.sorted().forEach { days.put(it) }
            array.put(JSONObject().apply {
                put("id", alarm.id)
                put("hour", alarm.hour)
                put("minute", alarm.minute)
                put("days", days)
                put("address", alarm.address)
                put("command", alarm.command)
                put("enabled", alarm.enabled)
            })
        }
        prefs.edit().putString("items", array.toString()).apply()
    }
}
