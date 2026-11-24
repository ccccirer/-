package ru.tlab.tasks

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

class TaskViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = TaskRepository(File(app.filesDir, "tasks.json"))
    private val saveLock = Mutex()

    private val _tasks = MutableStateFlow(repo.load())
    val tasks: StateFlow<List<Task>> = _tasks.asStateFlow()

    private fun change(block: (List<Task>) -> List<Task>) {
        _tasks.update(block)
        viewModelScope.launch(Dispatchers.IO) {
            saveLock.withLock { repo.save(_tasks.value) }
        }
    }

    /** Добавляет задачу или заменяет существующую с тем же id. */
    fun upsert(task: Task) = change { list ->
        if (list.any { it.id == task.id }) list.map { if (it.id == task.id) task else it }
        else list + task
    }

    fun toggle(id: String) = change { list ->
        list.map {
            if (it.id != id) it
            else if (it.done) it.copy(done = false, completedAt = null)
            else it.copy(done = true, completedAt = System.currentTimeMillis())
        }
    }

    fun delete(task: Task) = change { list -> list.filterNot { it.id == task.id } }

    /** Возвращает удалённую задачу (для «Отменить»). */
    fun restore(task: Task) = change { list -> if (list.any { it.id == task.id }) list else list + task }

    fun clearDone() = change { list -> list.filterNot { it.done } }
}
