package pe.inicteluni.appalta2.ui.viewmodels

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pe.inicteluni.appalta2.data.ChatRepository
import pe.inicteluni.appalta2.data.ChatStreamEvent
import pe.inicteluni.appalta2.data.DiagnosisSyncRepository
import pe.inicteluni.appalta2.network.QuickCommandGroup
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull

data class GeneralChatUiState(
    val started: Boolean = false,
    val stationCode: String? = "",
    val stationName: String? = "",
    val cropFieldCode: String? = "",
    val messages: List<ChatMessage> = emptyList(),
    val sending: Boolean = false,
    val consultingData: Boolean = false,
    // Consultas rápidas de la estación (panel ⚡)
    val commandGroups: List<QuickCommandGroup> = emptyList(),
    val commandPeriods: String = "",
    val commandsLoading: Boolean = false,
    val commandsError: String? = null
)

class GeneralChatViewModel(
    private val repository: ChatRepository,
    private val syncRepository: DiagnosisSyncRepository,
    private val userViewModel: UserViewModel
) : ViewModel() {

    private val _state = MutableStateFlow(GeneralChatUiState())
    val state = _state.asStateFlow()

    private var sessionId = newSessionId()
    private var nextId = 0L
    private var job: Job? = null

    // Cada estación tiene su propia conversación; si se cambia de estación, se reinicia.
    fun open(
             cropFieldCode: String? = null,
             stationCode: String? = null,
             stationName: String? = null) {
        if (!_state.value.started) {
            job?.cancel()
            sessionId = newSessionId()
            _state.value = GeneralChatUiState(cropFieldCode = cropFieldCode, stationCode = stationCode, stationName = stationName)
            loadCommands()
        }
    }

    // Lista de consultas rápidas: se carga al abrir el chat y se reintenta al abrir el panel si falló.
    fun loadCommands() {
        val current = _state.value
        if (current.commandsLoading || current.commandGroups.isNotEmpty()) return
        _state.update { it.copy(commandsLoading = true, commandsError = null) }
        viewModelScope.launch {
            if (current.stationCode != null) {
                repository.commands(current.stationCode)
                    .onSuccess { catalog ->
                        _state.update {
                            it.copy(
                                commandGroups = catalog.groups,
                                commandPeriods = catalog.periods,
                                commandsLoading = false
                            )
                        }
                    }
                    .onFailure {
                        _state.update {
                            it.copy(
                                commandsLoading = false,
                                commandsError = "No se pudo cargar la lista de comandos. Revisa tu conexión."
                            )
                        }
                    }
            }
        }
    }

    fun newConversation() {
        job?.cancel()
        sessionId = newSessionId()
        _state.update { it.copy(messages = emptyList(), sending = false, consultingData = false) }
    }

    fun send(rawQuestion: String) {
        val question = rawQuestion.trim().take(MAX_QUESTION_LENGTH)
        val current = _state.value
        if (question.isEmpty() || current.sending) return

        val answerId = nextId + 1
        _state.update {
            it.copy(
                messages = it.messages +
                        ChatMessage(nextId++, fromUser = true, text = question) +
                        ChatMessage(nextId++, fromUser = false, text = ""),
                sending = true,
                consultingData = false
            )
        }

        job = viewModelScope.launch {
            repository.ask(question, sessionId).collect { event ->
                when (event) {
                    is ChatStreamEvent.ConsultingData ->
                        _state.update { it.copy(consultingData = true) }

                    is ChatStreamEvent.Delta ->
                        updateAnswer(answerId) { it.copy(text = it.text + event.text) }

                    is ChatStreamEvent.Reset ->
                        updateAnswer(answerId) { it.copy(text = "") }

                    is ChatStreamEvent.Done -> {
                        if (event.actionRequired == "SYNC_DIAGNOSES" &&
                            event.actionId != null
                        ) {
                            updateAnswer(answerId) {
                                it.copy(
                                    text = "Preparando los datos locales para consultar..."
                                )
                            }

                            synchronizeAndContinue(
                                actionId = event.actionId,
                                answerId = answerId
                            )

                        } else {

                            updateAnswer(answerId) {
                                it.copy(
                                    text = event.answer.ifBlank { it.text },
                                    quickReplies = event.quickReplies
                                )
                            }

                            _state.update {
                                it.copy(
                                    sending = false,
                                    consultingData = false
                                )
                            }
                        }
                    }

                    is ChatStreamEvent.Error -> {
                        updateAnswer(answerId) { it.copy(text = event.message, isError = true) }
                        _state.update { it.copy(sending = false, consultingData = false) }
                    }
                }
            }
            // Si el stream terminó sin "done" ni "error", se libera la interfaz igualmente.
            updateAnswer(answerId) {
                if (it.text.isBlank()) it.copy(text = "No se recibió respuesta. Intenta nuevamente.", isError = true)
                else it
            }
            _state.update { it.copy(sending = false, consultingData = false) }
        }
    }

    private fun updateAnswer(id: Long, transform: (ChatMessage) -> ChatMessage) {
        _state.update { state ->
            state.copy(messages = state.messages.map { if (it.id == id) transform(it) else it })
        }
    }

    private suspend fun synchronizeAndContinue(
        actionId: String,
        answerId: Long
    ) {
        try {
            val user = userViewModel.user
                .filterNotNull()
                .first()
                ?: throw IllegalStateException("No hay un usuario autenticado.")

            // Ejecuta árboles y luego diagnósticos.
            val summary = syncRepository.synchronizeAllPendingData(
                userId = user.id,
                onProgress = { current, total, message ->
                    updateAnswer(answerId) {
                        it.copy(text = message)
                    }
                }
            )

            // Determinar estado final.
            val syncStatus = when {
                summary.failed == 0 -> "SUCCESS"
                summary.synced > 0 -> "PARTIAL"
                else -> "ERROR"
            }

            // Informar al backend para continuar la consulta.
            repository.confirmSync(
                sessionId = sessionId,
                actionId = actionId,
                syncStatus = syncStatus,
                syncedRecords = summary.synced
            ).collect { event ->
                handleContinuationEvent(event, answerId)
            }

        } catch (e: Exception) {
            Log.e("GeneralChatViewModel", "Error sincronizando datos", e)

            _state.update {
                it.copy(
                    sending = false,
                    consultingData = false
                )
            }

            updateAnswer(answerId) {
                it.copy(
                    text = "No se pudo completar la sincronización: ${e.message}",
                    isError = true
                )
            }
        }
    }

    private fun handleContinuationEvent(
        event: ChatStreamEvent,
        answerId: Long
    ) {
        when (event) {
            is ChatStreamEvent.ConsultingData -> {
                _state.update {
                    it.copy(consultingData = true)
                }
            }

            is ChatStreamEvent.Delta -> {
                updateAnswer(answerId) {
                    it.copy(text = it.text + event.text)
                }
            }

            is ChatStreamEvent.Reset -> {
                updateAnswer(answerId) {
                    it.copy(text = "")
                }
            }

            is ChatStreamEvent.Done -> {
                updateAnswer(answerId) {
                    it.copy(
                        text = event.answer.ifBlank { it.text },
                        quickReplies = event.quickReplies
                    )
                }

                _state.update {
                    it.copy(
                        sending = false,
                        consultingData = false
                    )
                }
            }

            is ChatStreamEvent.Error -> {
                updateAnswer(answerId) {
                    it.copy(
                        text = event.message,
                        isError = true
                    )
                }

                _state.update {
                    it.copy(
                        sending = false,
                        consultingData = false
                    )
                }
            }
        }
    }

    private fun newSessionId() = UUID.randomUUID().toString().replace("-", "")
}
