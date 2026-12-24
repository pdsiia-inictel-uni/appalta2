package pe.inicteluni.appalta2.data

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.ResponseBody
import pe.inicteluni.appalta2.data.db.SharedPrefManager
import pe.inicteluni.appalta2.network.AgriSenseApi
import pe.inicteluni.appalta2.network.ApiService
import pe.inicteluni.appalta2.network.ChatRequest
import pe.inicteluni.appalta2.network.QuickCommandsResponse
import retrofit2.Response
import java.io.IOException

// Eventos que llegan del asistente mientras genera la respuesta
sealed class ChatStreamEvent {
    object ConsultingData : ChatStreamEvent()          // el asistente está leyendo la BD
    data class Delta(val text: String) : ChatStreamEvent()
    object Reset : ChatStreamEvent()                    // descartar el texto recibido hasta ahora
    // quickReplies: respuestas sugeridas como botones (p. ej. "Aire (ambiente)", "Suelo", "Ambas")
    data class Done(
        val answer: String,
        val quickReplies: List<String> = emptyList(),
        val actionRequired: String? = null,
        val actionId: String? = null
    ) : ChatStreamEvent()
    data class Error(val message: String) : ChatStreamEvent()
}

class ChatRepository(
    private val aiApi: AgriSenseApi,
    api: ApiService,
    prefs: SharedPrefManager
) {
    private val gson = Gson()
    private val session = SessionTokens(api, prefs)

    fun ask(question: String, sessionId: String, stationCode: String? = null): Flow<ChatStreamEvent> = flow {
        val request = ChatRequest(question = question, session_id = sessionId)
        val response = send(request, stationCode)

        when {
            response == null || response.code() == 401 ->
                emit(ChatStreamEvent.Error("Tu sesión expiró. Vuelve a iniciar sesión."))
            response.code() == 404 ->
                emit(ChatStreamEvent.Error("Esta estación no está disponible para el asistente."))
            !response.isSuccessful || response.body() == null ->
                emit(ChatStreamEvent.Error(errorMessage(response)))
            else ->
                readEvents(response.body()!!)
        }
    }
        .catch { e ->
            emit(
                ChatStreamEvent.Error(
                    if (e is IOException) "No se pudo conectar con el asistente. Revisa tu conexión."
                    else "Ocurrió un error inesperado. Intenta nuevamente."
                )
            )
        }
        .flowOn(Dispatchers.IO)

    fun confirmSync(
        sessionId: String,
        actionId: String,
        syncStatus: String,
        syncedRecords: Int
    ): Flow<ChatStreamEvent> = flow {

        val request = ChatRequest(
            question = "",
            session_id = sessionId,
            action_id = actionId,
            sync_status = syncStatus,
            synced_records = syncedRecords
        )

        val response = send(request)

        when {
            response == null || response.code() == 401 ->
                emit(ChatStreamEvent.Error("Tu sesión expiró."))

            !response.isSuccessful || response.body() == null ->
                emit(ChatStreamEvent.Error(errorMessage(response)))

            else ->
                readEvents(response.body()!!)
        }
    }.catch { e ->
        emit(ChatStreamEvent.Error("Error continuando la consulta después de sincronizar."))
    }.flowOn(Dispatchers.IO)

    // Lista de consultas rápidas de la estación (panel ⚡ del chat)
    suspend fun commands(stationCode: String): Result<QuickCommandsResponse> = try {
        val response = session.call { aiApi.commands(it, stationCode) }
        val body = response?.body()
        if (response != null && response.isSuccessful && body != null) Result.success(body)
        else Result.failure(IllegalStateException("No se pudo cargar la lista de comandos."))
    } catch (e: Exception) {
        Result.failure(e)
    }

    private suspend fun send(request: ChatRequest, stationCode: String? = null): Response<ResponseBody>? =
        session.call { authorization ->
            if (stationCode != null) aiApi.chatStream(authorization, stationCode, request)
            else aiApi.chatbotStream(authorization, request)
        }

    // Formato Server-Sent Events: líneas "event: x" y "data: {json}" separadas por una línea vacía
    private suspend fun FlowCollector<ChatStreamEvent>.readEvents(body: ResponseBody) {
        body.byteStream().bufferedReader(Charsets.UTF_8).use { reader ->
            var event = ""
            val data = StringBuilder()
            while (true) {
                val line = reader.readLine() ?: break
                when {
                    line.startsWith("event:") -> event = line.removePrefix("event:").trim()
                    line.startsWith("data:") -> data.append(line.removePrefix("data:").trim())
                    line.isEmpty() && event.isNotEmpty() -> {

                        toEvent(event, data.toString())?.let { emit(it) }
                        event = ""
                        data.setLength(0)
                    }
                }
            }
        }
    }

    private fun toEvent(event: String, data: String): ChatStreamEvent? {
        val json = runCatching { gson.fromJson(data, JsonObject::class.java) }.getOrNull() ?: JsonObject()
        fun text(key: String) = json.get(key)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()

        return when (event) {
            "tool" -> ChatStreamEvent.ConsultingData
            "delta" -> ChatStreamEvent.Delta(text("text"))
            "reset" -> ChatStreamEvent.Reset
            "done" -> ChatStreamEvent.Done(
                answer = text("answer"),
                quickReplies = json.getAsJsonArray("quick_replies")
                    ?.mapNotNull {
                        it.takeIf { value -> value.isJsonPrimitive }?.asString
                    } ?: emptyList(),
                actionRequired = text("action_required").ifBlank { null },
                actionId = text("action_id").ifBlank { null }
            )
            "error" -> ChatStreamEvent.Error(text("message").ifBlank { "El asistente no pudo responder." })
            else -> null
        }
    }

    private fun errorMessage(response: Response<ResponseBody>): String {
        if (response.code() == 503) {
            // El asistente responde {"detail": "..."} con un mensaje listo para mostrar
            val detail = runCatching {
                gson.fromJson(response.errorBody()?.string(), JsonObject::class.java)
                    ?.get("detail")?.takeIf { it.isJsonPrimitive }?.asString
            }.getOrNull()
            return detail ?: "El asistente está ocupado. Intenta en unos segundos."
        }
        return "El asistente no está disponible (error ${response.code()})."
    }
}
