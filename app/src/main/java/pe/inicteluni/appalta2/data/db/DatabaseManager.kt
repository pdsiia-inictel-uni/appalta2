package pe.inicteluni.appalta2.data.db

import android.content.Context
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.core.database.getDoubleOrNull
import androidx.core.database.getLongOrNull
import androidx.core.database.getStringOrNull
import pe.inicteluni.appalta2.data.models.CropFieldLocal
import pe.inicteluni.appalta2.data.models.DetectedLeafConditionSyncItem
import pe.inicteluni.appalta2.data.models.DiagnoseClass
import pe.inicteluni.appalta2.data.models.Diagnostico
import pe.inicteluni.appalta2.data.models.LocalDiagnosisSync
import pe.inicteluni.appalta2.data.models.MonitoringConditionSummary
import pe.inicteluni.appalta2.data.models.MonitoringLeafLocal
import pe.inicteluni.appalta2.data.models.MonitoringTreeLocal
import pe.inicteluni.appalta2.data.models.User
import java.util.UUID

data class DiagnosisTreeInfo(
    val id: Long,
    val code: String,
    val cropFieldId: Long,
    val parcelName: String?
)

data class LeafConditionUI(
    val clase: DiagnoseClass,
    val probabilidad: Float // Ejemplo: 0.94f
)

data class LocalTree(
    val id: Long,
    val clientUuid: String,
    val serverTreeId: Long?,
    val code: String,
    val cropFieldId: Long,
    val fieldCode: String,
    val localNumber: Int,
    val description: String?,
    val latitude: Double?,
    val longitude: Double?,
    val locationAccuracy: Double?,
    val createdAt: Long
)

data class DiagnosisLocation(
    val imageId: Long,
    val latitude: Double?,
    val longitude: Double?,
    val accuracy: Float?,
    val source: String?
)

data class RecentMonitoringLocal(
    val cropFieldId: Long,
    val parcelName: String,
    val dateKey: String,
    val capturedAt: Long,
    val treesCount: Int,
    val leavesCount: Int,
    val conditionsCount: Int
)

class DatabaseManager(context: Context){
    private val dbHelper = AppDatabase(context)

    fun insertImage(
        filePath: String,
        optimizedFilePath: String? = null,
        capturedAt: Long,
        clientUuid: String = UUID.randomUUID().toString(),
        latitude: Double? = null,
        longitude: Double? = null,
        locationAccuracy: Float? = null,
        locationSource: String? = null,
        imageType: String = "LEAF"
    ): Long {

        val db = dbHelper.writableDatabase

        return try {
            val values = ContentValues().apply {

                // Ruta y fecha de imagen
                put("file_path", filePath)

                if (optimizedFilePath != null) {
                    put("optimized_file_path", optimizedFilePath)
                } else {
                    putNull("optimized_file_path")
                }

                put("captured_at", capturedAt)

                // ID local asociado a la imagen
                put("client_uuid", clientUuid)

                // Coordenadas
                if (latitude != null) put("latitude", latitude)
                else putNull("latitude")

                if (longitude != null) put("longitude", longitude)
                else putNull("longitude")

                // Información de precisión y origen
                if (locationAccuracy != null) {
                    put("location_accuracy", locationAccuracy.toDouble())
                } else {
                    putNull("location_accuracy")
                }

                if (locationSource != null) {
                    put("location_source", locationSource)
                } else {
                    putNull("location_source")
                }

                // Tipo de imagen
                put("image_type", imageType)

                // Información de sincronización
                put("optimized_sync_status", "PENDING")
                put("original_sync_status", "PENDING")
                putNull("server_image_id")
            }
            val result = db.insertOrThrow("images_metadata", null, values)

            result

        } catch (e: Exception) {
            Log.e("DB_IMAGE", "Error insertando imagen", e)
            -1L
        }
    }

    fun deleteDiagnoses(ids: List<Long>): Int {

        if (ids.isEmpty()) return 0

        val db = dbHelper.writableDatabase

        try {
            db.beginTransaction()

            val placeholders = ids.joinToString(",") { "?" }
            val args = ids.map { it.toString() }.toTypedArray()

            // 1. Obtener los IDs de las imágenes asociadas
            val imageIds = mutableListOf<Long>()

            db.rawQuery(
                """
            SELECT id_image
            FROM diagnoses
            WHERE id IN ($placeholders)
            """.trimIndent(),
                args
            ).use { cursor ->

                while (cursor.moveToNext()) {
                    imageIds.add(cursor.getLong(0))
                }
            }

            // 2. Eliminar diagnósticos.
            // Los síntomas se eliminan automáticamente
            // si tienen ON DELETE CASCADE.
            val deleted = db.delete(
                "diagnoses",
                "id IN ($placeholders)",
                args
            )

            // 3. Eliminar imágenes asociadas
            if (imageIds.isNotEmpty()) {
                val imagePlaceholders =
                    imageIds.joinToString(",") { "?" }

                db.delete(
                    "images_metadata",
                    "id IN ($imagePlaceholders)",
                    imageIds.map { it.toString() }.toTypedArray()
                )
            }

            db.setTransactionSuccessful()

            return deleted

        } catch (e: Exception) {
            Log.e("DB_DIAGNOSIS", "Error eliminando diagnósticos", e)
            return 0

        } finally {
            db.endTransaction()
        }
    }

