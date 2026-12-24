package pe.inicteluni.appalta2.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.inicteluni.appalta2.R
import pe.inicteluni.appalta2.ui.viewmodels.GeneralChatViewModel
import pe.inicteluni.appalta2.ui.viewmodels.MAX_QUESTION_LENGTH

val GENERAL_Q_SUGGESTIONS = listOf(
    "¿Cuantos reportes de arañita roja hay este mes?",
    "¿Se ha detectado mosca blanca este mes?",
    "¿Cuantos arboles con arañita roja se han reportado?",
    "¿Cuantos arboles con queresa han sido reportado?",
    "¿Cuántos árboles han presentado mosca blanca?",
    "¿Qué árbol tiene más registros de arañita roja?",
    "¿Cómo está el clima ahora?",
    "¿Cuál fue la temperatura máxima de ayer?",
)

@Composable
fun ChatBotScreen(
    viewModel: GeneralChatViewModel,
    onBackClick: () -> Unit
) {
    LaunchedEffect(Unit) {
        viewModel.open()
    }

    val state by viewModel.state.collectAsState()
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    // Mantiene visible el último mensaje mientras llega la respuesta
    val lastText = state.messages.lastOrNull()?.text
    LaunchedEffect(state.messages.size, lastText) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.lastIndex)
    }

    var showCommands by rememberSaveable { mutableStateOf(false) }

    fun submit(text: String) {
        viewModel.send(text)
        input = ""
    }

    // Tocar un comando lo copia al campo de texto para revisarlo/completarlo antes de enviar.
    fun pickCommand(insert: String) {
        input = insert
        showCommands = false
    }

    val allCommands = state.commandGroups.flatMap { it.commands }
    // Autocompletado mientras se escribe el comando ("/te" → /temp-aire, /temp-suelo)
    val commandMatches = if (input.startsWith("/") && !input.contains(" ")) {
        allCommands.filter { it.command.startsWith(input.lowercase()) }.take(6)
    } else emptyList()

    if (showCommands) {
        QuickCommandsSheet(
            questions = GENERAL_Q_SUGGESTIONS,
            groups = state.commandGroups,
            periods = state.commandPeriods,
            loading = state.commandsLoading,
            error = state.commandsError,
            onRetry = { viewModel.loadCommands() },
            onPick = { pickCommand(it) },
            onDismiss = { showCommands = false }
        )
    }

    Scaffold(
        containerColor = BackgroundGray,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            GeneralChatTopBar(
                canRestart = state.messages.isNotEmpty(),
                onBackClick = onBackClick,
                onRestartClick = { viewModel.newConversation() },
                onQuickClick = {
                    viewModel.loadCommands()
                    showCommands = true
                }
            )
        },
        bottomBar = {
            ChatInputBar(
                value = input,
                enabled = !state.sending,
                commandMatches = commandMatches,
                onValueChange = { if (it.length <= MAX_QUESTION_LENGTH) input = it },
                onSend = { submit(input) },
                onCommandsClick = {
                    viewModel.loadCommands()
                    showCommands = true
                },
                onCommandPick = { pickCommand(it) }
            )
        }
    ) { padding ->
        if (state.messages.isEmpty()) {
            GeneralWelcomeContent(
                modifier = Modifier.padding(padding),
                onSuggestionClick = { submit(it) },
                onCommandsClick = {
                    viewModel.loadCommands()
                    showCommands = true
                }
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.messages, key = { it.id }) { message ->
                    val isPending = !message.fromUser && message.text.isEmpty() && state.sending
                    if (isPending) {
                        TypingBubble(consultingData = state.consultingData)
                    } else {
                        MessageBubble(message)
                        // Botones de respuesta rápida solo bajo la última respuesta ("Aire", "Suelo", "Ambas")
                        if (message.quickReplies.isNotEmpty() && message.id == state.messages.last().id && !state.sending) {
                            QuickReplies(message.quickReplies, onClick = { submit(it) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GeneralChatTopBar(
    canRestart: Boolean,
    onBackClick: () -> Unit,
    onRestartClick: () -> Unit,
    onQuickClick: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(horizontal = 16.dp, vertical = 14.dp),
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
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Asistente IA ",
                    color = TextGray,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
            // Siempre visible durante la conversación: abre la lista de preguntas rápidas
            if (canRestart) {
                IconButton(onClick = onRestartClick) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Nueva conversación",
                        tint = PrimaryGreen
                    )
                }
            }
        }
        HorizontalDivider(color = CardBorderGray, thickness = 1.dp)
    }
}

@Composable
fun GeneralWelcomeContent(
    modifier: Modifier = Modifier,
    onSuggestionClick: (String) -> Unit,
    onCommandsClick: () -> Unit
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Mascota AgriSense: la misma del botón que abre el chat
        Image(
            painter = painterResource(R.drawable.ic_chat_assistant),
            contentDescription = null,
            modifier = Modifier.size(80.dp)
        )
        Text(
            text = "Hola, soy AgriSense, tu asistente de paltas",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black
        )
        Text(
            text = "Pregúntame sobre los diagnósticos de hojas de palta registrados y las condiciones agrometeorológicas de las estaciones, como temperatura y humedad ambiental, presión atmosférica, temperatura y humedad del suelo, y pH.",
            fontSize = 14.sp,
            color = TextGray,
            lineHeight = 20.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = "Prueba con:", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextGray)
        GENERAL_Q_SUGGESTIONS.forEach { suggestion ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CardBorderGray, RoundedCornerShape(12.dp))
                    .clickable { onSuggestionClick(suggestion) }
            ) {
                Text(
                    text = suggestion,
                    fontSize = 14.sp,
                    color = PrimaryGreen,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        // Acceso a las consultas rápidas
    }
}
