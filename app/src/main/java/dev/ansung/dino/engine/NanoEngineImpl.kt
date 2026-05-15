package dev.ansung.dino.engine

import android.graphics.Bitmap
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.ModelPreference
import com.google.mlkit.genai.prompt.ModelReleaseStage
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.google.mlkit.genai.prompt.generationConfig
import com.google.mlkit.genai.prompt.modelConfig
import dev.ansung.dino.util.DinoLog
import kotlinx.coroutines.flow.first

class NanoEngineImpl : DinoEngine {
    private val TAG = "NanoEngine"

    private val client = Generation.getClient(
        generationConfig {
            modelConfig = modelConfig {
                releaseStage = ModelReleaseStage.PREVIEW
                preference = ModelPreference.FAST
            }
        }
    )

    override suspend fun checkAvailability(): EngineStatus {
        val status = client.checkStatus()
        DinoLog.i(TAG, "checkStatus() -> $status")
        return when (status) {
            FeatureStatus.AVAILABLE -> EngineStatus.AVAILABLE
            FeatureStatus.DOWNLOADABLE -> EngineStatus.DOWNLOADABLE
            FeatureStatus.DOWNLOADING -> EngineStatus.DOWNLOADING
            else -> EngineStatus.UNAVAILABLE
        }
    }

    override suspend fun downloadModel() {
        DinoLog.i(TAG, "Starting model download")
        client.download().first { status ->
            when (status) {
                is DownloadStatus.DownloadProgress -> { DinoLog.i(TAG, "Downloading..."); false }
                is DownloadStatus.DownloadCompleted -> { DinoLog.i(TAG, "Download complete"); true }
                is DownloadStatus.DownloadFailed -> { DinoLog.e(TAG, "Download failed: ${status.e.message}"); true }
                else -> false
            }
        }
    }

    override suspend fun analyze(
        bitmap: Bitmap,
        systemPrompt: String,
        history: List<HistoryMessage>,
        onChunk: suspend (String) -> Unit
    ): String {
        DinoLog.i(TAG, "analyze() start — bitmap ${bitmap.width}x${bitmap.height}, history=${history.size} messages")
        val imageForModel = bitmap.copy(bitmap.config ?: android.graphics.Bitmap.Config.ARGB_8888, false)

        // Build the full prompt: system prompt + conversation history + current turn
        val promptBuilder = StringBuilder()
        promptBuilder.appendLine(systemPrompt)
        if (history.isNotEmpty()) {
            promptBuilder.appendLine()
            promptBuilder.appendLine("--- Conversation history ---")
            history.forEachIndexed { i, msg ->
                promptBuilder.appendLine("Turn ${i + 1}:")
                promptBuilder.appendLine("User: [image]")
                promptBuilder.appendLine("Assistant: ${msg.assistantResponse}")
            }
            promptBuilder.appendLine("--- End of history ---")
            promptBuilder.appendLine()
        }
        promptBuilder.append("Analyze this image and provide your expert observations.")

        val request = generateContentRequest(ImagePart(imageForModel), TextPart(promptBuilder.toString())) {}
        val result = StringBuilder()
        client.generateContentStream(request).collect { chunk ->
            val text = chunk.candidates.firstOrNull()?.text ?: ""
            if (text.isNotEmpty()) {
                result.append(text)
                onChunk(result.toString())
            }
        }
        val response = result.toString().ifBlank { "No response generated." }
        DinoLog.i(TAG, "analyze() done — ${response.length} chars")
        return response
    }
}
