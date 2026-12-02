package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.data.remote.RfefSeasonBundle
import com.example.ui.components.*
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.FgThemeTokens

@Composable
fun StandingsScreen(
    activeCompetition: CompetitionInfo,
    standingsState: UiState<StandingsResult>,
    seasonGames: List<MatchEvent>,
    hypermotionStandingsState: UiState<StandingsResult> = UiState.Loading,
    hypermotionSeasonGames: List<MatchEvent> = emptyList(),
    rfef1Group: Int = 1,
    rfef1BundleState: UiState<RfefSeasonBundle> = UiState.Loading,
    rfef2Group: Int = 1,
    rfef2BundleState: UiState<RfefSeasonBundle> = UiState.Loading,
    onRefresh: () -> Unit,
    onRefreshHypermotion: () -> Unit = {},
    onSelectRfef1Group: (Int) -> Unit = {},
    onRefreshRfef1: () -> Unit = {},
    onSelectRfef2Group: (Int) -> Unit = {},
    onRefreshRfef2: () -> Unit = {},
    onTeamClick: (id: String, name: String, leagueId: String) -> Unit,
    onMatchClick: (MatchEvent) -> Unit
) {
    val colors = FgThemeTokens.colors
    var teamSearch by remember { mutableStateOf("") }
    var showRounds by remember { mutableStateOf(false) }

    var showHypermotion by remember { mutableStateOf(true) }
    var showRfef1 by remember { mutableStateOf(true) }
    var showRfef2 by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("standings_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                CompetitionLogo(
                    competition = activeCompetition,
                    size = 32.dp,
                    selected = true
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (activeCompetition.isCup) "Cuadro · ${activeCompetition.shortName}"
                        else "Clasificación · ${activeCompetition.shortName}",
                        color = colors.text,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    if (standingsState is UiState.Success && standingsState.data.seasonDisplay.isNotBlank()) {
                        Text(
                            text = if (activeCompetition.id == "esp.1") {
                                "${standingsState.data.seasonDisplay} · Incluye Hypermotion, 1ª RFEF y 2ª RFEF"
                            } else {
                                standingsState.data.seasonDisplay
                            },
                            color = colors.textMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            IconButton(
                onClick = {
                    onRefresh()
                    if (activeCompetition.id == "esp.1") {
                        onRefreshHypermotion()
                        onRefreshRfef1()
                        onRefreshRfef2()
                    }
                },
                modifier = Modifier.testTag("standings_refresh_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar clasificación", tint = colors.textMuted)
            }
        }

        if (!activeCompetition.isCup) {
            OutlinedTextField(
                value = teamSearch,
                onValueChange = { teamSearch = it },
                placeholder = { Text("Filtrar equipo...", color = colors.textFaint) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textMuted) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("standings_search_input"),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.line,
                    focusedTextColor = colors.text,
                    unfocusedTextColor = colors.text,
                    focusedContainerColor = colors.surface,
                    unfocusedContainerColor = colors.surface
                )
            )
        }

        when (standingsState) {
            is UiState.Loading -> LoadingCard()
            is UiState.Error -> EmptyOrErrorCard(standingsState.message, onRetry = onRefresh)
            is UiState.Success -> {
                val rows = standingsState.data.rows.filter {
                    teamSearch.isBlank() || it.name.contains(teamSearch, ignoreCase = true)
                }
                if (rows.isNotEmpty()) {
                    StandingsTableCard(
                        rows = rows,
                        onRowClick = { row -> onTeamClick(row.id, row.name, activeCompetition.id) }
                    )
                    ZoneLegendRow(isRfef = false)
                } else if (!activeCompetition.isCup) {
                    EmptyOrErrorCard(
                        if (teamSearch.isNotBlank()) "Sin equipos en LaLiga EA Sports para \"$teamSearch\"."
                        else "Sin tabla disponible para esta competición.",
                        onRetry = if (teamSearch.isBlank()) onRefresh else null
                    )
                }
            }
        }

        if (seasonGames.isNotEmpty()) {
            Surface(
                onClick = { showRounds = !showRounds },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("toggle_rounds_button"),
                shape = RoundedCornerShape(14.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (activeCompetition.isCup) "Eliminatorias y cruces (${seasonGames.size})"
                        else "Todas las jornadas (${seasonGames.size} partidos)",
                        color = colors.text,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = if (showRounds) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = colors.accent
                    )
                }
            }
            if (showRounds || activeCompetition.isCup) {
                val grouped = seasonGames.groupBy {
                    it.note.ifBlank { it.round }.ifBlank { "Jornada" }
                }
                grouped.entries.take(16).forEach { (roundLabel, matches) ->
                    Text(
                        text = roundLabel,
                        color = colors.accent,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    matches.forEach { ev ->
                        MatchScoreCard(event = ev, onClick = { onMatchClick(ev) })
                    }
                }
            }
        }

        // Integrated Spanish divisions inside LaLiga EA Sports
        if (activeCompetition.id == "esp.1") {
            Spacer(modifier = Modifier.height(6.dp))

            // 1) LaLiga Hypermotion
            val hyperComp = Competitions.get("esp.2")
            var showHyperRounds by remember { mutableStateOf(false) }
            EmbeddedDivisionHeader(
                competition = hyperComp,
                subtitle = "Segunda División · Clasificación y jornadas",
                expanded = showHypermotion || teamSearch.isNotBlank(),
                onToggle = { showHypermotion = !showHypermotion },
                testTag = "embedded_division_esp2"
            )
            if (showHypermotion || teamSearch.isNotBlank()) {
                when (hypermotionStandingsState) {
                    is UiState.Loading -> LoadingCard("Cargando LaLiga Hypermotion…")
                    is UiState.Error -> EmptyOrErrorCard(hypermotionStandingsState.message, onRetry = onRefreshHypermotion)
                    is UiState.Success -> {
                        val rows = hypermotionStandingsState.data.rows.filter {
                            teamSearch.isBlank() || it.name.contains(teamSearch, ignoreCase = true)
                        }
                        if (rows.isNotEmpty()) {
                            StandingsTableCard(
                                rows = rows,
                                onRowClick = { row -> onTeamClick(row.id, row.name, "esp.2") }
                            )
                            ZoneLegendRow(isRfef = true)
                        } else {
                            EmptyOrErrorCard(
                                if (teamSearch.isNotBlank()) "Sin equipos en LaLiga Hypermotion para \"$teamSearch\"."
                                else "Sin tabla disponible para LaLiga Hypermotion.",
                                onRetry = if (teamSearch.isBlank()) onRefreshHypermotion else null
                            )
                        }
                    }
                }
                if (hypermotionSeasonGames.isNotEmpty()) {
                    Surface(
                        onClick = { showHyperRounds = !showHyperRounds },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_hypermotion_rounds_button"),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.line)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Jornadas Hypermotion (${hypermotionSeasonGames.size} partidos)",
                                color = colors.text,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(
                                imageVector = if (showHyperRounds) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = colors.accent
                            )
                        }
                    }
                    if (showHyperRounds) {
                        val grouped = hypermotionSeasonGames.groupBy {
                            it.note.ifBlank { it.round }.ifBlank { "Jornada" }
                        }
                        grouped.entries.take(16).forEach { (roundLabel, matches) ->
                            Text(
                                text = roundLabel,
                                color = colors.accent,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            matches.forEach { ev ->
                                MatchScoreCard(event = ev, onClick = { onMatchClick(ev) })
                            }
                        }
                    }
                }
            }

            // 2) 1ª RFEF
            val rfef1Comp = Competitions.get("rfef.1")
            EmbeddedDivisionHeader(
                competition = rfef1Comp,
                subtitle = "Primera Federación · Grupos 1 y 2",
                expanded = showRfef1 || teamSearch.isNotBlank(),
                onToggle = { showRfef1 = !showRfef1 },
                testTag = "embedded_division_rfef1"
            )
            if (showRfef1 || teamSearch.isNotBlank()) {
                RfefScreen(
                    isSecondDivision = false,
                    selectedGroup = rfef1Group,
                    bundleState = rfef1BundleState,
                    teamFilter = teamSearch,
                    onSelectGroup = onSelectRfef1Group,
                    onRefresh = onRefreshRfef1,
                    onTeamClick = onTeamClick,
                    onMatchClick = onMatchClick
                )
            }

            // 3) 2ª RFEF
            val rfef2Comp = Competitions.get("rfef.2")
            EmbeddedDivisionHeader(
                competition = rfef2Comp,
                subtitle = "Segunda Federación · Grupos 1 a 5",
                expanded = showRfef2 || teamSearch.isNotBlank(),
                onToggle = { showRfef2 = !showRfef2 },
                testTag = "embedded_division_rfef2"
            )
            if (showRfef2 || teamSearch.isNotBlank()) {
                RfefScreen(
                    isSecondDivision = true,
                    selectedGroup = rfef2Group,
                    bundleState = rfef2BundleState,
                    teamFilter = teamSearch,
                    onSelectGroup = onSelectRfef2Group,
                    onRefresh = onRefreshRfef2,
                    onTeamClick = onTeamClick,
                    onMatchClick = onMatchClick
                )
            }
        }
    }
}

