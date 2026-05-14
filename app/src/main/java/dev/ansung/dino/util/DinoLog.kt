package dev.ansung.dino.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DinoLog {
    private const val MAX_LINES = 200

    private val _lines = MutableStateFlow<List<String>>(emptyList())
    val lines = _lines.asStateFlow()

    fun d(tag: String, msg: String) = append("D", tag, msg)
    fun i(tag: String, msg: String) = append("I", tag, msg)
    fun w(tag: String, msg: String) = append("W", tag, msg)
    fun e(tag: String, msg: String) = append("E", tag, msg)

    fun clear() { _lines.value = emptyList() }

    private fun append(level: String, tag: String, msg: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val line = "$time [$level] $tag: $msg"
        android.util.Log.println(
            when (level) {
                "D" -> android.util.Log.DEBUG
                "I" -> android.util.Log.INFO
                "W" -> android.util.Log.WARN
                else -> android.util.Log.ERROR
            }, tag, msg
        )
        _lines.update { prev ->
            (prev + line).takeLast(MAX_LINES)
        }
    }
}
