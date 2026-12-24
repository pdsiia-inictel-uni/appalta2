package pe.inicteluni.appalta2.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.inicteluni.appalta2.R
import pe.inicteluni.appalta2.ui.viewmodels.ChatMessage
import pe.inicteluni.appalta2.network.QuickCommand
import pe.inicteluni.appalta2.network.QuickCommandGroup
import pe.inicteluni.appalta2.ui.viewmodels.ChatViewModel
import pe.inicteluni.appalta2.ui.viewmodels.MAX_QUESTION_LENGTH

private val UserBubble = PrimaryGreen
private val AssistantBubble = Color.White
private val ErrorBubble = Color(0xFFFFEBEE)
private val ErrorText = Color(0xFFC62828)

val SUGGESTIONS = listOf(
    "¿Cómo está el clima ahora?",
    "¿Cuál fue la temperatura máxima de ayer?",
    "¿Cómo varió la humedad del suelo en los últimos 7 días?",
    "¿Cuál es el pH del suelo?"
)

@Composable
fun StationChatScreen(
    stationCode: String,
    stationName: String,
    viewModel: ChatViewModel,
    onBackClick: () -> Unit
) {
    LaunchedEffect(stationCode) { viewModel.open(stationCode, stationName) }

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
            questions = SUGGESTIONS,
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
            ChatTopBar(
                stationName = stationName,
                stationCode = stationCode,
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
            WelcomeContent(
                stationName = stationName,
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
fun ChatTopBar(
    stationName: String,
    stationCode: String,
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
                    text = stationName,
                    color = PrimaryGreen,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = "Asistente IA · $stationCode",
                    color = TextGray,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
            // Siempre visible durante la conversación: abre la lista de preguntas rápidas
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = PrimaryGreen.copy(alpha = 0.08f),
                modifier = Modifier.clickable { onQuickClick() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Preguntas rápidas", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PrimaryGreen)
                }
            }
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
fun WelcomeContent(
    stationName: String,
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
            text = "Pregúntame por la temperatura y humedad del ambiente, la presión atmosférica, " +
                    "y la temperatura, humedad y pH del suelo registrados por $stationName.",
            fontSize = 14.sp,
            color = TextGray,
            lineHeight = 20.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = "Prueba con:", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextGray)
        SUGGESTIONS.forEach { suggestion ->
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
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = PrimaryGreen.copy(alpha = 0.08f),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCommandsClick() }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = PrimaryGreen)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text("Preguntas rápidas", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrimaryGreen)
                    Text(
                        "Toca ⚡ para ver las preguntas y comandos rápidos (ej: /ahora, /temp-suelo ayer)",
                        fontSize = 12.sp,
                        color = TextGray
                    )
                }
            }
        }
    }
}

@Composable
fun MessageBubble(message: ChatMessage) {
    val background = when {
        message.fromUser -> UserBubble
        message.isError -> ErrorBubble
        else -> AssistantBubble
    }
    val textColor = when {
        message.fromUser -> Color.White
        message.isError -> ErrorText
        else -> Color.Black
    }
    val shape = if (message.fromUser) {
        RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
    } else {
        RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = shape,
            color = background,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .then(
                    if (message.fromUser) Modifier
                    else Modifier.border(1.dp, CardBorderGray, shape)
                )
        ) {
            Text(
                text = message.text,
                color = textColor,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
fun TypingBubble(consultingData: Boolean) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
            .background(AssistantBubble)
            .border(1.dp, CardBorderGray, RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = PrimaryGreen
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = if (consultingData) "Consultando datos de la estación…" else "Pensando…",
            fontSize = 14.sp,
            color = TextGray
        )
    }
}

@Composable
fun ChatInputBar(
    value: String,
    enabled: Boolean,
    commandMatches: List<QuickCommand>,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onCommandsClick: () -> Unit,
    onCommandPick: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .background(Color.White)
            // Sube la barra junto con el teclado (la barra de navegación ya la cubre el padre)
            .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
    ) {
        HorizontalDivider(color = CardBorderGray, thickness = 1.dp)
        // Autocompletado de comandos mientras se escribe "/…"
        commandMatches.forEach { command ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCommandPick(command.insert) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(command.usage, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = PrimaryGreen)
                Spacer(modifier = Modifier.width(10.dp))
                Text(command.description, fontSize = 12.sp, color = TextGray, maxLines = 1)
            }
            HorizontalDivider(color = CardBorderGray.copy(alpha = 0.5f), thickness = 1.dp)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(4.dp))
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = { Text("Escribe tu pregunta", color = TextGray) },
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryGreen,
                    unfocusedBorderColor = CardBorderGray,
                    cursorColor = PrimaryGreen
                ),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = onSend,
                enabled = enabled && value.isNotBlank(),
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = PrimaryGreen,
                    contentColor = Color.White,
                    disabledContainerColor = CardBorderGray,
                    disabledContentColor = Color.White
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Enviar")
            }
        }
    }
}

// Panel de preguntas rápidas: preguntas frecuentes y la lista completa de comandos, con descripción y ejemplo.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickCommandsSheet(
    questions: List<String>,
    groups: List<QuickCommandGroup>,
    periods: String,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = PrimaryGreen)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Preguntas rápidas", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                }
                Text(
                    "Toca una pregunta o comando para copiarlo en el campo de texto, complétalo si hace falta y envíalo.",
                    fontSize = 13.sp,
                    color = TextGray,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                )
            }
            // Preguntas frecuentes en lenguaje natural (no dependen de la lista del servidor)
            item {
                Text(
                    "PREGUNTAS FRECUENTES",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryGreen,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            items(questions, key = { it }) { question ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CardBorderGray, RoundedCornerShape(12.dp))
                        .clickable { onPick(question) }
                ) {
                    Text(question, fontSize = 14.sp, color = Color.Black, modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp))
                }
            }
            when {
                loading && groups.isEmpty() -> item {
                    Row(Modifier.padding(vertical = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = PrimaryGreen)
                        Spacer(Modifier.width(10.dp))
                        Text("Cargando comandos…", color = TextGray, fontSize = 14.sp)
                    }
                }
                error != null && groups.isEmpty() -> item {
                    Column(Modifier.padding(vertical = 16.dp)) {
                        Text(error, color = ErrorText, fontSize = 14.sp)
                        TextButton(onClick = onRetry) { Text("Reintentar", color = PrimaryGreen) }
                    }
                }
                else -> {
                    groups.forEach { group ->
                        item(key = group.title) {
                            Text(
                                group.title.uppercase(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryGreen,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                        items(group.commands, key = { it.command }) { command ->
                            CommandItem(command, onClick = { onPick(command.insert) })
                        }
                    }
                    if (periods.isNotBlank()) item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BackgroundGray,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                        ) {
                            Text(
                                periods,
                                fontSize = 13.sp,
                                color = TextGray,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandItem(command: QuickCommand, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, CardBorderGray, RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(command.usage, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = PrimaryGreen)
            Text(command.description, fontSize = 13.sp, color = Color.Black, lineHeight = 18.sp)
            Text("Ej: ${command.example}", fontSize = 12.sp, color = TextGray, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

// Botones de respuesta rápida bajo la respuesta del asistente (p. ej. tras "¿aire o suelo?")
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickReplies(replies: List<String>, onClick: (String) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        replies.forEach { reply ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                modifier = Modifier
                    .border(1.dp, PrimaryGreen, RoundedCornerShape(20.dp))
                    .clickable { onClick(reply) }
            ) {
                Text(
                    reply,
                    fontSize = 14.sp,
                    color = PrimaryGreen,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}
