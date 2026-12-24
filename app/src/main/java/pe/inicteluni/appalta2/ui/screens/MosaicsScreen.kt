package pe.inicteluni.appalta2.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.inicteluni.appalta2.data.models.CropFieldOverview
import pe.inicteluni.appalta2.ui.theme.GreenPrimary
import pe.inicteluni.appalta2.ui.viewmodels.CropFieldsViewModel

// Modelo temporal de un vuelo
data class MosaicFlight(
    val id: String,
    val name: String,
    val flightDate: String,
    val description: String
)

@Composable
fun MosaicsScreen(
    viewModel: CropFieldsViewModel,
    onFlightClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val cropFields = uiState.cropFields

    LaunchedEffect(Unit) {
        viewModel.loadCropFields()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAF8))
            .padding(16.dp)
    ) {
        Text(
            text = "Mosaicos",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1A1A1A)
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Consulta los mosaicos e indice de vegetación NDVI más recientes.",
            fontSize = 14.sp,
            color = Color.Gray
        )

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Parcelas",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF263238)
            )

            Text(
                text = "${cropFields.size} parcelas",
                fontSize = 13.sp,
                color = GreenPrimary
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        when {
            uiState.isLoading && cropFields.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = GreenPrimary)
                }
            }

            uiState.error != null && cropFields.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = uiState.error ?: "Error al cargar las parcelas.",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    TextButton(
                        onClick = { viewModel.loadCropFields() }
                    ) {
                        Text("Reintentar")
                    }
                }
            }

            cropFields.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No hay parcelas registradas.",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                }
            }

            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(
                        items = cropFields,
                        key = { it.id }
                    ) { cropField ->
                        CropFieldCard(
                            cropField = cropField,
                            onClick = {
                                cropField.latestFieldMapping?.let { mapping ->
                                    onFlightClick(mapping.storageId)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CropFieldCard(
    cropField: CropFieldOverview,
    onClick: () -> Unit
) {
    val latestMapping = cropField.latestFieldMapping
    val hasMapping = latestMapping != null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (hasMapping) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .background(
                            color = Color(0xFFE2F5E8),
                            shape = RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = "Parcela",
                        tint = GreenPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = cropField.name,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF263238)
                    )

                    Text(
                        text = cropField.fieldCode,
                        fontSize = 12.sp,
                        color = Color.Gray
                    )

                    val location = listOfNotNull(
                        cropField.district,
                        cropField.province,
                        cropField.department
                    ).joinToString(", ")

                    if (location.isNotBlank()) {
                        Text(
                            text = location,
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                }

                if (hasMapping) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = "Abrir mapa",
                        tint = GreenPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFFEAEAEA))
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (latestMapping != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    color = Color(0xFF2E9D50),
                                    shape = RoundedCornerShape(50)
                                )
                        )

                        Spacer(modifier = Modifier.width(7.dp))

                        Text(
                            text = "Vuelo más reciente",
                            fontSize = 12.sp,
                            color = Color(0xFF2E9D50),
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Text(
                        text = latestMapping.flightDate,
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = latestMapping.fieldMappingName,
                    fontSize = 13.sp,
                    color = Color(0xFF263238)
                )
            } else {
                Text(
                    text = "Sin vuelos disponibles",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }
        }
    }
}
