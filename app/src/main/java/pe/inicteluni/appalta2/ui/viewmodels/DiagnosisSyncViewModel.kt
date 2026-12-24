package pe.inicteluni.appalta2.ui.viewmodels

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import pe.inicteluni.appalta2.data.DiagnosisSyncRepository

class DiagnosisSyncViewModel(
    private val repository: DiagnosisSyncRepository
) : ViewModel() {

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing

    private val _progress = MutableStateFlow(0)
    val progress: StateFlow<Int> = _progress

    private val _total = MutableStateFlow(0)
    val total: StateFlow<Int> = _total

    private val _message = MutableStateFlow("")
    val message: StateFlow<String> = _message

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    fun synchronize(userId: Long) {

        if (_isSyncing.value) return

        viewModelScope.launch {

            _isSyncing.value = true
            _progress.value = 0
            _total.value = 0
            _error.value = null
            _message.value = "Iniciando sincronización..."

            try {
                // Primero árboles: el servidor rechaza diagnósticos de árboles que no conoce
                val result = repository.synchronizeAllPendingData(
                    userId = userId,
                    onProgress = { current, total, message ->

                        _progress.value = current
                        _total.value = total
                        _message.value = message
                    }
                )

                _message.value = result.message

            } catch (e: Exception) {

                Log.e("DIAGNOSIS_SYNC", "Error sincronizando", e)

                _error.value = e.message
                    ?: "Error durante la sincronización."

                _message.value = "No se pudo completar la sincronización."

            } finally {
                _isSyncing.value = false
            }
        }
    }
}
