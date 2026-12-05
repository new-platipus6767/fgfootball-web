package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.Dp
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
    onOpenPlus: () -> Unit,
    bottomContentPadding: Dp = 96.dp
) {
    val colors = FgThemeTokens.colors
    val quickItems = remember(onSelectSection, onOpenSearch, onOpenPlus) {
        listOf(
            QuickAccessItem("results", "Resultados", FgIcons.CalendarMonth) { onSelectSection(HomeSection.RESULTADOS) },
            QuickAccessItem("standings", "Clasificación", FgIcons.TableChart) { onSelectSection(HomeSection.CLASIFICACION) },
            QuickAccessItem("selecciones", "Selecciones", FgIcons.Public) { onSelectSection(HomeSection.SELECCIONES) },
            QuickAccessItem("stats", "Estadísticas", FgIcons.BarChart) { onSelectSection(HomeSection.ESTADISTICAS) },
            QuickAccessItem("news", "Noticias", FgIcons.Newspaper) { onSelectSection(HomeSection.NOTICIAS) },
            QuickAccessItem("transfers", "Fichajes", FgIcons.SwapHoriz) { onSelectSection(HomeSection.FICHAJES) },
            QuickAccessItem("player_search", "Ficha Jugador", FgIcons.PersonSearch, onOpenSearch),
            QuickAccessItem("youth", "Fútbol Base", FgIcons.School) { onSelectSection(HomeSection.FUTBOL_BASE) },
            QuickAccessItem("plus", "Plus", FgIcons.AutoAwesome, onOpenPlus)
        )
    }
    val columns = if (isWideLayout) 3 else 2
    val quickRows = remember(quickItems, columns) { quickItems.chunked(columns) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "hero_card") {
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
        }

        item(key = "live_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp)
            ) {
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
        }

        when (eventsState) {
            is UiState.Loading -> {
                item(key = "home_loading") { LoadingCard() }
            }
            is UiState.Error -> {
                item(key = "home_error") { EmptyOrErrorCard(message = eventsState.message, onRetry = onRetry) }
            }
            is UiState.Success -> {
                val allEvents = eventsState.data
                val liveEvents = allEvents.filter { it.state == MatchState.LIVE }
                val nonLiveEvents = allEvents.filter { it.state != MatchState.LIVE }
                val isLaLigaUnified = activeCompetition.id == "esp.1"

                if (liveEvents.isEmpty()) {
                    item(key = "no_live_matches") {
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
                    }
                } else {
                    items(liveEvents, key = { "live_${it.leagueId}_${it.id}" }) { ev ->
                        MatchScoreCard(
                            event = ev,
                            onClick = { onMatchClick(ev) },
                            showLeagueBadge = isLaLigaUnified
                        )
                    }
                }

                item(key = "matchday_header") {
                    Text(
                        text = stringResource(id = R.string.section_matchday_games),
                        color = colors.text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (nonLiveEvents.isEmpty()) {
                    item(key = "no_non_live") {
                        EmptyOrErrorCard(
                            message = "No hay partidos próximos programados en esta jornada.",
                            onRetry = onRetry
                        )
                    }
                } else if (isLaLigaUnified) {
                    val groupedByTier = nonLiveEvents.groupBy { it.leagueId }
                    Competitions.SPANISH_LEAGUE_IDS.forEach { tierId ->
                        val tierEvents = prioritizeMatchdayEvents(groupedByTier[tierId].orEmpty()).take(6)
                        if (tierEvents.isNotEmpty()) {
                            val tierComp = Competitions.get(tierId)
                            item(key = "tier_header_$tierId") {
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
                            }
                            items(tierEvents, key = { "${tierId}_${it.id}" }) { ev ->
                                MatchScoreCard(event = ev, onClick = { onMatchClick(ev) })
                            }
                        }
                    }
                } else {
                    val matchdayEvents = prioritizeMatchdayEvents(nonLiveEvents).take(10)
                    items(matchdayEvents, key = { "md_${it.leagueId}_${it.id}" }) { ev ->
                        MatchScoreCard(event = ev, onClick = { onMatchClick(ev) })
                    }
                }

                item(key = "source_caption") {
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
        }

        item(key = "quick_access_header") {
            Text(
                text = stringResource(id = R.string.section_quick_access),
                color = colors.text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(quickRows, key = { row -> row.joinToString("_") { it.id } }) { rowItems ->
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