    fun insertDiagnosis(
        creationDate: Long,
        idImage: Long,
        idUser: Long,
        side_leaf: String,
        clientUuid: String = UUID.randomUUID().toString()
    ): Long {

        val db = dbHelper.writableDatabase

        return try {
            val values = ContentValues().apply {
                put("client_uuid", clientUuid)
                putNull("server_id")

                put("created_date", creationDate)

                put("side_leaf", side_leaf)
                put("id_image", idImage)
                put("id_user", idUser)

                put("sync_status", "LOCAL")

                put("source", "LOCAL")
            }

            val result = db.insertOrThrow(
                "diagnoses",
                null,
                values
            )

            result

        } catch (e: Exception) {
            Log.e("DB_DIAGNOSIS", "Error insertando diagnóstico", e)
            -1L
        }
    }

    // 2. Guarda cada plaga encontrada asociada a ese evento
    fun insertDetectedLeafCondition(
        id_diagnosis: Long,
        id_condition: Long,
        probability: Float
    ): Long {
        val db = dbHelper.writableDatabase
        val values = ContentValues().apply {
            put("id_diagnosis", id_diagnosis)
            put("id_condition", id_condition)
            put("probability", probability)
        }

        val result = db.insert("detected_leaf_conditions", null, values)
        db.close()
        return result
    }

    fun getDiagnosesByUser(user_id: Long): List<Diagnostico> {
        val list_diagnose = mutableListOf<Diagnostico>()
        val db = dbHelper.readableDatabase

        val query = """
        SELECT 
            d.id as id_diagnoses,
            d.created_date,
            det.probability,
            c.name AS class,
            c.description AS description,
            i.file_path AS file_path,
            c.id_class_model AS id_class_model
        FROM diagnoses d
        INNER JOIN detected_leaf_conditions det 
            ON d.id = det.id_diagnosis
        INNER JOIN leaf_conditions c 
            ON det.id_condition = c.id
        INNER JOIN images_metadata i 
            ON d.id_image = i.id
        WHERE d.id_user = ?
        ORDER BY d.created_date DESC, det.probability  DESC
    """.trimIndent()

        val cursor = db.rawQuery(query, arrayOf(user_id.toString()))

        if (cursor.moveToFirst()) {
            do {
                val diagnostico = Diagnostico(
                    id = cursor.getInt(
                        cursor.getColumnIndexOrThrow("id_diagnoses")
                    ),
                    creation_date = cursor.getLong(
                        cursor.getColumnIndexOrThrow("created_date")
                    ),
                    title = cursor.getString(
                        cursor.getColumnIndexOrThrow("class")
                    ),
                    image_path = cursor.getString(
                        cursor.getColumnIndexOrThrow("file_path")
                    ),
                    id_model_class = cursor.getInt(
                        cursor.getColumnIndexOrThrow("id_class_model")
                    ),
                    description = cursor.getString(
                        cursor.getColumnIndexOrThrow("description")
                    )
                )

                list_diagnose.add(diagnostico)

            } while (cursor.moveToNext())
        }

        cursor.close()
        db.close()

        return list_diagnose
    }

    fun getAllDiagnoseClass(): List<DiagnoseClass> {

        val db = dbHelper.readableDatabase
        val list = mutableListOf<DiagnoseClass>()

        val cursor = db.rawQuery(
            "SELECT * FROM leaf_conditions ORDER BY id",
            null
        )

        cursor.use {

            if (it.moveToFirst()) {
                do {

                    val idCondition = it.getLong(
                        it.getColumnIndexOrThrow("id")
                    )

                    // Obtener las recomendaciones asociadas
                    val recommendations = mutableListOf<Pair<String?, String?>>()

                    val recCursor = db.rawQuery(
                        """
                    SELECT title_recommendation, recommendation
                    FROM general_recomendations
                    WHERE id_condition = ?
                    ORDER BY id
                    """.trimIndent(),
                        arrayOf(idCondition.toString())
                    )

                    recCursor.use { rec ->
                        if (rec.moveToFirst()) {
                            do {
                                recommendations.add(
                                    Pair(
                                        rec.getString(0),
                                        rec.getString(1)
                                    )
                                )
                            } while (rec.moveToNext())
                        }
                    }

                    // Crear objeto DiagnoseClass
                    val diagnoseClass = DiagnoseClass(
                        id = idCondition,
                        idModelClass = it.getInt(
                            it.getColumnIndexOrThrow("id_class_model")
                        ),
                        name = it.getString(
                            it.getColumnIndexOrThrow("name")
                        ),
                        description = it.getString(
                            it.getColumnIndexOrThrow("description")
                        ),
                        pest_taxonomy = it.getStringOrNull(
                            it.getColumnIndexOrThrow("pest_taxonomy")
                        ),

                        titulo_recomendacion_1 = recommendations.getOrNull(0)?.first,
                        recomendacion_1 = recommendations.getOrNull(0)?.second,

                        titulo_recomendacion_2 = recommendations.getOrNull(1)?.first,
                        recomendacion_2 = recommendations.getOrNull(1)?.second,

                        titulo_recomendacion_3 = recommendations.getOrNull(2)?.first,
                        recomendacion_3 = recommendations.getOrNull(2)?.second
                    )

                    list.add(diagnoseClass)

                } while (it.moveToNext())
            }
        }

        return list
    }

    fun insertUser(email: String, password_hash : String, fisrtname: String? = null, father_lastname: String? = null, mother_lastname: String? = null): Boolean{
        val db = dbHelper.writableDatabase
        val values = ContentValues().apply {
            put("email", email)
            put("password_hash", password_hash)
            put("firstname", fisrtname)
            put("father_lastname", father_lastname)
            put("mother_lastname", mother_lastname)
        }

        return db.insert("users", null, values) != -1L
    }

