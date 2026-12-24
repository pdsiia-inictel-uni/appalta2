package pe.inicteluni.appalta2.ui.screens
import android.annotation.SuppressLint
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.inicteluni.appalta2.R
import pe.inicteluni.appalta2.network.SensorMeasurementHistoryItem
import pe.inicteluni.appalta2.ui.components.SensorChart
import pe.inicteluni.appalta2.ui.viewmodels.HistoryRange
import pe.inicteluni.appalta2.ui.viewmodels.StationViewModel

// --- ESTRUCTURA DE DATOS PARA LA PANTALLA DINÁMICA ---
data class MetricConfig(
    val title: String, val chartTitle: String, val unit: String,
    val icon: Int, val themeColor: Color, val lightBgColor: Color,
    val maxVal: String, val maxBg: Color, val maxText: Color,
    val avgVal: String, val avgBg: Color, val avgText: Color,
    val minVal: String, val minBg: Color, val minText: Color,
    val readings: List<Pair<String, String>>
)

// --- REPOSITORIO FALSO DE CONFIGURACIONES (Mapeo por ID) ---
fun getMetricConfig(metricId: String): MetricConfig {
    return when (metricId) {
        "ambient_temperature" -> MetricConfig(
            "Temp. Ambiental", "Fluctuación Térmica", "°C", R.drawable.icon_sol,
            Color(0xFFFF8A65), Color(0xFFFBE9E7),
            "26°C", Color(0xFFFFCCBC), Color(0xFFD84315),
            "22°C", Color(0xFFEEEEEE), Color(0xFF424242),
            "18°C", Color(0xFFE3F2FD), Color(0xFF1565C0),
            listOf("22.4 °C" to "Hace 5 minutos", "21.8 °C" to "Hace 20 minutos", "20.5 °C" to "Hace 45 minutos")
        )
        "ambient_humidity" -> MetricConfig(
            "Humedad", "Fluctuación de Humedad", "%", R.drawable.ic_agua,
            Color(0xFF29B6F6), Color(0xFFE1F5FE),
            "65%", Color(0xFFBBDEFB), Color(0xFF0D47A1),
            "60%", Color(0xFFEEEEEE), Color(0xFF424242),
            "55%", Color(0xFFE3F2FD), Color(0xFF1565C0),
            listOf("60.5 %" to "Hace 5 minutos", "59.8 %" to "Hace 20 minutos", "62.1 %" to "Hace 45 minutos")
        )
        "soil_ph" -> MetricConfig(
            "ph del Suelo", "Fluctuación de pH", "pH", R.drawable.icon_ph,
            Color(0xFF66BB6A), Color(0xFFE8F5E9),
            "6.5 pH", Color(0xFFC8E6C9), Color(0xFF2E7D32),
            "6.2 pH", Color(0xFFEEEEEE), Color(0xFF424242),
            "5.9 pH", Color(0xFFDCEDC8), Color(0xFF33691E),
            listOf("6.2 pH" to "Hace 5 minutos", "6.1 pH" to "Hace 20 minutos", "6.3 pH" to "Hace 45 minutos")
        )
        "soil_temperature" -> MetricConfig(
            "Temp. Suelo", "Fluctuación Térmica (Suelo)", "°C", R.drawable.icon_temperature,
            Color(0xFF8D6E63), Color(0xFFEFEBE9),
            "20°C", Color(0xFFFFCCBC), Color(0xFFD84315),
            "18°C", Color(0xFFEEEEEE), Color(0xFF424242),
            "16°C", Color(0xFF64B5F6), Color(0xFF0D47A1),
            listOf("18.2 °C" to "Hace 5 minutos", "17.9 °C" to "Hace 20 minutos", "18.5 °C" to "Hace 45 minutos")
        )
        "atmospheric_pressure" -> MetricConfig(
            "Presion Atmosferica", "Fluctuación de Presión", "hPa", R.drawable.icon_pres,
            Color(0xFFAB47BC), Color(0xFFF3E5F5),
            "1016 hPa", Color(0xFFF3E5F5), Color(0xFF6A1B9A),
            "1014 hPa", Color(0xFFEEEEEE), Color(0xFF424242),
            "1012 hPa", Color(0xFFF3E5F5), Color(0xFF6A1B9A),
            listOf("1014 hPa" to "Hace 5 minutos", "1013 hPa" to "Hace 20 minutos", "1015 hPa" to "Hace 45 minutos")
        )
        else -> MetricConfig( // hum_suelo por defecto
            "Humedad de Suelo", "Fluctuación de Humedad (Suelo)", "%", R.drawable.ic_humedad,
            Color(0xFFD4E157), Color(0xFFF9FBE7),
            "35%", Color(0xFFF9FBE7), Color(0xFF827717),
            "30%", Color(0xFFEEEEEE), Color(0xFF424242),
            "25%", Color(0xFFF9FBE7), Color(0xFF827717),
            listOf("30.2 %" to "Hace 5 minutos", "29.7 %" to "Hace 20 minutos", "31.0 %" to "Hace 45 minutos")
        )
    }
}
// --- PANTALLA PRINCIPAL DEL HISTORIAL ---

