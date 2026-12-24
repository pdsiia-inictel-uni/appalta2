package pe.inicteluni.appalta2.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color.Companion.White
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import pe.inicteluni.appalta2.R

@Composable
fun GuideScreen(
    onTakePhotoClick: () -> Unit
){
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .background(Color(0xFFF9FAF9))
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(
            "Guía para una foto perfecta",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 16.dp)
        )

        Text(
            "Sigue estos sencillos consejos para obtener un diagnóstico más preciso.",
            fontSize = 14.sp,
            color = Color.Gray,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )

        //Encuadre
        SectionCard(
            title = "Encuadre",
            description = "Asegúrate de que la hoja ocupe la mayor parte de la foto."
        ) {
            SubSection(title = "Tomas Correctas") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SampleCard("Hoja en el árbol", R.drawable.photo_example0, status = Status.CORRECTO)
                    SampleCard("Hoja desprendida", R.drawable.photo_example1, status = Status.CORRECTO)
                }
            }

            SubSection(title = "Tomas Incorrectas") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SampleCard("Muy lejos", R.drawable.incorrect_picture_1, status = Status.INCORRECTO)
                    SampleCard("Muy cerca", R.drawable.incorrect_picture_2, status = Status.INCORRECTO)
                    SampleCard("Múltiples hojas", R.drawable.incorrect_picture_3, status = Status.INCORRECTO)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        // Iluminacion
        InfoCard(
            title = "Iluminación ideal",
            description = "Usa luz natural, pero evita el brillo excesivo. La luz solar directa puede funcionar si no es muy intensa.",
            icon = R.drawable.ic_sun
        )

        InfoCard(
            title = "Sombras",
            description = "Evita sombras parciales sobre la hoja. Las sombras tenues y uniformes son aceptables.",
            icon = R.drawable.ic_shadow
        )

        InfoCard(
            title = "Enfoque claro",
            description = "Asegúrate de que la hoja esté bien enfocada y no borrosa.",
            icon = R.drawable.ic_focus
        )

        Spacer(modifier = Modifier.height(25.dp))

        Button(
            onClick = { onTakePhotoClick() },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853))
        ) {
            Text("Entendido, ¡a tomar la foto!", color = Color.White, fontSize = 16.sp)
        }
    }
}

@Composable
fun SectionCard(
  title: String,
  description: String,
  content: @Composable ColumnScope.() -> Unit
){
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(White, RoundedCornerShape(16.dp))
            .padding(16.dp)

    ) {

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {

            Icon(
                painter = painterResource(R.drawable.ic_encuadre),
                contentDescription = "Icono informativo",
                tint = Color.Black,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp
            )
        }

        Text(description,
            fontSize = 13.sp,
            color = Color.Gray,
            modifier = Modifier.padding(top = 4.dp))

        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

@Composable
fun SubSection(title: String, content: @Composable () -> Unit) {
    Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    Spacer(modifier = Modifier.height(8.dp))
    content()
    Spacer(modifier = Modifier.height(12.dp))
}

enum class Status { CORRECTO, INCORRECTO, NONE }

@Composable
fun SampleCard(
    label: String,
    imageRes: Int,
    status: Status = Status.NONE,
    sizeDp: Int = 100) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ){
        Box(
            modifier = Modifier
                .size(60.dp,80.dp)
                .background(Color(0xFFF0F0F0), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ){
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(80.dp)
            )

        // Badge en la esquina inferior derecha
        if (status != Status.NONE) {
            val badgeColor = if (status == Status.CORRECTO) Color(0xFF16A34A) else Color(0xFFEF4444)
            val icon = if (status == Status.CORRECTO) Icons.Filled.Done else Icons.Filled.Close

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-6).dp, y = (-6).dp) // se "sale" un poco del borde
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = if (status == Status.CORRECTO) "Correcto" else "Incorrecto",
                    tint = White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(label, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.width(sizeDp.dp))
    }
}

@Composable
fun InfoCard(
    title: String,
    description: String,
    icon: Int, // puedes cambiar el ícono
    backgroundColor: Color = White,
    iconBackgroundColor: Color = Color(0xFF00C853)  ){

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 🔹 Círculo con ícono
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBackgroundColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = "Icono informativo",
                    tint = White,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // 🔹 Títulos y descripción
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF212121)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    fontSize = 12.sp,
                    color = Color(0xFF616161),
                    lineHeight = 18.sp
                )
            }
        }
    }

}
