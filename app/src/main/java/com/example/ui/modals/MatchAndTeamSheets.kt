package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.*
import com.example.data.remote.EspnService
import com.example.ui.components.*
import com.example.ui.screens.PlayerAvatar
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.FgThemeTokens

@Composable
fun MatchDetailDialog(
    detailState: UiState<MatchDetail>,
    onTeamClick: (id: String, name: String, leagueId: String) -> Unit,
    onPlayerClick: (id: String, name: String, leagueId: String, isRfef: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FgThemeTokens.colors
    val uriHandler = LocalUriHandler.current
    var tabIndex by remember { mutableIntStateOf(0) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 20.dp)
                .widthIn(max = 680.dp)
                .testTag("match_detail_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = colors.bg,
            border = BorderStroke(1.dp, colors.lineStrong)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Detalle del partido",
                        color = colors.text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_match_detail")) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(id = R.string.cd_close), tint = colors.text)
                    }
                }
                HorizontalDivider(color = colors.line)

                when (detailState) {
                    is UiState.Loading -> Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                        LoadingCard("Cargando ficha del partido…")
                    }
                    is UiState.Error -> Box(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                        EmptyOrErrorCard(detailState.message)
                    }
                    is UiState.Success -> {
                        val detail = detailState.data
                        val ev = detail.event
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Scoreboard Banner
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.line)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "${ev.leagueName} ${if (ev.note.isNotBlank()) "· ${ev.note}" else ""}",
                                        color = colors.accent,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onTeamClick(ev.home.id, ev.home.name, ev.leagueId) },
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            TeamCrest(url = ev.home.logo, name = ev.home.name, size = 48.dp)
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = ev.home.shortName,
                                                color = colors.text,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center
                                            )
                                        }

                                        val scoreText = if (ev.state == MatchState.LIVE || ev.state == MatchState.POST) {
                                            "${ev.home.score} - ${ev.away.score}"
                                        } else "VS"
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 8.dp)) {
                                            Text(
                                                text = scoreText,
                                                color = if (ev.state == MatchState.LIVE) colors.live else colors.text,
                                                fontFamily = BarlowCondensedFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 34.sp
                                            )
                                            Text(
                                                text = if (ev.state == MatchState.LIVE) ev.clock else ev.statusDetail,
                                                color = if (ev.state == MatchState.LIVE) colors.live else colors.textMuted,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onTeamClick(ev.away.id, ev.away.name, ev.leagueId) },
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            TeamCrest(url = ev.away.logo, name = ev.away.name, size = 48.dp)
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = ev.away.shortName,
                                                color = colors.text,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))
                                    val metaParts = listOfNotNull(
                                        FormatUtils.formatFullDate(ev.epochMs).takeIf { it.isNotBlank() },
                                        detail.venue.takeIf { it.isNotBlank() },
                                        detail.officials.firstOrNull()?.let { "Árbitro: $it" }
                                    )
                                    if (metaParts.isNotEmpty()) {
                                        Text(
                                            text = metaParts.joinToString(" · "),
                                            color = colors.textFaint,
                                            style = MaterialTheme.typography.labelSmall,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            if (ev.isRfef && ev.sourceUrl.startsWith("http")) {
                                OutlinedButton(
                                    onClick = { runCatching { uriHandler.openUri(ev.sourceUrl) } },
                                    modifier = Modifier.fillMaxWidth(),
                                    border = BorderStroke(1.dp, colors.accent)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = colors.accent)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Abrir ficha oficial en FotMob", color = colors.accent)
                                }
                            }

                            if (!ev.isRfef || detail.rosters.isNotEmpty() || detail.keyEvents.isNotEmpty() || detail.stats.isNotEmpty()) {
                                val tabs = listOf("Eventos", "Estadísticas", "Alineaciones", "Minuto a minuto")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(tabs.indices.toList()) { idx ->
                                        val selected = idx == tabIndex
                                        Surface(
                                            onClick = { tabIndex = idx },
                                            shape = CircleShape,
                                            color = if (selected) colors.activePillBg else colors.surface,
                                            border = if (selected) null else BorderStroke(1.dp, colors.line)
                                        ) {
                                            Text(
                                                text = tabs[idx],
                                                color = if (selected) colors.activePillText else colors.text,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }

                                when (tabIndex) {
                                    0 -> {
                                        if (detail.keyEvents.isEmpty()) {
                                            EmptyOrErrorCard("Sin incidencias registradas todavía.")
                                        } else {
                                            detail.keyEvents.forEach { k ->
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = colors.surface,
                                                    border = BorderStroke(1.dp, colors.line)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = k.clock,
                                                            color = if (k.scoring) colors.live else colors.accent,
                                                            fontFamily = BarlowCondensedFontFamily,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 16.sp,
                                                            modifier = Modifier.width(46.dp)
                                                        )
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = k.type.ifBlank { "Evento" },
                                                                color = colors.textMuted,
                                                                style = MaterialTheme.typography.labelSmall
                                                            )
                                                            Text(
                                                                text = k.players.joinToString(", ").ifBlank { k.text },
                                                                color = colors.text,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                fontWeight = FontWeight.SemiBold
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    1 -> {
                                        if (detail.stats.isEmpty()) {
                                            EmptyOrErrorCard("Sin estadísticas disponibles.")
                                        } else {
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = colors.surface,
                                                border = BorderStroke(1.dp, colors.line)
                                            ) {
                                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    detail.stats.forEach { s ->
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(s.homeValue, color = colors.text, fontWeight = FontWeight.Bold, modifier = Modifier.width(48.dp))
                                                            Text(s.label, color = colors.textMuted, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                                                            Text(s.awayValue, color = colors.text, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                                                        }
                                                        HorizontalDivider(color = colors.line.copy(alpha = 0.5f))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    2 -> {
                                        if (detail.rosters.isEmpty()) {
                                            EmptyOrErrorCard("Alineaciones no publicadas.")
                                        } else {
                                            detail.rosters.forEach { roster ->
                                                Surface(
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = colors.surface,
                                                    border = BorderStroke(1.dp, colors.line)
                                                ) {
                                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        Text(
                                                            text = "${roster.teamName} ${if (roster.formation.isNotBlank()) "(${roster.formation})" else ""}",
                                                            color = colors.accent,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        roster.players.forEach { p ->
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .clickable(enabled = p.id.isNotBlank()) {
                                                                        onPlayerClick(p.id, p.name, ev.leagueId, ev.isRfef || p.isRfef)
                                                                    }
                                                                    .padding(vertical = 6.dp),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                val cleanPid = p.id.removePrefix("fm:")
                                                                val espnFallback = if (!p.isRfef && cleanPid.all(Char::isDigit)) EspnService.espnPlayerPhoto(cleanPid) else ""
                                                                PlayerAvatar(
                                                                    url = p.photoUrl.ifBlank { espnFallback },
                                                                    name = p.name,
                                                                    size = 32.dp,
                                                                    fallbackUrls = listOf(p.fallbackPhotoUrl, espnFallback)
                                                                )
                                                                Spacer(modifier = Modifier.width(8.dp))
                                                                Text(
                                                                    text = p.jersey.ifBlank { "—" },
                                                                    color = colors.textFaint,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    modifier = Modifier.width(24.dp)
                                                                )
                                                                Text(
                                                                    text = p.name,
                                                                    color = colors.text,
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    fontWeight = if (p.starter) FontWeight.SemiBold else FontWeight.Normal,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                    modifier = Modifier.weight(1f)
                                                                )
                                                                Text(
                                                                    text = p.position,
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
                                    else -> {
                                        if (detail.commentary.isEmpty()) {
                                            EmptyOrErrorCard("Sin narración minuto a minuto.")
                                        } else {
                                            detail.commentary.take(40).forEach { c ->
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = colors.surface,
                                                    border = BorderStroke(1.dp, colors.line)
                                                ) {
                                                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                                        Text(
                                                            text = c.clock.ifBlank { "•" },
                                                            color = colors.accent,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.width(42.dp)
                                                        )
                                                        Text(
                                                            text = c.text,
                                                            color = colors.text,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            modifier = Modifier.weight(1f)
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
            }
        }
    }
}

@Composable
fun TeamDetailDialog(
    teamState: UiState<TeamDetailResult>,
    isFollowing: Boolean,
    onToggleFollow: (TeamDetailResult) -> Unit,
    onMatchClick: (MatchEvent) -> Unit,
    onPlayerClick: (player: SquadPlayer, team: TeamDetailResult) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FgThemeTokens.colors
    var subTab by remember { mutableIntStateOf(0) } // 0 = Estadísticas, 1 = Partidos, 2 = Plantilla

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 20.dp)
                .widthIn(max = 680.dp)
                .testTag("team_detail_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = colors.bg,
            border = BorderStroke(1.dp, colors.lineStrong)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val headerTitle = if ((teamState as? UiState.Success)?.data?.isNational == true) {
                        "Ficha de la selección"
                    } else {
                        "Ficha del club"
                    }
                    Text(
                        text = headerTitle,
                        color = colors.text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                    Row {
                        if (teamState is UiState.Success) {
                            IconButton(
                                onClick = { onToggleFollow(teamState.data) },
                                modifier = Modifier.testTag("team_follow_button")
                            ) {
                                Icon(
                                    imageVector = if (isFollowing) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                    contentDescription = stringResource(id = R.string.cd_favorite),
                                    tint = if (isFollowing) colors.warn else colors.textMuted
                                )
                            }
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_team_detail")) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(id = R.string.cd_close), tint = colors.text)
                        }
                    }
                }
                HorizontalDivider(color = colors.line)

                when (teamState) {
                    is UiState.Loading -> Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                        LoadingCard("Cargando estadísticas, plantilla y calendario…")
                    }
                    is UiState.Error -> Box(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                        EmptyOrErrorCard(teamState.message)
                    }
                    is UiState.Success -> {
                        val team = teamState.data
                        val st = team.teamStats
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.line)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TeamCrest(url = team.logo, name = team.name, size = 54.dp)
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = team.name,
                                            color = colors.text,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = team.standingSummary.ifBlank { Competitions.get(team.leagueId).name },
                                            color = colors.accent,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = subTab == 0,
                                    onClick = { subTab = 0 },
                                    modifier = Modifier.testTag("team_tab_stats"),
                                    label = { Text("Estadísticas") }
                                )
                                FilterChip(
                                    selected = subTab == 1,
                                    onClick = { subTab = 1 },
                                    modifier = Modifier.testTag("team_tab_matches"),
                                    label = { Text("Partidos (${team.events.size})") }
                                )
                                FilterChip(
                                    selected = subTab == 2,
                                    onClick = { subTab = 2 },
                                    modifier = Modifier.testTag("team_tab_squad"),
                                    label = { Text("Plantilla (${team.squad.size})") }
                                )
                            }

                            when (subTab) {
                                0 -> {
                                    if (st.played == 0 && st.extraStats.isEmpty()) {
                                        EmptyOrErrorCard("Sin estadísticas recientes publicadas para este equipo.")
                                    } else {
                                        Text(
                                            text = "Rendimiento general",
                                            color = colors.text,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val diffPrefix = if (st.goalDiff > 0) "+" else ""
                                        val statRows = listOf(
                                            listOf("Partidos" to "${st.played}", "Victorias" to "${st.wins}", "Empates" to "${st.draws}"),
                                            listOf("Derrotas" to "${st.losses}", "Goles favor" to "${st.goalsFor}", "Goles contra" to "${st.goalsAgainst}"),
                                            listOf("Diferencia" to "$diffPrefix${st.goalDiff}", "Portería a 0" to "${st.cleanSheets}", "% Victorias" to "${st.winRatePct}%"),
                                            listOf(
                                                "Goles / part." to String.format(java.util.Locale.US, "%.2f", st.goalsPerMatch),
                                                "Encaj. / part." to String.format(java.util.Locale.US, "%.2f", st.concededPerMatch),
                                                "Plantilla" to "${team.squad.size}"
                                            )
                                        )
                                        statRows.forEach { triplet ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                triplet.forEach { (lbl, valStr) ->
                                                    Surface(
                                                        modifier = Modifier.weight(1f),
                                                        shape = RoundedCornerShape(14.dp),
                                                        color = colors.surface,
                                                        border = BorderStroke(1.dp, colors.line)
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                            horizontalAlignment = Alignment.Start
                                                        ) {
                                                            Text(text = lbl, color = colors.textMuted, style = MaterialTheme.typography.labelSmall)
                                                            Text(
                                                                text = valStr,
                                                                color = colors.text,
                                                                fontFamily = BarlowCondensedFontFamily,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                fontSize = 20.sp
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        if (st.form.isNotEmpty()) {
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = colors.surface,
                                                border = BorderStroke(1.dp, colors.line)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "Racha reciente",
                                                        color = colors.text,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        st.form.forEach { res ->
                                                            val pillColor = when (res) {
                                                                "V" -> colors.live
                                                                "E" -> colors.warn
                                                                else -> colors.danger
                                                            }
                                                            Surface(
                                                                shape = CircleShape,
                                                                color = pillColor.copy(alpha = 0.18f),
                                                                border = BorderStroke(1.dp, pillColor)
                                                            ) {
                                                                Text(
                                                                    text = res,
                                                                    color = pillColor,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        if (st.extraStats.isNotEmpty()) {
                                            Text(
                                                text = "Métricas oficiales de competición",
                                                color = colors.text,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            st.extraStats.chunked(2).forEach { pair ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    pair.forEach { (lbl, valStr) ->
                                                        Surface(
                                                            modifier = Modifier.weight(1f),
                                                            shape = RoundedCornerShape(14.dp),
                                                            color = colors.surface2,
                                                            border = BorderStroke(1.dp, colors.line)
                                                        ) {
                                                            Column(modifier = Modifier.padding(12.dp)) {
                                                                Text(text = lbl, color = colors.textMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                Text(
                                                                    text = valStr,
                                                                    color = colors.accent,
                                                                    fontFamily = BarlowCondensedFontFamily,
                                                                    fontWeight = FontWeight.Bold,
                                                                    fontSize = 18.sp
                                                                )
                                                            }
                                                        }
                                                    }
                                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }

                                        val topScorers = team.squad.filter { (it.stats.goals ?: 0) > 0 }
                                            .sortedByDescending { it.stats.goals ?: 0 }
                                            .take(4)
                                        if (topScorers.isNotEmpty()) {
                                            Text(
                                                text = "Máximos realizadores",
                                                color = colors.text,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            topScorers.forEach { sc ->
                                                Surface(
                                                    onClick = { onPlayerClick(sc, team) },
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = colors.surface,
                                                    border = BorderStroke(1.dp, colors.line)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        PlayerAvatar(
                                                            url = sc.photoUrl.ifBlank { EspnService.espnPlayerPhoto(sc.id) },
                                                            name = sc.name,
                                                            size = 34.dp,
                                                            fallbackUrls = listOf(
                                                                sc.fallbackPhotoUrl,
                                                                EspnService.espnPlayerPhoto(sc.id)
                                                            )
                                                        )
                                                        Spacer(modifier = Modifier.width(10.dp))
                                                        Text(
                                                            text = sc.name,
                                                            color = colors.text,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Text(
                                                            text = "${sc.stats.goals ?: 0} G · ${sc.stats.assists ?: 0} A",
                                                            color = colors.accent,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                1 -> {
                                    if (team.events.isEmpty()) {
                                        EmptyOrErrorCard("Sin partidos disponibles.")
                                    } else {
                                        team.events.take(20).forEach { ev ->
                                            MatchScoreCard(event = ev, onClick = { onMatchClick(ev) })
                                        }
                                    }
                                }

                                else -> {
                                    if (team.squad.isEmpty()) {
                                        EmptyOrErrorCard(
                                            if (team.isRfef) "Para ver jugadores RFEF, búscalos por nombre desde la pestaña Buscar."
                                            else "Plantilla no disponible para este equipo."
                                        )
                                    } else {
                                        team.squad.forEach { player ->
                                            Surface(
                                                onClick = { onPlayerClick(player, team) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("squad_player_${player.id}"),
                                                shape = RoundedCornerShape(14.dp),
                                                color = colors.surface,
                                                border = BorderStroke(1.dp, colors.line)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    PlayerAvatar(
                                                        url = player.photoUrl.ifBlank { EspnService.espnPlayerPhoto(player.id) },
                                                        name = player.name,
                                                        size = 38.dp,
                                                        fallbackUrls = listOf(
                                                            player.fallbackPhotoUrl,
                                                            EspnService.espnPlayerPhoto(player.id)
                                                        )
                                                    )
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Text(
                                                        text = player.jersey.ifBlank { "—" },
                                                        color = colors.accent,
                                                        fontFamily = BarlowCondensedFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 18.sp,
                                                        modifier = Modifier.width(28.dp)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = player.name,
                                                            color = colors.text,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        val meta = listOfNotNull(
                                                            player.position.takeIf { it.isNotBlank() },
                                                            player.age?.let { "$it años" },
                                                            player.stats.goals?.let { "$it G" },
                                                            player.stats.matches?.let { "$it PJ" }
                                                        ).joinToString(" · ")
                                                        Text(
                                                            text = meta,
                                                            color = colors.textMuted,
                                                            style = MaterialTheme.typography.labelSmall
                                                        )
                                                    }
                                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Abrir ficha", tint = colors.accent)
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
        }
    }
}
