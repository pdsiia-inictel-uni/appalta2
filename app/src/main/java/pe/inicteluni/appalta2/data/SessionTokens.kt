package pe.inicteluni.appalta2.data

import pe.inicteluni.appalta2.data.db.SharedPrefManager
import pe.inicteluni.appalta2.network.ApiService
import retrofit2.Response

/** Llamadas con el access token; si venció (401), lo renueva una vez y reintenta. */
class SessionTokens(
    private val api: ApiService,
    private val prefs: SharedPrefManager
) {
    /** null = no hay sesión iniciada. */
    suspend fun <T> call(request: suspend (authorization: String) -> Response<T>): Response<T>? {
        val token = prefs.getAccessToken() ?: return null
        val response = request("Bearer $token")
        if (response.code() != 401 || !refresh()) return response
        val renewed = prefs.getAccessToken() ?: return response
        return request("Bearer $renewed")
    }

    private suspend fun refresh(): Boolean {
        val refresh = prefs.getRefreshToken() ?: return false
        return try {
            val resp = api.refresh(refresh)
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                prefs.saveTokens(body.access_token, body.refresh_token)
                true
            } else false
        } catch (e: java.io.IOException) {
            false
        }
    }
}
