package dev.ansung.dino.engine

import android.graphics.Bitmap

data class HistoryMessage(val assistantResponse: String)

interface DinoEngine {
    suspend fun checkAvailability(): EngineStatus
    suspend fun downloadModel()
    suspend fun analyze(
        bitmap: Bitmap,
        systemPrompt: String,
        history: List<HistoryMessage> = emptyList(),
        onChunk: suspend (String) -> Unit = {}
    ): String
}

enum class EngineStatus {
    AVAILABLE, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE
}
