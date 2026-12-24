package pe.inicteluni.appalta2.ui.screens
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import pe.inicteluni.appalta2.ui.viewmodels.CropFieldsViewModel
import pe.inicteluni.appalta2.data.db.DatabaseManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import pe.inicteluni.appalta2.ui.viewmodels.UserViewModel
import java.util.Locale
import kotlin.math.*
import org.maplibre.android.geometry.LatLng
import org.maplibre.geojson.Point
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.MyLocation

import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.camera.CameraPosition
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import pe.inicteluni.appalta2.ui.components.TreeReferenceCamera
import java.io.File

data class TreeUi(
    val id: Long,
    val code: String,
    val parcelName: String,
    val distanceMeters: Double? = null
)

data class ParcelUi(
    val id: Long,
    val name: String
)

private val demoParcels = listOf(
    ParcelUi(1, "Parcela Norte"),
    ParcelUi(2, "Parcela Sur")
)

object TreeColors {
    val Background = Color(0xFFFFF5FA)
    val Primary = Color(0xFF07983D)
    val PrimaryLight = Color(0xFFE5F5E8)
    val Card = Color.White
    val Text = Color(0xFF202124)
    val SecondaryText = Color(0xFF777777)
    val Border = Color(0xFFE8DDE4)
}

@Composable
fun TreeAssociationCard(
    selectedTree: TreeUi? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Color(0xFFFFF4E9),
                RoundedCornerShape(16.dp)
            )
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(
                    Color(0xFFE5F5E8),
                    RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Park,
                contentDescription = null,
                tint = TreeColors.Primary,
                modifier = Modifier.size(28.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Árbol asociado",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = TreeColors.Text
            )

            Text(
                selectedTree?.let {
                    "${it.code} · ${it.parcelName}"
                } ?: "Sin asignar",
                fontSize = 12.sp,
                color = TreeColors.SecondaryText
            )
        }

        Icon(
            Icons.Default.ChevronRight,
            contentDescription = "Seleccionar árbol",
            tint = TreeColors.Text
        )
    }
}

private fun calculateDistance(
    lat1: Double,
    lon1: Double,
    lat2: Double,
    lon2: Double
): Double {

    val earthRadius = 6371000.0

    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)

    val a = Math.sin(dLat / 2).pow(2) +
            Math.cos(Math.toRadians(lat1)) *
            Math.cos(Math.toRadians(lat2)) *
            Math.sin(dLon / 2).pow(2)

    val c = 2 * Math.atan2(
        Math.sqrt(a),
        Math.sqrt(1 - a)
    )

    return earthRadius * c
}

