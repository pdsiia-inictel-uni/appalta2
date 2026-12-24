package pe.inicteluni.appalta2.ui.viewmodels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pe.inicteluni.appalta2.data.CropFieldRepository
import pe.inicteluni.appalta2.data.models.CropFieldOverview

data class CropFieldsUiState(
    val isLoading: Boolean = false,
    val cropFields: List<CropFieldOverview> = emptyList(),
    val error: String? = null
)

class CropFieldsViewModel(
    private val repository: CropFieldRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CropFieldsUiState())
    val uiState: StateFlow<CropFieldsUiState> = _uiState.asStateFlow()

    /**
     * Carga primero SQLite y luego intenta sincronizar con el servidor.
     */
    fun loadCropFields() {
        viewModelScope.launch {

            // 1. Mostrar inmediatamente los datos locales.
            val cachedFields = repository.getCachedCropFields()

            _uiState.value = _uiState.value.copy(
                cropFields = cachedFields,
                isLoading = true,
                error = null
            )

            // 2. Consultar servidor y actualizar SQLite.
            repository.syncCropFields()
                .onSuccess { cropFields ->

                    _uiState.value = CropFieldsUiState(
                        cropFields = cropFields,
                        isLoading = false,
                        error = null
                    )
                }
                .onFailure { error ->

                    // Mantener los datos locales.
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = error.message
                            ?: "No se pudieron sincronizar las parcelas."
                    )
                }
        }
    }

}
