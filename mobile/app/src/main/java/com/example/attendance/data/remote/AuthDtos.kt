package com.example.attendance.data.remote

import kotlinx.serialization.Serializable

// POST /api/auth/login request body.
@Serializable
data class LoginRequest(
    val username: String,
    val password: String
)

// POST /api/auth/login response body.
@Serializable
data class LoginResponse(
    val token: String,
    val username: String,
    val role: String
)
