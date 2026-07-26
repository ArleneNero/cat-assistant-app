package com.example.services

import com.example.data.local.CatEvent
import com.example.data.repository.EventRepository
import com.example.parser.CalendarQuery
import com.example.parser.DateRangeResolver
import java.time.Clock

class CalendarQueryService(
    private val repository: EventRepository,
    private val clock: Clock = Clock.system(DateRangeResolver.JAKARTA)
) {
    fun plan(text: String, calendarIds: Set<Int>?): CalendarQuery =
        DateRangeResolver.resolve(text, clock, calendarIds)

    suspend fun query(text: String, calendarIds: Set<Int>?): List<CatEvent> =
        repository.queryEvents(plan(text, calendarIds))
}
