package dev.ansung.dino.engine

import android.graphics.BitmapFactory
import dev.ansung.dino.data.local.dao.FossilDao
import dev.ansung.dino.data.local.dao.FollowUpDao
import dev.ansung.dino.data.local.entities.ExpertEntity
import dev.ansung.dino.data.local.entities.FollowUpEntity
import dev.ansung.dino.data.local.entities.FossilEntity
import dev.ansung.dino.util.DinoLog

private const val TAG = "InferenceRunner"

class InferenceRunner(
    private val engine: NanoEngineImpl,
    private val fossilDao: FossilDao,
    private val followUpDao: FollowUpDao
) {
    suspend fun runInitialAnalysis(
        imagePath: String,
        expert: ExpertEntity,
        fossil: FossilEntity,
        pastFossils: List<FossilEntity>
    ): AnalyzeResult {
        val bitmap = BitmapFactory.decodeFile(imagePath)
            ?: error("Failed to decode image at $imagePath")

        val history = if (expert.memoryEnabled && pastFossils.isNotEmpty()) {
            val limited = if (expert.memoryLimit > 0) pastFossils.takeLast(expert.memoryLimit) else pastFossils
            DinoLog.i(TAG, "Memory: ${limited.size} past messages (limit=${expert.memoryLimit})")
            limited.map { HistoryMessage(assistantResponse = it.responseContent) } + HistoryMessage()
        } else {
            listOf(HistoryMessage())
        }

        return engine.analyze(bitmap, expert.systemPrompt, history) { accumulated ->
            fossilDao.updateContent(fossil.id, accumulated)
        }
    }

    suspend fun runContinuation(
        imagePath: String,
        expert: ExpertEntity,
        fossil: FossilEntity
    ): AnalyzeResult {
        val bitmap = BitmapFactory.decodeFile(imagePath)
            ?: error("Failed to decode image at $imagePath")

        val history = listOf(
            HistoryMessage(assistantResponse = fossil.responseContent),
            HistoryMessage(userTurn = "Please continue.")
        )
        val existingContent = fossil.responseContent
        return engine.analyze(bitmap, expert.systemPrompt, history) { accumulated ->
            fossilDao.updateContent(fossil.id, existingContent + accumulated)
        }
    }

    suspend fun runFollowUp(
        imagePath: String,
        expert: ExpertEntity,
        fossil: FossilEntity,
        followUpId: Long,
        question: String,
        priorAnswer: String,
        existingFollowUps: List<FollowUpEntity>
    ): AnalyzeResult {
        val bitmap = BitmapFactory.decodeFile(imagePath)
            ?: error("Failed to decode image at $imagePath")

        val history = mutableListOf(HistoryMessage(assistantResponse = fossil.responseContent))
        existingFollowUps.filter { it.id != followUpId && it.answer.isNotEmpty() }.forEach { fu ->
            history.add(HistoryMessage(userTurn = fu.question, assistantResponse = fu.answer))
        }
        if (priorAnswer.isNotEmpty()) {
            history.add(HistoryMessage(userTurn = question, assistantResponse = priorAnswer))
            history.add(HistoryMessage(userTurn = "Please continue."))
        } else {
            history.add(HistoryMessage(userTurn = question))
        }

        return engine.analyze(bitmap, expert.systemPrompt, history) { accumulated ->
            followUpDao.updateAnswer(followUpId, priorAnswer + accumulated)
        }
    }
}