@SuppressLint("DefaultLocale")
@Composable
fun MetricHistoryScreen(metricId: String,
                        viewModel: StationViewModel,
                        onBackClick : ()-> Unit){
    val config = getMetricConfig(metricId)
    val PrimaryGreen = Color(0xFF00643C)

    val history by viewModel.sensorHistory.collectAsState()
    val measurements = history?.measurements ?: emptyList()
    val historyRange by viewModel.historyRange.collectAsState()
    val loading by viewModel.historyLoading.collectAsState()

    val values = measurements.map { it.value }

    val max = values.maxOrNull()

    val min = values.minOrNull()

    val avg =
        if (values.isNotEmpty())
            values.average()
        else
            null

    LaunchedEffect(metricId) {
        viewModel.changeHistoryRange(
            sensorCode = metricId,
            range = HistoryRange.HOURS_24
        )
    }

    Scaffold(
        containerColor = Color(0xFFF7F8F9),
        topBar = {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver",
                        tint = PrimaryGreen,
                        modifier = Modifier
                            .size(28.dp)
                            .clickable { onBackClick() }
                    )
                    Spacer(modifier =  Modifier.width(16.dp))
                    Text(
                        text = "Historial: ${config.title}",
                        color = PrimaryGreen,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 1.dp)
            }
        }
    ){
        paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                // Selector de Tiempo (24h, 7d, 1m)
                TimeSelector(
                    selected = historyRange,
                    onSelected = { range ->
                        viewModel.changeHistoryRange(
                            sensorCode = metricId,
                            range = range
                        )
                    }
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Tarjeta del Gráfico

                val chartMeasurements =
                    if (measurements.isEmpty()) {

                        listOf(
                            SensorMeasurementHistoryItem(
                                timestamp = 0,
                                value = 0.0
                            )
                        )

                    } else {

                        measurements

                    }

                SensorChart(
                    measurements = chartMeasurements,
                    themeColor = config.themeColor,
                    unit = config.unit,
                    range = historyRange
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ){
                    StatCard(title = "MÁXIMO", value = max?.let {
                        String.format("%.1f%s", it, config.unit)
                    } ?: "--", bg = config.maxBg, textCol = config.maxText, modifier = Modifier.weight(1f))
                    StatCard(title = "PROMEDIO", value = avg?.let {
                        String.format("%.1f%s", it, config.unit)
                    } ?: "--", bg = config.avgBg, textCol = config.avgText, modifier = Modifier.weight(1f))
                    StatCard(title = "MÍNIMO", value = min?.let {
                        String.format("%.1f%s", it, config.unit)
                    } ?: "--", bg = config.minBg, textCol = config.minText, modifier = Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Lecturas Recientes",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Lista de Lecturas Recientes

                measurements
                    .sortedByDescending { it.timestamp }
                    .take(20)
                    .forEach {

                        ReadingItemCard(

                            config = config,

                            value =
                                "${it.value} ${config.unit}",

                            time =
                                formatRelativeTime(it.timestamp)

                        )

                        Spacer(modifier = Modifier.height(12.dp))

                    }

                Spacer(modifier = Modifier.height(32.dp))
            }
    }
}

@Composable
fun TimeSelector(
    selected: HistoryRange,
    onSelected: (HistoryRange) -> Unit){
    val options = listOf(
        HistoryRange.HOURS_24,
        HistoryRange.DAYS_7,
        HistoryRange.MONTH_2
    )
    val PrimaryGreen = Color(0xFF00643C)
    // Variable de estado que recuerda la opción seleccionada (por defecto "24h")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFE8ECEF), RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ){
        options.forEach { option ->
            val isSelected = option == selected
            val text = when (option) {
                HistoryRange.HOURS_24 -> "24h"
                HistoryRange.DAYS_7 -> "7d"
                HistoryRange.MONTH_1 -> "1m"
                HistoryRange.MONTH_2-> "2m"
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    // Hacemos el clip ANTES del background y clickable para que el efecto de toque no se salga de los bordes curvos
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) PrimaryGreen else Color.Transparent)
                    .clickable { onSelected(option) } // <-- AQUÍ SE REALIZA EL CAMBIO AL HACER CLIC
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    color = if (isSelected) Color.White else Color.Gray,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun CurvedLineChart(
    values: List<SensorMeasurementHistoryItem>,
    themeColor: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        if (values.isEmpty()) return@Canvas

        // Si solo hay un punto, evitamos divisiones por cero
        if (values.size == 1) {
            val y = size.height / 2f
            drawCircle(color = themeColor, radius = 6f, center = Offset(size.width / 2f, y))
            return@Canvas
        }

        // 1. Obtener valores mínimos y máximos para el Eje Y (Valores de la métrica)
        val maxVal = values.maxOfOrNull { it.value } ?: 0.0
        val minVal = values.minOfOrNull { it.value } ?: 0.0
        val valRange = (maxVal - minVal).takeIf { it > 0.0 } ?: 1.0

        // 2. Obtener el rango de tiempo real para el Eje X (Timestamps)
        val minTime = values.minOfOrNull { it.timestamp } ?: 0L
        val maxTime = values.maxOfOrNull { it.timestamp } ?: 1L
        val timeRange = (maxTime - minTime).toFloat()

        // 3. Mapear los puntos usando el timestamp real en lugar del índice
        val points = values.map { item ->
            val x = if (timeRange > 0f) {
                // Posición proporcional basada en el tiempo transcurrido
                ((item.timestamp - minTime).toFloat() / timeRange) * size.width
            } else {
                // Fallback por si todos tienen el mismo timestamp
                val index = values.indexOf(item)
                val denominator = (values.size - 1).coerceAtLeast(1)
                index.toFloat() / denominator * size.width
            }

            val topPadding = 20f
            val bottomPadding = 20f
            val usableHeight = size.height - topPadding - bottomPadding

            val y = topPadding + usableHeight - (((item.value - minVal) / valRange).toFloat() * usableHeight)

            Offset(x, y)
        }

        val path = Path()
        points.forEachIndexed { index, point ->
            if (index == 0) {
                path.moveTo(point.x, point.y)
            } else {
                path.lineTo(point.x, point.y)
            }
        }

        val width = size.width
        val height = size.height

        val fillPath = Path().apply {
            addPath(path)
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(themeColor.copy(alpha = 0.3f), Color.Transparent),
                startY = 0f,
                endY = height
            )
        )

        drawPath(
            path = path,
            color = themeColor,
            style = Stroke(width = 6f)
        )
    }
}
@Composable
fun StatCard(title: String, value: String, bg: Color, textCol: Color, modifier: Modifier = Modifier){
    Surface(
        modifier = modifier.height(80.dp),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.Black.copy(alpha = 0.05f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = textCol)
        }
    }
}

@Composable
fun ReadingItemCard(config: MetricConfig, value: String, time: String){
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE0E0E0))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(config.lightBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(painter = painterResource(config.icon), contentDescription = null, tint = config.themeColor, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(text = value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                Text(text = time, fontSize = 13.sp, color = Color.Gray)
            }
        }
    }
}
