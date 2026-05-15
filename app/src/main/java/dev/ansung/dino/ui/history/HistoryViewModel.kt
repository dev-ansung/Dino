package dev.ansung.dino.ui.history

import android.app.Application
import android.graphics.BitmapFactory
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.ansung.dino.DinoApplication
import dev.ansung.dino.data.local.entities.FollowUpEntity
import dev.ansung.dino.data.local.entities.FossilEntity
import dev.ansung.dino.data.local.entities.TaskEntity
import dev.ansung.dino.data.local.entities.TaskStatus
import dev.ansung.dino.engine.HistoryMessage
import dev.ansung.dino.engine.NanoEngineImpl
import dev.ansung.dino.util.DinoLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val expertDao = database.expertDao()
    private val followUpDao = database.followUpDao()

    val fossilItems: StateFlow<List<FossilItem>> = combine(
        fossilDao.getAllFossils(),
        taskDao.getAllTasks()
    ) { fossils, tasks ->
        val taskMap = tasks.associateBy { it.id }
        fossils.map { FossilItem(fossil = it, task = taskMap[it.taskId]) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _continuingFossilId = MutableStateFlow<Long?>(null)
    val continuingFossilId: StateFlow<Long?> = _continuingFossilId.asStateFlow()

    // Per-follow-up busy tracking: followUpId being generated/continued
    private val _busyFollowUpId = MutableStateFlow<Long?>(null)
    val busyFollowUpId: StateFlow<Long?> = _busyFollowUpId.asStateFlow()

    fun followUpsForFossil(fossilId: Long) = followUpDao.getFollowUpsForFossil(fossilId)

    fun continueResponse(item: FossilItem) {
        val task = item.task ?: return
        if (_continuingFossilId.value != null) return
        viewModelScope.launch {
            _continuingFossilId.value = item.fossil.id
            try {
                val expert = expertDao.getExpertById(task.expertId) ?: run {
                    DinoLog.e("HistoryVM", "Expert ${task.expertId} not found for continue")
                    return@launch
                }
                val bitmap = BitmapFactory.decodeFile(task.imagePath) ?: run {
                    DinoLog.e("HistoryVM", "Failed to decode image for continue: ${task.imagePath}")
                    return@launch
                }
                DinoLog.i("HistoryVM", "Continuing fossil ${item.fossil.id}")

                // Inject prior response as history then a pending user turn to continue
                val history = listOf(
                    HistoryMessage(assistantResponse = item.fossil.responseContent),
                    HistoryMessage(userTurn = "Please continue.")
                )
                val existingContent = item.fossil.responseContent
                fossilDao.updateTruncated(item.fossil.id, false)
                taskDao.updateTaskStatus(task.id, TaskStatus.PROCESSING)

                val engine = NanoEngineImpl()
                val result = engine.analyze(bitmap, expert.systemPrompt, history) { accumulated ->
                    fossilDao.updateContent(item.fossil.id, existingContent + accumulated)
                }

                fossilDao.updateContent(item.fossil.id, existingContent + result.response)
                fossilDao.updateTruncated(item.fossil.id, result.truncated)
                taskDao.updateTaskStatus(task.id, TaskStatus.COMPLETED)
                DinoLog.i("HistoryVM", "Continue done, truncated=${result.truncated}")
            } catch (e: Exception) {
                DinoLog.e("HistoryVM", "Continue failed: ${e.message}")
                taskDao.updateTaskStatus(task.id, TaskStatus.COMPLETED)
            } finally {
                _continuingFossilId.value = null
            }
        }
    }

    fun askFollowUp(item: FossilItem, question: String, existingFollowUps: List<FollowUpEntity>) {
        val task = item.task ?: return
        if (_busyFollowUpId.value != null) return
        viewModelScope.launch {
            val followUpId = followUpDao.insertFollowUp(
                FollowUpEntity(fossilId = item.fossil.id, question = question)
            )
            _busyFollowUpId.value = followUpId
            runFollowUpInference(item, task, followUpId, existingFollowUps, question)
        }
    }

    fun continueFollowUp(item: FossilItem, followUp: FollowUpEntity, existingFollowUps: List<FollowUpEntity>) {
        val task = item.task ?: return
        if (_busyFollowUpId.value != null) return
        _busyFollowUpId.value = followUp.id
        viewModelScope.launch {
            followUpDao.updateTruncated(followUp.id, false)
            runFollowUpInference(item, task, followUp.id, existingFollowUps, followUp.question, priorAnswer = followUp.answer)
        }
    }

    private suspend fun runFollowUpInference(
        item: FossilItem,
        task: TaskEntity,
        followUpId: Long,
        existingFollowUps: List<FollowUpEntity>,
        question: String,
        priorAnswer: String = ""
    ) {
        try {
            val expert = expertDao.getExpertById(task.expertId) ?: run {
                DinoLog.e("HistoryVM", "Expert not found for follow-up")
                return
            }
            val bitmap = BitmapFactory.decodeFile(task.imagePath) ?: run {
                DinoLog.e("HistoryVM", "Failed to decode image for follow-up")
                return
            }

            // Build history: original image analysis + all prior Q&A pairs + pending user turn
            val history = mutableListOf(HistoryMessage(assistantResponse = item.fossil.responseContent))
            existingFollowUps.filter { it.id != followUpId && it.answer.isNotEmpty() }.forEach { fu ->
                history.add(HistoryMessage(userTurn = fu.question, assistantResponse = fu.answer))
            }
            if (priorAnswer.isNotEmpty()) {
                history.add(HistoryMessage(userTurn = question, assistantResponse = priorAnswer))
                history.add(HistoryMessage(userTurn = "Please continue."))
            } else {
                history.add(HistoryMessage(userTurn = question))
            }

            val existingAnswer = priorAnswer
            val engine = NanoEngineImpl()
            val result = engine.analyze(bitmap, expert.systemPrompt, history,
                onChunk = { accumulated ->
                    followUpDao.updateAnswer(followUpId, existingAnswer + accumulated)
                }
            )
            followUpDao.updateAnswer(followUpId, existingAnswer + result.response)
            followUpDao.updateTruncated(followUpId, result.truncated)
            DinoLog.i("HistoryVM", "Follow-up $followUpId done, truncated=${result.truncated}")
        } catch (e: Exception) {
            DinoLog.e("HistoryVM", "Follow-up failed: ${e.message}")
            followUpDao.updateAnswer(followUpId, "[Error] ${e.message}")
        } finally {
            _busyFollowUpId.value = null
        }
    }

    fun deleteFossil(item: FossilItem) {
        viewModelScope.launch {
            item.task?.imagePath?.let { path ->
                val deleted = File(path).delete()
                DinoLog.i("HistoryVM", "Image deleted ($deleted): $path")
            }
            followUpDao.deleteFollowUpsForFossil(item.fossil.id)
            fossilDao.deleteFossil(item.fossil)
            item.task?.let { taskDao.deleteTask(it) }
            DinoLog.i("HistoryVM", "Fossil ${item.fossil.id} deleted")
        }
    }
}
