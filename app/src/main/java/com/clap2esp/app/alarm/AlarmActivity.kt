
package com.clap2esp.app.alarm

import android.app.AlarmManager
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.HorizontalScrollView
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.clap2esp.app.settings.SettingsRepository
import java.util.Calendar
import java.util.Locale

class AlarmActivity : AppCompatActivity() {
    private lateinit var repository: AlarmRepository
    private lateinit var scheduler: AlarmScheduler
    private lateinit var listContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = AlarmRepository(this)
        scheduler = AlarmScheduler(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 20)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        header.addView(Button(this).apply {
            text = "←"
            setOnClickListener { finish() }
        })

        header.addView(TextView(this).apply {
            text = "Alarms"
            textSize = 25f
            setPadding(16, 0, 0, 0)
        })

        root.addView(header)

        root.addView(TextView(this).apply {
            text = "At the scheduled time, Clap2ESP sends an HTTP GET request to your ESP32."
            textSize = 14f
            setPadding(0, 16, 0, 12)
        })

        val addButton = Button(this).apply {
            text = "+ Add alarm"
            setOnClickListener { showAlarmEditor(null) }
        }

        root.addView(addButton)

        val scroll = ScrollView(this)
        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(listContainer)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        setContentView(root)
        renderAlarms()
    }

    override fun onResume() {
        super.onResume()
        if (::scheduler.isInitialized) scheduler.scheduleAll()
        if (::listContainer.isInitialized) renderAlarms()
    }

    private fun renderAlarms() {
        listContainer.removeAllViews()

        val alarms = repository.load()
            .sortedWith(compareBy<AlarmItem> { it.hour }.thenBy { it.minute })

        if (alarms.isEmpty()) {
            listContainer.addView(TextView(this).apply {
                text = "No alarms yet."
                textSize = 16f
                setPadding(0, 28, 0, 0)
            })
            return
        }

        alarms.forEach { alarm ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(14, 12, 14, 12)

                val params = LinearLayout.LayoutParams(-1, -2)
                params.topMargin = 12
                layoutParams = params

                setBackgroundResource(android.R.drawable.dialog_holo_light_frame)
            }

            val top = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            top.addView(TextView(this).apply {
                text = String.format(
                    Locale.getDefault(),
                    "%02d:%02d",
                    alarm.hour,
                    alarm.minute
                )
                textSize = 27f
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })

            top.addView(Switch(this).apply {
                isChecked = alarm.enabled
                setOnCheckedChangeListener { _, checked ->
                    updateAlarm(alarm.copy(enabled = checked))
                }
            })

            card.addView(top)

            val dayText = if (alarm.days.isEmpty()) {
                "Once"
            } else {
                alarm.days.sorted().joinToString(" · ") {
                    when (it) {
                        Calendar.MONDAY -> "Mon"
                        Calendar.TUESDAY -> "Tue"
                        Calendar.WEDNESDAY -> "Wed"
                        Calendar.THURSDAY -> "Thu"
                        Calendar.FRIDAY -> "Fri"
                        Calendar.SATURDAY -> "Sat"
                        else -> "Sun"
                    }
                }
            }

            card.addView(TextView(this).apply {
                text = dayText
                textSize = 14f
            })

            card.addView(TextView(this).apply {
                text = "${alarm.address}${normalizePath(alarm.command)}"
                textSize = 13f
                setPadding(0, 4, 0, 0)
            })

            val actions = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END
            }

            actions.addView(Button(this).apply {
                text = "Edit"
                setOnClickListener { showAlarmEditor(alarm) }
            })

            actions.addView(Button(this).apply {
                text = "Delete"
                setOnClickListener {
                    scheduler.cancel(alarm.id)
                    repository.save(
                        repository.load().filterNot { it.id == alarm.id }
                    )
                    renderAlarms()
                }
            })

            card.addView(actions)
            listContainer.addView(card)
        }
    }

    private fun showAlarmEditor(existing: AlarmItem?) {
        var selectedHour = existing?.hour ?: 7
        var selectedMinute = existing?.minute ?: 0

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 8, 22, 0)
        }

        val timeButton = Button(this).apply {
            text = String.format(
                Locale.getDefault(),
                "%02d:%02d",
                selectedHour,
                selectedMinute
            )

            setOnClickListener {
                TimePickerDialog(
                    this@AlarmActivity,
                    { _, hour, minute ->
                        selectedHour = hour
                        selectedMinute = minute

                        text = String.format(
                            Locale.getDefault(),
                            "%02d:%02d",
                            hour,
                            minute
                        )
                    },
                    selectedHour,
                    selectedMinute,
                    true
                ).show()
            }
        }

        content.addView(TextView(this).apply {
            text = "Time"
            textSize = 14f
        })

        content.addView(timeButton)

        content.addView(TextView(this).apply {
            text = "Repeat (leave all unchecked for a one-time alarm)"
            setPadding(0, 12, 0, 4)
        })

        val dayChecks = linkedMapOf<Int, CheckBox>()

        val dayRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val dayLabels = listOf(
            Calendar.MONDAY to "M",
            Calendar.TUESDAY to "T",
            Calendar.WEDNESDAY to "W",
            Calendar.THURSDAY to "T",
            Calendar.FRIDAY to "F",
            Calendar.SATURDAY to "S",
            Calendar.SUNDAY to "S"
        )

        dayLabels.forEach { (day, label) ->
            val check = CheckBox(this).apply {
                text = label
                isChecked = existing?.days?.contains(day) == true
            }

            dayChecks[day] = check
            dayRow.addView(check)
        }

        val dayScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(dayRow)
        }

        content.addView(dayScroll)

        val savedEspAddress = SettingsRepository(this).load().espAddress

        val addressEdit = EditText(this).apply {
            hint = "ESP32 IP address (e.g. 192.168.0.240)"
            isSingleLine = true
            setText(existing?.address ?: savedEspAddress)
        }

        content.addView(addressEdit)

        val commandEdit = EditText(this).apply {
            hint = "Command path (e.g. /on)"
            isSingleLine = true
            setText(existing?.command ?: "/toggle")
        }

        content.addView(commandEdit)

        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "New alarm" else "Edit alarm")
            .setView(content)
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Test request", null)
            .setPositiveButton("Save", null)
            .create()
            .also { dialog ->

                dialog.setOnShowListener {

                    dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                        .setOnClickListener {

                            val testAddress =
                                normalizeAddress(addressEdit.text.toString())

                            val testCommand =
                                normalizePath(commandEdit.text.toString())

                            val testUrl = try {
                                AlarmUrl.build(testAddress, testCommand)
                            } catch (e: Exception) {
                                Toast.makeText(
                                    this,
                                    e.message ?: "Invalid address or command",
                                    Toast.LENGTH_LONG
                                ).show()
                                return@setOnClickListener
                            }

                            Thread {
                                val success = try {
                                    val connection =
                                        java.net.URL(testUrl).openConnection()
                                            as java.net.HttpURLConnection

                                    try {
                                        connection.requestMethod = "GET"
                                        connection.connectTimeout = 3000
                                        connection.readTimeout = 3000
                                        connection.responseCode in 200..299
                                    } finally {
                                        connection.disconnect()
                                    }
                                } catch (_: Exception) {
                                    false
                                }

                                runOnUiThread {
                                    Toast.makeText(
                                        this,
                                        if (success) {
                                            "HTTP request successful"
                                        } else {
                                            "HTTP request failed"
                                        },
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }.start()
                        }

                    dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener {

                            val address =
                                normalizeAddress(addressEdit.text.toString())

                            val command =
                                normalizePath(commandEdit.text.toString())

                            try {
                                AlarmUrl.build(address, command)
                            } catch (e: Exception) {
                                Toast.makeText(
                                    this,
                                    e.message ?: "Invalid address or command",
                                    Toast.LENGTH_LONG
                                ).show()
                                return@setOnClickListener
                            }

                            val item = AlarmItem(
                                id = existing?.id ?: System.currentTimeMillis(),
                                hour = selectedHour,
                                minute = selectedMinute,
                                days = dayChecks.filterValues {
                                    it.isChecked
                                }.keys,
                                address = address,
                                command = command,
                                enabled = existing?.enabled ?: true
                            )

                            val updated = repository.load()
                                .filterNot { it.id == item.id } + item

                            repository.save(updated)
                            scheduler.schedule(item)
                            ensureExactAlarmPermissionIfNeeded()
                            renderAlarms()
                            dialog.dismiss()
                        }
                }

                dialog.show()
            }
    }

    private fun updateAlarm(item: AlarmItem) {
        repository.save(
            repository.load().map {
                if (it.id == item.id) item else it
            }
        )

        if (item.enabled) {
            scheduler.schedule(item)
        } else {
            scheduler.cancel(item.id)
        }

        renderAlarms()
    }

    private fun ensureExactAlarmPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(ALARM_SERVICE) as AlarmManager

            if (!manager.canScheduleExactAlarms()) {
                Toast.makeText(
                    this,
                    "Allow exact alarms for on-time delivery.",
                    Toast.LENGTH_LONG
                ).show()

                try {
                    startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                            data = Uri.parse("package:$packageName")
                        }
                    )
                } catch (_: Exception) {
                    // Inexact alarm fallback remains scheduled.
                }
            }
        }
    }

    private fun normalizeAddress(value: String): String =
        value.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .trim()
            .trimEnd('/')

    private fun normalizePath(value: String): String =
        "/" + value.trim().trimStart('/')
}
