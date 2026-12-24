package pe.inicteluni.appalta2.ui.components
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import pe.inicteluni.appalta2.ui.theme.GreenPrimary
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue

import androidx.compose.ui.unit.dp

@Composable
fun ScanningOverlay(isVisible: Boolean) {
    if (isVisible) {
        val infiniteTransition = rememberInfiniteTransition(label = "scanner")
        val offsetY by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ), label = "scan_line"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f)) // Fondo semioscuro
                .clickable(enabled = false) {} // Bloquear toques
        ) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Área de escaneo visual
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Segmentando y Analizando...",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium
                )
                CircularProgressIndicator(
                    color = GreenPrimary,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
        }
    }
}