    fun updateUserData(
        email: String,                 // se usa solo para identificar al usuario
        firstname: String? = null,
        fatherLastname: String? = null,
        motherLastname: String? = null
    ): Boolean {

        val db = dbHelper.writableDatabase
        val values = ContentValues()

        firstname?.let { values.put("firstname", it) }
        fatherLastname?.let { values.put("father_lastname", it) }
        motherLastname?.let { values.put("mother_lastname", it) }

        // si no hay nada que actualizar
        if (values.size() == 0) return false

        val rows = db.update(
            "users",
            values,
            "email = ? COLLATE NOCASE",
            arrayOf(email)
        )

        return rows > 0
    }

    fun updateUserPassword(
        email: String,
        newPasswordHash: String
    ): Boolean {

        val db = dbHelper.writableDatabase
        val values = ContentValues().apply {
            put("password_hash", newPasswordHash)
        }

        val rows = db.update(
            "users",
            values,
            "email = ? COLLATE NOCASE",
            arrayOf(email)
        )

        return rows > 0
    }

    // La contraseña no se compara en SQL: el hash bcrypt lleva sal, se verifica con PasswordHasher
    fun getUser(email: String): User? {
        val db = dbHelper.readableDatabase
        db.rawQuery("SELECT * FROM users WHERE email = ? COLLATE NOCASE", arrayOf(email.trim())).use { cursor ->
            if (!cursor.moveToFirst()) return null
            return User(
                id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                email = cursor.getString(cursor.getColumnIndexOrThrow("email")),
                password_hash = cursor.getString(cursor.getColumnIndexOrThrow("password_hash")) ?: "",
                firstname = cursor.getString(cursor.getColumnIndexOrThrow("firstname")) ?: "",
                father_lastname = cursor.getString(cursor.getColumnIndexOrThrow("father_lastname")) ?: "",
                mother_lastname = cursor.getString(cursor.getColumnIndexOrThrow("mother_lastname")) ?: ""
            )
        }
    }

    fun getConditionsByDiagnosis(id_diagnosis: Long): List<LeafConditionUI> {

        val list = mutableListOf<LeafConditionUI>()
        val db = dbHelper.readableDatabase

        // Obtener condiciones detectadas y sus probabilidades
        val query = """
        SELECT 
            c.id,
            c.id_class_model,
            c.name,
            c.pest_taxonomy,
            c.description,
            d.probability
        FROM detected_leaf_conditions d
        INNER JOIN leaf_conditions c ON d.id_condition = c.id
        WHERE d.id_diagnosis = ?
        ORDER BY d.probability DESC
    """.trimIndent()

        val cursor = db.rawQuery(
            query,
            arrayOf(id_diagnosis.toString())
        )

        cursor.use {

            if (it.moveToFirst()) {
                do {

                    val idCondition = it.getLong(
                        it.getColumnIndexOrThrow("id")
                    )

                    // Obtener recomendaciones de la condición
                    val recommendations = mutableListOf<Pair<String?, String?>>()

                    val recCursor = db.rawQuery(
                        """
                    SELECT title_recommendation, recommendation
                    FROM general_recomendations
                    WHERE id_condition = ?
                    ORDER BY id
                    """.trimIndent(),
                        arrayOf(idCondition.toString())
                    )

                    recCursor.use { rec ->
                        if (rec.moveToFirst()) {
                            do {
                                recommendations.add(
                                    Pair(
                                        rec.getString(0),
                                        rec.getString(1)
                                    )
                                )
                            } while (rec.moveToNext())
                        }
                    }

                    // Construir objeto DiagnoseClass
                    val clase = DiagnoseClass(
                        id = idCondition,

                        idModelClass = it.getInt(
                            it.getColumnIndexOrThrow("id_class_model")
                        ),

                        name = it.getString(
                            it.getColumnIndexOrThrow("name")
                        ),

                        pest_taxonomy = it.getStringOrNull(
                            it.getColumnIndexOrThrow("pest_taxonomy")
                        ),

                        description = it.getString(
                            it.getColumnIndexOrThrow("description")
                        ),

                        titulo_recomendacion_1 = recommendations.getOrNull(0)?.first,
                        recomendacion_1 = recommendations.getOrNull(0)?.second,

                        titulo_recomendacion_2 = recommendations.getOrNull(1)?.first,
                        recomendacion_2 = recommendations.getOrNull(1)?.second,

                        titulo_recomendacion_3 = recommendations.getOrNull(2)?.first,
                        recomendacion_3 = recommendations.getOrNull(2)?.second
                    )

                    // Obtener probabilidad
                    val probabilidad = it.getFloat(
                        it.getColumnIndexOrThrow("probability")
                    )

                    list.add(
                        LeafConditionUI(clase, probabilidad)
                    )

                } while (it.moveToNext())
            }
        }

        return list
    }

    fun updateDiagnosisSyncStatus(
        diagnosisId: Long,
        status: String
    ): Boolean {

        val db = dbHelper.writableDatabase

        val values = ContentValues().apply {
            put("sync_status", status)
        }

        return db.update(
            "diagnoses",
            values,
            "id = ?",
            arrayOf(diagnosisId.toString())
        ) > 0
    }

    fun updateDiagnosisServerId(
        diagnosisId: Long,
        serverId: Int
    ): Boolean {
        return try {
            val values = ContentValues().apply {
                put("server_id", serverId)
                put("sync_status", "DATA_SYNCED")
            }

            val rowsUpdated = dbHelper.writableDatabase.update(
                "diagnoses",
                values,
                "id = ?",
                arrayOf(diagnosisId.toString())
            )

            rowsUpdated > 0

        } catch (e: Exception) {
            false
        }
    }

