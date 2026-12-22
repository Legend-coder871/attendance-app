package com.example.attendance.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

// The REST endpoints the app calls.
interface ApiService {

    // GET /api/sync?since=<ISO timestamp> (since = null means "everything").
    @GET("api/sync")
    suspend fun sync(@Query("since") since: String?): SyncResponse

    // POST /api/auth/login -> { token, username, role }
    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    // Centers (writes need an admin token).
    @POST("api/centers")
    suspend fun createCenter(@Body body: CenterInput): CenterDto

    @PUT("api/centers/{id}")
    suspend fun updateCenter(@Path("id") id: String, @Body body: CenterInput): CenterDto

    @DELETE("api/centers/{id}")
    suspend fun deleteCenter(@Path("id") id: String): SuccessResponse

    // People (writes need an admin token).
    @POST("api/people")
    suspend fun createPerson(@Body body: PersonInput): PersonDto

    @PUT("api/people/{id}")
    suspend fun updatePerson(@Path("id") id: String, @Body body: PersonInput): PersonDto

    @DELETE("api/people/{id}")
    suspend fun deletePerson(@Path("id") id: String): SuccessResponse

    // Attendance: save one whole day in a single request (admin only).
    @POST("api/attendance/bulk")
    suspend fun saveAttendance(@Body body: BulkAttendanceRequest): BulkAttendanceResponse
}
