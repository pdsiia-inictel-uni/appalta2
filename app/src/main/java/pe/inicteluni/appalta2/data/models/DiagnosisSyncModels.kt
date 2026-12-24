package pe.inicteluni.appalta2.data.models


import com.google.gson.annotations.SerializedName




data class LocalDiagnosisSync(
    val diagnosisId: Long,
    val diagnosisUuid: String,
    val imageUuid: String,
    val createdDate: Long,
    val capturedAt: Long,
    val optimizedImagePath: String,
    val latitude: Double?,
    val longitude: Double?,
    val locationAccuracy: Double?,
    val serverDiagnosisId: Long?,
    val serverImageId: Long?,
    val imageSyncStatus: String,
    val diagnosisSyncStatus: String,
    val sideLeaf: String,
    val treeClientUuid: String?,
    val detectedLeafConditions: List<DetectedLeafConditionSyncItem>
)

data class DiagnosisSyncRequest(
    val diagnoses: List<DiagnosisSyncItem>
)

data class DiagnosisSyncItem(
    @SerializedName("diagnosis_client_uuid")
    val diagnosis_client_uuid: String,

    @SerializedName("created_date")
    val created_date: String,

    @SerializedName("tree_client_uuid")
    val tree_client_uuid: String?,

    @SerializedName("side_leaf")
    val side_leaf: String,

    @SerializedName("detected_leaf_conditions")
    val detected_leaf_conditions: List<DetectedLeafConditionSyncItem>,

    @SerializedName("image_metadata")
    val image_metadata: ImageMetadataSyncItem
)

data class ImageMetadataSyncItem(
    @SerializedName("image_client_uuid")
    val image_client_uuid: String,

    @SerializedName("captured_at")
    val captured_at: String,

    @SerializedName("latitude")
    val latitude: Double?,

    @SerializedName("longitude")
    val longitude: Double?,

    @SerializedName("location_accuracy")
    val location_accuracy: Double?
)
data class DetectedLeafConditionSyncItem(
    val id_class_model: Int,
    val probability: Double
)

data class DiagnosisSyncResponse(
    val total_received: Int,
    val total_registered: Int,
    val total_failed: Int,
    val results: List<DiagnosisDataSyncItemResult>
)

data class DiagnosisDataSyncItemResult(

    @SerializedName("diagnosis_client_uuid")
    val diagnosis_client_uuid: String,

    @SerializedName("image_client_uuid")
    val image_client_uuid: String,

    @SerializedName("sync_status")
    val sync_status: String,

    @SerializedName("image_status")
    val image_status: String? = null,

    @SerializedName("id_diagnosis")
    val id_diagnosis: Int? = null,

    @SerializedName("id_image")
    val id_image: Int? = null,

    val message: String
)
