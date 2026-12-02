package com.clap2esp.app.alarm

import com.clap2esp.app.network.HttpUrlBuilder

object AlarmUrl {
    fun build(addressInput: String, commandInput: String): String =
        HttpUrlBuilder.build(addressInput, commandInput)
}
