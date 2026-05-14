package dev.ansung.dino.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.ansung.dino.DinoApplication
import dev.ansung.dino.data.local.entities.FossilEntity
import dev.ansung.dino.data.local.entities.TaskEntity
import dev.ansung.dino.util.DinoLog
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class FossilItem(
    val fossil: FossilEntity,
    val task: TaskEntity?
)

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val database = (application as DinoApplication).database
    private val fossilDao = database.fossilDao()
    private val taskDao = database.taskDao()

    val fossilItems: StateFlow<List<FossilItem>> = combine(
        fossilDao.getAllFossils(),
        taskDao.getAllTasks()
    ) { fossils, tasks ->
        val taskMap = tasks.associateBy { it.id }
        fossils.map { FossilItem(fossil = it, task = taskMap[it.taskId]) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun deleteFossil(item: FossilItem) {
        viewModelScope.launch {
            item.task?.imagePath?.let { path ->
                val deleted = File(path).delete()
                DinoLog.i("HistoryVM", "Image deleted ($deleted): $path")
            }
            fossilDao.deleteFossil(item.fossil)
            item.task?.let { taskDao.deleteTask(it) }
            DinoLog.i("HistoryVM", "Fossil ${item.fossil.id} deleted")
        }
    }
}
