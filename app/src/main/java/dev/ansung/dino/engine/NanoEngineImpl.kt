package dev.ansung.dino.engine

import android.graphics.Bitmap
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.ModelPreference
import com.google.mlkit.genai.prompt.ModelReleaseStage
import com.google.mlkit.genai.prompt.PromptPrefix
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.google.mlkit.genai.prompt.generationConfig
import com.google.mlkit.genai.prompt.modelConfig
import kotlinx.coroutines.flow.first

class NanoEngineImpl : DinoEngine {

    private val client = Generation.getClient(
        generationConfig {
            modelConfig = modelConfig {
                releaseStage = ModelReleaseStage.PREVIEW
                preference = ModelPreference.FAST
            }
        }
    )

    override suspend fun checkAvailability(): EngineStatus {
        return when (client.checkStatus()) {
            FeatureStatus.AVAILABLE -> EngineStatus.AVAILABLE
            FeatureStatus.DOWNLOADABLE -> EngineStatus.DOWNLOADABLE
            FeatureStatus.DOWNLOADING -> EngineStatus.DOWNLOADING
            else -> EngineStatus.UNAVAILABLE
        }
    }

    override suspend fun downloadModel() {
        client.download().first { it is DownloadStatus.DownloadCompleted || it is DownloadStatus.DownloadFailed }
    }

    override suspend fun analyze(bitmap: Bitmap, systemPrompt: String): String {
        val imageForModel = bitmap.copy(bitmap.config ?: android.graphics.Bitmap.Config.ARGB_8888, false)
        val request = generateContentRequest(
            ImagePart(imageForModel),
            TextPart("Analyze this image and provide your expert observations.")
        ) {
            promptPrefix = PromptPrefix(systemPrompt)
        }
        val result = StringBuilder()
        client.generateContentStream(request).collect { chunk ->
            result.append(chunk.candidates.firstOrNull()?.text ?: "")
        }
        return result.toString().ifBlank { "No response generated." }
    }
}