@Composable
private fun EmbeddedDivisionHeader(
    competition: CompetitionInfo,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String
) {
    val colors = FgThemeTokens.colors
    Surface(
        onClick = onToggle,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface2,
        border = BorderStroke(1.dp, colors.lineStrong)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompetitionLogo(
                competition = competition,
                size = 30.dp,
                selected = expanded
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = competition.name,
                    color = colors.text,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    color = colors.textMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = colors.accent
            )
        }
    }
}

@Composable
fun RfefScreen(
    isSecondDivision: Boolean,
    selectedGroup: Int,
    bundleState: UiState<RfefSeasonBundle>,
    teamFilter: String = "",
    onSelectGroup: (Int) -> Unit,
    onRefresh: () -> Unit,
    onTeamClick: (id: String, name: String, leagueId: String) -> Unit,
    onMatchClick: (MatchEvent) -> Unit
) {
    val colors = FgThemeTokens.colors
    val uriHandler = LocalUriHandler.current
    val groups = if (isSecondDivision) listOf(1, 2, 3, 4, 5) else listOf(1, 2)
    val leagueId = if (isSecondDivision) "rfef.2" else "rfef.1"
    val title = if (isSecondDivision) "2ª RFEF · Segunda Federación" else "1ª RFEF · Primera Federación"
    var showAllMatches by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(if (isSecondDivision) "rfef2_screen" else "rfef1_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(groups, key = { it }) { grp ->
                    val selected = grp == selectedGroup
                    Surface(
                        onClick = { onSelectGroup(grp) },
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .testTag("rfef_group_pill_$grp"),
                        shape = CircleShape,
                        color = if (selected) colors.activePillBg else colors.surface,
                        border = if (selected) null else BorderStroke(1.dp, colors.line)
                    ) {
                        Text(
                            text = "Grupo $grp",
                            color = if (selected) colors.activePillText else colors.text,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                        )
                    }
                }
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("rfef_refresh_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar RFEF", tint = colors.accent)
            }
        }

        when (bundleState) {
            is UiState.Loading -> LoadingCard("Cargando $title…")
            is UiState.Error -> EmptyOrErrorCard(bundleState.message, onRetry = onRefresh)
            is UiState.Success -> {
                val bundle = bundleState.data
                val rawRows = bundle.tablesByGroup[selectedGroup].orEmpty()
                val rows = rawRows.filter {
                    teamFilter.isBlank() || it.name.contains(teamFilter, ignoreCase = true)
                }
                val groupEvents = bundle.events.filter { (it.rfefGroup ?: 1) == selectedGroup }

                if (bundle.isFallback) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surface2,
                        border = BorderStroke(1.dp, colors.warn.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = if (isSecondDivision) {
                                "Mostrando relación oficial de grupos y clubes de 2ª Federación."
                            } else {
                                "Mostrando datos locales guardados · Tabla calculada con los resultados oficiales de la temporada."
                            },
                            color = colors.warn,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (rows.isEmpty()) {
                    EmptyOrErrorCard(
                        if (teamFilter.isNotBlank()) "Sin equipos en Grupo $selectedGroup de $title para \"$teamFilter\"."
                        else "Sin clasificación disponible para el Grupo $selectedGroup.",
                        onRetry = if (teamFilter.isBlank()) onRefresh else null
                    )
                } else {
                    StandingsTableCard(
                        rows = rows,
                        onRowClick = { r -> onTeamClick(r.id, r.name, leagueId) }
                    )
                    ZoneLegendRow(isRfef = true)
                }

                Text(
                    text = if (groupEvents.isEmpty() && isSecondDivision) {
                        "Marcadores y calendario · Grupo $selectedGroup"
                    } else {
                        "Partidos del Grupo $selectedGroup (${groupEvents.size})"
                    },
                    color = colors.text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                if (groupEvents.isEmpty() && isSecondDivision) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.line)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = bundle.unavailableReason.ifBlank {
                                    "No se pudieron obtener los marcadores en directo de 2ª RFEF en este momento. Consulta los marcadores oficiales actualizados en RFEF o FotMob."
                                },
                                color = colors.textMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            uriHandler.openUri("https://rfef.es/es/competiciones/segunda-federacion")
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    border = BorderStroke(1.dp, colors.accent)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Web oficial RFEF", color = colors.accent, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            uriHandler.openUri("https://www.fotmob.com/leagues/9138/fixtures/segunda-federacion")
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    border = BorderStroke(1.dp, colors.lineStrong)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SportsSoccer,
                                        contentDescription = null,
                                        tint = colors.text,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("FotMob", color = colors.text, maxLines = 1)
                                }
                            }
                        }
                    }
                } else {
                    val visibleEvents = if (showAllMatches) groupEvents else groupEvents.take(12)
                    visibleEvents.forEach { ev ->
                        MatchScoreCard(event = ev, onClick = { onMatchClick(ev) })
                    }

                    if (groupEvents.size > 12) {
                        OutlinedButton(
                            onClick = { showAllMatches = !showAllMatches },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rfef_show_all_matches"),
                            border = BorderStroke(1.dp, colors.lineStrong)
                        ) {
                            Text(
                                text = if (showAllMatches) "Ver menos partidos" else "Ver los ${groupEvents.size} partidos del grupo",
                                color = colors.accent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StandingsTableCard(
    rows: List<StandingRow>,
    onRowClick: (StandingRow) -> Unit
) {
    val colors = FgThemeTokens.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("standings_table"),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line)
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("#", color = colors.textFaint, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(26.dp))
                Text("Equipo", color = colors.textFaint, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                Text("PJ", color = colors.textFaint, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.width(26.dp))
                Text("G", color = colors.textFaint, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.width(24.dp))
                Text("E", color = colors.textFaint, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.width(24.dp))
                Text("P", color = colors.textFaint, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.width(24.dp))
                Text("DG", color = colors.textFaint, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.width(30.dp))
                Text("PTS", color = colors.accent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
            }
            HorizontalDivider(color = colors.line)
            rows.forEach { row ->
                val zoneColor = when (row.zone) {
                    StandingZone.PROMOTION_OR_UCL -> colors.live
                    StandingZone.PLAYOFF_OR_UEL -> colors.blue
                    StandingZone.CONFERENCE -> colors.warn
                    StandingZone.RELEGATION -> colors.danger
                    StandingZone.NONE -> Color.Transparent
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onRowClick(row) }
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                        .testTag("standing_row_${row.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(18.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(zoneColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = row.rank.toString(),
                        color = colors.textMuted,
                        fontFamily = BarlowCondensedFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier.width(20.dp)
                    )
                    TeamCrest(url = row.logo, name = row.name, size = 20.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = row.shortName.ifBlank { row.name },
                        color = colors.text,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    StatCell(row.played.toString(), 26.dp, colors.textMuted)
                    StatCell(row.wins.toString(), 24.dp, colors.textMuted)
                    StatCell(row.draws.toString(), 24.dp, colors.textMuted)
                    StatCell(row.losses.toString(), 24.dp, colors.textMuted)
                    val gdText = if (row.gd > 0) "+${row.gd}" else row.gd.toString()
                    StatCell(gdText, 30.dp, colors.textMuted)
                    Text(
                        text = row.points.toString(),
                        color = colors.text,
                        fontFamily = BarlowCondensedFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(34.dp)
                    )
                }
                HorizontalDivider(color = colors.line.copy(alpha = 0.4f))
            }
        }
    }
}

@Composable
private fun StatCell(text: String, width: androidx.compose.ui.unit.Dp, color: Color) {
    Text(
        text = text,
        color = color,
        style = MaterialTheme.typography.labelSmall,
        textAlign = TextAlign.End,
        modifier = Modifier.width(width)
    )
}

@Composable
fun ZoneLegendRow(isRfef: Boolean) {
    val colors = FgThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        LegendDot(colors.live, if (isRfef) "Ascenso directo" else "Champions / Ascenso")
        LegendDot(colors.blue, if (isRfef) "Promoción" else "Europa / Playoff")
        LegendDot(colors.danger, "Descenso")
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val colors = FgThemeTokens.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(text = label, color = colors.textFaint, style = MaterialTheme.typography.labelSmall)
    }
}
