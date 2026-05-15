package dev.ansung.dino.engine

data class HistoryMessage(
    val userTurn: String = "[image]",
    val assistantResponse: String? = null
)

data class AnalyzeResult(val response: String, val truncated: Boolean)

enum class EngineStatus {
    AVAILABLE, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE
}
