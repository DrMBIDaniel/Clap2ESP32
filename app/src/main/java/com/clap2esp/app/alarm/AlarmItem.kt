package com.clap2esp.app.alarm

data class AlarmItem(
    val id: Long,
    val hour: Int,
    val minute: Int,
    val days: Set<Int>,
    val address: String,
    val command: String,
    val enabled: Boolean = true
)
