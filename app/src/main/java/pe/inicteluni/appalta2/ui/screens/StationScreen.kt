package pe.inicteluni.appalta2.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.LocationOn

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import pe.inicteluni.appalta2.R
import pe.inicteluni.appalta2.network.StationResponse
import pe.inicteluni.appalta2.ui.viewmodels.StationViewModel

// --- 1. Definición de Colores ---
val PrimaryGreen = Color(0xFF00643C)
val ActiveGreen = Color(0xFF008954)
val OfflineRed = Color(0xFFC62828)
val BackgroundGray = Color(0xFFF7F8F9)
val CardBorderGray = Color(0xFFE0E0E0)
val TextGray = Color(0xFF5F6368)
val LightIconBackground = Color(0xFFF0F4F1)
val BadgeBackground = Color(0xFFE8ECEF)

// --- 2. Pantalla Principal ---
@Composable
fun StationSelectionScreen(modifier: Modifier = Modifier,
                           viewModel: StationViewModel,
                           onStationClick: (StationResponse) -> Unit,
                           ) {
    val stations by viewModel.stations.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val error by viewModel.error.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundGray)
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        // Título principal y botón de recarga
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                text = "Seleccionar Estación",
                color = PrimaryGreen,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
            )

            IconButton(
                enabled = !loading,
                onClick = {
                    viewModel.loadStations()
                }
            ) {

                if (loading) {

                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = PrimaryGreen
                    )

                } else {

                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Recargar estaciones",
                        tint = PrimaryGreen
                    )

                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Subtítulo
        Text(
            text = "Seleccione una estación agrometeorológica para conectarse y monitorear los datos en tiempo real.",
            color = TextGray,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        when {

            loading -> {

                LoadingStationsCard()
            }

            error != null -> {

                ConnectionErrorCard(
                    onRetry = {
                        viewModel.loadStations()   // o refreshStations()
                    }
                )

            }

            else -> {

                val sortedStations = remember(stations) {
                    stations.sortedByDescending { it.online == true }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {

                    items(sortedStations ) { station ->

                        StationCard(
                            station = station,
                            onClick = {
                                viewModel.selectStation(station)
                                onStationClick(station)
                            }
                        )

                    }

                }

            }
        }
    }
}

// --- 4. Componente de la Tarjeta ---
@Composable
fun StationCard(station: StationResponse, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = true,
                onClick = onClick
            ),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        shadowElevation = 0.dp,
        // Borde sutil gris claro como en la imagen
        border = androidx.compose.foundation.BorderStroke(1.dp, CardBorderGray)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icono Circular Izquierdo
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(if (station.online == true) LightIconBackground else BackgroundGray),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(if (station.online == true) R.drawable.estacion_wifi else R.drawable.estacion_wifi_off),
                    //imageVector = if (station.isOnline) Icons.Rounded.AccountBox else Icons.Rounded.AccountCircle,
                    contentDescription = null,
                    tint = if (station.online == true) PrimaryGreen else TextGray,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Contenido de la Tarjeta
            Column(modifier = Modifier.weight(1f)) {
                // Nombre de la Estación
                Text(
                    text = station.name,
                    color = Color.Black,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Etiqueta de ID
                Box(
                    modifier = Modifier
                        .background(BadgeBackground, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "ID: ${station.station_code}",
                        color = TextGray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Coordenadas
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = "Location",
                        tint = TextGray,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Lat: ${station.latitude}, Lng: ${station.longitude}",
                        color = TextGray,
                        fontSize = 13.sp
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Estado (Operativo / Fuera de Línea)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (station.online == true) ActiveGreen else OfflineRed)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (station.online == true) "Operativo" else "Fuera de Línea",
                        color = if (station.online == true) PrimaryGreen else OfflineRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Última actualización
                Text(
                    text = formatRelativeTime(station.measurement_timestamp),
                    color = TextGray,
                    fontSize = 12.sp
                )
            }
        }
    }
}

fun formatRelativeTime(timestamp: Long?): String {

    if (timestamp == null) {
        return "Sin datos"
    }

    // Si tu API devuelve segundos Unix
    val diff = System.currentTimeMillis() / 1000 - timestamp

    return when {
        diff < 60 -> "Hace ${diff}s"
        diff < 3600 -> "Hace ${diff / 60} min"
        diff < 86400 -> "Hace ${diff / 3600} h"
        else -> "Hace ${diff / 86400} días"
    }
}

@Composable
fun ConnectionErrorCard(
    onRetry: () -> Unit
) {

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        border = BorderStroke(1.dp, CardBorderGray)
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFFF1F1)),
                contentAlignment = Alignment.Center
            ) {

                Icon(
                    painter = painterResource(R.drawable.estacion_wifi_off),
                    contentDescription = null,
                    tint = OfflineRed,
                    modifier = Modifier.size(58.dp)
                )

            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Error de Conexión",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "No pudimos cargar los datos de las estaciones. Por favor, verifica tu conexión a internet o intenta de nuevo más tarde.",
                textAlign = TextAlign.Center,
                color = TextGray,
                fontSize = 16.sp,
                lineHeight = 24.sp
            )

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryGreen
                )
            ) {

                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    "Reintentar",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )

            }

        }

    }

}

@Composable
fun LoadingStationsCard() {

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        border = BorderStroke(1.dp, CardBorderGray)
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 40.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            CircularProgressIndicator(
                color = ActiveGreen,
                strokeWidth = 5.dp,
                modifier = Modifier.size(72.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "Buscando estaciones...",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Obteniendo lista de estaciones disponibles",
                textAlign = TextAlign.Center,
                color = TextGray,
                fontSize = 18.sp,
                lineHeight = 28.sp
            )
        }
    }
}
