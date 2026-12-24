package pe.inicteluni.appalta2.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.window.core.layout.WindowSizeClass
import androidx.window.core.layout.WindowWidthSizeClass
import pe.inicteluni.appalta2.R
import pe.inicteluni.appalta2.ui.theme.GreenPrimary
import pe.inicteluni.appalta2.ui.viewmodels.AuthState
import pe.inicteluni.appalta2.ui.viewmodels.AuthViewModel

@Composable
fun RegisterScreen(
    authViewModel: AuthViewModel,
    onRegisterSuccess: () -> Unit,
    goToLogin: () -> Unit,
    windowSizeClass: WindowSizeClass = currentWindowAdaptiveInfo().windowSizeClass,
)
{
    var user_firstname by remember { mutableStateOf(value = "")}
    var father_lastname by remember { mutableStateOf(value = "")}
    var mother_lastname by remember { mutableStateOf(value = "")}
    var dni by remember { mutableStateOf(value = "") }
    var email by remember { mutableStateOf(value = "") }
    var cellphone by remember { mutableStateOf(value = "")}
    var password by remember { mutableStateOf(value = "") }
    var repet_password by remember { mutableStateOf(value = "") }
    val state by authViewModel.state.collectAsState()
    val isLoading = state is AuthState.Loading
    // Estado para mostrar el diálogo
    var showDialog by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }
    // Colores para cada estado
    val unmetColor = Color.LightGray
    val metColor = Color(0xFF05912F) // verde
    val errorColor = Color.Red

    val passwordStrength = calculatePasswordStrength(password) // 👈 recalculado cada vez que cambia

    // Verificación de requisitos cd contrasena
    val hasMinLength = password.length >= 8
    val hasLower = hasMinLength && password.any { it.isLowerCase() }
    val hasUpper = hasMinLength && password.any { it.isUpperCase() }
    val hasDigit = hasMinLength && password.any { it.isDigit() }
    val hasSpecial = hasMinLength && password.any { "!@#\$%^&*()-_=+[{]}|;:'\",<.>/?".contains(it) }
    val validPassword = hasMinLength && hasLower && hasUpper && hasDigit && hasSpecial
    val doPasswordsMatch = password == repet_password && password.isNotEmpty()
    // DNI: 8 dígitos; celular: 9 dígitos (el backend valida lo mismo)
    val isValidDni = dni.length == DNI_LENGTH
    val isValidCellphone = cellphone.length == CELLPHONE_LENGTH
    // Verficar campo vacio
    fun isFieldEmpty(value: String): Boolean = value.isBlank()

    val iconSize = when (windowSizeClass.windowWidthSizeClass){
        WindowWidthSizeClass.COMPACT -> 24.dp
        WindowWidthSizeClass.MEDIUM -> 36.dp
        WindowWidthSizeClass.EXPANDED -> 48.dp
        else -> 24.dp
    }

    fun isValidEmail(email: String): Boolean {
        return android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .background(color = Color(0xFFF8F8F8))
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        //verticalArrangement = Arrangement.Center
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "APPALTA",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF05912F)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text("Crea una cuenta para comenzar", color = Color.Gray, fontSize = 16.sp)

        Spacer(modifier = Modifier.height(10.dp))
        // User Name
        OutlinedTextField(
            value = user_firstname,
            onValueChange = {user_firstname = it},
            label = { Text("Nombre") },
            isError = showError && isFieldEmpty(user_firstname),
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_user_login),
                    contentDescription = "Nombre",
                    modifier = Modifier.size(iconSize)
                )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        // User father lastname
        OutlinedTextField(
            value = father_lastname,
            onValueChange = {father_lastname = it},
            label = { Text("Apellido Paterno") },
            isError = showError && isFieldEmpty(father_lastname),
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_user_login),
                    contentDescription = "Apellido Paterno",
                    modifier = Modifier.size(iconSize)
                )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        // User mother lastname
        OutlinedTextField(
            value = mother_lastname,
            onValueChange = {mother_lastname = it},
            label = { Text("Apellido Materno") },
            isError = showError && isFieldEmpty(mother_lastname),
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_user_login),
                    contentDescription = "Apellido Materno",
                    modifier = Modifier.size(iconSize)
                )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        // Número de DNI: solo dígitos, máximo 8
        OutlinedTextField(
            value = dni,
            onValueChange = { input -> dni = input.filter { it.isDigit() }.take(DNI_LENGTH) },
            label = { Text("Número de DNI") },
            isError = showError && !isValidDni,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_dni),
                    contentDescription = "Número de DNI",
                    modifier = Modifier.size(iconSize)
                )
            },
            supportingText = {
                if (showError && !isValidDni) {
                    Text("El DNI debe tener $DNI_LENGTH dígitos", color = Color.Red, fontSize = 12.sp)
                } else {
                    Text("${dni.length}/$DNI_LENGTH", fontSize = 12.sp, color = Color.Gray)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Document of identity
        OutlinedTextField(
            value = email,
            onValueChange = {email = it},
            label = { Text("Correo electrónico") },
            isError = showError && !isValidEmail(email),
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_email),
                    contentDescription = "Correo electrónico",
                    modifier = Modifier.size(iconSize)
                )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        // Mensaje de error debajo
        if (showError && !isValidEmail(email)) {
            Text(
                text = "Formato de correo inválido",
                color = Color.Red,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                textAlign = TextAlign.Start
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Número de Celular: solo dígitos, máximo 9
        OutlinedTextField(
            value = cellphone,
            onValueChange = { input ->
                cellphone = input.filter { it.isDigit() }.take(CELLPHONE_LENGTH) },
            label = { Text("Número de Celular") },
            isError = showError && !isValidCellphone,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_cellphone),
                    contentDescription = "Número de Celular",
                    modifier = Modifier.size(iconSize)
                )
            },
            supportingText = {
                if (showError && !isValidCellphone) {
                    Text("El celular debe tener $CELLPHONE_LENGTH dígitos", color = Color.Red, fontSize = 12.sp)
                } else {
                    Text("${cellphone.length}/$CELLPHONE_LENGTH", fontSize = 12.sp, color = Color.Gray)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Contraseña
        OutlinedTextField(
            value = password,
            onValueChange = {password = it},
            label = { Text("Contraseña") },
            isError = showError && isFieldEmpty(password),
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_password_login),
                    contentDescription = "Escriba una Contraseña",
                    modifier = Modifier.size(iconSize)
                )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            visualTransformation = PasswordVisualTransformation()

        )
        if (password.isNotBlank()){
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = buildAnnotatedString {
                    appendRequirement("Al menos 8 caracteres", hasMinLength, showError, unmetColor, metColor, errorColor, addComma = true)
                    appendRequirement("1 minúscula", hasLower, showError, unmetColor, metColor, errorColor, addComma = true)
                    appendRequirement("1 mayúscula", hasUpper, showError, unmetColor, metColor, errorColor, addComma = true)
                    appendRequirement("1 número", hasDigit, showError, unmetColor, metColor, errorColor, addComma = true)
                    appendRequirement("1 carácter especial", hasSpecial, showError, unmetColor, metColor, errorColor)
                },
                style = TextStyle(fontSize = 14.sp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        // Escriba nuevamente la Contraseña
        OutlinedTextField(
            value = repet_password,
            onValueChange = {repet_password = it},
            label = { Text("Escriba nuevamente la Contraseña") },
            isError = showError && isFieldEmpty(repet_password),
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_password_login),
                    contentDescription = "Escriba nuevamente la Contraseñar",
                    modifier = Modifier.size(iconSize)
                )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            visualTransformation = PasswordVisualTransformation()
        )

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {
                showError = true
                val allFieldsFilled = listOf(
                    user_firstname, father_lastname, mother_lastname, dni, email, cellphone
                ).all { it.isNotBlank() }

                if (allFieldsFilled && isValidDni && isValidCellphone && validPassword && doPasswordsMatch){
                    authViewModel.register(
                        email = email,
                        password = password,
                        firstname = user_firstname,
                        mother_lastname = mother_lastname,
                        father_lastname = father_lastname,
                        doi = dni,
                        cellphone = cellphone
                    )
                }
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
            Text("Crear Cuenta",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (val s = state) {
            is AuthState.Success -> {
                // Mostrar el diálogo solo cuando hay éxito
                if (!showDialog) {
                    showDialog = true
                }
            }
            is AuthState.Error -> Text(s.message, color = Color.Red)
            else -> {}
        }

        Row(
            verticalAlignment = Alignment.CenterVertically
        ){
            Text("¿Ya tienes una cuenta?", color = Color.Gray, fontSize = 14.sp)
            TextButton(onClick = { goToLogin()}) {
                Text("Inicia Seción", color = GreenPrimary, fontSize = 14.sp)
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showDialog) {
        SuccessDialog(
            title = "Registro Exitoso",
            message = "Revisa tu correo para verificar tu cuenta antes de iniciar sesión.",
            onDismiss = {
                goToLogin()
            }
        )
    }
}

private const val DNI_LENGTH = 8
private const val CELLPHONE_LENGTH = 9

fun calculatePasswordStrength(password: String): Int{
    var strengthPoints = 0
    if (password.length >= 8) strengthPoints ++
    if (password.any { it.isLowerCase() }) strengthPoints++
    if (password.any { it.isUpperCase() }) strengthPoints++
    if (password.any { it.isDigit() }) strengthPoints++
    if (password.any { "!@#\$%^&*()-_=+[{]}|;:'\",<.>/?".contains(it) }) strengthPoints++
    return strengthPoints
}

private fun AnnotatedString.Builder.appendRequirement(
    text: String,
    isVal: Boolean,
    showError: Boolean,
    unmetColor: Color,
    metColor: Color,
    errorColor: Color,
    addComma: Boolean = false
){
    withStyle(
        style = SpanStyle(
            color = when {
                isVal -> metColor
                showError -> errorColor
                else -> unmetColor
            },
            fontWeight = if (isVal) FontWeight.Bold else FontWeight.Normal
        )
    ) {
        append(text)
        if (addComma) append(", ")
    }
}

@Composable
fun SuccessDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = { onDismiss() }) {
        Card(
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Ícono
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF4CAF50),
                    modifier = Modifier.size(64.dp)
                )

                Spacer(Modifier.height(16.dp))

                // Título
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(8.dp))

                // Mensaje
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(24.dp))

                // Botón
                Button(
                    onClick = { onDismiss() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Aceptar")
                }
            }
        }
    }
}
