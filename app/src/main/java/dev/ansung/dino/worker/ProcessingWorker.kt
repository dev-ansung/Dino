package dev.ansung.dino.worker

import android.content.Context
import android.graphics.BitmapFactory
import androidx.room.Room
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.ansung.dino.data.local.AppDatabase
import dev.ansung.dino.data.local.entities.TaskStatus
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

        val db = Room.databaseBuilder(applicationContext, AppDatabase::class.java, "dino_database").build()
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
            val bitmap = BitmapFactory.decodeFile(task.imagePath) ?: run {
                val msg = "[Error] Failed to decode image at ${task.imagePath}"
                DinoLog.e(TAG, msg)
                fossilDao.updateContent(fossil.id, msg)
                taskDao.updateTaskStatus(taskId, TaskStatus.FAILED)
                return Result.failure()
            }

            // Move image to permanent storage before inference
            val permanentFile = File(applicationContext.filesDir, "fossil_${taskId}.jpg")
            File(task.imagePath).copyTo(permanentFile, overwrite = true)
            File(task.imagePath).delete()
            taskDao.updateTask(task.copy(imagePath = permanentFile.absolutePath))
            DinoLog.i(TAG, "Image moved to ${permanentFile.absolutePath}")

            val engine = NanoEngineImpl()
            val response = engine.analyze(bitmap, expert.systemPrompt) { accumulated ->
                fossilDao.updateContent(fossil.id, accumulated)
            }

            fossilDao.updateContent(fossil.id, response)
            taskDao.updateTaskStatus(taskId, TaskStatus.COMPLETED)
            DinoLog.i(TAG, "Task $taskId completed")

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
