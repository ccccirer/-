package ru.tlab.tasks

import org.json.JSONObject
import java.util.UUID

object Priority {
    const val LOW = 0
    const val NORMAL = 1
    const val HIGH = 2
}

/** Задача коллеги (или своя). [dueEpochDay] — срок как LocalDate.toEpochDay(). */
data class Task(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val assignee: String = "",
    val note: String = "",
    val dueEpochDay: Long? = null,
    val priority: Int = Priority.NORMAL,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
)

fun Task.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("title", title)
    put("assignee", assignee)
    put("note", note)
    if (dueEpochDay != null) put("due", dueEpochDay)
    put("priority", priority)
    put("done", done)
    put("createdAt", createdAt)
    if (completedAt != null) put("completedAt", completedAt)
}

fun JSONObject.toTask(): Task = Task(
    id = optString("id", UUID.randomUUID().toString()),
    title = optString("title"),
    assignee = optString("assignee"),
    note = optString("note"),
    dueEpochDay = if (has("due")) getLong("due") else null,
    priority = optInt("priority", Priority.NORMAL),
    done = optBoolean("done", false),
    createdAt = optLong("createdAt", System.currentTimeMillis()),
    completedAt = if (has("completedAt")) getLong("completedAt") else null,
)
