package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.*
import com.example.data.remote.EspnService
import com.example.data.remote.HttpClientProvider
import com.example.ui.components.*
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.FgThemeTokens

@Composable
fun SearchScreen(
    query: String,
    playerSearchState: UiState<List<PlayerSearchResult>>,
    matchingTeams: List<TeamCatalogEntry>,
    onQueryChange: (String) -> Unit,
    onAskAi: (String) -> Unit,
    onPlayerClick: (PlayerSearchResult) -> Unit,
    onTeamClick: (TeamCatalogEntry) -> Unit,
    bottomContentPadding: Dp = 96.dp
) {
    val colors = FgThemeTokens.colors
    val startVoiceSearch = rememberVoiceToTextLauncher { spoken ->
        onQueryChange(spoken)
    }
    val suggestions = remember {
        listOf(
            "Lamine Yamal", "Kylian Mbappé", "Vinícius Júnior", "Jude Bellingham",
            "Pedri", "Real Madrid", "Barcelona", "Real Valladolid"
        )
    }
    val aiSuggestions = remember {
        listOf(
            "¿Cuándo juega el Pucela?",
            "¿Cuándo juega el Real Madrid?",
            "¿Cómo va la clasificación de LaLiga?",
            "¿Cómo sigo a un equipo?"
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("search_screen"),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "search_header") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Buscar futbolistas, clubes o preguntar a la IA",
                    color = colors.text,
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Busca jugadores, clubes y selecciones o escribe una pregunta natural (ej. «¿cuándo jugará el Valladolid o el Pucela?») para abrir el Menú de IA.",
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        item(key = "search_field") {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        stringResource(id = R.string.search_player_or_team_hint),
                        color = colors.textFaint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.accent) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = startVoiceSearch,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("search_voice_input_button")
                        ) {
                            Icon(
                                imageVector = FgIcons.Mic,
                                contentDescription = stringResource(id = R.string.ai_voice_input),
                                tint = colors.accent
                            )
                        }
                        if (query.trim().length >= 2) {
                            IconButton(
                                onClick = { onAskAi(query.trim()) },
                                modifier = Modifier.testTag("search_ask_ai_icon_button")
                            ) {
                                FgAiLogo(
                                    size = 24.dp,
                                    selected = true,
                                    contentDescription = stringResource(id = R.string.ai_ask_cta)
                                )
                            }
                        }
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(id = R.string.cd_close), tint = colors.textMuted)
                            }
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        val clean = query.trim()
                        if (clean.length >= 2) {
                            onAskAi(clean)
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("global_search_input"),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.lineStrong,
                    focusedTextColor = colors.text,
                    unfocusedTextColor = colors.text,
                    focusedContainerColor = colors.surface,
                    unfocusedContainerColor = colors.surface
                )
            )
        }

        if (query.trim().length >= 2) {
            item(key = "search_ai_banner") {
                Surface(
                    onClick = { onAskAi(query.trim()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("search_open_ai_menu_card"),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.accent.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FgAiLogo(
                            size = 32.dp,
                            selected = true
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${stringResource(id = R.string.ai_menu_title)} · ${stringResource(id = R.string.ai_ask_cta)}",
                                color = colors.accent,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Consultar con datos en directo sobre «${query.trim()}»",
                                color = colors.text,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = FgIcons.ChevronRight,
                            contentDescription = null,
                            tint = colors.accent
                        )
                    }
                }
            }
        }

        if (query.trim().length < 2) {
            item(key = "search_ai_prompts_hdr") {
                Text(
                    text = "Preguntar al Menú de IA",
                    color = colors.accent,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            item(key = "search_ai_prompts_row") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(aiSuggestions, key = { it }) { prompt ->
                        Surface(
                            onClick = { onAskAi(prompt) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("quick_ai_prompt_${prompt.take(16)}"),
                            shape = RoundedCornerShape(14.dp),
                            color = colors.accent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f))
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
                                    text = prompt,
                                    color = colors.text,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            item(key = "search_quick_hdr") {
                Text(
                    text = "Búsquedas rápidas",
                    color = colors.textMuted,
                    style = MaterialTheme.typography.titleSmall
                )
            }
            item(key = "search_quick_row") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(suggestions, key = { it }) { term ->
                        Surface(
                            onClick = { onQueryChange(term) },
                            modifier = Modifier.testTag("quick_search_$term"),
                            shape = CircleShape,
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.line)
                        ) {
                            Text(
                                text = term,
                                color = colors.text,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        } else {
            item(key = "players_hdr") {
                Text(
                    text = "Futbolistas (Ficha de Jugador)",
                    color = colors.accent,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            when (playerSearchState) {
                is UiState.Loading -> {
                    item(key = "players_loading") { LoadingCard("Buscando en ESPN y FotMob…") }
                }
                is UiState.Error -> {
                    item(key = "players_error") { EmptyOrErrorCard(playerSearchState.message) }
                }
                is UiState.Success -> {
                    val players = playerSearchState.data
                    if (players.isEmpty()) {
                        item(key = "players_empty") {
                            EmptyOrErrorCard("No se encontraron futbolistas con \"$query\".")
                        }
                    } else {
                        items(players, key = { "p_${it.id}_${it.defaultLeague}" }) { player ->
                            Surface(
                                onClick = { onPlayerClick(player) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("player_result_${player.id}"),
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.line)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PlayerAvatar(
                                        url = player.photoUrl,
                                        name = player.name,
                                        size = 42.dp,
                                        fallbackUrls = listOf(player.fallbackPhotoUrl)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = player.name,
                                            color = colors.text,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (player.detail.isNotBlank()) {
                                            Text(
                                                text = player.detail,
                                                color = colors.textMuted,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = FgIcons.ChevronRight,
                                        contentDescription = "Abrir ficha",
                                        tint = colors.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (matchingTeams.isNotEmpty()) {
                item(key = "teams_hdr") {
                    Text(
                        text = "Clubes y Selecciones (${matchingTeams.size})",
                        color = colors.text,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(matchingTeams, key = { "t_${it.leagueId}_${it.id}" }) { team ->
                    Surface(
                        onClick = { onTeamClick(team) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("team_result_${team.id}"),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.line)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TeamCrest(url = team.logo, name = team.name, size = 32.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = team.name,
                                    color = colors.text,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                val sub = if (team.isYouth || team.leagueId == "rfef.youth") {
                                    "Fútbol Base RFCyLF · ${team.city.ifBlank { "Castilla y León" }}"
                                } else {
                                    Competitions.get(team.leagueId).name
                                }
                                Text(
                                    text = sub,
                                    color = colors.textMuted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Icon(
                                imageVector = FgIcons.ChevronRight,
                                contentDescription = "Ver club",
                                tint = colors.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlayerAvatar(
    url: String,
    name: String,
    size: Dp,
    fallbackUrls: List<String> = emptyList()
) {
    val colors = FgThemeTokens.colors
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(32) }
    val candidates = remember(url, fallbackUrls) {
        (listOf(url) + fallbackUrls)
            .map { HttpClientProvider.normalizeHttps(it) }
            .filter { it.isNotBlank() }
            .distinct()
    }
    var candidateIdx by remember(candidates) { mutableIntStateOf(0) }
    var loadFailed by remember(candidates) { mutableStateOf(false) }
    var loadSuccess by remember(candidates) { mutableStateOf(false) }

    val activeUrl = candidates.getOrNull(candidateIdx).orEmpty()
    val initials = remember(name) {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts.first().first()}${parts.last().first()}".uppercase()
            parts.size == 1 -> parts.first().take(2).uppercase()
            else -> "FG"
        }
    }
    val tintBrush = remember(name, colors.accent, colors.surface3) {
        val palette = listOf(
            Color(0xFFE63946),
            Color(0xFF1D4ED8),
            Color(0xFF047857),
            Color(0xFFD97706),
            Color(0xFF6D28D9),
            Color(0xFF0284C7)
        )
        val picked = palette[kotlin.math.abs(name.hashCode()) % palette.size]
        Brush.linearGradient(
            listOf(picked.copy(alpha = 0.9f), colors.surface3)
        )
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(tintBrush)
            .border(1.5.dp, colors.accent.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (activeUrl.isBlank() || loadFailed || !loadSuccess) {
            Text(
                text = initials,
                color = Color.White,
                fontFamily = BarlowCondensedFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.36f).coerceIn(11f, 26f).sp
            )
        }
        if (activeUrl.isNotBlank() && !loadFailed) {
            val request = remember(activeUrl, px, context) {
                ImageRequest.Builder(context)
                    .data(activeUrl)
                    .size(px)
                    .bitmapConfig(Bitmap.Config.RGB_565)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = stringResource(id = R.string.cd_player_photo) + ": $name",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                onSuccess = { loadSuccess = true },
                onError = {
                    if (candidateIdx + 1 < candidates.size) {
                        candidateIdx += 1
                    } else {
                        loadFailed = true
                    }
                }
            )
        }
    }
}

@Composable
fun PlayerProfileDialog(
    profileState: UiState<PlayerProfile>,
    isFavorite: Boolean,
    hasReturnTeam: Boolean,
    onToggleFavorite: (PlayerProfile) -> Unit,
    onChangeScope: (leagueId: String, year: Int, scopeId: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FgThemeTokens.colors

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 20.dp)
                .widthIn(max = 680.dp)
                .testTag("player_profile_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = colors.bg,
            border = BorderStroke(1.dp, colors.lineStrong)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("player_profile_close_btn")
                        ) {
                            Icon(
                                imageVector = if (hasReturnTeam) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Close,
                                contentDescription = stringResource(id = R.string.cd_back),
                                tint = colors.text
                            )
                        }
                        Text(
                            text = stringResource(id = R.string.player_profile_title),
                            color = colors.text,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (profileState is UiState.Success) {
                        val p = profileState.data
                        IconButton(
                            onClick = { onToggleFavorite(p) },
                            modifier = Modifier.testTag("player_favorite_button")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Star else FgIcons.StarOutline,
                                contentDescription = stringResource(id = R.string.cd_favorite),
                                tint = if (isFavorite) colors.warn else colors.textMuted
                            )
                        }
                    }
                }
                HorizontalDivider(color = colors.line)

                when (profileState) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                            LoadingCard("Consultando ficha del jugador…")
                        }
                    }
                    is UiState.Error -> {
                        Box(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                            EmptyOrErrorCard(profileState.message)
                        }
                    }
                    is UiState.Success -> {
                        val p = profileState.data
                        PlayerProfileContent(
                            profile = p,
                            onChangeScope = onChangeScope
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerProfileContent(
    profile: PlayerProfile,
    onChangeScope: (leagueId: String, year: Int, scopeId: String?) -> Unit
) {
    val colors = FgThemeTokens.colors
    var leagueMenuExpanded by remember { mutableStateOf(false) }
    var yearMenuExpanded by remember { mutableStateOf(false) }
    val espnHelper = remember { EspnService() }

    val playedScopes = remember(profile.scopeOptions, profile.activeLeagueId, profile.clubName, profile.clubId) {
        if (profile.scopeOptions.isNotEmpty()) {
            profile.scopeOptions
        } else if (profile.clubName.isNotBlank() || profile.activeLeagueId.isNotBlank()) {
            listOf(
                PlayerScopeOption(
                    id = "fallback_${profile.activeLeagueId}",
                    teamName = profile.clubName.ifBlank { espnHelper.leagueDisplayName(profile.activeLeagueId) },
                    leagueId = profile.activeLeagueId,
                    leagueName = if (profile.isRfef) "1ª / 2ª RFEF" else espnHelper.leagueDisplayName(profile.activeLeagueId),
                    clubId = profile.clubId,
                    teamLogo = profile.clubId?.takeIf { it.all(Char::isDigit) && it.isNotBlank() }
                        ?.let { "https://a.espncdn.com/i/teamlogos/soccer/500/$it.png" }
                        .orEmpty(),
                    endYear = profile.activeSeasonYear,
                    active = true
                )
            )
        } else emptyList()
    }

    val activeOption = remember(playedScopes, profile.activeScopeId, profile.activeLeagueId) {
        playedScopes.firstOrNull { it.id == profile.activeScopeId }
            ?: playedScopes.firstOrNull { it.leagueId == profile.activeLeagueId }
            ?: playedScopes.firstOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Player Hero
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.line)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerAvatar(
                    url = profile.photoUrl,
                    name = profile.name,
                    size = 68.dp,
                    fallbackUrls = listOf(profile.fallbackPhotoUrl)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.name,
                        color = colors.text,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    val compLabel = activeOption?.leagueName
                        ?: if (profile.isRfef) "1ª / 2ª RFEF · FotMob"
                        else espnHelper.leagueDisplayName(profile.activeLeagueId)
                    val scopeLabel = if (profile.isRfef) {
                        "${activeOption?.teamName ?: profile.clubName} · $compLabel"
                    } else {
                        "${activeOption?.teamName ?: profile.clubName} · $compLabel · ${profile.activeSeasonYear}"
                    }
                    Text(
                        text = scopeLabel.trimStart(' ', '·'),
                        color = colors.accent,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Liquid Glass Played-Teams & Season Selectors
        if (playedScopes.isNotEmpty()) {
            val activeTeamLabel = activeOption?.teamName?.ifBlank { null }
                ?: profile.clubName.ifBlank { espnHelper.leagueDisplayName(profile.activeLeagueId) }
            val activeSubLabel = buildString {
                append(activeOption?.leagueName?.ifBlank { null } ?: espnHelper.leagueDisplayName(profile.activeLeagueId))
                val span = formatScopeSpan(activeOption)
                if (span.isNotBlank()) {
                    append(" · ")
                    append(span)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassSelectorPill(
                    onClick = { leagueMenuExpanded = true },
                    modifier = Modifier
                        .weight(1.48f)
                        .testTag("player_league_dropdown")
                ) {
                    if (!activeOption?.teamLogo.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.72f))
                                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            TeamCrest(
                                url = activeOption?.teamLogo.orEmpty(),
                                name = activeTeamLabel,
                                size = 22.dp
                            )
                        }
                        Spacer(modifier = Modifier.width(9.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeTeamLabel,
                            color = colors.text,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = activeSubLabel,
                            color = colors.textMuted,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    LiquidGlassChevronBadge()
                }

                LiquidGlassSelectorPill(
                    onClick = { yearMenuExpanded = true },
                    modifier = Modifier
                        .weight(0.92f)
                        .testTag("player_year_dropdown")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Temporada",
                            color = colors.textFaint,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "${profile.activeSeasonYear}–${(profile.activeSeasonYear + 1).toString().takeLast(2)}",
                            color = colors.text,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    LiquidGlassChevronBadge()
                }
            }

            if (profile.careerLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape),
                    color = colors.accent,
                    trackColor = colors.surface2
                )
            }
        }

        if (leagueMenuExpanded) {
            LiquidGlassPlayedTeamsDialog(
                playerName = profile.name,
                options = playedScopes,
                activeOptionId = activeOption?.id.orEmpty(),
                onSelect = { opt ->
                    leagueMenuExpanded = false
                    onChangeScope(opt.leagueId, profile.activeSeasonYear, opt.id)
                },
                onDismiss = { leagueMenuExpanded = false }
            )
        }

        if (yearMenuExpanded) {
            val activeTeamName = activeOption?.teamName?.ifBlank { null }
                ?: profile.clubName.ifBlank { espnHelper.leagueDisplayName(profile.activeLeagueId) }
            LiquidGlassSeasonDialog(
                teamName = activeTeamName,
                years = profile.availableYears.ifEmpty { listOf(profile.activeSeasonYear) },
                activeYear = profile.activeSeasonYear,
                onSelect = { yr ->
                    yearMenuExpanded = false
                    onChangeScope(profile.activeLeagueId, yr, activeOption?.id)
                },
                onDismiss = { yearMenuExpanded = false }
            )
        }

        // Bio metrics 2x2
        val bioItems = listOf(
            "Equipo" to profile.clubName.ifBlank { "—" },
            "Nacionalidad" to profile.nationality.ifBlank { "—" },
            "Edad actual" to (profile.age?.toString() ?: "—"),
            "Posición" to profile.position.ifBlank { "—" }
        )
        MetricGrid(items = bioItems, columns = 2)

        // Season Stats 9 tiles
        if (!profile.isRfef) {
            Text(
                text = stringResource(id = R.string.season_stats_title),
                color = colors.text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            val s = profile.stats
            val statItems = listOf(
                "Titularidades" to FormatUtils.formatNumber(s?.starts),
                "Suplente" to FormatUtils.formatNumber(s?.subs),
                "Goles / partido" to FormatUtils.formatDecimal(s?.goalsPerMatch),
                "Goles" to FormatUtils.formatNumber(s?.goals),
                "Asistencias" to FormatUtils.formatNumber(s?.assists),
                "Amarillas" to FormatUtils.formatNumber(s?.yellowCards),
                "Rojas" to FormatUtils.formatNumber(s?.redCards),
                "Partidos" to FormatUtils.formatNumber(s?.matches),
                "Minutos" to FormatUtils.formatNumber(s?.minutes)
            )
            MetricGrid(items = statItems, columns = 3)
            if (s == null) {
                Text(
                    text = "ESPN no publica estadísticas detalladas para esta competición y temporada.",
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // Career trajectory
        Text(
            text = stringResource(id = R.string.career_title),
            color = colors.text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        if (profile.career.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line)
            ) {
                Text(
                    text = "La fuente no publica la trayectoria histórica de este futbolista.",
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            profile.career.forEach { group ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = group.kindLabel,
                            color = colors.accent,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        group.entries.forEach { e ->
                            val years = when {
                                e.startYear.isNotBlank() && e.active -> "${e.startYear} – actualidad"
                                e.startYear.isNotBlank() && e.endYear.isNotBlank() -> "${e.startYear} – ${e.endYear}"
                                else -> e.startYear.ifBlank { e.endYear }.ifBlank { "—" }
                            }
                            val statsStr = listOfNotNull(
                                e.apps?.let { "$it PJ" },
                                e.goals?.let { "$it ${if (it == 1) "gol" else "goles"}" },
                                e.assists?.takeIf { it > 0 }?.let { "$it asist." }
                            ).joinToString(" · ")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = years,
                                    color = if (e.active) colors.live else colors.textFaint,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.width(102.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = e.team,
                                        color = colors.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (statsStr.isNotBlank()) {
                                        Text(
                                            text = statsStr,
                                            color = colors.textMuted,
                                            style = MaterialTheme.typography.labelSmall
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
}

@Composable
private fun MetricGrid(items: List<Pair<String, String>>, columns: Int) {
    val colors = FgThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(columns).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { (label, value) ->
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.line)
                    ) {
                        Column(modifier = Modifier.padding(11.dp)) {
                            Text(
                                text = label,
                                color = colors.textFaint,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = value,
                                color = colors.text,
                                fontFamily = BarlowCondensedFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (row.size < columns) {
                    repeat(columns - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun formatScopeSpan(option: PlayerScopeOption?): String {
    if (option == null) return ""
    val s = option.startYear
    val e = option.endYear
    return when {
        s != null && option.active -> "$s–act."
        s != null && e != null && e != s -> "$s–$e"
        s != null -> s.toString()
        e != null -> e.toString()
        else -> ""
    }
}

@Composable
private fun LiquidGlassSelectorPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val colors = FgThemeTokens.colors
    val shape = RoundedCornerShape(20.dp)
    val fillBrush = remember(colors.isDark, colors.surface, colors.surface2, colors.accent) {
        if (colors.isDark) {
            Brush.linearGradient(
                colors = listOf(
                    Color(0x36FFFFFF),
                    colors.surface2.copy(alpha = 0.64f),
                    colors.surface.copy(alpha = 0.50f)
                ),
                start = Offset(0f, 0f),
                end = Offset(0f, 180f)
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xEBFFFFFF),
                    colors.surface.copy(alpha = 0.80f),
                    colors.surface2.copy(alpha = 0.68f)
                ),
                start = Offset(0f, 0f),
                end = Offset(0f, 180f)
            )
        }
    }
    val rimBrush = remember(colors.isDark, colors.accent) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (colors.isDark) 0.48f else 0.92f),
                colors.accent.copy(alpha = if (colors.isDark) 0.34f else 0.28f),
                Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.48f)
            )
        )
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(fillBrush, shape)
            .border(BorderStroke(1.15.dp, rimBrush), shape)
            .drawBehind {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (colors.isDark) 0.28f else 0.72f),
                            Color.Transparent
                        )
                    ),
                    topLeft = Offset(size.width * 0.08f, 1.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(size.width * 0.84f, 1.5.dp.toPx()),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
private fun LiquidGlassChevronBadge() {
    val colors = FgThemeTokens.colors
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (colors.isDark) 0.11f else 0.55f))
            .border(0.8.dp, Color.White.copy(alpha = if (colors.isDark) 0.24f else 0.75f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = colors.text,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun LiquidGlassPlayedTeamsDialog(
    playerName: String,
    options: List<PlayerScopeOption>,
    activeOptionId: String,
    onSelect: (PlayerScopeOption) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FgThemeTokens.colors
    val panelShape = RoundedCornerShape(28.dp)
    val panelFill = remember(colors.isDark, colors.surface, colors.surface2) {
        if (colors.isDark) {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xD91A253D),
                    Color(0xCC111829),
                    Color(0xD6151E33)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xF0FFFFFF),
                    Color(0xE3F2F6FC)
                )
            )
        }
    }
    val panelBorder = remember(colors.isDark, colors.accent, colors.blue) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (colors.isDark) 0.52f else 0.96f),
                colors.accent.copy(alpha = 0.42f),
                colors.blue.copy(alpha = 0.30f),
                Color.White.copy(alpha = if (colors.isDark) 0.18f else 0.60f)
            )
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x9E050811))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 18.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 430.dp)
                    .heightIn(max = 560.dp)
                    .clip(panelShape)
                    .background(panelFill, panelShape)
                    .border(BorderStroke(1.3.dp, panelBorder), panelShape)
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.45f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.14f, size.height * 0.05f),
                                radius = size.width * 0.62f
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    colors.accent.copy(alpha = if (colors.isDark) 0.14f else 0.08f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.90f, size.height * 0.10f),
                                radius = size.width * 0.52f
                            )
                        )
                    }
                    .clickable(enabled = false, onClick = {})
                    .testTag("liquid_glass_scope_dialog")
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(42.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (colors.isDark) 0.28f else 0.35f))
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Equipos donde ha jugado",
                                color = colors.text,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "$playerName · ${options.size} ${if (options.size == 1) "equipo" else "equipos"}",
                                color = colors.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.65f))
                                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(id = R.string.cd_close),
                                tint = colors.text,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(options, key = { it.id }) { opt ->
                            val selected = opt.id == activeOptionId
                            val itemShape = RoundedCornerShape(18.dp)
                            val itemBg = if (selected) {
                                Brush.linearGradient(
                                    colors = listOf(
                                        colors.accent.copy(alpha = if (colors.isDark) 0.28f else 0.18f),
                                        colors.surface2.copy(alpha = if (colors.isDark) 0.72f else 0.88f)
                                    )
                                )
                            } else {
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (colors.isDark) 0.08f else 0.66f),
                                        Color.White.copy(alpha = if (colors.isDark) 0.03f else 0.44f)
                                    )
                                )
                            }
                            val itemBorder = if (selected) {
                                Brush.linearGradient(
                                    listOf(
                                        colors.accent.copy(alpha = 0.85f),
                                        Color.White.copy(alpha = 0.46f)
                                    )
                                )
                            } else {
                                Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (colors.isDark) 0.24f else 0.80f),
                                        Color.White.copy(alpha = if (colors.isDark) 0.08f else 0.35f)
                                    )
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(itemShape)
                                    .background(itemBg, itemShape)
                                    .border(BorderStroke(if (selected) 1.4.dp else 1.dp, itemBorder), itemShape)
                                    .clickable { onSelect(opt) }
                                    .padding(horizontal = 12.dp, vertical = 11.dp)
                                    .testTag("played_team_option_${opt.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.85f))
                                            .border(1.dp, Color.White.copy(alpha = 0.26f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        TeamCrest(
                                            url = opt.teamLogo,
                                            name = opt.teamName,
                                            size = 28.dp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = opt.teamName,
                                                color = colors.text,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (opt.active && !opt.isNational) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(colors.live.copy(alpha = 0.20f))
                                                        .border(0.8.dp, colors.live.copy(alpha = 0.55f), CircleShape)
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = "Actual",
                                                        color = colors.live,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            } else if (opt.isNational) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(colors.blue.copy(alpha = 0.20f))
                                                        .border(0.8.dp, colors.blue.copy(alpha = 0.55f), CircleShape)
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = "Selección",
                                                        color = colors.blue,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                        val span = formatScopeSpan(opt)
                                        val careerMeta = listOfNotNull(
                                            opt.apps?.let { "$it PJ" },
                                            opt.goals?.let { "$it ${if (it == 1) "gol" else "goles"}" }
                                        ).joinToString(" · ")
                                        val subtitle = listOfNotNull(
                                            opt.leagueName.takeIf { it.isNotBlank() },
                                            span.takeIf { it.isNotBlank() },
                                            careerMeta.takeIf { it.isNotBlank() }
                                        ).joinToString(" · ")
                                        if (subtitle.isNotBlank()) {
                                            Text(
                                                text = subtitle,
                                                color = colors.textMuted,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = if (selected) Icons.Rounded.CheckCircle else FgIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = if (selected) colors.accent else colors.textMuted,
                                        modifier = Modifier.size(20.dp)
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
private fun LiquidGlassSeasonDialog(
    teamName: String,
    years: List<Int>,
    activeYear: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FgThemeTokens.colors
    val panelShape = RoundedCornerShape(28.dp)
    val panelFill = remember(colors.isDark, colors.surface, colors.surface2) {
        if (colors.isDark) {
            Brush.linearGradient(
                colors = listOf(Color(0xD91A253D), Color(0xCC111829), Color(0xD6151E33))
            )
        } else {
            Brush.linearGradient(
                colors = listOf(Color(0xF0FFFFFF), Color(0xE3F2F6FC))
            )
        }
    }
    val panelBorder = remember(colors.isDark, colors.accent) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (colors.isDark) 0.52f else 0.96f),
                colors.accent.copy(alpha = 0.42f),
                Color.White.copy(alpha = if (colors.isDark) 0.18f else 0.60f)
            )
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x9E050811))
                .clickable(onClick = onDismiss)
                .padding(horizontal = 24.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .heightIn(max = 460.dp)
                    .clip(panelShape)
                    .background(panelFill, panelShape)
                    .border(BorderStroke(1.3.dp, panelBorder), panelShape)
                    .clickable(enabled = false, onClick = {})
                    .testTag("liquid_glass_year_dialog")
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(42.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (colors.isDark) 0.28f else 0.35f))
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Temporada",
                                color = colors.text,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = teamName,
                                color = colors.textMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.65f))
                                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(id = R.string.cd_close),
                                tint = colors.text,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(years, key = { it }) { yr ->
                            val selected = yr == activeYear
                            val itemShape = RoundedCornerShape(16.dp)
                            val itemBg = if (selected) {
                                Brush.linearGradient(
                                    listOf(
                                        colors.accent.copy(alpha = if (colors.isDark) 0.28f else 0.18f),
                                        colors.surface2.copy(alpha = if (colors.isDark) 0.72f else 0.88f)
                                    )
                                )
                            } else {
                                Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (colors.isDark) 0.08f else 0.66f),
                                        Color.White.copy(alpha = if (colors.isDark) 0.03f else 0.44f)
                                    )
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(itemShape)
                                    .background(itemBg, itemShape)
                                    .border(
                                        BorderStroke(
                                            if (selected) 1.3.dp else 1.dp,
                                            if (selected) colors.accent.copy(alpha = 0.78f)
                                            else Color.White.copy(alpha = if (colors.isDark) 0.20f else 0.72f)
                                        ),
                                        itemShape
                                    )
                                    .clickable { onSelect(yr) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "$yr–${(yr + 1).toString().takeLast(2)}",
                                    color = colors.text,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(20.dp)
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

