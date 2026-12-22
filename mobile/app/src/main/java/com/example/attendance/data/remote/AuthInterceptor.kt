package com.example.attendance.data.remote

import com.example.attendance.data.local.SessionManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

// Adds "Authorization: Bearer <token>" to every request while logged in.
// If the server answers 401 (token expired or invalid), the session is cleared.
class AuthInterceptor(private val sessionManager: SessionManager) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        // Interceptors run on OkHttp's own threads, so blocking briefly is fine.
        val token = runBlocking { sessionManager.token.first() }

        val request = if (token.isNullOrBlank()) {
            chain.request()
        } else {
            chain.request().newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        }

        val response = chain.proceed(request)

        // 401 with a token = rejected token -> log out locally.
        if (response.code == 401 && !token.isNullOrBlank()) {
            runBlocking { sessionManager.logout() }
        }
        return response
    }
}
