package com.example.attendance.data.remote

import kotlinx.serialization.json.Json

// Settings for talking to the REST API.
object ApiConfig {
    // The laptop's LAN address, so a real phone on the same Wi-Fi reaches
    // the Node server. (The Android emulator would use http://10.0.2.2:3000/
    // instead - that is its special alias for the host machine.)
    const val BASE_URL = "http://192.168.0.101:3000/"

    // ignoreUnknownKeys: skip JSON fields we do not know about yet.
    // explicitNulls = false: never write "field": null - the backend rejects
    // null for optional fields (it expects the key to be missing instead).
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }
}
