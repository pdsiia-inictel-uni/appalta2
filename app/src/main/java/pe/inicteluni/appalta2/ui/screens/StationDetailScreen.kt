package pe.inicteluni.appalta2.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.MapLibreMap
// --- 1. Paleta de Colores ---
import org.maplibre.android.maps.MapLibreMapOptions // <-- No olvides agregar este import arriba
import org.maplibre.android.maps.Style
import android.animation.ValueAnimator
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.res.painterResource
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.geojson.Point
import pe.inicteluni.appalta2.R
import pe.inicteluni.appalta2.network.StationResponse
import pe.inicteluni.appalta2.network.batteryPercent
import pe.inicteluni.appalta2.network.humidity
import pe.inicteluni.appalta2.network.pressure
import pe.inicteluni.appalta2.network.soilMoisture
import pe.inicteluni.appalta2.network.soilPh
import pe.inicteluni.appalta2.network.soilTemperature
import pe.inicteluni.appalta2.network.temperature
import pe.inicteluni.appalta2.ui.components.AssistantFab
import pe.inicteluni.appalta2.ui.viewmodels.StationViewModel

val LiveGreen = Color(0xFF4CAF50)

// Colores específicos para las tarjetas de condiciones
val TempBg = Color(0xFFFFF3E0)
val TempIconBg = Color(0xFFFFCC80)
val TempIconTint = Color(0xFFE65100)

val HumBg = Color(0xFFE3F2FD)
val HumIconBg = Color(0xFF90CAF9)
val HumIconTint = Color(0xFF0D47A1)

val PhBg = Color(0xFFE8F5E9)
val PhIconBg = Color(0xFFA5D6A7)
val PhIconTint = Color(0xFF1B5E20)

val SoilTempBg = Color(0xFFFFEBEE)
val SoilTempIconBg = Color(0xFFEF9A9A)
val SoilTempIconTint = Color(0xFFC62828)

val PressureBg = Color(0xFFF3E5F5)
val PressureIconBg = Color(0xFFCE93D8)
val PressureIconTint = Color(0xFF6A1B9A)

val SoilHumBg = Color(0xFFFFFDE7)
val SoilHumIconBg = Color(0xFFFFF59D)
val SoilHumIconTint = Color(0xFF827717)
private const val ASSISTANT_HINT_MS = 6_000L

@Composable
fun StationDetailScreen(onBackClick: () -> Unit,
                        viewModel: StationViewModel,
                        onMetricClick: (String) -> Unit,
                        onAskAiClick: () -> Unit) {

    val station by viewModel.selectedStation.collectAsState()

    val refreshing by viewModel.refreshing.collectAsState()

    val scrollState = rememberScrollState()
    // Burbuja de ayuda del asistente: una vez por visita; se oculta sola o al hacer scroll
    var showAssistantHint by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(ASSISTANT_HINT_MS)
        showAssistantHint = false
    }
    LaunchedEffect(scrollState.isScrollInProgress) {
        if (scrollState.isScrollInProgress) showAssistantHint = false
    }

    LaunchedEffect(station?.station_code) {

        if (station != null) {

            viewModel.refreshSelectedStation()

        }

    }

    Scaffold(
        containerColor = BackgroundGray,
        topBar = {
            CustomTopBar(onBackClick = onBackClick)
        },
        floatingActionButton = {
            if (station != null) {
                AssistantFab(showHint = showAssistantHint, onClick = onAskAiClick)
            }
        }
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(horizontal =20.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            MapSectionCard(station)
            Spacer(modifier = Modifier.height(24.dp))
            // Título "Condiciones Actuales" y botón actualizar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    text = "Últimas Lecturas",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = formatRelativeTime(station?.measurement_timestamp),
                    fontSize = 16.sp,
                    color = TextGray
                )

                Spacer(modifier = Modifier.width(12.dp))

                if (refreshing) {

                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = PrimaryGreen
                    )

                } else {

                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Actualizar",
                        tint = TextGray,
                        modifier = Modifier.clickable {
                            viewModel.refreshSelectedStation()
                        }
                    )

                }

            }

            Spacer(modifier = Modifier.height(16.dp))

            // Cuadrícula de Condiciones (usando Rows para evitar scroll anidado)
            ConditionsGrid( station = station,
                            onMetricClick)

            // Espacio para que el botón flotante del asistente no tape la última tarjeta
            Spacer(modifier = Modifier.height(104.dp))
        }

    }

}

val BatteryLowAmber = Color(0xFFF9A825)

// Verde con carga normal, ámbar a partir de 50 %, rojo a partir de 20 %, gris sin datos
fun batteryColor(percent: Int?): Color = when {
    percent == null -> TextGray
    percent <= 20 -> OfflineRed
    percent <= 50 -> BatteryLowAmber
    else -> PrimaryGreen
}

