package dev.ansung.dino.engine

import android.graphics.Bitmap

interface DinoEngine {
    suspend fun checkAvailability(): EngineStatus
    suspend fun downloadModel()
    suspend fun analyze(bitmap: Bitmap, systemPrompt: String, onChunk: suspend (String) -> Unit = {}): String
}

enum class EngineStatus {
    AVAILABLE, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE
}
