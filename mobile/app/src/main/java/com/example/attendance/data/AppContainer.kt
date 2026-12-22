package com.example.attendance.data

import android.content.Context
import android.net.ConnectivityManager
import com.example.attendance.data.local.AppDatabase
import com.example.attendance.data.local.SessionManager
import com.example.attendance.data.local.SyncPreferences
import com.example.attendance.data.remote.ApiConfig
import com.example.attendance.data.remote.ApiService
import com.example.attendance.data.remote.AuthInterceptor
import com.example.attendance.data.repository.AdminRepository
import com.example.attendance.data.repository.SyncRepository
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

// Holds the app's shared objects (database, API, repositories).
// Everything is created once, the first time it is used.
class AppContainer(context: Context) {

    val database: AppDatabase by lazy { AppDatabase.build(context) }

    val syncPreferences: SyncPreferences by lazy { SyncPreferences(context) }

    // Used by SyncViewModel to sync when the network comes back.
    val connectivityManager: ConnectivityManager by lazy {
        context.getSystemService(ConnectivityManager::class.java)
    }

    // Admin session (token + username). The { apiService } lambda is only
    // called inside login(), which keeps the lazy initializers cycle-free.
    val sessionManager: SessionManager by lazy {
        SessionManager(context) { apiService }
    }

    // OkHttp: adds the auth header, logs traffic at BASIC level, gives up
    // after 15 seconds.
    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(AuthInterceptor(sessionManager))
            .addInterceptor(
                HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
            )
            .build()
    }

    // Retrofit client for the REST API.
    val apiService: ApiService by lazy {
        val contentType = "application/json".toMediaType()
        Retrofit.Builder()
            .baseUrl(ApiConfig.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(ApiConfig.json.asConverterFactory(contentType))
            .build()
            .create(ApiService::class.java)
    }

    val syncRepository: SyncRepository by lazy {
        SyncRepository(apiService, database, syncPreferences)
    }

    // Admin writes (centers/people): API first, then sync.
    val adminRepository: AdminRepository by lazy {
        AdminRepository(apiService, syncRepository)
    }
}