    private fun getDeviceUuid(db: SQLiteDatabase): String {
        db.rawQuery(
            """
        SELECT setting_value
        FROM app_settings
        WHERE setting_key = ?
        """.trimIndent(),
            arrayOf("device_uuid")
        ).use { cursor ->

            if (cursor.moveToFirst()) {
                return cursor.getString(0)
            }
        }

        val deviceUuid = UUID.randomUUID().toString()

        val values = ContentValues().apply {
            put("setting_key", "device_uuid")
            put("setting_value", deviceUuid)
        }

        db.insertOrThrow("app_settings", null, values)

        return deviceUuid
    }

    fun getTreesByCropField(cropFieldId: Long): List<LocalTree> {

        val db = dbHelper.readableDatabase
        val trees = mutableListOf<LocalTree>()

        db.rawQuery(
            """
        SELECT
            t.id,
            t.client_uuid,
            t.server_id,
            t.code,
            t.crop_field_id,
            cf.field_code,
            t.local_number,
            t.description,
            t.latitude,
            t.longitude,
            t.location_accuracy,
            t.created_at
        FROM trees t
        INNER JOIN crop_fields cf ON t.crop_field_id = cf.id
        WHERE t.crop_field_id = ?
        ORDER BY t.local_number ASC
        """.trimIndent(),
            arrayOf(cropFieldId.toString())
        ).use { cursor ->

            while (cursor.moveToNext()) {

                trees.add(
                    LocalTree(
                        id = cursor.getLong(
                            cursor.getColumnIndexOrThrow("id")
                        ),
                        clientUuid = cursor.getString(
                            cursor.getColumnIndexOrThrow("client_uuid")
                        ),
                        serverTreeId = cursor.getLongOrNull(
                            cursor.getColumnIndexOrThrow("server_id")
                        ),
                        code = cursor.getString(
                            cursor.getColumnIndexOrThrow("code")
                        ),
                        cropFieldId = cursor.getLong(
                            cursor.getColumnIndexOrThrow("crop_field_id")
                        ),
                        fieldCode = cursor.getString(
                            cursor.getColumnIndexOrThrow("field_code")
                        ),
                        localNumber = cursor.getInt(
                            cursor.getColumnIndexOrThrow("local_number")
                        ),
                        description = cursor.getString(
                            cursor.getColumnIndexOrThrow("description")
                        ),
                        latitude = cursor.getDoubleOrNull(
                            cursor.getColumnIndexOrThrow("latitude")
                        ),
                        longitude = cursor.getDoubleOrNull(
                            cursor.getColumnIndexOrThrow("longitude")
                        ),
                        locationAccuracy = cursor.getDoubleOrNull(
                            cursor.getColumnIndexOrThrow("location_accuracy")
                        ),
                        createdAt = cursor.getLong(
                            cursor.getColumnIndexOrThrow("created_at")
                        )
                    )
                )
            }
        }

        return trees
    }

    fun getDiagnosisLocation(diagnosisId: Long): DiagnosisLocation? {
        val db = dbHelper.readableDatabase

        val query = """
        SELECT
            im.id AS image_id,
            im.latitude,
            im.longitude,
            im.location_accuracy,
            im.location_source
        FROM diagnoses d
        INNER JOIN images_metadata im
            ON d.id_image = im.id
        WHERE d.id = ?
        LIMIT 1
    """.trimIndent()

        return db.rawQuery(
            query,
            arrayOf(diagnosisId.toString())
        ).use { cursor ->

            if (!cursor.moveToFirst()) {
                return@use null
            }

            DiagnosisLocation(
                imageId = cursor.getLong(
                    cursor.getColumnIndexOrThrow("image_id")
                ),
                latitude = cursor.getDoubleOrNull(
                    cursor.getColumnIndexOrThrow("latitude")
                ),
                longitude = cursor.getDoubleOrNull(
                    cursor.getColumnIndexOrThrow("longitude")
                ),
                accuracy = cursor.getDoubleOrNull(
                    cursor.getColumnIndexOrThrow("location_accuracy")
                )?.toFloat(),
                source = cursor.getStringOrNull(
                    cursor.getColumnIndexOrThrow("location_source")
                )
            )
        }
    }

    fun previewNextTreeCode(cropFieldId: Long): String {

        val db = dbHelper.writableDatabase

        val deviceUuid = getDeviceUuid(db)
        val deviceSuffix = deviceUuid.take(4).uppercase()

        val nextNumber = db.rawQuery(
            """
        SELECT COALESCE(MAX(local_number), 0) + 1
        FROM trees
        WHERE crop_field_id = ?
        """.trimIndent(),
            arrayOf(cropFieldId.toString())
        ).use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }

