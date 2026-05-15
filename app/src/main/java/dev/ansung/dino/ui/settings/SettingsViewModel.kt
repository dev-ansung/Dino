package dev.ansung.dino.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.ansung.dino.DinoApplication
import dev.ansung.dino.data.local.entities.ExpertEntity
import dev.ansung.dino.engine.EngineStatus
import dev.ansung.dino.engine.NanoEngineImpl
import dev.ansung.dino.util.DinoLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val database = (application as DinoApplication).database
    private val expertDao = database.expertDao()
    private val engine = NanoEngineImpl()

    val experts: StateFlow<List<ExpertEntity>> = expertDao.getAllExperts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _engineStatus = MutableStateFlow<EngineStatus?>(null)
    val engineStatus: StateFlow<EngineStatus?> = _engineStatus.asStateFlow()

    private val _isDownloading = MutableStateFlow(false)
    val isDownloading: StateFlow<Boolean> = _isDownloading.asStateFlow()

    val logLines: StateFlow<List<String>> = DinoLog.lines
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun clearLog() = DinoLog.clear()

    fun checkEngineStatus() {
        viewModelScope.launch {
            _engineStatus.value = engine.checkAvailability()
        }
    }

    fun downloadModel() {
        viewModelScope.launch {
            _isDownloading.value = true
            engine.downloadModel()
            _engineStatus.value = engine.checkAvailability()
            _isDownloading.value = false
        }
    }

    fun addExpert(name: String, systemPrompt: String, memoryEnabled: Boolean = false, memoryLimit: Int = 0) {
        if (name.isBlank() || systemPrompt.isBlank()) return
        viewModelScope.launch {
            expertDao.insertExpert(ExpertEntity(name = name, systemPrompt = systemPrompt, iconResId = 0, memoryEnabled = memoryEnabled, memoryLimit = memoryLimit))
        }
    }

    fun updateExpert(expert: ExpertEntity) {
        viewModelScope.launch { expertDao.updateExpert(expert) }
    }

    fun deleteExpert(expert: ExpertEntity) {
        viewModelScope.launch { expertDao.deleteExpert(expert) }
    }
}
