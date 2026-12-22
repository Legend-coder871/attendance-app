package com.example.attendance.util

import com.example.attendance.data.remote.ApiConfig
import com.example.attendance.data.remote.ErrorDto
import retrofit2.HttpException
import java.io.IOException

// Turns a failed admin call into the message the snackbar should show.
fun adminErrorMessage(e: Throwable): String = when {
    e is IOException -> "Admin changes need an internet connection"

    // The AuthInterceptor already cleared the session for a 401.
    e is HttpException && e.code() == 401 -> "Session expired, log in again"

    // 409 (and other 4xx/5xx): show the server's own message, e.g.
    // A center named "..." already exists.
    e is HttpException -> serverError(e) ?: "Something went wrong"

    else -> "Something went wrong"
}

// API errors are JSON: { "error": "message" }.
private fun serverError(e: HttpException): String? = try {
    val body = e.response()?.errorBody()?.string()
    if (body == null) null else ApiConfig.json.decodeFromString<ErrorDto>(body).error
} catch (ignored: Exception) {
    null
}