        return "ARB-${nextNumber.toString().padStart(3, '0')}-$deviceSuffix"
    }

    fun insertTree(
        cropFieldId: Long,
        createdByUserId: Long,
        description: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        locationAccuracy: Float? = null,
        referenceImageId: Long? = null
    ): Long {

        val db = dbHelper.writableDatabase

        return try {

            db.beginTransaction()

            // Validar que las coordenadas sean consistentes.
            require(
                (latitude == null && longitude == null) ||
                        (latitude != null && longitude != null)
            ) {
                "Las coordenadas deben estar completas."
            }

            // UUID persistente del dispositivo.
            val deviceUuid = getDeviceUuid(db)
            val deviceSuffix = deviceUuid.take(4).uppercase()

            // Siguiente número dentro de la parcela.
            val nextNumber = db.rawQuery(
                """
            SELECT COALESCE(MAX(local_number), 0) + 1
            FROM trees
            WHERE crop_field_id = ?
            """.trimIndent(),
                arrayOf(cropFieldId.toString())
            ).use { cursor ->
                cursor.moveToFirst()
                cursor.getInt(0)
            }

            val code =
                "ARB-${nextNumber.toString().padStart(3, '0')}-$deviceSuffix"

            val clientUuid = UUID.randomUUID().toString()
            val currentTime = System.currentTimeMillis()

            val values = ContentValues().apply {

                put("client_uuid", clientUuid)
                put("code", code)

                put("crop_field_id", cropFieldId)
                put("local_number", nextNumber)

                put(
                    "description",
                    description?.takeIf { it.isNotBlank() }
                )

                // Ubicación heredada de la imagen del diagnóstico.
                if (latitude != null && longitude != null) {
                    put("latitude", latitude)
                    put("longitude", longitude)
                } else {
                    putNull("latitude")
                    putNull("longitude")
                }

                if (locationAccuracy != null) {
                    put("location_accuracy", locationAccuracy.toDouble())
                } else {
                    putNull("location_accuracy")
                }

                put("created_by_user_id", createdByUserId)

                put("created_at", currentTime)
                put("updated_at", currentTime)

                put("sync_status", "LOCAL")
                // La fotografía de referencia
                if (referenceImageId != null) {
                    put("reference_image_id", referenceImageId)
                } else {
                    putNull("reference_image_id")
                }
            }

            val treeId = db.insertOrThrow(
                "trees",
                null,
                values
            )

            db.setTransactionSuccessful()

            treeId

        } catch (e: Exception) {

            Log.e("DB_TREE", "Error creando árbol", e)
            -1L

        } finally {
            if (db.inTransaction()) {
                db.endTransaction()
            }
        }
    }

    fun updateDiagnosisTree(
        diagnosisId: Long,
        treeId: Long
    ): Boolean {

        if (diagnosisId <= 0 || treeId <= 0) return false

        val db = dbHelper.writableDatabase

        return try {
            db.beginTransaction()

            // Verificar que el diagnóstico exista.
            val diagnosisExists = db.rawQuery(
                """
            SELECT id
            FROM diagnoses
            WHERE id = ?
            """.trimIndent(),
                arrayOf(diagnosisId.toString())
            ).use { cursor ->
                cursor.moveToFirst()
            }

            // Verificar que el árbol exista.
            val treeExists = db.rawQuery(
                """
            SELECT id
            FROM trees
            WHERE id = ?
            """.trimIndent(),
                arrayOf(treeId.toString())
            ).use { cursor ->
                cursor.moveToFirst()
            }

            if (!diagnosisExists || !treeExists) {
                return false
            }

            val values = ContentValues().apply {
                put("id_tree", treeId)
            }

            val updatedRows = db.update(
                "diagnoses",
                values,
                "id = ?",
                arrayOf(diagnosisId.toString())
            )

            if (updatedRows > 0) {
                db.setTransactionSuccessful()
                true
            } else {
                false
            }

        } catch (e: Exception) {
            Log.e(
                "DB_DIAGNOSIS",
                "Error asociando árbol al diagnóstico",
                e
            )
            false

        } finally {
            if (db.inTransaction()) {
                db.endTransaction()
            }
        }
    }

    fun getTreeAssociatedWithDiagnosis(
        diagnosisId: Long
    ): DiagnosisTreeInfo? {

        val db = dbHelper.readableDatabase

        val cursor = db.rawQuery(
            """
        SELECT
            t.id AS tree_id,
            t.code AS tree_code,
            t.crop_field_id,
            cf.name AS crop_field_name
        FROM diagnoses d
        INNER JOIN trees t
            ON t.id = d.id_tree
        LEFT JOIN crop_fields cf
            ON cf.id = t.crop_field_id
        WHERE d.id = ?
        LIMIT 1
        """.trimIndent(),
            arrayOf(diagnosisId.toString())
        )

        return cursor.use {
            if (it.moveToFirst()) {
                DiagnosisTreeInfo(
                    id = it.getLong(
                        it.getColumnIndexOrThrow("tree_id")
                    ),
                    code = it.getString(
                        it.getColumnIndexOrThrow("tree_code")
                    ),
                    cropFieldId = it.getLong(
                        it.getColumnIndexOrThrow("crop_field_id")
                    ),
                    parcelName = it.getString(
                        it.getColumnIndexOrThrow("crop_field_name")
                    )
                )
            } else {
                null
            }
        }
    }

    fun upsertCropFields(cropFields: List<CropFieldLocal>): Boolean {
        val db = dbHelper.writableDatabase

        return try {
            db.beginTransaction()

            val currentTime = System.currentTimeMillis()

            for (cropField in cropFields) {
                val values = ContentValues().apply {
                    put("id", cropField.id)
                    put("field_code", cropField.fieldCode)
                    put("name", cropField.name)
                    put("department", cropField.department)
                    put("province", cropField.province)
                    put("district", cropField.district)
                    put("crop_common_name", cropField.cropCommonName)
                    put("crop_scientific_name", cropField.cropScientificName)
                    put("crop_variety", cropField.cropVariety)
                    put("created_at", cropField.createdAt)
                    put("updated_at", cropField.updatedAt)
                    put("synced_at", currentTime)
                }

                db.insertWithOnConflict(
                    "crop_fields",
                    null,
                    values,
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }

            db.setTransactionSuccessful()
            true

        } catch (e: Exception) {
            Log.e("DB_CROP_FIELD", "Error sincronizando parcelas", e)
            false

        } finally {
            if (db.inTransaction()) {
                db.endTransaction()
            }
        }
    }

    fun getAllCropFields(): List<CropFieldLocal> {
        val db = dbHelper.readableDatabase
        val cropFields = mutableListOf<CropFieldLocal>()

        db.rawQuery(
            """
        SELECT *
        FROM crop_fields
        ORDER BY name COLLATE NOCASE ASC
        """.trimIndent(),
            null
        ).use { cursor ->

            while (cursor.moveToNext()) {
                cropFields.add(
                    CropFieldLocal(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                        fieldCode = cursor.getString(cursor.getColumnIndexOrThrow("field_code")),
                        name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                        department = cursor.getString(cursor.getColumnIndexOrThrow("department")),
                        province = cursor.getString(cursor.getColumnIndexOrThrow("province")),
                        district = cursor.getString(cursor.getColumnIndexOrThrow("district")),
                        cropCommonName = cursor.getString(cursor.getColumnIndexOrThrow("crop_common_name")),
                        cropScientificName = cursor.getString(cursor.getColumnIndexOrThrow("crop_scientific_name")),
                        cropVariety = cursor.getString(cursor.getColumnIndexOrThrow("crop_variety")),
                        createdAt = cursor.getString(cursor.getColumnIndexOrThrow("created_at")),
                        updatedAt = cursor.getString(cursor.getColumnIndexOrThrow("updated_at")),
                        syncedAt = cursor.getLong(cursor.getColumnIndexOrThrow("synced_at"))
                    )
                )
            }
        }

        return cropFields
    }

    fun getPendingTreesForSync(userId: Long): List<LocalTree> {

        val db = dbHelper.readableDatabase
        val trees = mutableListOf<LocalTree>()

        val query = """
        SELECT
            t.id,
            t.client_uuid,
            t.server_id,
            t.code,
            t.crop_field_id,
            cf.field_code,
            t.local_number,
            t.description,
            t.latitude,
            t.longitude,
            t.location_accuracy,
            t.created_at

        FROM trees t

        INNER JOIN crop_fields cf
            ON t.crop_field_id = cf.id

        WHERE t.created_by_user_id = ?
          AND t.server_id IS NULL

        ORDER BY t.created_at ASC
    """.trimIndent()

        db.rawQuery(
            query,
            arrayOf(userId.toString())
        ).use { cursor ->

            while (cursor.moveToNext()) {

                trees.add(
                    LocalTree(
                        id = cursor.getLong(
                            cursor.getColumnIndexOrThrow("id")
                        ),

                        clientUuid = cursor.getString(
                            cursor.getColumnIndexOrThrow("client_uuid")
                        ),

                        serverTreeId = cursor.getLongOrNull(
                            cursor.getColumnIndexOrThrow("server_id")
                        ),

                        code = cursor.getString(
                            cursor.getColumnIndexOrThrow("code")
                        ),

                        cropFieldId = cursor.getLong(
                            cursor.getColumnIndexOrThrow("crop_field_id")
                        ),

                        fieldCode = cursor.getString(
                            cursor.getColumnIndexOrThrow("field_code")
                        ),

                        localNumber = cursor.getInt(
                            cursor.getColumnIndexOrThrow("local_number")
                        ),

                        description = cursor.getStringOrNull(
                            cursor.getColumnIndexOrThrow("description")
                        ),

                        latitude = cursor.getDoubleOrNull(
                            cursor.getColumnIndexOrThrow("latitude")
                        ),

                        longitude = cursor.getDoubleOrNull(
                            cursor.getColumnIndexOrThrow("longitude")
                        ),

                        locationAccuracy = cursor.getDoubleOrNull(
                            cursor.getColumnIndexOrThrow("location_accuracy")
                        ),

                        createdAt = cursor.getLong(
                            cursor.getColumnIndexOrThrow("created_at")
                        )
                    )
                )
            }
        }

        return trees
    }

    fun updateTreeSyncStatus(
        treeId: Long,
        status: String
    ): Boolean {

        val db = dbHelper.writableDatabase

        val values = ContentValues().apply {
            put("sync_status", status)
        }

        return db.update(
            "trees",
            values,
            "id = ?",
            arrayOf(treeId.toString())
        ) > 0
    }

    fun getPendingDiagnosesForSync(
        userId: Long
    ): List<LocalDiagnosisSync> {

        val db = dbHelper.readableDatabase
        val result = mutableListOf<LocalDiagnosisSync>()

        val query = """
        SELECT
            d.id AS diagnosis_id,
            d.client_uuid AS diagnosis_uuid,
            d.created_date,
            d.server_id,
            d.sync_status,
            d.side_leaf,

            t.client_uuid AS tree_client_uuid,

            i.client_uuid AS image_uuid,
            i.captured_at,
            i.optimized_file_path,
            i.latitude,
            i.longitude,
            i.location_accuracy,
            i.server_image_id,
            i.optimized_sync_status

        FROM diagnoses d

        INNER JOIN images_metadata i
            ON d.id_image = i.id

        LEFT JOIN trees t
            ON d.id_tree = t.id

        WHERE d.id_user = ?
          AND d.server_id IS NULL

        ORDER BY d.created_date ASC
    """.trimIndent()

        db.rawQuery(
            query,
            arrayOf(userId.toString())
        ).use { cursor ->

            while (cursor.moveToNext()) {

                val diagnosisId = cursor.getLong(
                    cursor.getColumnIndexOrThrow("diagnosis_id")
                )

                // Obtener condiciones detectadas
                val detectedLeafConditions =
                    mutableListOf<DetectedLeafConditionSyncItem>()

                val symptomsQuery = """
                SELECT
                    lc.id_class_model,
                    dlc.probability

                FROM detected_leaf_conditions dlc

                INNER JOIN leaf_conditions lc
                    ON dlc.id_condition = lc.id

                WHERE dlc.id_diagnosis = ?

                ORDER BY dlc.probability DESC
            """.trimIndent()

                db.rawQuery(
                    symptomsQuery,
                    arrayOf(diagnosisId.toString())
                ).use { symptomCursor ->

                    while (symptomCursor.moveToNext()) {

                        detectedLeafConditions.add(
                            DetectedLeafConditionSyncItem(
                                id_class_model = symptomCursor.getInt(
                                    symptomCursor.getColumnIndexOrThrow(
                                        "id_class_model"
                                    )
                                ),
                                probability = symptomCursor.getDouble(
                                    symptomCursor.getColumnIndexOrThrow(
                                        "probability"
                                    )
                                )
                            )
                        )
                    }
                }

                result.add(
                    LocalDiagnosisSync(

                        diagnosisId = diagnosisId,

                        diagnosisUuid = cursor.getString(
                            cursor.getColumnIndexOrThrow("diagnosis_uuid")
                        ),

                        imageUuid = cursor.getString(
                            cursor.getColumnIndexOrThrow("image_uuid")
                        ),

                        createdDate = cursor.getLong(
                            cursor.getColumnIndexOrThrow("created_date")
                        ),

                        capturedAt = cursor.getLong(
                            cursor.getColumnIndexOrThrow("captured_at")
                        ),

                        optimizedImagePath = cursor.getString(
                            cursor.getColumnIndexOrThrow("optimized_file_path")
                        ),

                        latitude = cursor.getDoubleOrNull(
                            cursor.getColumnIndexOrThrow("latitude")
                        ),

                        longitude = cursor.getDoubleOrNull(
                            cursor.getColumnIndexOrThrow("longitude")
                        ),

                        locationAccuracy = cursor.getDoubleOrNull(
                            cursor.getColumnIndexOrThrow("location_accuracy")
                        ),

                        serverDiagnosisId = cursor.getLongOrNull(
                            cursor.getColumnIndexOrThrow("server_id")
                        ),

                        serverImageId = cursor.getLongOrNull(
                            cursor.getColumnIndexOrThrow("server_image_id")
                        ),

                        imageSyncStatus = cursor.getString(
                            cursor.getColumnIndexOrThrow("optimized_sync_status")
                        ),

                        diagnosisSyncStatus = cursor.getString(
                            cursor.getColumnIndexOrThrow("sync_status")
                        ),

                        sideLeaf = cursor.getString(
                            cursor.getColumnIndexOrThrow("side_leaf")
                        ),

                        treeClientUuid = cursor.getStringOrNull(
                            cursor.getColumnIndexOrThrow("tree_client_uuid")
                        ),

                        detectedLeafConditions = detectedLeafConditions
                    )
                )
            }
        }

        return result
    }

    fun updateTreeServerId(
        treeId: Long,
        serverId: Int
    ): Boolean {
        val db = dbHelper.writableDatabase

        return try {
            val values = ContentValues().apply {
                put("server_id", serverId)
                put("sync_status", "DATA_SYNCED")
                put("updated_at", System.currentTimeMillis())
            }

            val rows = db.update(
                "trees",
                values,
                "id = ?",
                arrayOf(treeId.toString())
            )

            rows > 0

        } catch (e: Exception) {
            Log.e("DatabaseManager", "Error actualizando ID del árbol", e)
            false
        }
    }

    fun getRecentMonitoringByUser(
        userId: Long,
        limit: Int = 3
    ): List<RecentMonitoringLocal> {

        val db = dbHelper.readableDatabase
        val result = mutableListOf<RecentMonitoringLocal>()

        val query = """
        SELECT
            cf.id AS crop_field_id,
            cf.name AS parcel_name,

            date(
                im.captured_at / 1000,
                'unixepoch',
                'localtime'
            ) AS date_key,

            MAX(im.captured_at) AS captured_at,

            COUNT(DISTINCT d.id_tree) AS trees_count,

            COUNT(DISTINCT d.id) AS leaves_count,

            COUNT(DISTINCT CASE
                WHEN lc.id_class_model NOT IN (0, 5)
                THEN d.id
            END) AS conditions_count

        FROM diagnoses d

        INNER JOIN trees t
            ON t.id = d.id_tree

        INNER JOIN crop_fields cf
            ON cf.id = t.crop_field_id

        INNER JOIN images_metadata im
            ON im.id = d.id_image

        LEFT JOIN detected_leaf_conditions dlc
            ON dlc.id_diagnosis = d.id

        LEFT JOIN leaf_conditions lc
            ON lc.id = dlc.id_condition

        WHERE d.id_user = ?
          AND d.id_tree IS NOT NULL

        GROUP BY
            cf.id,
            cf.name,
            date(
                im.captured_at / 1000,
                'unixepoch',
                'localtime'
            )

        ORDER BY date_key DESC

        LIMIT ?

    """.trimIndent()

        db.rawQuery(
            query,
            arrayOf(userId.toString(), limit.toString())
        ).use { cursor ->

            while (cursor.moveToNext()) {

                result.add(
                    RecentMonitoringLocal(
                        cropFieldId = cursor.getLong(
                            cursor.getColumnIndexOrThrow("crop_field_id")
                        ),

                        parcelName = cursor.getString(
                            cursor.getColumnIndexOrThrow("parcel_name")
                        ),

                        dateKey = cursor.getString(
                            cursor.getColumnIndexOrThrow("date_key")
                        ),

                        capturedAt = cursor.getLong(
                            cursor.getColumnIndexOrThrow("captured_at")
                        ),

                        treesCount = cursor.getInt(
                            cursor.getColumnIndexOrThrow("trees_count")
                        ),

                        leavesCount = cursor.getInt(
                            cursor.getColumnIndexOrThrow("leaves_count")
                        ),

                        conditionsCount = cursor.getInt(
                            cursor.getColumnIndexOrThrow("conditions_count")
                        )
                    )
                )
            }
        }

        return result
    }

    fun getMonitoringDetail(
        userId: Long,
        cropFieldId: Long,
        dateKey: String
    ): List<MonitoringTreeLocal> {

        val db = dbHelper.readableDatabase

        class LeafBuilder(
            val id: Long,
            val imagePath: String,
            val capturedAt: Long,
            val sideLeaf: String
        ) {
            val conditions = linkedMapOf<Int, String>()
        }

        class TreeBuilder(
            val id: Long,
            val code: String,
            val referenceImage: String?
        ) {
            val leaves = linkedMapOf<Long, LeafBuilder>()
        }

        val trees = linkedMapOf<Long, TreeBuilder>()

        val query = """
        SELECT
            t.id AS tree_id,
            t.code AS tree_code,

            tree_image.file_path AS tree_image_path,

            d.id AS diagnosis_id,

            leaf_image.file_path AS leaf_image_path,
            leaf_image.captured_at AS captured_at,

            d.side_leaf AS side_leaf,

            lc.id_class_model AS class_model,
            lc.name AS condition_name

        FROM trees t

        INNER JOIN diagnoses d
            ON d.id_tree = t.id

        INNER JOIN images_metadata leaf_image
            ON leaf_image.id = d.id_image

        LEFT JOIN images_metadata tree_image
            ON tree_image.id = t.reference_image_id

        LEFT JOIN detected_leaf_conditions dlc
            ON dlc.id_diagnosis = d.id

        LEFT JOIN leaf_conditions lc
            ON lc.id = dlc.id_condition

        WHERE t.crop_field_id = ?
          AND d.id_user = ?
          AND date(
              leaf_image.captured_at / 1000,
              'unixepoch',
              'localtime'
          ) = ?

        ORDER BY
            t.local_number ASC,
            leaf_image.captured_at ASC,
            d.id ASC

    """.trimIndent()

        db.rawQuery(
            query,
            arrayOf(
                cropFieldId.toString(),
                userId.toString(),
                dateKey
            )
        ).use { cursor ->

            val treeIdIndex = cursor.getColumnIndexOrThrow("tree_id")
            val treeCodeIndex = cursor.getColumnIndexOrThrow("tree_code")
            val treeImageIndex = cursor.getColumnIndexOrThrow("tree_image_path")

            val diagnosisIdIndex = cursor.getColumnIndexOrThrow("diagnosis_id")
            val leafImageIndex = cursor.getColumnIndexOrThrow("leaf_image_path")
            val capturedAtIndex = cursor.getColumnIndexOrThrow("captured_at")
            val sideIndex = cursor.getColumnIndexOrThrow("side_leaf")

            val classIndex = cursor.getColumnIndexOrThrow("class_model")
            val conditionIndex = cursor.getColumnIndexOrThrow("condition_name")

            while (cursor.moveToNext()) {

                val treeId = cursor.getLong(treeIdIndex)

                val tree = trees.getOrPut(treeId) {
                    TreeBuilder(
                        id = treeId,
                        code = cursor.getString(treeCodeIndex),
                        referenceImage = cursor.getString(treeImageIndex)
                    )
                }

                val diagnosisId = cursor.getLong(diagnosisIdIndex)

                val leaf = tree.leaves.getOrPut(diagnosisId) {

                    LeafBuilder(
                        id = diagnosisId,
                        imagePath = cursor.getString(leafImageIndex),
                        capturedAt = cursor.getLong(capturedAtIndex),
                        sideLeaf = cursor.getString(sideIndex) ?: "haz"
                    )
                }

                if (!cursor.isNull(classIndex)) {

                    val classModel = cursor.getInt(classIndex)
                    val originalName = cursor.getString(conditionIndex)

                    val displayName = when (classModel) {
                        0, 5 -> "Saludable"
                        1 -> "Arañita Roja"
                        2 -> "Mosca Blanca"
                        3, 7 -> "Queresas"
                        4 -> "Ninfas de Mosca Blanca"
                        else -> originalName
                    }

                    leaf.conditions[classModel] = displayName
                }
            }
        }

        return trees.values.map { tree ->

            val leaves = tree.leaves.values.map { leaf ->

                val diseases = leaf.conditions.values
                    .filter { it != "Saludable" }

                val displayedConditions = when {
                    diseases.isNotEmpty() -> diseases
                    leaf.conditions.isNotEmpty() -> listOf("Saludable")
                    else -> listOf("Sin resultado")
                }

                MonitoringLeafLocal(
                    diagnosisId = leaf.id,
                    imagePath = leaf.imagePath,
                    capturedAt = leaf.capturedAt,
                    sideLeaf = leaf.sideLeaf,
                    conditions = displayedConditions
                )
            }

            val summaries = leaves
                .flatMap { leaf ->
                    leaf.conditions
                        .filter { it != "Saludable" && it != "Sin resultado" }
                        .distinct()
                        .map { condition ->
                            condition to leaf.sideLeaf
                        }
                }
                .groupingBy { it }
                .eachCount()
                .map { (key, count) ->

                    MonitoringConditionSummary(
                        name = key.first,
                        sideLeaf = key.second,
                        leavesCount = count
                    )
                }
                .sortedBy { it.name }

            MonitoringTreeLocal(
                treeId = tree.id,
                treeCode = tree.code,
                referenceImagePath = tree.referenceImage,
                leaves = leaves,
                conditionSummaries = summaries
            )
        }
    }

    fun deleteImageMetadata(imageId: Long): Boolean {
        val db = dbHelper.writableDatabase

        return try {
            db.delete(
                "images_metadata",
                "id = ?",
                arrayOf(imageId.toString())
            ) > 0
        } catch (e: Exception) {
            Log.e("DB_IMAGE", "Error eliminando metadatos de imagen", e)
            false
        }
    }

}
