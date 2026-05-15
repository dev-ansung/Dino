package dev.ansung.dino.worker

import android.content.Context
import android.graphics.BitmapFactory
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.ansung.dino.DinoApplication
import dev.ansung.dino.data.local.entities.TaskStatus
import dev.ansung.dino.engine.HistoryMessage
import dev.ansung.dino.engine.NanoEngineImpl
import dev.ansung.dino.util.DinoLog
import java.io.File

class ProcessingWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val taskId = inputData.getLong(KEY_TASK_ID, -1L)
        if (taskId == -1L) return Result.failure()

        val db = (applicationContext as DinoApplication).database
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

        // Placeholder fossil was already inserted by MainViewModel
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

            val bitmap = BitmapFactory.decodeFile(permanentFile.absolutePath) ?: run {
                val msg = "[Error] Failed to decode image at ${permanentFile.absolutePath}"
                DinoLog.e(TAG, msg)
                fossilDao.updateContent(fossil.id, msg)
                taskDao.updateTaskStatus(taskId, TaskStatus.FAILED)
                return Result.failure()
            }

            // Build conversation history if memory is enabled for this expert
            val history: List<HistoryMessage> = if (expert.memoryEnabled) {
                val pastFossils = fossilDao.getCompletedFossilsByExpert(expert.id)
                    .filter { it.id != fossil.id } // exclude the current placeholder
                val limited = if (expert.memoryLimit > 0) pastFossils.takeLast(expert.memoryLimit) else pastFossils
                DinoLog.i(TAG, "Memory: ${limited.size} past messages (limit=${expert.memoryLimit})")
                limited.map { HistoryMessage(assistantResponse = it.responseContent) } + HistoryMessage()
            } else {
                listOf(HistoryMessage())
            }

            val engine = NanoEngineImpl()
            val result = engine.analyze(bitmap, expert.systemPrompt, history) { accumulated ->
                fossilDao.updateContent(fossil.id, accumulated)
            }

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
