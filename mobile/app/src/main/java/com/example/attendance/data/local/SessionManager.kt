package com.example.attendance.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.attendance.data.remote.ApiService
import com.example.attendance.data.remote.LoginRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.IOException
import retrofit2.HttpException

// One DataStore file for the session (separate from sync preferences).
private val Context.sessionDataStore by preferencesDataStore(name = "session_preferences")

// Who is logged in (null = viewer mode, no login).
data class Session(
    val token: String,
    val username: String,
    val role: String
)

// Stores the admin session. login() calls the API and saves the token;
// logout() forgets it. apiProvider is only called inside login() to avoid
// a circular dependency in AppContainer.
class SessionManager(
    private val context: Context,
    private val apiProvider: () -> ApiService
) {

    private object Keys {
        val TOKEN = stringPreferencesKey("auth_token")
        val USERNAME = stringPreferencesKey("auth_username")
        val ROLE = stringPreferencesKey("auth_role")
    }

    // Current session, or null when logged out.
    val session: Flow<Session?> = context.sessionDataStore.data.map { prefs ->
        val token = prefs[Keys.TOKEN]
        if (token == null) {
            null
        } else {
            Session(
                token = token,
                username = prefs[Keys.USERNAME].orEmpty(),
                role = prefs[Keys.ROLE].orEmpty()
            )
        }
    }

    // True only for users with the ADMIN role.
    val isAdmin: Flow<Boolean> = session.map { it?.role.equals("ADMIN", ignoreCase = true) }

    // Token read by the OkHttp auth interceptor (null when logged out).
    val token: Flow<String?> = context.sessionDataStore.data.map { it[Keys.TOKEN] }

    // Calls POST /api/auth/login and saves the result.
    suspend fun login(username: String, password: String): Result<Session> {
        return try {
            val response = apiProvider().login(LoginRequest(username, password))
            val newSession = Session(response.token, response.username, response.role)
            context.sessionDataStore.edit {
                it[Keys.TOKEN] = newSession.token
                it[Keys.USERNAME] = newSession.username
                it[Keys.ROLE] = newSession.role
            }
            Result.success(newSession)
        } catch (e: IOException) {
            // No connection, timeout, ...
            Result.failure(e)
        } catch (e: HttpException) {
            // Server said 401 (wrong password) or another 4xx/5xx.
            Result.failure(e)
        }
    }

    // Forgets the session (logout and forced logout on 401).
    suspend fun logout() {
        context.sessionDataStore.edit { it.clear() }
    }
}
