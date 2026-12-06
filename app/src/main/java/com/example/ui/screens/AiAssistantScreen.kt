package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.ai.AiChatMessage
import com.example.data.ai.AiStreamUpdate
import com.example.data.model.Competitions
import com.example.data.model.MatchEvent
import com.example.data.model.MatchState
import com.example.data.model.TeamCatalogEntry
import com.example.ui.components.FgAiLogo
import com.example.ui.components.FgIcons
import com.example.ui.components.TeamCrest
import com.example.ui.theme.FgThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val aiMatchFmt = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd/MM HH:mm", Locale("es", "ES")).apply {
        timeZone = TimeZone.getTimeZone("Europe/Madrid")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiAssistantScreen(
    messages: List<AiChatMessage>,
    streamingState: AiStreamUpdate?,
    input: String,
    activeLeagueName: String,
    onInputChange: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    onTeamClick: (TeamCatalogEntry) -> Unit,
    onMatchClick: (MatchEvent) -> Unit,
    bottomContentPadding: Dp = 96.dp
) {
    val colors = FgThemeTokens.colors
    val isBusy = streamingState is AiStreamUpdate.Loading || streamingState is AiStreamUpdate.Streaming

    val footballPrompts = remember {
        listOf(
            "¿Cuándo juega el Pucela?",
            "¿Cuándo juega el Real Madrid?",
            "¿Cómo va la clasificación?",
            "¿Quién es el pichichi?"
        )
    }
    val appGuidePrompts = remember {
        listOf(
            "¿Cómo uso la Pizarra táctica?",
            "¿Cómo sigo a mi equipo favorito?",
            "¿Dónde veo 1ª y 2ª RFEF?",
            "¿Cómo traduzco las noticias?"
        )
    }

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val composerBottomPadding = if (isImeVisible) 8.dp else (bottomContentPadding - 8.dp).coerceAtLeast(8.dp)

    LaunchedEffect(messages.size, streamingState) {
        val total = listState.layoutInfo.totalItemsCount
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("ai_assistant_screen")
    ) {
        Image(
            painter = painterResource(id = R.drawable.bg_fg_ai_chat),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            alpha = if (colors.isDark) 0.44f else 0.22f,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.84f)
                .aspectRatio(1f)
        )

        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "ai_header") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surface.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f))
                    ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FgAiLogo(
                            size = 44.dp,
                            selected = true
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.ai_tab_title),
                                color = colors.text,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Horarios en directo (ej. Pucela, Barça, Atleti) y guía completa de FGFootBall · $activeLeagueName",
                                color = colors.textMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (messages.isNotEmpty() || isBusy) {
                            IconButton(
                                onClick = onClearChat,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("ai_clear_chat_button")
                            ) {
                                Icon(
                                    imageVector = FgIcons.DeleteSweep,
                                    contentDescription = stringResource(R.string.ai_clear_chat),
                                    tint = colors.textMuted
                                )
                            }
                        }
                    }
                }
            }

            if (messages.isEmpty() && streamingState == null) {
                item(key = "ai_prompts") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Fútbol en directo y horarios",
                            color = colors.accent,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            footballPrompts.forEach { prompt ->
                                AiPromptChip(
                                    label = prompt,
                                    enabled = !isBusy,
                                    onClick = { onSendMessage(prompt) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Preguntas sobre cómo usar la app",
                            color = colors.textMuted,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            appGuidePrompts.forEach { prompt ->
                                AiPromptChip(
                                    label = prompt,
                                    enabled = !isBusy,
                                    onClick = { onSendMessage(prompt) }
                                )
                            }
                        }
                    }
                }
            }

            if (messages.isNotEmpty()) {
                items(messages, key = { it.id }) { msg ->
                    AiMessageBubble(
                        message = msg,
                        onTeamClick = onTeamClick,
                        onMatchClick = onMatchClick,
                        onRetry = if (msg.isError) {
                            {
                                val prevUser = messages.lastOrNull { it.isUser }?.text
                                if (!prevUser.isNullOrBlank()) onSendMessage(prevUser)
                            }
                        } else null
                    )
                }
            }

            when (streamingState) {
                is AiStreamUpdate.Loading -> {
                    item(key = "ai_stream_loading") {
                        AiStreamingBubble(
                            statusNote = streamingState.statusNote,
                            partialText = "",
                            contextLabel = streamingState.contextLabel
                        )
                    }
                }
                is AiStreamUpdate.Streaming -> {
                    item(key = "ai_stream_active") {
                        AiStreamingBubble(
                            statusNote = "Escribiendo respuesta…",
                            partialText = streamingState.text,
                            contextLabel = streamingState.contextLabel
                        )
                    }
                }
                else -> Unit
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(top = 6.dp, bottom = composerBottomPadding),
            shape = RoundedCornerShape(18.dp),
            color = colors.surface.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, colors.lineStrong)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.ai_input_hint),
                            color = colors.textFaint,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (!isBusy && input.isNotBlank()) {
                                onSendMessage(input)
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_chat_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.line,
                        focusedTextColor = colors.text,
                        unfocusedTextColor = colors.text,
                        focusedContainerColor = colors.surface2,
                        unfocusedContainerColor = colors.surface2
                    )
                )

                FilledIconButton(
                    onClick = { onSendMessage(input) },
                    enabled = !isBusy && input.isNotBlank(),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("ai_send_button"),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = colors.accent,
                        contentColor = colors.activePillText,
                        disabledContainerColor = colors.surface3,
                        disabledContentColor = colors.textFaint
                    )
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.accent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.ai_send)
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun AiPromptChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = FgThemeTokens.colors
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("ai_quick_prompt_${label.take(16)}"),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, colors.line)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = FgIcons.AutoAwesome,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = colors.text,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
private fun AiMessageBubble(
    message: AiChatMessage,
    onTeamClick: (TeamCatalogEntry) -> Unit,
    onMatchClick: (MatchEvent) -> Unit,
    onRetry: (() -> Unit)?
) {
    val colors = FgThemeTokens.colors
    if (message.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 520.dp),
                shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                color = colors.accent.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f))
            ) {
                Text(
                    text = message.text,
                    color = colors.text,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    } else {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
            color = if (message.isError) colors.live.copy(alpha = 0.14f) else colors.surface.copy(alpha = 0.90f),
            border = BorderStroke(
                1.dp,
                if (message.isError) colors.live.copy(alpha = 0.45f) else colors.lineStrong
            )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (message.isError) {
                        Icon(
                            imageVector = FgIcons.ErrorOutline,
                            contentDescription = null,
                            tint = colors.live,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        FgAiLogo(
                            size = 18.dp,
                            selected = true
                        )
                    }
                    Text(
                        text = if (message.isError) "Error del asistente" else "FGFootBall IA",
                        color = if (message.isError) colors.live else colors.accent,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (message.contextLabel.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = colors.surface3
                        ) {
                            Text(
                                text = message.contextLabel,
                                color = colors.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (message.modelUsed.isNotBlank()) {
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = message.modelUsed,
                            color = colors.textFaint,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                val formattedText = remember(message.text, colors.text) {
                    formatAiMarkdown(message.text, colors.text)
                }
                SelectionContainer {
                    Text(
                        text = formattedText,
                        color = colors.text,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (message.isError && onRetry != null) {
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier.heightIn(min = 48.dp),
                        border = BorderStroke(1.dp, colors.live)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.retry))
                    }
                }

                AiEntityShortcuts(
                    matchedTeams = message.matchedTeams,
                    matchedMatches = message.matchedMatches,
                    onTeamClick = onTeamClick,
                    onMatchClick = onMatchClick
                )
            }
        }
    }
}

@Composable
private fun AiStreamingBubble(
    statusNote: String,
    partialText: String,
    contextLabel: String
) {
    val colors = FgThemeTokens.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_streaming_bubble"),
        shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
        color = colors.surface.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = colors.accent
                )
                Text(
                    text = statusNote,
                    color = colors.accent,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                if (contextLabel.isNotBlank()) {
                    Text(
                        text = "· $contextLabel",
                        color = colors.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (partialText.isNotBlank()) {
                val formattedPartial = remember(partialText, colors.text) {
                    formatAiMarkdown(partialText, colors.text)
                }
                Text(
                    text = formattedPartial,
                    color = colors.text,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiEntityShortcuts(
    matchedTeams: List<TeamCatalogEntry>,
    matchedMatches: List<MatchEvent>,
    onTeamClick: (TeamCatalogEntry) -> Unit,
    onMatchClick: (MatchEvent) -> Unit
) {
    val colors = FgThemeTokens.colors
    if (matchedTeams.isEmpty() && matchedMatches.isEmpty()) return

    val fmt = aiMatchFmt.get()!!

    Column(
        modifier = Modifier.padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (matchedTeams.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                matchedTeams.forEach { team ->
                    Surface(
                        onClick = { onTeamClick(team) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("ai_team_chip_${team.id}"),
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surface2,
                        border = BorderStroke(1.dp, colors.line)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TeamCrest(url = team.logo, name = team.name, size = 24.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = team.name,
                                    color = colors.text,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = Competitions.get(team.leagueId).shortName,
                                    color = colors.textMuted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = FgIcons.ChevronRight,
                                contentDescription = "Ver ficha de ${team.name}",
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        if (matchedMatches.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                matchedMatches.forEach { ev ->
                    val statusText = when (ev.state) {
                        MatchState.LIVE -> "EN DIRECTO ${ev.home.score}-${ev.away.score}"
                        MatchState.POST -> "FINAL ${ev.home.score}-${ev.away.score}"
                        else -> if (ev.epochMs > 0L) fmt.format(Date(ev.epochMs)) else ev.statusDetail
                    }
                    Surface(
                        onClick = { onMatchClick(ev) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("ai_match_card_${ev.id}"),
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surface2,
                        border = BorderStroke(1.dp, colors.line)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TeamCrest(url = ev.home.logo, name = ev.home.name, size = 22.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${ev.home.shortName.ifBlank { ev.home.name }} vs ${ev.away.shortName.ifBlank { ev.away.name }}",
                                color = colors.text,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = statusText,
                                color = if (ev.state == MatchState.LIVE) colors.live else colors.accent,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = FgIcons.ChevronRight,
                                contentDescription = "Ver partido",
                                tint = colors.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchAiMenuModal(
    query: String,
    state: AiStreamUpdate?,
    onRetry: () -> Unit,
    onTeamClick: (TeamCatalogEntry) -> Unit,
    onMatchClick: (MatchEvent) -> Unit,
    onContinueInAiTab: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FgThemeTokens.colors

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 620.dp)
                .heightIn(max = 690.dp)
                .testTag("search_ai_menu_modal"),
            shape = RoundedCornerShape(24.dp),
            color = colors.surface2,
            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FgAiLogo(
                        size = 38.dp,
                        selected = true
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.ai_menu_title),
                            color = colors.text,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "\"$query\"",
                            color = colors.textMuted,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("search_ai_menu_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = colors.textMuted
                        )
                    }
                }

                HorizontalDivider(color = colors.line)

                // Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (state) {
                        null, is AiStreamUpdate.Loading -> {
                            val note = (state as? AiStreamUpdate.Loading)?.statusNote
                                ?: "Consultando datos en directo de FGFootBall…"
                            val ctxLabel = (state as? AiStreamUpdate.Loading)?.contextLabel.orEmpty()
                            AiStreamingBubble(
                                statusNote = note,
                                partialText = "",
                                contextLabel = ctxLabel
                            )
                        }
                        is AiStreamUpdate.Streaming -> {
                            AiStreamingBubble(
                                statusNote = "Respondiendo…",
                                partialText = state.text,
                                contextLabel = state.contextLabel
                            )
                            AiEntityShortcuts(
                                matchedTeams = state.matchedTeams,
                                matchedMatches = state.matchedMatches,
                                onTeamClick = onTeamClick,
                                onMatchClick = onMatchClick
                            )
                        }
                        is AiStreamUpdate.Success -> {
                            if (state.contextLabel.isNotBlank()) {
                                Surface(
                                    shape = CircleShape,
                                    color = colors.accent.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = "Datos en directo: ${state.contextLabel}",
                                        color = colors.accent,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            val formattedSuccess = remember(state.text, colors.text) {
                                formatAiMarkdown(state.text, colors.text)
                            }
                            SelectionContainer {
                                Text(
                                    text = formattedSuccess,
                                    color = colors.text,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }

                            AiEntityShortcuts(
                                matchedTeams = state.matchedTeams,
                                matchedMatches = state.matchedMatches,
                                onTeamClick = onTeamClick,
                                onMatchClick = onMatchClick
                            )
                        }
                        is AiStreamUpdate.Error -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.live.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, colors.live.copy(alpha = 0.4f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = state.message,
                                        color = colors.text,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Button(
                                        onClick = onRetry,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.accent,
                                            contentColor = colors.activePillText
                                        )
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.retry))
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = colors.line)

                // Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                        border = BorderStroke(1.dp, colors.lineStrong)
                    ) {
                        Text(stringResource(R.string.close), color = colors.text)
                    }
                    Button(
                        onClick = onContinueInAiTab,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("search_ai_continue_tab_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.activePillText
                        )
                    ) {
                        FgAiLogo(
                            size = 18.dp,
                            selected = false
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.ai_continue_in_tab),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private fun formatAiMarkdown(raw: String, strongColor: Color): AnnotatedString {
    val lines = raw.replace("\r\n", "\n").split("\n")
    return buildAnnotatedString {
        lines.forEachIndexed { lineIdx, rawLine ->
            if (lineIdx > 0) append('\n')
            val trimmed = rawLine.trimStart()
            val leadingSpaces = rawLine.length - trimmed.length
            val line = when {
                trimmed.startsWith("### ") -> trimmed.removePrefix("### ")
                trimmed.startsWith("## ") -> trimmed.removePrefix("## ")
                trimmed.startsWith("# ") -> trimmed.removePrefix("# ")
                trimmed.startsWith("* ") -> "${" ".repeat(minOf(leadingSpaces, 4))}• ${trimmed.removePrefix("* ")}"
                trimmed.startsWith("- ") -> "${" ".repeat(minOf(leadingSpaces, 4))}• ${trimmed.removePrefix("- ")}"
                else -> rawLine
            }
            val isHeading = trimmed.startsWith("# ") || trimmed.startsWith("## ") || trimmed.startsWith("### ")
            if (isHeading) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = strongColor)) {
                    appendInlineMarkdown(line, strongColor)
                }
            } else {
                appendInlineMarkdown(line, strongColor)
            }
        }
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(line: String, strongColor: Color) {
    var i = 0
    val n = line.length
    while (i < n) {
        if (i + 1 < n && line[i] == '*' && line[i + 1] == '*') {
            val end = line.indexOf("**", startIndex = i + 2)
            if (end > i + 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = strongColor)) {
                    append(line.substring(i + 2, end))
                }
                i = end + 2
                continue
            } else {
                i += 2
                continue
            }
        }
        if (line[i] == '`') {
            val end = line.indexOf('`', startIndex = i + 1)
            if (end > i + 1) {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = strongColor)) {
                    append(line.substring(i + 1, end))
                }
                i = end + 1
                continue
            }
        }
        if (line[i] == '*') {
            val end = line.indexOf('*', startIndex = i + 1)
            if (end > i + 1 && !line.substring(i + 1, end).contains('\n')) {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(line.substring(i + 1, end))
                }
                i = end + 1
                continue
            }
        }
        append(line[i])
        i++
    }
}
