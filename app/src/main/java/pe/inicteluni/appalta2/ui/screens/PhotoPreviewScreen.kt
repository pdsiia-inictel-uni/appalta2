package pe.inicteluni.appalta2.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import pe.inicteluni.appalta2.R
import pe.inicteluni.appalta2.data.db.DatabaseManager
import pe.inicteluni.appalta2.data.db.LeafConditionUI
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import kotlin.math.roundToInt
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoPreviewScreen(uri: String, id_diagnosis: Long, navController: NavController) {
    val context = LocalContext.current
    val dbManager = remember { DatabaseManager(context) }

    var selectedTree by remember(id_diagnosis) {
        mutableStateOf<TreeUi?>(null)
    }

    // Lista de plagas detectadas en esta foto específica
    val detectedSymptoms = remember { mutableStateListOf<LeafConditionUI>() }

    // ESTADO CLAVE: Guarda cuál chip está seleccionado actualmente
    var selectedSymptom by remember { mutableStateOf<LeafConditionUI?>(null) }

    val imageUri = remember(uri) { Uri.parse(Uri.decode(uri)) }

    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(id_diagnosis) {
        val tree = dbManager.getTreeAssociatedWithDiagnosis(id_diagnosis)

        selectedTree = tree?.let {
            TreeUi(
                id = it.id,
                code = it.code,
                parcelName = it.parcelName?: ""
            )
        }
    }

    LaunchedEffect(Unit) {
        detectedSymptoms.clear()

        val sintomasDesdeBD = dbManager.getConditionsByDiagnosis(id_diagnosis)
        detectedSymptoms.addAll(sintomasDesdeBD)

        // Seleccionamos por defecto la primera plaga para que no aparezca en blanco
        if (sintomasDesdeBD.isNotEmpty()) {
            selectedSymptom = sintomasDesdeBD.first()
        }

    }

    DisposableEffect(lifecycleOwner, id_diagnosis) {

        val observer = LifecycleEventObserver { _, event ->

            if (event == Lifecycle.Event.ON_RESUME) {

                val tree = dbManager.getTreeAssociatedWithDiagnosis(
                    id_diagnosis
                )

                selectedTree = tree?.let {
                    TreeUi(
                        id = it.id,
                        code = it.code,
                        parcelName = it.parcelName?: ""
                    )
                }
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black) // Fondo oscuro por si la imagen no cubre todo
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        TopAppBar(
            title = { Text("Diagnóstico", color = Color.Black) },
            navigationIcon = {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.Black)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White),
            // Sin el margen de la barra de estado: lo maneja la pantalla contenedora (igual que antes)
            windowInsets = WindowInsets(0)
        )

        // Imagen
        AsyncImage(
            model = imageUri,
            contentDescription = "Foto capture",
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 400.dp), // Ajusta según qué tan grande quieras la imagen
            contentScale = ContentScale.Crop
        )

        // Contenedor estilo "Bottom Sheet" (Panel inferior)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = (-20).dp), // Sube el panel un poco sobre la imagen
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                // 1. CABECERA: Etiqueta de Alerta y Botón Cerrar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isHealthy = detectedSymptoms.size == 1 && detectedSymptoms.first().clase.idModelClass == 0

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .background(
                                color = if (isHealthy) Color(0xFFE8F5E9) else Color(0xFFFFF3E0),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        if (isHealthy) {
                            Icon(
                                painter = painterResource(R.drawable.ic_success),
                                //imageVector = if (isHealthy) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = "Estado",
                                tint = if (isHealthy) Color(0xFF2E7D32) else Color(0xFFE65100),
                                modifier = Modifier.size(16.dp)
                            )
                        }else{
                            Icon(
                                Icons.Default.Info, // Asegúrate de tener importado material icons
                                contentDescription = "Alerta",
                                tint = Color(0xFFE65100),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isHealthy) "Saludable" else if (detectedSymptoms.size >1) "${detectedSymptoms.size} condiciones detectadas" else "Alerta",
                            color = if (isHealthy) Color(0xFF2E7D32) else Color(0xFFE65100),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Botón X (Cerrar)
                    IconButton(
                        onClick = { navController.popBackStack() },
                        modifier = Modifier
                            .size(32.dp)
                            .background(Color(0xFFF5F5F5), CircleShape)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.Gray, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // 2. CHIPS: Fila de plagas detectadas (Interactivo)
                if (detectedSymptoms.size > 0 && detectedSymptoms.first().clase.idModelClass != 0) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(detectedSymptoms) { sintoma ->
                            val isSelected = sintoma.clase.idModelClass == selectedSymptom?.clase?.idModelClass
                            val porcentaje = (sintoma.probabilidad * 100).roundToInt()

                            // Extraer un nombre corto para el chip (Opcional, si tu BD tiene nombres muy largos)
                            val nombreCorto = sintoma.clase.name.replace("Hoja con ", "").replace("Hoja ", "").take(15) + "..."

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (isSelected) Color.White else Color(0xFFF8F9FA),
                                // Usamos BorderStroke (o null si no está seleccionado) en lugar de border()
                                border = if (isSelected) BorderStroke(1.dp, Color(0xFFE0E0E0)) else null,
                                modifier = Modifier.clickable {
                                    selectedSymptom = sintoma
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    // Punto de color (Naranja si está seleccionado, Gris si no)
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(
                                                color = if (isSelected) Color(0xFFE65100) else Color(
                                                    0xFF9E9E9E
                                                ),
                                                shape = CircleShape
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = nombreCorto, //"$nombreCorto ($porcentaje%)",
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) Color.Black else Color.DarkGray
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // 3. CONTENIDO DINÁMICO (Cambia según el chip seleccionado)
                selectedSymptom?.let { actual ->
                    val diagnose_cls = actual.clase

                    // Título Principal
                    Text(
                        text = diagnose_cls.name,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                        color = Color.Black,
                        lineHeight = 28.sp
                    )

                    // Subtítulo (Taxonomía)
                    if (!diagnose_cls.pest_taxonomy.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = diagnose_cls.pest_taxonomy,
                            fontStyle = FontStyle.Italic,
                            fontSize = 15.sp,
                            color = Color.DarkGray
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Descripción
                    Text(
                        text = diagnose_cls.description,
                        fontSize = 15.sp,
                        color = Color(0xFF333333),
                        lineHeight = 24.sp
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // RECOMENDACIONES ESPECÍFICAS
                    if (diagnose_cls.titulo_recomendacion_1 != null) {
                        HorizontalDivider(color = Color(0xFFEEEEEE), thickness = 1.dp)
                        Spacer(modifier = Modifier.height(24.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = Color(0xFF2E7D32),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "RECOMENDACIONES GENERALES",
                                color = Color(0xFF757575),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        RecommendationItem(
                            title = diagnose_cls.titulo_recomendacion_1 + ":",
                            description = diagnose_cls.recomendacion_1 ?: ""
                        )
                    }

                    if (diagnose_cls.titulo_recomendacion_2 != null) {
                        RecommendationItem(
                            title = diagnose_cls.titulo_recomendacion_2 + ":",
                            description = diagnose_cls.recomendacion_2 ?: ""
                        )
                    }

                    if (diagnose_cls.titulo_recomendacion_3 != null) {
                        RecommendationItem(
                            title = diagnose_cls.titulo_recomendacion_3 + ":",
                            description = diagnose_cls.recomendacion_3 ?: ""
                        )
                    }

                    Spacer(modifier = Modifier.height(32.dp))

                }

                TreeAssociationCard(
                    selectedTree = selectedTree,
                    onClick = {
                        navController.navigate("assign_tree/$id_diagnosis")
                    }
                )

                Spacer(Modifier.height(24.dp))

            }
        }
    }
}

// Composable auxiliar para los bullets de recomendaciones
@Composable
fun RecommendationItem(title: String, description: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalAlignment = Alignment.Top // ¡Corregido aquí!
    ) {
        Text(
            text = "•",
            fontSize = 18.sp,
            color = Color(0xFF2E7D32), // Bullet verde
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(
            text = buildAnnotatedString {
                withStyle(style = SpanStyle(
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF212121)
                )
                ) {
                    append("$title ")
                }
                withStyle(style = SpanStyle(color = Color(0xFF424242))) {
                    append(description)
                }
            },
            fontSize = 14.sp,
            lineHeight = 22.sp
        )
    }
}
