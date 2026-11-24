package ru.tlab.tasks

import org.json.JSONArray
import java.io.File

/** Хранит задачи в JSON-файле во внутренней памяти приложения. */
class TaskRepository(private val file: File) {

    fun load(): List<Task> {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            List(arr.length()) { arr.getJSONObject(it).toTask() }
        } catch (e: Exception) {
            // Файл повреждён: сохраняем копию, чтобы данные не потерялись при следующей записи.
            file.renameTo(File(file.parentFile, file.name + ".broken"))
            emptyList()
        }
    }

    fun save(tasks: List<Task>) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        val json = JSONArray().also { arr -> tasks.forEach { arr.put(it.toJson()) } }.toString()
        tmp.writeText(json)
        if (!tmp.renameTo(file)) {
            file.writeText(json)
            tmp.delete()
        }
    }
}
