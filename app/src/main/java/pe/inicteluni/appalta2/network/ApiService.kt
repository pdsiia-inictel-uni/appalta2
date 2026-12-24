package pe.inicteluni.appalta2.network

import pe.inicteluni.appalta2.data.models.DetectedLeafConditionSyncItem
import pe.inicteluni.appalta2.data.models.DiagnosisSyncRequest
import pe.inicteluni.appalta2.data.models.DiagnosisSyncResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import kotlin.math.roundToInt

data class LoginRequest(
    val email: String,
    val password: String
)

data class RegisterRequest(
    val email: String,
    val password: String,
    val firstname: String,
    val father_lastname: String,
    val mother_lastname: String,
    val document_of_identity: String,
    val cellphone: String
)

data class UserInfo(
    val firstname: String,
    val father_lastname: String,
    val mother_lastname: String,
    val email: String
)
data class TokenResponse(
    val access_token: String,
    val refresh_token: String,
    val user_info: UserInfo
)

data class ResendVerificationRequest(
    val email: String
)

data class SensorMeasurementResponse(
    val sensor_code: String,
    val value: Double
)

data class StationResponse(
    val station_code: String,
    val name: String,
    val measurement_timestamp: Long?,
    val online: Boolean?,
    val latitude: Double?,
    val longitude: Double?,
    val battery_level: Double?,
    val measurements: List<SensorMeasurementResponse>

)

fun StationResponse.getMeasurement(sensorCode: String): Double? {
    return measurements
        .firstOrNull { it.sensor_code == sensorCode }
        ?.value
}

fun StationResponse.temperature() =
    getMeasurement("ambient_temperature")

fun StationResponse.humidity() =
    getMeasurement("ambient_humidity")

fun StationResponse.pressure() =
    getMeasurement("atmospheric_pressure")

fun StationResponse.soilTemperature() =
    getMeasurement("soil_temperature")

fun StationResponse.soilMoisture() =
    getMeasurement("soil_moisture")

fun StationResponse.soilPh() =
    getMeasurement("soil_ph")

// La estación reporta la batería en % (0–100); null si aún no envió datos
fun StationResponse.batteryPercent(): Int? =
    battery_level?.roundToInt()?.coerceIn(0, 100)

data class SensorMeasurementHistoryItem(
    val timestamp: Long,
    val value: Double
)

data class SensorMeasurementHistoryResponse(
    val station_code: String,
    val sensor_code: String,
    val measurements: List<SensorMeasurementHistoryItem>
)

data class TreesSyncRequest(
    val trees: List<TreeSyncItem>
)

data class TreeSyncItem(
    val client_uuid: String,
    val code: String,
    val field_code: String,
    val local_number: Int,
    val description: String?,
    val latitude: Double?,
    val longitude: Double?,
    val location_accuracy: Double?,
    val created_at: String
)

data class TreesSyncResponse(
    val total_received: Int,
    val total_registered: Int,
    val total_failed: Int,
    val results: List<TreeSyncItemResult>
)

data class TreeSyncItemResult(
    val client_uuid: String,
    val id_tree: Int?,
    val sync_status: String,
    val message: String
)

data class DiagnosisSyncRequest(
    val diagnoses: List<DiagnosisSyncItem>
)

data class DiagnosisSyncItem(
    val diagnosis_client_uuid: String,
    val created_date: String,
    val tree_client_uuid: String?,
    val side_leaf: String,
    val detected_leaf_conditions: List<DetectedLeafConditionSyncItem>,
    val image_metadata: ImageMetadataSyncItem
)

data class ImageMetadataSyncItem(
    val image_client_uuid: String,
    val captured_at: String,
    val latitude: Double?,
    val longitude: Double?,
    val location_accuracy: Double?
)

interface ApiService {
    @POST("v1/user/register")
    suspend fun register(@Body request: RegisterRequest): Response<Unit>

    @POST("v1/user/login")
    suspend fun login(@Body request: LoginRequest): Response<TokenResponse>

    @POST("v1/user/refresh")
    suspend fun refresh(@Body request: String): Response<TokenResponse>

    @POST("v1/user/resend-verification")
    suspend fun resendVerification(@Body request: ResendVerificationRequest): Response<Unit>

    @POST("v1/user/password/forgot")
    suspend fun forgotPassword(@Body request: Map<String, String>): Response<Unit>

    @GET("v1/stations")
    suspend fun getStations(): Response<List<StationResponse>>

    @GET("v1/stations/{station_code}/latest")
    suspend fun getLatestStation(
        @Path("station_code") stationCode: String
    ): Response<StationResponse>

    @GET("v1/stations/{station_code}/sensors/{sensor_code}/measurements")
    suspend fun getSensorHistory(
        @Path("station_code") stationCode: String,
        @Path("sensor_code") sensorCode: String,
        @Query("start_time") startTime: Long? = null,
        @Query("end_time") endTime: Long? = null,
        @Query("limit") limit: Int? = null
    ): Response<SensorMeasurementHistoryResponse>
    // Sincronización de diagnósticos: solo metadatos.
    @POST("v1/diagnoses/sync/metadata")
    suspend fun syncDiagnosisMetadata(
        @Header("Authorization") token: String,
        @Body request: DiagnosisSyncRequest
    ): Response<DiagnosisSyncResponse>

    @POST("v1/diagnoses/sync/trees/metadata")
    suspend fun syncTreesMetadata(
        @Header("Authorization") token: String,
        @Body request: TreesSyncRequest
    ): Response<TreesSyncResponse>

}