@Composable
fun AssignTreeScreen(
    viewModel: CropFieldsViewModel,
    diagnosisId: Long,
    onBack: () -> Unit,
    onCreateTree: () -> Unit,
    onAssignTree: (TreeUi) -> Unit
) {

    val context = LocalContext.current
    val dbManager = remember { DatabaseManager(context) }
    val diagnosisLocation = remember(diagnosisId) {
        dbManager.getDiagnosisLocation(diagnosisId)
    }
    var localTrees by remember {
        mutableStateOf<List<TreeUi>>(emptyList())
    }

    var selectedTab by remember { mutableStateOf(0) }
    var selectedParcel by remember { mutableStateOf<ParcelUi?>(null) }
    var selectedTree by remember { mutableStateOf<TreeUi?>(null) }
    var parcelMenuExpanded by remember { mutableStateOf(false) }

    val uiState by viewModel.uiState.collectAsState()

    val parcels = uiState.cropFields.map { cropField ->
        ParcelUi(
            id = cropField.id,
            name = cropField.name
        )
    }

    var assignmentError by remember {
        mutableStateOf<String?>(null)
    }

// Seleccionar la primera parcela disponible cuando se carguen.
    LaunchedEffect(parcels) {
        if (selectedParcel == null && parcels.isNotEmpty()) {
            selectedParcel = parcels.first()
        }
    }

    LaunchedEffect(selectedParcel?.id, diagnosisId) {

        val parcel = selectedParcel ?: return@LaunchedEffect

        val diagnosis = dbManager.getDiagnosisLocation(diagnosisId)

        localTrees = dbManager.getTreesByCropField(parcel.id).map { tree ->

            val distance = if (
                diagnosis?.latitude != null &&
                diagnosis.longitude != null &&
                tree.latitude != null &&
                tree.longitude != null
            ) {
                calculateDistance(
                    diagnosis.latitude,
                    diagnosis.longitude,
                    tree.latitude,
                    tree.longitude
                )
            } else {
                null
            }

            TreeUi(
                id = tree.id,
                code = tree.code,
                parcelName = parcel.name,
                distanceMeters = distance
            )
        }
    }

    val parcelTrees = localTrees

    val visibleTrees = if (selectedTab == 0) {
        parcelTrees
            .filter { it.distanceMeters != null }
            .sortedBy { it.distanceMeters }
    } else {
        parcelTrees
    }

    LaunchedEffect(Unit) {
        if (uiState.cropFields.isEmpty() && !uiState.isLoading) {
            viewModel.loadCropFields()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TreeColors.Background)
    ) {
        // Cabecera
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Volver")
            }

            Text(
                "Asignar a un árbol",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 18.dp)
        ) {
            // Selector de parcela
            Text(
                "Parcela",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )

            var parcelFieldSize by remember {
                mutableStateOf(IntSize.Zero)
            }

            val density = LocalDensity.current

            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = {
                        parcelMenuExpanded = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged {
                            parcelFieldSize = it
                        },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = TreeColors.Text
                    )
                ) {
                    Text(
                        selectedParcel?.name ?: "Seleccionar parcela",
                        modifier = Modifier.weight(1f)
                    )

                    Icon(
                        Icons.Default.ArrowDropDown,
                        contentDescription = null
                    )
                }

                DropdownMenu(
                    expanded = parcelMenuExpanded,
                    onDismissRequest = {
                        parcelMenuExpanded = false
                    },
                    modifier = Modifier
                        .width(with(density) { parcelFieldSize.width.toDp() })
                        .background(Color.White)
                ) {
                    parcels.forEach { parcel ->

                        DropdownMenuItem(
                            text = {
                                Text(
                                    parcel.name,
                                    fontSize = 14.sp
                                )
                            },
                            onClick = {
                                selectedParcel = parcel
                                selectedTree = null
                                parcelMenuExpanded = false
                            },
                            trailingIcon = {
                                if (selectedParcel?.id == parcel.id) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = TreeColors.Primary
                                    )
                                }
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Pestañas
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Color(0xFFF0E8ED),
                        RoundedCornerShape(30.dp)
                    )
                    .padding(4.dp)
            ) {
                listOf("Cercanos", "Todos").forEachIndexed { index, title ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (selectedTab == index)
                                    TreeColors.Primary
                                else Color.Transparent,
                                RoundedCornerShape(24.dp)
                            )
                            .clickable {
                                selectedTab = index
                                selectedTree = null
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "$title${
                                if (index == 0) {
                                    " (${parcelTrees.count { it.distanceMeters != null }})"
                                } else ""
                            }",
                            color = if (selectedTab == index)
                                Color.White else TreeColors.Text,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            if (selectedTab == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            TreeColors.PrimaryLight,
                            RoundedCornerShape(12.dp)
                        )
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.LocationOn,
                        null,
                        tint = TreeColors.Primary
                    )

                    Spacer(Modifier.width(10.dp))

                    Column {
                        Text(
                            "Árboles cerca de tu ubicación",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "Distancias aproximadas",
                            fontSize = 11.sp,
                            color = TreeColors.SecondaryText
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
            }

            if (visibleTrees.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No hay árboles para mostrar en esta parcela.",
                        color = TreeColors.SecondaryText
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(visibleTrees) { tree ->
                        TreeSelectionCard(
                            tree = tree,
                            selected = selectedTree?.id == tree.id,
                            onClick = { selectedTree = tree }
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = onCreateTree,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(14.dp)
            ) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("Crear nuevo árbol", fontWeight = FontWeight.Bold)
            }
        }

        assignmentError?.let { error ->
            Text(
                text = error,
                color = Color.Red,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 18.dp)
            )
        }

        Button(
            onClick = {
                val tree = selectedTree

                if (tree != null) {
                    val success = dbManager.updateDiagnosisTree(
                        diagnosisId = diagnosisId,
                        treeId = tree.id
                    )

                    if (success) {
                        assignmentError = null
                        onAssignTree(tree)
                    } else {
                        assignmentError = "No se pudo asociar el árbol al diagnóstico."
                    }
                }
            },
            enabled = selectedTree != null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = TreeColors.Primary
            )
        ) {
            Text("Asignar árbol", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TreeSelectionCard(
    tree: TreeUi,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(14.dp))
            .border(
                1.dp,
                if (selected) TreeColors.Primary else TreeColors.Border,
                RoundedCornerShape(14.dp)
            )
            .clickable { onClick() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .background(
                    TreeColors.PrimaryLight,
                    RoundedCornerShape(10.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Park,
                null,
                tint = TreeColors.Primary,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(tree.code, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(
                tree.parcelName,
                fontSize = 12.sp,
                color = TreeColors.SecondaryText
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.LocationOn,
                    null,
                    modifier = Modifier.size(15.dp),
                    tint = TreeColors.SecondaryText
                )
                Text(
                    tree.distanceMeters?.let { "≈ ${it.toInt()} m" }
                        ?: "Distancia no disponible",
                    fontSize = 11.sp,
                    color = TreeColors.SecondaryText
                )
            }
        }

        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = TreeColors.Primary
            )
        )
    }
}

