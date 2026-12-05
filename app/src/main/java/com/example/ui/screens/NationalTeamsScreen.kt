package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.FgThemeTokens

@Composable
fun NationalTeamsScreen(
    selectedNationalLeagueId: String,
    teamsState: UiState<List<TeamCatalogEntry>>,
    matchesState: UiState<List<MatchEvent>>,
    isWideLayout: Boolean,
    onSelectCompetition: (String) -> Unit,
    onRefresh: () -> Unit,
    onTeamClick: (id: String, name: String, leagueId: String) -> Unit,
    onMatchClick: (MatchEvent) -> Unit,
    bottomContentPadding: Dp = 96.dp
) {
    val colors = FgThemeTokens.colors
    val activeComp = remember(selectedNationalLeagueId) { Competitions.get(selectedNationalLeagueId) }
    var search by remember { mutableStateOf("") }
    val columns = if (isWideLayout) 3 else 2
    val q = search.trim()
    val filteredTeams = remember(teamsState, q) {
        val list = (teamsState as? UiState.Success)?.data ?: return@remember emptyList()
        val normQ = java.text.Normalizer.normalize(q.lowercase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        if (normQ.isBlank()) {
            list
        } else {
            val enNeedles = NationalTeamsDirectory.englishQueriesFor(q).map {
                java.text.Normalizer.normalize(it.lowercase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD)
                    .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            }
            list.filter { team ->
                val fields = listOf(team.name, team.shortName, team.abbr, team.aliases).map {
                    java.text.Normalizer.normalize(it.lowercase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD)
                        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
                }
                fields.any { it.contains(normQ) } || enNeedles.any { en -> fields.any { it.contains(en) } }
            }
        }
    }
    val teamRows = remember(filteredTeams, columns) { filteredTeams.chunked(columns) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("national_teams_screen"),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "national_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Selecciones · ${activeComp.shortName}",
                        color = colors.text,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Mundial, Eurocopa, Copa América, Nations League y amistosos",
                        color = colors.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("national_refresh_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar selecciones", tint = colors.accent)
                }
            }
        }

        item(key = "national_comp_strip") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(Competitions.NATIONAL, key = { it.id }) { comp ->
                    val selected = comp.id == selectedNationalLeagueId
                    Surface(
                        onClick = { onSelectCompetition(comp.id) },
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .testTag("national_comp_${comp.id}"),
                        shape = CircleShape,
                        color = if (selected) colors.activePillBg else colors.surface,
                        border = if (selected) null else BorderStroke(1.dp, colors.line)
                    ) {
                        Text(
                            text = comp.shortName,
                            color = if (selected) colors.activePillText else colors.text,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }

        item(key = "national_search_field") {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Filtrar selección...", color = colors.textFaint) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textMuted) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("national_search_input"),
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

        item(key = "national_matches_header") {
            Text(
                text = "Partidos internacionales",
                color = colors.text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        when (matchesState) {
            is UiState.Loading -> {
                item(key = "national_matches_loading") { LoadingCard("Cargando partidos de selecciones…") }
            }
            is UiState.Error -> {
                item(key = "national_matches_error") { EmptyOrErrorCard(matchesState.message, onRetry = onRefresh) }
            }
            is UiState.Success -> {
                val matches = matchesState.data.take(10)
                if (matches.isEmpty()) {
                    item(key = "national_matches_empty") {
                        EmptyOrErrorCard(
                            message = "No hay partidos internacionales recientes en ${activeComp.shortName}.",
                            onRetry = onRefresh
                        )
                    }
                } else {
                    items(matches, key = { "nat_match_${it.id}" }) { ev ->
                        MatchScoreCard(event = ev, onClick = { onMatchClick(ev) })
                    }
                }
            }
        }

        when (teamsState) {
            is UiState.Loading -> {
                item(key = "national_teams_loading") { LoadingCard("Cargando selecciones…") }
            }
            is UiState.Error -> {
                item(key = "national_teams_error") { EmptyOrErrorCard(teamsState.message, onRetry = onRefresh) }
            }
            is UiState.Success -> {
                val filtered = filteredTeams
                val rows = teamRows

                item(key = "national_teams_count") {
                    Text(
                        text = "Selecciones (${filtered.size}) · Pulsa para ver estadísticas",
                        color = colors.text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (filtered.isEmpty()) {
                    item(key = "national_teams_empty") {
                        EmptyOrErrorCard(
                            message = if (q.isNotBlank()) "No hay selecciones que coincidan con \"$q\"." else "Sin selecciones publicadas para ${activeComp.shortName}.",
                            onRetry = onRefresh
                        )
                    }
                } else {
                    items(rows, key = { row -> row.joinToString("_") { it.id } }) { rowTeams ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowTeams.forEach { team ->
                                Surface(
                                    onClick = { onTeamClick(team.id, team.shortName.ifBlank { team.name }, team.leagueId) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 68.dp)
                                        .testTag("national_team_${team.id}"),
                                    shape = RoundedCornerShape(16.dp),
                                    color = colors.surface,
                                    border = BorderStroke(1.dp, colors.line)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TeamCrest(url = team.logo, name = team.name, size = 32.dp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = team.shortName.ifBlank { team.name },
                                                color = colors.text,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = listOfNotNull(team.abbr.takeIf { it.isNotBlank() }, "Estadísticas").joinToString(" · "),
                                                color = colors.accent,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                            }
                            if (rowTeams.size < columns) {
                                repeat(columns - rowTeams.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
