package com.example.data.repository

import com.example.data.local.*
import kotlinx.coroutines.flow.Flow

interface TodoRepository {
    val allTodoTasks: Flow<List<TodoTask>>
    val allTodoProjects: Flow<List<TodoProject>>
    val allTodoLabels: Flow<List<TodoLabel>>
    val allCalendars: Flow<List<TodoCalendar>>

    suspend fun getTodoTask(id: String): TodoTask?
    suspend fun insertTodoTask(task: TodoTask)
    suspend fun updateTodoTask(task: TodoTask)
    suspend fun deleteTodoTask(task: TodoTask)

    suspend fun getTodoProject(id: Int): TodoProject?
    suspend fun insertTodoProject(project: TodoProject): Long
    suspend fun deleteTodoProject(project: TodoProject)

    suspend fun getTodoLabel(id: Int): TodoLabel?
    suspend fun insertTodoLabel(label: TodoLabel): Long
    suspend fun deleteTodoLabel(label: TodoLabel)

    suspend fun getLabelsForTask(taskId: String): List<TodoLabel>
    suspend fun associateTaskWithLabel(taskId: String, labelId: Int)

    suspend fun getCalendar(id: Int): TodoCalendar?
    suspend fun insertCalendar(calendar: TodoCalendar): Long
    suspend fun deleteCalendar(calendar: TodoCalendar)
}