@Composable
fun CreateTreeScreen(
    viewModel: CropFieldsViewModel,
    userViewModel: UserViewModel,
    diagnosisId: Long,
    onBack: () -> Unit,
    onCreate: () -> Unit
) {
    val context = LocalContext.current
    val dbManager = remember { DatabaseManager(context) }

    val user by userViewModel.user.collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    var description by remember { mutableStateOf("") }
    var parcel by remember { mutableStateOf<ParcelUi?>(null) }
    var parcelExpanded by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    // Fotografía de referencia pendiente de registrar.
    var referencePhotoPath by remember {
        mutableStateOf<String?>(null)
    }
    var referencePhotoCapturedAt by remember {
        mutableLongStateOf(0L)
    }

    // Control de cámara.
    var showCamera by remember {
        mutableStateOf(false)
    }

    // Evitar doble guardado.
    var isSaving by remember {
        mutableStateOf(false)
    }

    // Solicitar permiso de cámara.
    val cameraPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {
                showCamera = true
            } else {
                saveError = "Se necesita permiso para utilizar la cámara."
            }
        }

    // Ubicación pendiente de implementar en la siguiente etapa.
    val diagnosisLocation = remember(diagnosisId) {
        dbManager.getDiagnosisLocation(diagnosisId)
    }

    val location = diagnosisLocation?.let { data ->
        if (data.latitude != null && data.longitude != null) {
            buildString {
                append("%.6f, %.6f".format(
                    data.latitude,
                    data.longitude
                ))

                data.accuracy?.let {
                    append(" (±${it.toInt()} m)")
                }
            }
        } else {
            "Ubicación no disponible en la imagen"
        }
    } ?: "No se encontró la imagen del diagnóstico"

    val parcels = uiState.cropFields.map { cropField ->
        ParcelUi(
            id = cropField.id,
            name = cropField.name
        )
    }

    // Seleccionar la primera parcela disponible.
    LaunchedEffect(parcels) {
        if (parcel == null && parcels.isNotEmpty()) {
            parcel = parcels.first()
        }
    }

    // Obtener el código que correspondería al siguiente árbol.
    val treeCode = remember(parcel?.id) {
        parcel?.let {
            dbManager.previewNextTreeCode(it.id)
        } ?: "Selecciona una parcela"
    }

    // Cargar parcelas.
    LaunchedEffect(Unit) {
        if (uiState.cropFields.isEmpty() && !uiState.isLoading) {
            viewModel.loadCropFields()
        }
    }

    fun openTreeCamera() {
        saveError = null

        val permissionGranted =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED

        if (permissionGranted) {
            showCamera = true
        } else {
            cameraPermissionLauncher.launch(
                Manifest.permission.CAMERA
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TreeColors.Background)
    ) {
        // Cabecera
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, null)
            }

            Text(
                "Crear nuevo árbol",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            // Fotografía de referencia
            Text(
                "Foto de referencia",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )

            Spacer(Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {

                val photoBitmap = remember(referencePhotoPath) {
                    referencePhotoPath?.let { path ->
                        BitmapFactory.decodeFile(path)?.asImageBitmap()
                    }
                }

                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .background(
                            TreeColors.PrimaryLight,
                            RoundedCornerShape(12.dp)
                        )
                        .border(
                            1.dp,
                            TreeColors.Border,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            openTreeCamera()
                        },
                    contentAlignment = Alignment.Center
                ) {

                    if (photoBitmap != null) {

                        Image(
                            bitmap = photoBitmap,
                            contentDescription = "Foto de referencia del árbol",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )

                    } else {

                        Icon(
                            Icons.Default.AddAPhoto,
                            contentDescription = "Agregar fotografía",
                            tint = TreeColors.Primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        text = if (referencePhotoPath != null) {
                            "Fotografía agregada"
                        } else {
                            "Agregar fotografía"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = if (referencePhotoPath != null) {
                            "Fotografía de referencia lista para guardar."
                        } else {
                            "Toma una foto del árbol para identificarlo posteriormente."
                        },
                        fontSize = 12.sp,
                        color = TreeColors.SecondaryText,
                        lineHeight = 17.sp
                    )

                    Spacer(Modifier.height(6.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {

                        TextButton(
                            onClick = {
                                openTreeCamera()
                            },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )

                            Spacer(Modifier.width(4.dp))

                            Text(
                                if (referencePhotoPath != null) {
                                    "Volver a tomar"
                                } else {
                                    "Tomar foto"
                                },
                                fontSize = 12.sp
                            )
                        }

                        if (referencePhotoPath != null) {

                            TextButton(
                                onClick = {
                                    referencePhotoPath?.let { path ->
                                        File(path).delete()
                                    }

                                    referencePhotoPath = null
                                    referencePhotoCapturedAt = 0L
                                    saveError = null
                                },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = Color.Red
                                )

                                Spacer(Modifier.width(4.dp))

                                Text(
                                    "Quitar",
                                    color = Color.Red,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Código del árbol
            FormLabel("Código del árbol")

            OutlinedTextField(
                value = treeCode,
                onValueChange = {},
                readOnly = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TreeColors.Primary,
                    unfocusedBorderColor = TreeColors.Border
                )
            )

            Spacer(Modifier.height(12.dp))

            // Parcela
            FormLabel("Parcela *")

            var parcelFieldSize by remember {
                mutableStateOf(IntSize.Zero)
            }

            val density = LocalDensity.current

            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        parcelExpanded = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged {
                            parcelFieldSize = it
                        },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = TreeColors.Text
                    )
                ) {
                    Text(
                        parcel?.name ?: "Seleccionar parcela",
                        modifier = Modifier.weight(1f)
                    )

                    Icon(
                        Icons.Default.ArrowDropDown,
                        contentDescription = null
                    )
                }

                DropdownMenu(
                    expanded = parcelExpanded,
                    onDismissRequest = {
                        parcelExpanded = false
                    },
                    modifier = Modifier
                        .width(with(density) {
                            parcelFieldSize.width.toDp()
                        })
                        .background(Color.White)
                ) {
                    parcels.forEach { item ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    item.name,
                                    fontSize = 14.sp,
                                    fontWeight = if (parcel?.id == item.id)
                                        FontWeight.Bold
                                    else FontWeight.Normal
                                )
                            },
                            trailingIcon = {
                                if (parcel?.id == item.id) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Seleccionada",
                                        tint = TreeColors.Primary
                                    )
                                }
                            },
                            onClick = {
                                parcel = item
                                parcelExpanded = false
                                saveError = null
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Ubicación: pendiente de implementar GPS.
            FormLabel("Ubicación")

            val latitude = diagnosisLocation?.latitude
            val longitude = diagnosisLocation?.longitude

            if (latitude != null && longitude != null) {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Color.White,
                            RoundedCornerShape(12.dp)
                        )
                        .border(
                            1.dp,
                            TreeColors.Border,
                            RoundedCornerShape(12.dp)
                        )
                        .padding(10.dp)
                ) {

                    // Coordenadas encima del mapa
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Latitud",
                                fontSize = 11.sp,
                                color = TreeColors.SecondaryText
                            )
                            Text(
                                "%.6f".format(Locale.US, latitude),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Longitud",
                                fontSize = 11.sp,
                                color = TreeColors.SecondaryText
                            )
                            Text(
                                "%.6f".format(Locale.US, longitude),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    diagnosisLocation.accuracy?.let {
                        Text(
                            "Precisión aproximada: ±${it.toInt()} m",
                            fontSize = 11.sp,
                            color = TreeColors.SecondaryText
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // Mapa compacto
                    TreeLocationMap(
                        latitude = latitude,
                        longitude = longitude
                    )
                }

            } else {

                Text(
                    "No hay coordenadas disponibles para este diagnóstico.",
                    fontSize = 12.sp,
                    color = TreeColors.SecondaryText
                )
            }

            Spacer(Modifier.height(12.dp))

            // Observaciones
            FormLabel("Observaciones (opcional)")

            OutlinedTextField(
                value = description,
                onValueChange = {
                    description = it
                    saveError = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                shape = RoundedCornerShape(12.dp),
                placeholder = {
                    Text(
                        "Ej. Árbol en la esquina del lote",
                        fontSize = 13.sp
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TreeColors.Primary,
                    unfocusedBorderColor = TreeColors.Border
                )
            )

            // Error de guardado
            if (saveError != null) {
                Spacer(Modifier.height(8.dp))

                Text(
                    text = saveError!!,
                    color = Color.Red,
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(20.dp))
        }

        // Crear árbol
        // Crear árbol
        Button(
            onClick = {

                if (isSaving) return@Button

                saveError = null

                val selectedParcel = parcel
                val createdByUserId = user?.id

                when {
                    selectedParcel == null -> {
                        saveError = "Selecciona una parcela."
                    }

                    createdByUserId == null -> {
                        saveError = "No se pudo identificar al usuario."
                    }

                    else -> {
                        isSaving = true

                        val locationData = diagnosisLocation
                        var referenceImageId: Long? = null

                        try {
                            // 1. Registrar fotografía, si existe.
                            val photoPath = referencePhotoPath

                            if (photoPath != null) {
                                val photoFile = File(photoPath)

                                if (!photoFile.exists() || photoFile.length() == 0L) {
                                    throw IllegalStateException(
                                        "La fotografía de referencia no es válida."
                                    )
                                }

                                val imageId = dbManager.insertImage(
                                    filePath = photoPath,
                                    optimizedFilePath = null,
                                    capturedAt = referencePhotoCapturedAt,
                                    imageType = "TREE_REFERENCE"
                                )

                                if (imageId <= 0L) {
                                    throw IllegalStateException(
                                        "No se pudo registrar la fotografía."
                                    )
                                }

                                referenceImageId = imageId
                            }

                            // 2. Crear árbol asociado a la fotografía.
                            val treeId = dbManager.insertTree(
                                cropFieldId = selectedParcel.id,
                                createdByUserId = createdByUserId,
                                description = description,
                                latitude = locationData?.latitude,
                                longitude = locationData?.longitude,
                                locationAccuracy = locationData?.accuracy,
                                referenceImageId = referenceImageId
                            )

                            if (treeId > 0L) {
                                isSaving = false
                                onCreate()
                            } else {
                                throw IllegalStateException(
                                    "No se pudo guardar el árbol."
                                )
                            }

                        } catch (e: Exception) {

                            Log.e(
                                "CREATE_TREE",
                                "Error creando árbol",
                                e
                            )

                            // Eliminar metadatos de imagen si fueron insertados.
                            referenceImageId?.let {
                                dbManager.deleteImageMetadata(it)
                            }

                            // Eliminar archivo de referencia.
                            referencePhotoPath?.let {
                                File(it).delete()
                            }

                            referencePhotoPath = null
                            referencePhotoCapturedAt = 0L

                            saveError = e.message
                                ?: "Ocurrió un error al crear el árbol."

                            isSaving = false
                        }
                    }
                }
            },
            enabled = parcel != null &&
                    user?.id != null &&
                    !isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = TreeColors.Primary
            )
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    "Crear árbol",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (showCamera) {

            Dialog(
                onDismissRequest = {
                    showCamera = false
                },
                properties = DialogProperties(
                    usePlatformDefaultWidth = false
                )
            ) {

                TreeReferenceCamera(
                    onPhotoCaptured = { path ->

                        referencePhotoPath?.let { oldPath ->
                            if (oldPath != path) {
                                File(oldPath).delete()
                            }
                        }

                        referencePhotoPath = path
                        referencePhotoCapturedAt = System.currentTimeMillis()

                        saveError = null
                        showCamera = false
                    },
                    onClose = {
                        showCamera = false
                    }
                )
            }
        }
    }
}

@Composable
fun TreeLocationMap(
    latitude: Double,
    longitude: Double
) {
    val mapView = rememberMapViewWithLifecycle()

    val location = remember(latitude, longitude) {
        LatLng(latitude, longitude)
    }

    var mapLibreMap by remember {
        mutableStateOf<MapLibreMap?>(null)
    }

    val styleJson = """
        {
          "version": 8,
          "sources": {
            "arcgis-satellite": {
              "type": "raster",
              "tiles": [
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
              ],
              "tileSize": 256
            }
          },
          "layers": [
            {
              "id": "satellite-layer",
              "type": "raster",
              "source": "arcgis-satellite"
            }
          ]
        }
    """.trimIndent()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFF4F7F5))
    ) {

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                mapView.apply {

                    getMapAsync { map ->

                        mapLibreMap = map

                        map.setStyle(
                            Style.Builder().fromJson(styleJson)
                        ) { style ->

                            val sourceId = "tree-location-source"

                            val point = Point.fromLngLat(
                                longitude,
                                latitude
                            )

                            style.addSource(
                                GeoJsonSource(sourceId, point)
                            )

                            // Círculo exterior
                            style.addLayer(
                                CircleLayer(
                                    "tree-location-circle",
                                    sourceId
                                ).withProperties(
                                    PropertyFactory.circleColor("#A5D6A7"),
                                    PropertyFactory.circleRadius(11f),
                                    PropertyFactory.circleOpacity(0.7f)
                                )
                            )

                            // Punto central
                            style.addLayer(
                                CircleLayer(
                                    "tree-location-point",
                                    sourceId
                                ).withProperties(
                                    PropertyFactory.circleColor("#07983D"),
                                    PropertyFactory.circleRadius(6f),
                                    PropertyFactory.circleStrokeColor("#FFFFFF"),
                                    PropertyFactory.circleStrokeWidth(2f)
                                )
                            )

                            // Posición inicial
                            map.cameraPosition =
                                CameraPosition.Builder()
                                    .target(location)
                                    .zoom(17.0)
                                    .build()

                            map.uiSettings.isLogoEnabled = false
                            map.uiSettings.isAttributionEnabled = false
                        }
                    }
                }
            }
        )

        // Controles del mapa
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .background(
                    Color.White,
                    RoundedCornerShape(8.dp)
                )
                .border(
                    1.dp,
                    Color(0xFFE0E0E0),
                    RoundedCornerShape(8.dp)
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            // Acercar
            IconButton(
                onClick = {
                    mapLibreMap?.animateCamera(
                        CameraUpdateFactory.zoomIn()
                    )
                },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Acercar",
                    tint = Color.Black
                )
            }

            HorizontalDivider(
                modifier = Modifier.width(30.dp),
                color = Color(0xFFE0E0E0)
            )

            // Alejar
            IconButton(
                onClick = {
                    mapLibreMap?.animateCamera(
                        CameraUpdateFactory.zoomOut()
                    )
                },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    Icons.Default.Remove,
                    contentDescription = "Alejar",
                    tint = Color.Black
                )
            }

            HorizontalDivider(
                modifier = Modifier.width(30.dp),
                color = Color(0xFFE0E0E0)
            )

            // Centrar ubicación
            IconButton(
                onClick = {
                    mapLibreMap?.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(
                            location,
                            17.0
                        )
                    )
                },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    Icons.Default.MyLocation,
                    contentDescription = "Centrar ubicación",
                    tint = Color(0xFF07983D)
                )
            }
        }
    }
}
@Composable
private fun FormLabel(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = TreeColors.Text
    )
    Spacer(Modifier.height(6.dp))
}
