package pe.inicteluni.appalta2.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.provider.Settings
import android.net.Uri
import androidx.compose.foundation.Image
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.BlendMode
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pe.inicteluni.appalta2.R
import pe.inicteluni.appalta2.data.db.DatabaseManager
import pe.inicteluni.appalta2.data.models.DiagnoseClass
import pe.inicteluni.appalta2.ui.theme.GreenPrimary
import pe.inicteluni.appalta2.data.location.ImageLocation
import pe.inicteluni.appalta2.data.location.ImageLocationManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import pe.inicteluni.appalta2.ml.LeafMTDamageClassifier
import pe.inicteluni.appalta2.ui.components.ScanningOverlay
import pe.inicteluni.appalta2.ui.viewmodels.UserViewModel
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

@Composable
fun CameraPreviewScreen(
    navController : NavController,
    userViewModel: UserViewModel,){
    val context = LocalContext.current

    // Modelo multitarea (segmentación + daños en un solo pase). Se libera al salir de la pantalla.
    val mtDamageClassifier = remember { LeafMTDamageClassifier(context = context) }
    DisposableEffect(Unit) {
        onDispose { mtDamageClassifier.close() }
    }

    var pendingCaptureUri by remember {
        mutableStateOf<Uri?>(null)
    }

    var pendingCaptureBitmap by remember {
        mutableStateOf<Bitmap?>(null)
    }

    val dbManager = remember { DatabaseManager(context) }
    val diagnoses_class = remember { mutableStateListOf<DiagnoseClass>() }

    val user by userViewModel.user.collectAsState()

    val user_id = user?.id ?: -1
    val activity = context as Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val imageCapture = remember { ImageCapture.Builder().build() }

    var showLocationDialog by remember {
        mutableStateOf(false)
    }

    var pendingLocation by remember {
        mutableStateOf<ImageLocation?>(null)
    }

    // Estado para el efecto de flash a tomar foto
    var flashVisible by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(value = false) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null)}
    var isCapturing by remember {
        mutableStateOf(false)
    }
    // Máscara de segmentación (el "brillo" verde sobre la hoja)
    var segmentationMask by remember { mutableStateOf<Bitmap?>(null) }

    val scope = rememberCoroutineScope()
    // Location Manager
    val imageLocationManager = remember {
        ImageLocationManager(context)
    }

    var isRefiningLocation by remember { mutableStateOf(false) }
    var currentAccuracyMeters by remember { mutableStateOf<Float?>(null) }

    // Permisos segun la version de Andriod
    val requiredPermissions = remember {
        if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q){
            arrayOf(
                Manifest.permission.CAMERA,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        } else {
            arrayOf(
                Manifest.permission.CAMERA,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }
    }

    val hasPermissions = requiredPermissions.all {
        ContextCompat.checkSelfPermission(context, it) == PERMISSION_GRANTED
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (!permissions.all { it.value }) {

            val cameraGranted =
                permissions[Manifest.permission.CAMERA] == true

            val fineLocationGranted =
                permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true

            val coarseLocationGranted =
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

            Toast.makeText(context, "Se requieren permisos de camara para accader a esta funcion", Toast.LENGTH_SHORT).show()
            val permanentlyDenied = permissions.any{(perm, granted) ->
                !granted && !ActivityCompat.shouldShowRequestPermissionRationale(context, perm)
            }

            val message = when {
                permanentlyDenied ->
                    "Debes habilitar los permisos desde Ajustes."

                !cameraGranted ->
                    "Necesitas conceder el permiso de cámara."

                !fineLocationGranted ->
                    "Necesitas conceder el permiso de ubicación."

                !coarseLocationGranted ->
                    "Necesitas conceder el permiso de ubicación."

                else ->
                    "Necesitas conceder el permiso de lectura."
            }

            Toast.makeText(
                context,
                message,
                Toast.LENGTH_LONG
            ).show()

            if(permanentlyDenied){
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                intent.data = Uri.fromParts("package", context.packageName, null)
                context.startActivity(intent)
            }
        }

    }

    LaunchedEffect(Unit) {
        diagnoses_class.clear()
        diagnoses_class.addAll(dbManager.getAllDiagnoseClass())

        if(!hasPermissions){
            permissionLauncher.launch(requiredPermissions)
        }

    }

    fun resetCaptureState() {
        isProcessing = false
        isCapturing = false
        isRefiningLocation = false

        capturedBitmap = null
        segmentationMask = null

        pendingCaptureUri = null
        pendingCaptureBitmap = null

        pendingLocation = null
        currentAccuracyMeters = null
        showLocationDialog = false
    }

    fun saveOptimizedImage(
        context: Context,
        bitmap: Bitmap,
        maxDimension: Int = 2560,
        quality: Int = 88
    ): String? {

        return try {

            // 1. Crear directorio de imágenes optimizadas
            val directory = File(
                context.filesDir,
                "diagnosticos/optimized"
            )

            if (!directory.exists()) {
                directory.mkdirs()
            }

            // 2. Calcular dimensiones conservando proporción
            val originalWidth = bitmap.width
            val originalHeight = bitmap.height

            val scale = minOf(
                1f,
                maxDimension.toFloat() /
                        maxOf(originalWidth, originalHeight)
            )

            val newWidth = (originalWidth * scale).toInt()
            val newHeight = (originalHeight * scale).toInt()

            // 3. Redimensionar únicamente si es necesario
            val optimizedBitmap = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    newWidth,
                    newHeight,
                    true
                )
            } else {
                bitmap
            }

            // 4. Crear nombre único
            val fileName = "${UUID.randomUUID()}.jpg"

            val outputFile = File(directory, fileName)

            // 5. Comprimir y guardar como JPEG
            FileOutputStream(outputFile).use { outputStream ->

                val success = optimizedBitmap.compress(
                    Bitmap.CompressFormat.JPEG,
                    quality,
                    outputStream
                )

                if (!success) {
                    throw Exception("No se pudo comprimir la imagen")
                }

                outputStream.flush()
            }

            // 6. Liberar bitmap auxiliar si se creó uno nuevo
            if (optimizedBitmap !== bitmap) {
                optimizedBitmap.recycle()
            }

            // 7. Devolver ruta del archivo
            outputFile.absolutePath

        } catch (e: Exception) {

            null
        }
    }

    fun processAndAnalyzeImage(
        bitmap: Bitmap,
        uri: Uri,
        capturedLocation: ImageLocation? = null
    ) {
        // 1. Configurar UI inicial
        capturedBitmap = bitmap
        segmentationMask = null
        isProcessing = true

        scope.launch {
            try {
                // 2. INFERENCIA MULTITAREA (Un solo pase por el modelo LiteRT)
                val resultado = withContext(Dispatchers.Default) {
                    mtDamageClassifier.analyze(bitmap)
                }

                // 3. VALIDAR RESULTADOS
                if (resultado?.mascaraBitmap == null) {
                    resetCaptureState()
                    Toast.makeText(context, "No se detectó tejido foliar válido.", Toast.LENGTH_LONG).show()
                    return@launch
                }

                // 4. MOSTRAR RESALTADO VERDE (Highlight) en la UI
                segmentationMask = resultado.mascaraBitmap
                delay(1000) // Pausa estética para el usuario

                if (resultado.states.isEmpty()) {
                    // Si la lista está vacía, la red predijo la clase 0 (Sana)
                    isProcessing = false
                    Toast.makeText(context, "Hoja Sana. No se detectaron patologías.", Toast.LENGTH_SHORT).show()
                    return@launch
                }

                // 5. OBTENER UBICACIÓN DE LA IMAGEN
                // Prioridad:
                // 1. GPS obtenido durante la captura.
                // 2. Coordenadas EXIF de la fotografía.

                val imageLocation = capturedLocation
                    ?: withContext(Dispatchers.IO) {
                        imageLocationManager.getExifLocation(uri)
                    }

                // 5. GUARDAR EN BD (la imagen se copia al almacenamiento interno de la app)
                val current_date = System.currentTimeMillis()

                // 1. Guardar imagen original
                val originalPath = copyImageToInternalStorage(context, uri)
                    ?: throw Exception("No se pudo guardar la imagen original")

                // 2. Generar y guardar copia optimizada
                val optimizedPath = saveOptimizedImage(
                    context = context,
                    bitmap = bitmap
                ) ?: throw Exception("No se pudo generar la imagen optimizada")

                // 3. Insertar imagen en SQLite
                val idImage = dbManager.insertImage(
                    filePath = originalPath,
                    optimizedFilePath = optimizedPath,
                    capturedAt = current_date,
                    latitude = imageLocation?.latitude,
                    longitude = imageLocation?.longitude,
                    locationAccuracy = imageLocation?.accuracy,
                    locationSource = imageLocation?.source
                )

                if (idImage == -1L) {
                    throw Exception("Error guardando imagen en SQLite")
                }
                val faceId = resultado.face?.first
                // 4. Insertar diagnóstico
                val idDiagnosis = dbManager.insertDiagnosis(
                    creationDate = current_date,
                    idImage = idImage,
                    side_leaf = if (faceId == 0) "haz" else "enves",
                    idUser = user_id
                )

                if (idDiagnosis == -1L) {
                    throw Exception("Error guardando diagnóstico en SQLite")
                }

                resultado.states.forEach { (predId, predScore) ->

                    var id_clase = predId
                    // 0 = Haz, 1 = Envés

                    if (faceId == 1) {
                        id_clase = when (id_clase) {
                            0 -> 5 // Sana en Enves
                            3 -> 6 // Queresas en Enves
                            else -> id_clase
                        }
                    }

                    diagnoses_class.getOrNull(id_clase)?.let { found ->

                        dbManager.insertDetectedLeafCondition(
                            id_diagnosis = idDiagnosis,
                            id_condition = found.id,
                            probability = predScore
                        )
                    }
                }

                // 6. NAVEGAR
                resetCaptureState()
                navController.navigate("photoPreview/${Uri.encode(uri.toString())}/$idDiagnosis")

            } catch (e: Exception) {
                resetCaptureState()
                Log.e("Error", "Error procesando: ${e.message}")
                Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun refineCapturedLocation() {
        if (isRefiningLocation) return

        scope.launch {
            isRefiningLocation = true
            currentAccuracyMeters = null

            try {
                val location = imageLocationManager.getDeviceLocation(
                    targetAccuracy = 10f,
                    timeoutMillis = 10000L,
                    onAccuracyUpdate = { accuracy ->
                        currentAccuracyMeters = accuracy
                    }
                )

                pendingLocation = location
                currentAccuracyMeters = location?.accuracy

                if (location?.accuracy != null &&
                    location.accuracy <= 10f
                ) {
                    showLocationDialog = false

                    val uri = pendingCaptureUri
                    val bitmap = pendingCaptureBitmap

                    if (uri != null && bitmap != null) {
                        processAndAnalyzeImage(
                            bitmap = bitmap,
                            uri = uri,
                            capturedLocation = location
                        )
                    }

                } else {
                    showLocationDialog = true
                }

            } catch (e: Exception) {
                Log.e("GPS", "Error refinando ubicación", e)

                pendingLocation = null
                showLocationDialog = true

            } finally {
                isRefiningLocation = false
            }
        }
    }

    fun capturePhoto() {
        if (isCapturing || isProcessing) return

        scope.launch {
            isCapturing = true

            try {
                val contentValues = ContentValues().apply {
                    put(
                        MediaStore.Images.Media.DISPLAY_NAME,
                        "IMG_${System.currentTimeMillis()}.jpg"
                    )
                    put(
                        MediaStore.Images.Media.MIME_TYPE,
                        "image/jpeg"
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            Environment.DIRECTORY_PICTURES
                        )
                    }
                }

                val resolver = context.contentResolver

                val uri = resolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    contentValues
                ) ?: throw Exception("No se pudo crear el archivo")

                val outputStream = resolver.openOutputStream(uri)
                    ?: throw Exception("No se pudo abrir el archivo")

                val outputOptions =
                    ImageCapture.OutputFileOptions.Builder(outputStream)
                        .build()

                imageCapture.takePicture(
                    outputOptions,
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageSavedCallback {

                        override fun onImageSaved(
                            outputFileResults: ImageCapture.OutputFileResults
                        ) {
                            outputStream.close()
                            isCapturing = false

                            scope.launch {
                                try {
                                    val bitmap = withContext(Dispatchers.IO) {
                                        decodeBitmap(resolver, uri)
                                    }

                                    // Congelar inmediatamente la fotografía.
                                    pendingCaptureUri = uri
                                    pendingCaptureBitmap = bitmap
                                    capturedBitmap = bitmap

                                    isProcessing = true

                                    // Ahora sí, buscar una ubicación más precisa.
                                    refineCapturedLocation()

                                } catch (e: Exception) {
                                    resolver.delete(uri, null, null)

                                    resetCaptureState()

                                    Log.e(
                                        "Camera",
                                        "Error procesando imagen",
                                        e
                                    )

                                    Toast.makeText(
                                        context,
                                        "Error: ${e.message}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }

                        override fun onError(exception: ImageCaptureException) {
                            outputStream.close()
                            isCapturing = false

                            Log.e("Camera", "Error capturando imagen", exception)

                            Toast.makeText(
                                context,
                                "Error al guardar: ${exception.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )

            } catch (e: Exception) {
                isCapturing = false

                Log.e("Camera", "Error en captura", e)

                Toast.makeText(
                    context,
                    "Error: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun takePhoto() {

        if (isCapturing || isProcessing || isRefiningLocation) return

        val cameraGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (!cameraGranted) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA)
            )
            return
        }

        capturePhoto()
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->

        if (uri != null) {
            scope.launch {
                try {
                    isProcessing = true

                    // Decodificar imagen
                    val bitmap = withContext(Dispatchers.IO) {
                        decodeBitmap(context.contentResolver, uri)
                    }

                    // Obtener ubicación desde los metadatos EXIF
                    val exifLocation = withContext(Dispatchers.IO) {
                        imageLocationManager.getExifLocation(uri)
                    }

                    // Procesar imagen utilizando la ubicación EXIF
                    processAndAnalyzeImage(
                        bitmap = bitmap,
                        uri = uri,
                        capturedLocation = exifLocation
                    )

                } catch (e: Exception) {
                    isProcessing = false

                    Log.e("GALLERY", "Error al cargar imagen", e)

                    Toast.makeText(
                        context,
                        "Error al cargar imagen: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxWidth()){
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ){

                // CAPA 1: La Cámara en vivo (Siempre está, pero quedará tapada)
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

                        cameraProviderFuture.addListener({
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            try {
                                cameraProvider.unbindAll()
                                cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    imageCapture
                                )
                            }catch (e: Exception){
                                Log.e("Diagnosticar", "Error inicializando cámara", e)
                            }
                        }, ContextCompat.getMainExecutor(ctx))

                        previewView
                    },
                    modifier = Modifier
                        .matchParentSize()

                )

                if (showLocationDialog) {
                    val accuracy = pendingLocation?.accuracy

                    AlertDialog(
                        onDismissRequest = {
                            // No cerrar accidentalmente: debe elegir una acción.
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null
                            )
                        },
                        title = {
                            Text("Precisión de ubicación")
                        },
                        text = {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (accuracy != null) {
                                    Text(
                                        "No se consiguió la precisión objetivo de 10 metros."
                                    )

                                    Text(
                                        "Precisión disponible: ${accuracy.toInt()} metros."
                                    )

                                    Text(
                                        when {
                                            accuracy <= 30f ->
                                                "La ubicación es aceptable para una referencia general, sin embargo, es recomendable reintentar."

                                            accuracy <= 100f ->
                                                "La ubicación es aproximada. Puede ser insuficiente para referenciar una zona espefifica."

                                            else ->
                                                "La ubicación tiene una precisión muy baja."
                                        },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Text(
                                        "No se pudo obtener una ubicación GPS. Puedes volver a intentarlo o guardar la fotografía sin coordenadas."
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    val locationToSave = pendingLocation
                                    val uri = pendingCaptureUri
                                    val bitmap = pendingCaptureBitmap

                                    showLocationDialog = false

                                    if (uri != null && bitmap != null) {
                                        processAndAnalyzeImage(
                                            bitmap = bitmap,
                                            uri = uri,
                                            capturedLocation = locationToSave
                                        )
                                    } else {
                                        resetCaptureState()
                                    }
                                }
                            ) {
                                Text(
                                    if (pendingLocation != null) {
                                        "Continuar"
                                    } else {
                                        "Sin ubicación"
                                    }
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    showLocationDialog = false
                                    refineCapturedLocation()
                                }
                            ) {
                                Text("Reintentar")
                            }
                        }
                    )
                }
                // CAPA 2: La Imagen Congelada

                if (isProcessing && capturedBitmap != null) {
                    Image(
                        bitmap = capturedBitmap!!.asImageBitmap(),
                        contentDescription = "Foto capturada",
                        contentScale = ContentScale.Crop, // Importante para llenar pantalla
                        modifier = Modifier.matchParentSize()
                    )
                }

                // CAPA 3: MÁSCARA DE RESALTADO (Highlight) ---

                if (isProcessing && segmentationMask != null) {
                    Image(
                        bitmap = segmentationMask!!.asImageBitmap(),
                        contentDescription = "Mask Highlight",
                        contentScale = ContentScale.FillBounds, // Debe coincidir con la Capa 2
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.7f), // Un poco de transparencia general
                        // TINTADO VERDE: Pinta los pixeles no transparentes (la hoja) de verde
                        colorFilter = ColorFilter.tint(
                            color = Color(0xFF00E676), // Un verde neón brillante
                            blendMode = BlendMode.SrcIn // Reemplaza el color de la hoja por verde
                        )
                    )
                }

                if(flashVisible) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color.White.copy(alpha = 0.7f))
                    )
                }

                if (isRefiningLocation) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            tonalElevation = 6.dp,
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Mejorando precisión de ubicación...",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = currentAccuracyMeters?.let {
                                        "Precisión actual: ${it.toInt()} m (objetivo ≤ 10 m)"
                                    } ?: "Buscando señal GPS...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(40.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ){
                // Botón para abrir galería
                IconButton(
                    onClick = {galleryLauncher.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )},
                    modifier =
                        Modifier
                            .padding(16.dp)
                            .size(60.dp),
                    enabled =!isProcessing &&
                            !isCapturing &&
                            !isRefiningLocation &&
                            !showLocationDialog // Bloquear si procesa
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_gallery),
                        contentDescription = "Abrir galeria",
                        modifier = Modifier
                            .padding(6.dp)
                    )
                }

                // Botón de captura
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .border(3.dp, color = Color(0xFF2E7D32), shape = CircleShape)
                        .background(Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = {
                            flashVisible = true

                            scope.launch {
                                delay(100)
                                flashVisible = false
                            }

                            takePhoto()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GreenPrimary,
                            contentColor = GreenPrimary
                        ),
                        modifier = Modifier
                            .size(70.dp),
                        enabled = !isProcessing &&
                                !isCapturing &&
                                !isRefiningLocation &&
                                !showLocationDialog
                    ) { }

                }

                // Hueco invisible del mismo tamaño que el botón de galería: centra el disparador
                IconButton(
                    onClick = {},
                    modifier =
                        Modifier
                            .padding(16.dp)
                            .size(60.dp)
                            .alpha(0f),
                    enabled = false
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_gallery),
                        contentDescription = null,
                        modifier = Modifier
                            .padding(6.dp)
                    )
                }

            }
        }
        // CAPA 4: Escáner (se muestra encima de todo mientras se procesa)
        ScanningOverlay(isVisible = isProcessing &&
                !isRefiningLocation &&
                segmentationMask == null)
    }
}

private fun decodeBitmap(resolver: ContentResolver, uri: Uri): Bitmap {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, _, _ ->
            decoder.isMutableRequired = false
        }
    } else {
        @Suppress("DEPRECATION")
        MediaStore.Images.Media.getBitmap(resolver, uri)
    }
}

// Copia la foto al almacenamiento interno: el historial no depende de que el usuario la borre de la galería
private suspend fun copyImageToInternalStorage(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    try {
        val file = File(context.filesDir, "diagnostico_hoja_${System.currentTimeMillis()}.jpg")
        val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
        input.use { inp -> FileOutputStream(file).use { out -> inp.copyTo(out) } }
        Uri.fromFile(file).toString()
    } catch (e: Exception) {
        Log.e("Storage", "Error copiando imagen al almacenamiento interno", e)
        null
    }
}
