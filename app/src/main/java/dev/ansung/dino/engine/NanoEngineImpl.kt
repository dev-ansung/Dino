package dev.ansung.dino.engine

import android.graphics.Bitmap
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Candidate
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
    ): AnalyzeResult {
        DinoLog.i(TAG, "analyze() start — bitmap ${bitmap.width}x${bitmap.height}, history=${history.size} messages")
        val imageForModel = bitmap.copy(bitmap.config ?: android.graphics.Bitmap.Config.ARGB_8888, false)

        val promptBuilder = StringBuilder()
        promptBuilder.appendLine(systemPrompt)
        promptBuilder.appendLine()
        history.forEach { msg ->
            promptBuilder.appendLine("User: ${msg.userTurn}")
            if (msg.assistantResponse != null) {
                promptBuilder.appendLine("Assistant: ${msg.assistantResponse}")
            }
        }

        val promptText = promptBuilder.toString()
        DinoLog.d(TAG, "=== LLM REQUEST ===\n$promptText\n==================")

        try {
            // Use a separate bitmap copy for countTokens — the SDK recycles the bitmap after use
            val countBitmap = imageForModel.copy(imageForModel.config ?: android.graphics.Bitmap.Config.ARGB_8888, false)
            val countRequest = generateContentRequest(ImagePart(countBitmap), TextPart(promptText)) {}
            val tokenCount = client.countTokens(countRequest)
            DinoLog.i(TAG, "Input tokens: ${tokenCount.totalTokens}")
        } catch (e: Exception) {
            DinoLog.w(TAG, "countTokens failed: ${e.message}")
        }

        val request = generateContentRequest(ImagePart(imageForModel), TextPart(promptText)) {}
        val result = StringBuilder()
        var truncated = false
        client.generateContentStream(request).collect { chunk ->
            val candidate = chunk.candidates.firstOrNull() ?: return@collect
            val text = candidate.text
            if (text.isNotEmpty()) {
                result.append(text)
                onChunk(result.toString())
            }
            if (candidate.finishReason == Candidate.FinishReason.MAX_TOKENS) {
                truncated = true
                DinoLog.i(TAG, "analyze() hit MAX_TOKENS — response truncated")
            }
        }
        val response = result.toString().ifBlank { "No response generated." }
        // Approximate output token count: ~4 chars per token
        val outputTokenEst = response.length / 4
        DinoLog.i(TAG, "analyze() done — output ~$outputTokenEst tokens (${response.length} chars), truncated=$truncated")
        return AnalyzeResult(response, truncated)
    }
}
