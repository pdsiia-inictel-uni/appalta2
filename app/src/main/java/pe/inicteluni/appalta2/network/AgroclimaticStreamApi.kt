package pe.inicteluni.appalta2.network

import okhttp3.ResponseBody
import pe.inicteluni.appalta2.data.models.VisionDiagnosisRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Streaming

interface AgroclimaticStreamApi {

    @Streaming
    @Headers("Accept: text/event-stream")
    @POST("v1/agroclimatic-reports/generate/stream")
    suspend fun generateReportStream(
        @Header("Authorization") authorization: String,
        @Body request: VisionDiagnosisRequest
    ): Response<ResponseBody>
}
