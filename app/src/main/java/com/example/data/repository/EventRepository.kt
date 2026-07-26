package com.example.data.repository

import com.example.data.local.*
import kotlinx.coroutines.flow.Flow
import com.example.parser.CalendarQuery

interface EventRepository {
    val allEvents: Flow<List<CatEvent>>
    val allEventReminders: Flow<List<EventReminder>>
    
    suspend fun getEvent(id: String): CatEvent?
    suspend fun insertEvent(event: CatEvent)
    suspend fun updateEvent(event: CatEvent)
    suspend fun deleteEvent(event: CatEvent)
    suspend fun queryEvents(query: CalendarQuery): List<CatEvent>

    suspend fun getRemindersForEvent(eventId: String): List<EventReminder>
    suspend fun insertEventReminder(reminder: EventReminder): Long
    suspend fun clearEventReminders(eventId: String)

    suspend fun getExceptionsForEvent(eventId: String): List<EventException>
    suspend fun insertEventException(exception: EventException): Long
}
