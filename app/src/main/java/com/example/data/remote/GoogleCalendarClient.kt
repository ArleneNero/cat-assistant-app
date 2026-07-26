package com.example.data.remote

import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.DELETE

interface GoogleCalendarApi {
    @POST("calendar/v3/calendars/primary/events")
    suspend fun createEvent(
        @Header("Authorization") authHeader: String,
        @Body event: CalendarEventRequest
    ): CalendarEventResponse

    @DELETE("calendar/v3/calendars/primary/events/{eventId}")
    suspend fun deleteEvent(
        @Header("Authorization") authHeader: String,
        @Path("eventId") eventId: String
    )
}

data class CalendarEventRequest(
    val summary: String,
    val location: String? = null,
    val description: String? = null,
    val start: EventDateTime,
    val end: EventDateTime
)

data class EventDateTime(
    val dateTime: String? = null, // "2026-07-20T15:00:00"
    val date: String? = null,     // "2026-07-20"
    val timeZone: String? = null  // "Asia/Jakarta"
)

data class CalendarEventResponse(
    val id: String,
    val htmlLink: String?
)

object GoogleCalendarClient {
    private val retrofit = Retrofit.Builder()
        .baseUrl("https://www.googleapis.com/")
        .addConverterFactory(MoshiConverterFactory.create())
        .build()

    val api: GoogleCalendarApi = retrofit.create(GoogleCalendarApi::class.java)
}
