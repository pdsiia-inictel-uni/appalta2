package pe.inicteluni.appalta2.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import pe.inicteluni.appalta2.R
import pe.inicteluni.appalta2.data.SessionResult
import pe.inicteluni.appalta2.ui.viewmodels.SplashViewModel
import pe.inicteluni.appalta2.ui.viewmodels.UserViewModel

val AvocadoGreen = Color(0xFF538D22) // Usando un código hexadecimal para un verde oliva.

@Composable
fun SplashScreen(navController: NavHostController,
                 splashViewModel: SplashViewModel,
                 userViewModel : UserViewModel) {

    val state = splashViewModel.state.collectAsState()

    LaunchedEffect(Unit) {
        splashViewModel.checkSession()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.ic_avocado_home),
                contentDescription = "Logo",
                modifier = Modifier.size(300.dp)
                )

            Text("APPALTA",
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(24.dp))
            CircularProgressIndicator(
                color = AvocadoGreen,
                strokeWidth = 6.dp
            )
        }
    }

    LaunchedEffect(state.value) {
        val res = state.value
        if (res != null) {
            if (res.isSuccess){
                when (res.getOrNull()) {
                    SessionResult.Authenticated -> {
                        userViewModel.loadActiveUser()
                        navController.navigate("main") { popUpTo("splash")  { inclusive = true } }
                    }

                    SessionResult.Unauthenticated -> {
                        navController.navigate("login"){ popUpTo("splash") { inclusive = true } }
                    }
                    else -> navController.navigate("login"){ popUpTo("splash") { inclusive = true }}
                }
            } else {
                navController.navigate("login"){ popUpTo("splash") { inclusive = true} }
            }
        }
    }
}
