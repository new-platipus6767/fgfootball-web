package com.example.data.remote

import com.example.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

class EspnService {
    companion object {
        private const val WEB = "https://site.web.api.espn.com/apis"
        private const val CORE = "https://sports.core.api.espn.com/v2/sports/soccer/leagues"

        private val POSITIONS_ES = mapOf(
            "G" to "Portero",
            "GK" to "Portero",
            "D" to "Defensa",
            "M" to "Centrocampista",
            "F" to "Delantero"
        )

        private val EXTRA_LEAGUES = mapOf(
            "usa.1" to "MLS",
            "fifa.world" to "FIFA World Cup",
            "uefa.nations" to "UEFA Nations League",
            "uefa.euro" to "UEFA Euro",
            "ned.1" to "Eredivisie",
            "por.1" to "Liga Portugal",
            "ksa.1" to "Saudi Pro League",
            "arg.1" to "Liga Profesional Argentina",
            "bra.1" to "Brasileirão",
            "mex.1" to "Liga MX",
            "tur.1" to "Süper Lig",
            "bel.1" to "Pro League",
            "sco.1" to "Scottish Premiership",
            "eng.w.1" to "Women’s Super League",
            "esp.super_cup" to "Supercopa de España",
            "eng.fa" to "FA Cup",
            "eng.league_cup" to "Carabao Cup"
        )

        private val DOMESTIC_SLUG_REGEX = Regex("^[a-z]{2,3}\\.\\d+$")
        fun isDomesticLeague(slug: String): Boolean = DOMESTIC_SLUG_REGEX.matches(slug)

        fun espnPlayerPhoto(id: String): String =
            if (id.all { it.isDigit() } && id.isNotEmpty()) {
                "https://a.espncdn.com/i/headshots/soccer/players/full/$id.png"
            } else ""

        private val isoParseFormats = object : ThreadLocal<List<SimpleDateFormat>>() {
            override fun initialValue(): List<SimpleDateFormat> {
                val utc = TimeZone.getTimeZone("UTC")
                return listOf("yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd'T'HH:mm'Z'", "yyyy-MM-dd'T'HH:mm:ssXXX").map {
                    SimpleDateFormat(it, Locale.US).apply { timeZone = utc }
                }
            }
        }

        private val ymdFormat = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyyMMdd", Locale.US)
        }

