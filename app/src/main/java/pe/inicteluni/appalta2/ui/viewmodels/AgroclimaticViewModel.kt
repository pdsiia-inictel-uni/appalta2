package pe.inicteluni.appalta2.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pe.inicteluni.appalta2.data.models.AgroclimaticSseEvent
import pe.inicteluni.appalta2.data.models.VisionDiagnosisRequest
import pe.inicteluni.appalta2.data.AgroclimaticRepository
import com.google.gson.Gson
import com.google.gson.JsonObject
import pe.inicteluni.appalta2.data.models.AgroclimaticReport
class AgroclimaticViewModel(
    private val repository: AgroclimaticRepository
) : ViewModel() {

    private val gson = Gson()

    private val _report = MutableStateFlow<AgroclimaticReport?>(null)
    val report: StateFlow<AgroclimaticReport?> = _report.asStateFlow()

    private val _streamAnalysis = MutableStateFlow(JsonObject())

    val streamAnalysis = _streamAnalysis.asStateFlow()
    private val _events =
        MutableStateFlow<List<AgroclimaticSseEvent>>(emptyList())

    val events: StateFlow<List<AgroclimaticSseEvent>> =
        _events.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun generateReport(request: VisionDiagnosisRequest) {

        viewModelScope.launch {

            _isLoading.value = true
            _error.value = null
            _events.value = emptyList()
            _report.value = null

            try {
                repository.generateReport(request).collect { event ->

                    _events.value = _events.value + event

                    if (event.event == "report_completed") {

                        _report.value = gson.fromJson(
                            event.data,
                            AgroclimaticReport::class.java
                        )

                    }

                }

            } catch (e: Exception) {

                _error.value = e.message ?: "Error al generar el análisis"

                android.util.Log.e(
                    "AGROCLIMATIC_SSE",
                    "Error al consumir SSE",
                    e
                )

            } finally {
                _isLoading.value = false
            }
        }
    }
}
