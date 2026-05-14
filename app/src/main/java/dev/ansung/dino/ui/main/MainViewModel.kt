package dev.ansung.dino.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import dev.ansung.dino.DinoApplication
import dev.ansung.dino.data.local.entities.ExpertEntity
import dev.ansung.dino.data.local.entities.FossilEntity
import dev.ansung.dino.data.local.entities.TaskEntity
import dev.ansung.dino.data.local.entities.TaskStatus
import dev.ansung.dino.util.DinoLog
import dev.ansung.dino.worker.ProcessingWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val database = (application as DinoApplication).database
    private val expertDao = database.expertDao()
    private val taskDao = database.taskDao()
    private val fossilDao = database.fossilDao()
    private val workManager = WorkManager.getInstance(application)
    private val TAG = "MainViewModel"

    val experts: StateFlow<List<ExpertEntity>> = expertDao.getAllExperts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedExpertId = MutableStateFlow<Long?>(null)
    val selectedExpertId: StateFlow<Long?> = _selectedExpertId.asStateFlow()

    private val _isCameraEnabled = MutableStateFlow(true)
    val isCameraEnabled: StateFlow<Boolean> = _isCameraEnabled.asStateFlow()

    fun selectExpert(expertId: Long) {
        _selectedExpertId.value = expertId
    }

    fun toggleCamera(enabled: Boolean) {
        _isCameraEnabled.value = enabled
    }

    fun captureImage(imagePath: String) {
        val expertId = _selectedExpertId.value ?: run {
            DinoLog.w(TAG, "captureImage called with no expert selected")
            return
        }
        DinoLog.i(TAG, "Image captured: $imagePath — expertId=$expertId")
        viewModelScope.launch {
            val task = TaskEntity(
                expertId = expertId,
                imagePath = imagePath,
                status = TaskStatus.PENDING
            )
            val taskId = taskDao.insertTask(task)
            // Insert placeholder so History tab populates immediately
            fossilDao.insertFossil(FossilEntity(taskId = taskId, responseContent = "⏳ Processing..."))
            DinoLog.i(TAG, "Task inserted id=$taskId, placeholder fossil created, enqueuing worker")
            enqueueProcessing(taskId)
        }
    }

    private fun enqueueProcessing(taskId: Long) {
        val inputData = Data.Builder()
            .putLong(ProcessingWorker.KEY_TASK_ID, taskId)
            .build()

        val request = OneTimeWorkRequestBuilder<ProcessingWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setInputData(inputData)
            .build()

        workManager.enqueueUniqueWork(
            "processing_task_$taskId",
            ExistingWorkPolicy.KEEP,
            request
        )
    }
}
