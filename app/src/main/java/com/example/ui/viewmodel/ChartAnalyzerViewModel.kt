package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.ChartAiRepository
import com.example.model.ChartAnalysisReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ChartAnalyzerUiState {
    data object Idle : ChartAnalyzerUiState
    data object Loading : ChartAnalyzerUiState
    data class Success(val report: ChartAnalysisReport) : ChartAnalyzerUiState
    data class Error(val message: String) : ChartAnalyzerUiState
}

class ChartAnalyzerViewModel(
    private val chartAiRepository: ChartAiRepository
) : ViewModel() {

    private val _selectedImageUri = MutableStateFlow<Uri?>(null)
    val selectedImageUri: StateFlow<Uri?> = _selectedImageUri.asStateFlow()

    private val _pairHint = MutableStateFlow("")
    val pairHint: StateFlow<String> = _pairHint.asStateFlow()

    private val _timeframeHint = MutableStateFlow("")
    val timeframeHint: StateFlow<String> = _timeframeHint.asStateFlow()

    private val _uiState = MutableStateFlow<ChartAnalyzerUiState>(ChartAnalyzerUiState.Idle)
    val uiState: StateFlow<ChartAnalyzerUiState> = _uiState.asStateFlow()

    fun onImageSelected(uri: Uri?) {
        _selectedImageUri.value = uri
        if (uri != null && _uiState.value is ChartAnalyzerUiState.Error) {
            _uiState.value = ChartAnalyzerUiState.Idle
        }
    }

    fun onPairHintChanged(value: String) {
        _pairHint.value = value
    }

    fun onTimeframeHintChanged(value: String) {
        _timeframeHint.value = value
    }

    fun analyzeSelectedChart() {
        val uri = _selectedImageUri.value
        if (uri == null) {
            _uiState.value = ChartAnalyzerUiState.Error("يرجى اختيار صورة شارت أولاً.")
            return
        }

        viewModelScope.launch {
            _uiState.value = ChartAnalyzerUiState.Loading
            try {
                val result = chartAiRepository.analyzeChartImage(
                    imageUri = uri,
                    pairHint = _pairHint.value.trim(),
                    timeframeHint = _timeframeHint.value.trim()
                )
                result.fold(
                    onSuccess = { report ->
                        _uiState.value = ChartAnalyzerUiState.Success(report)
                    },
                    onFailure = { error ->
                        _uiState.value = ChartAnalyzerUiState.Error(
                            error.localizedMessage ?: "فشل تحليل الشارت عبر الذكاء الاصطناعي."
                        )
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = ChartAnalyzerUiState.Error(
                    e.localizedMessage ?: "حدث خطأ غير متوقع أثناء التحليل."
                )
            }
        }
    }

    class Factory(
        private val chartAiRepository: ChartAiRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChartAnalyzerViewModel(chartAiRepository) as T
        }
    }
}
