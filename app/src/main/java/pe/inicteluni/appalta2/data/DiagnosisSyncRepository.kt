package pe.inicteluni.appalta2.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pe.inicteluni.appalta2.data.db.DatabaseManager
import pe.inicteluni.appalta2.data.db.SharedPrefManager
import pe.inicteluni.appalta2.data.models.*
import pe.inicteluni.appalta2.network.ApiService
import pe.inicteluni.appalta2.network.TreeSyncItem
import pe.inicteluni.appalta2.network.TreesSyncRequest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class SyncSummary(
    val total: Int,
    val synced: Int,
    val failed: Int,
    val message: String
)

class DiagnosisSyncRepository(
    private val dbManager: DatabaseManager,
    prefs: SharedPrefManager,
    private val api: ApiService
) {
    private val session = SessionTokens(api, prefs)

    companion object {
        private const val TAG = "DIAGNOSIS_SYNC"
        private const val BATCH_SIZE = 5
        private const val NO_SESSION = "No existe una sesión activa. Inicia sesión nuevamente."
        private val SYNCED_STATUSES = setOf("DATA_SYNCED", "SYNCED")
    }

    // Sincronización completa

    suspend fun synchronizeAllPendingData(
        userId: Long,
        onProgress: (Int, Int, String) -> Unit
    ): SyncSummary = withContext(Dispatchers.IO) {

        // Primero árboles
        val treeSummary = synchronizePendingTrees(
            userId = userId,
            onProgress = onProgress
        )

        // Si existen árboles pendientes que fallaron,
        // no continuamos con diagnósticos asociados a ellos.
        if (treeSummary.failed > 0) {
            return@withContext SyncSummary(
                total = treeSummary.total,
                synced = treeSummary.synced,
                failed = treeSummary.failed,
                message = "La sincronización de árboles tuvo errores. " +
                        "Se deben resolver antes de sincronizar los diagnósticos."
            )
        }

        // Después diagnósticos
        val diagnosisSummary = synchronizePendingDiagnoses(
            userId = userId,
            onProgress = onProgress
        )

        val total = treeSummary.total + diagnosisSummary.total
        val synced = treeSummary.synced + diagnosisSummary.synced
        val failed = treeSummary.failed + diagnosisSummary.failed

        SyncSummary(
            total = total,
            synced = synced,
            failed = failed,
            message = if (failed == 0) {
                "Sincronización completada correctamente."
            } else {
                "Sincronización parcial. Algunos registros requieren reintento."
            }
        )
    }

    // Sincronizar árboles

    suspend fun synchronizePendingTrees(
        userId: Long,
        onProgress: (Int, Int, String) -> Unit
    ): SyncSummary = withContext(Dispatchers.IO) {

        val pending = dbManager.getPendingTreesForSync(userId)

        if (pending.isEmpty()) {
            return@withContext SyncSummary(
                total = 0,
                synced = 0,
                failed = 0,
                message = "No hay árboles pendientes."
            )
        }

        var syncedCount = 0
        var failedCount = 0

        val batches = pending.chunked(BATCH_SIZE)

        batches.forEachIndexed { batchIndex, batch ->

            try {

                val request = TreesSyncRequest(
                    trees = batch.map { tree ->

                        TreeSyncItem(
                            client_uuid = tree.clientUuid,
                            code = tree.code,
                            field_code = tree.fieldCode,
                            local_number = tree.localNumber,
                            description = tree.description,
                            latitude = tree.latitude,
                            longitude = tree.longitude,
                            location_accuracy = tree.locationAccuracy,
                            created_at = toIsoDate(tree.createdAt)
                        )
                    }
                )

                val response = session.call { api.syncTreesMetadata(it, request) }
                    ?: throw IllegalStateException(NO_SESSION)

                if (!response.isSuccessful) {
                    throw Exception(
                        "Error sincronizando árboles: HTTP ${response.code()}"
                    )
                }

                val body = response.body()
                    ?: throw Exception("Respuesta vacía del servidor.")

                if (body.total_received != batch.size) {
                    throw Exception(
                        "Cantidad de árboles recibidos diferente a la enviada."
                    )
                }

                val processed = mutableSetOf<String>()

                body.results.forEach { item ->

                    val local = batch.firstOrNull {
                        it.clientUuid == item.client_uuid
                    } ?: return@forEach

                    if (!processed.add(item.client_uuid)) {
                        return@forEach
                    }

                    if (
                        item.sync_status in SYNCED_STATUSES &&
                        item.id_tree != null
                    ) {

                        val updated = dbManager.updateTreeServerId(
                            local.id,
                            item.id_tree
                        )

                        if (updated) {
                            syncedCount++
                        } else {
                            failedCount++
                            dbManager.updateTreeSyncStatus(
                                local.id,
                                "ERROR"
                            )
                        }

                    } else {

                        failedCount++

                        dbManager.updateTreeSyncStatus(
                            local.id,
                            "ERROR"
                        )

                        Log.e(
                            TAG,
                            "Error sincronizando árbol ${local.code}: ${item.message}"
                        )
                    }
                }

                // Si el backend no devuelve algún resultado,
                // se considera fallo para ese árbol.
                batch.filter {
                    it.clientUuid !in processed
                }.forEach { tree ->

                    failedCount++

                    dbManager.updateTreeSyncStatus(
                        tree.id,
                        "ERROR"
                    )
                }

            } catch (e: Exception) {

                Log.e(TAG, "Error enviando lote de árboles", e)

                batch.forEach { tree ->

                    failedCount++

                    dbManager.updateTreeSyncStatus(
                        tree.id,
                        "ERROR"
                    )
                }
            }

            onProgress(
                syncedCount + failedCount,
                pending.size,
                "Sincronizando árboles: lote ${batchIndex + 1} de ${batches.size}"
            )
        }

        SyncSummary(
            total = pending.size,
            synced = syncedCount,
            failed = failedCount,
            message = if (failedCount == 0) {
                "Árboles sincronizados correctamente."
            } else {
                "Algunos árboles no pudieron sincronizarse."
            }
        )
    }

    // Sincronizar diagnósticos

    suspend fun synchronizePendingDiagnoses(
        userId: Long,
        onProgress: (Int, Int, String) -> Unit
    ): SyncSummary = withContext(Dispatchers.IO) {

        val pending = dbManager.getPendingDiagnosesForSync(userId)

        if (pending.isEmpty()) {
            return@withContext SyncSummary(
                total = 0,
                synced = 0,
                failed = 0,
                message = "No hay diagnósticos pendientes."
            )
        }

        var syncedCount = 0
        var failedCount = 0

        val batches = pending.chunked(BATCH_SIZE)

        batches.forEachIndexed { batchIndex, batch ->

            try {

                val request = DiagnosisSyncRequest(
                    diagnoses = batch.map { diagnosis ->

                        DiagnosisSyncItem(
                            diagnosis_client_uuid = diagnosis.diagnosisUuid,
                            created_date = toIsoDate(diagnosis.createdDate),

                            // UUID del árbol local.
                            // Puede ser null si el diagnóstico
                            // todavía no tiene un árbol asignado.
                            tree_client_uuid = diagnosis.treeClientUuid,

                            side_leaf = diagnosis.sideLeaf,

                            detected_leaf_conditions =
                                diagnosis.detectedLeafConditions,

                            image_metadata = ImageMetadataSyncItem(
                                image_client_uuid = diagnosis.imageUuid,
                                captured_at = toIsoDate(diagnosis.capturedAt),
                                latitude = diagnosis.latitude,
                                longitude = diagnosis.longitude,
                                location_accuracy = diagnosis.locationAccuracy
                            )
                        )
                    }
                )

                val response = session.call { api.syncDiagnosisMetadata(it, request) }
                    ?: throw IllegalStateException(NO_SESSION)

                if (!response.isSuccessful) {
                    throw Exception(
                        "Error sincronizando diagnósticos: HTTP ${response.code()}"
                    )
                }

                val body = response.body()
                    ?: throw Exception("Respuesta vacía del servidor.")

                if (body.total_received != batch.size) {
                    throw Exception(
                        "Cantidad de diagnósticos recibidos diferente a la enviada."
                    )
                }

                val processed = mutableSetOf<String>()

                body.results.forEach { item ->

                    val local = batch.firstOrNull {
                        it.diagnosisUuid == item.diagnosis_client_uuid
                    } ?: return@forEach

                    if (!processed.add(item.diagnosis_client_uuid)) {
                        return@forEach
                    }

                    if (
                        item.sync_status in SYNCED_STATUSES &&
                        item.id_diagnosis != null
                    ) {

                        val updated = dbManager.updateDiagnosisServerId(
                            local.diagnosisId,
                            item.id_diagnosis
                        )

                        if (updated) {
                            syncedCount++
                        } else {
                            failedCount++

                            dbManager.updateDiagnosisSyncStatus(
                                local.diagnosisId,
                                "ERROR"
                            )
                        }

                    } else {

                        failedCount++

                        dbManager.updateDiagnosisSyncStatus(
                            local.diagnosisId,
                            "ERROR"
                        )

                        Log.e(
                            TAG,
                            "Error sincronizando diagnóstico: ${item.message}"
                        )
                    }
                }

                // Detectar resultados faltantes
                batch.filter {
                    it.diagnosisUuid !in processed
                }.forEach { diagnosis ->

                    failedCount++

                    dbManager.updateDiagnosisSyncStatus(
                        diagnosis.diagnosisId,
                        "ERROR"
                    )
                }

            } catch (e: Exception) {

                Log.e(TAG, "Error enviando lote de diagnósticos", e)

                batch.forEach { diagnosis ->

                    failedCount++

                    dbManager.updateDiagnosisSyncStatus(
                        diagnosis.diagnosisId,
                        "ERROR"
                    )
                }
            }

            onProgress(
                syncedCount + failedCount,
                pending.size,
                "Sincronizando diagnósticos: lote ${batchIndex + 1} de ${batches.size}"
            )
        }

        SyncSummary(
            total = pending.size,
            synced = syncedCount,
            failed = failedCount,
            message = if (failedCount == 0) {
                "Diagnósticos sincronizados correctamente."
            } else {
                "Algunos diagnósticos no pudieron sincronizarse."
            }
        )
    }

    // Fechas

    private fun toIsoDate(timestamp: Long): String {

        val formatter = SimpleDateFormat(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            Locale.US
        )

        formatter.timeZone = TimeZone.getTimeZone("UTC")

        return formatter.format(Date(timestamp))
    }
}
