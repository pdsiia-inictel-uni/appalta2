package pe.inicteluni.appalta2.data

import android.content.Context
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import pe.inicteluni.appalta2.data.db.DatabaseManager
import pe.inicteluni.appalta2.data.db.SharedPrefManager
import pe.inicteluni.appalta2.network.ApiService
import pe.inicteluni.appalta2.network.LoginRequest
import pe.inicteluni.appalta2.network.RegisterRequest
import pe.inicteluni.appalta2.network.ResendVerificationRequest
import pe.inicteluni.appalta2.network.TokenResponse
import pe.inicteluni.appalta2.utils.PasswordHasher
import retrofit2.Response
import java.io.IOException

/**
 * Mensaje de error de FastAPI: {"detail": "texto"} (400) o
 * {"detail": [{"msg": "Value error, El número de DNI debe tener…"}]} (422, validación).
 */
internal fun apiErrorMessage(errorBody: String?): String? {
    if (errorBody.isNullOrBlank()) return null
    return try {
        when (val detail = JSONObject(errorBody).opt("detail")) {
            is String -> detail
            is JSONArray -> detail.optJSONObject(0)?.optString("msg")?.removePrefix("Value error, ")
            else -> null
        }?.takeIf { it.isNotBlank() }
    } catch (e: JSONException) {
        null
    }
}

// El backend guarda y compara los correos en minúsculas
internal fun normalizeEmail(email: String) = email.trim().lowercase()

sealed class SessionResult {
    object Authenticated : SessionResult()
    object Unauthenticated : SessionResult()
}

class AuthRepository(
    private val api: ApiService,
    private val prefs: SharedPrefManager,
    private val dbManager: DatabaseManager,
    private val context: Context
){
    private fun hasNetwork(): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    // Registro -> siempre online. bcrypt es costoso: todo el flujo corre fuera del hilo principal.
    suspend fun registerUser(email: String, password: String, firstName: String, fatherLast: String = "", motherLast: String = "", doi: String = "", cellphone: String = ""): Result<Unit> = withContext(Dispatchers.IO) {
        val normalizedEmail = normalizeEmail(email)
        try {
            val resp = api.register(RegisterRequest(normalizedEmail, password, firstName, fatherLast, motherLast, doi, cellphone))
            if (resp.isSuccessful){
                prefs.saveActiveUser(normalizedEmail)
                dbManager.insertUser(
                    email = normalizedEmail,
                    password_hash = PasswordHasher.hash(password),
                    fisrtname = firstName,
                    father_lastname = fatherLast,
                    mother_lastname = motherLast)
                Result.success(Unit)
            }else{
                // El backend explica el motivo ("El número de DNI ya está registrado", "Email ya registrado"…)
                val reason = apiErrorMessage(resp.errorBody()?.string())
                Result.failure(Exception(reason ?: "Error Registro: ${resp.code()}"))
            }
        }catch (e: Exception){
            Result.failure(e)
        }
    }

    suspend fun login(email: String, password: String): Result<LoginResponseLocal> = withContext(Dispatchers.IO) {
        val normalizedEmail = normalizeEmail(email)
        if (!hasNetwork()) return@withContext loginLocal(normalizedEmail, password)

        try {
            val resp = api.login(LoginRequest(normalizedEmail, password))
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                onRemoteLoginSuccess(normalizedEmail, password, body)
                Result.success(LoginResponseLocal.Remote(normalizedEmail, body.user_info.firstname))
            } else {
                val errorBody = resp.errorBody()?.string()
                Result.failure(Exception(when (resp.code()) {
                    401 -> "INVALID_CREDENTIALS"
                    403 -> if (errorBody?.contains("Correo no verificado") == true) "UNVERIFIED"
                           else apiErrorMessage(errorBody) ?: "Acceso denegado"
                    422 -> "Correo No Valido"
                    // 429: "Demasiados intentos. Vuelve a intentarlo en N min."
                    else -> apiErrorMessage(errorBody) ?: "Error del servidor: ${resp.code()}"
                }))
            }
        } catch (e: IOException) {
            // Hay red pero el servidor no responde (p. ej. señal débil en campo): se intenta el acceso local
            loginLocal(normalizedEmail, password).takeIf { it.isSuccess } ?: Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Guarda la sesión y deja la contraseña local en bcrypt para poder ingresar sin conexión
    private fun onRemoteLoginSuccess(email: String, password: String, body: TokenResponse) {
        prefs.saveTokens(body.access_token, body.refresh_token)
        prefs.saveActiveUser(email)

        val user = dbManager.getUser(email)
        if (user == null) {
            dbManager.insertUser(
                fisrtname = body.user_info.firstname,
                father_lastname = body.user_info.father_lastname,
                mother_lastname = body.user_info.mother_lastname,
                email = email,
                password_hash = PasswordHasher.hash(password)
            )
            return
        }
        dbManager.updateUserData(
            email = email,
            firstname = body.user_info.firstname,
            fatherLastname = body.user_info.father_lastname,
            motherLastname = body.user_info.mother_lastname,
        )
        // Contraseña cambiada en el servidor o hash antiguo (SHA-256): se guarda el bcrypt actual
        if (PasswordHasher.needsRehash(user.password_hash) || !PasswordHasher.verify(password, user.password_hash)) {
            dbManager.updateUserPassword(email, PasswordHasher.hash(password))
        }
    }

    // Sin conexión: solo cuentas que ya ingresaron online en este teléfono
    private fun loginLocal(email: String, password: String): Result<LoginResponseLocal> {
        val local = dbManager.getUser(email)
        if (local == null || !PasswordHasher.verify(password, local.password_hash)) {
            return Result.failure(Exception("Credenciales locales inválidas"))
        }
        if (PasswordHasher.needsRehash(local.password_hash)) {
            dbManager.updateUserPassword(local.email, PasswordHasher.hash(password))
        }
        return Result.success(LoginResponseLocal.Local(local.email, local.firstname))
    }

    // Restaurar sesión en Splash: si hay tokens e internet, intentar refresh -> Authenticated; si no -> Unauthenticated
    suspend fun restoreSession(): SessionResult {
        val refresh = prefs.getRefreshToken()
        if (refresh.isNullOrBlank()) return SessionResult.Unauthenticated
        if (!hasNetwork()) return SessionResult.Unauthenticated

        return try {
            val resp = api.refresh(refresh)
            if (resp.isSuccessful && resp.body() != null) {
                val body = resp.body()!!
                prefs.saveTokens(body.access_token, body.refresh_token)
                SessionResult.Authenticated
            } else {
                // Token vencido o contraseña cambiada en otro dispositivo: hay que volver a ingresar
                prefs.clearTokens()
                SessionResult.Unauthenticated
            }
        } catch (e : Exception) {
            SessionResult.Unauthenticated
        }
    }

    fun logout() {
        prefs.clearTokens()
        prefs.clearActiveUser()
    }

    suspend fun resendVerification(email: String): Response<Unit> {
        return api.resendVerification(ResendVerificationRequest(normalizeEmail(email)))
    }

    suspend fun forgotPassword(email: String): Response<Unit> {
        return api.forgotPassword(mapOf("email" to normalizeEmail(email)))
    }
}

sealed class LoginResponseLocal{
    data class Remote(val email: String, val name: String): LoginResponseLocal()
    data class Local(val email: String, val name: String): LoginResponseLocal()
}
