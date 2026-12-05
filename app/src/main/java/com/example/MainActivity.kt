package com.example

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.Coil
import coil.ImageLoaderFactory
import com.example.data.model.*
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.HttpClientProvider
import com.example.data.repository.FootballRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.components.*
import com.example.ui.modals.MatchDetailDialog
import com.example.ui.modals.TeamDetailDialog
import com.example.ui.screens.*
import com.example.ui.theme.FGFootBallTheme
import com.example.ui.theme.FgThemeTokens
import com.example.ui.theme.fgAmbientBackground
import com.example.ui.viewmodel.DetailViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.data.local.LocalEmailAccount
import com.example.data.local.LocalEmailAuthRepository
import com.example.data.local.PreferencesRepository
import com.example.security.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        Coil.setImageLoader(
            ImageLoaderFactory {
                HttpClientProvider.buildCoilImageLoader(applicationContext)
            }
        )
        setContent {
            FGFootBallAppEntry()
        }
    }
}

@Composable
private fun FGFootBallAppEntry() {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { PreferencesRepository(context.applicationContext) }
    val localAuthRepo = remember(context) { LocalEmailAuthRepository.getInstance(context.applicationContext) }
    val devModeState by prefs.developerMode.collectAsStateWithLifecycle(initialValue = null)
    val localAccount by localAuthRepo.activeAccount.collectAsStateWithLifecycle()
    val localInitialized by localAuthRepo.initialized.collectAsStateWithLifecycle()
    var systemBarDark by remember { mutableStateOf(true) }

    LaunchedEffect(activity, systemBarDark) {
        val style = if (systemBarDark) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        }
        activity?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    LaunchedEffect(localAuthRepo) {
        localAuthRepo.ensureLoaded()
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val isDevMode = devModeState
    if ((!localInitialized || isDevMode == null) && user == null) {
        FGFootBallTheme(themeMode = ThemeMode.DARK) {
            Box(
                modifier = Modifier.fillMaxSize().fgAmbientBackground(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = FgThemeTokens.colors.accent)
            }
        }
    } else if (user == null && localAccount == null && isDevMode != true) {
        LaunchedEffect(Unit) { systemBarDark = true }
        FGFootBallTheme(themeMode = ThemeMode.DARK) {
            AuthScreen(
                localAuthRepo = localAuthRepo,
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                },
                onLocalEmailSuccess = { acc ->
                    scope.launch {
                        prefs.updateProfile(acc.name, "@${acc.username}")
                    }
                },
                onDevModeSuccess = {
                    scope.launch { prefs.setDeveloperMode(true) }
                }
            )
        }
    } else {
        val devActive = user == null && localAccount == null && isDevMode == true
        val uid = user?.uid
            ?: localAccount?.let { "local_${it.email.hashCode().toUInt()}" }
            ?: "dev_4526"
        key(uid) {
            AuthenticatedFGFootBallSession(
                currentUserId = uid,
                currentUser = user,
                localAccount = if (user == null) localAccount else null,
                isDeveloperMode = devActive,
                onSystemBarDarkChange = { systemBarDark = it },
                onExitDevMode = {
                    scope.launch { prefs.setDeveloperMode(false) }
                },
                onLogoutLocalEmail = {
                    scope.launch { localAuthRepo.logout() }
                },
                onDeleteLocalAccount = {
                    scope.launch { localAuthRepo.deleteActiveAccount() }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedFGFootBallSession(
    currentUserId: String,
    currentUser: FirebaseUser?,
    localAccount: LocalEmailAccount?,
    isDeveloperMode: Boolean,
    onSystemBarDarkChange: (Boolean) -> Unit,
    onExitDevMode: () -> Unit,
    onLogoutLocalEmail: () -> Unit,
    onDeleteLocalAccount: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val mainVm: MainViewModel = viewModel(
        key = "main_${currentUserId}_$isDeveloperMode",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repository = FootballRepository.getInstance(app)
                val cloudSync = CloudSyncRepository(db)
                MainViewModel(
                    repository = repository,
                    cloudSync = cloudSync,
                    currentUserId = currentUserId,
                    currentUser = currentUser,
                    isDeveloperMode = isDeveloperMode
                )
            }
        }
    )

    val detailVm: DetailViewModel = viewModel(
        key = "detail_${currentUserId}_$isDeveloperMode",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                DetailViewModel(repository = FootballRepository.getInstance(app))
            }
        }
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, mainVm) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mainVm.setForegroundActive(true)
                Lifecycle.Event.ON_PAUSE -> mainVm.setForegroundActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val settings by mainVm.settings.collectAsStateWithLifecycle()
    val isDark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    LaunchedEffect(isDark) {
        onSystemBarDarkChange(isDark)
    }

    FGFootBallTheme(
        themeMode = settings.themeMode,
        themeColor = settings.themeColor
    ) {
        val isLocalEmail = currentUser == null && localAccount != null && !isDeveloperMode
        FGFootBallRoot(
            mainVm = mainVm,
            detailVm = detailVm,
            userEmail = currentUser?.email ?: localAccount?.email,
            googlePhotoUrl = currentUser?.photoUrl?.toString(),
            isDeveloperMode = isDeveloperMode,
            isLocalEmailAccount = isLocalEmail,
            onSignOut = {
                when {
                    isDeveloperMode -> onExitDevMode()
                    isLocalEmail -> onLogoutLocalEmail()
                    else -> signOut(credentialManager = credentialManager, scope = scope)
                }
            },
            onDeleteLocalAccount = if (isLocalEmail) onDeleteLocalAccount else null
        )
    }
}

@Composable
private fun FGFootBallRoot(
    mainVm: MainViewModel,
    detailVm: DetailViewModel,
    userEmail: String?,
    googlePhotoUrl: String?,
    isDeveloperMode: Boolean,
    isLocalEmailAccount: Boolean,
    onSignOut: () -> Unit,
    onDeleteLocalAccount: (() -> Unit)?
) {
    val colors = FgThemeTokens.colors
    val context = LocalContext.current

    val activeDockTab by mainVm.activeDockTab.collectAsStateWithLifecycle()
    val activeHomeSection by mainVm.activeHomeSection.collectAsStateWithLifecycle()
    val activeLeagueId by mainVm.activeLeagueId.collectAsStateWithLifecycle()
    val showCompetitionPicker by mainVm.showCompetitionPicker.collectAsStateWithLifecycle()
    val goalBanner by mainVm.goalBanner.collectAsStateWithLifecycle()

    var selectedYouthClub by remember { mutableStateOf<YouthClub?>(null) }

    LaunchedEffect(mainVm, detailVm) {
        mainVm.youthClubsState.collect { clubs ->
            detailVm.syncYouthClubsToCatalog(clubs)
        }
    }

    val activeCompetition = remember(activeLeagueId) { Competitions.get(activeLeagueId) }

    LaunchedEffect(goalBanner) {
        val msg = goalBanner ?: return@LaunchedEffect
        maybePostGoalNotification(context, msg)
        delay(5500L)
        mainVm.dismissGoalBanner()
    }

    BackHandler(
        enabled = activeDockTab != MainDockTab.HOME || activeHomeSection != HomeSection.INICIO
    ) {
        if (activeDockTab != MainDockTab.HOME) {
            mainVm.selectDockTab(MainDockTab.HOME)
        } else if (activeHomeSection != HomeSection.INICIO) {
            mainVm.selectHomeSection(HomeSection.INICIO)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .fgAmbientBackground()
    ) {
        val isExpandedWidth = maxWidth >= 840.dp
        val isMediumWidth = maxWidth >= 600.dp
        val bottomContentPadding = if (isExpandedWidth) 24.dp else 96.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isExpandedWidth) {
                NavigationRail(
                    containerColor = colors.surface.copy(alpha = 0.92f),
                    contentColor = colors.text,
                    modifier = Modifier.statusBarsPadding().navigationBarsPadding()
                ) {
                    Spacer(modifier = Modifier.height(16.dp))
                    MainDockTab.entries.forEach { tab ->
                        val selected = tab == activeDockTab
                        val icon = when (tab) {
                            MainDockTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
                            MainDockTab.SEARCH -> Icons.Rounded.Search
                            MainDockTab.AI -> FgIcons.AutoAwesome
                            MainDockTab.FAVORITES -> if (selected) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder
                            MainDockTab.ACCOUNT -> if (selected) Icons.Rounded.Person else Icons.Outlined.Person
                            MainDockTab.PLUS -> FgIcons.AutoAwesome
                        }
                        NavigationRailItem(
                            selected = selected,
                            onClick = { mainVm.selectDockTab(tab) },
                            icon = {
                                if (tab == MainDockTab.AI) {
                                    FgAiLogo(size = 24.dp, selected = selected)
                                } else {
                                    Icon(icon, contentDescription = tab.label)
                                }
                            },
                            label = { Text(tab.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = colors.accent,
                                selectedTextColor = colors.accent,
                                unselectedIconColor = colors.textMuted,
                                unselectedTextColor = colors.textMuted,
                                indicatorColor = colors.surface3
                            )
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp)
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FgTopHeaderBar(
                        activeCompetition = activeCompetition,
                        onLogoClick = {
                            mainVm.selectDockTab(MainDockTab.HOME)
                            mainVm.selectHomeSection(HomeSection.INICIO)
                        },
                        onCompetitionClick = { mainVm.openCompetitionPicker(true) }
                    )

                    if (activeDockTab == MainDockTab.HOME) {
                        FgSectionPillStrip(
                            activeSection = activeHomeSection,
                            onSelectSection = { mainVm.selectHomeSection(it) }
                        )
                    }

                    AnimatedVisibility(visible = goalBanner != null) {
                        goalBanner?.let { msg ->
                            Surface(
                                onClick = { mainVm.dismissGoalBanner() },
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surface3,
                                border = BorderStroke(1.dp, colors.live)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(FgIcons.SportsSoccer, contentDescription = null, tint = colors.live)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = msg,
                                        color = colors.text,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        when (activeDockTab) {
                            MainDockTab.HOME -> when (activeHomeSection) {
                                HomeSection.INICIO -> HomeTabRoute(
                                    mainVm = mainVm,
                                    detailVm = detailVm,
                                    activeCompetition = activeCompetition,
                                    isWideLayout = isMediumWidth,
                                    bottomContentPadding = bottomContentPadding
                                )
                                HomeSection.RESULTADOS -> ResultsTabRoute(
                                    mainVm = mainVm,
                                    detailVm = detailVm,
                                    activeCompetition = activeCompetition,
                                    bottomContentPadding = bottomContentPadding
                                )
                                HomeSection.CLASIFICACION -> StandingsTabRoute(
                                    mainVm = mainVm,
                                    detailVm = detailVm,
                                    activeCompetition = activeCompetition,
                                    bottomContentPadding = bottomContentPadding
                                )
                                HomeSection.SELECCIONES -> NationalTabRoute(
                                    mainVm = mainVm,
                                    detailVm = detailVm,
                                    isWideLayout = isMediumWidth,
                                    bottomContentPadding = bottomContentPadding
                                )
                                HomeSection.ESTADISTICAS -> StatsTabRoute(
                                    mainVm = mainVm,
                                    detailVm = detailVm,
                                    activeCompetition = activeCompetition,
                                    bottomContentPadding = bottomContentPadding
                                )
                                HomeSection.NOTICIAS -> NewsTabRoute(
                                    mainVm = mainVm,
                                    activeCompetition = activeCompetition,
                                    bottomContentPadding = bottomContentPadding
                                )
                                HomeSection.FICHAJES -> TransfersTabRoute(
                                    mainVm = mainVm,
                                    activeCompetition = activeCompetition,
                                    bottomContentPadding = bottomContentPadding
                                )
                                HomeSection.FUTBOL_BASE -> YouthTabRoute(
                                    mainVm = mainVm,
                                    detailVm = detailVm,
                                    onOpenClubDetail = { selectedYouthClub = it },
                                    bottomContentPadding = bottomContentPadding
                                )
                            }

                            MainDockTab.SEARCH -> SearchTabRoute(
                                mainVm = mainVm,
                                detailVm = detailVm,
                                activeLeagueId = activeLeagueId,
                                onOpenYouthClub = { selectedYouthClub = it },
                                bottomContentPadding = bottomContentPadding
                            )

                            MainDockTab.AI -> AiTabRoute(
                                mainVm = mainVm,
                                detailVm = detailVm,
                                activeCompetition = activeCompetition,
                                activeLeagueId = activeLeagueId,
                                onOpenYouthClub = { selectedYouthClub = it },
                                bottomContentPadding = bottomContentPadding
                            )

                            MainDockTab.FAVORITES -> FavoritesTabRoute(
                                mainVm = mainVm,
                                detailVm = detailVm,
                                bottomContentPadding = bottomContentPadding
                            )

                            MainDockTab.ACCOUNT -> AccountTabRoute(
                                mainVm = mainVm,
                                userEmail = userEmail,
                                googlePhotoUrl = googlePhotoUrl,
                                isDeveloperMode = isDeveloperMode,
                                isLocalEmailAccount = isLocalEmailAccount,
                                onSignOut = onSignOut,
                                onDeleteLocalAccount = onDeleteLocalAccount,
                                bottomContentPadding = bottomContentPadding
                            )

                            MainDockTab.PLUS -> PlusTabRoute(
                                mainVm = mainVm,
                                detailVm = detailVm,
                                activeCompetition = activeCompetition,
                                activeLeagueId = activeLeagueId,
                                bottomContentPadding = bottomContentPadding
                            )
                        }
                    }
                }

                if (!isExpandedWidth) {
                    FgFloatingBottomDock(
                        activeTab = activeDockTab,
                        onSelectTab = { mainVm.selectDockTab(it) },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }

    if (showCompetitionPicker) {
        CompetitionPickerDialog(
            activeLeagueId = activeLeagueId,
            onSelect = { mainVm.selectLeague(it) },
            onDismiss = { mainVm.openCompetitionPicker(false) }
        )
    }

    FGFootBallModalsHost(
        mainVm = mainVm,
        detailVm = detailVm,
        activeLeagueId = activeLeagueId,
        selectedYouthClub = selectedYouthClub,
        onSelectYouthClub = { selectedYouthClub = it }
    )
}

@Composable
private fun HomeTabRoute(
    mainVm: MainViewModel,
    detailVm: DetailViewModel,
    activeCompetition: CompetitionInfo,
    isWideLayout: Boolean,
    bottomContentPadding: Dp
) {
    val homeEventsState by mainVm.homeEventsState.collectAsStateWithLifecycle()
    val homeIsFallback by mainVm.homeIsFallback.collectAsStateWithLifecycle()
    HomeScreen(
        activeCompetition = activeCompetition,
        eventsState = homeEventsState,
        isFallback = homeIsFallback,
        isWideLayout = isWideLayout,
        onRetry = { mainVm.refreshHome() },
        onMatchClick = { detailVm.openMatch(it) },
        onSelectSection = { mainVm.selectHomeSection(it) },
        onOpenSearch = { mainVm.selectDockTab(MainDockTab.SEARCH) },
        onOpenPlus = { mainVm.selectDockTab(MainDockTab.PLUS) },
        bottomContentPadding = bottomContentPadding
    )
}

@Composable
private fun ResultsTabRoute(
    mainVm: MainViewModel,
    detailVm: DetailViewModel,
    activeCompetition: CompetitionInfo,
    bottomContentPadding: Dp
) {
    val resultsDateYmd by mainVm.resultsDateYmd.collectAsStateWithLifecycle()
    val resultsFilter by mainVm.resultsFilter.collectAsStateWithLifecycle()
    val resultsState by mainVm.resultsState.collectAsStateWithLifecycle()
    val favoriteTeams by mainVm.favoriteTeams.collectAsStateWithLifecycle()
    val favoriteTeamIds = remember(favoriteTeams) { favoriteTeams.map { it.id }.toSet() }
    ResultsScreen(
        activeCompetition = activeCompetition,
        selectedDateYmd = resultsDateYmd,
        activeFilter = resultsFilter,
        resultsState = resultsState,
        favoriteTeamIds = favoriteTeamIds,
        onSelectDate = { mainVm.setResultsDate(it) },
        onSelectFilter = { mainVm.setResultsFilter(it) },
        onRefresh = { mainVm.refreshResults() },
        onMatchClick = { detailVm.openMatch(it) },
        bottomContentPadding = bottomContentPadding
    )
}

@Composable
private fun StandingsTabRoute(
    mainVm: MainViewModel,
    detailVm: DetailViewModel,
    activeCompetition: CompetitionInfo,
    bottomContentPadding: Dp
) {
    val standingsState by mainVm.standingsState.collectAsStateWithLifecycle()
    val seasonGames by mainVm.seasonGamesState.collectAsStateWithLifecycle()
    val hypermotionStandingsState by mainVm.hypermotionStandingsState.collectAsStateWithLifecycle()
    val hypermotionSeasonGames by mainVm.hypermotionSeasonGamesState.collectAsStateWithLifecycle()
    val rfef1Group by mainVm.rfef1Group.collectAsStateWithLifecycle()
    val rfef1BundleState by mainVm.rfef1BundleState.collectAsStateWithLifecycle()
    val rfef2Group by mainVm.rfef2Group.collectAsStateWithLifecycle()
    val rfef2BundleState by mainVm.rfef2BundleState.collectAsStateWithLifecycle()
    StandingsScreen(
        activeCompetition = activeCompetition,
        standingsState = standingsState,
        seasonGames = seasonGames,
        hypermotionStandingsState = hypermotionStandingsState,
        hypermotionSeasonGames = hypermotionSeasonGames,
        rfef1Group = rfef1Group,
        rfef1BundleState = rfef1BundleState,
        rfef2Group = rfef2Group,
        rfef2BundleState = rfef2BundleState,
        onRefresh = { mainVm.refreshStandings() },
        onRefreshHypermotion = { mainVm.refreshHypermotionStandings() },
        onSelectRfef1Group = { mainVm.selectRfef1Group(it) },
        onRefreshRfef1 = { mainVm.refreshRfef1(force = true) },
        onSelectRfef2Group = { mainVm.selectRfef2Group(it) },
        onRefreshRfef2 = { mainVm.refreshRfef2(force = true) },
        onEnsureHypermotion = { mainVm.ensureHypermotionLoaded() },
        onEnsureRfef1 = { mainVm.ensureRfef1Loaded() },
        onEnsureRfef2 = { mainVm.ensureRfef2Loaded() },
        onTeamClick = { id, name, lg -> detailVm.openTeam(id, name, lg) },
        onMatchClick = { detailVm.openMatch(it) },
        bottomContentPadding = bottomContentPadding
    )
}

@Composable
private fun NationalTabRoute(
    mainVm: MainViewModel,
    detailVm: DetailViewModel,
    isWideLayout: Boolean,
    bottomContentPadding: Dp
) {
    val selectedNationalLeagueId by mainVm.selectedNationalLeagueId.collectAsStateWithLifecycle()
    val nationalTeamsState by mainVm.nationalTeamsState.collectAsStateWithLifecycle()
    val nationalMatchesState by mainVm.nationalMatchesState.collectAsStateWithLifecycle()
    NationalTeamsScreen(
        selectedNationalLeagueId = selectedNationalLeagueId,
        teamsState = nationalTeamsState,
        matchesState = nationalMatchesState,
        isWideLayout = isWideLayout,
        onSelectCompetition = { mainVm.selectNationalCompetition(it) },
        onRefresh = { mainVm.refreshNationalTeams() },
        onTeamClick = { id, name, lg -> detailVm.openTeam(id, name, lg) },
        onMatchClick = { detailVm.openMatch(it) },
        bottomContentPadding = bottomContentPadding
    )
}

@Composable
private fun StatsTabRoute(
    mainVm: MainViewModel,
    detailVm: DetailViewModel,
    activeCompetition: CompetitionInfo,
    bottomContentPadding: Dp
) {
    val leadersState by mainVm.leadersState.collectAsStateWithLifecycle()
    val standingsState by mainVm.standingsState.collectAsStateWithLifecycle()
    StatsScreen(
        activeCompetition = activeCompetition,
        leadersState = leadersState,
        standingsState = standingsState,
        onRefresh = { mainVm.refreshStats() },
        onPlayerClick = { leader ->
            detailVm.openPlayer(
                playerId = leader.id,
                name = leader.name,
                leagueHint = leader.leagueId,
                clubIdHint = leader.teamId,
                clubNameHint = leader.team
            )
        },
        bottomContentPadding = bottomContentPadding
    )
}

@Composable
private fun NewsTabRoute(
    mainVm: MainViewModel,
    activeCompetition: CompetitionInfo,
    bottomContentPadding: Dp
) {
    val newsState by mainVm.newsState.collectAsStateWithLifecycle()
    val savedNews by mainVm.savedNews.collectAsStateWithLifecycle()
    val settings by mainVm.settings.collectAsStateWithLifecycle()
    val savedNewsIds = remember(savedNews) { savedNews.map { it.id }.toSet() }
    NewsScreen(
        activeCompetition = activeCompetition,
        newsState = newsState,
        savedNewsIds = savedNewsIds,
        newsLanguage = settings.newsLanguage,
        onSelectLanguage = { mainVm.setNewsLanguage(it) },
        onRefresh = { mainVm.refreshNews() },
        onToggleSave = { mainVm.toggleSaveNews(it) },
        bottomContentPadding = bottomContentPadding
    )
}

@Composable
private fun TransfersTabRoute(
    mainVm: MainViewModel,
    activeCompetition: CompetitionInfo,
    bottomContentPadding: Dp
) {
    val transfersState by mainVm.transfersState.collectAsStateWithLifecycle()
    val userRumours by mainVm.userRumours.collectAsStateWithLifecycle()
    TransfersScreen(
        activeCompetition = activeCompetition,
        transfersState = transfersState,
        userRumours = userRumours,
        onRefresh = { mainVm.refreshTransfers() },
        onSubmitRumour = { title, desc, st -> mainVm.submitRumour(title, desc, st) },
        onDeleteRumour = { mainVm.deleteRumour(it) },
        bottomContentPadding = bottomContentPadding
    )
}

@Composable
private fun YouthTabRoute(
    mainVm: MainViewModel,
    detailVm: DetailViewModel,
    onOpenClubDetail: (YouthClub) -> Unit,
    bottomContentPadding: Dp
) {
    val youthClubs by mainVm.youthClubsState.collectAsStateWithLifecycle()
    val favoriteYouthClubs by mainVm.favoriteYouthClubs.collectAsStateWithLifecycle()
    val youthPlayerSearchQuery by detailVm.youthPlayerSearchQuery.collectAsStateWithLifecycle()
    val youthPlayerSearchState by detailVm.youthPlayerSearchState.collectAsStateWithLifecycle()
    YouthFootballScreen(
        clubs = youthClubs,
        followedYouthClubs = favoriteYouthClubs,
        youthPlayerQuery = youthPlayerSearchQuery,
        youthPlayerSearchState = youthPlayerSearchState,
        onYouthPlayerQueryChange = { detailVm.updateYouthPlayerSearch(it) },
        onYouthPlayerClick = { p ->
            detailVm.openPlayer(
                playerId = p.id,
                name = p.name,
                leagueHint = p.defaultLeague,
                clubNameHint = p.detail,
                isRfef = p.isRfef
            )
        },
        onToggleYouthClub = { name, cat -> mainVm.toggleYouthClub(name, cat) },
        onOpenClubDetail = onOpenClubDetail,
        bottomContentPadding = bottomContentPadding
    )
}

@Composable
private fun SearchTabRoute(
    mainVm: MainViewModel,
    detailVm: DetailViewModel,
    activeLeagueId: String,
    onOpenYouthClub: (YouthClub) -> Unit,
    bottomContentPadding: Dp
) {
    val searchQuery by detailVm.searchQuery.collectAsStateWithLifecycle()
    val playerSearchState by detailVm.playerSearchState.collectAsStateWithLifecycle()
    val matchedTeams by detailVm.matchingTeamsState.collectAsStateWithLifecycle()
    val youthClubs by mainVm.youthClubsState.collectAsStateWithLifecycle()
    SearchScreen(
        query = searchQuery,
        playerSearchState = playerSearchState,
        matchingTeams = matchedTeams,
        onQueryChange = { detailVm.updateSearchQuery(it) },
        onAskAi = { q -> detailVm.askInSearchAiMenu(q, activeLeagueId) },
        onPlayerClick = { p ->
            detailVm.openPlayer(
                playerId = p.id,
                name = p.name,
                leagueHint = p.defaultLeague,
                clubNameHint = p.detail,
                isRfef = p.isRfef
            )
        },
        onTeamClick = { t ->
            if (t.isYouth || t.leagueId == "rfef.youth" || t.id.startsWith("youth-")) {
                youthClubs.firstOrNull { it.id == t.id }?.let(onOpenYouthClub)
            } else {
                detailVm.openTeam(t.id, t.name, t.leagueId)
            }
        },
        bottomContentPadding = bottomContentPadding
    )
}

@Composable
private fun AiTabRoute(
    mainVm: MainViewModel,
    detailVm: DetailViewModel,
    activeCompetition: CompetitionInfo,
    activeLeagueId: String,
    onOpenYouthClub: (YouthClub) -> Unit,
    bottomContentPadding: Dp
) {
    val aiChatMessages by detailVm.aiChatMessages.collectAsStateWithLifecycle()
    val aiChatStreamingState by detailVm.aiChatStreamingState.collectAsStateWithLifecycle()
    val aiTabInput by detailVm.aiTabInput.collectAsStateWithLifecycle()
    val youthClubs by mainVm.youthClubsState.collectAsStateWithLifecycle()
    AiAssistantScreen(
        messages = aiChatMessages,
        streamingState = aiChatStreamingState,
        input = aiTabInput,
        activeLeagueName = activeCompetition.name,
        onInputChange = { detailVm.updateAiTabInput(it) },
        onSendMessage = { q -> detailVm.sendAiTabMessage(q, activeLeagueId) },
        onClearChat = { detailVm.clearAiChat() },
        onTeamClick = { t ->
            if (t.isYouth || t.leagueId == "rfef.youth" || t.id.startsWith("youth-")) {
                youthClubs.firstOrNull { it.id == t.id }?.let(onOpenYouthClub)
            } else {
                detailVm.openTeam(t.id, t.name, t.leagueId)
            }
        },
        onMatchClick = { ev -> detailVm.openMatch(ev) },
        bottomContentPadding = bottomContentPadding
    )
}

@Composable
private fun FavoritesTabRoute(
    mainVm: MainViewModel,
    detailVm: DetailViewModel,
    bottomContentPadding: Dp
) {
    val favoriteTeams by mainVm.favoriteTeams.collectAsStateWithLifecycle()
    val favoritePlayers by mainVm.favoritePlayers.collectAsStateWithLifecycle()
    val savedNews by mainVm.savedNews.collectAsStateWithLifecycle()
    FavoritesScreen(
        favoriteTeams = favoriteTeams,
        favoritePlayers = favoritePlayers,
        savedNews = savedNews,
        onTeamClick = { t -> detailVm.openTeam(t.id, t.name, t.leagueId) },
        onRemoveTeam = { t ->
            mainVm.toggleFollowTeam(t.id, t.name, t.shortName, t.logo, t.leagueId, t.isRfef)
        },
        onPlayerClick = { p ->
            detailVm.openPlayer(
                playerId = p.id,
                name = p.name,
                leagueHint = p.leagueId,
                clubNameHint = p.detail,
                isRfef = p.isRfef
            )
        },
        onRemovePlayer = { p ->
            mainVm.toggleFollowPlayer(p.id, p.name, p.detail, p.leagueId, p.photoUrl, p.isRfef)
        },
        onRemoveNews = { n ->
            mainVm.toggleSaveNews(
                NewsArticle(n.id, n.title, n.description, n.dateIso, n.imageUrl, n.articleUrl, n.byline, emptyList())
            )
        },
        onOpenSearch = { mainVm.selectDockTab(MainDockTab.SEARCH) },
        bottomContentPadding = bottomContentPadding
    )
}

@Composable
private fun AccountTabRoute(
    mainVm: MainViewModel,
    userEmail: String?,
    googlePhotoUrl: String?,
    isDeveloperMode: Boolean,
    isLocalEmailAccount: Boolean,
    onSignOut: () -> Unit,
    onDeleteLocalAccount: (() -> Unit)?,
    bottomContentPadding: Dp
) {
    val settings by mainVm.settings.collectAsStateWithLifecycle()
    val alertLogs by mainVm.alertLogs.collectAsStateWithLifecycle()
    AccountSettingsScreen(
        settings = settings,
        userEmail = userEmail,
        googlePhotoUrl = googlePhotoUrl,
        isDeveloperMode = isDeveloperMode,
        isLocalEmailAccount = isLocalEmailAccount,
        alertLogs = alertLogs,
        onThemeChange = { mainVm.setThemeMode(it) },
        onThemeColorChange = { mainVm.setThemeColor(it) },
        onDefaultLeagueChange = {
            mainVm.setDefaultLeague(it)
            mainVm.selectLeague(it)
        },
        onAlertScopeChange = { mainVm.setAlertScope(it) },
        onUpdateProfile = { name, handle -> mainVm.updateProfile(name, handle) },
        onAvatarUriChange = { mainVm.setAvatarUri(it) },
        onClearAlerts = { mainVm.clearAlerts() },
        onSignOut = onSignOut,
        onDeleteLocalAccount = onDeleteLocalAccount,
        bottomContentPadding = bottomContentPadding
    )
}

@Composable
private fun PlusTabRoute(
    mainVm: MainViewModel,
    detailVm: DetailViewModel,
    activeCompetition: CompetitionInfo,
    activeLeagueId: String,
    bottomContentPadding: Dp
) {
    val activePlusSection by mainVm.activePlusSection.collectAsStateWithLifecycle()
    val savedLineups by mainVm.savedLineups.collectAsStateWithLifecycle()
    val standingsState by mainVm.standingsState.collectAsStateWithLifecycle()
    val leadersState by mainVm.leadersState.collectAsStateWithLifecycle()
    val historyYears by mainVm.historyYears.collectAsStateWithLifecycle()
    val historySelectedYear by mainVm.historySelectedYear.collectAsStateWithLifecycle()
    val historyStandingsState by mainVm.historyStandingsState.collectAsStateWithLifecycle()
    val comparatorLeft by detailVm.comparatorLeft.collectAsStateWithLifecycle()
    val comparatorRight by detailVm.comparatorRight.collectAsStateWithLifecycle()
    PlusScreen(
        activeCompetition = activeCompetition,
        activePlusSection = activePlusSection,
        savedLineups = savedLineups,
        standingsState = standingsState,
        leadersState = leadersState,
        historyYears = historyYears,
        historySelectedYear = historySelectedYear,
        historyStandingsState = historyStandingsState,
        comparatorLeft = comparatorLeft,
        comparatorRight = comparatorRight,
        onSelectPlusSection = { mainVm.selectPlusSection(it) },
        onSaveLineup = { mainVm.saveTacticalLineup(it) },
        onDeleteLineup = { mainVm.deleteTacticalLineup(it) },
        onSelectHistoryYear = { mainVm.selectHistoryYear(activeLeagueId, it) },
        onSearchPlayersForCompare = { q -> mainVm.repository.searchPlayersEnriched(q) },
        onPickComparatorPlayer = { isLeft, p -> detailVm.selectComparatorPlayer(isLeft, p) },
        onClearComparator = { detailVm.clearComparator() },
        onTeamClick = { id, name, lg -> detailVm.openTeam(id, name, lg) },
        bottomContentPadding = bottomContentPadding
    )
}

@Composable
private fun FGFootBallModalsHost(
    mainVm: MainViewModel,
    detailVm: DetailViewModel,
    activeLeagueId: String,
    selectedYouthClub: YouthClub?,
    onSelectYouthClub: (YouthClub?) -> Unit
) {
    val matchDetailState by detailVm.matchDetailState.collectAsStateWithLifecycle()
    val teamDetailState by detailVm.teamDetailState.collectAsStateWithLifecycle()
    val playerProfileState by detailVm.playerProfileState.collectAsStateWithLifecycle()
    val searchAiOpen by detailVm.searchAiOpen.collectAsStateWithLifecycle()
    val searchAiQuery by detailVm.searchAiQuery.collectAsStateWithLifecycle()
    val searchAiState by detailVm.searchAiState.collectAsStateWithLifecycle()
    val favoriteTeams by mainVm.favoriteTeams.collectAsStateWithLifecycle()
    val favoritePlayers by mainVm.favoritePlayers.collectAsStateWithLifecycle()
    val favoriteYouthClubs by mainVm.favoriteYouthClubs.collectAsStateWithLifecycle()
    val youthClubs by mainVm.youthClubsState.collectAsStateWithLifecycle()

    val favoriteTeamIds = remember(favoriteTeams) { favoriteTeams.map { it.id }.toSet() }
    val favoritePlayerIds = remember(favoritePlayers) { favoritePlayers.map { it.id }.toSet() }

    matchDetailState?.let { state ->
        MatchDetailDialog(
            detailState = state,
            onTeamClick = { id, name, lg ->
                detailVm.closeMatch()
                detailVm.openTeam(id, name, lg)
            },
            onPlayerClick = { pid, pname, lg, isRfef ->
                detailVm.openPlayer(
                    playerId = pid,
                    name = pname,
                    leagueHint = lg,
                    isRfef = isRfef
                )
            },
            onDismiss = { detailVm.closeMatch() }
        )
    }

    teamDetailState?.let { state ->
        val teamId = (state as? UiState.Success)?.data?.id
        TeamDetailDialog(
            teamState = state,
            isFollowing = teamId != null && teamId in favoriteTeamIds,
            onToggleFollow = { t ->
                mainVm.toggleFollowTeam(t.id, t.name, t.name, t.logo, t.leagueId, t.isRfef)
            },
            onMatchClick = { ev ->
                detailVm.closeTeam()
                detailVm.openMatch(ev)
            },
            onPlayerClick = { player, team ->
                detailVm.closeTeam()
                detailVm.openPlayer(
                    playerId = player.id,
                    name = player.name,
                    leagueHint = team.leagueId,
                    clubIdHint = team.id,
                    clubNameHint = team.name,
                    isRfef = player.isRfef,
                    fromTeam = Triple(team.id, team.name, team.leagueId)
                )
            },
            onDismiss = { detailVm.closeTeam() }
        )
    }

    playerProfileState?.let { state ->
        val pid = (state as? UiState.Success)?.data?.id
        PlayerProfileDialog(
            profileState = state,
            isFavorite = pid != null && pid in favoritePlayerIds,
            hasReturnTeam = detailVm.hasReturnTeam(),
            onToggleFavorite = { p ->
                mainVm.toggleFollowPlayer(
                    id = p.id,
                    name = p.name,
                    detail = p.clubName,
                    leagueId = p.activeLeagueId,
                    photoUrl = p.photoUrl,
                    isRfef = p.isRfef
                )
            },
            onChangeScope = { lg, yr, sid -> detailVm.changePlayerScope(lg, yr, sid) },
            onDismiss = { detailVm.closePlayer() }
        )
    }

    selectedYouthClub?.let { club ->
        val isFollowingYouth = favoriteYouthClubs.any { it.name == club.name }
        YouthClubDetailDialog(
            club = club,
            isFollowing = isFollowingYouth,
            onToggleFollow = { mainVm.toggleYouthClub(club.name, club.divisions) },
            onDismiss = { onSelectYouthClub(null) }
        )
    }

    if (searchAiOpen) {
        SearchAiMenuModal(
            query = searchAiQuery,
            state = searchAiState,
            onRetry = { detailVm.askInSearchAiMenu(searchAiQuery, activeLeagueId) },
            onTeamClick = { t ->
                detailVm.closeSearchAiMenu()
                if (t.isYouth || t.leagueId == "rfef.youth" || t.id.startsWith("youth-")) {
                    youthClubs.firstOrNull { it.id == t.id }?.let(onSelectYouthClub)
                } else {
                    detailVm.openTeam(t.id, t.name, t.leagueId)
                }
            },
            onMatchClick = { ev ->
                detailVm.closeSearchAiMenu()
                detailVm.openMatch(ev)
            },
            onContinueInAiTab = {
                detailVm.continueSearchInAiTab()
                mainVm.selectDockTab(MainDockTab.AI)
            },
            onDismiss = { detailVm.closeSearchAiMenu() }
        )
    }
}

private fun maybePostGoalNotification(context: Context, message: String) {
    if (Build.VERSION.SDK_INT >= 33) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
    }
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    val channelId = "fgfootball_goals"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(channelId, "Goles en directo", NotificationManager.IMPORTANCE_HIGH)
        manager.createNotificationChannel(channel)
    }
    val notification = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(R.drawable.ic_fg_logo)
        .setContentTitle("FGFootBall · Gol en directo")
        .setContentText(message)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .build()
    manager.notify(message.hashCode(), notification)
}
