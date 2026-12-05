package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.local.FavoritePlayerEntity
import com.example.data.local.FavoriteTeamEntity
import com.example.data.local.FavoriteYouthClubEntity
import com.example.data.local.SavedNewsEntity
import com.example.data.model.Competitions
import com.example.data.model.NewsArticle
import com.example.data.model.PlayerSearchResult
import com.example.data.model.UiState
import com.example.data.model.YouthClub
import com.example.data.remote.EspnService
import com.example.data.remote.HttpClientProvider
import com.example.ui.components.EmptyOrErrorCard
import com.example.ui.components.FgIcons
import com.example.ui.components.FormatUtils
import com.example.ui.components.LoadingCard
import com.example.ui.components.TeamCrest
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.FgThemeTokens

@Composable
fun FavoritesScreen(
    favoriteTeams: List<FavoriteTeamEntity>,
    favoritePlayers: List<FavoritePlayerEntity>,
    savedNews: List<SavedNewsEntity>,
    onTeamClick: (FavoriteTeamEntity) -> Unit,
    onRemoveTeam: (FavoriteTeamEntity) -> Unit,
    onPlayerClick: (FavoritePlayerEntity) -> Unit,
    onRemovePlayer: (FavoritePlayerEntity) -> Unit,
    onRemoveNews: (SavedNewsEntity) -> Unit,
    onOpenSearch: () -> Unit,
    bottomContentPadding: Dp = 96.dp
) {
    val colors = FgThemeTokens.colors
    val uriHandler = LocalUriHandler.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("favorites_screen"),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "fav_title") {
            Text(
                text = "Tus Favoritos",
                color = colors.text,
                style = MaterialTheme.typography.headlineSmall
            )
        }

        item(key = "fav_teams_hdr") {
            Text(
                text = "Equipos seguidos (${favoriteTeams.size})",
                color = colors.accent,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
        if (favoriteTeams.isEmpty()) {
            item(key = "fav_teams_empty") {
                EmptyOrErrorCard("Todavía no sigues ningún equipo. Abre cualquier club desde Clasificación o Buscar y pulsa Seguir.")
            }
        } else {
            items(favoriteTeams, key = { "team_${it.leagueId}_${it.id}" }) { team ->
                Surface(
                    onClick = { onTeamClick(team) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fav_team_${team.id}"),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
                            Text(
                                text = Competitions.get(team.leagueId).shortName,
                                color = colors.textMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        IconButton(onClick = { onRemoveTeam(team) }) {
                            Icon(Icons.Rounded.Star, contentDescription = "Dejar de seguir", tint = colors.warn)
                        }
                    }
                }
            }
        }

        item(key = "fav_players_hdr") {
            Text(
                text = "Futbolistas seguidos (${favoritePlayers.size})",
                color = colors.accent,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        if (favoritePlayers.isEmpty()) {
            item(key = "fav_players_empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Guarda futbolistas desde su Ficha de Jugador para consultar sus estadísticas al instante.",
                            color = colors.textMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedButton(onClick = onOpenSearch, border = BorderStroke(1.dp, colors.accent)) {
                            Icon(FgIcons.PersonSearch, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Buscar futbolistas", color = colors.accent)
                        }
                    }
                }
            }
        } else {
            items(favoritePlayers, key = { "player_${it.id}" }) { p ->
                Surface(
                    onClick = { onPlayerClick(p) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fav_player_${p.id}"),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerAvatar(
                            url = p.photoUrl,
                            name = p.name,
                            size = 38.dp,
                            fallbackUrls = listOf(EspnService.espnPlayerPhoto(p.id.removePrefix("fm:")))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = p.name,
                                color = colors.text,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (p.detail.isNotBlank()) {
                                Text(
                                    text = p.detail,
                                    color = colors.textMuted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        IconButton(onClick = { onRemovePlayer(p) }) {
                            Icon(Icons.Rounded.Star, contentDescription = "Quitar jugador", tint = colors.warn)
                        }
                    }
                }
            }
        }

        item(key = "fav_news_hdr") {
            Text(
                text = "Noticias guardadas (${savedNews.size})",
                color = colors.accent,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        if (savedNews.isEmpty()) {
            item(key = "fav_news_empty") {
                EmptyOrErrorCard("Marca noticias con el icono de marcador para leerlas más tarde.")
            }
        } else {
            items(savedNews, key = { "news_${it.id}" }) { n ->
                Surface(
                    onClick = {
                        if (n.articleUrl.startsWith("http")) runCatching { uriHandler.openUri(n.articleUrl) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = n.title,
                                color = colors.text,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${n.byline} · ${FormatUtils.formatRelativeDate(n.dateIso)}",
                                color = colors.textFaint,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        IconButton(onClick = { onRemoveNews(n) }) {
                            Icon(FgIcons.BookmarkRemove, contentDescription = "Quitar noticia", tint = colors.textMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun YouthFootballScreen(
    clubs: List<YouthClub>,
    followedYouthClubs: List<FavoriteYouthClubEntity>,
    youthPlayerQuery: String = "",
    youthPlayerSearchState: UiState<List<PlayerSearchResult>> = UiState.Success(emptyList()),
    onYouthPlayerQueryChange: (String) -> Unit = {},
    onYouthPlayerClick: (PlayerSearchResult) -> Unit = {},
    onToggleYouthClub: (clubName: String, divisions: String) -> Unit,
    onOpenClubDetail: (YouthClub) -> Unit,
    bottomContentPadding: Dp = 96.dp
) {
    val colors = FgThemeTokens.colors
    val uriHandler = LocalUriHandler.current
    val followedNames = remember(followedYouthClubs) { followedYouthClubs.map { it.name }.toSet() }

    var subMode by remember { mutableIntStateOf(0) } // 0 = Clubes, 1 = Jugadores base
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var selectedRegion by remember { mutableStateOf("ALL") }

    val categoryFilters = remember {
        listOf(
            "ALL" to "Todas",
            "Juvenil" to "Juvenil",
            "Cadete" to "Cadete",
            "Infantil" to "Infantil",
            "Alevín" to "Alevín",
            "Benjamín" to "Benjamín",
            "Prebenjamín" to "Prebenjamín",
            "Femenino" to "Femenino"
        )
    }
    val regionFilters = remember {
        listOf(
            "ALL" to "Toda CyL",
            "Valladolid" to "Valladolid",
            "Regional CyL" to "Regional CyL"
        )
    }

    val normQuery = remember(searchQuery) { normalizeYouthText(searchQuery) }
    val filteredClubs = remember(clubs, normQuery, selectedCategory, selectedRegion) {
        clubs.filter { club ->
            val catOk = selectedCategory == "ALL" || club.categories.contains(selectedCategory)
            val regOk = selectedRegion == "ALL" || club.region == selectedRegion
            val qOk = normQuery.isBlank() ||
                normalizeYouthText(club.name).contains(normQuery) ||
                normalizeYouthText(club.city).contains(normQuery) ||
                normalizeYouthText(club.divisions).contains(normQuery) ||
                club.categories.any { normalizeYouthText(it).contains(normQuery) }
            catOk && regOk && qOk
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("youth_football_screen"),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "youth_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Fútbol Base · RFCyLF",
                        color = colors.text,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Buscador de clubes y canteras de Valladolid y Castilla y León (${filteredClubs.size})",
                        color = colors.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(
                    onClick = { runCatching { uriHandler.openUri("https://www.fcylf.es/competiciones") } },
                    modifier = Modifier.testTag("youth_official_link_btn")
                ) {
                    Icon(
                        imageVector = FgIcons.OpenInNew,
                        contentDescription = "Competiciones FCyLF",
                        tint = colors.accent
                    )
                }
            }
        }

        item(key = "youth_rgpd") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = colors.surface2,
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = FgIcons.Shield,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Privacidad de menores (RGPD · RFCyLF): las actas, fichas federativas y fotografías de jugadores menores de edad están protegidas por la Intranet de la Federación de Castilla y León y no son públicas. Pulsa cualquier club para ver sus categorías y acceder al portal oficial.",
                        color = colors.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        item(key = "youth_mode_toggle") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = subMode == 0,
                    onClick = { subMode = 0 },
                    modifier = Modifier.weight(1f).testTag("youth_mode_clubs"),
                    leadingIcon = { Icon(FgIcons.Shield, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Clubes (${clubs.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
                FilterChip(
                    selected = subMode == 1,
                    onClick = { subMode = 1 },
                    modifier = Modifier.weight(1f).testTag("youth_mode_players"),
                    leadingIcon = { Icon(FgIcons.PersonSearch, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Buscar jugador base", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        if (subMode == 1) {
            item(key = "youth_player_search_field") {
                OutlinedTextField(
                    value = youthPlayerQuery,
                    onValueChange = onYouthPlayerQueryChange,
                    placeholder = {
                        Text(
                            "Nombre del jugador o club cantera (ej. Valladolid, Burgos)...",
                            color = colors.textFaint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = { Icon(FgIcons.PersonSearch, contentDescription = null, tint = colors.accent) },
                    trailingIcon = {
                        if (youthPlayerQuery.isNotEmpty()) {
                            IconButton(onClick = { onYouthPlayerQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Limpiar", tint = colors.textMuted)
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("youth_player_search_input"),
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

            if (youthPlayerQuery.trim().length < 2) {
                item(key = "youth_canteras_hint") {
                    val quickCanteras = remember {
                        listOf("Valladolid", "Burgos", "Cultural", "Ponferradina", "Mirandés", "Numancia", "Unionistas", "Zamora")
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Canteras de Castilla y León",
                            color = colors.textMuted,
                            style = MaterialTheme.typography.titleSmall
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(quickCanteras, key = { it }) { term ->
                                Surface(
                                    onClick = { onYouthPlayerQueryChange(term) },
                                    shape = CircleShape,
                                    color = colors.surface,
                                    border = BorderStroke(1.dp, colors.line)
                                ) {
                                    Text(
                                        text = term,
                                        color = colors.text,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.line)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Jugadores de cantera, filiales y RFCyLF",
                                    color = colors.text,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Busca jugadores juveniles, filiales y promesas con ficha pública o accede a la Intranet oficial de RFCyLF para fichas federativas privadas.",
                                    color = colors.textMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                OutlinedButton(
                                    onClick = { runCatching { uriHandler.openUri("https://intranet.rfcylf.es/") } },
                                    border = BorderStroke(1.dp, colors.accent)
                                ) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Abrir Intranet RFCyLF", color = colors.accent)
                                }
                            }
                        }
                    }
                }
            } else {
                when (youthPlayerSearchState) {
                    is UiState.Loading -> {
                        item(key = "youth_p_loading") { LoadingCard("Buscando jugadores de cantera y base…") }
                    }
                    is UiState.Error -> {
                        item(key = "youth_p_error") { EmptyOrErrorCard(youthPlayerSearchState.message) }
                    }
                    is UiState.Success -> {
                        val players = youthPlayerSearchState.data
                        if (players.isEmpty()) {
                            item(key = "youth_p_empty") {
                                EmptyOrErrorCard("No se encontraron jugadores públicos para \"$youthPlayerQuery\". Las fichas privadas de menores se consultan en Intranet RFCyLF.")
                            }
                        } else {
                            items(players, key = { "yp_${it.id}" }) { player ->
                                Surface(
                                    onClick = { onYouthPlayerClick(player) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("youth_player_result_${player.id}"),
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
                                        Icon(FgIcons.ChevronRight, contentDescription = "Abrir ficha", tint = colors.accent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "youth_club_search_field") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            "Buscar club, localidad o categoría...",
                            color = colors.textFaint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.accent) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Limpiar", tint = colors.textMuted)
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("youth_search_input"),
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

            item(key = "youth_category_pills") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categoryFilters, key = { it.first }) { (id, label) ->
                        val selected = selectedCategory == id
                        Surface(
                            onClick = { selectedCategory = id },
                            modifier = Modifier.testTag("youth_cat_$id"),
                            shape = CircleShape,
                            color = if (selected) colors.activePillBg else colors.surface,
                            border = if (selected) null else BorderStroke(1.dp, colors.line)
                        ) {
                            Text(
                                text = label,
                                color = if (selected) colors.activePillText else colors.text,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            item(key = "youth_region_pills") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(regionFilters, key = { it.first }) { (id, label) ->
                        val selected = selectedRegion == id
                        FilterChip(
                            selected = selected,
                            onClick = { selectedRegion = id },
                            label = { Text(label) },
                            modifier = Modifier.testTag("youth_reg_$id")
                        )
                    }
                }
            }

            if (filteredClubs.isEmpty()) {
                item(key = "youth_clubs_empty") {
                    EmptyOrErrorCard("No hay clubes de fútbol base que coincidan con ese filtro o búsqueda.")
                }
            } else {
                items(filteredClubs, key = { it.id }) { club ->
                    val followed = club.name in followedNames
                    Surface(
                        onClick = { onOpenClubDetail(club) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("youth_club_${club.id}"),
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, if (followed) colors.warn.copy(alpha = 0.65f) else colors.line)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            YouthClubBadge(club = club, size = 42.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = club.name,
                                    color = colors.text,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${club.city} · ${club.region}",
                                    color = colors.textMuted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    club.categories.take(3).forEach { cat ->
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = colors.surface2,
                                            border = BorderStroke(1.dp, colors.line)
                                        ) {
                                            Text(
                                                text = cat,
                                                color = colors.textMuted,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (club.categories.size > 3) {
                                        Text(
                                            text = "+${club.categories.size - 3}",
                                            color = colors.textFaint,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.align(Alignment.CenterVertically)
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { onToggleYouthClub(club.name, club.divisions) },
                                modifier = Modifier.testTag("youth_star_${club.id}")
                            ) {
                                Icon(
                                    imageVector = if (followed) Icons.Rounded.Star else FgIcons.StarOutline,
                                    contentDescription = "Seguir club base",
                                    tint = if (followed) colors.warn else colors.textFaint
                                )
                            }
                            Icon(
                                imageVector = FgIcons.ChevronRight,
                                contentDescription = "Ver detalle",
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
fun YouthClubBadge(
    club: YouthClub,
    size: Dp
) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(32) }
    val safeLogo = remember(club.logo) { HttpClientProvider.normalizeHttps(club.logo) }
    var loadFailed by remember(safeLogo) { mutableStateOf(false) }
    var loadSuccess by remember(safeLogo) { mutableStateOf(false) }

    val primary = remember(club.colorHex) { Color(club.colorHex) }
    val secondary = remember(club.colorHex) {
        Color(
            red = (primary.red * 0.45f).coerceIn(0f, 1f),
            green = (primary.green * 0.45f).coerceIn(0f, 1f),
            blue = (primary.blue * 0.45f).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (safeLogo.isBlank() || loadFailed || !loadSuccess) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                val shieldPath = Path().apply {
                    moveTo(w * 0.14f, h * 0.10f)
                    lineTo(w * 0.86f, h * 0.10f)
                    lineTo(w * 0.86f, h * 0.50f)
                    cubicTo(w * 0.86f, h * 0.74f, w * 0.65f, h * 0.88f, w * 0.50f, h * 0.94f)
                    cubicTo(w * 0.35f, h * 0.88f, w * 0.14f, h * 0.74f, w * 0.14f, h * 0.50f)
                    close()
                }
                drawPath(
                    path = shieldPath,
                    brush = Brush.verticalGradient(listOf(primary, secondary))
                )
                // Diagonal kit sash accent inside shield
                val sashPath = Path().apply {
                    moveTo(w * 0.16f, h * 0.18f)
                    lineTo(w * 0.44f, h * 0.10f)
                    lineTo(w * 0.84f, h * 0.62f)
                    lineTo(w * 0.66f, h * 0.82f)
                    close()
                }
                drawPath(path = sashPath, color = Color.White.copy(alpha = 0.16f))
                drawLine(
                    color = Color.White.copy(alpha = 0.35f),
                    start = Offset(w * 0.22f, h * 0.24f),
                    end = Offset(w * 0.78f, h * 0.24f),
                    strokeWidth = w * 0.03f
                )
                drawPath(
                    path = shieldPath,
                    color = Color.White.copy(alpha = 0.85f),
                    style = Stroke(width = w * 0.05f)
                )
            }
            Text(
                text = club.abbr,
                color = Color.White,
                fontFamily = BarlowCondensedFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.30f).coerceIn(10f, 18f).sp
            )
        }
        if (safeLogo.isNotBlank() && !loadFailed) {
            val request = remember(safeLogo, px, context) {
                ImageRequest.Builder(context)
                    .data(safeLogo)
                    .size(px)
                    .bitmapConfig(Bitmap.Config.RGB_565)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = club.name,
                modifier = Modifier.fillMaxSize().padding(2.dp),
                contentScale = ContentScale.Fit,
                onSuccess = { loadSuccess = true },
                onError = { loadFailed = true }
            )
        }
    }
}

@Composable
fun YouthClubDetailDialog(
    club: YouthClub,
    isFollowing: Boolean,
    onToggleFollow: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FgThemeTokens.colors
    val uriHandler = LocalUriHandler.current

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("youth_club_detail_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = colors.bg,
            border = BorderStroke(1.dp, colors.lineStrong)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Fútbol Base · RFCyLF",
                        color = colors.text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onToggleFollow) {
                            Icon(
                                imageVector = if (isFollowing) Icons.Rounded.Star else FgIcons.StarOutline,
                                contentDescription = "Seguir club",
                                tint = if (isFollowing) colors.warn else colors.textMuted
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = colors.text)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        YouthClubBadge(club = club, size = 50.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = club.name,
                                color = colors.text,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${club.city} · ${club.region}",
                                color = colors.accent,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Categorías y competiciones",
                            color = colors.text,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = club.divisions,
                            color = colors.textMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = club.categories.joinToString(" · "),
                            color = colors.accent,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface2,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Conforme al RGPD y a la normativa de protección al menor de la Real Federación de Castilla y León de Fútbol, las fotografías y fichas de jugadores base solo se muestran a federados autorizados en la Intranet oficial de RFCyLF.",
                            color = colors.textMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { runCatching { uriHandler.openUri("https://www.fcylf.es/competiciones") } },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent)
                    ) {
                        Text("Competiciones FCyLF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { runCatching { uriHandler.openUri("https://intranet.rfcylf.es/") } },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, colors.accent)
                    ) {
                        Text("Intranet RFCyLF", color = colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private fun normalizeYouthText(raw: String): String =
    java.text.Normalizer.normalize(raw.trim().lowercase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
