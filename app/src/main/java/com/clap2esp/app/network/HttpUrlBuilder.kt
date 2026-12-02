package com.clap2esp.app.network

import java.net.URI

object HttpUrlBuilder {
    fun normalizeAddress(value: String): String {
        return value.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .trim()
            .trimEnd('/')
    }

    fun normalizePath(value: String): String {
        val trimmed = value.trim().trimStart('/')
        return if (trimmed.isEmpty()) "/" else "/$trimmed"
    }

    fun build(addressInput: String, pathInput: String): String {
        val address = normalizeAddress(addressInput)
        require(address.isNotBlank()) { "ESP32 address is empty." }
        val url = "http://$address${normalizePath(pathInput)}"
        val parsed = URI(url)
        require(parsed.host.isNotBlank()) { "Invalid ESP32 address." }
        return url
    }
}
