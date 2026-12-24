package pe.inicteluni.appalta2.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

class ImageLocationManager(context: Context) {

    private val appContext = context.applicationContext

    private val fusedLocationClient =
        LocationServices.getFusedLocationProviderClient(appContext)

    companion object {
        private const val TAG = "ImageLocationManager"
    }
    suspend fun getDeviceLocation(
        targetAccuracy: Float = 15f,
        timeoutMillis: Long = 30000L,
        onAccuracyUpdate: ((Float) -> Unit)? = null
    ): ImageLocation? {

        // 1. Verificar permiso de ubicación precisa
        val fineGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!fineGranted) {
            Log.w(TAG, "Se requiere permiso de ubicación precisa")
            return null
        }

        // 2. Configurar solicitud GPS
        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            1000L
        )
            .setMinUpdateIntervalMillis(500L)
            .setWaitForAccurateLocation(true)
            .build()

        var bestLocation: Location? = null

        // 3. Obtener actualizaciones GPS
        return try {

            val reachedTargetLocation = withTimeoutOrNull(timeoutMillis) {

                suspendCancellableCoroutine<Location?> { continuation ->

                    val callback = object : LocationCallback() {

                        override fun onLocationResult(
                            locationResult: LocationResult
                        ) {
                            for (location in locationResult.locations) {

                                if (!location.hasAccuracy()) continue

                                if (
                                    location.latitude !in -90.0..90.0 ||
                                    location.longitude !in -180.0..180.0
                                ) {
                                    continue
                                }

                                // Conservar y reportar la mejor precisión obtenida
                                if (
                                    bestLocation == null ||
                                    location.accuracy < bestLocation!!.accuracy
                                ) {
                                    bestLocation = location
                                    onAccuracyUpdate?.invoke(location.accuracy)

                                }

                                // Finalizar al alcanzar precisión deseada
                                if (location.accuracy <= targetAccuracy) {
                                    if (continuation.isActive) {
                                        continuation.resume(location)
                                    }
                                    return
                                }
                            }
                        }
                    }

                    // Limpiar actualizaciones GPS al cancelar o finalizar
                    continuation.invokeOnCancellation {
                        fusedLocationClient.removeLocationUpdates(callback)
                    }

                    try {
                        fusedLocationClient.requestLocationUpdates(
                            locationRequest,
                            callback,
                            Looper.getMainLooper()
                        )
                            .addOnFailureListener { exception ->
                                Log.e(
                                    TAG,
                                    "Error solicitando actualizaciones GPS",
                                    exception
                                )
                                if (continuation.isActive) {
                                    continuation.resume(bestLocation)
                                }
                            }
                    } catch (e: SecurityException) {
                        Log.e(TAG, "Permiso GPS no disponible", e)
                        if (continuation.isActive) {
                            continuation.resume(bestLocation)
                        }
                    }
                }
            }

            // Usar la ubicación que cumplió el objetivo o, si venció el tiempo, la mejor obtenida
            val finalLocation = reachedTargetLocation ?: bestLocation

            // 4. Convertir resultado a nuestro modelo
            finalLocation?.let {
                ImageLocation(
                    latitude = it.latitude,
                    longitude = it.longitude,
                    accuracy = it.accuracy,
                    source = "device_gps",
                    capturedAt = it.time
                )
            } ?: run {
                Log.w(TAG, "No se pudo obtener ubicación GPS")
                null
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo ubicación", e)
            null
        }
    }

    // 2. Obtener ubicación desde metadatos EXIF
    fun getExifLocation(uri: Uri): ImageLocation? {

        return try {

            appContext.contentResolver
                .openInputStream(uri)?.use { inputStream ->

                    val exif = ExifInterface(inputStream)

                    val coordinates = exif.latLong

                    coordinates?.let {

                        ImageLocation(
                            latitude = it[0],
                            longitude = it[1],
                            accuracy = null,
                            source = "image_exif",
                            capturedAt = null
                        )
                    }
                }

        } catch (e: Exception) {

            Log.e(TAG, "Error leyendo ubicación EXIF", e)
            null
        }
    }

}
