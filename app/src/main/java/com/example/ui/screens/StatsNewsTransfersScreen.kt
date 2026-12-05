package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.*
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.EspnService
import com.example.data.remote.HttpClientProvider
import com.example.ui.components.*
import com.example.ui.theme.BarlowCondensedFontFamily
import com.example.ui.theme.FgThemeTokens

@Composable
fun StatsScreen(
    activeCompetition: CompetitionInfo,
    leadersState: UiState<LeagueLeaders>,
    standingsState: UiState<StandingsResult>,
    onRefresh: () -> Unit,
    onPlayerClick: (LeaderEntry) -> Unit,
    bottomContentPadding: Dp = 96.dp
) {
    val colors = FgThemeTokens.colors
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Goleadores, 1 = Asistentes, 2 = Goles equipo

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("stats_screen"),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "stats_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Estadísticas · ${activeCompetition.shortName}",
                    color = colors.text,
                    style = MaterialTheme.typography.headlineSmall
                )
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("stats_refresh_button")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar estadísticas", tint = colors.textMuted)
                }
            }
        }

        item(key = "stats_tabs") {
            val tabs = listOf("Pichichi", "Asistentes", "Goles club")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tabs.indices.toList(), key = { it }) { idx ->
                    val selected = idx == selectedTab
                    Surface(
                        onClick = { selectedTab = idx },
                        modifier = Modifier.testTag("stats_tab_$idx"),
                        shape = CircleShape,
                        color = if (selected) colors.activePillBg else colors.surface,
                        border = if (selected) null else BorderStroke(1.dp, colors.line)
                    ) {
                        Text(
                            text = tabs[idx],
                            color = if (selected) colors.activePillText else colors.text,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                        )
                    }
                }
            }
        }

        if (selectedTab < 2) {
            when (leadersState) {
                is UiState.Loading -> {
                    item(key = "leaders_loading") { LoadingCard() }
                }
                is UiState.Error -> {
                    item(key = "leaders_error") { EmptyOrErrorCard(leadersState.message, onRetry = onRefresh) }
                }
                is UiState.Success -> {
                    val list = if (selectedTab == 0) leadersState.data.scorers else leadersState.data.assisters
                    if (list.isEmpty()) {
                        item(key = "leaders_empty") {
                            EmptyOrErrorCard("Sin líderes publicados para esta competición.", onRetry = onRefresh)
                        }
                    } else {
                        itemsIndexed(list, key = { idx, leader -> "${selectedTab}_${leader.id}_$idx" }) { index, leader ->
                            Surface(
                                onClick = { onPlayerClick(leader) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("leader_row_${leader.id}"),
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.line)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        color = if (index < 3) colors.accent else colors.textFaint,
                                        fontFamily = BarlowCondensedFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 18.sp,
                                        modifier = Modifier.width(24.dp)
                                    )
                                    PlayerAvatar(
                                        url = leader.photoUrl.ifBlank { EspnService.espnPlayerPhoto(leader.id) },
                                        name = leader.name,
                                        size = 38.dp,
                                        fallbackUrls = listOf(
                                            leader.fallbackPhotoUrl,
                                            EspnService.espnPlayerPhoto(leader.id)
                                        )
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = leader.name,
                                            color = colors.text,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (leader.logo.isNotBlank()) {
                                                TeamCrest(url = leader.logo, name = leader.team, size = 14.dp)
                                                Spacer(modifier = Modifier.width(5.dp))
                                            }
                                            Text(
                                                text = buildString {
                                                    append(leader.team)
                                                    leader.games?.let { append(" · $it PJ") }
                                                },
                                                color = colors.textMuted,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Text(
                                        text = leader.value.toInt().toString(),
                                        color = colors.accent,
                                        fontFamily = BarlowCondensedFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 22.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            when (standingsState) {
                is UiState.Loading -> {
                    item(key = "club_goals_loading") { LoadingCard() }
                }
                is UiState.Error -> {
                    item(key = "club_goals_error") { EmptyOrErrorCard(standingsState.message, onRetry = onRefresh) }
                }
                is UiState.Success -> {
                    item(key = "club_goals_card") {
                        val topTeams = standingsState.data.rows.take(10)
                        val maxGoals = (topTeams.maxOfOrNull { maxOf(it.gf, it.ga) } ?: 1).coerceAtLeast(1)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.line)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Balance Goles a Favor (GF) vs En Contra (GC)",
                                    color = colors.text,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                topTeams.forEach { row ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = row.shortName,
                                                color = colors.text,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${row.gf} GF · ${row.ga} GC",
                                                color = colors.textMuted,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .weight((row.gf.toFloat() / maxGoals).coerceIn(0.05f, 1f))
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(colors.live)
                                            )
                                            Spacer(modifier = Modifier.weight((1f - row.gf.toFloat() / maxGoals).coerceAtLeast(0.001f)))
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .weight((row.ga.toFloat() / maxGoals).coerceIn(0.05f, 1f))
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(3.dp))
                                                    .background(colors.danger)
                                            )
                                            Spacer(modifier = Modifier.weight((1f - row.ga.toFloat() / maxGoals).coerceAtLeast(0.001f)))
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
fun NewsScreen(
    activeCompetition: CompetitionInfo,
    newsState: UiState<List<NewsArticle>>,
    savedNewsIds: Set<String>,
    newsLanguage: String,
    onSelectLanguage: (String) -> Unit,
    onRefresh: () -> Unit,
    onToggleSave: (NewsArticle) -> Unit,
    bottomContentPadding: Dp = 96.dp
) {
    val colors = FgThemeTokens.colors
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("news_screen"),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "news_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Noticias · ${activeCompetition.shortName}",
                    color = colors.text,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = newsLanguage != "en",
                        onClick = { onSelectLanguage("es") },
                        modifier = Modifier.testTag("news_lang_es"),
                        label = { Text("ES", fontWeight = FontWeight.Bold) }
                    )
                    FilterChip(
                        selected = newsLanguage == "en",
                        onClick = { onSelectLanguage("en") },
                        modifier = Modifier.testTag("news_lang_en"),
                        label = { Text("EN", fontWeight = FontWeight.Bold) }
                    )
                    IconButton(onClick = onRefresh, modifier = Modifier.testTag("news_refresh_button")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar noticias", tint = colors.textMuted)
                    }
                }
            }
        }

        when (newsState) {
            is UiState.Loading -> {
                item(key = "news_loading") { LoadingCard() }
            }
            is UiState.Error -> {
                item(key = "news_error") { EmptyOrErrorCard(newsState.message, onRetry = onRefresh) }
            }
            is UiState.Success -> {
                val list = newsState.data
                if (list.isEmpty()) {
                    item(key = "news_empty") {
                        EmptyOrErrorCard("No hay noticias recientes disponibles.", onRetry = onRefresh)
                    }
                } else {
                    items(list, key = { it.id }) { article ->
                        val isSaved = article.id in savedNewsIds ||
                            CloudSyncRepository.sanitizeId(article.id) in savedNewsIds
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (article.articleUrl.startsWith("http")) {
                                        runCatching { uriHandler.openUri(article.articleUrl) }
                                    }
                                }
                                .testTag("news_card_${article.id}"),
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.line)
                        ) {
                            Column {
                                val safeImgUrl = remember(article.imageUrl) {
                                    HttpClientProvider.normalizeHttps(article.imageUrl)
                                }
                                if (safeImgUrl.isNotBlank()) {
                                    val bannerRequest = remember(safeImgUrl, context) {
                                        ImageRequest.Builder(context)
                                            .data(safeImgUrl)
                                            .size(640, 340)
                                            .bitmapConfig(Bitmap.Config.RGB_565)
                                            .crossfade(false)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = bannerRequest,
                                        contentDescription = article.title,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(170.dp)
                                            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${article.byline} · ${FormatUtils.formatRelativeDate(article.dateIso)}",
                                            color = colors.accent,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        IconButton(
                                            onClick = { onToggleSave(article) },
                                            modifier = Modifier.size(36.dp).testTag("save_news_${article.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (isSaved) FgIcons.Bookmark else FgIcons.BookmarkBorder,
                                                contentDescription = "Guardar noticia",
                                                tint = if (isSaved) colors.warn else colors.textMuted
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = article.title,
                                        color = colors.text,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (article.description.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = article.description,
                                            color = colors.textMuted,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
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
fun TransfersScreen(
    activeCompetition: CompetitionInfo,
    transfersState: UiState<List<TransferItem>>,
    userRumours: List<TransferItem>,
    onRefresh: () -> Unit,
    onSubmitRumour: (title: String, desc: String, status: TransferStatus) -> Unit,
    onDeleteRumour: (String) -> Unit,
    bottomContentPadding: Dp = 96.dp
) {
    val colors = FgThemeTokens.colors
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var filterStatus by remember { mutableStateOf<TransferStatus?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val combined = remember(transfersState, userRumours, filterStatus) {
        when (transfersState) {
            is UiState.Success -> userRumours + transfersState.data
            else -> userRumours
        }.filter { filterStatus == null || it.status == filterStatus }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("transfers_screen"),
        contentPadding = PaddingValues(bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "transfers_banner") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TRANSFER ZONE",
                            color = colors.accent,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Mercado de fichajes · ${activeCompetition.shortName}",
                            color = colors.text,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    FilledTonalButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("add_rumour_button"),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.accent,
                            contentColor = androidx.compose.ui.graphics.Color.White
                        )
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Aportar")
                    }
                }
            }
        }

        item(key = "transfers_filters") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "all") {
                    val selected = filterStatus == null
                    FilterChip(
                        selected = selected,
                        onClick = { filterStatus = null },
                        label = { Text("Todos") }
                    )
                }
                items(TransferStatus.entries, key = { it.name }) { status ->
                    val selected = filterStatus == status
                    FilterChip(
                        selected = selected,
                        onClick = { filterStatus = if (selected) null else status },
                        label = { Text(status.label) }
                    )
                }
            }
        }

        if (transfersState is UiState.Loading && combined.isEmpty()) {
            item(key = "transfers_loading") { LoadingCard() }
        } else if (transfersState is UiState.Error && combined.isEmpty()) {
            item(key = "transfers_error") { EmptyOrErrorCard(transfersState.message, onRetry = onRefresh) }
        } else if (combined.isEmpty()) {
            item(key = "transfers_empty") { EmptyOrErrorCard("No hay movimientos para este filtro.", onRetry = onRefresh) }
        } else {
            items(combined, key = { it.id }) { item ->
                val badgeColor = when (item.status) {
                    TransferStatus.CONFIRMED -> colors.live
                    TransferStatus.RUMOUR -> colors.warn
                    TransferStatus.SCOUTING -> colors.blue
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transfer_card_${item.id}"),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.line)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = badgeColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = item.status.label.uppercase(),
                                    color = badgeColor,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "${item.title}\n${item.description}\n— Vía FGFootBall")
                                        }
                                        context.startActivity(Intent.createChooser(share, "Compartir fichaje"))
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Compartir", tint = colors.textMuted, modifier = Modifier.size(18.dp))
                                }
                                if (item.isUserSubmitted) {
                                    IconButton(
                                        onClick = { onDeleteRumour(item.id) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(FgIcons.DeleteOutline, contentDescription = "Borrar", tint = colors.danger, modifier = Modifier.size(18.dp))
                                    }
                                } else if (item.url.startsWith("http")) {
                                    IconButton(
                                        onClick = { runCatching { uriHandler.openUri(item.url) } },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(FgIcons.OpenInNew, contentDescription = "Abrir noticia", tint = colors.accent, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                        Text(
                            text = item.title,
                            color = colors.text,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (item.description.isNotBlank()) {
                            Text(
                                text = item.description,
                                color = colors.textMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = "${item.source} · ${FormatUtils.formatRelativeDate(item.dateIso)}",
                            color = colors.textFaint,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var status by remember { mutableStateOf(TransferStatus.RUMOUR) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = colors.surface,
            title = { Text("Aportar movimiento o rumor", color = colors.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Titular (ej. Jugador → Club)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("rumour_title_input")
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Detalles") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("rumour_desc_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TransferStatus.entries.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.label, maxLines = 1) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (title.isNotBlank()) {
                            onSubmitRumour(title, desc, status)
                            showAddDialog = false
                        }
                    },
                    modifier = Modifier.testTag("submit_rumour_confirm")
                ) {
                    Text("Publicar", color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancelar", color = colors.textMuted)
                }
            }
        )
    }
}
