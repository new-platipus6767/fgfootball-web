package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.RfefSeasonBundle
import com.example.data.repository.FootballRepository
import com.example.ui.components.AvatarImageHelper
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class ResultsFilter(val label: String) {
    ALL("Todos"),
    LIVE("En directo"),
    POST("Finalizados"),
    PRE("Próximos"),
    FAVORITES("Mis equipos")
}

class MainViewModel(
    val repository: FootballRepository,
    private val cloudSync: CloudSyncRepository,
    private val currentUserId: String,
    private val currentUser: FirebaseUser?,
    private val isDeveloperMode: Boolean = false
) : ViewModel() {

    private val canSyncCloud: Boolean
        get() = !isDeveloperMode && currentUser != null

    private val cloudSettings = if (canSyncCloud) {
        cloudSync.observeUserSettings(currentUserId)
            .catch { error ->
                unwrapFirestoreFlowError("settings", error)
                emit(null)
            }
    } else {
        flowOf(null)
    }

    private companion object {
        private val ymdFmt = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyyMMdd", Locale.US)
        }
        private val isoUtcFmt = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
        }
    }

    private val isForegroundActive = MutableStateFlow(true)

    fun setForegroundActive(active: Boolean) {
        isForegroundActive.value = active
    }

    val settings: StateFlow<AppSettings> = combine(
        repository.prefs.settings,
        cloudSettings
    ) { local, remote ->
        remote?.copy(
            newsLanguage = local.newsLanguage,
            themeColor = local.themeColor,
            avatarUri = remote.avatarUri.ifBlank { local.avatarUri }
        ) ?: local
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppSettings())

    val favoriteTeams: StateFlow<List<FavoriteTeamEntity>> = (if (canSyncCloud) {
        cloudSync.observeFavoriteTeams(currentUserId)
            .catch { error ->
                unwrapFirestoreFlowError("favoriteTeams", error)
                emitAll(repository.favoriteTeams)
            }
    } else {
        repository.favoriteTeams
    }).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val favoritePlayers: StateFlow<List<FavoritePlayerEntity>> = (if (canSyncCloud) {
        cloudSync.observeFavoritePlayers(currentUserId)
            .catch { error ->
                unwrapFirestoreFlowError("favoritePlayers", error)
                emitAll(repository.favoritePlayers)
            }
    } else {
        repository.favoritePlayers
    }).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val savedNews: StateFlow<List<SavedNewsEntity>> = (if (canSyncCloud) {
        cloudSync.observeSavedNews(currentUserId)
            .catch { error ->
                unwrapFirestoreFlowError("savedNews", error)
                emitAll(repository.savedNews)
            }
    } else {
        repository.savedNews
    }).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val favoriteYouthClubs: StateFlow<List<FavoriteYouthClubEntity>> = (if (canSyncCloud) {
        cloudSync.observeYouthClubs(currentUserId)
            .catch { error ->
                unwrapFirestoreFlowError("youthClubs", error)
                emitAll(repository.favoriteYouthClubs)
            }
    } else {
        repository.favoriteYouthClubs
    }).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userRumours: StateFlow<List<TransferItem>> = (if (canSyncCloud) {
        cloudSync.observeRumours(currentUserId)
            .catch { error ->
                unwrapFirestoreFlowError("rumours", error)
                emitAll(repository.userRumours)
            }
    } else {
        repository.userRumours
    }).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val savedLineups: StateFlow<List<TacticalLineup>> = (if (canSyncCloud) {
        cloudSync.observeLineups(currentUserId)
            .catch { error ->
                unwrapFirestoreFlowError("lineups", error)
                emitAll(repository.savedLineups)
            }
    } else {
        repository.savedLineups
    }).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val alertLogs: StateFlow<List<AlertLogEntity>> = repository.alertLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeDockTab = MutableStateFlow(MainDockTab.HOME)
    val activeDockTab: StateFlow<MainDockTab> = _activeDockTab.asStateFlow()

    private val _activeHomeSection = MutableStateFlow(HomeSection.INICIO)
    val activeHomeSection: StateFlow<HomeSection> = _activeHomeSection.asStateFlow()

    private val _activePlusSection = MutableStateFlow(PlusSection.PIZARRA)
    val activePlusSection: StateFlow<PlusSection> = _activePlusSection.asStateFlow()

    private val _activeLeagueId = MutableStateFlow("esp.1")
    val activeLeagueId: StateFlow<String> = _activeLeagueId.asStateFlow()

    private val _showCompetitionPicker = MutableStateFlow(false)
    val showCompetitionPicker: StateFlow<Boolean> = _showCompetitionPicker.asStateFlow()

    // Home
    private val _homeEventsState = MutableStateFlow<UiState<List<MatchEvent>>>(UiState.Loading)
    val homeEventsState: StateFlow<UiState<List<MatchEvent>>> = _homeEventsState.asStateFlow()

    private val _homeIsFallback = MutableStateFlow(false)
    val homeIsFallback: StateFlow<Boolean> = _homeIsFallback.asStateFlow()

    // Results
    private val todayYmd = ymdFmt.get()!!.format(Date())
    private val _resultsDateYmd = MutableStateFlow(todayYmd)
    val resultsDateYmd: StateFlow<String> = _resultsDateYmd.asStateFlow()

    private val _resultsFilter = MutableStateFlow(ResultsFilter.ALL)
    val resultsFilter: StateFlow<ResultsFilter> = _resultsFilter.asStateFlow()

    private val _resultsState = MutableStateFlow<UiState<List<MatchEvent>>>(UiState.Loading)
    val resultsState: StateFlow<UiState<List<MatchEvent>>> = _resultsState.asStateFlow()

    // Standings & Cup
    private val _standingsState = MutableStateFlow<UiState<StandingsResult>>(UiState.Loading)
    val standingsState: StateFlow<UiState<StandingsResult>> = _standingsState.asStateFlow()

    private val _seasonGamesState = MutableStateFlow<List<MatchEvent>>(emptyList())
    val seasonGamesState: StateFlow<List<MatchEvent>> = _seasonGamesState.asStateFlow()

    // LaLiga Hypermotion embedded inside LaLiga EA Sports
    private val _hypermotionStandingsState = MutableStateFlow<UiState<StandingsResult>>(UiState.Loading)
    val hypermotionStandingsState: StateFlow<UiState<StandingsResult>> = _hypermotionStandingsState.asStateFlow()

    private val _hypermotionSeasonGamesState = MutableStateFlow<List<MatchEvent>>(emptyList())
    val hypermotionSeasonGamesState: StateFlow<List<MatchEvent>> = _hypermotionSeasonGamesState.asStateFlow()

    // RFEF 1 & RFEF 2 dedicated states
    private val _rfef1Group = MutableStateFlow(1)
    val rfef1Group: StateFlow<Int> = _rfef1Group.asStateFlow()

    private val _rfef1BundleState = MutableStateFlow<UiState<RfefSeasonBundle>>(UiState.Loading)
    val rfef1BundleState: StateFlow<UiState<RfefSeasonBundle>> = _rfef1BundleState.asStateFlow()

    private val _rfef2Group = MutableStateFlow(1)
    val rfef2Group: StateFlow<Int> = _rfef2Group.asStateFlow()

    private val _rfef2BundleState = MutableStateFlow<UiState<RfefSeasonBundle>>(UiState.Loading)
    val rfef2BundleState: StateFlow<UiState<RfefSeasonBundle>> = _rfef2BundleState.asStateFlow()

    // National Teams (Selecciones)
    private val _selectedNationalLeagueId = MutableStateFlow("uefa.nations")
    val selectedNationalLeagueId: StateFlow<String> = _selectedNationalLeagueId.asStateFlow()

    private val _nationalTeamsState = MutableStateFlow<UiState<List<TeamCatalogEntry>>>(UiState.Loading)
    val nationalTeamsState: StateFlow<UiState<List<TeamCatalogEntry>>> = _nationalTeamsState.asStateFlow()

    private val _nationalMatchesState = MutableStateFlow<UiState<List<MatchEvent>>>(UiState.Loading)
    val nationalMatchesState: StateFlow<UiState<List<MatchEvent>>> = _nationalMatchesState.asStateFlow()

    // Stats / News / Transfers
    private val _leadersState = MutableStateFlow<UiState<LeagueLeaders>>(UiState.Loading)
    val leadersState: StateFlow<UiState<LeagueLeaders>> = _leadersState.asStateFlow()

    private val _newsState = MutableStateFlow<UiState<List<NewsArticle>>>(UiState.Loading)
    val newsState: StateFlow<UiState<List<NewsArticle>>> = _newsState.asStateFlow()

    private val _transfersState = MutableStateFlow<UiState<List<TransferItem>>>(UiState.Loading)
    val transfersState: StateFlow<UiState<List<TransferItem>>> = _transfersState.asStateFlow()

    // Historical Standings (Plus)
    private val _historyYears = MutableStateFlow<List<Pair<Int, String>>>(emptyList())
    val historyYears: StateFlow<List<Pair<Int, String>>> = _historyYears.asStateFlow()

    private val _historySelectedYear = MutableStateFlow<Int?>(null)
    val historySelectedYear: StateFlow<Int?> = _historySelectedYear.asStateFlow()

    private val _historyStandingsState = MutableStateFlow<UiState<StandingsResult>>(UiState.Loading)
    val historyStandingsState: StateFlow<UiState<StandingsResult>> = _historyStandingsState.asStateFlow()

    private val _youthClubsState = MutableStateFlow<List<YouthClub>>(repository.getYouthClubs())
    val youthClubsState: StateFlow<List<YouthClub>> = _youthClubsState.asStateFlow()

    private val _goalBanner = MutableStateFlow<String?>(null)
    val goalBanner: StateFlow<String?> = _goalBanner.asStateFlow()

    private val _newsLanguage = MutableStateFlow("es")

    private val previousScores = mutableMapOf<String, Pair<String, String>>()
    private var youthLogosResolved = false

    init {
        viewModelScope.launch {
            val localInitial = repository.prefs.settings.first()
            _newsLanguage.value = localInitial.newsLanguage
            if (canSyncCloud && currentUser != null) {
                launch {
                    runCatching { cloudSync.ensureUserProfile(currentUser, localInitial) }
                }
            }
            val normalizedDefault = Competitions.normalizeSelectableId(localInitial.defaultLeagueId)
            _activeLeagueId.value = normalizedDefault
            if (Competitions.get(normalizedDefault).isNational) {
                _selectedNationalLeagueId.value = normalizedDefault
            }
            refreshHome()
        }
        startGoalMonitor()
    }

    fun refreshYouthClubLogos() {
        if (youthLogosResolved) return
        youthLogosResolved = true
        viewModelScope.launch {
            runCatching {
                repository.resolveYouthClubLogos(_youthClubsState.value) { batch ->
                    _youthClubsState.value = batch
                }
            }
                .onSuccess { updated ->
                    _youthClubsState.value = updated
                }
                .onFailure {
                    youthLogosResolved = false
                }
        }
    }

    private fun unwrapFirestoreFlowError(streamName: String, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w("MainVM", "Error observing cloud $streamName", firestoreError ?: error)
    }

    fun selectDockTab(tab: MainDockTab) {
        _activeDockTab.value = tab
        if (tab == MainDockTab.PLUS && _activePlusSection.value == PlusSection.HISTORICAS) {
            loadHistorySeasons(_activeLeagueId.value)
        }
    }

    fun selectHomeSection(section: HomeSection) {
        _activeDockTab.value = MainDockTab.HOME
        _activeHomeSection.value = section
        when (section) {
            HomeSection.INICIO -> refreshHome()
            HomeSection.RESULTADOS -> refreshResults()
            HomeSection.CLASIFICACION -> refreshActiveStandings(_activeLeagueId.value)
            HomeSection.SELECCIONES -> refreshNationalTeams()
            HomeSection.ESTADISTICAS -> refreshStats()
            HomeSection.NOTICIAS -> refreshNews()
            HomeSection.FICHAJES -> refreshTransfers()
            HomeSection.FUTBOL_BASE -> refreshYouthClubLogos()
        }
    }

    private fun refreshActiveStandings(leagueId: String) {
        when (leagueId) {
            "rfef.1" -> refreshRfef1()
            "rfef.2" -> refreshRfef2()
            else -> refreshStandings()
        }
    }

    fun ensureHypermotionLoaded() {
        if (_hypermotionStandingsState.value !is UiState.Success) {
            refreshHypermotionStandings()
        }
    }

    fun ensureRfef1Loaded() {
        if (_rfef1BundleState.value !is UiState.Success) {
            refreshRfef1()
        }
    }

    fun ensureRfef2Loaded() {
        if (_rfef2BundleState.value !is UiState.Success) {
            refreshRfef2()
        }
    }

    fun selectPlusSection(section: PlusSection) {
        _activePlusSection.value = section
        if (section == PlusSection.HISTORICAS) {
            loadHistorySeasons(_activeLeagueId.value)
        } else if (section == PlusSection.AVANZADAS) {
            refreshStandings()
            refreshStats()
        }
    }

    fun openCompetitionPicker(open: Boolean) {
        _showCompetitionPicker.value = open
    }

    fun selectLeague(leagueId: String) {
        val targetId = Competitions.normalizeSelectableId(leagueId)
        _activeLeagueId.value = targetId
        _showCompetitionPicker.value = false
        if (Competitions.get(targetId).isNational) {
            _selectedNationalLeagueId.value = targetId
        }
        refreshHome()
        when (_activeHomeSection.value) {
            HomeSection.RESULTADOS -> refreshResults()
            HomeSection.CLASIFICACION -> refreshActiveStandings(targetId)
            HomeSection.SELECCIONES -> refreshNationalTeams()
            HomeSection.ESTADISTICAS -> refreshStats()
            HomeSection.NOTICIAS -> refreshNews()
            HomeSection.FICHAJES -> refreshTransfers()
            else -> Unit
        }
        if (_activeDockTab.value == MainDockTab.PLUS) {
            loadHistorySeasons(targetId)
        }
    }

    fun refreshHome() {
        val lg = _activeLeagueId.value
        viewModelScope.launch {
            if (_homeEventsState.value !is UiState.Success) {
                _homeEventsState.value = UiState.Loading
            }
            runCatching {
                repository.loadHomeScoreboardProgressive(lg) { partial, partialFallback ->
                    if (_activeLeagueId.value == lg && partial.isNotEmpty()) {
                        _homeEventsState.value = UiState.Success(partial)
                        _homeIsFallback.value = partialFallback
                    }
                }
            }
                .onSuccess { (list, fb) ->
                    if (_activeLeagueId.value == lg) {
                        _homeEventsState.value = UiState.Success(list)
                        _homeIsFallback.value = fb
                    }
                }
                .onFailure {
                    if (_homeEventsState.value !is UiState.Success) {
                        _homeEventsState.value = UiState.Error(it.message ?: "No se pudieron cargar los partidos.")
                    }
                }
        }
    }

    fun setResultsDate(ymd: String) {
        _resultsDateYmd.value = ymd
        refreshResults()
    }

    fun setResultsFilter(filter: ResultsFilter) {
        _resultsFilter.value = filter
    }

    fun refreshResults() {
        val lg = _activeLeagueId.value
        val date = _resultsDateYmd.value
        viewModelScope.launch {
            _resultsState.value = UiState.Loading
            runCatching { repository.loadScoreboardByDate(lg, date) }
                .onSuccess { (list, _) -> _resultsState.value = UiState.Success(list) }
                .onFailure { _resultsState.value = UiState.Error("Error al cargar los resultados.") }
        }
    }

    fun refreshStandings() {
        val lg = _activeLeagueId.value
        viewModelScope.launch {
            _standingsState.value = UiState.Loading
            runCatching { repository.loadStandingsAndGames(lg) }
                .onSuccess { (st, games) ->
                    _standingsState.value = UiState.Success(st)
                    _seasonGamesState.value = games
                }
                .onFailure {
                    _standingsState.value = UiState.Error("No se pudo cargar la clasificación.")
                }
        }
    }

    fun refreshHypermotionStandings() {
        viewModelScope.launch {
            _hypermotionStandingsState.value = UiState.Loading
            runCatching { repository.loadStandingsAndGames("esp.2") }
                .onSuccess { (st, games) ->
                    _hypermotionStandingsState.value = UiState.Success(st)
                    _hypermotionSeasonGamesState.value = games
                }
                .onFailure {
                    _hypermotionStandingsState.value = UiState.Error("No se pudo cargar LaLiga Hypermotion.")
                }
        }
    }

    fun selectRfef1Group(group: Int) {
        _rfef1Group.value = group
    }

    fun refreshRfef1(force: Boolean = false) {
        viewModelScope.launch {
            _rfef1BundleState.value = UiState.Loading
            runCatching { repository.loadRfefBundle("rfef.1", force) }
                .onSuccess { _rfef1BundleState.value = UiState.Success(it) }
                .onFailure { _rfef1BundleState.value = UiState.Error("No se pudo cargar 1ª RFEF.") }
        }
    }

    fun selectRfef2Group(group: Int) {
        _rfef2Group.value = group
    }

    fun refreshRfef2(force: Boolean = false) {
        viewModelScope.launch {
            _rfef2BundleState.value = UiState.Loading
            runCatching { repository.loadRfefBundle("rfef.2", force) }
                .onSuccess { _rfef2BundleState.value = UiState.Success(it) }
                .onFailure { _rfef2BundleState.value = UiState.Error("No se pudo cargar 2ª RFEF.") }
        }
    }

    fun selectNationalCompetition(leagueId: String) {
        _selectedNationalLeagueId.value = leagueId
        refreshNationalTeams()
    }

    fun refreshNationalTeams() {
        val lg = _selectedNationalLeagueId.value
        viewModelScope.launch {
            _nationalTeamsState.value = UiState.Loading
            _nationalMatchesState.value = UiState.Loading
            coroutineScope {
                val teamsJob = async { runCatching { repository.loadNationalTeams(lg) } }
                val matchesJob = async { runCatching { repository.loadHomeScoreboard(lg).first } }
                teamsJob.await()
                    .onSuccess { _nationalTeamsState.value = UiState.Success(it) }
                    .onFailure { _nationalTeamsState.value = UiState.Error("No se pudieron cargar las selecciones.") }
                matchesJob.await()
                    .onSuccess { _nationalMatchesState.value = UiState.Success(it) }
                    .onFailure { _nationalMatchesState.value = UiState.Error("No se pudieron cargar los partidos internacionales.") }
            }
        }
    }

    fun refreshStats() {
        val requestedLg = _activeLeagueId.value
        val lg = if (requestedLg.startsWith("rfef")) "esp.1" else requestedLg
        viewModelScope.launch {
            _leadersState.value = UiState.Loading
            runCatching {
                val leaders = repository.loadLeadersForLeague(requestedLg)
                if (_standingsState.value !is UiState.Success) {
                    val st = repository.espn.standings(lg)
                    _standingsState.value = UiState.Success(st)
                }
                leaders
            }
                .onSuccess { leaders ->
                    _leadersState.value = UiState.Success(leaders)
                    launch {
                        val enriched = runCatching { repository.enrichLeadersPhotos(leaders) }.getOrNull()
                        if (enriched != null && (_activeLeagueId.value == requestedLg)) {
                            _leadersState.value = UiState.Success(enriched)
                        }
                    }
                }
                .onFailure { _leadersState.value = UiState.Error("No se pudieron cargar las estadísticas.") }
        }
    }

    fun refreshNews() {
        val lg = if (_activeLeagueId.value.startsWith("rfef")) "esp.1" else _activeLeagueId.value
        val lang = _newsLanguage.value
        viewModelScope.launch {
            _newsState.value = UiState.Loading
            runCatching { repository.loadNews(lg, lang) }
                .onSuccess {
                    if (_newsLanguage.value == lang) {
                        _newsState.value = UiState.Success(it)
                    }
                }
                .onFailure { _newsState.value = UiState.Error("No se pudieron cargar las noticias.") }
        }
    }

    fun refreshTransfers() {
        val lg = _activeLeagueId.value
        val lang = _newsLanguage.value
        viewModelScope.launch {
            _transfersState.value = UiState.Loading
            runCatching { repository.loadTransfers(lg, lang) }
                .onSuccess {
                    if (_newsLanguage.value == lang) {
                        _transfersState.value = UiState.Success(it)
                    }
                }
                .onFailure { _transfersState.value = UiState.Error("No se pudieron cargar los fichajes.") }
        }
    }

    fun loadHistorySeasons(leagueId: String) {
        val lg = if (leagueId.startsWith("rfef")) "esp.1" else leagueId
        viewModelScope.launch {
            val seasons = runCatching { repository.espn.availableSeasons(lg) }.getOrDefault(emptyList())
            _historyYears.value = seasons
            val targetYear = seasons.getOrNull(1)?.first ?: seasons.firstOrNull()?.first
            if (targetYear != null) selectHistoryYear(lg, targetYear)
        }
    }

    fun selectHistoryYear(leagueId: String, year: Int) {
        val lg = if (leagueId.startsWith("rfef")) "esp.1" else leagueId
        _historySelectedYear.value = year
        viewModelScope.launch {
            _historyStandingsState.value = UiState.Loading
            runCatching { repository.espn.standings(lg, year) }
                .onSuccess { _historyStandingsState.value = UiState.Success(it) }
                .onFailure { _historyStandingsState.value = UiState.Error("Sin datos históricos para $year.") }
        }
    }

    fun toggleFollowTeam(id: String, name: String, shortName: String, logo: String, leagueId: String, isRfef: Boolean) {
        val following = favoriteTeams.value.any { it.id == id }
        viewModelScope.launch {
            repository.toggleFavoriteTeam(id, name, shortName, logo, leagueId, isRfef, following)
            if (canSyncCloud) {
                cloudSync.setFavoriteTeam(currentUserId, id, name, shortName, logo, leagueId, isRfef, follow = !following)
            }
        }
    }

    fun toggleFollowPlayer(id: String, name: String, detail: String, leagueId: String, photoUrl: String, isRfef: Boolean) {
        val following = favoritePlayers.value.any { it.id == id }
        viewModelScope.launch {
            repository.toggleFavoritePlayer(id, name, detail, leagueId, photoUrl, isRfef, following)
            if (canSyncCloud) {
                cloudSync.setFavoritePlayer(currentUserId, id, name, detail, leagueId, photoUrl, isRfef, follow = !following)
            }
        }
    }

    fun toggleSaveNews(article: NewsArticle) {
        val saved = savedNews.value.any { it.id == CloudSyncRepository.sanitizeId(article.id) || it.id == article.id }
        viewModelScope.launch {
            repository.toggleSavedNews(article, saved)
            if (canSyncCloud) {
                cloudSync.setSavedNews(currentUserId, article, save = !saved)
            }
        }
    }

    fun toggleYouthClub(name: String, categoryTitle: String) {
        val saved = favoriteYouthClubs.value.any { it.name == name }
        viewModelScope.launch {
            repository.toggleYouthClub(name, categoryTitle, saved)
            if (canSyncCloud) {
                cloudSync.setYouthClub(currentUserId, name, categoryTitle, follow = !saved)
            }
        }
    }

    fun submitRumour(title: String, description: String, status: TransferStatus) {
        if (title.isBlank()) return
        val iso = isoUtcFmt.get()!!.format(Date())
        viewModelScope.launch {
            repository.addRumour(title, description, status)
            if (canSyncCloud) {
                cloudSync.addRumour(currentUserId, title, description, status, iso)
            }
        }
    }

    fun deleteRumour(id: String) {
        viewModelScope.launch {
            repository.deleteRumour(id)
            if (canSyncCloud) {
                cloudSync.deleteRumour(currentUserId, id)
            }
        }
    }

    fun saveTacticalLineup(lineup: TacticalLineup) {
        viewModelScope.launch {
            repository.saveTacticalLineup(lineup)
            if (canSyncCloud) {
                cloudSync.saveLineup(currentUserId, lineup)
            }
        }
    }

    fun deleteTacticalLineup(id: Long) {
        val target = savedLineups.value.firstOrNull { it.id == id }
        viewModelScope.launch {
            repository.deleteTacticalLineup(id)
            if (canSyncCloud && target != null && target.cloudDocId.isNotBlank()) {
                cloudSync.deleteLineup(currentUserId, target.cloudDocId)
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        repository.prefs.setThemeMode(mode)
        if (canSyncCloud) {
            cloudSync.updateProfileFields(
                userId = currentUserId,
                updates = mapOf("themeMode" to mode.name),
                fallbackSettings = settings.value.copy(themeMode = mode)
            )
        }
    }

    fun setThemeColor(color: ThemeColor) = viewModelScope.launch {
        repository.prefs.setThemeColor(color)
    }

    fun setDefaultLeague(leagueId: String) = viewModelScope.launch {
        repository.prefs.setDefaultLeague(leagueId)
        if (canSyncCloud) {
            cloudSync.updateProfileFields(
                userId = currentUserId,
                updates = mapOf("defaultLeagueId" to leagueId.take(40)),
                fallbackSettings = settings.value.copy(defaultLeagueId = leagueId)
            )
        }
    }

    fun setAlertScope(scope: AlertScope) = viewModelScope.launch {
        repository.prefs.setAlertScope(scope)
        if (canSyncCloud) {
            cloudSync.updateProfileFields(
                userId = currentUserId,
                updates = mapOf("alertScope" to scope.name),
                fallbackSettings = settings.value.copy(alertScope = scope)
            )
        }
    }

    fun setNewsLanguage(lang: String) {
        val norm = if (lang == "en") "en" else "es"
        _newsLanguage.value = norm
        viewModelScope.launch {
            repository.prefs.setNewsLanguage(norm)
        }
        refreshNews()
        refreshTransfers()
    }

    fun updateProfile(name: String, handle: String) = viewModelScope.launch {
        repository.prefs.updateProfile(name, handle)
        if (canSyncCloud) {
            val cleanName = name.trim().ifEmpty { "Aficionado" }.take(60)
            val rawHandle = handle.trim().ifEmpty { "@fgfootball" }
            val cleanHandle = (if (rawHandle.startsWith("@")) rawHandle else "@$rawHandle").take(40)
            cloudSync.updateProfileFields(
                userId = currentUserId,
                updates = mapOf("displayName" to cleanName, "handle" to cleanHandle),
                fallbackSettings = settings.value.copy(userName = cleanName, userHandle = cleanHandle)
            )
        }
    }

    fun setAvatarUri(uri: String) = viewModelScope.launch {
        val processed = AvatarImageHelper.processPickedAvatarUri(repository.context, uri)
        if (processed.isBlank()) return@launch
        repository.prefs.setAvatarUri(processed)
        if (canSyncCloud) {
            cloudSync.updateProfileFields(
                userId = currentUserId,
                updates = mapOf("avatarUri" to processed),
                fallbackSettings = settings.value.copy(avatarUri = processed)
            )
        }
    }

    fun clearAlerts() = viewModelScope.launch { repository.clearAlerts() }
    fun dismissGoalBanner() { _goalBanner.value = null }

    private fun startGoalMonitor() {
        viewModelScope.launch {
            while (true) {
                delay(45_000L)
                if (!isForegroundActive.value) continue
                val currentSettings = settings.value
                if (currentSettings.alertScope == AlertScope.OFF) continue
                val lg = _activeLeagueId.value
                if (lg.startsWith("rfef")) continue
                runCatching { repository.espn.scoreboard(lg).second }.getOrNull()?.forEach { ev ->
                    if (ev.state == MatchState.LIVE) {
                        val scorePair = ev.home.score to ev.away.score
                        val prev = previousScores[ev.id]
                        if (prev != null && prev != scorePair) {
                            val favIds = favoriteTeams.value.map { it.id }.toSet()
                            val relevant = currentSettings.alertScope == AlertScope.ALL ||
                                ev.home.id in favIds || ev.away.id in favIds
                            if (relevant) {
                                val msg = "¡GOL! ${ev.home.shortName} ${ev.home.score} - ${ev.away.score} ${ev.away.shortName} (${ev.clock})"
                                _goalBanner.value = msg
                                repository.logGoalAlert("${ev.id}-${scorePair.first}-${scorePair.second}", msg)
                            }
                        }
                        previousScores[ev.id] = scorePair
                    }
                }
            }
        }
    }
}
