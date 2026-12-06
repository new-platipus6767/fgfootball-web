package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.*
import com.example.data.remote.HttpClientProvider
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.FgThemeTokens

@Composable
fun FgTopHeaderBar(
    activeCompetition: CompetitionInfo,
    onLogoClick: () -> Unit,
    onCompetitionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FgThemeTokens.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("top_header_bar"),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, colors.line)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onLogoClick)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("brand_logo_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_fg_logo),
                    contentDescription = stringResource(id = R.string.cd_fg_logo),
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = colors.text, fontWeight = FontWeight.ExtraBold)) {
                            append("FG")
                        }
                        withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.ExtraBold)) {
                            append("FootBall")
                        }
                    },
                    fontFamily = BarlowCondensedFontFamily,
                    fontSize = 21.sp,
                    maxLines = 1
                )
            }

            Surface(
                onClick = onCompetitionClick,
                modifier = Modifier
                    .heightIn(min = 42.dp)
                    .widthIn(max = 220.dp)
                    .testTag("league_selector_pill"),
                shape = CircleShape,
                color = colors.surface2,
                border = BorderStroke(1.dp, colors.lineStrong)
            ) {
                Row(
                    modifier = Modifier.padding(start = 6.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompetitionLogo(
                        competition = activeCompetition,
                        size = 26.dp,
                        selected = true
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = activeCompetition.shortName,
                        color = colors.text,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(id = R.string.cd_select_competition),
                        tint = colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CompetitionLogo(
    competition: CompetitionInfo,
    size: Dp = 30.dp,
    selected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = FgThemeTokens.colors
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(32) }
    var urlIndex by remember(competition.id) { mutableIntStateOf(0) }
    var imageFailed by remember(competition.id) { mutableStateOf(false) }

    val candidates = remember(competition.id, competition.logoUrl, competition.fallbackLogoUrl) {
        listOf(
            HttpClientProvider.normalizeHttps(competition.logoUrl),
            HttpClientProvider.normalizeHttps(competition.fallbackLogoUrl)
        ).filter { it.isNotBlank() }.distinct()
    }

    val currentUrl = candidates.getOrNull(urlIndex)
    val badgeBg = when {
        currentUrl != null && !imageFailed && competition.darkBadge -> Color(0xFF141E30)
        currentUrl != null && !imageFailed -> Color.White.copy(alpha = 0.96f)
        selected -> colors.accent
        else -> colors.surface3
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(badgeBg)
            .border(
                width = 1.dp,
                color = if (selected) colors.accent else colors.lineStrong,
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (currentUrl != null && !imageFailed) {
            val request = remember(currentUrl, px, context) {
                ImageRequest.Builder(context)
                    .data(currentUrl)
                    .size(px)
                    .bitmapConfig(Bitmap.Config.RGB_565)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = competition.name,
                modifier = Modifier
                    .fillMaxSize()
                    .padding((size.value * 0.14f).dp),
                contentScale = ContentScale.Fit,
                onError = {
                    if (urlIndex + 1 < candidates.size) {
                        urlIndex += 1
                    } else {
                        imageFailed = true
                    }
                }
            )
        } else {
            Text(
                text = competition.code,
                color = if (selected) Color.White else colors.text,
                fontSize = (size.value * 0.36f).sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

fun sectionIcon(section: HomeSection): ImageVector = when (section) {
    HomeSection.INICIO -> Icons.Outlined.Home
    HomeSection.RESULTADOS -> FgIcons.CalendarMonth
    HomeSection.CLASIFICACION -> FgIcons.TableChart
    HomeSection.SELECCIONES -> FgIcons.Public
    HomeSection.ESTADISTICAS -> FgIcons.BarChart
    HomeSection.NOTICIAS -> FgIcons.Newspaper
    HomeSection.FICHAJES -> FgIcons.SwapHoriz
    HomeSection.FUTBOL_BASE -> FgIcons.School
}

@Composable
fun FgSectionPillStrip(
    activeSection: HomeSection,
    onSelectSection: (HomeSection) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FgThemeTokens.colors
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("section_pill_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
        items(HomeSection.entries, key = { it.name }) { section ->
            val selected = section == activeSection
            Surface(
                onClick = { onSelectSection(section) },
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .testTag("section_pill_${section.name.lowercase()}"),
                shape = CircleShape,
                color = if (selected) colors.activePillBg else colors.surface,
                border = if (selected) null else BorderStroke(1.dp, colors.line)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = sectionIcon(section),
                        contentDescription = null,
                        tint = if (selected) colors.activePillText else colors.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = section.label,
                        color = if (selected) colors.activePillText else colors.text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun FgFloatingBottomDock(
    activeTab: MainDockTab,
    onSelectTab: (MainDockTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FgThemeTokens.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .testTag("bottom_dock"),
            shape = RoundedCornerShape(26.dp),
            color = colors.dockBg,
            border = BorderStroke(1.dp, colors.lineStrong),
            shadowElevation = 14.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MainDockTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) colors.surface3 else Color.Transparent)
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 5.dp)
                            .testTag("dock_tab_${tab.route}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (tab == MainDockTab.AI) {
                                FgAiLogo(
                                    size = 22.dp,
                                    selected = selected
                                )
                            } else {
                                val icon = when (tab) {
                                    MainDockTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
                                    MainDockTab.SEARCH -> Icons.Rounded.Search
                                    MainDockTab.AI -> FgIcons.AutoAwesome
                                    MainDockTab.FAVORITES -> if (selected) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder
                                    MainDockTab.ACCOUNT -> if (selected) Icons.Rounded.Person else Icons.Outlined.Person
                                    MainDockTab.PLUS -> FgIcons.AutoAwesome
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = tab.label,
                                    tint = if (selected) colors.accent else colors.textMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tab.label,
                                color = if (selected) colors.accent else colors.textMuted,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FgAiLogo(
    size: Dp = 24.dp,
    selected: Boolean = true,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = FgThemeTokens.colors
    val cornerRadius = size * 0.28f
    val borderColor = if (selected) colors.accent else colors.lineStrong
    val borderWidth = if (selected) {
        if (size >= 30.dp) 1.8.dp else 1.4.dp
    } else {
        1.dp
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color(0xFFF3F6FE))
            .border(
                width = borderWidth,
                color = borderColor,
                shape = RoundedCornerShape(cornerRadius)
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_fg_ai_photo),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.24f
                    scaleY = 1.24f
                }
        )
    }
}

@Composable
fun TeamCrest(
    url: String,
    name: String,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val colors = FgThemeTokens.colors
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(32) }
    val safeUrl = remember(url) { HttpClientProvider.normalizeHttps(url) }
    var loadFailed by remember(safeUrl) { mutableStateOf(false) }
    var loadSuccess by remember(safeUrl) { mutableStateOf(false) }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (safeUrl.isBlank() || loadFailed || !loadSuccess) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(colors.surface3)
                    .border(1.dp, colors.line, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = name.take(2).uppercase(),
                    color = colors.textMuted,
                    fontSize = (size.value * 0.36f).sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (safeUrl.isNotBlank() && !loadFailed) {
            val request = remember(safeUrl, px, context) {
                ImageRequest.Builder(context)
                    .data(safeUrl)
                    .size(px)
                    .bitmapConfig(Bitmap.Config.RGB_565)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = stringResource(id = R.string.cd_team_crest) + ": $name",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                contentScale = ContentScale.Fit,
                onSuccess = { loadSuccess = true },
                onError = { loadFailed = true }
            )
        }
    }
}

@Composable
fun MatchScoreCard(
    event: MatchEvent,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showLeagueBadge: Boolean = false
) {
    val colors = FgThemeTokens.colors
    val isLive = event.state == MatchState.LIVE
    val showScores = event.state == MatchState.LIVE || event.state == MatchState.POST

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("match_card_${event.id}"),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isLive) colors.live.copy(alpha = 0.5f) else colors.line
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    if (isLive) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.live)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    val topLabel = if (showLeagueBadge) {
                        val compShort = Competitions.get(event.leagueId).shortName
                        "$compShort · ${FormatUtils.formatMatchTopLabel(event)}"
                    } else {
                        FormatUtils.formatMatchTopLabel(event)
                    }
                    Text(
                        text = topLabel,
                        color = if (isLive) colors.live else colors.textFaint,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isLive) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val rightMeta = event.venue.ifBlank { event.note }.ifBlank { event.round }
                if (rightMeta.isNotBlank()) {
                    Text(
                        text = rightMeta,
                        color = colors.textFaint,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            CompetitorRow(
                competitor = event.home,
                showScore = showScores,
                isLive = isLive
            )
            Spacer(modifier = Modifier.height(8.dp))
            CompetitorRow(
                competitor = event.away,
                showScore = showScores,
                isLive = isLive
            )

            if (event.state == MatchState.POST && event.statusDetail.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = event.statusDetail,
                    color = colors.textFaint,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun CompetitorRow(
    competitor: MatchCompetitor,
    showScore: Boolean,
    isLive: Boolean
) {
    val colors = FgThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TeamCrest(url = competitor.logo, name = competitor.name, size = 22.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = competitor.name,
            color = if (competitor.winner || !showScore) colors.text else colors.textMuted,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (competitor.winner || !showScore) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (showScore && competitor.score.isNotBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = competitor.score,
                color = when {
                    isLive -> colors.live
                    competitor.winner -> colors.accent
                    else -> colors.text
                },
                fontFamily = BarlowCondensedFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        }
    }
}

@Composable
fun CompetitionPickerDialog(
    activeLeagueId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FgThemeTokens.colors
    var filter by remember { mutableStateOf("") }
    val q = filter.trim().lowercase()

    val filtered = remember(q) {
        if (q.isBlank()) {
            Competitions.SELECTABLE
        } else {
            Competitions.SELECTABLE.filter { comp ->
                val matchesSelf = comp.name.lowercase().contains(q) ||
                    comp.shortName.lowercase().contains(q) ||
                    comp.code.lowercase().contains(q)
                val matchesChild = comp.id == "esp.1" && Competitions.childrenOf("esp.1").any { child ->
                    child.name.lowercase().contains(q) ||
                        child.shortName.lowercase().contains(q) ||
                        child.code.lowercase().contains(q)
                }
                matchesSelf || matchesChild
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .testTag("competition_picker_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.lineStrong)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.choose_competition),
                        color = colors.text,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_competition_picker")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(id = R.string.cd_close),
                            tint = colors.textMuted
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = {
                        Text(
                            stringResource(id = R.string.search_competition_hint),
                            color = colors.textFaint
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textMuted)
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("competition_search_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.lineStrong,
                        focusedTextColor = colors.text,
                        unfocusedTextColor = colors.text,
                        focusedContainerColor = colors.surface2,
                        unfocusedContainerColor = colors.surface2
                    )
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.id }) { comp ->
                        val selected = comp.id == Competitions.normalizeSelectableId(activeLeagueId)
                        Surface(
                            onClick = { onSelect(comp.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pick_league_${comp.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) colors.surface3 else colors.surface2,
                            border = BorderStroke(
                                1.dp,
                                if (selected) colors.accent else colors.line
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CompetitionLogo(
                                    competition = comp,
                                    size = 32.dp,
                                    selected = selected
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = comp.name,
                                        color = colors.text,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    if (comp.id == "esp.1") {
                                        Text(
                                            text = "Incluye Hypermotion · 1ª RFEF · 2ª RFEF",
                                            color = colors.textFaint,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    } else if (comp.isNational) {
                                        Text(
                                            text = "Selecciones",
                                            color = colors.accent,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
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

@Composable
fun LoadingCard(message: String = stringResource(id = R.string.loading)) {
    val colors = FgThemeTokens.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = colors.accent,
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(text = message, color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun EmptyOrErrorCard(
    message: String,
    onRetry: (() -> Unit)? = null
) {
    val colors = FgThemeTokens.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.line)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(text = message, color = colors.textMuted, style = MaterialTheme.typography.bodyMedium)
            if (onRetry != null) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRetry,
                    border = BorderStroke(1.dp, colors.accent),
                    modifier = Modifier.testTag("retry_button")
                ) {
                    Text(stringResource(id = R.string.retry), color = colors.accent)
                }
            }
        }
    }
}

@Composable
fun rememberVoiceToTextLauncher(
    promptText: String = stringResource(id = R.string.ai_voice_prompt),
    onTranscribed: (String) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val currentOnTranscribed by rememberUpdatedState(onTranscribed)
    val unavailableMessage = stringResource(id = R.string.voice_not_available)

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                currentOnTranscribed(spoken)
            }
        }
    }

    return remember(context, promptText, unavailableMessage) {
        {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es-ES")
                putExtra(RecognizerIntent.EXTRA_PROMPT, promptText)
            }
            try {
                speechLauncher.launch(intent)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, unavailableMessage, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
