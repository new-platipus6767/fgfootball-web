package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.data.remote.EspnService
import com.example.ui.components.*
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.FgThemeTokens
import com.example.ui.theme.PitchGreenDark
import com.example.ui.theme.PitchGreenLight
import kotlin.math.roundToInt

@Composable
fun PlusScreen(
    activeCompetition: CompetitionInfo,
    activePlusSection: PlusSection,
    savedLineups: List<TacticalLineup>,
    standingsState: UiState<StandingsResult>,
    leadersState: UiState<LeagueLeaders>,
    historyYears: List<Pair<Int, String>>,
    historySelectedYear: Int?,
    historyStandingsState: UiState<StandingsResult>,
    comparatorLeft: PlayerProfile?,
    comparatorRight: PlayerProfile?,
    onSelectPlusSection: (PlusSection) -> Unit,
    onSaveLineup: (TacticalLineup) -> Unit,
    onDeleteLineup: (Long) -> Unit,
    onSelectHistoryYear: (Int) -> Unit,
    onSearchPlayersForCompare: suspend (String) -> List<PlayerSearchResult>,
    onPickComparatorPlayer: (isLeft: Boolean, PlayerSearchResult) -> Unit,
    onClearComparator: () -> Unit,
    onTeamClick: (id: String, name: String, leagueId: String) -> Unit,
    bottomContentPadding: Dp = 96.dp
) {
    val colors = FgThemeTokens.colors

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("plus_screen"),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "plus_header") {
            Text(
                text = "FGFootBall Plus",
                color = colors.text,
                style = MaterialTheme.typography.headlineSmall
            )
        }

        item(key = "plus_section_tabs") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PlusSection.entries, key = { it.name }) { sec ->
                    val selected = sec == activePlusSection
                    Surface(
                        onClick = { onSelectPlusSection(sec) },
                        modifier = Modifier.testTag("plus_tab_${sec.name.lowercase()}"),
                        shape = CircleShape,
                        color = if (selected) colors.activePillBg else colors.surface,
                        border = if (selected) null else BorderStroke(1.dp, colors.line)
                    ) {
                        Text(
                            text = sec.label,
                            color = if (selected) colors.activePillText else colors.text,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }

        item(key = "plus_body_${activePlusSection.name}") {
            when (activePlusSection) {
                PlusSection.PIZARRA -> TacticalBoardSection(
                    savedLineups = savedLineups,
                    onSaveLineup = onSaveLineup,
                    onDeleteLineup = onDeleteLineup
                )
                PlusSection.AVANZADAS -> AdvancedStatsSection(
                    standingsState = standingsState,
                    leadersState = leadersState
                )
                PlusSection.COMPARADOR -> ComparatorSection(
                    left = comparatorLeft,
                    right = comparatorRight,
                    onSearch = onSearchPlayersForCompare,
                    onPickPlayer = onPickComparatorPlayer,
                    onClear = onClearComparator
                )
                PlusSection.HISTORICAS -> HistoricalStandingsSection(
                    activeCompetition = activeCompetition,
                    years = historyYears,
                    selectedYear = historySelectedYear,
                    standingsState = historyStandingsState,
                    onSelectYear = onSelectHistoryYear,
                    onTeamClick = onTeamClick
                )
            }
        }
    }
}

