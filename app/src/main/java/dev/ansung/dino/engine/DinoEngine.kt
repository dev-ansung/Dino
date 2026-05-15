package dev.ansung.dino.engine

import android.graphics.Bitmap

data class HistoryMessage(
    val userTurn: String = "[image]",
    val assistantResponse: String? = null
)

data class AnalyzeResult(val response: String, val truncated: Boolean)

interface DinoEngine {
    suspend fun checkAvailability(): EngineStatus
    suspend fun downloadModel()
    suspend fun analyze(
        bitmap: Bitmap,
        systemPrompt: String,
        history: List<HistoryMessage> = emptyList(),
        onChunk: suspend (String) -> Unit = {}
    ): AnalyzeResult
}

enum class EngineStatus {
    AVAILABLE, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE
}