@Composable
fun MapSectionCard(
    station: StationResponse?
){
    val context = LocalContext.current
    val stationLocation = remember(station) {

        LatLng(

            station?.latitude ?: -12.08387,

            station?.longitude ?: -76.99706

        )

    }

    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }

    val mapView =  rememberMapViewWithLifecycle()

    val arcGisStyleJson = """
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

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, CardBorderGray)
    ){
        Column {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ){
                Column(modifier = Modifier.weight(1f)){
                    Text(text = station?.station_code ?: "",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.Black
                    )
                    Text(
                        text = "Lat: ${station?.latitude}, Lng: ${station?.longitude}",
                        fontSize = 12.sp,
                        color = TextGray
                    )
                }
                // Badge de Batería (reportada por la estación en %)
                val battery = station?.batteryPercent()
                val batteryColor = batteryColor(battery)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .border(1.dp, CardBorderGray, RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.icon_batery),
                        contentDescription = battery?.let { "Batería $it%" } ?: "Batería sin datos",
                        tint = batteryColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = battery?.let { "$it%" } ?: "--",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = batteryColor
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = "Ubicación",
                        tint = PrimaryGreen,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp))
                    .background(Color(0xFFF4F7F5))
            ){
                var pulseAnimator by remember { mutableStateOf<ValueAnimator?>(null) }

                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = {
                        // USAMOS LA VARIABLE mapView QUE YA TIENE EL CICLO DE VIDA (sin el "ctx -> MapView(ctx)")
                        mapView.apply {
                            getMapAsync { map ->
                                mapLibreMap = map

                                // FORZAR EL ESTILO DE FORMA EXPLÍCITA
                                map.setStyle(Style.Builder().fromJson(arcGisStyleJson)) { style ->
                                    // 1. Crear la fuente de datos con la coordenada de la estación
                                    val sourceId = "station-source"
                                    val stationPoint = Point.fromLngLat(stationLocation.longitude, stationLocation.latitude)
                                    style.addSource(GeoJsonSource(sourceId, stationPoint))

                                    // 2. Capa 1: El "Aura" que va a palpitar (Verde clarito)
                                    val pulseLayerId = "station-pulse-layer"
                                    val pulseLayer = CircleLayer(pulseLayerId, sourceId).withProperties(
                                        PropertyFactory.circleColor("#A5D6A7"), // Verde claro
                                        PropertyFactory.circleRadius(10f),
                                        PropertyFactory.circleOpacity(0.6f),
                                        PropertyFactory.circleStrokeWidth(0f)
                                    )
                                    style.addLayer(pulseLayer)
                                    // 3. Capa 2: El punto central sólido (Verde oscuro)
                                    val dotLayerId = "station-dot-layer"
                                    val dotLayer = CircleLayer(dotLayerId, sourceId).withProperties(
                                        PropertyFactory.circleColor("#00643C"), // Tu PrimaryGreen
                                        PropertyFactory.circleRadius(6f),
                                        PropertyFactory.circleStrokeColor("#FFFFFF"), // Borde blanco
                                        PropertyFactory.circleStrokeWidth(2f)
                                    )
                                    style.addLayer(dotLayer)

                                    // 4. Crear la animación de latido infinito
                                    // Guardamos el animador en la variable de estado
                                    pulseAnimator = ValueAnimator.ofFloat(8f, 25f).apply {
                                        duration = 1500
                                        repeatCount = ValueAnimator.INFINITE
                                        repeatMode = ValueAnimator.RESTART

                                        addUpdateListener { animator ->
                                            // 2. LA SOLUCIÓN: Validar que el estilo siga vivo antes de tocarlo
                                            if (style!= null && style.isFullyLoaded) {
                                                val currentRadius = animator.animatedValue as Float
                                                val currentOpacity = 1f - ((currentRadius - 8f) / 17f)

                                                val layer = style.getLayerAs<CircleLayer>(pulseLayerId)
                                                layer?.setProperties(
                                                    PropertyFactory.circleRadius(currentRadius),
                                                    PropertyFactory.circleOpacity(currentOpacity)
                                                )
                                            } else {
                                                // Si el mapa se está destruyendo o recargando, paramos este animador
                                                animator.cancel()
                                            }
                                        }
                                        start()
                                    }

                                    // Esto se ejecuta cuando el estilo se carga correctamente
                                    map.cameraPosition = org.maplibre.android.camera.CameraPosition.Builder()
                                        .target(stationLocation)
                                        .zoom(16.0)
                                        .build()
                                }

                                map.uiSettings.isLogoEnabled = false
                                map.uiSettings.isAttributionEnabled = false
                            }
                        }
                    },
                    // CUANDO EL COMPONENTE DESAPARECE, DETENEMOS LA ANIMACIÓN
                    onRelease = {
                        pulseAnimator?.cancel()
                        pulseAnimator?.removeAllUpdateListeners()
                    }
                )

                // Controles de Zoom Flotantes
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                        .wrapContentWidth()
                        .background(Color.White, RoundedCornerShape(6.dp))
                        .border(1.dp, CardBorderGray, RoundedCornerShape(6.dp)),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        painter = painterResource(R.drawable.icon_mas),
                        contentDescription = "Acercar",
                        modifier = Modifier
                            .size(32.dp)
                            .clickable {
                                // Llamamos al motor clásico para hacer zoom in de forma animada
                                mapLibreMap?.animateCamera(CameraUpdateFactory.zoomIn())
                            }
                            .padding(6.dp),
                        tint = Color.Black
                    )
                    HorizontalDivider(
                        modifier = Modifier.width(32.dp),
                        color = CardBorderGray,
                        thickness = 1.dp
                    )
                    Icon(
                        painter = painterResource(R.drawable.icon_menos),
                        contentDescription = "Alejar",
                        modifier = Modifier
                            .size(32.dp)
                            .clickable {
                                // Llamamos al motor clásico para hacer zoom out de forma animada
                                mapLibreMap?.animateCamera(CameraUpdateFactory.zoomOut())
                            }
                            .padding(6.dp),
                        tint = Color.Black
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

            }

        }
    }
}

@Composable
fun CustomTopBar(onBackClick: () -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(horizontal =  16.dp, vertical = 16.dp),
            //verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Volver",
                tint = PrimaryGreen,
                modifier = Modifier
                    .size(28.dp)
                    .clickable { onBackClick() }
            )

            Spacer(modifier = Modifier.width(16.dp))

            Text(
                text = "Estacion\nAgrometeorologica",
                color = PrimaryGreen,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 24.sp,
                modifier = Modifier.weight(1f)
            )

            Row(verticalAlignment = Alignment.CenterVertically){
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(LiveGreen)
                )

                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Live",
                    color = PrimaryGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
        HorizontalDivider(color = CardBorderGray, thickness = 1.dp)
    }
}

@Composable
fun ConditionsGrid(
    station: StationResponse?,
    onMetricClick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ConditionCard(
                title = "Temp. Ambiental", value = "${station?.temperature() ?: "--"}°C", bgCard = TempBg, bgIcon = TempIconBg, tintIcon = TempIconTint,
                icon = R.drawable.icon_sol, modifier = Modifier.weight(1f),
                onClick = { onMetricClick("ambient_temperature") }
            )
            ConditionCard(
                title = "Humedad", value = "${station?.humidity() ?: "--"}%", bgCard = HumBg, bgIcon = HumIconBg, tintIcon = HumIconTint,
                icon = R.drawable.ic_agua, modifier = Modifier.weight(1f),
                onClick = { onMetricClick("ambient_humidity") }
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ConditionCard(
                title = "ph del Suelo", value = "${station?.soilPh() ?: "--"}", bgCard = PhBg, bgIcon = PhIconBg, tintIcon = PhIconTint,
                icon = R.drawable.icon_ph, modifier = Modifier.weight(1f),
                onClick = { onMetricClick("soil_ph") }
            )
            ConditionCard(
                title = "Temp. Suelo", value = "${station?.soilTemperature() ?: "--"}°C", bgCard = SoilTempBg, bgIcon = SoilTempIconBg, tintIcon = SoilTempIconTint,
                icon = R.drawable.icon_temperature, modifier = Modifier.weight(1f),
                onClick = { onMetricClick("soil_temperature") }
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ConditionCard(
                title = "Presion Atmosferica", value = "${station?.pressure() ?: "--"} hPa", bgCard = PressureBg, bgIcon = PressureIconBg, tintIcon = PressureIconTint,
                icon = R.drawable.icon_pres, modifier = Modifier.weight(1f),
                onClick = { onMetricClick("atmospheric_pressure") }
            )
            ConditionCard(
                title = "Humedad de Suelo", value = "${station?.soilMoisture() ?: "--"}%", bgCard = SoilHumBg, bgIcon = SoilHumIconBg, tintIcon = SoilHumIconTint,
                icon = R.drawable.ic_humedad, modifier = Modifier.weight(1f),
                onClick = { onMetricClick("soil_moisture") }
            )
        }
    }
}

// --- 10. Componente: Tarjeta Muestreadora de Condición ---
@Composable
fun ConditionCard(
    title: String,
    value: String,
    bgCard: Color,
    bgIcon: Color,
    tintIcon: Color,
    icon: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(130.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = bgCard
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(bgIcon),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = title,
                        tint = tintIcon,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Tendencia",
                    tint = Color.Gray.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp)
                )
            }

            Column {
                Text(
                    text = value,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.Black
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = title,
                    fontSize = 12.sp,
                    color = Color.DarkGray
                )
            }
        }
    }
}

// =====================================================================
// FUNCIONES AUXILIARES PARA EL CICLO DE VIDA
// =====================================================================

@Composable
fun rememberMapViewWithLifecycle(): MapView {
    val context = LocalContext.current
    val mapView = remember {
        // EL SECRETO: Habilitar TextureMode para que Jetpack Compose pueda
        // aplicar el 'clip' de bordes redondeados sin romper el mapa.
        val options = MapLibreMapOptions.createFromAttributes(context).textureMode(true)
        MapView(context, options)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(
        lifecycleOwner, mapView
    ) {
        val lifecycleObserver = LifecycleEventObserver{
            _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> mapView.onCreate(null)
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            mapView.onDestroy()
        }
    }
    return mapView
}
