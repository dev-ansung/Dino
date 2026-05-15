package dev.ansung.dino.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.ansung.dino.DinoApplication
import dev.ansung.dino.data.local.entities.TaskStatus
import dev.ansung.dino.util.DinoLog
import java.io.File

class ProcessingWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val taskId = inputData.getLong(KEY_TASK_ID, -1L)
        if (taskId == -1L) return Result.failure()

        val app = applicationContext as DinoApplication
        val db = app.database
        val taskDao = db.taskDao()
        val fossilDao = db.fossilDao()
        val expertDao = db.expertDao()

        val task = taskDao.getTaskById(taskId) ?: run {
            DinoLog.e(TAG, "Task $taskId not found")
            return Result.failure()
        }
        val expert = expertDao.getExpertById(task.expertId) ?: run {
            DinoLog.e(TAG, "Expert ${task.expertId} not found")
            return Result.failure()
        }
        val fossil = fossilDao.getFossilByTaskId(taskId) ?: run {
            DinoLog.e(TAG, "Placeholder fossil not found for task $taskId")
            return Result.failure()
        }

        DinoLog.i(TAG, "Processing task $taskId with expert '${expert.name}'")
        taskDao.updateTaskStatus(taskId, TaskStatus.PROCESSING)

        return try {
            // Move image to permanent storage first, then decode from the stable path
            val permanentFile = File(applicationContext.filesDir, "fossil_${taskId}.jpg")
            File(task.imagePath).copyTo(permanentFile, overwrite = true)
            File(task.imagePath).delete()
            taskDao.updateTask(task.copy(imagePath = permanentFile.absolutePath))
            DinoLog.i(TAG, "Image moved to ${permanentFile.absolutePath}")

            val pastFossils = if (expert.memoryEnabled) {
                fossilDao.getCompletedFossilsByExpert(expert.id).filter { it.id != fossil.id }
            } else emptyList()

            val result = app.inferenceRunner.runInitialAnalysis(
                imagePath = permanentFile.absolutePath,
                expert = expert,
                fossil = fossil,
                pastFossils = pastFossils
            )

            fossilDao.updateContent(fossil.id, result.response)
            fossilDao.updateTruncated(fossil.id, result.truncated)
            taskDao.updateTaskStatus(taskId, TaskStatus.COMPLETED)
            DinoLog.i(TAG, "Task $taskId completed, truncated=${result.truncated}")
            Result.success()
        } catch (e: Exception) {
            val msg = "[Error] ${e.javaClass.simpleName}: ${e.message}"
            DinoLog.e(TAG, "Task $taskId failed: ${e.message}")
            fossilDao.updateContent(fossil.id, msg)
            taskDao.updateTaskStatus(taskId, TaskStatus.FAILED)
            Result.failure()
        }
    }

    companion object {
        const val KEY_TASK_ID = "task_id"
        private const val TAG = "ProcessingWorker"
    }
}
