package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CompetitionInfo
import com.example.data.model.Competitions
import com.example.data.model.MatchEvent
import com.example.data.model.MatchState
import com.example.data.model.UiState
import com.example.ui.components.*
import com.example.ui.theme.FgThemeTokens
import com.example.ui.viewmodel.ResultsFilter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    activeCompetition: CompetitionInfo,
    selectedDateYmd: String,
    activeFilter: ResultsFilter,
    resultsState: UiState<List<MatchEvent>>,
    favoriteTeamIds: Set<String>,
    onSelectDate: (String) -> Unit,
    onSelectFilter: (ResultsFilter) -> Unit,
    onRefresh: () -> Unit,
    onMatchClick: (MatchEvent) -> Unit
) {
    val colors = FgThemeTokens.colors
    var showDatePicker by remember { mutableStateOf(false) }

    val quickDays = remember {
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.US)
        (-3..3).map { offset ->
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, offset)
            val ymd = sdf.format(cal.time)
            val label = when (offset) {
                0 -> "Hoy"
                -1 -> "Ayer"
                1 -> "Mañana"
                else -> FormatUtils.formatShortDay(ymd)
            }
            ymd to label
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("results_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Resultados · ${activeCompetition.shortName}",
                    color = colors.text,
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = FormatUtils.formatShortDay(selectedDateYmd),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.testTag("results_calendar_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = "Elegir fecha",
                        tint = colors.accent
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("results_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Actualizar resultados",
                        tint = colors.textMuted
                    )
                }
            }
        }

        // Date strip
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(quickDays, key = { it.first }) { (ymd, label) ->
                val selected = ymd == selectedDateYmd
                Surface(
                    onClick = { onSelectDate(ymd) },
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag("date_chip_$ymd"),
                    shape = CircleShape,
                    color = if (selected) colors.activePillBg else colors.surface,
                    border = if (selected) null else BorderStroke(1.dp, colors.line)
                ) {
                    Text(
                        text = label,
                        color = if (selected) colors.activePillText else colors.text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }

        // Status filter strip
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ResultsFilter.entries, key = { it.name }) { filter ->
                val selected = filter == activeFilter
                Surface(
                    onClick = { onSelectFilter(filter) },
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .testTag("status_filter_${filter.name.lowercase()}"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) colors.accent.copy(alpha = 0.16f) else colors.surface2,
                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.line)
                ) {
                    Text(
                        text = filter.label,
                        color = if (selected) colors.accent else colors.textMuted,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        when (resultsState) {
            is UiState.Loading -> LoadingCard()
            is UiState.Error -> EmptyOrErrorCard(message = resultsState.message, onRetry = onRefresh)
            is UiState.Success -> {
                val filtered = resultsState.data.filter { ev ->
                    when (activeFilter) {
                        ResultsFilter.ALL -> true
                        ResultsFilter.LIVE -> ev.state == MatchState.LIVE
                        ResultsFilter.POST -> ev.state == MatchState.POST
                        ResultsFilter.PRE -> ev.state == MatchState.PRE
                        ResultsFilter.FAVORITES -> ev.home.id in favoriteTeamIds || ev.away.id in favoriteTeamIds
                    }
                }
                if (filtered.isEmpty()) {
                    EmptyOrErrorCard(
                        message = if (activeFilter == ResultsFilter.FAVORITES) {
                            "Ninguno de tus equipos favoritos juega este día en ${activeCompetition.shortName}."
                        } else {
                            "No hay partidos para esta fecha y filtro."
                        },
                        onRetry = onRefresh
                    )
                } else {
                    if (activeCompetition.id == "esp.1") {
                        val byTier = filtered.groupBy { it.leagueId }
                        Competitions.SPANISH_LEAGUE_IDS.forEach { tierId ->
                            val tierList = byTier[tierId].orEmpty()
                            if (tierList.isNotEmpty()) {
                                val tierComp = Competitions.get(tierId)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 6.dp)
                                ) {
                                    CompetitionLogo(
                                        competition = tierComp,
                                        size = 24.dp,
                                        selected = tierId == "esp.1"
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = tierComp.name,
                                        color = colors.text,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (tierComp.isRfef) {
                                    val byGroup = tierList.groupBy { it.rfefGroup ?: 1 }.toSortedMap()
                                    byGroup.forEach { (grp, list) ->
                                        Text(
                                            text = "Grupo $grp",
                                            color = colors.accent,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        list.forEach { ev ->
                                            MatchScoreCard(event = ev, onClick = { onMatchClick(ev) })
                                        }
                                    }
                                } else {
                                    tierList.forEach { ev ->
                                        MatchScoreCard(event = ev, onClick = { onMatchClick(ev) })
                                    }
                                }
                            }
                        }
                    } else if (activeCompetition.isRfef) {
                        val byGroup = filtered.groupBy { it.rfefGroup ?: 1 }.toSortedMap()
                        byGroup.forEach { (grp, list) ->
                            Text(
                                text = "Grupo $grp",
                                color = colors.accent,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            list.forEach { ev ->
                                MatchScoreCard(event = ev, onClick = { onMatchClick(ev) })
                            }
                        }
                    } else {
                        filtered.forEach { ev ->
                            MatchScoreCard(event = ev, onClick = { onMatchClick(ev) })
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        val sdf = SimpleDateFormat("yyyyMMdd", Locale.US)
                        onSelectDate(sdf.format(Date(ms)))
                    }
                    showDatePicker = false
                }) {
                    Text("Aplicar", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(id = R.string.close), color = colors.textMuted)
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
