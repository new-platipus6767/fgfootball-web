package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiChatMessage
import com.example.data.ai.AiStreamUpdate
import com.example.data.ai.FgAiAssistantService
import com.example.data.model.*
import com.example.data.remote.FotMobRfefService
import com.example.data.repository.FootballRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

class DetailViewModel(
    private val repository: FootballRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _playerSearchState = MutableStateFlow<UiState<List<PlayerSearchResult>>>(UiState.Success(emptyList()))
    val playerSearchState: StateFlow<UiState<List<PlayerSearchResult>>> = _playerSearchState.asStateFlow()

    private val _teamCatalog = MutableStateFlow<List<TeamCatalogEntry>>(emptyList())
    val teamCatalog: StateFlow<List<TeamCatalogEntry>> = _teamCatalog.asStateFlow()

    private val _liveTeamResults = MutableStateFlow<List<TeamCatalogEntry>>(emptyList())
    val liveTeamResults: StateFlow<List<TeamCatalogEntry>> = _liveTeamResults.asStateFlow()

    val matchingTeamsState: StateFlow<List<TeamCatalogEntry>> = combine(
        _searchQuery,
        _teamCatalog,
        _liveTeamResults
    ) { query, catalog, liveResults ->
        computeMatchingTeams(query, catalog, liveResults)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _youthPlayerSearchQuery = MutableStateFlow("")
    val youthPlayerSearchQuery: StateFlow<String> = _youthPlayerSearchQuery.asStateFlow()

    private val _youthPlayerSearchState = MutableStateFlow<UiState<List<PlayerSearchResult>>>(UiState.Success(emptyList()))
    val youthPlayerSearchState: StateFlow<UiState<List<PlayerSearchResult>>> = _youthPlayerSearchState.asStateFlow()

    // Modals
    private val _matchDetailState = MutableStateFlow<UiState<MatchDetail>?>(null)
    val matchDetailState: StateFlow<UiState<MatchDetail>?> = _matchDetailState.asStateFlow()

    private val _teamDetailState = MutableStateFlow<UiState<TeamDetailResult>?>(null)
    val teamDetailState: StateFlow<UiState<TeamDetailResult>?> = _teamDetailState.asStateFlow()

    private val _playerProfileState = MutableStateFlow<UiState<PlayerProfile>?>(null)
    val playerProfileState: StateFlow<UiState<PlayerProfile>?> = _playerProfileState.asStateFlow()

    // Comparator slots in Plus
    private val _comparatorLeft = MutableStateFlow<PlayerProfile?>(null)
    val comparatorLeft: StateFlow<PlayerProfile?> = _comparatorLeft.asStateFlow()

    private val _comparatorRight = MutableStateFlow<PlayerProfile?>(null)
    val comparatorRight: StateFlow<PlayerProfile?> = _comparatorRight.asStateFlow()

    // Search AI Menu & dedicated IA Tab
    private val aiService by lazy { FgAiAssistantService(repository) }

    private val _searchAiOpen = MutableStateFlow(false)
    val searchAiOpen: StateFlow<Boolean> = _searchAiOpen.asStateFlow()

    private val _searchAiQuery = MutableStateFlow("")
    val searchAiQuery: StateFlow<String> = _searchAiQuery.asStateFlow()

    private val _searchAiState = MutableStateFlow<AiStreamUpdate?>(null)
    val searchAiState: StateFlow<AiStreamUpdate?> = _searchAiState.asStateFlow()

    private val _aiChatMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiChatMessages: StateFlow<List<AiChatMessage>> = _aiChatMessages.asStateFlow()

    private val _aiChatStreamingState = MutableStateFlow<AiStreamUpdate?>(null)
    val aiChatStreamingState: StateFlow<AiStreamUpdate?> = _aiChatStreamingState.asStateFlow()

    private val _aiTabInput = MutableStateFlow("")
    val aiTabInput: StateFlow<String> = _aiTabInput.asStateFlow()

    private var searchJob: Job? = null
    private var youthSearchJob: Job? = null
    private var searchAiJob: Job? = null
    private var aiChatJob: Job? = null
    private var currentPlayerArgs: PlayerOpenArgs? = null
    private var returnTeamContext: Triple<String, String, String>? = null

    private data class PlayerOpenArgs(
        val id: String,
        val name: String,
        val leagueHint: String,
        val yearHint: Int?,
        val clubIdHint: String?,
        val clubNameHint: String,
        val isRfef: Boolean
    )

    private var nationalCatalogLoaded = false

    init {
        viewModelScope.launch(Dispatchers.Default) {
            val baseCatalog = repository.rfef.loadTeamCatalog()
            val youthEntries = repository.getYouthClubs().map { club ->
                TeamCatalogEntry(
                    id = club.id,
                    name = club.name,
                    shortName = club.name,
                    abbr = club.abbr,
                    logo = club.logo,
                    leagueId = "rfef.youth",
                    isRfef = false,
                    city = club.city,
                    isYouth = true
                )
            }
            val initialMerged = LinkedHashMap<String, TeamCatalogEntry>()
            baseCatalog.forEach { initialMerged["${it.leagueId}:${it.id}"] = it }
            youthEntries.forEach { initialMerged["${it.leagueId}:${it.id}"] = it }
            _teamCatalog.value = initialMerged.values.toList()
        }
    }

    private fun ensureNationalCatalogLoaded() {
        if (nationalCatalogLoaded) return
        nationalCatalogLoaded = true
        viewModelScope.launch(Dispatchers.Default) {
            val nationalIds = Competitions.NATIONAL.map { it.id }
            val nationalTeams = runCatching {
                kotlinx.coroutines.coroutineScope {
                    nationalIds.map { lg ->
                        async { runCatching { repository.loadNationalTeams(lg) }.getOrDefault(emptyList()) }
                    }.flatMap { it.await() }
                }
            }.getOrDefault(emptyList())
            if (nationalTeams.isNotEmpty()) {
                val merged = LinkedHashMap<String, TeamCatalogEntry>()
                _teamCatalog.value.forEach { merged["${it.leagueId}:${it.id}"] = it }
                nationalTeams.forEach { merged["${it.leagueId}:${it.id}"] = it }
                _teamCatalog.value = merged.values.toList()
            } else {
                nationalCatalogLoaded = false
            }
        }
    }

    fun syncYouthClubsToCatalog(clubs: List<YouthClub>) {
        viewModelScope.launch(Dispatchers.Default) {
            val merged = LinkedHashMap<String, TeamCatalogEntry>()
            _teamCatalog.value.forEach { merged["${it.leagueId}:${it.id}"] = it }
            clubs.forEach { club ->
                val key = "rfef.youth:${club.id}"
                merged[key] = TeamCatalogEntry(
                    id = club.id,
                    name = club.name,
                    shortName = club.name,
                    abbr = club.abbr,
                    logo = club.logo,
                    leagueId = "rfef.youth",
                    isRfef = false,
                    city = club.city,
                    isYouth = true
                )
            }
            _teamCatalog.value = merged.values.toList()
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        val clean = query.trim()
        if (clean.length < 2) {
            _playerSearchState.value = UiState.Success(emptyList())
            _liveTeamResults.value = emptyList()
            return
        }
        ensureNationalCatalogLoaded()
        searchJob = viewModelScope.launch {
            _playerSearchState.value = UiState.Loading
            delay(300L)
            val playersDef = async { runCatching { repository.searchPlayersEnriched(clean) } }
            val teamsDef = async { runCatching { repository.searchTeams(clean) }.getOrDefault(emptyList()) }
            _liveTeamResults.value = teamsDef.await()
            playersDef.await()
                .onSuccess { _playerSearchState.value = UiState.Success(it) }
                .onFailure { _playerSearchState.value = UiState.Error("No se pudo completar la búsqueda en ESPN.") }
        }
    }

    fun updateYouthPlayerSearch(query: String) {
        _youthPlayerSearchQuery.value = query
        youthSearchJob?.cancel()
        val clean = query.trim()
        if (clean.length < 2) {
            _youthPlayerSearchState.value = UiState.Success(emptyList())
            return
        }
        youthSearchJob = viewModelScope.launch {
            _youthPlayerSearchState.value = UiState.Loading
            delay(320L)
            runCatching { repository.searchYouthPlayers(clean) }
                .onSuccess { _youthPlayerSearchState.value = UiState.Success(it) }
                .onFailure { _youthPlayerSearchState.value = UiState.Error("No se pudieron consultar los jugadores de cantera.") }
        }
    }

    private fun normalizeText(raw: String): String =
        Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

    fun matchingTeams(query: String): List<TeamCatalogEntry> =
        computeMatchingTeams(query, _teamCatalog.value, _liveTeamResults.value)

    private fun computeMatchingTeams(
        query: String,
        catalog: List<TeamCatalogEntry>,
        liveResults: List<TeamCatalogEntry>
    ): List<TeamCatalogEntry> {
        val clean = normalizeText(query)
        if (clean.length < 2) return emptyList()
        val englishNeedles = NationalTeamsDirectory.englishQueriesFor(clean).map { normalizeText(it) }
        val localMatches = catalog.filter { team ->
            val fields = listOf(team.name, team.shortName, team.abbr, team.city, team.aliases).map { normalizeText(it) }
            fields.any { it.contains(clean) } ||
                englishNeedles.any { en -> fields.any { it.contains(en) } }
        }
        val merged = LinkedHashMap<String, TeamCatalogEntry>()
        val seenNames = HashSet<String>()
        (localMatches + liveResults).forEach { team ->
            val idKey = "${team.leagueId}:${team.id}"
            val nameKey = "${normalizeText(team.shortName.ifBlank { team.name })}:${team.leagueId}"
            if (!merged.containsKey(idKey) && seenNames.add(nameKey)) {
                merged[idKey] = team
            }
        }
        return merged.values.sortedByDescending { t ->
            val n = normalizeText(t.name)
            val s = normalizeText(t.shortName)
            var score = 0
            if (n == clean || s == clean) score += 20
            else if (n.startsWith(clean) || s.startsWith(clean)) score += 10
            if (t.isNational) score += 5
            score
        }.take(24)
    }

    fun openMatch(event: MatchEvent) {
        viewModelScope.launch {
            _matchDetailState.value = UiState.Loading
            runCatching { repository.loadMatchDetail(event) }
                .onSuccess { detail ->
                    _matchDetailState.value = UiState.Success(detail)
                    if (detail.rosters.isNotEmpty()) {
                        launch {
                            runCatching {
                                repository.enrichMatchDetailPhotos(detail) { updated ->
                                    val cur = (_matchDetailState.value as? UiState.Success)?.data
                                    if (cur != null && cur.event.id == event.id) {
                                        _matchDetailState.value = UiState.Success(updated)
                                    }
                                }
                            }
                        }
                    }
                }
                .onFailure {
                    _matchDetailState.value = UiState.Success(
                        MatchDetail(event, event.venue, 0, emptyList(), emptyList(), emptyList(), event.details, emptyList())
                    )
                }
        }
    }

    fun closeMatch() {
        _matchDetailState.value = null
    }

    fun openTeam(teamId: String, teamName: String, leagueId: String) {
        viewModelScope.launch {
            _teamDetailState.value = UiState.Loading
            runCatching { repository.loadTeamDetail(teamId, teamName, leagueId) }
                .onSuccess { team ->
                    _teamDetailState.value = UiState.Success(team)
                    if (team.squad.isNotEmpty()) {
                        launch {
                            val fmHint = if (team.isRfef) team.id.substringAfterLast("-") else ""
                            val enrichedSquad = runCatching {
                                repository.enrichSquadPhotos(team.squad, team.name, fmHint) { partialSquad ->
                                    val current = (_teamDetailState.value as? UiState.Success)?.data
                                    if (current != null && current.id == team.id) {
                                        _teamDetailState.value = UiState.Success(current.copy(squad = partialSquad))
                                    }
                                }
                            }.getOrNull() ?: return@launch
                            val current = (_teamDetailState.value as? UiState.Success)?.data
                            if (current != null && current.id == team.id) {
                                _teamDetailState.value = UiState.Success(current.copy(squad = enrichedSquad))
                            }
                        }
                    }
                }
                .onFailure { _teamDetailState.value = UiState.Error("No se pudo cargar la ficha del equipo.") }
        }
    }

    fun closeTeam() {
        _teamDetailState.value = null
    }

    fun openPlayer(
        playerId: String,
        name: String,
        leagueHint: String = "",
        yearHint: Int? = null,
        clubIdHint: String? = null,
        clubNameHint: String = "",
        isRfef: Boolean = false,
        fromTeam: Triple<String, String, String>? = null
    ) {
        returnTeamContext = fromTeam
        currentPlayerArgs = PlayerOpenArgs(playerId, name, leagueHint, yearHint, clubIdHint, clubNameHint, isRfef)
        viewModelScope.launch {
            _playerProfileState.value = UiState.Loading
            runCatching {
                repository.openPlayer(playerId, name, leagueHint, yearHint, clubIdHint, clubNameHint, isRfef)
            }
                .onSuccess { _playerProfileState.value = UiState.Success(it) }
                .onFailure { _playerProfileState.value = UiState.Error("No se pudo cargar la ficha de $name.") }
        }
    }

    fun changePlayerScope(leagueId: String, year: Int, scopeId: String? = null) {
        val args = currentPlayerArgs ?: return
        val existing = (_playerProfileState.value as? UiState.Success)?.data
        val selectedOption = existing?.scopeOptions?.firstOrNull {
            if (!scopeId.isNullOrBlank()) it.id == scopeId
            else it.leagueId == leagueId
        }
        val effectiveLeague = selectedOption?.leagueId ?: leagueId
        val isTeamSwitch = selectedOption != null && selectedOption.id != existing?.activeScopeId
        val validYears = repository.yearsForScopeOption(selectedOption, existing?.activeSeasonYear ?: year)
        val targetYear = if (isTeamSwitch) {
            validYears.firstOrNull() ?: year
        } else if (validYears.isNotEmpty() && year !in validYears) {
            validYears.first()
        } else {
            year
        }

        if (existing != null && (effectiveLeague.isBlank() || effectiveLeague.startsWith("rfef") || existing.isRfef)) {
            _playerProfileState.value = UiState.Success(
                existing.copy(
                    clubId = selectedOption?.clubId ?: existing.clubId,
                    clubName = selectedOption?.teamName?.ifBlank { existing.clubName } ?: existing.clubName,
                    activeLeagueId = effectiveLeague.ifBlank { existing.activeLeagueId },
                    activeSeasonYear = targetYear,
                    availableYears = validYears.ifEmpty { listOf(targetYear) },
                    stats = if (selectedOption == null || selectedOption.id == existing.activeScopeId) existing.stats else null,
                    activeScopeId = selectedOption?.id ?: existing.activeScopeId,
                    careerLoading = false
                )
            )
            return
        }

        viewModelScope.launch {
            if (existing != null) {
                _playerProfileState.value = UiState.Success(
                    existing.copy(
                        activeScopeId = selectedOption?.id ?: existing.activeScopeId,
                        clubId = selectedOption?.clubId ?: existing.clubId,
                        clubName = selectedOption?.teamName?.ifBlank { existing.clubName } ?: existing.clubName,
                        activeLeagueId = effectiveLeague,
                        activeSeasonYear = targetYear,
                        availableYears = validYears.ifEmpty { existing.availableYears },
                        careerLoading = true
                    )
                )
            } else {
                _playerProfileState.value = UiState.Loading
            }
            val nationalAlternates = if (selectedOption?.isNational == true) {
                listOf("uefa.euro", "fifa.world", "uefa.nations", "conmebol.america", "fifa.worldq.uefa", "fifa.worldq.conmebol")
            } else {
                emptyList()
            }
            runCatching {
                val updated = repository.espn.loadPlayerProfile(
                    playerId = args.id,
                    playerNameHint = existing?.name ?: args.name,
                    leagueHint = effectiveLeague,
                    seasonYearHint = targetYear,
                    clubIdHint = selectedOption?.clubId,
                    clubNameHint = selectedOption?.teamName.orEmpty(),
                    allowPrevYearFallback = isTeamSwitch,
                    alternateLeagues = nationalAlternates
                )
                val resolvedYears = repository.yearsForScopeOption(selectedOption, updated.activeSeasonYear)
                val resolvedPhoto = existing?.photoUrl?.takeIf { it.isNotBlank() } ?: updated.photoUrl
                val resolvedFallback = existing?.fallbackPhotoUrl?.takeIf { it.isNotBlank() } ?: updated.fallbackPhotoUrl
                updated.copy(
                    photoUrl = resolvedPhoto,
                    fallbackPhotoUrl = resolvedFallback,
                    clubId = selectedOption?.clubId ?: updated.clubId ?: existing?.clubId,
                    clubName = selectedOption?.teamName?.ifBlank { updated.clubName }
                        ?: updated.clubName.ifBlank { existing?.clubName.orEmpty() },
                    nationality = updated.nationality.ifBlank { existing?.nationality.orEmpty() },
                    age = updated.age ?: existing?.age,
                    position = updated.position.ifBlank { existing?.position.orEmpty() },
                    availableLeagues = existing?.availableLeagues?.ifEmpty { updated.availableLeagues } ?: updated.availableLeagues,
                    availableYears = resolvedYears.ifEmpty { updated.availableYears },
                    career = existing?.career.orEmpty(),
                    activeScopeId = selectedOption?.id ?: existing?.activeScopeId.orEmpty(),
                    scopeOptions = existing?.scopeOptions.orEmpty(),
                    careerLoading = false
                )
            }
                .onSuccess { _playerProfileState.value = UiState.Success(it) }
                .onFailure {
                    if (existing != null) {
                        _playerProfileState.value = UiState.Success(
                            existing.copy(
                                clubId = selectedOption?.clubId ?: existing.clubId,
                                clubName = selectedOption?.teamName?.ifBlank { existing.clubName } ?: existing.clubName,
                                activeLeagueId = effectiveLeague,
                                activeSeasonYear = targetYear,
                                availableYears = validYears.ifEmpty { existing.availableYears },
                                stats = null,
                                activeScopeId = selectedOption?.id ?: existing.activeScopeId,
                                careerLoading = false
                            )
                        )
                    } else {
                        _playerProfileState.value = UiState.Error("Sin datos para $effectiveLeague en $targetYear.")
                    }
                }
        }
    }

    fun closePlayer() {
        _playerProfileState.value = null
        val ret = returnTeamContext
        returnTeamContext = null
        if (ret != null) {
            openTeam(ret.first, ret.second, ret.third)
        }
    }

    fun hasReturnTeam(): Boolean = returnTeamContext != null

    fun selectComparatorPlayer(isLeft: Boolean, searchResult: PlayerSearchResult) {
        viewModelScope.launch {
            runCatching {
                repository.openPlayer(
                    playerId = searchResult.id,
                    name = searchResult.name,
                    leagueHint = searchResult.defaultLeague,
                    isRfef = searchResult.isRfef
                )
            }.onSuccess { profile ->
                if (isLeft) _comparatorLeft.value = profile
                else _comparatorRight.value = profile
            }
        }
    }

    fun clearComparator() {
        _comparatorLeft.value = null
        _comparatorRight.value = null
    }

    fun getPlayerPhotoUrl(id: String, isRfef: Boolean): String =
        if (isRfef) FotMobRfefService.playerPhoto(id) else ""

    fun askInSearchAiMenu(query: String, activeLeagueId: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        ensureNationalCatalogLoaded()
        searchAiJob?.cancel()
        _searchAiQuery.value = clean
        _searchAiOpen.value = true
        _searchAiState.value = AiStreamUpdate.Loading("Consultando datos en directo de FGFootBall…")
        searchAiJob = viewModelScope.launch {
            try {
                aiService.streamAsk(
                    query = clean,
                    history = emptyList(),
                    activeLeagueId = activeLeagueId,
                    teamCatalog = _teamCatalog.value
                ).collect { update ->
                    _searchAiState.value = update
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _searchAiState.value = AiStreamUpdate.Error(
                    e.localizedMessage ?: "No se pudo consultar al asistente IA."
                )
            }
        }
    }

    fun closeSearchAiMenu() {
        searchAiJob?.cancel()
        _searchAiOpen.value = false
    }

    fun continueSearchInAiTab() {
        val query = _searchAiQuery.value.trim()
        val success = _searchAiState.value as? AiStreamUpdate.Success
        if (query.isNotBlank() && success != null) {
            val existingLastUser = _aiChatMessages.value.lastOrNull { it.isUser }?.text
            if (existingLastUser != query) {
                val ts = System.currentTimeMillis()
                _aiChatMessages.value = _aiChatMessages.value + listOf(
                    AiChatMessage(id = "u_$ts", isUser = true, text = query),
                    AiChatMessage(
                        id = "a_${ts + 1}",
                        isUser = false,
                        text = success.text,
                        modelUsed = success.modelUsed,
                        matchedTeams = success.matchedTeams,
                        matchedMatches = success.matchedMatches,
                        contextLabel = success.contextLabel
                    )
                )
            }
        } else if (query.isNotBlank()) {
            _aiTabInput.value = query
        }
        closeSearchAiMenu()
    }

    fun updateAiTabInput(value: String) {
        _aiTabInput.value = value
    }

    fun sendAiTabMessage(query: String, activeLeagueId: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        ensureNationalCatalogLoaded()
        aiChatJob?.cancel()

        val historyBeforeTurn = _aiChatMessages.value
        val ts = System.currentTimeMillis()
        _aiChatMessages.value = historyBeforeTurn + AiChatMessage(
            id = "u_$ts",
            isUser = true,
            text = clean
        )
        _aiTabInput.value = ""
        _aiChatStreamingState.value = AiStreamUpdate.Loading("Consultando datos en directo de FGFootBall…")

        aiChatJob = viewModelScope.launch {
            try {
                aiService.streamAsk(
                    query = clean,
                    history = historyBeforeTurn,
                    activeLeagueId = activeLeagueId,
                    teamCatalog = _teamCatalog.value
                ).collect { update ->
                    when (update) {
                        is AiStreamUpdate.Loading, is AiStreamUpdate.Streaming -> {
                            _aiChatStreamingState.value = update
                        }
                        is AiStreamUpdate.Success -> {
                            _aiChatMessages.value = _aiChatMessages.value + AiChatMessage(
                                id = "a_${System.currentTimeMillis()}",
                                isUser = false,
                                text = update.text,
                                modelUsed = update.modelUsed,
                                matchedTeams = update.matchedTeams,
                                matchedMatches = update.matchedMatches,
                                contextLabel = update.contextLabel
                            )
                            _aiChatStreamingState.value = null
                        }
                        is AiStreamUpdate.Error -> {
                            _aiChatMessages.value = _aiChatMessages.value + AiChatMessage(
                                id = "e_${System.currentTimeMillis()}",
                                isUser = false,
                                text = update.message,
                                isError = true
                            )
                            _aiChatStreamingState.value = null
                        }
                    }
                }
            } catch (e: CancellationException) {
                _aiChatStreamingState.value = null
                throw e
            } catch (e: Exception) {
                _aiChatMessages.value = _aiChatMessages.value + AiChatMessage(
                    id = "e_${System.currentTimeMillis()}",
                    isUser = false,
                    text = e.localizedMessage ?: "No se pudo conectar con la IA.",
                    isError = true
                )
                _aiChatStreamingState.value = null
            }
        }
    }

    fun clearAiChat() {
        aiChatJob?.cancel()
        _aiChatStreamingState.value = null
        _aiChatMessages.value = emptyList()
    }
}