        fun parseEpoch(iso: String?): Long {
            if (iso.isNullOrBlank()) return 0L
            val formats = isoParseFormats.get() ?: return 0L
            for (sdf in formats) {
                runCatching {
                    sdf.parse(iso)?.time?.let { return it }
                }
            }
            return 0L
        }
    }

    private data class CacheEntry(val expiresAt: Long, val payload: String)
    private val cache = ConcurrentHashMap<String, CacheEntry>()

    private suspend fun getCachedJson(url: String, ttlMs: Long): JSONObject? {
        val now = System.currentTimeMillis()
        cache[url]?.let { entry ->
            if (entry.expiresAt > now) {
                return withContext(Dispatchers.Default) {
                    runCatching { JSONObject(entry.payload) }.getOrNull()
                }
            }
        }
        val json = HttpClientProvider.fetchJson(url) ?: return null
        val serialized = withContext(Dispatchers.Default) { json.toString() }
        if (cache.size > 200) cache.clear()
        cache[url] = CacheEntry(now + ttlMs, serialized)
        return json
    }

    fun clearCache() = cache.clear()

    suspend fun scoreboard(leagueId: String, dateYmd: String? = null): Pair<Int?, List<MatchEvent>> = withContext(Dispatchers.Default) {
        fun parseScoreboardJson(json: JSONObject?): Pair<Int?, List<MatchEvent>> {
            if (json == null) return null to emptyList()
            val leaguesArr = json.optJSONArray("leagues")
            val lgObj = leaguesArr?.optJSONObject(0)
            val leagueName = lgObj?.optString("name").orEmpty().ifBlank { Competitions.get(leagueId).name }
            val seasonYear = lgObj?.optJSONObject("season")?.optInt("year")?.takeIf { it > 0 }
            val eventsArr = json.optJSONArray("events") ?: JSONArray()
            val list = buildList {
                for (i in 0 until eventsArr.length()) {
                    normEvent(eventsArr.optJSONObject(i), leagueId, leagueName)?.let { add(it) }
                }
            }
            return seasonYear to list
        }

        if (!dateYmd.isNullOrBlank()) {
            val url = "$WEB/site/v2/sports/soccer/$leagueId/scoreboard?dates=$dateYmd"
            val json = getCachedJson(url, 20_000L)
            return@withContext parseScoreboardJson(json)
        }

        val sdf = ymdFormat.get()!!
        val cal = Calendar.getInstance()
        val today = sdf.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, 10)
        val endRange = sdf.format(cal.time)

        val defaultDef = async {
            runCatching { getCachedJson("$WEB/site/v2/sports/soccer/$leagueId/scoreboard", 60_000L) }.getOrNull()
        }
        val upcomingDef = async {
            runCatching {
                getCachedJson("$WEB/site/v2/sports/soccer/$leagueId/scoreboard?dates=$today-$endRange", 60_000L)
            }.getOrNull()
        }

        val (defYear, defEvents) = parseScoreboardJson(defaultDef.await())
        val (upYear, upEvents) = parseScoreboardJson(upcomingDef.await())
        val merged = LinkedHashMap<String, MatchEvent>()
        defEvents.forEach { merged[it.id] = it }
        upEvents.forEach { ev ->
            val prev = merged[ev.id]
            if (prev == null || (prev.state != MatchState.LIVE && ev.state == MatchState.LIVE)) {
                merged[ev.id] = ev
            }
        }
        (defYear ?: upYear) to merged.values.toList()
    }

    suspend fun seasonGames(leagueId: String): List<MatchEvent> = withContext(Dispatchers.Default) {
        val scoreUrl = "$WEB/site/v2/sports/soccer/$leagueId/scoreboard"
        val baseJson = getCachedJson(scoreUrl, 120_000L) ?: return@withContext emptyList()
        val lgObj = baseJson.optJSONArray("leagues")?.optJSONObject(0)
        val season = lgObj?.optJSONObject("season") ?: return@withContext emptyList()
        val startDate = season.optString("startDate")
        val endDate = season.optString("endDate")
        val seasonYear = season.optInt("year", 0)
        val years = listOfNotNull(
            startDate.take(4).takeIf { it.length == 4 },
            endDate.take(4).takeIf { it.length == 4 }
        ).distinct()
        if (years.isEmpty()) return@withContext emptyList()

        val startMs = parseEpoch(startDate)
        val endMs = parseEpoch(endDate)
        val map = LinkedHashMap<String, MatchEvent>()

        val responses = years.map { y ->
            async {
                runCatching {
                    getCachedJson("$WEB/site/v2/sports/soccer/$leagueId/scoreboard?dates=$y&limit=1000", 600_000L)
                }.getOrNull()
            }
        }.awaitAll()

        for (resp in responses) {
            if (resp == null) continue
            val lgName = resp.optJSONArray("leagues")?.optJSONObject(0)?.optString("name")
                ?.takeIf { it.isNotBlank() } ?: Competitions.get(leagueId).name
            val arr = resp.optJSONArray("events") ?: continue
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val evYear = obj.optJSONObject("season")?.optInt("year", 0) ?: 0
                val ev = normEvent(obj, leagueId, lgName) ?: continue
                if (startMs > 0 && endMs > 0 && ev.epochMs in startMs..endMs) {
                    if (seasonYear == 0 || evYear == 0 || evYear == seasonYear) {
                        map[ev.id] = ev
                    }
                } else {
                    map[ev.id] = ev
                }
            }
        }
        map.values.sortedBy { it.epochMs }
    }

    suspend fun matchSummary(leagueId: String, event: MatchEvent): MatchDetail = withContext(Dispatchers.Default) {
        val url = "$WEB/site/v2/sports/soccer/$leagueId/summary?event=${event.id}"
        val json = getCachedJson(url, 20_000L)
            ?: return@withContext MatchDetail(event, event.venue, 0, emptyList(), emptyList(), emptyList(), event.details, emptyList())

        val boxTeams = json.optJSONObject("boxscore")?.optJSONArray("teams") ?: JSONArray()
        val homeStats = mutableMapOf<String, Pair<String, String>>()
        val awayStats = mutableMapOf<String, Pair<String, String>>()
        for (i in 0 until boxTeams.length()) {
            val t = boxTeams.optJSONObject(i) ?: continue
            val tid = t.optJSONObject("team")?.optString("id").orEmpty()
            val target = if (tid == event.home.id) homeStats else awayStats
            val statsArr = t.optJSONArray("statistics") ?: continue
            for (j in 0 until statsArr.length()) {
                val s = statsArr.optJSONObject(j) ?: continue
                val key = s.optString("name")
                target[key] = (s.optString("label").ifBlank { key }) to s.optString("displayValue")
            }
        }
        val statPairs = homeStats.keys.union(awayStats.keys).map { key ->
            val label = homeStats[key]?.first ?: awayStats[key]?.first ?: key
            StatPair(
                key = key,
                label = translateStatLabel(label),
                homeValue = homeStats[key]?.second ?: "0",
                awayValue = awayStats[key]?.second ?: "0"
            )
        }

        val rostersArr = json.optJSONArray("rosters") ?: JSONArray()
        val rosters = buildList {
            for (i in 0 until rostersArr.length()) {
                val r = rostersArr.optJSONObject(i) ?: continue
                val teamObj = r.optJSONObject("team") ?: continue
                val playersArr = r.optJSONArray("roster") ?: JSONArray()
                val players = buildList {
                    for (j in 0 until playersArr.length()) {
                        val p = playersArr.optJSONObject(j) ?: continue
                        val athlete = p.optJSONObject("athlete") ?: continue
                        val pid = athlete.optString("id").takeIf { it.all(Char::isDigit) }.orEmpty()
                        val pname = athlete.optString("displayName").ifBlank { athlete.optString("shortName") }
                        if (pname.isBlank()) continue
                        val posObj = p.optJSONObject("position") ?: athlete.optJSONObject("position")
                        val headshot = HttpClientProvider.normalizeHttps(
                            athlete.optJSONObject("headshot")?.optString("href").orEmpty()
                        )
                        val fallbackPhoto = espnPlayerPhoto(pid)
                        add(
                            MatchRosterPlayer(
                                id = pid,
                                name = pname,
                                jersey = p.optString("jersey"),
                                starter = p.optBoolean("starter", false),
                                position = posObj?.optString("abbreviation")?.ifBlank { posObj.optString("name") }.orEmpty(),
                                subbedIn = p.optBoolean("subbedIn", false),
                                subbedOut = p.optBoolean("subbedOut", false),
                                photoUrl = headshot.ifBlank { fallbackPhoto },
                                fallbackPhotoUrl = fallbackPhoto
                            )
                        )
                    }
                }
                add(
                    MatchRoster(
                        teamId = teamObj.optString("id"),
                        teamName = teamObj.optString("displayName"),
                        logo = extractTeamLogo(teamObj),
                        formation = r.optString("formation"),
                        players = players
                    )
                )
            }
        }

        val keyArr = json.optJSONArray("keyEvents") ?: JSONArray()
        val keyEvents = buildList {
            for (i in 0 until keyArr.length()) {
                val k = keyArr.optJSONObject(i) ?: continue
                val participants = k.optJSONArray("participants") ?: JSONArray()
                val names = buildList {
                    for (j in 0 until participants.length()) {
                        participants.optJSONObject(j)?.optJSONObject("athlete")?.optString("displayName")
                            ?.takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
                add(
                    MatchKeyEvent(
                        type = k.optJSONObject("type")?.optString("text").orEmpty(),
                        clock = k.optJSONObject("clock")?.optString("displayValue").orEmpty(),
                        teamId = k.optJSONObject("team")?.optString("id").orEmpty(),
                        scoring = k.optBoolean("scoringPlay", false),
                        players = names,
                        text = k.optString("text")
                    )
                )
            }
        }

        val commArr = json.optJSONArray("commentary") ?: JSONArray()
        val commentary = buildList {
            for (i in commArr.length() - 1 downTo 0) {
                val c = commArr.optJSONObject(i) ?: continue
                val txt = c.optString("text")
                if (txt.isNotBlank()) {
                    add(CommentaryItem(c.optJSONObject("time")?.optString("displayValue").orEmpty(), txt))
                }
            }
        }

        val info = json.optJSONObject("gameInfo")
        val venue = info?.optJSONObject("venue")?.optString("fullName").orEmpty().ifBlank { event.venue }
        val attendance = info?.optInt("attendance", 0) ?: 0
        val officialsArr = info?.optJSONArray("officials") ?: JSONArray()
        val officials = buildList {
            for (i in 0 until officialsArr.length()) {
                officialsArr.optJSONObject(i)?.let { o ->
                    val name = o.optString("displayName").ifBlank { o.optString("fullName") }
                    if (name.isNotBlank()) add(name)
                }
            }
        }
        MatchDetail(event, venue, attendance, officials, statPairs, rosters, keyEvents, commentary)
    }

    suspend fun standings(leagueId: String, seasonYear: Int? = null): StandingsResult = withContext(Dispatchers.Default) {
        val q = if (seasonYear != null) "?season=$seasonYear" else ""
        val url = "$WEB/v2/sports/soccer/$leagueId/standings$q"
        val json = getCachedJson(url, 120_000L)
            ?: return@withContext StandingsResult(leagueId, "", "", emptyList())
        val group = findStandingsGroup(json)
            ?: return@withContext StandingsResult(leagueId, "", "", emptyList())
        val standingsObj = group.optJSONObject("standings") ?: return@withContext StandingsResult(leagueId, "", "", emptyList())
        val entries = standingsObj.optJSONArray("entries") ?: JSONArray()
        val rows = buildList {
            for (i in 0 until entries.length()) {
                val en = entries.optJSONObject(i) ?: continue
                val team = en.optJSONObject("team") ?: continue
                val tid = team.optString("id")
                if (tid.isBlank()) continue
                val statsMap = mutableMapOf<String, Double>()
                val statsArr = en.optJSONArray("stats") ?: JSONArray()
                for (j in 0 until statsArr.length()) {
                    val s = statsArr.optJSONObject(j) ?: continue
                    val v = s.optDouble("value")
                    if (!v.isNaN()) statsMap[s.optString("name")] = v
                }
                val noteObj = en.optJSONObject("note")
                val noteDesc = noteObj?.optString("description").orEmpty()
                val noteColor = noteObj?.optString("color").orEmpty().lowercase(Locale.ROOT)
                val rank = (statsMap["rank"] ?: (i + 1).toDouble()).toInt()
                val gf = (statsMap["pointsFor"] ?: 0.0).toInt()
                val ga = (statsMap["pointsAgainst"] ?: 0.0).toInt()
                val gd = (statsMap["pointDifferential"] ?: (gf - ga).toDouble()).toInt()
                val zone = classifyZone(noteDesc, noteColor)
                add(
                    StandingRow(
                        id = tid,
                        rank = rank,
                        name = team.optString("displayName"),
                        shortName = team.optString("shortDisplayName").ifBlank { team.optString("abbreviation") },
                        logo = extractTeamLogo(team),
                        played = (statsMap["gamesPlayed"] ?: 0.0).toInt(),
                        wins = (statsMap["wins"] ?: 0.0).toInt(),
                        draws = (statsMap["ties"] ?: 0.0).toInt(),
                        losses = (statsMap["losses"] ?: 0.0).toInt(),
                        gf = gf,
                        ga = ga,
                        gd = gd,
                        points = (statsMap["points"] ?: 0.0).toInt(),
                        noteDescription = noteDesc,
                        zone = zone
                    )
                )
            }
        }.sortedBy { it.rank }

        val seasonDisplay = standingsObj.optString("seasonDisplayName")
            .ifBlank { json.optJSONArray("seasons")?.optJSONObject(0)?.optString("displayName").orEmpty() }
        StandingsResult(leagueId, seasonDisplay, group.optString("name"), rows)
    }

    suspend fun availableSeasons(leagueId: String): List<Pair<Int, String>> = withContext(Dispatchers.Default) {
        val json = getCachedJson("$WEB/v2/sports/soccer/$leagueId/standings", 600_000L)
        val seasonsArr = json?.optJSONArray("seasons") ?: JSONArray()
        val map = LinkedHashMap<Int, String>()
        for (i in 0 until seasonsArr.length()) {
            val s = seasonsArr.optJSONObject(i) ?: continue
            val y = s.optInt("year", 0)
            if (y > 2000) {
                val label = s.optString("displayName").ifBlank { "$y–${(y + 1).toString().takeLast(2)}" }
                map[y] = label
            }
        }
        val current = json?.optJSONObject("season")?.optInt("year", 0)?.takeIf { it > 2000 } ?: 2026
        if (map.isEmpty()) {
            for (y in current downTo (current - 12)) {
                map[y] = "$y–${(y + 1).toString().takeLast(2)}"
            }
        }
        map.entries.sortedByDescending { it.key }.map { it.key to it.value }
    }

    suspend fun news(leagueId: String, limit: Int = 30): List<NewsArticle> = withContext(Dispatchers.Default) {
        val url = "$WEB/site/v2/sports/soccer/$leagueId/news?limit=$limit"
        val json = getCachedJson(url, 300_000L) ?: return@withContext emptyList()
        val arr = json.optJSONArray("articles") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val a = arr.optJSONObject(i) ?: continue
                val id = a.optString("id").ifBlank { a.optString("dataSourceIdentifier") }.ifBlank { "news_$i" }
                val headline = a.optString("headline")
                if (headline.isBlank()) continue
                val img = HttpClientProvider.normalizeHttps(
                    a.optJSONArray("images")?.optJSONObject(0)?.optString("url").orEmpty()
                )
                val link = HttpClientProvider.normalizeHttps(
                    a.optJSONObject("links")?.optJSONObject("web")?.optString("href").orEmpty()
                )
                val catsArr = a.optJSONArray("categories") ?: JSONArray()
                val cats = buildList {
                    for (j in 0 until catsArr.length()) {
                        catsArr.optJSONObject(j)?.optString("description")?.takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
                add(
                    NewsArticle(
                        id = id,
                        title = headline,
                        description = a.optString("description"),
                        dateIso = a.optString("published"),
                        imageUrl = img,
                        articleUrl = link,
                        byline = a.optString("byline").ifBlank { "ESPN" },
                        categories = cats
                    )
                )
            }
        }
    }

    suspend fun leaders(leagueId: String): LeagueLeaders = withContext(Dispatchers.Default) {
        val url = "$WEB/site/v3/sports/soccer/$leagueId/leaders"
        val json = getCachedJson(url, 600_000L)
        if (json != null) {
            val year = json.optJSONObject("requestedSeason")?.optInt("year", 0)?.takeIf { it > 0 }
            val cats = json.optJSONObject("leaders")?.optJSONArray("categories") ?: JSONArray()
            val scorers = mutableListOf<LeaderEntry>()
            val assisters = mutableListOf<LeaderEntry>()
            for (i in 0 until cats.length()) {
                val cat = cats.optJSONObject(i) ?: continue
                val name = cat.optString("name").lowercase(Locale.ROOT)
                val list = parseLeaderList(cat.optJSONArray("leaders"), leagueId)
                if (name.contains("goal") || name == "scoring") {
                    if (scorers.isEmpty()) scorers.addAll(list)
                } else if (name.contains("assist")) {
                    if (assisters.isEmpty()) assisters.addAll(list)
                }
            }
            if (scorers.isNotEmpty() || assisters.isNotEmpty()) {
                return@withContext LeagueLeaders(year, scorers, assisters)
            }
        }

        // Fallback to /statistics endpoint used in HTML
        val statJson = getCachedJson("$WEB/site/v2/sports/soccer/$leagueId/statistics", 600_000L)
            ?: return@withContext LeagueLeaders(null, emptyList(), emptyList())
        val statsArr = statJson.optJSONArray("stats") ?: JSONArray()
        val scorers = mutableListOf<LeaderEntry>()
        val assisters = mutableListOf<LeaderEntry>()
        for (i in 0 until statsArr.length()) {
            val cat = statsArr.optJSONObject(i) ?: continue
            val catName = cat.optString("name").lowercase(Locale.ROOT)
            val parsed = parseLeaderList(cat.optJSONArray("leaders"), leagueId)
            if (catName.contains("goal") && scorers.isEmpty()) scorers.addAll(parsed)
            if (catName.contains("assist") && assisters.isEmpty()) assisters.addAll(parsed)
        }
        val year = statJson.optJSONObject("season")?.optInt("year", 0)?.takeIf { it > 0 }
        LeagueLeaders(year, scorers, assisters)
    }

    suspend fun searchPlayers(query: String): List<PlayerSearchResult> = withContext(Dispatchers.Default) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val json = getCachedJson("$WEB/search/v2?type=player&limit=18&query=$encoded", 300_000L)
            ?: return@withContext emptyList()
        val resultsArr = json.optJSONArray("results") ?: return@withContext emptyList()
        val found = LinkedHashMap<String, PlayerSearchResult>()
        val uidRegex = Regex("~a:(\\d+)$")
        for (i in 0 until resultsArr.length()) {
            val group = resultsArr.optJSONObject(i) ?: continue
            if (group.optString("type") != "player") continue
            val contents = group.optJSONArray("contents") ?: continue
            for (j in 0 until contents.length()) {
                val p = contents.optJSONObject(j) ?: continue
                if (p.optString("sport") != "soccer") continue
                val name = p.optString("displayName")
                val id = uidRegex.find(p.optString("uid"))?.groupValues?.get(1) ?: continue
                if (name.isBlank()) continue
                val imgObj = p.optJSONObject("image")
                val explicitImg = HttpClientProvider.normalizeHttps(
                    imgObj?.optString("default").orEmpty()
                        .ifBlank { p.optJSONObject("headshot")?.optString("href").orEmpty() }
                )
                val espnPhoto = espnPlayerPhoto(id)
                found[id] = PlayerSearchResult(
                    id = id,
                    name = name,
                    detail = p.optString("subtitle"),
                    defaultLeague = p.optString("defaultLeagueSlug"),
                    photoUrl = explicitImg.ifBlank { espnPhoto },
                    fallbackPhotoUrl = espnPhoto,
                    isRfef = false
                )
            }
        }
        found.values.toList()
    }

    suspend fun searchTeams(query: String): List<TeamCatalogEntry> = withContext(Dispatchers.Default) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        val searchTerms = (listOf(clean) + NationalTeamsDirectory.englishQueriesFor(clean)).distinct()
        val found = LinkedHashMap<String, TeamCatalogEntry>()
        val uidRegex = Regex("~t:(\\d+)$")
        val responses = searchTerms.map { term ->
            async {
                val encoded = URLEncoder.encode(term, "UTF-8")
                runCatching {
                    getCachedJson("$WEB/search/v2?type=team&limit=18&query=$encoded", 300_000L)
                }.getOrNull()
            }
        }.awaitAll()

        responses.forEach { json ->
            val resultsArr = json?.optJSONArray("results") ?: return@forEach
            for (i in 0 until resultsArr.length()) {
                val group = resultsArr.optJSONObject(i) ?: continue
                if (group.optString("type") != "team") continue
                val contents = group.optJSONArray("contents") ?: continue
                for (j in 0 until contents.length()) {
                    val t = contents.optJSONObject(j) ?: continue
                    if (t.optString("sport") != "soccer") continue
                    val name = t.optString("displayName")
                    val id = uidRegex.find(t.optString("uid"))?.groupValues?.get(1) ?: continue
                    if (name.isBlank()) continue
                    val lg = t.optString("defaultLeagueSlug").ifBlank { "esp.1" }
                    val logo = extractTeamLogo(t).ifBlank {
                        "https://a.espncdn.com/i/teamlogos/soccer/500/$id.png"
                    }
                    val entry = TeamCatalogEntry(
                        id = id,
                        name = name,
                        shortName = t.optString("shortDisplayName").ifBlank { name },
                        abbr = t.optString("abbreviation").ifBlank { name.take(3).uppercase(Locale.ROOT) },
                        logo = logo,
                        leagueId = lg,
                        isRfef = false
                    )
                    val localized = NationalTeamsDirectory.localize(entry)
                    val key = "${localized.leagueId}:${localized.id}"
                    if (!found.containsKey(key)) {
                        found[key] = localized
                    }
                }
            }
        }
        found.values.toList()
    }

    suspend fun loadPlayerProfile(
        playerId: String,
        playerNameHint: String,
        leagueHint: String = "",
        seasonYearHint: Int? = null,
        clubIdHint: String? = null,
        clubNameHint: String = "",
        allowPrevYearFallback: Boolean = false,
        alternateLeagues: List<String> = emptyList()
    ): PlayerProfile = withContext(Dispatchers.Default) {
        val isManualScope = seasonYearHint != null
        val cleanHint = leagueHint.takeIf { it.isNotBlank() && !it.startsWith("rfef") }.orEmpty()

        val domesticLeagues = buildList {
            if (cleanHint.isNotBlank() && isDomesticLeague(cleanHint)) add(cleanHint)
            addAll(Competitions.ALL.filter { !it.isRfef && !it.isCup && it.id != "esp.w.1" }.map { it.id })
            addAll(listOf("usa.1", "ned.1", "por.1", "arg.1", "bra.1", "ksa.1", "mex.1"))
        }.distinct()

        val allOrderedCandidates = buildList {
            if (cleanHint.isNotBlank()) add(cleanHint)
            addAll(domesticLeagues)
        }.distinct()

        var bioJson: JSONObject? = null
        var resolvedLeague = if (isManualScope && cleanHint.isNotBlank()) {
            cleanHint
        } else if (cleanHint.isNotBlank() && isDomesticLeague(cleanHint)) {
            cleanHint
        } else {
            "esp.1"
        }

        if (isManualScope && cleanHint.isNotBlank()) {
            bioJson = runCatching {
                getCachedJson("$CORE/$cleanHint/athletes/$playerId", 3_600_000L)
            }.getOrNull()
        } else {
            val probes = allOrderedCandidates.take(9).map { lg ->
                async {
                    lg to runCatching { getCachedJson("$CORE/$lg/athletes/$playerId", 3_600_000L) }.getOrNull()
                }
            }.awaitAll()

            val domesticMatchWithTeam = probes.firstOrNull { (lg, obj) ->
                val ref = obj?.optJSONObject("team")?.optString("\$ref").orEmpty()
                val refLg = extractLeagueFromRef(ref)
                isDomesticLeague(lg) && ref.isNotBlank() && (refLg.isNullOrBlank() || refLg == lg)
            }
            val anyMatchWithTeam = probes.firstOrNull { (lg, obj) ->
                val ref = obj?.optJSONObject("team")?.optString("\$ref").orEmpty()
                val refLg = extractLeagueFromRef(ref)
                ref.isNotBlank() && (refLg.isNullOrBlank() || refLg == lg)
            }
            val anyRefMatch = probes.firstOrNull { (_, obj) ->
                obj?.optJSONObject("team")?.optString("\$ref")?.isNotBlank() == true
            }
            val anyBio = probes.firstOrNull { it.second != null }

            val picked = domesticMatchWithTeam ?: anyMatchWithTeam ?: anyRefMatch ?: anyBio
            if (picked != null) {
                val refLg = extractLeagueFromRef(picked.second?.optJSONObject("team")?.optString("\$ref"))
                resolvedLeague = if (!refLg.isNullOrBlank() && !isManualScope) refLg else picked.first
                bioJson = picked.second
            }
        }

        val currentYear = extractSeasonYear(bioJson?.optJSONObject("team")?.optString("\$ref"))
            ?: seasonYearHint
            ?: scoreboard(resolvedLeague).first
            ?: 2026

        var targetYear = seasonYearHint ?: currentYear
        val bioTeamRef = bioJson?.optJSONObject("team")?.optString("\$ref")
        val bioTeamId = extractTeamId(bioTeamRef)
        val clubId = clubIdHint?.takeIf { it.isNotBlank() } ?: bioTeamId
        val bioTypeId = extractTypeId(bioJson?.optJSONObject("statistics")?.optString("\$ref")) ?: "1"

        val clubDeferred = async {
            if (clubNameHint.isNotBlank()) clubNameHint
            else if (!clubId.isNullOrBlank()) fetchClubName(resolvedLeague, currentYear, clubId)
            else ""
        }

        var stats: PlayerSeasonStats? = null
        if (resolvedLeague.isNotBlank()) {
            val leagueCandidates = (listOf(resolvedLeague) + alternateLeagues).filter { it.isNotBlank() }.distinct()
            outer@ for (lg in leagueCandidates) {
                val triedYears = buildList {
                    add(targetYear)
                    if (!isManualScope || allowPrevYearFallback) add(targetYear - 1)
                }.filter { it >= 1995 }.distinct()

                for (yr in triedYears) {
                    val foundStats = fetchAthleteStats(lg, playerId, yr, clubId, bioTypeId)
                    if (foundStats != null) {
                        stats = foundStats
                        targetYear = yr
                        resolvedLeague = lg
                        break@outer
                    }
                }
            }
            if (stats == null && !isManualScope) {
                stats = parseSplitsStats(bioJson?.optJSONObject("statistics")?.optJSONObject("splits"))
            }
        }

        val clubName = clubDeferred.await().ifBlank { clubNameHint }
        val fullName = bioJson?.optString("displayName")?.ifBlank { bioJson.optString("fullName") }
            ?.ifBlank { playerNameHint } ?: playerNameHint
        val nationality = bioJson?.optString("citizenship").orEmpty()
        val age = bioJson?.optInt("age", 0)?.takeIf { it > 0 }
        val posObj = bioJson?.optJSONObject("position")
        val abbr = posObj?.optString("abbreviation").orEmpty()
        val position = POSITIONS_ES[abbr] ?: posObj?.optString("displayName").orEmpty()

        val minYears = listOfNotNull(targetYear, (targetYear - 1).takeIf { it >= 1995 && !isManualScope })
            .distinct()
            .sortedDescending()

        PlayerProfile(
            id = playerId,
            name = fullName,
            photoUrl = espnPlayerPhoto(playerId),
            clubId = clubId,
            clubName = clubName,
            nationality = nationality,
            age = age,
            position = position,
            activeLeagueId = resolvedLeague,
            activeSeasonYear = targetYear,
            availableLeagues = listOfNotNull(resolvedLeague.takeIf { it.isNotBlank() }),
            availableYears = minYears,
            stats = stats,
            career = emptyList(),
            isRfef = false
        )
    }

    private suspend fun fetchAthleteStats(
        leagueId: String,
        playerId: String,
        year: Int,
        clubId: String?,
        typeId: String
    ): PlayerSeasonStats? {
        val urls = buildList {
            if (!clubId.isNullOrBlank()) {
                add("$CORE/$leagueId/seasons/$year/types/$typeId/teams/$clubId/athletes/$playerId/statistics")
            }
            add("$CORE/$leagueId/seasons/$year/types/$typeId/athletes/$playerId/statistics/0")
            add("$CORE/$leagueId/seasons/$year/types/$typeId/athletes/$playerId/statistics")
        }
        for (url in urls) {
            val json = runCatching { getCachedJson(url, 600_000L) }.getOrNull() ?: continue
            val splits = json.optJSONObject("splits") ?: continue
            val parsed = parseSplitsStats(splits)
            if (parsed != null) return parsed
        }
        return null
    }

    private suspend fun fetchClubName(leagueId: String, year: Int, clubId: String): String {
        val json = runCatching {
            getCachedJson("$CORE/$leagueId/seasons/$year/teams/$clubId", 3_600_000L)
        }.getOrNull() ?: return ""
        return json.optString("displayName").ifBlank { json.optString("name") }
    }

    suspend fun teamDetail(teamId: String, leagueIdHint: String): TeamDetailResult = withContext(Dispatchers.Default) {
        val effectiveLeague = if (leagueIdHint.isNotBlank() && !leagueIdHint.startsWith("rfef")) leagueIdHint else "esp.1"
        val scheduleDef = async {
            runCatching { getCachedJson("$WEB/site/v2/sports/soccer/all/teams/$teamId/schedule", 300_000L) }.getOrNull()
        }
        val fixtureDef = async {
            runCatching { getCachedJson("$WEB/site/v2/sports/soccer/all/teams/$teamId/schedule?fixture=true", 300_000L) }.getOrNull()
        }
        val teamInfoDef = async {
            runCatching { getCachedJson("$WEB/site/v2/sports/soccer/$effectiveLeague/teams/$teamId", 600_000L) }.getOrNull()
                ?: runCatching { getCachedJson("$WEB/site/v2/sports/soccer/all/teams/$teamId", 600_000L) }.getOrNull()
        }
        val teamStatsDef = async {
            runCatching { getCachedJson("$WEB/site/v2/sports/soccer/$effectiveLeague/teams/$teamId/statistics", 600_000L) }.getOrNull()
        }
        val rosterDef = async {
            runCatching { getCachedJson("$WEB/site/v2/sports/soccer/$effectiveLeague/teams/$teamId/roster", 600_000L) }.getOrNull()
        }

        val sched = scheduleDef.await()
        val fix = fixtureDef.await()
        val teamInfo = teamInfoDef.await()
        val teamStatsJson = teamStatsDef.await()
        var rosterJson = rosterDef.await()

        val teamObj = teamInfo?.optJSONObject("team")
            ?: sched?.optJSONObject("team")
            ?: fix?.optJSONObject("team")
            ?: rosterJson?.optJSONObject("team")
        val rawName = teamObj?.optString("displayName").orEmpty().ifBlank { teamObj?.optString("name").orEmpty() }
        val natMatch = NationalTeamsDirectory.findByAnyName(rawName, teamObj?.optString("abbreviation").orEmpty())
        val isNational = natMatch != null || Competitions.NATIONAL.any { it.id == effectiveLeague }
        val teamName = natMatch?.esName ?: rawName
        val teamLogo = teamObj?.let { extractTeamLogo(it) }.orEmpty()
        val standingSummary = teamObj?.optString("standingSummary").orEmpty()

        val eventsMap = LinkedHashMap<String, MatchEvent>()
        listOfNotNull(sched, fix).forEach { root ->
            val arr = root.optJSONArray("events") ?: return@forEach
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val lgObj = obj.optJSONObject("league")
                val lgSlug = lgObj?.optString("slug").orEmpty().ifBlank { effectiveLeague }
                val lgName = lgObj?.optString("shortName").orEmpty().ifBlank { lgObj?.optString("name").orEmpty() }
                normEvent(obj, lgSlug, lgName)?.let { eventsMap[it.id] = it }
            }
        }
        val events = eventsMap.values.sortedBy { it.epochMs }

        var squad = extractRosterList(rosterJson)
        if (squad.isEmpty()) {
            val probeLeagues = buildList {
                events.asReversed().map { it.leagueId }.filter { it.isNotBlank() && it != effectiveLeague }.forEach { add(it) }
                if (isNational) {
                    addAll(listOf("uefa.nations", "fifa.worldq.uefa", "fifa.world", "uefa.euro", "conmebol.america", "fifa.friendly"))
                }
            }.distinct().take(4)
            for (altLg in probeLeagues) {
                val altJson = runCatching {
                    getCachedJson("$WEB/site/v2/sports/soccer/$altLg/teams/$teamId/roster", 600_000L)
                }.getOrNull()
                val parsed = extractRosterList(altJson)
                if (parsed.isNotEmpty()) {
                    rosterJson = altJson
                    squad = parsed
                    break
                }
            }
        }

        // Last resort for selections/cups without dedicated /roster endpoint: extract lineup from latest played match summary
        if (squad.isEmpty()) {
            val latestFinished = events.lastOrNull { it.state == MatchState.POST }
            if (latestFinished != null) {
                squad = extractSquadFromMatchSummary(latestFinished.id, latestFinished.leagueId, teamId)
            }
        }

        val teamStats = buildTeamStatsSummary(
            teamId = teamId,
            teamObj = teamObj,
            teamStatsJson = teamStatsJson,
            events = events
        )

        TeamDetailResult(
            id = teamId,
            name = teamName,
            logo = teamLogo,
            leagueId = effectiveLeague,
            standingSummary = standingSummary,
            events = events,
            squad = squad,
            isRfef = false,
            isNational = isNational,
            teamStats = teamStats
        )
    }

    private fun extractRosterList(rosterJson: JSONObject?): List<SquadPlayer> = buildList {
        val athletesArr = rosterJson?.optJSONArray("athletes") ?: JSONArray()
        for (i in 0 until athletesArr.length()) {
            val item = athletesArr.optJSONObject(i) ?: continue
            val subItems = item.optJSONArray("items")
            if (subItems != null) {
                for (j in 0 until subItems.length()) {
                    parseSquadPlayer(subItems.optJSONObject(j))?.let { add(it) }
                }
            } else {
                parseSquadPlayer(item)?.let { add(it) }
            }
        }
    }

    private suspend fun extractSquadFromMatchSummary(
        eventId: String,
        leagueId: String,
        teamId: String
    ): List<SquadPlayer> {
        val json = runCatching {
            getCachedJson("$WEB/site/v2/sports/soccer/$leagueId/summary?event=$eventId", 600_000L)
        }.getOrNull() ?: return emptyList()
        val rosters = json.optJSONArray("rosters") ?: return emptyList()
        val out = mutableListOf<SquadPlayer>()
        for (i in 0 until rosters.length()) {
            val r = rosters.optJSONObject(i) ?: continue
            val rTeamId = r.optJSONObject("team")?.optString("id").orEmpty()
            if (rTeamId != teamId) continue
            val arr = r.optJSONArray("roster") ?: continue
            for (j in 0 until arr.length()) {
                val entry = arr.optJSONObject(j) ?: continue
                val athlete = entry.optJSONObject("athlete") ?: continue
                val pid = athlete.optString("id")
                val name = athlete.optString("displayName").ifBlank { athlete.optString("fullName") }
                if (pid.isBlank() || name.isBlank()) continue
                val posObj = entry.optJSONObject("position") ?: athlete.optJSONObject("position")
                val abbr = posObj?.optString("abbreviation").orEmpty()
                val headshot = HttpClientProvider.normalizeHttps(
                    athlete.optJSONObject("headshot")?.optString("href").orEmpty()
                )
                val fallback = espnPlayerPhoto(pid)
                out.add(
                    SquadPlayer(
                        id = pid,
                        name = name,
                        jersey = entry.optString("jersey").ifBlank { athlete.optString("jersey") },
                        position = POSITIONS_ES[abbr] ?: posObj?.optString("displayName").orEmpty(),
                        slot = abbr,
                        age = athlete.optInt("age", 0).takeIf { it > 0 },
                        nationality = athlete.optString("citizenship"),
                        stats = PlayerSeasonStats(),
                        photoUrl = headshot.ifBlank { fallback },
                        fallbackPhotoUrl = fallback
                    )
                )
            }
        }
        return out
    }

    private fun buildTeamStatsSummary(
        teamId: String,
        teamObj: JSONObject?,
        teamStatsJson: JSONObject?,
        events: List<MatchEvent>
    ): TeamStatsSummary {
        val finished = events.filter { it.state == MatchState.POST }.sortedBy { it.epochMs }
        var wins = 0
        var draws = 0
        var losses = 0
        var gf = 0
        var ga = 0
        var cleanSheets = 0
        val formList = mutableListOf<String>()

        finished.forEach { ev ->
            val isHome = ev.home.id == teamId
            val us = if (isHome) ev.home else ev.away
            val them = if (isHome) ev.away else ev.home
            val usScore = us.score.trim().toIntOrNull()
            val themScore = them.score.trim().toIntOrNull()
            if (usScore != null && themScore != null) {
                gf += usScore
                ga += themScore
                if (themScore == 0) cleanSheets++
                when {
                    usScore > themScore -> {
                        wins++
                        formList.add("V")
                    }
                    usScore == themScore -> {
                        draws++
                        formList.add("E")
                    }
                    else -> {
                        losses++
                        formList.add("D")
                    }
                }
            }
        }

        // Also supplement from official ESPN team record items if schedule history is empty/smaller
        val recordStats = mutableMapOf<String, Double>()
        val recItems = teamObj?.optJSONObject("record")?.optJSONArray("items")
        val firstRec = recItems?.optJSONObject(0)
        val recStatsArr = firstRec?.optJSONArray("stats")
        if (recStatsArr != null) {
            for (i in 0 until recStatsArr.length()) {
                val st = recStatsArr.optJSONObject(i) ?: continue
                val n = st.optString("name")
                val v = st.optDouble("value")
                if (n.isNotBlank() && !v.isNaN()) recordStats[n] = v
            }
        }

        val officialPlayed = recordStats["gamesPlayed"]?.toInt() ?: 0
        val played = maxOf(finished.size, officialPlayed)
        if (finished.isEmpty() && officialPlayed > 0) {
            wins = recordStats["wins"]?.toInt() ?: 0
            draws = recordStats["ties"]?.toInt() ?: recordStats["draws"]?.toInt() ?: 0
            losses = recordStats["losses"]?.toInt() ?: 0
            gf = recordStats["pointsFor"]?.toInt() ?: 0
            ga = recordStats["pointsAgainst"]?.toInt() ?: 0
        }

        val extraStats = mutableListOf<Pair<String, String>>()
        val statCats = teamStatsJson?.optJSONObject("results")?.optJSONObject("stats")?.optJSONArray("categories")
            ?: teamStatsJson?.optJSONObject("splits")?.optJSONArray("categories")
        if (statCats != null) {
            for (i in 0 until statCats.length()) {
                val statsArr = statCats.optJSONObject(i)?.optJSONArray("stats") ?: continue
                for (j in 0 until statsArr.length()) {
                    val s = statsArr.optJSONObject(j) ?: continue
                    val rawName = s.optString("name")
                    val disp = s.optString("displayValue")
                    if (rawName.isNotBlank() && disp.isNotBlank() && disp != "0") {
                        val label = translateStatLabel(s.optString("shortDisplayName").ifBlank { rawName })
                        if (extraStats.none { it.first == label }) {
                            extraStats.add(label to disp)
                        }
                    }
                    if (extraStats.size >= 8) break
                }
                if (extraStats.size >= 8) break
            }
        }

        val effectivePlayed = maxOf(played, wins + draws + losses)
        val winRate = if (effectivePlayed > 0) ((wins * 100.0) / effectivePlayed).toInt() else 0
        val gpg = if (effectivePlayed > 0) gf.toDouble() / effectivePlayed else 0.0
        val cpg = if (effectivePlayed > 0) ga.toDouble() / effectivePlayed else 0.0

        return TeamStatsSummary(
            played = effectivePlayed,
            wins = wins,
            draws = draws,
            losses = losses,
            goalsFor = gf,
            goalsAgainst = ga,
            goalDiff = gf - ga,
            cleanSheets = cleanSheets,
            winRatePct = winRate,
            goalsPerMatch = gpg,
            concededPerMatch = cpg,
            form = formList.takeLast(5).reversed(),
            extraStats = extraStats
        )
    }

    suspend fun competitionTeams(leagueId: String): List<TeamCatalogEntry> = withContext(Dispatchers.Default) {
        val map = LinkedHashMap<String, TeamCatalogEntry>()
        val teamsDef = async {
            runCatching { getCachedJson("$WEB/site/v2/sports/soccer/$leagueId/teams?limit=200", 600_000L) }.getOrNull()
        }
        val standingsDef = async { runCatching { standings(leagueId) }.getOrNull() }
        val scoreboardDef = async { runCatching { scoreboard(leagueId).second }.getOrDefault(emptyList()) }

        val teamsJson = teamsDef.await()
        val sports = teamsJson?.optJSONArray("sports")
        val teamsArr = sports?.optJSONObject(0)
            ?.optJSONArray("leagues")?.optJSONObject(0)
            ?.optJSONArray("teams")
        if (teamsArr != null) {
            for (i in 0 until teamsArr.length()) {
                val wrapper = teamsArr.optJSONObject(i) ?: continue
                val t = wrapper.optJSONObject("team") ?: wrapper
                val tid = t.optString("id")
                val name = t.optString("displayName").ifBlank { t.optString("name") }
                if (tid.isBlank() || name.isBlank()) continue
                map[tid] = NationalTeamsDirectory.localize(
                    TeamCatalogEntry(
                        id = tid,
                        name = name,
                        shortName = t.optString("shortDisplayName").ifBlank { name },
                        abbr = t.optString("abbreviation"),
                        logo = extractTeamLogo(t),
                        leagueId = leagueId,
                        isRfef = false
                    )
                )
            }
        }
        standingsDef.await()?.rows?.forEach { r ->
            if (!map.containsKey(r.id)) {
                map[r.id] = NationalTeamsDirectory.localize(
                    TeamCatalogEntry(
                        id = r.id,
                        name = r.name,
                        shortName = r.shortName.ifBlank { r.name },
                        abbr = r.shortName.take(3).uppercase(Locale.ROOT),
                        logo = r.logo,
                        leagueId = leagueId,
                        isRfef = false
                    )
                )
            }
        }
        scoreboardDef.await().forEach { ev ->
            listOf(ev.home, ev.away).forEach { c ->
                if (c.id.isNotBlank() && c.name.isNotBlank() && !map.containsKey(c.id)) {
                    map[c.id] = NationalTeamsDirectory.localize(
                        TeamCatalogEntry(
                            id = c.id,
                            name = c.name,
                            shortName = c.shortName.ifBlank { c.name },
                            abbr = c.abbr,
                            logo = c.logo,
                            leagueId = leagueId,
                            isRfef = false
                        )
                    )
                }
            }
        }
        map.values.sortedBy { it.name }
    }

    private fun parseSquadPlayer(a: JSONObject?): SquadPlayer? {
        if (a == null) return null
        val pid = a.optString("id")
        val name = a.optString("displayName").ifBlank { a.optString("fullName") }
        if (pid.isBlank() || name.isBlank()) return null
        val posObj = a.optJSONObject("position")
        val abbr = posObj?.optString("abbreviation").orEmpty()
        val stats = parseSplitsStats(a.optJSONObject("statistics")?.optJSONObject("splits")) ?: PlayerSeasonStats()
        val headshot = HttpClientProvider.normalizeHttps(
            a.optJSONObject("headshot")?.optString("href").orEmpty()
        )
        val fallback = espnPlayerPhoto(pid)
        return SquadPlayer(
            id = pid,
            name = name,
            jersey = a.optString("jersey"),
            position = POSITIONS_ES[abbr] ?: posObj?.optString("displayName").orEmpty(),
            slot = abbr,
            age = a.optInt("age", 0).takeIf { it > 0 },
            nationality = a.optString("citizenship"),
            stats = stats,
            photoUrl = headshot.ifBlank { fallback },
            fallbackPhotoUrl = fallback
        )
    }

    private fun normEvent(e: JSONObject?, leagueId: String, leagueName: String): MatchEvent? {
        if (e == null) return null
        val comp = e.optJSONArray("competitions")?.optJSONObject(0) ?: return null
        val competitors = comp.optJSONArray("competitors") ?: return null
        if (competitors.length() < 2) return null
        var homeObj = competitors.optJSONObject(0)
        var awayObj = competitors.optJSONObject(1)
        for (i in 0 until competitors.length()) {
            val c = competitors.optJSONObject(i) ?: continue
            if (c.optString("homeAway") == "home") homeObj = c
            if (c.optString("homeAway") == "away") awayObj = c
        }
        val status = e.optJSONObject("status") ?: comp.optJSONObject("status") ?: return null
        val statusType = status.optJSONObject("type") ?: return null
        val state = when (statusType.optString("state")) {
            "in" -> MatchState.LIVE
            "post" -> MatchState.POST
            "pre" -> MatchState.PRE
            else -> MatchState.UNKNOWN
        }
        val detailsArr = comp.optJSONArray("details") ?: JSONArray()
        val details = buildList {
            for (i in 0 until detailsArr.length()) {
                val d = detailsArr.optJSONObject(i) ?: continue
                val athletes = d.optJSONArray("athletesInvolved") ?: JSONArray()
                val names = buildList {
                    for (j in 0 until athletes.length()) {
                        athletes.optJSONObject(j)?.optString("displayName")?.takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
                add(
                    MatchKeyEvent(
                        type = d.optJSONObject("type")?.optString("text").orEmpty(),
                        clock = d.optJSONObject("clock")?.optString("displayValue").orEmpty(),
                        teamId = d.optJSONObject("team")?.optString("id").orEmpty(),
                        scoring = d.optBoolean("scoringPlay", false),
                        players = names
                    )
                )
            }
        }
        val venueObj = comp.optJSONObject("venue")
        val notesArr = comp.optJSONArray("notes") ?: JSONArray()
        val note = buildList {
            for (i in 0 until notesArr.length()) {
                val n = notesArr.optJSONObject(i) ?: continue
                val text = n.optString("headline").ifBlank { n.optString("text") }
                if (text.isNotBlank()) add(text)
            }
        }.joinToString(" · ")
        val broadcastArr = comp.optJSONArray("broadcasts") ?: JSONArray()
        val broadcasts = buildList {
            for (i in 0 until broadcastArr.length()) {
                val names = broadcastArr.optJSONObject(i)?.optJSONArray("names") ?: continue
                for (j in 0 until names.length()) {
                    names.optString(j).takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }
        }.joinToString(", ")

        val dateIso = e.optString("date")
        return MatchEvent(
            id = e.optString("id"),
            leagueId = leagueId,
            leagueName = leagueName,
            dateIso = dateIso,
            epochMs = parseEpoch(dateIso),
            state = state,
            statusDetail = statusType.optString("shortDetail").ifBlank { statusType.optString("detail") },
            clock = status.optString("displayClock"),
            venue = venueObj?.optString("fullName").orEmpty(),
            city = venueObj?.optJSONObject("address")?.optString("city").orEmpty(),
            broadcast = broadcasts,
            round = e.optJSONObject("season")?.optString("slug").orEmpty(),
            note = note,
            home = normCompetitor(homeObj!!),
            away = normCompetitor(awayObj!!),
            details = details
        )
    }

    private fun normCompetitor(c: JSONObject): MatchCompetitor {
        val team = c.optJSONObject("team") ?: JSONObject()
        val scoreRaw = c.opt("score")
        val scoreStr = when (scoreRaw) {
            is JSONObject -> scoreRaw.optString("displayValue")
            null, JSONObject.NULL -> ""
            else -> scoreRaw.toString()
        }
        val statsMap = mutableMapOf<String, String>()
        val statsArr = c.optJSONArray("statistics") ?: JSONArray()
        for (i in 0 until statsArr.length()) {
            val s = statsArr.optJSONObject(i) ?: continue
            statsMap[s.optString("name")] = s.optString("displayValue")
        }
        val records = c.optJSONArray("records")
        val record = records?.optJSONObject(0)?.optString("summary").orEmpty()
        return MatchCompetitor(
            id = team.optString("id"),
            name = team.optString("displayName").ifBlank { team.optString("name") },
            shortName = team.optString("shortDisplayName").ifBlank { team.optString("abbreviation") }.ifBlank { team.optString("displayName") },
            abbr = team.optString("abbreviation"),
            logo = extractTeamLogo(team),
            score = scoreStr,
            winner = c.optBoolean("winner", false),
            homeAway = c.optString("homeAway"),
            form = c.optString("form"),
            record = record,
            stats = statsMap
        )
    }

    private fun extractTeamLogo(team: JSONObject): String {
        val direct = HttpClientProvider.normalizeHttps(team.optString("logo"))
        if (direct.startsWith("https://")) return direct
        val logos = team.optJSONArray("logos")
        val href = HttpClientProvider.normalizeHttps(logos?.optJSONObject(0)?.optString("href").orEmpty())
        if (href.startsWith("https://")) return href
        val id = team.optString("id")
        return if (id.isNotBlank() && id.all(Char::isDigit)) {
            "https://a.espncdn.com/i/teamlogos/soccer/500/$id.png"
        } else ""
    }

    private fun findStandingsGroup(root: JSONObject): JSONObject? {
        if (root.optJSONObject("standings")?.optJSONArray("entries")?.length() ?: 0 > 0) return root
        val children = root.optJSONArray("children") ?: return null
        for (i in 0 until children.length()) {
            findStandingsGroup(children.optJSONObject(i) ?: continue)?.let { return it }
        }
        return null
    }

    private fun classifyZone(desc: String, color: String): StandingZone {
        val d = desc.lowercase(Locale.ROOT)
        return when {
            d.contains("releg") || d.contains("descenso") || color.contains("ff0000") || color.contains("d00") -> StandingZone.RELEGATION
            d.contains("champions") || d.contains("promotion") || d.contains("ascenso") -> StandingZone.PROMOTION_OR_UCL
            d.contains("europa") || d.contains("playoff") || d.contains("promoción") -> StandingZone.PLAYOFF_OR_UEL
            d.contains("conference") -> StandingZone.CONFERENCE
            else -> StandingZone.NONE
        }
    }

    private fun parseLeaderList(arr: JSONArray?, leagueId: String): List<LeaderEntry> {
        if (arr == null) return emptyList()
        val goalRegex = Regex("(Goals|Assists):\\s*(\\d+)", RegexOption.IGNORE_CASE)
        val gamesRegex = Regex("Matches:\\s*(\\d+)", RegexOption.IGNORE_CASE)
        return buildList {
            for (i in 0 until minOf(arr.length(), 40)) {
                val l = arr.optJSONObject(i) ?: continue
                val athlete = l.optJSONObject("athlete") ?: continue
                val name = athlete.optString("displayName")
                if (name.isBlank()) continue
                val team = athlete.optJSONObject("team")
                val displayVal = l.optString("displayValue")
                val regexMatch = goalRegex.find(displayVal)
                val value = regexMatch?.groupValues?.get(2)?.toDoubleOrNull() ?: l.optDouble("value", 0.0)
                val games = gamesRegex.find(displayVal)?.groupValues?.get(1)?.toIntOrNull()
                val aid = athlete.optString("id")
                val headshot = HttpClientProvider.normalizeHttps(
                    athlete.optJSONObject("headshot")?.optString("href").orEmpty()
                )
                val fallback = espnPlayerPhoto(aid)
                add(
                    LeaderEntry(
                        id = aid,
                        name = name,
                        team = team?.optString("displayName").orEmpty(),
                        teamId = team?.optString("id").orEmpty(),
                        logo = team?.let { extractTeamLogo(it) }.orEmpty(),
                        value = value,
                        games = games,
                        leagueId = leagueId,
                        photoUrl = headshot.ifBlank { fallback },
                        fallbackPhotoUrl = fallback
                    )
                )
            }
        }
    }

    private fun parseSplitsStats(splits: JSONObject?): PlayerSeasonStats? {
        if (splits == null) return null
        val cats = splits.optJSONArray("categories") ?: return null
        val map = mutableMapOf<String, Double>()
        for (i in 0 until cats.length()) {
            val stats = cats.optJSONObject(i)?.optJSONArray("stats") ?: continue
            for (j in 0 until stats.length()) {
                val s = stats.optJSONObject(j) ?: continue
                val v = s.optDouble("value")
                if (!v.isNaN()) map[s.optString("name")] = v
            }
        }
        if (map.isEmpty()) return null
        val goals = map["totalGoals"]?.toInt()
        val matches = map["appearances"]?.toInt()
        val avg = if (goals != null && matches != null && matches > 0) goals.toDouble() / matches else null
        return PlayerSeasonStats(
            starts = map["starts"]?.toInt(),
            subs = map["subIns"]?.toInt(),
            goalsPerMatch = avg,
            goals = goals,
            assists = map["goalAssists"]?.toInt(),
            yellowCards = map["yellowCards"]?.toInt(),
            redCards = map["redCards"]?.toInt(),
            matches = matches,
            minutes = map["minutes"]?.toInt()
        )
    }

    private fun extractLeagueFromRef(ref: String?): String? =
        Regex("/leagues/([^/?]+)(?:[/?]|$)").find(ref.orEmpty())?.groupValues?.get(1)

    private fun extractSeasonYear(ref: String?): Int? =
        Regex("/seasons/(\\d{4})(?:[/?]|$)").find(ref.orEmpty())?.groupValues?.get(1)?.toIntOrNull()

    private fun extractTeamId(ref: String?): String? =
        Regex("/teams/(\\d+)(?:[/?]|$)").find(ref.orEmpty())?.groupValues?.get(1)

    private fun extractTypeId(ref: String?): String? =
        Regex("/types/(\\d+)/").find(ref.orEmpty())?.groupValues?.get(1)

    private fun translateStatLabel(raw: String): String = when (raw.lowercase(Locale.ROOT)) {
        "possession", "possession %" -> "Posesión (%)"
        "shots", "total shots" -> "Tiros totales"
        "shots on target" -> "Tiros a puerta"
        "fouls committed", "fouls" -> "Faltas"
        "yellow cards" -> "Tarjetas amarillas"
        "red cards" -> "Tarjetas rojas"
        "offsides" -> "Fueras de juego"
        "won corners", "corners" -> "Córneres"
        "saves" -> "Paradas"
        else -> raw
    }

    fun leagueDisplayName(id: String): String =
        Competitions.byId[id]?.name ?: EXTRA_LEAGUES[id] ?: id
}
