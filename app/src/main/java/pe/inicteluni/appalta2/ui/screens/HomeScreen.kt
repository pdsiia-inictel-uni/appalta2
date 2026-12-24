package pe.inicteluni.appalta2.ui.screens

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import pe.inicteluni.appalta2.R
import pe.inicteluni.appalta2.data.db.DatabaseManager
import pe.inicteluni.appalta2.data.models.Diagnostico
import pe.inicteluni.appalta2.ui.theme.GreenPrimary
import pe.inicteluni.appalta2.utils.DateUtils
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import pe.inicteluni.appalta2.ui.viewmodels.CropFieldsViewModel
import pe.inicteluni.appalta2.ui.viewmodels.UserViewModel
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronRight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pe.inicteluni.appalta2.data.db.RecentMonitoringLocal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
@Composable
fun HomeScreen(navController : NavController,
               userViewModel: UserViewModel,
               cropFieldsViewModel: CropFieldsViewModel,
               onLogout: () -> Unit){
    val context = LocalContext.current
    val dbManager = remember { DatabaseManager(context) }
    var diagnoses = remember { mutableStateListOf<Diagnostico>() }
    var recentMonitoring by remember {
        mutableStateOf<List<RecentMonitoringLocal>>(emptyList())
    }
    var expanded  by remember { mutableStateOf(false) }

    val user by userViewModel.user.collectAsState()

    val userName = (user?.firstname ?: "Usuario") + " " + (user?.father_lastname ?: "")

    val userEmail = user?.email?: ""

    val user_id = user?.id?: -1

    LaunchedEffect(Unit) {
        cropFieldsViewModel.loadCropFields()
    }

    LaunchedEffect(user_id) {

        if (user_id > 0) {

            val result = withContext(Dispatchers.IO) {

                val diagnosesResult =
                    dbManager.getDiagnosesByUser(user_id)
                        .distinctBy { it.id }

                val monitoringResult =
                    dbManager.getRecentMonitoringByUser(
                        userId = user_id,
                        limit = 3
                    )

                diagnosesResult to monitoringResult
            }

            diagnoses.clear()
            diagnoses.addAll(result.first)

            recentMonitoring = result.second
        }
    }

    fun goToPreviewDiagnose(diagnose: Diagnostico){
        val id_diagnostico = diagnose.id
        val savedUri = diagnose.image_path
        val id_model_class = diagnose.id_model_class
        val encodedUri = Uri.encode(savedUri.toString())
        //Toast.makeText(context, "id_model=$id_model_class", Toast.LENGTH_SHORT).show()
        navController.navigate("photoPreview/$encodedUri/$id_diagnostico")
    }

    Column(
            modifier = Modifier
                .fillMaxSize()
                //.padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Top
        ){
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ){
                Row(verticalAlignment = Alignment.CenterVertically){
                    Image(
                        painter = painterResource(id = R.drawable.ic_avocado_home),
                        contentDescription = "Logo",
                        modifier = Modifier.size(52.dp)
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    Text("Appalta",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )

                    // 🔹 Avatar
                    // Avatar + DropdownMenu (desplegable)
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                    ) {
                        IconButton(
                            onClick = { expanded = true },
                            modifier = Modifier.size(40.dp)
                        ) {
                            // Aquí puedes usar una imagen real del usuario si la tienes
                            Icon(
                                painter = painterResource(id = R.drawable.ic_avatar),
                                contentDescription = "Perfil",
                                tint = Color.Unspecified, // mantiene colores del drawable
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                            )
                        }

                        // DropdownMenu actúa como menú desplegable anclado al avatar
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            modifier = Modifier
                                .width(260.dp)
                                .padding(top = 4.dp)
                                .shadow(12.dp, RoundedCornerShape(12.dp))
                        ) {
                            // Contenido personalizado similar a la tarjeta de tu imagen
                            Column(modifier = Modifier
                                .background(Color.White)
                                .padding(vertical = 8.dp)
                            ) {
                                // Header: nombre + email
                                Column(modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = userName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = Color(0xFF1A1A1A)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = userEmail,
                                        fontSize = 14.sp,
                                        color = Color.Gray
                                    )
                                }

                                HorizontalDivider(color = Color(0xFFE0E0E0), thickness = 1.dp)

                                // Opción: Log out / Cerrar sesión
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            // Cerrar el menú y ejecutar logout
                                            expanded = false
                                            userViewModel.clearUser()
                                            onLogout()
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_logout),
                                        contentDescription = "Cerrar sesión",
                                        tint = Color(0xFFD32F2F),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Cerrar sesión",
                                        color = Color(0xFFD32F2F),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            // Bienvenida

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFCFFFD6)),
                shape = RoundedCornerShape(12.dp)
            ){
                Column(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("¡Bienvenido!",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = GreenPrimary
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        "Diagnostica las hojas de tus paltos y detecta problemas con solo una foto.",
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        color = GreenPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            // Boton Consejos
            Button(
                onClick = {
                    navController.navigate("guide")
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEFD9BE)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp, vertical = 12.dp)

            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_advice),
                    contentDescription = "Icono consejos",
                    modifier = Modifier.size(24.dp),
                    tint = Color(0xFF8B5E3C)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    "Consejos Para Fotos",
                    color = Color(0xFF8B5E3C)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Botón diagnosticar
            Button(
                onClick = { navController.navigate("cameraPreview")},
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4ADE80)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp, vertical = 12.dp),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 4.dp,
                    pressedElevation = 6.dp
                )

            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_diagnose),
                    contentDescription = "Icono diagnosticar",
                    modifier = Modifier.size(24.dp),
                    tint = Color.White
                )

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    "Diagnosticar Hoja de Palta",
                    color = Color.White
                )
            }

            // Monitoreo Reciente

            Spacer(modifier = Modifier.height(16.dp))

            RecentMonitoringSection(
                items = recentMonitoring,

                onSeeAll = {
                    navController.navigate("all-monitorings")
                },

                onItemClick = { item ->
                    val parcelNameEncoded = Uri.encode(item.parcelName)

                    navController.navigate(
                        "monitoring-detail/${item.cropFieldId}/${item.dateKey}/$parcelNameEncoded"
                    )
                }
            )

            // Diagnosticos Recientes

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp).fillMaxWidth()
                ){
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ){
                        Text("Diagnósticos Recientes",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp)

                        TextButton(onClick = {
                            navController.navigate("history") }){
                            Text("Ver Todo",
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = Color(0xFF4ADE80)
                        )}
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ){
                        items(diagnoses){
                            diagnostico ->
                            Card(
                                modifier = Modifier
                                    .width(140.dp)
                                    .height(200.dp)
                                    .clickable { goToPreviewDiagnose(diagnostico) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0xFFF5F5F5)),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    AsyncImage(
                                        model = diagnostico.image_path,
                                        contentDescription = "Hoja",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(140.dp),
                                        contentScale = ContentScale.Crop
                                    )

                                    Column(
                                        modifier = Modifier
                                            .padding(8.dp)

                                    ) {
                                        Text(diagnostico.title,
                                            fontWeight = FontWeight.Bold,
                                            overflow =  TextOverflow.Ellipsis)
                                        Text(
                                            DateUtils.timestampToString(diagnostico.creation_date),
                                            fontSize = 12.sp,
                                            color = Color.Gray
                                        )
                                    }
                                }
                            }
                        }

                    }
                }

            }

        }
}

