package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.FgThemeTokens

private data class QuickAccessItem(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
fun HomeScreen(
    activeCompetition: CompetitionInfo,
    eventsState: UiState<List<MatchEvent>>,
    isFallback: Boolean,
    isWideLayout: Boolean,
    onRetry: () -> Unit,
    onMatchClick: (MatchEvent) -> Unit,
    onSelectSection: (HomeSection) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPlus: () -> Unit
) {
    val colors = FgThemeTokens.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Card matching fgfootball.lovable.app
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_card"),
            shape = RoundedCornerShape(20.dp),
            color = colors.surface.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, colors.line)
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp)) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = colors.text, fontWeight = FontWeight.ExtraBold)) {
                            append(stringResource(id = R.string.hero_title_white))
                            append(" ")
                        }
                        withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.ExtraBold)) {
                            append(stringResource(id = R.string.hero_title_accent))
                        }
                    },
                    fontFamily = BarlowCondensedFontFamily,
                    fontSize = 36.sp,
                    lineHeight = 38.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(id = R.string.hero_subtitle),
                    color = colors.textMuted,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        // Live section header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(colors.accent)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${stringResource(id = R.string.section_live_prefix)} · ${activeCompetition.shortName}",
                color = colors.text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        when (eventsState) {
            is UiState.Loading -> {
                LoadingCard()
            }
            is UiState.Error -> {
                EmptyOrErrorCard(message = eventsState.message, onRetry = onRetry)
            }
            is UiState.Success -> {
                val allEvents = eventsState.data
                val liveEvents = allEvents.filter { it.state == MatchState.LIVE }
                val nonLiveEvents = allEvents.filter { it.state != MatchState.LIVE }
                val isLaLigaUnified = activeCompetition.id == "esp.1"

                if (liveEvents.isEmpty()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("no_live_matches_box"),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, colors.line)
                    ) {
                        Text(
                            text = stringResource(id = R.string.no_live_matches),
                            color = colors.textMuted,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        liveEvents.forEach { ev ->
                            MatchScoreCard(
                                event = ev,
                                onClick = { onMatchClick(ev) },
                                showLeagueBadge = isLaLigaUnified
                            )
                        }
                    }
                }

                // Partidos de la jornada
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(id = R.string.section_matchday_games),
                    color = colors.text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                if (nonLiveEvents.isEmpty()) {
                    EmptyOrErrorCard(
                        message = "No hay partidos próximos programados en esta jornada.",
                        onRetry = onRetry
                    )
                } else if (isLaLigaUnified) {
                    val groupedByTier = nonLiveEvents.groupBy { it.leagueId }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Competitions.SPANISH_LEAGUE_IDS.forEach { tierId ->
                            val tierEvents = prioritizeMatchdayEvents(groupedByTier[tierId].orEmpty()).take(6)
                            if (tierEvents.isNotEmpty()) {
                                val tierComp = Competitions.get(tierId)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 4.dp)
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
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    tierEvents.forEach { ev ->
                                        MatchScoreCard(event = ev, onClick = { onMatchClick(ev) })
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val matchdayEvents = prioritizeMatchdayEvents(nonLiveEvents).take(10)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        matchdayEvents.forEach { ev ->
                            MatchScoreCard(event = ev, onClick = { onMatchClick(ev) })
                        }
                    }
                }

                val sourceText = when {
                    activeCompetition.id == "esp.1" -> "Datos: ESPN y FotMob · RFEF"
                    activeCompetition.isRfef -> {
                        if (isFallback) "Datos: FotMob · RFEF (copia local)" else stringResource(id = R.string.source_fotmob_rfef)
                    }
                    else -> stringResource(id = R.string.source_espn)
                }
                Text(
                    text = sourceText,
                    color = colors.textFaint,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Accesos rápidos grid matching screenshot
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(id = R.string.section_quick_access),
            color = colors.text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        val quickItems = listOf(
            QuickAccessItem("results", "Resultados", Icons.Outlined.CalendarMonth) { onSelectSection(HomeSection.RESULTADOS) },
            QuickAccessItem("standings", "Clasificación", Icons.Outlined.TableChart) { onSelectSection(HomeSection.CLASIFICACION) },
            QuickAccessItem("selecciones", "Selecciones", Icons.Outlined.Public) { onSelectSection(HomeSection.SELECCIONES) },
            QuickAccessItem("stats", "Estadísticas", Icons.Outlined.BarChart) { onSelectSection(HomeSection.ESTADISTICAS) },
            QuickAccessItem("news", "Noticias", Icons.Outlined.Newspaper) { onSelectSection(HomeSection.NOTICIAS) },
            QuickAccessItem("transfers", "Fichajes", Icons.Outlined.SwapHoriz) { onSelectSection(HomeSection.FICHAJES) },
            QuickAccessItem("player_search", "Ficha Jugador", Icons.Rounded.PersonSearch, onOpenSearch),
            QuickAccessItem("youth", "Fútbol Base", Icons.Outlined.School) { onSelectSection(HomeSection.FUTBOL_BASE) },
            QuickAccessItem("plus", "Plus", Icons.Rounded.AutoAwesome, onOpenPlus)
        )

        val columns = if (isWideLayout) 3 else 2
        val rows = quickItems.chunked(columns)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { item ->
                        QuickAccessCard(
                            item = item,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowItems.size < columns) {
                        repeat(columns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAccessCard(
    item: QuickAccessItem,
    modifier: Modifier = Modifier
) {
    val colors = FgThemeTokens.colors
    Surface(
        onClick = item.onClick,
        modifier = modifier
            .heightIn(min = 84.dp)
            .testTag("quick_access_${item.id}"),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, colors.line)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.title,
                tint = colors.accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = item.title,
                color = colors.text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun prioritizeMatchdayEvents(events: List<MatchEvent>): List<MatchEvent> {
    if (events.isEmpty()) return emptyList()
    val now = System.currentTimeMillis()
    val upcoming = events
        .filter { it.state == MatchState.PRE && (it.epochMs == 0L || it.epochMs >= now - 2 * 3_600_000L) }
        .sortedBy { if (it.epochMs > 0L) it.epochMs else Long.MAX_VALUE }
    if (upcoming.isNotEmpty()) return upcoming
    val finished = events
        .filter { it.state == MatchState.POST }
        .sortedByDescending { it.epochMs }
    return if (finished.isNotEmpty()) finished else events.sortedByDescending { it.epochMs }
}