@Composable
private fun TacticalBoardSection(
    savedLineups: List<TacticalLineup>,
    onSaveLineup: (TacticalLineup) -> Unit,
    onDeleteLineup: (Long) -> Unit
) {
    val colors = FgThemeTokens.colors
    var formation by remember { mutableStateOf("4-3-3") }
    var side by remember { mutableStateOf("Local") }
    var lineupName by remember { mutableStateOf("") }
    var nodes by remember { mutableStateOf(formationPreset("4-3-3")) }
    var pitchSize by remember { mutableStateOf(IntSize.Zero) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("4-3-3", "4-4-2", "4-2-3-1", "3-5-2")) { form ->
                FilterChip(
                    selected = formation == form,
                    onClick = {
                        formation = form
                        nodes = formationPreset(form)
                    },
                    label = { Text(form) }
                )
            }
            item {
                FilterChip(
                    selected = side == "Visitante",
                    onClick = { side = if (side == "Local") "Visitante" else "Local" },
                    label = { Text(side) }
                )
            }
        }

        Text(
            text = "Arrastra los jugadores sobre el campo para ajustar tu sistema táctico.",
            color = colors.textMuted,
            style = MaterialTheme.typography.bodySmall
        )

        // Interactive Tactical Pitch
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .clip(RoundedCornerShape(18.dp))
                .background(PitchGreenDark)
                .border(1.5.dp, colors.lineStrong, RoundedCornerShape(18.dp))
                .onSizeChanged { pitchSize = it }
                .testTag("tactical_pitch")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stripeCount = 8
                val stripeH = size.height / stripeCount
                for (i in 0 until stripeCount) {
                    if (i % 2 == 0) {
                        drawRect(
                            color = PitchGreenLight.copy(alpha = 0.45f),
                            topLeft = Offset(0f, i * stripeH),
                            size = Size(size.width, stripeH)
                        )
                    }
                }
                val lineColor = Color.White.copy(alpha = 0.42f)
                val stroke = Stroke(width = 3f)
                val pad = 18f
                drawRect(lineColor, Offset(pad, pad), Size(size.width - 2 * pad, size.height - 2 * pad), style = stroke)
                drawLine(lineColor, Offset(pad, size.height / 2f), Offset(size.width - pad, size.height / 2f), strokeWidth = 3f)
                drawCircle(lineColor, radius = size.width * 0.14f, center = Offset(size.width / 2f, size.height / 2f), style = stroke)
                // Penalty areas
                val boxW = size.width * 0.52f
                val boxH = size.height * 0.16f
                drawRect(lineColor, Offset((size.width - boxW) / 2f, pad), Size(boxW, boxH), style = stroke)
                drawRect(lineColor, Offset((size.width - boxW) / 2f, size.height - pad - boxH), Size(boxW, boxH), style = stroke)
            }

            if (pitchSize.width > 0 && pitchSize.height > 0) {
                nodes.forEachIndexed { idx, node ->
                    val markerColor = if (side == "Local") colors.accent else colors.blue
                    val px = (node.xFraction * pitchSize.width).roundToInt()
                    val py = (node.yFraction * pitchSize.height).roundToInt()

                    Column(
                        modifier = Modifier
                            .offset { IntOffset(px - 42, py - 42) }
                            .pointerInput(node.id, pitchSize) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val nx = (nodes[idx].xFraction + dragAmount.x / pitchSize.width).coerceIn(0.08f, 0.92f)
                                    val ny = (nodes[idx].yFraction + dragAmount.y / pitchSize.height).coerceIn(0.08f, 0.92f)
                                    nodes = nodes.toMutableList().also {
                                        it[idx] = it[idx].copy(xFraction = nx, yFraction = ny)
                                    }
                                }
                            }
                            .width(84.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(markerColor)
                                .border(2.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = node.number,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = node.label,
                                color = Color.White,
                                fontSize = 10.sp,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }

        // Save Lineup bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = lineupName,
                onValueChange = { lineupName = it },
                placeholder = { Text("Nombre de la pizarra...", color = colors.textFaint) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("lineup_name_input"),
                shape = RoundedCornerShape(14.dp)
            )
            Button(
                onClick = {
                    val title = lineupName.trim().ifBlank { "XI $formation · $side" }
                    onSaveLineup(
                        TacticalLineup(
                            name = title,
                            formation = formation,
                            side = side,
                            teamName = side,
                            players = nodes
                        )
                    )
                    lineupName = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                modifier = Modifier.heightIn(min = 50.dp).testTag("save_lineup_button")
            ) {
                Icon(FgIcons.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Guardar")
            }
        }

        if (savedLineups.isNotEmpty()) {
            Text(
                text = "Pizarras guardadas (${savedLineups.size})",
                color = colors.text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            savedLineups.forEach { saved ->
                Surface(
                    onClick = {
                        formation = saved.formation
                        side = saved.side
                        if (saved.players.isNotEmpty()) nodes = saved.players
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(saved.name, color = colors.text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${saved.formation} · ${saved.side}", color = colors.textMuted, style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { onDeleteLineup(saved.id) }) {
                            Icon(FgIcons.DeleteOutline, contentDescription = "Borrar pizarra", tint = colors.danger)
                        }
                    }
                }
            }
        }
    }
}

private fun formationPreset(formation: String): List<TacticalPlayerNode> = when (formation) {
    "4-4-2" -> listOf(
        TacticalPlayerNode("1", "POR", "1", 0.50f, 0.88f),
        TacticalPlayerNode("2", "LD", "2", 0.84f, 0.70f),
        TacticalPlayerNode("3", "DFC", "4", 0.62f, 0.72f),
        TacticalPlayerNode("4", "DFC", "5", 0.38f, 0.72f),
        TacticalPlayerNode("5", "LI", "3", 0.16f, 0.70f),
        TacticalPlayerNode("6", "MD", "7", 0.84f, 0.48f),
        TacticalPlayerNode("7", "MC", "8", 0.62f, 0.50f),
        TacticalPlayerNode("8", "MC", "6", 0.38f, 0.50f),
        TacticalPlayerNode("9", "MI", "11", 0.16f, 0.48f),
        TacticalPlayerNode("10", "DC", "9", 0.62f, 0.22f),
        TacticalPlayerNode("11", "DC", "10", 0.38f, 0.22f)
    )
    "4-2-3-1" -> listOf(
        TacticalPlayerNode("1", "POR", "1", 0.50f, 0.88f),
        TacticalPlayerNode("2", "LD", "2", 0.84f, 0.72f),
        TacticalPlayerNode("3", "DFC", "4", 0.62f, 0.74f),
        TacticalPlayerNode("4", "DFC", "5", 0.38f, 0.74f),
        TacticalPlayerNode("5", "LI", "3", 0.16f, 0.72f),
        TacticalPlayerNode("6", "MCD", "6", 0.38f, 0.56f),
        TacticalPlayerNode("7", "MCD", "8", 0.62f, 0.56f),
        TacticalPlayerNode("8", "ED", "7", 0.82f, 0.38f),
        TacticalPlayerNode("9", "MCO", "10", 0.50f, 0.36f),
        TacticalPlayerNode("10", "EI", "11", 0.18f, 0.38f),
        TacticalPlayerNode("11", "DC", "9", 0.50f, 0.17f)
    )
    "3-5-2" -> listOf(
        TacticalPlayerNode("1", "POR", "1", 0.50f, 0.88f),
        TacticalPlayerNode("2", "DFC", "4", 0.74f, 0.72f),
        TacticalPlayerNode("3", "DFC", "5", 0.50f, 0.74f),
        TacticalPlayerNode("4", "DFC", "3", 0.26f, 0.72f),
        TacticalPlayerNode("5", "CAD", "2", 0.86f, 0.50f),
        TacticalPlayerNode("6", "MC", "8", 0.66f, 0.52f),
        TacticalPlayerNode("7", "MCD", "6", 0.50f, 0.56f),
        TacticalPlayerNode("8", "MC", "10", 0.34f, 0.52f),
        TacticalPlayerNode("9", "CAI", "11", 0.14f, 0.50f),
        TacticalPlayerNode("10", "DC", "9", 0.62f, 0.22f),
        TacticalPlayerNode("11", "DC", "7", 0.38f, 0.22f)
    )
    else -> listOf(
        TacticalPlayerNode("1", "POR", "1", 0.50f, 0.88f),
        TacticalPlayerNode("2", "LD", "2", 0.84f, 0.70f),
        TacticalPlayerNode("3", "DFC", "4", 0.62f, 0.73f),
        TacticalPlayerNode("4", "DFC", "5", 0.38f, 0.73f),
        TacticalPlayerNode("5", "LI", "3", 0.16f, 0.70f),
        TacticalPlayerNode("6", "MC", "8", 0.70f, 0.48f),
        TacticalPlayerNode("7", "MCD", "6", 0.50f, 0.54f),
        TacticalPlayerNode("8", "MC", "10", 0.30f, 0.48f),
        TacticalPlayerNode("9", "ED", "7", 0.80f, 0.23f),
        TacticalPlayerNode("10", "DC", "9", 0.50f, 0.17f),
        TacticalPlayerNode("11", "EI", "11", 0.20f, 0.23f)
    )
}

@Composable
private fun AdvancedStatsSection(
    standingsState: UiState<StandingsResult>,
    leadersState: UiState<LeagueLeaders>
) {
    val colors = FgThemeTokens.colors
    if (standingsState is UiState.Loading) {
        LoadingCard()
        return
    }
    val rows = (standingsState as? UiState.Success)?.data?.rows.orEmpty()
    if (rows.isEmpty()) {
        EmptyOrErrorCard("Selecciona una liga con clasificación activa para ver métricas avanzadas.")
        return
    }
    val bestAttack = rows.maxByOrNull { if (it.played > 0) it.gf.toDouble() / it.played else 0.0 }
    val bestDefense = rows.minByOrNull { if (it.played > 0) it.ga.toDouble() / it.played else 99.0 }
    val topScorer = (leadersState as? UiState.Success)?.data?.scorers?.firstOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        bestAttack?.let {
            val rate = if (it.played > 0) it.gf.toDouble() / it.played else 0.0
            InsightTile("Mejor ataque", it.name, "${it.gf} goles (${FormatUtils.formatDecimal(rate)}/p)")
        }
        bestDefense?.let {
            val rate = if (it.played > 0) it.ga.toDouble() / it.played else 0.0
            InsightTile("Mejor defensa", it.name, "${it.ga} encajados (${FormatUtils.formatDecimal(rate)}/p)")
        }
        topScorer?.let {
            InsightTile("Máximo realizador", it.name, "${it.value.toInt()} goles · ${it.team}")
        }
    }
}

@Composable
private fun InsightTile(title: String, main: String, sub: String) {
    val colors = FgThemeTokens.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, color = colors.accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(main, color = colors.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(sub, color = colors.textMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ComparatorSection(
    left: PlayerProfile?,
    right: PlayerProfile?,
    onSearch: suspend (String) -> List<PlayerSearchResult>,
    onPickPlayer: (isLeft: Boolean, PlayerSearchResult) -> Unit,
    onClear: () -> Unit
) {
    val colors = FgThemeTokens.colors
    var pickingLeft by remember { mutableStateOf<Boolean?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CompareSlotCard(
                label = "Jugador 1",
                profile = left,
                onClick = { pickingLeft = true },
                modifier = Modifier.weight(1f)
            )
            CompareSlotCard(
                label = "Jugador 2",
                profile = right,
                onClick = { pickingLeft = false },
                modifier = Modifier.weight(1f)
            )
        }

        if (left != null && right != null) {
            OutlinedButton(
                onClick = onClear,
                border = BorderStroke(1.dp, colors.lineStrong),
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Reiniciar comparativa", color = colors.textMuted)
            }
            val metrics = listOf(
                Triple("Goles", left.stats?.goals ?: 0, right.stats?.goals ?: 0),
                Triple("Asistencias", left.stats?.assists ?: 0, right.stats?.assists ?: 0),
                Triple("Partidos", left.stats?.matches ?: 0, right.stats?.matches ?: 0),
                Triple("Titularidades", left.stats?.starts ?: 0, right.stats?.starts ?: 0),
                Triple("Minutos", left.stats?.minutes ?: 0, right.stats?.minutes ?: 0),
                Triple("Amarillas", left.stats?.yellowCards ?: 0, right.stats?.yellowCards ?: 0)
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.line)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    metrics.forEach { (label, lv, rv) ->
                        val maxV = maxOf(lv, rv, 1)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(lv.toString(), color = colors.accent, fontFamily = BarlowCondensedFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                Text(label, color = colors.textMuted, style = MaterialTheme.typography.labelMedium)
                                Text(rv.toString(), color = colors.blue, fontFamily = BarlowCondensedFontFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(colors.surface2)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth((lv.toFloat() / maxV).coerceIn(0f, 1f))
                                            .background(colors.accent)
                                            .align(Alignment.CenterEnd)
                                    )
                                }
                                Box(modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(colors.surface2)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth((rv.toFloat() / maxV).coerceIn(0f, 1f))
                                            .background(colors.blue)
                                            .align(Alignment.CenterStart)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pickingLeft?.let { isLeft ->
        var q by remember { mutableStateOf("") }
        var results by remember { mutableStateOf<List<PlayerSearchResult>>(emptyList()) }
        var loading by remember { mutableStateOf(false) }

        LaunchedEffect(q) {
            if (q.trim().length < 2) {
                results = emptyList()
                return@LaunchedEffect
            }
            loading = true
            results = runCatching { onSearch(q.trim()) }.getOrDefault(emptyList())
            loading = false
        }

        AlertDialog(
            onDismissRequest = { pickingLeft = null },
            containerColor = colors.surface,
            title = { Text("Elegir futbolista", color = colors.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = q,
                        onValueChange = { q = it },
                        placeholder = { Text("Nombre del jugador...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (loading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.accent)
                    }
                    results.take(10).forEach { r ->
                        Surface(
                            onClick = {
                                onPickPlayer(isLeft, r)
                                pickingLeft = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = colors.surface2
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val cleanId = r.id.removePrefix("fm:")
                                val espnFb = if (!r.isRfef && cleanId.all(Char::isDigit)) EspnService.espnPlayerPhoto(cleanId) else ""
                                PlayerAvatar(
                                    url = r.photoUrl.ifBlank { espnFb },
                                    name = r.name,
                                    size = 34.dp,
                                    fallbackUrls = listOf(r.fallbackPhotoUrl, espnFb)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(r.name, color = colors.text, fontWeight = FontWeight.Bold)
                                    if (r.detail.isNotBlank()) Text(r.detail, color = colors.textMuted, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickingLeft = null }) { Text("Cerrar", color = colors.textMuted) }
            }
        )
    }
}

@Composable
private fun CompareSlotCard(
    label: String,
    profile: PlayerProfile?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FgThemeTokens.colors
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 96.dp),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, if (profile != null) colors.accent else colors.line)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (profile == null) {
                Icon(FgIcons.PersonAdd, contentDescription = label, tint = colors.accent)
                Spacer(modifier = Modifier.height(6.dp))
                Text(label, color = colors.textMuted, style = MaterialTheme.typography.labelMedium)
            } else {
                PlayerAvatar(url = profile.photoUrl, name = profile.name, size = 40.dp)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = profile.name,
                    color = colors.text,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = profile.clubName,
                    color = colors.textFaint,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HistoricalStandingsSection(
    activeCompetition: CompetitionInfo,
    years: List<Pair<Int, String>>,
    selectedYear: Int?,
    standingsState: UiState<StandingsResult>,
    onSelectYear: (Int) -> Unit,
    onTeamClick: (id: String, name: String, leagueId: String) -> Unit
) {
    val colors = FgThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Archivo histórico · ${activeCompetition.shortName}",
            color = colors.textMuted,
            style = MaterialTheme.typography.bodySmall
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(years, key = { it.first }) { (y, label) ->
                val selected = y == selectedYear
                Surface(
                    onClick = { onSelectYear(y) },
                    shape = CircleShape,
                    color = if (selected) colors.activePillBg else colors.surface,
                    border = if (selected) null else BorderStroke(1.dp, colors.line)
                ) {
                    Text(
                        text = label,
                        color = if (selected) colors.activePillText else colors.text,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        when (standingsState) {
            is UiState.Loading -> LoadingCard()
            is UiState.Error -> EmptyOrErrorCard(standingsState.message)
            is UiState.Success -> {
                if (standingsState.data.rows.isEmpty()) {
                    EmptyOrErrorCard("Sin datos publicados para esta temporada histórica.")
                } else {
                    StandingsTableCard(
                        rows = standingsState.data.rows,
                        onRowClick = { r -> onTeamClick(r.id, r.name, standingsState.data.leagueId) }
                    )
                }
            }
        }
    }
}