@Composable
fun RecentMonitoringSection(
    items: List<RecentMonitoringLocal>,
    onSeeAll: () -> Unit,
    onItemClick: (RecentMonitoringLocal) -> Unit
) {
    Column {

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            shape = RoundedCornerShape(18.dp),
            elevation = CardDefaults.cardElevation(
                defaultElevation = 2.dp
            )
        ) {

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Monitoreo Reciente",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )

                    TextButton(onClick = onSeeAll) {
                        Text(
                            "Ver Todo",
                            color = Color(0xFF07983D),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (items.isEmpty()) {

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Todavía no tienes monitoreos registrados.",
                            color = Color.Gray,
                            fontSize = 13.sp
                        )
                    }

                } else {

                    items.forEach { item ->

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clickable {
                                    onItemClick(item)
                                },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            ),
                            border = BorderStroke(
                                1.dp,
                                Color(0xFFE8E8E8)
                            )
                        ) {

                            Column(
                                modifier = Modifier.padding(10.dp)
                            ) {

                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {

                                    Column(
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            item.parcelName,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold
                                        )

                                        val dateText = remember(item.capturedAt) {
                                            SimpleDateFormat(
                                                "d 'de' MMMM 'de' yyyy",
                                                Locale("es", "PE")
                                            ).format(Date(item.capturedAt))
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.CalendarToday,
                                                null,
                                                tint = Color(0xFF07983D),
                                                modifier = Modifier.size(17.dp)
                                            )

                                            Spacer(Modifier.width(6.dp))

                                            Text(
                                                dateText,
                                                fontSize = 13.sp
                                            )
                                        }
                                    }

                                    Icon(
                                        Icons.Default.ChevronRight,
                                        null,
                                        tint = Color.Black
                                    )
                                }

                                Spacer(Modifier.height(8.dp))

                                Row(
                                    horizontalArrangement =
                                        Arrangement.spacedBy(6.dp)
                                ) {

                                    MonitoringMetric(
                                        icon = Icons.Default.Park,
                                        value = item.treesCount,
                                        label = "Árboles",
                                        modifier = Modifier.weight(1f),
                                        color = Color(0xFF16B94B)
                                    )

                                    MonitoringMetric(
                                        icon = Icons.Default.Eco,
                                        value = item.leavesCount,
                                        label = "Hojas",
                                        modifier = Modifier.weight(1f),
                                        color = Color(0xFF16B94B)
                                    )

                                    MonitoringMetric(
                                        icon = Icons.Default.WarningAmber,
                                        value = item.conditionsCount,
                                        label = "Con condiciones",
                                        modifier = Modifier.weight(1f),
                                        color = Color(0xFFE66B19)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MonitoringMetric(
    icon: ImageVector,
    value: Int,
    label: String,
    modifier: Modifier = Modifier,
    color: Color
) {

    Column(
        modifier = modifier
            .background(
                Color(0xFFEDF7EC),
                RoundedCornerShape(12.dp)
            )
            .padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Icon(
            icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(25.dp)
        )

        Text(
            value.toString(),
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            label,
            fontSize = 11.sp,
            color = Color.Black,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
