package pe.inicteluni.appalta2.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.window.core.layout.WindowSizeClass
import androidx.window.core.layout.WindowWidthSizeClass
import pe.inicteluni.appalta2.R
import pe.inicteluni.appalta2.ui.components.WarningDialog
import pe.inicteluni.appalta2.ui.components.SuccessDialog
import pe.inicteluni.appalta2.ui.theme.GreenPrimary
import pe.inicteluni.appalta2.ui.viewmodels.AuthState
import pe.inicteluni.appalta2.ui.viewmodels.AuthViewModel
import pe.inicteluni.appalta2.ui.viewmodels.UserViewModel

@Composable
fun LoginScreen(
    authViewModel: AuthViewModel,
    userViewModel: UserViewModel,
    onLoginSuccess: () -> Unit,
    goToRegister: () -> Unit,
    resendEmail: (email: String) -> Unit,
    goToForgotPassword: () -> Unit,
    windowSizeClass: WindowSizeClass = currentWindowAdaptiveInfo().windowSizeClass,
){
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf(value = "") }
    val context = LocalContext.current
    val state by authViewModel.state.collectAsState()
    val isLoading = state is AuthState.Loading
    var showResendDialog by remember { mutableStateOf(false) } // 👈 nuevo
    var showUnverifiedDialog by remember { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) } // 👁️ Control visibilidad de contraseña
    var errorMessage by remember { mutableStateOf<String?>(null) } // 👈 Nuevo estado para mostrar errores

    val snackbarHostState = remember { SnackbarHostState() }

    when (val s = state){
        is AuthState.Success -> {
            LaunchedEffect(s) {
                userViewModel.loadUserByEmail(email.trim())
                onLoginSuccess()
            }
        }

        is AuthState.Error -> {
            //Toast.makeText(context, s.message, Toast.LENGTH_SHORT).show()
            if (s.message == "UNVERIFIED") {
                showUnverifiedDialog = true
            } else if (s.message == "INVALID_CREDENTIALS") {
                errorMessage = "Correo o contraseña incorrectos."
            } else {
                errorMessage = s.message ?: "Error desconocido"
            }

            LaunchedEffect(s) {
                snackbarHostState.showSnackbar(s.message?: "Error desconocido")
                authViewModel.resetState()
            }
        }

        is AuthState.Info -> {
            showResendDialog = true
        }

        else -> {}
    }

    val iconSize = when (windowSizeClass.windowWidthSizeClass){
        WindowWidthSizeClass.COMPACT -> 24.dp
        WindowWidthSizeClass.MEDIUM -> 36.dp
        WindowWidthSizeClass.EXPANDED -> 48.dp
        else -> 24.dp
    }

    if (showUnverifiedDialog) {
        WarningDialog(
            title = "Correo no verificado",
            message = "Tu cuenta aún no ha sido verificada. ¿Deseas reenviar el correo de verificación?",
            onConfirm = {
                resendEmail(email)
                showUnverifiedDialog = false
                showResendDialog = true

            },
            onDismiss = {
                showUnverifiedDialog = false
                authViewModel.resetState()
            }
        )
    }

    // 👇diálogo cuando se reenvió correctamente
    if (showResendDialog) {
        SuccessDialog(
            title = "Correo reenviado",
            message = "Se ha enviado nuevamente el correo de verificación. Revisa tu bandeja de entrada o carpeta de spam.",
            onDismiss = {
                showResendDialog = false
                authViewModel.resetState()
            }
        )
    }
    Column(modifier = Modifier
        .fillMaxSize()
        .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {

        Image(
            painter = painterResource(id = R.drawable.ic_avocado_home),
            contentDescription = "Logo",
            modifier = Modifier.size(200.dp))

        Text(
            text = "APPALTA",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))
        // User
        OutlinedTextField(
            value = email,
            onValueChange = {email = it},
            label = { Text("Correo electrónico") },
            enabled = !isLoading,
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_user_login),
                    contentDescription = "Usuario",
                    modifier = Modifier.size(iconSize)
                )
            },

            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        // Password
        OutlinedTextField(
            value = password,
            onValueChange = {password = it},
            label = { Text("Contraseña") },
            enabled = !isLoading,
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_password_login),
                    contentDescription = "Contraseña",
                    modifier = Modifier.size(iconSize)
                )
            },
            trailingIcon= {
                val image = if(passwordVisible) R.drawable.ic_visibility
                else R.drawable.ic_visibility_off
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        painter = painterResource(id = image),
                        contentDescription = if (passwordVisible) "Ocultar contraseña" else "Mostrar contraseña",
                        modifier = Modifier.size(iconSize)
                    )
                }

            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation()
        )

        // ⚠️ Mensaje de error visible debajo del campo
        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                color = Color(0xFFD32F2F),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
        TextButton(onClick = { goToForgotPassword() }) {
            Text("¿Olvidaste tu contraseña?", color = Color.Gray, fontSize = 14.sp)
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {
                authViewModel.login(email.trim(), password)
            },
            enabled = !isLoading,
            colors = ButtonDefaults.buttonColors(contentColor = Color(0xFF4ADE80)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp), // Tamaño pequeño para encajar
                    color = Color.White, // Color del indicador para que contraste con el fondo del botón
                    strokeWidth = 3.dp
                )
            } else {
            Text("INICIAR",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically
        ){
            Text("¿No tienes cuenta?", color = Color.Gray, fontSize = 14.sp)
            TextButton(onClick = { goToRegister()}) {
                Text("Unete", color = GreenPrimary, fontSize = 14.sp)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        TextButton(onClick = {}) {
            Text("Acerca de", color = Color.Gray, fontSize = 14.sp)
        }
    }

}
