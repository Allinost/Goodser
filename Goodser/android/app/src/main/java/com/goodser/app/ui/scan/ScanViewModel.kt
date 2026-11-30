package com.goodser.app.ui.scan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goodser.app.data.model.RecognitionJob
import com.goodser.app.data.repository.RecognitionRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

data class ScanUiState(
    val uploading: Boolean = false,
    val job: RecognitionJob? = null,
    val error: String? = null
)

class ScanViewModel @JvmOverloads constructor(
    private val repo: RecognitionRepository = RecognitionRepository(),
) : ViewModel() {
    private val _state = MutableStateFlow(ScanUiState())
    val state: StateFlow<ScanUiState> = _state

    fun scan(inventoryId: String, file: File) {
        if (inventoryId.isBlank()) {
            _state.value = ScanUiState(error = "请先选择库存目录")
            return
        }
        viewModelScope.launch {
            _state.value = ScanUiState(uploading = true)
            repo.create(inventoryId, file).fold(
                onSuccess = { job ->
                    _state.value = ScanUiState(job = job, uploading = job.status == "pending" || job.status == "processing")
                    if (job.jobId.isNotBlank() && (job.status == "pending" || job.status == "processing")) {
                        poll(job.jobId)
                    }
                },
                onFailure = { err ->
                    _state.value = ScanUiState(error = err.message ?: "识别失败")
                }
            )
        }
    }

    private suspend fun poll(jobId: String) {
        repeat(45) {
            delay(1000)
            val result = repo.get(jobId)
            result.fold(
                onSuccess = { job ->
                    _state.value = ScanUiState(
                        job = job,
                        uploading = job.status == "pending" || job.status == "processing",
                        error = if (job.status == "failed") job.error ?: "识别失败" else null
                    )
                    if (job.status == "succeeded" || job.status == "failed") return
                },
                onFailure = { err ->
                    _state.value = _state.value.copy(uploading = false, error = err.message)
                    return
                }
            )
        }
        _state.value = _state.value.copy(uploading = false, error = "识别超时，请重试")
    }

    fun reset() {
        _state.value = ScanUiState()
    }
}
