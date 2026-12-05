package com.example.data.repository

import android.content.Context
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.remote.EspnService
import com.example.data.remote.FotMobRfefService
import com.example.data.remote.NewsTranslator
import com.example.data.remote.PlayerMediaAndCareerService
import com.example.data.remote.RfefSeasonBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class FootballRepository(context: Context) {
    private val appContext = context.applicationContext
    val context: Context get() = appContext
    private val db = AppDatabase.getInstance(appContext)
    private val dao = db.favoritesDao()
    private val youthLogosPrefs = appContext.getSharedPreferences("fgfootball_youth_logos", Context.MODE_PRIVATE)
    val prefs = PreferencesRepository(appContext)
    val espn = EspnService()
    val rfef = FotMobRfefService(appContext)
    val playerMedia = PlayerMediaAndCareerService(rfef)

    companion object {
        @Volatile
        private var INSTANCE: FootballRepository? = null

        fun getInstance(context: Context): FootballRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: FootballRepository(context.applicationContext).also { INSTANCE = it }
            }

        private val isoUtcFmt = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
        }

        private val ymdFmt = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyyMMdd", Locale.US)
        }

        private val CONMEBOL_ABBRS = setOf("ARG", "BRA", "URU", "COL", "CHI", "ECU", "PAR", "PER", "VEN", "BOL")
        private val UEFA_ABBRS = setOf(
            "ESP", "GER", "FRA", "ENG", "POR", "ITA", "NED", "BEL", "CRO", "SUI",
            "DEN", "SWE", "NOR", "POL", "AUT", "HUN", "CZE", "TUR", "GRE", "SCO",
            "WAL", "IRL", "SRB", "UKR", "ROU", "SVK", "SVN", "GEO", "FIN", "ISL", "ALB", "BIH"
        )

        private val CLUB_KEY_ALIASES = mapOf(
            "paris saint germain" to "paris saint germain",
            "paris saint-germain" to "paris saint germain",
            "psg" to "paris saint germain",
            "bayern de munich" to "bayern munich",
            "bayern munchen" to "bayern munich",
            "inter de milan" to "internazionale",
            "inter milan" to "internazionale",
            "inter" to "internazionale",
            "atletico de madrid" to "atletico madrid",
            "club atletico de madrid" to "atletico madrid",
            "monaco" to "as monaco",
            "milan" to "ac milan",
            "napoles" to "napoli",
            "oporto" to "fc porto",
            "porto" to "fc porto",
            "sporting de portugal" to "sporting cp",
            "sporting clube de portugal" to "sporting cp",
            "sporting lisboa" to "sporting cp",
            "dortmund" to "borussia dortmund",
            "leverkusen" to "bayer leverkusen",
            "bayer 04 leverkusen" to "bayer leverkusen",
            "bayer 04 leverkusen fussball" to "bayer leverkusen",
            "1 fsv mainz 05" to "mainz",
            "fsv mainz 05" to "mainz",
            "mainz 05" to "mainz",
            "1 cologne" to "fc cologne",
            "1 koln" to "fc cologne",
            "koln" to "fc cologne",
            "colonia" to "fc cologne",
            "1 colonia" to "fc cologne",
            "tsg 1899 hoffenheim" to "hoffenheim",
            "1899 hoffenheim" to "hoffenheim",
            "hamburger" to "hamburg",
            "hamburgo" to "hamburg",
            "olympique de marsella" to "marseille",
            "olympique marsella" to "marseille",
            "marsella" to "marseille",
            "olympique de lyon" to "lyon",
            "olympique lyon" to "lyon",
            "rennes" to "stade rennais",
            "athletic de bilbao" to "athletic club",
            "athletic bilbao" to "athletic club",
            "athletic club de bilbao" to "athletic club",
            "celta de vigo" to "celta vigo",
            "real club celta de vigo" to "celta vigo",
            "real celta de vigo" to "celta vigo",
            "celta" to "celta vigo",
            "celta de vigo b" to "celta fortuna",
            "real club celta de vigo b" to "celta fortuna",
            "celta b" to "celta fortuna",
            "racing de santander" to "racing santander",
            "real racing club de santander" to "racing santander",
            "deportivo de la coruna" to "deportivo",
            "real club deportivo de la coruna" to "deportivo",
            "man city" to "manchester city",
            "man utd" to "manchester united",
            "spurs" to "tottenham hotspur",
            "tottenham" to "tottenham hotspur",
            "real betis balompie" to "real betis",
            "betis" to "real betis",
            "espanyol de barcelona" to "espanyol",
            "real club deportivo espanyol de barcelona" to "espanyol",
            "real club deportivo espanyol" to "espanyol",
            "mallorca" to "mallorca",
            "real club deportivo mallorca" to "mallorca",
            "real sociedad de futbol" to "real sociedad",
            "rayo vallecano de madrid" to "rayo vallecano",
            "alaves" to "alaves",
            "deportivo alaves" to "alaves",
            "real sporting de gijon" to "sporting gijon",
            "sporting de gijon" to "sporting gijon",
            "cultural y deportiva leonesa" to "cultural leonesa"
        )

        private val EXTERNAL_CLUB_LEAGUE_HINTS = mapOf(
            "ajax" to "ned.1",
            "psv" to "ned.1",
            "psv eindhoven" to "ned.1",
            "feyenoord" to "ned.1",
            "az alkmaar" to "ned.1",
            "twente" to "ned.1",
            "benfica" to "por.1",
            "fc porto" to "por.1",
            "sporting cp" to "por.1",
            "braga" to "por.1",
            "al nassr" to "ksa.1",
            "al-nassr" to "ksa.1",
            "al hilal" to "ksa.1",
            "al-hilal" to "ksa.1",
            "al ittihad" to "ksa.1",
            "al ahli" to "ksa.1",
            "inter miami" to "usa.1",
            "los angeles" to "usa.1",
            "la galaxy" to "usa.1",
            "lafc" to "usa.1",
            "new york city" to "usa.1",
            "river plate" to "arg.1",
            "boca juniors" to "arg.1",
            "independiente" to "arg.1",
            "racing club" to "arg.1",
            "san lorenzo" to "arg.1",
            "rosario central" to "arg.1",
            "newells old boys" to "arg.1",
            "flamengo" to "bra.1",
            "palmeiras" to "bra.1",
            "santos" to "bra.1",
            "corinthians" to "bra.1",
            "sao paulo" to "bra.1",
            "gremio" to "bra.1",
            "atletico mineiro" to "bra.1",
            "botafogo" to "bra.1",
            "galatasaray" to "tur.1",
            "fenerbahce" to "tur.1",
            "besiktas" to "tur.1",
            "trabzonspor" to "tur.1",
            "celtic" to "sco.1",
            "rangers" to "sco.1",
            "club brugge" to "bel.1",
            "anderlecht" to "bel.1",
            "genk" to "bel.1",
            "standard liege" to "bel.1",
            "america" to "mex.1",
            "guadalajara" to "mex.1",
            "chivas" to "mex.1",
            "tigres uanl" to "mex.1",
            "monterrey" to "mex.1",
            "cruz azul" to "mex.1",
            "real madrid castilla" to "rfef.1",
            "barcelona atletic" to "rfef.1",
            "bilbao athletic" to "rfef.1",
            "atletico madrileno" to "rfef.1",
            "sevilla atletico" to "rfef.1",
            "villarreal b" to "rfef.1",
            "real betis deportivo" to "rfef.1"
        )
    }

    val favoriteTeams: Flow<List<FavoriteTeamEntity>> = dao.observeTeams()
    val favoritePlayers: Flow<List<FavoritePlayerEntity>> = dao.observePlayers()
    val savedNews: Flow<List<SavedNewsEntity>> = dao.observeSavedNews()
    val favoriteYouthClubs: Flow<List<FavoriteYouthClubEntity>> = dao.observeYouthClubs()
    val alertLogs: Flow<List<AlertLogEntity>> = dao.observeAlerts()

    val userRumours: Flow<List<TransferItem>> = dao.observeRumours().map { list ->
        list.map { e ->
            TransferItem(
                id = "user-${e.uid}",
                title = e.title,
                description = e.description,
                status = runCatching { TransferStatus.valueOf(e.statusName) }.getOrDefault(TransferStatus.RUMOUR),
                dateIso = e.dateIso,
                source = e.source,
                isUserSubmitted = true
            )
        }
    }

    val savedLineups: Flow<List<TacticalLineup>> = dao.observeLineups().map { list ->
        list.map { e ->
            val nodes = buildList {
                runCatching {
                    val arr = JSONArray(e.playersJson)
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(
                            TacticalPlayerNode(
                                id = o.optString("id"),
                                label = o.optString("label"),
                                number = o.optString("number"),
                                xFraction = o.optDouble("x", 0.5).toFloat(),
                                yFraction = o.optDouble("y", 0.5).toFloat()
                            )
                        )
                    }
                }
            }
            TacticalLineup(
                id = e.id,
                name = e.name,
                formation = e.formation,
                side = e.side,
                teamName = e.teamName,
                players = nodes,
                createdAt = e.createdAt
            )
        }
    }

    suspend fun toggleFavoriteTeam(
        id: String,
        name: String,
        shortName: String,
        logo: String,
        leagueId: String,
        isRfef: Boolean,
        currentlyFollowing: Boolean
    ) {
        if (currentlyFollowing) dao.deleteTeam(id)
        else dao.insertTeam(FavoriteTeamEntity(id, name, shortName, logo, leagueId, isRfef))
    }

    suspend fun toggleFavoritePlayer(
        id: String,
        name: String,
        detail: String,
        leagueId: String,
        photoUrl: String,
        isRfef: Boolean,
        currentlyFollowing: Boolean
    ) {
        if (currentlyFollowing) dao.deletePlayer(id)
        else dao.insertPlayer(FavoritePlayerEntity(id, name, detail, leagueId, photoUrl, isRfef))
    }

    suspend fun toggleSavedNews(article: NewsArticle, currentlySaved: Boolean) {
        if (currentlySaved) dao.deleteSavedNews(article.id)
        else dao.insertSavedNews(
            SavedNewsEntity(
                id = article.id,
                title = article.title,
                description = article.description,
                dateIso = article.dateIso,
                imageUrl = article.imageUrl,
                articleUrl = article.articleUrl,
                byline = article.byline
            )
        )
    }

    suspend fun toggleYouthClub(name: String, categoryTitle: String, currentlySaved: Boolean) {
        if (currentlySaved) dao.deleteYouthClub(name)
        else dao.insertYouthClub(FavoriteYouthClubEntity(name, categoryTitle))
    }

    suspend fun addRumour(title: String, description: String, status: TransferStatus) {
        dao.insertRumour(
            UserRumourEntity(
                title = title.trim(),
                description = description.trim(),
                statusName = status.name,
                source = "Comunidad FGFootBall",
                dateIso = isoUtcFmt.get()!!.format(Date())
            )
        )
    }

    suspend fun deleteRumour(id: String) {
        val uid = id.removePrefix("user-").toLongOrNull() ?: return
        dao.deleteRumour(uid)
    }

    suspend fun saveTacticalLineup(lineup: TacticalLineup) {
        val arr = JSONArray()
        lineup.players.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("label", p.label)
                    .put("number", p.number)
                    .put("x", p.xFraction.toDouble())
                    .put("y", p.yFraction.toDouble())
            )
        }
        dao.insertLineup(
            SavedLineupEntity(
                name = lineup.name,
                formation = lineup.formation,
                side = lineup.side,
                teamName = lineup.teamName,
                playersJson = arr.toString()
            )
        )
    }

    suspend fun deleteTacticalLineup(id: Long) = dao.deleteLineup(id)

    suspend fun logGoalAlert(id: String, message: String) {
        dao.insertAlert(AlertLogEntity(id, message, System.currentTimeMillis()))
    }

    suspend fun clearAlerts() = dao.clearAlerts()

    suspend fun loadHomeScoreboardProgressive(
        leagueId: String,
        onPartial: suspend (List<MatchEvent>, Boolean) -> Unit
    ): Pair<List<MatchEvent>, Boolean> = withContext(Dispatchers.Default) {
        if (leagueId == "esp.1") {
            val esp1Def = async { runCatching { espn.scoreboard("esp.1").second }.getOrDefault(emptyList()) }
            val esp2Def = async { runCatching { espn.scoreboard("esp.2").second }.getOrDefault(emptyList()) }
            val fastRfef1Def = async { runCatching { rfef.loadFastCachedOrSnapshot("rfef.1") }.getOrNull() }
            val fastRfef2Def = async { runCatching { rfef.loadFastCachedOrSnapshot("rfef.2") }.getOrNull() }

            val esp1 = esp1Def.await()
            val esp2 = esp2Def.await()
            val fastRfef1 = fastRfef1Def.await()
            val fastRfef2 = fastRfef2Def.await()

            val partialList = buildList {
                addAll(esp1)
                addAll(esp2)
                addAll(pickClosestWindow(fastRfef1?.events.orEmpty()))
                addAll(pickClosestWindow(fastRfef2?.events.orEmpty()))
            }
            val partialFallback = (fastRfef1?.isFallback == true) || (fastRfef2?.isFallback == true)
            onPartial(partialList, partialFallback)

            // Refresh live RFEF bundles sequentially after partial UI emission to avoid cold-start CPU/network stampede
            val rfef1Bundle = runCatching { rfef.loadRfefSeason("rfef.1") }.getOrNull() ?: fastRfef1
            val rfef2Bundle = runCatching { rfef.loadRfefSeason("rfef.2") }.getOrNull() ?: fastRfef2
            val combined = buildList {
                addAll(esp1)
                addAll(esp2)
                addAll(pickClosestWindow(rfef1Bundle?.events.orEmpty()))
                addAll(pickClosestWindow(rfef2Bundle?.events.orEmpty()))
            }
            val anyFallback = (rfef1Bundle?.isFallback == true) || (rfef2Bundle?.isFallback == true)
            return@withContext combined to anyFallback
        }
        loadHomeScoreboard(leagueId)
    }

    suspend fun loadHomeScoreboard(leagueId: String): Pair<List<MatchEvent>, Boolean> = withContext(Dispatchers.Default) {
        if (leagueId == "esp.1") {
            val esp1Def = async { runCatching { espn.scoreboard("esp.1").second }.getOrNull() }
            val esp2Def = async { runCatching { espn.scoreboard("esp.2").second }.getOrDefault(emptyList()) }
            val rfef1Def = async { runCatching { rfef.loadRfefSeason("rfef.1") }.getOrNull() }
            val rfef2Def = async { runCatching { rfef.loadRfefSeason("rfef.2") }.getOrNull() }

            val esp1 = esp1Def.await() ?: emptyList()
            val esp2 = esp2Def.await()
            val rfef1Bundle = rfef1Def.await()
            val rfef2Bundle = rfef2Def.await()

            val combined = buildList {
                addAll(esp1)
                addAll(esp2)
                addAll(pickClosestWindow(rfef1Bundle?.events.orEmpty()))
                addAll(pickClosestWindow(rfef2Bundle?.events.orEmpty()))
            }
            val anyFallback = (rfef1Bundle?.isFallback == true) || (rfef2Bundle?.isFallback == true)
            return@withContext combined to anyFallback
        }
        if (leagueId.startsWith("rfef")) {
            val bundle = rfef.loadRfefSeason(leagueId)
            val recentOrUpcoming = pickClosestWindow(bundle.events)
            recentOrUpcoming to bundle.isFallback
        } else {
            val events = espn.scoreboard(leagueId).second
            events to false
        }
    }

    suspend fun loadScoreboardByDate(leagueId: String, dateYmd: String?): Pair<List<MatchEvent>, Boolean> = withContext(Dispatchers.Default) {
        if (leagueId == "esp.1") {
            val esp1Def = async { runCatching { espn.scoreboard("esp.1", dateYmd).second }.getOrDefault(emptyList()) }
            val esp2Def = async { runCatching { espn.scoreboard("esp.2", dateYmd).second }.getOrDefault(emptyList()) }
            val rfef1Def = async { runCatching { rfef.loadRfefSeason("rfef.1") }.getOrNull() }
            val rfef2Def = async { runCatching { rfef.loadRfefSeason("rfef.2") }.getOrNull() }

            val esp1 = esp1Def.await()
            val esp2 = esp2Def.await()
            val rfef1Bundle = rfef1Def.await()
            val rfef2Bundle = rfef2Def.await()

            fun filterRfef(bundle: RfefSeasonBundle?): List<MatchEvent> {
                val all = bundle?.events.orEmpty()
                return if (dateYmd == null) pickClosestWindow(all)
                else all.filter { formatYmd(it.epochMs) == dateYmd }
            }

            val combined = buildList {
                addAll(esp1)
                addAll(esp2)
                addAll(filterRfef(rfef1Bundle))
                addAll(filterRfef(rfef2Bundle))
            }
            val anyFallback = (rfef1Bundle?.isFallback == true) || (rfef2Bundle?.isFallback == true)
            return@withContext combined to anyFallback
        }
        if (leagueId.startsWith("rfef")) {
            val bundle = rfef.loadRfefSeason(leagueId)
            val filtered = if (dateYmd == null) {
                pickClosestWindow(bundle.events)
            } else {
                bundle.events.filter { formatYmd(it.epochMs) == dateYmd }
            }
            filtered to bundle.isFallback
        } else {
            espn.scoreboard(leagueId, dateYmd).second to false
        }
    }

    suspend fun loadRfefBundle(leagueId: String, forceRefresh: Boolean = false): RfefSeasonBundle =
        rfef.loadRfefSeason(leagueId, forceRefresh)

    suspend fun loadNationalTeams(leagueId: String): List<TeamCatalogEntry> =
        espn.competitionTeams(leagueId)

    suspend fun loadStandingsAndGames(
        leagueId: String
    ): Pair<StandingsResult, List<MatchEvent>> = withContext(Dispatchers.Default) {
        if (leagueId.startsWith("rfef")) {
            val bundle = rfef.loadRfefSeason(leagueId)
            val rows = bundle.tablesByGroup[1].orEmpty()
            return@withContext StandingsResult(
                leagueId = leagueId,
                seasonDisplay = "2026–27",
                groupName = "Grupo 1",
                rows = rows,
                isFallback = bundle.isFallback,
                updatedAt = bundle.updatedAt
            ) to bundle.events
        }
        val stDef = async { espn.standings(leagueId) }
        val gmDef = async { runCatching { espn.seasonGames(leagueId) }.getOrDefault(emptyList()) }
        stDef.await() to gmDef.await()
    }

    suspend fun loadNews(leagueId: String, lang: String = "es"): List<NewsArticle> = withContext(Dispatchers.Default) {
        val effective = if (leagueId.startsWith("rfef")) "esp.1" else leagueId
        val articles = espn.news(effective, 30)
        NewsTranslator.translateNews(articles, lang)
    }

    suspend fun loadTransfers(leagueId: String, lang: String = "es"): List<TransferItem> = withContext(Dispatchers.Default) {
        val effective = if (leagueId.startsWith("rfef")) "esp.1" else leagueId
        val articles = espn.news(effective, 35)
        val filtered = articles.mapNotNull { a ->
            val txt = "${a.title} ${a.description} ${a.categories.joinToString(" ")}".lowercase(Locale.ROOT)
            val isTransfer = txt.containsAny(
                "fichaj", "traspas", "cesión", "cesion", "refuerz", "contrato", "renueva",
                "transfer", "sign", "signing", "loan", "deal", "rumor", "rumour", "target", "bid"
            )
            if (!isTransfer) return@mapNotNull null
            val status = when {
                txt.containsAny("oficial", "confirm", "signs", "signed", "completed", "renueva", "done deal") ->
                    TransferStatus.CONFIRMED
                txt.containsAny("rumor", "rumour", "link", "interest", "interesa", "pretende", "suena") ->
                    TransferStatus.RUMOUR
                else -> TransferStatus.SCOUTING
            }
            TransferItem(
                id = a.id,
                title = a.title,
                description = a.description,
                status = status,
                dateIso = a.dateIso,
                source = a.byline,
                imageUrl = a.imageUrl,
                url = a.articleUrl
            )
        }
        val baseList = if (filtered.isNotEmpty()) filtered else articles.take(8).map { a ->
            TransferItem(
                id = a.id,
                title = a.title,
                description = a.description,
                status = TransferStatus.SCOUTING,
                dateIso = a.dateIso,
                source = a.byline,
                imageUrl = a.imageUrl,
                url = a.articleUrl
            )
        }
        NewsTranslator.translateTransfers(baseList, lang)
    }

    suspend fun searchPlayersEnriched(query: String): List<PlayerSearchResult> = withContext(Dispatchers.Default) {
        val espnDef = async { runCatching { espn.searchPlayers(query) }.getOrDefault(emptyList()) }
        val fmDef = async { runCatching { playerMedia.searchFotMobPlayers(query) }.getOrDefault(emptyList()) }
        val espnList = espnDef.await()
        val fmList = fmDef.await()

        val merged = LinkedHashMap<String, PlayerSearchResult>()
        fun normName(s: String) = java.text.Normalizer.normalize(s.trim().lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        espnList.forEach { p -> merged[normName(p.name)] = p }
        fmList.forEach { p ->
            val k = normName(p.name)
            val prev = merged[k]
            if (prev == null) {
                merged[k] = p
            } else if (prev.photoUrl.isBlank() && p.photoUrl.isNotBlank()) {
                merged[k] = prev.copy(photoUrl = p.photoUrl)
            }
        }

        merged.values.take(24).map { item ->
            async {
                val primary = com.example.data.remote.HttpClientProvider.normalizeHttps(item.photoUrl)
                val baseFallback = com.example.data.remote.HttpClientProvider.normalizeHttps(item.fallbackPhotoUrl)
                val espnCand = EspnService.espnPlayerPhoto(item.id.removePrefix("fm:"))
                val initialCands = listOf(primary, baseFallback, espnCand)
                    .map { com.example.data.remote.HttpClientProvider.normalizeHttps(it) }
                    .filter { it.isNotBlank() }
                    .distinct()
                val validInitial = initialCands.firstOrNull { url ->
                    runCatching { com.example.data.remote.HttpClientProvider.urlExists(url) }.getOrDefault(false)
                }
                if (!validInitial.isNullOrBlank()) {
                    item.copy(photoUrl = validInitial, fallbackPhotoUrl = initialCands.firstOrNull { it != validInitial }.orEmpty())
                } else {
                    val resolved = com.example.data.remote.HttpClientProvider.normalizeHttps(
                        runCatching { playerMedia.resolveQuickPhoto(item.name, item.detail) }.getOrNull().orEmpty()
                    )
                    if (resolved.isNotBlank()) {
                        item.copy(
                            photoUrl = resolved,
                            fallbackPhotoUrl = initialCands.firstOrNull().orEmpty()
                        )
                    } else {
                        item.copy(photoUrl = primary, fallbackPhotoUrl = baseFallback)
                    }
                }
            }
        }.awaitAll()
    }

    suspend fun searchYouthPlayers(query: String): List<PlayerSearchResult> = coroutineScope {
        val clean = query.trim()
        if (clean.length < 2) return@coroutineScope emptyList()
        val normQ = java.text.Normalizer.normalize(clean.lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

        val baseDef = async { searchPlayersEnriched(clean) }
        val isClubLike = getYouthClubs().any {
            val n = java.text.Normalizer.normalize(it.name.lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            n.contains(normQ) || normQ.contains(n.take(5))
        }
        val extraQueries = buildList {
            if (!normQ.contains("promesas") && !normQ.contains("juvenil")) {
                add("$clean Promesas")
                if (isClubLike) add("$clean B")
            }
        }.take(2)
        val extraDefs = extraQueries.map { eq ->
            async { runCatching { playerMedia.searchFotMobPlayers(eq) }.getOrDefault(emptyList()) }
        }

        val combined = LinkedHashMap<String, PlayerSearchResult>()
        (baseDef.await() + extraDefs.awaitAll().flatten()).forEach { p ->
            combined.putIfAbsent("${p.id}:${p.name.lowercase(Locale.ROOT)}", p)
        }
        val cylKeywords = listOf(
            "valladolid", "promesas", "burgos", "mirandes", "ponferradina", "cultural", "leonesa",
            "unionistas", "salamanca", "zamora", "numancia", "segoviana", "palencia", "avila",
            "tordesillas", "arandina", "astorga", "parquesol", "laguna", "simancas", "juvenil",
            "cantera", "u19", "sub-19", "sub-21", "u21", "b", "atletico"
        )
        combined.values.sortedByDescending { p ->
            val txt = "${p.name} ${p.detail}".lowercase(Locale.ROOT)
            val cylScore = if (cylKeywords.any { k -> Regex("\\b$k\\b").containsMatchIn(txt) }) 10 else 0
            val photoScore = if (p.photoUrl.isNotBlank()) 3 else 0
            cylScore + photoScore
        }.take(18)
    }

    suspend fun searchTeams(query: String): List<TeamCatalogEntry> =
        espn.searchTeams(query)

    suspend fun loadLeadersForLeague(leagueId: String): LeagueLeaders {
        if (leagueId.startsWith("rfef")) {
            val rfefLeaders = runCatching { rfef.loadRfefLeagueLeaders(leagueId) }.getOrNull()
            if (rfefLeaders != null && (rfefLeaders.scorers.isNotEmpty() || rfefLeaders.assisters.isNotEmpty())) {
                return rfefLeaders
            }
            return espn.leaders("esp.1")
        }
        return espn.leaders(leagueId)
    }

    suspend fun enrichLeadersPhotos(leaders: LeagueLeaders): LeagueLeaders = coroutineScope {
        suspend fun enrichList(entries: List<LeaderEntry>): List<LeaderEntry> {
            val out = entries.toMutableList()
            for (start in out.indices step 8) {
                val end = minOf(start + 8, out.size)
                val batch = (start until end).map { idx ->
                    async {
                        val entry = out[idx]
                        val primary = com.example.data.remote.HttpClientProvider.normalizeHttps(
                            entry.photoUrl.ifBlank { EspnService.espnPlayerPhoto(entry.id.removePrefix("fm:")) }
                        )
                        val backup = com.example.data.remote.HttpClientProvider.normalizeHttps(
                            entry.fallbackPhotoUrl.ifBlank { EspnService.espnPlayerPhoto(entry.id.removePrefix("fm:")) }
                        )
                        val initialValid = listOf(primary, backup).filter { it.isNotBlank() }.distinct().firstOrNull { url ->
                            runCatching { com.example.data.remote.HttpClientProvider.urlExists(url) }.getOrDefault(false)
                        }
                        if (!initialValid.isNullOrBlank()) {
                            idx to entry.copy(photoUrl = initialValid, fallbackPhotoUrl = backup.ifBlank { primary })
                        } else {
                            val quick = com.example.data.remote.HttpClientProvider.normalizeHttps(
                                runCatching { playerMedia.resolveQuickPhoto(entry.name, entry.team) }.getOrNull().orEmpty()
                            )
                            idx to entry.copy(
                                photoUrl = quick.ifBlank { primary },
                                fallbackPhotoUrl = primary.ifBlank { backup }
                            )
                        }
                    }
                }.awaitAll()
                batch.forEach { (idx, updated) -> out[idx] = updated }
            }
            return out
        }

        val scorersDef = async { enrichList(leaders.scorers) }
        val assistersDef = async { enrichList(leaders.assisters) }
        leaders.copy(
            scorers = scorersDef.await(),
            assisters = assistersDef.await()
        )
    }

    suspend fun enrichSquadPhotos(
        squad: List<SquadPlayer>,
        teamName: String,
        fotmobTeamIdHint: String = "",
        onBatchUpdated: suspend (List<SquadPlayer>) -> Unit = {}
    ): List<SquadPlayer> = coroutineScope {
        if (squad.isEmpty()) return@coroutineScope squad
        val clubMap = runCatching {
            playerMedia.resolveClubSquadPhotoMap(teamName, fotmobTeamIdHint)
        }.getOrDefault(emptyMap())

        val out = squad.toMutableList()
        // Resolve top scorers/assisters (shown on Statistics tab "Máximos realizadores") in the very first batch
        val prioritizedIndices = out.indices.sortedWith(
            compareByDescending<Int> { (out[it].stats.goals ?: 0) * 3 + (out[it].stats.assists ?: 0) }
                .thenBy { out[it].photoUrl.isNotBlank() }
                .thenBy { it }
        )
        for (start in prioritizedIndices.indices step 6) {
            val end = minOf(start + 6, prioritizedIndices.size)
            val batch = (start until end).map { pos ->
                val idx = prioritizedIndices[pos]
                async {
                    val p = out[idx]
                    val cleanId = p.id.removePrefix("fm:").removePrefix("tsdb:")
                    val rosterHits = playerMedia.matchCandidatesFromRosterMap(p.name, clubMap)
                    val espnFallback = if (cleanId.all(Char::isDigit)) EspnService.espnPlayerPhoto(cleanId) else ""
                    val candidates = (listOf(p.photoUrl, p.fallbackPhotoUrl) + rosterHits + listOf(espnFallback))
                        .map { com.example.data.remote.HttpClientProvider.normalizeHttps(it) }
                        .filter { it.isNotBlank() }
                        .distinct()
                    val validDirect = candidates.firstOrNull { url ->
                        runCatching { com.example.data.remote.HttpClientProvider.urlExists(url) }.getOrDefault(false)
                    }
                    if (!validDirect.isNullOrBlank()) {
                        val alt = candidates.firstOrNull { it != validDirect }.orEmpty()
                        idx to p.copy(photoUrl = validDirect, fallbackPhotoUrl = alt)
                    } else {
                        val quick = com.example.data.remote.HttpClientProvider.normalizeHttps(
                            runCatching { playerMedia.resolveQuickPhoto(p.name, teamName, clubMap) }.getOrNull().orEmpty()
                        )
                        idx to p.copy(
                            photoUrl = quick.ifBlank { candidates.firstOrNull().orEmpty() },
                            fallbackPhotoUrl = candidates.firstOrNull { it != quick }.orEmpty()
                        )
                    }
                }
            }.awaitAll()
            var changed = false
            batch.forEach { (idx, updated) ->
                if (updated != out[idx]) changed = true
                out[idx] = updated
            }
            if (changed) {
                onBatchUpdated(out.toList())
            }
        }
        out
    }

    suspend fun loadMatchDetail(event: MatchEvent): MatchDetail {
        if (event.isRfef) {
            runCatching { rfef.loadRfefMatchDetail(event) }.getOrNull()?.let { return it }
            return MatchDetail(event, event.venue, 0, emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        }
        return espn.matchSummary(event.leagueId, event)
    }

    suspend fun enrichMatchDetailPhotos(
        detail: MatchDetail,
        onUpdated: suspend (MatchDetail) -> Unit = {}
    ): MatchDetail = coroutineScope {
        if (detail.rosters.isEmpty()) return@coroutineScope detail
        val mapsByTeam = detail.rosters.map { roster ->
            async {
                val fmId = if (detail.event.isRfef) roster.teamId.substringAfterLast("-") else ""
                roster.teamId to runCatching {
                    playerMedia.resolveClubSquadPhotoMap(roster.teamName, fmId)
                }.getOrDefault(emptyMap())
            }
        }.awaitAll().toMap()

        val updatedRosters = detail.rosters.toMutableList()
        for (rIdx in updatedRosters.indices) {
            val roster = updatedRosters[rIdx]
            val clubMap = mapsByTeam[roster.teamId].orEmpty()
            val players = roster.players.toMutableList()
            for (start in players.indices step 6) {
                val end = minOf(start + 6, players.size)
                val batch = (start until end).map { pIdx ->
                    async {
                        val p = players[pIdx]
                        val cleanId = p.id.removePrefix("fm:")
                        val rosterHits = playerMedia.matchCandidatesFromRosterMap(p.name, clubMap)
                        val espnFallback = if (!p.isRfef && cleanId.isNotBlank() && cleanId.all(Char::isDigit)) {
                            EspnService.espnPlayerPhoto(cleanId)
                        } else ""
                        val candidates = (listOf(p.photoUrl, p.fallbackPhotoUrl) + rosterHits + listOf(espnFallback))
                            .map { com.example.data.remote.HttpClientProvider.normalizeHttps(it) }
                            .filter { it.isNotBlank() }
                            .distinct()
                        val validDirect = candidates.firstOrNull { url ->
                            runCatching { com.example.data.remote.HttpClientProvider.urlExists(url) }.getOrDefault(false)
                        }
                        if (!validDirect.isNullOrBlank()) {
                            pIdx to p.copy(photoUrl = validDirect, fallbackPhotoUrl = candidates.firstOrNull { it != validDirect }.orEmpty())
                        } else {
                            val quick = com.example.data.remote.HttpClientProvider.normalizeHttps(
                                runCatching { playerMedia.resolveQuickPhoto(p.name, roster.teamName, clubMap) }.getOrNull().orEmpty()
                            )
                            pIdx to p.copy(
                                photoUrl = quick.ifBlank { candidates.firstOrNull().orEmpty() },
                                fallbackPhotoUrl = candidates.firstOrNull { it != quick }.orEmpty()
                            )
                        }
                    }
                }.awaitAll()
                var changed = false
                batch.forEach { (pIdx, updatedP) ->
                    if (updatedP != players[pIdx]) changed = true
                    players[pIdx] = updatedP
                }
                if (changed) {
                    updatedRosters[rIdx] = roster.copy(players = players.toList())
                    onUpdated(detail.copy(rosters = updatedRosters.toList()))
                }
            }
        }
        detail.copy(rosters = updatedRosters.toList())
    }

    suspend fun openPlayer(
        playerId: String,
        name: String,
        leagueHint: String = "",
        yearHint: Int? = null,
        clubIdHint: String? = null,
        clubNameHint: String = "",
        isRfef: Boolean = false
    ): PlayerProfile = withContext(Dispatchers.Default) {
        val isTsdbId = playerId.startsWith("tsdb:")
        val effectiveRfef = isRfef || playerId.startsWith("fm:") || isTsdbId
        val cleanId = playerId.removePrefix("fm:").removePrefix("tsdb:")
        if (effectiveRfef) {
            val rfefProfile = if (!isTsdbId && cleanId.isNotBlank() && cleanId.all(Char::isDigit)) {
                rfef.loadRfefPlayerProfile(cleanId, name)
            } else null
            if (rfefProfile != null) {
                val baseOk = rfefProfile.photoUrl.isNotBlank() &&
                    runCatching { com.example.data.remote.HttpClientProvider.urlExists(rfefProfile.photoUrl) }.getOrDefault(false)
                val enriched = if (rfefProfile.career.isNotEmpty() && baseOk) {
                    rfefProfile
                } else {
                    val fallback = playerMedia.resolveMediaAndCareer(rfefProfile.name, rfefProfile.clubName.ifBlank { clubNameHint })
                    val bestPhoto = when {
                        baseOk -> rfefProfile.photoUrl
                        fallback.photoUrl.isNotBlank() -> fallback.photoUrl
                        else -> runCatching {
                            playerMedia.resolveQuickPhoto(rfefProfile.name, rfefProfile.clubName.ifBlank { clubNameHint })
                        }.getOrNull().orEmpty().ifBlank { rfefProfile.photoUrl }
                    }
                    rfefProfile.copy(
                        photoUrl = bestPhoto,
                        fallbackPhotoUrl = fallback.fallbackPhotoUrl.ifBlank { rfefProfile.photoUrl },
                        career = rfefProfile.career.ifEmpty { fallback.career },
                        nationality = rfefProfile.nationality.ifBlank { fallback.nationalityHint },
                        clubName = rfefProfile.clubName.ifBlank { fallback.clubHint }
                    )
                }
                return@withContext enrichPlayedScopeOptions(enriched)
            }
            if (isTsdbId || cleanId.isBlank() || !cleanId.all(Char::isDigit)) {
                val media = playerMedia.resolveMediaAndCareer(name, clubNameHint)
                val resolvedPhoto = media.photoUrl.ifBlank {
                    runCatching { playerMedia.resolveQuickPhoto(name, clubNameHint) }.getOrNull().orEmpty()
                }
                val synthetic = PlayerProfile(
                    id = playerId,
                    name = name,
                    photoUrl = resolvedPhoto,
                    fallbackPhotoUrl = media.fallbackPhotoUrl,
                    clubId = clubIdHint,
                    clubName = clubNameHint.ifBlank { media.clubHint },
                    nationality = media.nationalityHint,
                    age = null,
                    position = "",
                    activeLeagueId = leagueHint.ifBlank { "rfef.1" },
                    activeSeasonYear = yearHint ?: 2026,
                    availableLeagues = listOf(leagueHint.ifBlank { "rfef.1" }),
                    availableYears = listOf(2026),
                    stats = null,
                    career = media.career,
                    isRfef = true
                )
                return@withContext enrichPlayedScopeOptions(synthetic)
            }
        }
        val espnDef = async {
            espn.loadPlayerProfile(
                playerId = cleanId,
                playerNameHint = name,
                leagueHint = leagueHint,
                seasonYearHint = yearHint,
                clubIdHint = clubIdHint,
                clubNameHint = clubNameHint
            )
        }
        val mediaDef = async {
            playerMedia.resolveMediaAndCareer(name, clubNameHint)
        }

        val profile = espnDef.await()
        val media = mediaDef.await()

        val finalMedia = if (
            media.career.isEmpty() &&
            !profile.name.equals(name, ignoreCase = true)
        ) {
            playerMedia.resolveMediaAndCareer(profile.name, profile.clubName.ifBlank { clubNameHint })
        } else {
            media
        }

        val candidatePrimary = com.example.data.remote.HttpClientProvider.normalizeHttps(
            finalMedia.photoUrl.ifBlank { profile.photoUrl }
        )
        val candidateBackup = com.example.data.remote.HttpClientProvider.normalizeHttps(
            finalMedia.fallbackPhotoUrl.ifBlank { profile.photoUrl }
        )
        val candidateOk = candidatePrimary.isNotBlank() &&
            runCatching { com.example.data.remote.HttpClientProvider.urlExists(candidatePrimary) }.getOrDefault(false)
        val resolvedPhoto = if (candidateOk) {
            candidatePrimary
        } else {
            val quick = com.example.data.remote.HttpClientProvider.normalizeHttps(
                runCatching { playerMedia.resolveQuickPhoto(profile.name, profile.clubName.ifBlank { clubNameHint }) }
                    .getOrNull().orEmpty()
            )
            quick.ifBlank { candidatePrimary.ifBlank { candidateBackup } }
        }
        val finalFallback = listOf(candidateBackup, candidatePrimary, profile.photoUrl)
            .map { com.example.data.remote.HttpClientProvider.normalizeHttps(it) }
            .firstOrNull { it.isNotBlank() && it != resolvedPhoto }
            .orEmpty()

        val resolvedClubName = profile.clubName.ifBlank { finalMedia.clubHint }
        val baseProfile = profile.copy(
            photoUrl = resolvedPhoto,
            fallbackPhotoUrl = finalFallback,
            clubName = resolvedClubName,
            nationality = profile.nationality.ifBlank { finalMedia.nationalityHint },
            career = finalMedia.career
        )
        enrichPlayedScopeOptions(baseProfile)
    }

    suspend fun enrichPlayedScopeOptions(profile: PlayerProfile): PlayerProfile = withContext(Dispatchers.Default) {
        val catalog = runCatching { rfef.loadTeamCatalog() }.getOrDefault(emptyList())
        val isWomensPlayer = profile.activeLeagueId == "esp.w.1" || profile.activeLeagueId == "eng.w.1"
        val scopedCatalog = if (isWomensPlayer) {
            catalog
        } else {
            catalog.filter { it.leagueId != "esp.w.1" && it.leagueId != "eng.w.1" }
        }

        val currentSeason = maxOf(profile.activeSeasonYear, 2026)

        fun normTeamKey(raw: String): String {
            val base = Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
                .replace(Regex("[.'\"()\\-_/]+"), " ")
                .replace(Regex("\\s+"), " ")
                .replace(Regex("\\b(f c|fc|c f|cf|s a d|sad|a s|s s c|ssc|s d|sd|u d|ud|c d|cd|r c d|rcd|r c|rc|a c|ac|afc|sc|sv|tsg|vfb|vfl|fsv|s l|sl|real club deportivo|real club|club deportivo|balompie|fussball|de futbol|seleccion de futbol de|seleccion de|seleccion)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            return CLUB_KEY_ALIASES[base] ?: base
        }

        fun compactTeamKey(raw: String): String {
            val k = normTeamKey(raw)
            return k
                .replace(Regex("\\b(club|de|del|la|las|los|04|05|07|96|98|1899|1909|1)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        fun findInCatalog(teamName: String, preferredLeague: String = ""): TeamCatalogEntry? {
            val target = normTeamKey(teamName)
            if (target.isBlank()) return null
            val exactMatches = scopedCatalog.filter { entry ->
                normTeamKey(entry.name) == target || normTeamKey(entry.shortName) == target
            }
            if (exactMatches.isNotEmpty()) {
                return exactMatches.firstOrNull { it.leagueId == preferredLeague }
                    ?: exactMatches.firstOrNull { !Competitions.get(it.leagueId).isCup && !it.isRfef }
                    ?: exactMatches.firstOrNull { !Competitions.get(it.leagueId).isCup }
                    ?: exactMatches.first()
            }
            val compactTarget = compactTeamKey(teamName)
            if (compactTarget.length >= 4) {
                val compactMatches = scopedCatalog.filter { entry ->
                    compactTeamKey(entry.name) == compactTarget || compactTeamKey(entry.shortName) == compactTarget
                }
                if (compactMatches.isNotEmpty()) {
                    return compactMatches.firstOrNull { it.leagueId == preferredLeague }
                        ?: compactMatches.firstOrNull { !Competitions.get(it.leagueId).isCup && !it.isRfef }
                        ?: compactMatches.firstOrNull { !Competitions.get(it.leagueId).isCup }
                        ?: compactMatches.first()
                }
            }
            if (target.length < 4) return null
            val partialMatches = scopedCatalog.filter { entry ->
                val en = normTeamKey(entry.name)
                val es = normTeamKey(entry.shortName)
                (en.length >= 4 && (en.contains(target) || target.contains(en))) ||
                    (es.length >= 4 && (es.contains(target) || target.contains(es)))
            }
            return partialMatches.firstOrNull { it.leagueId == preferredLeague }
                ?: partialMatches.firstOrNull { !Competitions.get(it.leagueId).isCup && !it.isRfef }
                ?: partialMatches.firstOrNull { !Competitions.get(it.leagueId).isCup }
                ?: partialMatches.firstOrNull()
        }

        fun resolveExternalClubHint(teamName: String): String? {
            val key = normTeamKey(teamName)
            if (key.isBlank()) return null
            return EXTERNAL_CLUB_LEAGUE_HINTS[key] ?: EXTERNAL_CLUB_LEAGUE_HINTS.entries
                .firstOrNull { (k, _) -> key.contains(k) || k.contains(key) }
                ?.value
        }

        fun isYouthOrReserveLabel(teamName: String): Boolean {
            val low = Normalizer.normalize(teamName.lowercase(Locale.ROOT), Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            return Regex("\\b(sub-?[1-2]\\d|u-?[1-2]\\d|youth|reserves?|espoirs|juvenil|cadete|infantil|alevin|benjamin|cantera)\\b").containsMatchIn(low)
        }

        val seniorClubs = profile.career
            .filter { it.kindLabel.equals("Clubes", ignoreCase = true) }
            .flatMap { it.entries }
            .filter { it.team.isNotBlank() }
        val seniorNationals = profile.career
            .filter { it.kindLabel.equals("Selección", ignoreCase = true) }
            .flatMap { it.entries }
            .filter { it.team.isNotBlank() && !isYouthOrReserveLabel(it.team) }

        val playedEntries = buildList {
            seniorClubs.forEach { add(it to false) }
            seniorNationals.forEach { add(it to true) }
        }

        val unresolvedQueries = playedEntries.mapNotNull { (entry, isNat) ->
            if (isNat) {
                val nat = NationalTeamsDirectory.findByAnyName(entry.team)
                if (nat != null && nat.espnId.isBlank()) entry.team to nat.enName else null
            } else {
                val cat = findInCatalog(entry.team)
                val hint = resolveExternalClubHint(entry.team)
                if (cat == null && hint == null && !isYouthOrReserveLabel(entry.team)) {
                    val cleanSearch = compactTeamKey(entry.team).ifBlank { entry.team }
                    entry.team to cleanSearch
                } else null
            }
        }.distinctBy { it.first }
            .sortedBy { (orig, _) -> if (Regex("\\b[bc]\\b", RegexOption.IGNORE_CASE).containsMatchIn(orig)) 1 else 0 }
            .take(10)

        val remoteSearchMap: Map<String, TeamCatalogEntry> = if (unresolvedQueries.isNotEmpty()) {
            unresolvedQueries.map { (origName, searchQ) ->
                async {
                    val cleanQ = searchQ.replace(Regex("(?i)selecci[oó]n\\s+de\\s+(f[uú]tbol\\s+de\\s+)?"), "").trim()
                    val found = runCatching { espn.searchTeams(cleanQ) }.getOrDefault(emptyList())
                    val picked = found.firstOrNull { cand ->
                        normTeamKey(cand.name) == normTeamKey(cleanQ) ||
                            normTeamKey(cand.shortName) == normTeamKey(cleanQ) ||
                            compactTeamKey(cand.name) == compactTeamKey(cleanQ)
                    } ?: found.firstOrNull()
                    origName to picked
                }
            }.awaitAll().mapNotNull { (k, v) -> if (v != null) k to v else null }.toMap()
        } else {
            emptyMap()
        }

        val mergedOptions = mutableListOf<PlayerScopeOption>()

        fun upsertOption(candidate: PlayerScopeOption) {
            val candKey = normTeamKey(candidate.teamName)
            val candCompact = compactTeamKey(candidate.teamName)
            val existingIdx = mergedOptions.indexOfFirst { opt ->
                (opt.isNational == candidate.isNational && (
                    normTeamKey(opt.teamName) == candKey ||
                        (candCompact.length >= 4 && compactTeamKey(opt.teamName) == candCompact)
                    )) ||
                    (!candidate.clubId.isNullOrBlank() && opt.clubId == candidate.clubId && opt.leagueId == candidate.leagueId)
            }
            if (existingIdx >= 0) {
                val prev = mergedOptions[existingIdx]
                val mergedStart = listOfNotNull(prev.startYear, candidate.startYear).minOrNull()
                val mergedEnd = listOfNotNull(prev.endYear, candidate.endYear).maxOrNull()
                val mergedApps = listOfNotNull(prev.apps, candidate.apps).takeIf { it.isNotEmpty() }?.sum()
                val mergedGoals = listOfNotNull(prev.goals, candidate.goals).takeIf { it.isNotEmpty() }?.sum()
                mergedOptions[existingIdx] = prev.copy(
                    teamName = if (!prev.active && candidate.active && candidate.teamName.isNotBlank()) candidate.teamName else prev.teamName,
                    leagueId = prev.leagueId.ifBlank { candidate.leagueId },
                    leagueName = prev.leagueName.ifBlank { candidate.leagueName },
                    clubId = prev.clubId?.takeIf { it.isNotBlank() } ?: candidate.clubId,
                    teamLogo = prev.teamLogo.ifBlank { candidate.teamLogo },
                    startYear = mergedStart,
                    endYear = mergedEnd,
                    active = prev.active || candidate.active,
                    apps = mergedApps,
                    goals = mergedGoals
                )
            } else {
                mergedOptions.add(candidate)
            }
        }

        val activeClubCatalog = if (profile.clubName.isNotBlank()) {
            findInCatalog(profile.clubName, profile.activeLeagueId)
        } else null

        if (profile.clubName.isNotBlank() || profile.activeLeagueId.isNotBlank()) {
            val actLeague = profile.activeLeagueId
            val actName = profile.clubName.ifBlank { espn.leagueDisplayName(actLeague) }
            val actLogo = activeClubCatalog?.logo.orEmpty().ifBlank {
                profile.clubId?.takeIf { it.isNotBlank() && it.all(Char::isDigit) }
                    ?.let { "https://a.espncdn.com/i/teamlogos/soccer/500/$it.png" }
                    .orEmpty()
            }
            upsertOption(
                PlayerScopeOption(
                    id = "scope_${actLeague}_${profile.clubId ?: normTeamKey(actName)}",
                    teamName = actName,
                    leagueId = actLeague,
                    leagueName = if (profile.isRfef) "1ª / 2ª RFEF" else espn.leagueDisplayName(actLeague),
                    clubId = profile.clubId ?: activeClubCatalog?.id,
                    teamLogo = actLogo,
                    startYear = null,
                    endYear = profile.activeSeasonYear,
                    isNational = Competitions.NATIONAL.any { it.id == actLeague },
                    active = true
                )
            )
        }

        playedEntries.forEach { (entry, isNat) ->
            val sYear = entry.startYear.trim().toIntOrNull()
            val eYear = entry.endYear.trim().toIntOrNull()
                ?: if (entry.active) currentSeason else sYear

            if (isNat) {
                val nat = NationalTeamsDirectory.findByAnyName(entry.team)
                val rawTeam = entry.team
                val isFrance = nat?.esName == "Francia" || rawTeam.contains("franc", true)
                val resolvedNat = nat ?: when {
                    isFrance -> NationalTeamsDirectory.findByAnyName("Francia")
                    rawTeam.contains("aleman", true) || rawTeam.contains("germany", true) -> NationalTeamsDirectory.findByAnyName("Alemania")
                    rawTeam.contains("argentin", true) -> NationalTeamsDirectory.findByAnyName("Argentina")
                    rawTeam.contains("brasil", true) || rawTeam.contains("brazil", true) -> NationalTeamsDirectory.findByAnyName("Brasil")
                    rawTeam.contains("inglaterr", true) || rawTeam.contains("england", true) -> NationalTeamsDirectory.findByAnyName("Inglaterra")
                    rawTeam.contains("portug", true) -> NationalTeamsDirectory.findByAnyName("Portugal")
                    rawTeam.contains("ital", true) -> NationalTeamsDirectory.findByAnyName("Italia")
                    else -> null
                }
                val displayName = resolvedNat?.esName ?: rawTeam.replace(Regex("(?i)^selecci[oó]n\\s+de\\s+(f[uú]tbol\\s+de\\s+)?"), "").trim()
                val natLeague = resolveNationalLeague(resolvedNat?.abbr.orEmpty(), "")
                val abbrCode = resolvedNat?.abbr?.takeIf { it.length == 3 }?.lowercase(Locale.ROOT) ?: "esp"
                val espnIdOverride = resolvedNat?.espnId.takeIf { !it.isNullOrBlank() } ?: when {
                    isFrance -> "802"
                    rawTeam.contains("aleman", true) || rawTeam.contains("germany", true) -> "810"
                    rawTeam.contains("argentin", true) -> "775"
                    rawTeam.contains("brasil", true) || rawTeam.contains("brazil", true) -> "797"
                    rawTeam.contains("portug", true) -> "847"
                    rawTeam.contains("ital", true) -> "824"
                    rawTeam.contains("inglaterr", true) || rawTeam.contains("england", true) -> "846"
                    else -> ""
                }
                val logo = espnIdOverride.takeIf { it.isNotBlank() }
                    ?.let { "https://a.espncdn.com/i/teamlogos/soccer/500/$it.png" }
                    ?: "https://a.espncdn.com/i/teamlogos/countries/500/$abbrCode.png"
                upsertOption(
                    PlayerScopeOption(
                        id = "scope_nat_${normTeamKey(displayName)}",
                        teamName = displayName,
                        leagueId = natLeague,
                        leagueName = "Selección · ${espn.leagueDisplayName(natLeague)}",
                        clubId = null,
                        teamLogo = logo,
                        startYear = sYear,
                        endYear = eYear,
                        isNational = true,
                        active = entry.active,
                        apps = entry.apps,
                        goals = entry.goals
                    )
                )
            } else {
                val cat = findInCatalog(entry.team)
                val remote = remoteSearchMap[entry.team]
                val hintLg = resolveExternalClubHint(entry.team).orEmpty()
                val resolvedLg = when {
                    cat != null && !Competitions.get(cat.leagueId).isCup -> cat.leagueId
                    remote != null && remote.leagueId.isNotBlank() && !Competitions.get(remote.leagueId).isCup -> remote.leagueId
                    hintLg.isNotBlank() -> hintLg
                    cat != null -> cat.leagueId
                    remote != null -> remote.leagueId
                    else -> ""
                }
                val resolvedClubId = cat?.id ?: remote?.id
                val resolvedLogo = cat?.logo.orEmpty()
                    .ifBlank { remote?.logo.orEmpty() }
                    .ifBlank {
                        resolvedClubId?.takeIf { it.all(Char::isDigit) }
                            ?.let { "https://a.espncdn.com/i/teamlogos/soccer/500/$it.png" }
                            .orEmpty()
                    }
                val lgName = when {
                    resolvedLg.isNotBlank() -> espn.leagueDisplayName(resolvedLg)
                    else -> "Club histórico"
                }
                upsertOption(
                    PlayerScopeOption(
                        id = "scope_club_${normTeamKey(entry.team)}_${resolvedLg.ifBlank { "hist" }}",
                        teamName = cat?.name?.takeIf {
                            normTeamKey(it) == normTeamKey(entry.team) ||
                                (compactTeamKey(it).length >= 4 && compactTeamKey(it) == compactTeamKey(entry.team))
                        } ?: entry.team,
                        leagueId = resolvedLg,
                        leagueName = lgName,
                        clubId = resolvedClubId,
                        teamLogo = resolvedLogo,
                        startYear = sYear,
                        endYear = eYear,
                        isNational = false,
                        active = entry.active,
                        apps = entry.apps,
                        goals = entry.goals
                    )
                )
            }
        }

        val ordered = mergedOptions.sortedWith(
            compareByDescending<PlayerScopeOption> { it.active && !it.isNational }
                .thenBy { it.isNational }
                .thenByDescending { it.endYear ?: it.startYear ?: 0 }
                .thenByDescending { it.startYear ?: 0 }
        )

        val activeOpt = ordered.firstOrNull {
            it.leagueId == profile.activeLeagueId &&
                (profile.clubName.isBlank() || normTeamKey(it.teamName) == normTeamKey(profile.clubName))
        } ?: ordered.firstOrNull()

        val validYears = yearsForScopeOption(activeOpt, profile.activeSeasonYear, currentSeason)
        val validLeagues = ordered.mapNotNull { it.leagueId.takeIf(String::isNotBlank) }.distinct()

        profile.copy(
            availableLeagues = validLeagues.ifEmpty { listOfNotNull(profile.activeLeagueId.takeIf(String::isNotBlank)) },
            availableYears = validYears,
            activeScopeId = activeOpt?.id.orEmpty(),
            scopeOptions = ordered
        )
    }

    fun yearsForScopeOption(
        option: PlayerScopeOption?,
        activeSeasonYear: Int,
        maxSeasonYear: Int = maxOf(activeSeasonYear, 2026)
    ): List<Int> {
        if (option == null || option.startYear == null) {
            return listOf(activeSeasonYear, activeSeasonYear - 1)
                .filter { it >= 1995 }
                .distinct()
                .sortedDescending()
        }
        val endRaw = if (option.active) maxSeasonYear else (option.endYear ?: option.startYear)
        val clampedEnd = maxOf(option.startYear, minOf(endRaw, maxSeasonYear))
        val years = (clampedEnd downTo option.startYear)
            .filter { it >= 1995 }
            .toMutableList()
        if (activeSeasonYear in option.startYear..maxSeasonYear && activeSeasonYear !in years) {
            years.add(activeSeasonYear)
        }
        return years.distinct().sortedDescending()
    }

    private fun resolveNationalLeague(abbr: String, remoteLeagueHint: String): String {
        val code = abbr.uppercase(Locale.ROOT)
        if (code in CONMEBOL_ABBRS) return "conmebol.america"
        if (code in UEFA_ABBRS) return "uefa.nations"
        if (remoteLeagueHint.isNotBlank() && Competitions.NATIONAL.any { it.id == remoteLeagueHint }) {
            return remoteLeagueHint
        }
        return "fifa.world"
    }

    suspend fun loadTeamDetail(teamId: String, teamName: String, leagueId: String): TeamDetailResult = withContext(Dispatchers.Default) {
        if (teamId.startsWith("rfef") || leagueId.startsWith("rfef")) {
            val effectiveLeague = if (leagueId.startsWith("rfef")) leagueId else "rfef.1"
            val numericId = teamId.substringAfterLast("-")
            val bundleDef = async { rfef.loadRfefSeason(effectiveLeague) }
            val fmSquadDef = async { runCatching { rfef.loadTeamSquadFromFotMob(numericId) }.getOrDefault(emptyList()) }

            val bundle = bundleDef.await()
            val teamMatches = bundle.events.filter { it.home.id == teamId || it.away.id == teamId }
            var squad = fmSquadDef.await()
            if (squad.isEmpty()) {
                squad = runCatching { playerMedia.buildFallbackRfefSquad(teamName) }.getOrDefault(emptyList())
            }
            val finished = teamMatches.filter { it.state == MatchState.POST }.sortedBy { it.epochMs }
            var wins = 0; var draws = 0; var losses = 0; var gf = 0; var ga = 0; var cs = 0
            val form = mutableListOf<String>()
            finished.forEach { ev ->
                val us = if (ev.home.id == teamId) ev.home else ev.away
                val them = if (ev.home.id == teamId) ev.away else ev.home
                val usS = us.score.trim().toIntOrNull()
                val thS = them.score.trim().toIntOrNull()
                if (usS != null && thS != null) {
                    gf += usS; ga += thS
                    if (thS == 0) cs++
                    when {
                        usS > thS -> { wins++; form.add("V") }
                        usS == thS -> { draws++; form.add("E") }
                        else -> { losses++; form.add("D") }
                    }
                }
            }
            val played = finished.size
            val stats = TeamStatsSummary(
                played = played, wins = wins, draws = draws, losses = losses,
                goalsFor = gf, goalsAgainst = ga, goalDiff = gf - ga, cleanSheets = cs,
                winRatePct = if (played > 0) ((wins * 100.0) / played).toInt() else 0,
                goalsPerMatch = if (played > 0) gf.toDouble() / played else 0.0,
                concededPerMatch = if (played > 0) ga.toDouble() / played else 0.0,
                form = form.takeLast(5).reversed()
            )
            return@withContext TeamDetailResult(
                id = teamId,
                name = teamName,
                logo = FotMobRfefService.teamLogo(numericId),
                leagueId = effectiveLeague,
                standingSummary = if (effectiveLeague == "rfef.2") "2ª RFEF · Federación" else "1ª RFEF · Federación",
                events = teamMatches,
                squad = squad,
                isRfef = true,
                teamStats = stats
            )
        }
        espn.teamDetail(teamId, leagueId)
    }

    suspend fun resolveYouthClubLogos(
        clubs: List<YouthClub>,
        onBatchUpdated: suspend (List<YouthClub>) -> Unit = {}
    ): List<YouthClub> = coroutineScope {
        val result = clubs.toMutableList()
        val missingIndices = clubs.indices.filter { idx ->
            val logo = com.example.data.remote.HttpClientProvider.normalizeHttps(clubs[idx].logo)
            if (logo.isNotBlank() && !clubs[idx].logo.startsWith("http://")) {
                false
            } else {
                youthLogosPrefs.getString(clubs[idx].id, "").orEmpty().isBlank()
            }
        }
        if (missingIndices.isEmpty()) return@coroutineScope result

        val editor = youthLogosPrefs.edit()
        var dirty = false
        for (start in missingIndices.indices step 6) {
            val end = minOf(start + 6, missingIndices.size)
            val batch = (start until end).map { pos ->
                val idx = missingIndices[pos]
                async {
                    val club = result[idx]
                    val currentOk = club.logo.isNotBlank() &&
                        runCatching { com.example.data.remote.HttpClientProvider.urlExists(club.logo) }.getOrDefault(false)
                    if (currentOk) {
                        idx to club.copy(logo = com.example.data.remote.HttpClientProvider.normalizeHttps(club.logo))
                    } else {
                        val resolved = com.example.data.remote.HttpClientProvider.normalizeHttps(
                            runCatching { playerMedia.resolveClubCrest(club.name, club.city) }.getOrNull().orEmpty()
                        )
                        idx to club.copy(logo = resolved)
                    }
                }
            }.awaitAll()
            var batchChanged = false
            batch.forEach { (idx, updated) ->
                if (updated.logo.isNotBlank() && updated.logo != result[idx].logo) {
                    editor.putString(updated.id, updated.logo)
                    dirty = true
                    batchChanged = true
                }
                result[idx] = updated
            }
            if (dirty) editor.apply()
            if (batchChanged) onBatchUpdated(result.toList())
        }
        result
    }

    fun getYouthClubs(): List<YouthClub> = baseYouthClubs().map { club ->
        val cached = com.example.data.remote.HttpClientProvider.normalizeHttps(
            youthLogosPrefs.getString(club.id, "").orEmpty()
        )
        if (cached.isNotBlank()) club.copy(logo = cached)
        else club.copy(logo = com.example.data.remote.HttpClientProvider.normalizeHttps(club.logo))
    }

    private fun baseYouthClubs(): List<YouthClub> = listOf(
        YouthClub("youth-real-valladolid", "Real Valladolid Cantera", "Valladolid", "Valladolid", "RVC", 0xFF6B2D8B, "https://a.espncdn.com/i/teamlogos/soccer/500/95.png", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín", "Femenino"), "División de Honor Juvenil · Liga Nacional · Regional CyL"),
        YouthClub("youth-ud-sur", "UD Sur", "Valladolid", "Valladolid", "UDS", 0xFFD93829, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "Liga Nacional Juvenil · 1ª Regional Cadete e Infantil · Provincial"),
        YouthClub("youth-cd-parquesol", "CD Parquesol", "Valladolid", "Valladolid", "CDP", 0xFFE67E22, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín", "Femenino"), "Regional Juvenil · Femenino Gonalpi · Cantera F11 y F7"),
        YouthClub("youth-cd-arces", "CD Arces", "Valladolid", "Valladolid", "ARC", 0xFF1F6FEB, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "1ª Regional · 1ª y 2ª División Provincial Valladolid"),
        YouthClub("youth-victoria-cf", "Victoria CF", "Valladolid", "Valladolid", "VCF", 0xFF2E7D32, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín", "Femenino"), "Regional Cadete e Infantil · Liga Provincial Valladolid"),
        YouthClub("youth-cd-laguna", "CD Laguna", "Laguna de Duero", "Valladolid", "LAG", 0xFFC62828, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "Regional Juvenil · Provincial Valladolid F11 y F7"),
        YouthClub("youth-villa-simancas", "CD Villa de Simancas", "Simancas", "Valladolid", "SIM", 0xFF1565C0, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín", "Femenino"), "1ª Provincial y Regional RFCyLF · Liga DobleG Femenino"),
        YouthClub("youth-betis-cf", "CD Betis CF", "Valladolid", "Valladolid", "BET", 0xFF1B8E3E, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "Regional Juvenil · 1ª y 2ª División Provincial Valladolid"),
        YouthClub("youth-don-bosco", "CD Don Bosco", "Valladolid", "Valladolid", "DBO", 0xFF00838F, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "1ª y 2ª Provincial Valladolid · Fútbol Base RFCyLF"),
        YouthClub("youth-san-agustin", "CD San Agustín", "Valladolid", "Valladolid", "SAG", 0xFFAD1457, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "1ª Provincial · Fútbol 11 y Fútbol 7 Valladolid"),
        YouthClub("youth-juventud-rondilla", "CD Juventud Rondilla", "Valladolid", "Valladolid", "RON", 0xFFD84315, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín"), "1ª y 2ª Provincial Valladolid RFCyLF"),
        YouthClub("youth-atletico-pincia", "CD Atlético Pincia", "Valladolid", "Valladolid", "PIN", 0xFF6A1B9A, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "1ª y 2ª Provincial Valladolid · F7 Formativo"),
        YouthClub("youth-san-pio-x", "CD San Pío X", "Valladolid", "Valladolid", "SPX", 0xFF283593, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín"), "Provincial Valladolid F11 y F7"),
        YouthClub("youth-union-delicias", "CD Unión Delicias", "Valladolid", "Valladolid", "UDE", 0xFF0277BD, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín"), "Provincial Valladolid RFCyLF"),
        YouthClub("youth-vadillos", "CD Vadillos CF", "Valladolid", "Valladolid", "VAD", 0xFF4527A0, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín"), "Provincial Valladolid F11 y F7"),
        YouthClub("youth-la-victoria", "CD La Victoria", "Valladolid", "Valladolid", "LVI", 0xFF00695C, "", listOf("Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "2ª y 3ª Provincial Valladolid"),
        YouthClub("youth-parque-sport", "CD Parque Sport", "Valladolid", "Valladolid", "PSP", 0xFFE53935, "", listOf("Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "Provincial Valladolid F7 y F11"),
        YouthClub("youth-sur-atletico", "CD Sur Atlético", "Valladolid", "Valladolid", "SAT", 0xFFB71C1C, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín"), "Provincial Valladolid RFCyLF"),
        YouthClub("youth-atletico-tordesillas", "Atlético Tordesillas Base", "Tordesillas", "Valladolid", "TOR", 0xFFC62828, "https://images.fotmob.com/image_resources/logo/teamlogo/189606.png", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "Regional Juvenil · Provincial Valladolid"),
        YouthClub("youth-arroyo-pisuerga", "CD Arroyo Pisuerga", "Arroyo de la Encomienda", "Valladolid", "ARR", 0xFF1565C0, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "1ª Provincial Valladolid · F11 y F7"),
        YouthClub("youth-union-arroyo", "Unión Arroyo CF", "Arroyo de la Encomienda", "Valladolid", "UAR", 0xFF00897B, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "Provincial Valladolid F11 y F7"),
        YouthClub("youth-zaratan-sport", "CD Zaratán Sport", "Zaratán", "Valladolid", "ZAR", 0xFFE65100, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "Provincial Valladolid F11 y F7"),
        YouthClub("youth-la-cisterniga", "CD La Cistérniga", "La Cistérniga", "Valladolid", "CIS", 0xFF2E7D32, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "Provincial Valladolid RFCyLF"),
        YouthClub("youth-tudela-duero", "CD Tudela", "Tudela de Duero", "Valladolid", "TUD", 0xFF558B2F, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín"), "Provincial Valladolid RFCyLF"),
        YouthClub("youth-medinense", "CD Medinense", "Medina del Campo", "Valladolid", "MED", 0xFF1976D2, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "Regional Juvenil · Provincial Valladolid"),
        YouthClub("youth-boecillo", "CD Boecillo", "Boecillo", "Valladolid", "BOE", 0xFF0097A7, "", listOf("Cadete", "Infantil", "Alevín", "Benjamín", "Prebenjamín"), "Provincial Valladolid F7 y F11"),
        YouthClub("youth-iscar", "CD Íscar", "Íscar", "Valladolid", "ISC", 0xFFD84315, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín"), "Provincial Valladolid RFCyLF"),
        YouthClub("youth-mojados", "CD Mojados", "Mojados", "Valladolid", "MOJ", 0xFF3949AB, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín"), "Provincial Valladolid RFCyLF"),
        YouthClub("youth-santovenia", "CD Santovenia", "Santovenia de Pisuerga", "Valladolid", "SAN", 0xFF7B1FA2, "", listOf("Cadete", "Infantil", "Alevín", "Benjamín"), "Provincial Valladolid F7 y F11"),
        YouthClub("youth-cigales", "CD Cigales", "Cigales", "Valladolid", "CIG", 0xFF880E4F, "", listOf("Cadete", "Infantil", "Alevín", "Benjamín"), "Provincial Valladolid RFCyLF"),
        YouthClub("youth-rio-vena", "CD Río Vena", "Burgos", "Regional CyL", "RVE", 0xFF1E88E5, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín"), "Liga Nacional Juvenil · Regional Cadete e Infantil CyL"),
        YouthClub("youth-burgos-cf-base", "Burgos CF Cantera", "Burgos", "Regional CyL", "BCF", 0xFF37474F, "https://a.espncdn.com/i/teamlogos/soccer/500/12597.png", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Femenino"), "División de Honor · Liga Nacional Juvenil · Regional CyL"),
        YouthClub("youth-cultural-leonesa-base", "Cultural Leonesa Base", "León", "Regional CyL", "CUL", 0xFF8E24AA, "https://a.espncdn.com/i/teamlogos/soccer/500/10629.png", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Femenino"), "Liga Nacional Juvenil · Regional Cadete e Infantil CyL"),
        YouthClub("youth-ponferradina-base", "SD Ponferradina Base", "Ponferrada", "Regional CyL", "SDP", 0xFF0D47A1, "https://a.espncdn.com/i/teamlogos/soccer/500/5463.png", listOf("Juvenil", "Cadete", "Infantil", "Alevín"), "Liga Nacional Juvenil · Regional CyL"),
        YouthClub("youth-mirandes-base", "CD Mirandés Base", "Miranda de Ebro", "Regional CyL", "CDM", 0xFFC62828, "https://a.espncdn.com/i/teamlogos/soccer/500/4515.png", listOf("Juvenil", "Cadete", "Infantil", "Alevín"), "Liga Nacional Juvenil · Regional CyL"),
        YouthClub("youth-unionistas-base", "Unionistas de Salamanca Base", "Salamanca", "Regional CyL", "UNI", 0xFF263238, "https://a.espncdn.com/i/teamlogos/soccer/500/19294.png", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Femenino"), "Liga Nacional Juvenil · Regional CyL"),
        YouthClub("youth-salamanca-uds-base", "Salamanca UDS Base", "Salamanca", "Regional CyL", "SAL", 0xFF455A64, "https://a.espncdn.com/i/teamlogos/soccer/500/22440.png", listOf("Juvenil", "Cadete", "Infantil", "Alevín"), "Regional Juvenil · Cadete e Infantil CyL"),
        YouthClub("youth-numancia-base", "CD Numancia Base", "Soria", "Regional CyL", "NUM", 0xFFD32F2F, "https://a.espncdn.com/i/teamlogos/soccer/500/100.png", listOf("Juvenil", "Cadete", "Infantil", "Alevín"), "Liga Nacional Juvenil · Regional CyL"),
        YouthClub("youth-gimnastica-segoviana-base", "Gimnástica Segoviana Base", "Segovia", "Regional CyL", "SEG", 0xFF1565C0, "https://images.fotmob.com/image_resources/logo/teamlogo/189600.png", listOf("Juvenil", "Cadete", "Infantil", "Alevín"), "Liga Nacional Juvenil · Regional CyL"),
        YouthClub("youth-cia-palencia", "CD CIA Amistad", "Palencia", "Regional CyL", "CIA", 0xFF283593, "", listOf("Juvenil", "Cadete", "Infantil", "Alevín", "Benjamín"), "Liga Nacional Juvenil · Regional CyL"),
        YouthClub("youth-zamora-cf-base", "Zamora CF Base", "Zamora", "Regional CyL", "ZCF", 0xFFB71C1C, "https://a.espncdn.com/i/teamlogos/soccer/500/17565.png", listOf("Juvenil", "Cadete", "Infantil", "Alevín"), "Regional Juvenil · Cadete e Infantil CyL"),
        YouthClub("youth-real-avila-base", "Real Ávila CF Base", "Ávila", "Regional CyL", "RAV", 0xFFC62828, "https://images.fotmob.com/image_resources/logo/teamlogo/8375.png", listOf("Juvenil", "Cadete", "Infantil", "Alevín"), "Regional Juvenil · Provincial Ávila RFCyLF")
    )

    fun getYouthCategories(): List<YouthCategory> = listOf(
        YouthCategory(
            id = "cadete",
            title = "Cadete Regional · Valladolid",
            subtitle = "1ª y 2ª División Provincial y Regional RFCyLF",
            officialUrl = "https://www.fcylf.es/competiciones",
            clubs = listOf(
                "Real Valladolid Cadete A", "UD Sur Cadete", "CD Parquesol Cadete",
                "CD Arces", "Victoria CF", "CD Laguna", "CD Villa de Simancas", "CD Betis CF"
            )
        ),
        YouthCategory(
            id = "infantil",
            title = "Infantil · Valladolid",
            subtitle = "Liga Provincial e Infantil Regional RFCyLF",
            officialUrl = "https://www.fcylf.es/competiciones",
            clubs = listOf(
                "Real Valladolid Infantil A", "UD Sur Infantil", "CD Parquesol Infantil",
                "CD San Agustín", "CD Juventud Rondilla", "CD Don Bosco", "CD Boecillo"
            )
        ),
        YouthCategory(
            id = "alevin",
            title = "Alevín F7 · Valladolid",
            subtitle = "Fútbol 7 Provincial RFCyLF",
            officialUrl = "https://www.fcylf.es/competiciones",
            clubs = listOf(
                "Real Valladolid Alevín", "UD Sur Alevín", "CD Parquesol Alevín",
                "CD Íscar", "CD La Cistérniga", "CD Zaratán Sport", "CD Arroyo Pisuerga"
            )
        ),
        YouthCategory(
            id = "benjamin",
            title = "Benjamín & Prebenjamín · Valladolid",
            subtitle = "Categorías formativas RFCyLF",
            officialUrl = "https://www.fcylf.es/competiciones",
            clubs = listOf(
                "Real Valladolid Benjamín", "UD Sur Benjamín", "CD Villa de Simancas Benjamín",
                "CD Mojados", "CD Río Vena", "CD Atlético Pincia"
            )
        )
    )

    private fun pickClosestWindow(events: List<MatchEvent>): List<MatchEvent> {
        if (events.isEmpty()) return emptyList()
        val live = events.filter { it.state == MatchState.LIVE }
        if (live.isNotEmpty()) return live.take(24)

        val now = System.currentTimeMillis()
        val upcoming = events
            .filter { it.state == MatchState.PRE && (it.epochMs == 0L || it.epochMs >= now - 2 * 3_600_000L) }
            .sortedBy { if (it.epochMs > 0L) it.epochMs else Long.MAX_VALUE }
        if (upcoming.isNotEmpty()) {
            val firstTime = upcoming.firstOrNull { it.epochMs > 0L }?.epochMs ?: now
            val nextRoundWindow = upcoming.filter { it.epochMs == 0L || it.epochMs <= firstTime + 7 * 86_400_000L }
            return (if (nextRoundWindow.isNotEmpty()) nextRoundWindow else upcoming).take(24)
        }

        val finished = events
            .filter { it.state == MatchState.POST }
            .sortedByDescending { it.epochMs }
        if (finished.isNotEmpty()) return finished.take(18)

        return events.sortedByDescending { it.epochMs }.take(15)
    }

    private fun formatYmd(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        return ymdFmt.get()!!.format(Date(epochMs))
    }

    private fun String.containsAny(vararg needles: String): Boolean =
        needles.any { this.contains(it) }
}
