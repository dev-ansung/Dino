package dev.ansung.dino.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.ansung.dino.DinoApplication
import dev.ansung.dino.data.local.dao.FossilWithTask
import dev.ansung.dino.data.local.entities.FollowUpEntity
import dev.ansung.dino.data.local.entities.TaskEntity
import dev.ansung.dino.util.DinoLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

typealias FossilItem = FossilWithTask

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as DinoApplication
    private val database = app.database
    private val fossilDao = database.fossilDao()
    private val taskDao = database.taskDao()
    private val expertDao = database.expertDao()
    private val followUpDao = database.followUpDao()

    val fossilItems: StateFlow<List<FossilItem>> = fossilDao.getAllFossilsWithTask()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _continuingFossilId = MutableStateFlow<Long?>(null)
    val continuingFossilId: StateFlow<Long?> = _continuingFossilId.asStateFlow()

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
                    DinoLog.e(TAG, "Expert ${task.expertId} not found for continue")
                    return@launch
                }
                DinoLog.i(TAG, "Continuing fossil ${item.fossil.id}")
                fossilDao.updateTruncated(item.fossil.id, false)
                val existingContent = item.fossil.responseContent
                val result = app.inferenceRunner.runContinuation(task.imagePath, expert, item.fossil)
                fossilDao.updateContent(item.fossil.id, existingContent + result.response)
                fossilDao.updateTruncated(item.fossil.id, result.truncated)
                DinoLog.i(TAG, "Continue done, truncated=${result.truncated}")
            } catch (e: Exception) {
                DinoLog.e(TAG, "Continue failed: ${e.message}")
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
            runFollowUpInference(task, followUpId, item, existingFollowUps, question)
        }
    }

    fun continueFollowUp(item: FossilItem, followUp: FollowUpEntity, existingFollowUps: List<FollowUpEntity>) {
        val task = item.task ?: return
        if (_busyFollowUpId.value != null) return
        _busyFollowUpId.value = followUp.id
        viewModelScope.launch {
            followUpDao.updateTruncated(followUp.id, false)
            runFollowUpInference(task, followUp.id, item, existingFollowUps, followUp.question, priorAnswer = followUp.answer)
        }
    }

    private suspend fun runFollowUpInference(
        task: TaskEntity,
        followUpId: Long,
        item: FossilItem,
        existingFollowUps: List<FollowUpEntity>,
        question: String,
        priorAnswer: String = ""
    ) {
        try {
            val expert = expertDao.getExpertById(task.expertId) ?: run {
                DinoLog.e(TAG, "Expert not found for follow-up")
                return
            }
            val result = app.inferenceRunner.runFollowUp(
                imagePath = task.imagePath,
                expert = expert,
                fossil = item.fossil,
                followUpId = followUpId,
                question = question,
                priorAnswer = priorAnswer,
                existingFollowUps = existingFollowUps
            )
            followUpDao.updateAnswer(followUpId, priorAnswer + result.response)
            followUpDao.updateTruncated(followUpId, result.truncated)
            DinoLog.i(TAG, "Follow-up $followUpId done, truncated=${result.truncated}")
        } catch (e: Exception) {
            DinoLog.e(TAG, "Follow-up failed: ${e.message}")
            followUpDao.updateAnswer(followUpId, "[Error] ${e.message}")
        } finally {
            _busyFollowUpId.value = null
        }
    }

    fun deleteFossil(item: FossilItem) {
        viewModelScope.launch {
            item.task?.imagePath?.let { path ->
                val deleted = File(path).delete()
                DinoLog.i(TAG, "Image deleted ($deleted): $path")
            }
            followUpDao.deleteFollowUpsForFossil(item.fossil.id)
            fossilDao.deleteFossil(item.fossil)
            item.task?.let { taskDao.deleteTask(it) }
            DinoLog.i(TAG, "Fossil ${item.fossil.id} deleted")
        }
    }

    companion object {
        private const val TAG = "HistoryVM"
    }
}
