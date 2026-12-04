package com.vishalnursery.cashmemo.ui.screens

import com.vishalnursery.cashmemo.domain.model.TodoPriority
import com.vishalnursery.cashmemo.domain.model.TodoTask
import com.vishalnursery.cashmemo.domain.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class NotesClassificationTest {

    @Test
    fun singlePassClassifyTodosMatchesReferenceMultiPassClassification() {
        val todayDay = DateUtils.parseDdMmYyyyEpochDay("26/11/2026")!!
        val todos = listOf(
            TodoTask(id = "overdue_1", title = "Call client", dueDate = "25/11/2026", priority = TodoPriority.HIGH, isDone = false),
            TodoTask(id = "today_1", title = "Pack plants", dueDate = "26/11/2026", isDone = false),
            TodoTask(id = "tomorrow_1", title = "Ship order", dueDate = "27/11/2026", isDone = false),
            TodoTask(id = "upcoming_1", title = "Restock pots", dueDate = "05/12/2026", isDone = false),
            TodoTask(id = "invalid_date", title = "Weird due", dueDate = "soon", isDone = false),
            TodoTask(id = "nodue_1", title = "Clean shed", dueDate = "", isDone = false),
            TodoTask(id = "done_1", title = "Paid supplier", dueDate = "20/11/2026", isDone = true)
        )

        val classified = classifyTodos(todos, todayDay)

        val expectedOverdue = todos.filter { !it.isDone && DateUtils.isOverdue(it.dueDate, todayDay) }
        val expectedToday = todos.filter { !it.isDone && DateUtils.isToday(it.dueDate, todayDay) }
        val expectedTomorrow = todos.filter { !it.isDone && DateUtils.isTomorrow(it.dueDate, todayDay) }
        val expectedUpcoming = todos.filter {
            !it.isDone &&
                it.dueDate.isNotBlank() &&
                !DateUtils.isOverdue(it.dueDate, todayDay) &&
                !DateUtils.isToday(it.dueDate, todayDay) &&
                !DateUtils.isTomorrow(it.dueDate, todayDay)
        }
        val expectedNoDue = todos.filter { !it.isDone && it.dueDate.isBlank() }
        val expectedDone = todos.filter { it.isDone }

        assertEquals(expectedOverdue, classified.overdue)
        assertEquals(expectedToday, classified.today)
        assertEquals(expectedTomorrow, classified.tomorrow)
        assertEquals(expectedUpcoming, classified.upcoming)
        assertEquals(expectedNoDue, classified.noDue)
        assertEquals(expectedDone, classified.done)
        assertEquals(setOf("overdue_1"), classified.overdueIds)
    }
}
