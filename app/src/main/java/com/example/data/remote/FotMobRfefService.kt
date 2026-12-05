package com.example.data.remote

import android.content.Context
import com.example.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

data class RfefSeasonBundle(
    val leagueId: String,
    val events: List<MatchEvent>,
    val tablesByGroup: Map<Int, List<StandingRow>>,
    val isFallback: Boolean,
    val updatedAt: String,
    val unavailableReason: String = ""
)

class FotMobRfefService(private val context: Context) {

    companion object {
        private const val FOTMOB = "https://www.fotmob.com"
        fun teamLogo(id: String): String =
            "https://images.fotmob.com/image_resources/logo/teamlogo/$id.png"

        fun playerPhoto(id: String): String =
            "https://images.fotmob.com/image_resources/playerimages/$id.png"

        private val KIND_LABELS = mapOf(
            "senior" to "Clubes",
            "national team" to "Selección",
            "national team youth" to "Selección · categorías inferiores",
            "youth" to "Cantera"
        )

        private val POSITION_ES = mapOf(
            "keeper" to "Portero",
            "goalkeeper" to "Portero",
            "defender" to "Defensa",
            "centre-back" to "Central",
            "center back" to "Central",
            "right-back" to "Lateral derecho",
            "left-back" to "Lateral izquierdo",
            "midfielder" to "Centrocampista",
            "defensive midfielder" to "Mediocentro defensivo",
            "central midfielder" to "Mediocentro",
            "attacking midfielder" to "Mediapunta",
            "winger" to "Extremo",
            "right winger" to "Extremo derecho",
            "left winger" to "Extremo izquierdo",
            "attacker" to "Delantero",
            "forward" to "Delantero",
            "striker" to "Delantero centro"
        )
    }

    private val cache = ConcurrentHashMap<String, Pair<Long, RfefSeasonBundle>>()
    private var cachedCatalog: List<TeamCatalogEntry>? = null

    suspend fun loadTeamCatalog(): List<TeamCatalogEntry> = withContext(Dispatchers.IO) {
        cachedCatalog?.let { return@withContext it }
        val entries = mutableListOf<TeamCatalogEntry>()
        runCatching {
            val raw = context.assets.open("team_catalog.json").bufferedReader().use { it.readText() }
            val json = JSONObject(raw)
            val keys = json.keys()
            while (keys.hasNext()) {
                val lgId = keys.next()
                val arr = json.optJSONArray(lgId) ?: continue
                for (i in 0 until arr.length()) {
                    val t = arr.optJSONObject(i) ?: continue
                    val id = t.optString("id")
                    val name = t.optString("name")
                    if (id.isNotBlank() && name.isNotBlank()) {
                        entries.add(
                            TeamCatalogEntry(
                                id = id,
                                name = name,
                                shortName = t.optString("short").ifBlank { name },
                                abbr = t.optString("abbr"),
                                logo = t.optString("logo"),
                                leagueId = lgId,
                                isRfef = false
                            )
                        )
                    }
                }
            }
        }
        // Add 1ª RFEF clubs from snapshot into catalog
        runCatching {
            val snapRaw = context.assets.open("rfef1_snapshot.json").bufferedReader().use { it.readText() }
            val snap = JSONObject(snapRaw)
            val teams = snap.optJSONObject("teams")
            teams?.keys()?.forEach { tid ->
                val name = teams.optString(tid)
                if (name.isNotBlank()) {
                    entries.add(
                        TeamCatalogEntry(
                            id = "rfef-team-$tid",
                            name = name,
                            shortName = name,
                            abbr = name.take(3).uppercase(Locale.ROOT),
                            logo = teamLogo(tid),
                            leagueId = "rfef.1",
                            isRfef = true
                        )
                    )
                }
            }
        }
        // Add representative 2ª RFEF clubs
        segundaRfefGroups().forEach { (_, clubs) ->
            clubs.forEach { (tid, name) ->
                entries.add(
                    TeamCatalogEntry(
                        id = "rfef2-team-$tid",
                        name = name,
                        shortName = name,
                        abbr = name.take(3).uppercase(Locale.ROOT),
                        logo = teamLogo(tid),
                        leagueId = "rfef.2",
                        isRfef = true
                    )
                )
            }
        }
        cachedCatalog = entries.distinctBy { "${it.leagueId}:${it.id}" }
        cachedCatalog!!
    }

    suspend fun loadFastCachedOrSnapshot(leagueId: String): RfefSeasonBundle {
        val now = System.currentTimeMillis()
        cache[leagueId]?.let { if (it.first > now) return it.second }
        val disk = loadDiskCache(leagueId)
        if (disk != null) return disk.second
        return if (leagueId == "rfef.1") loadRfef1SnapshotFallback() else loadRfef2BaselineFallback()
    }

    suspend fun loadRfefSeason(leagueId: String, forceRefresh: Boolean = false): RfefSeasonBundle {
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            cache[leagueId]?.let { if (it.first > now) return it.second }
            val disk = loadDiskCache(leagueId)
            if (disk != null && (now - disk.first) < 20 * 60_000L && disk.second.events.isNotEmpty()) {
                cache[leagueId] = (now + 120_000L) to disk.second
                return disk.second
            }
        }
        val fotmobLeagueId = if (leagueId == "rfef.2") 9138 else 8968
        val groupsExpected = if (leagueId == "rfef.2") listOf(1, 2, 3, 4, 5) else listOf(1, 2)

        val liveResult = withTimeoutOrNull(4_500L) {
            runCatching {
                fetchLiveFotMob(leagueId, fotmobLeagueId, groupsExpected)
            }.getOrNull()
        }

        val bundle = if (liveResult != null && liveResult.events.isNotEmpty()) {
            saveDiskCache(leagueId, liveResult)
            liveResult
        } else {
            loadDiskCache(leagueId)?.second?.takeIf { it.events.isNotEmpty() }
                ?: if (leagueId == "rfef.1") loadRfef1SnapshotFallback()
                else loadRfef2BaselineFallback()
        }
        cache[leagueId] = (now + 120_000L) to bundle
        return bundle
    }

    private suspend fun loadDiskCache(leagueId: String): Pair<Long, RfefSeasonBundle>? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(context.filesDir, "rfef_cache_${leagueId.replace('.', '_')}.json")
            if (!file.exists()) return@runCatching null
            val root = JSONObject(file.readText())
            val savedAt = root.optLong("savedAt", 0L)
            val updatedAt = root.optString("updatedAt")
            val eventsArr = root.optJSONArray("events") ?: JSONArray()
            val events = buildList {
                for (i in 0 until eventsArr.length()) {
                    val o = eventsArr.optJSONObject(i) ?: continue
                    val st = runCatching { MatchState.valueOf(o.optString("state")) }.getOrDefault(MatchState.PRE)
                    val ho = o.optJSONObject("home") ?: continue
                    val ao = o.optJSONObject("away") ?: continue
                    add(
                        MatchEvent(
                            id = o.optString("id"),
                            leagueId = o.optString("leagueId", leagueId),
                            leagueName = o.optString("leagueName"),
                            dateIso = o.optString("dateIso"),
                            epochMs = o.optLong("epochMs"),
                            state = st,
                            statusDetail = o.optString("statusDetail"),
                            clock = o.optString("clock"),
                            venue = "",
                            city = "",
                            broadcast = "",
                            round = o.optString("round"),
                            note = o.optString("note"),
                            home = MatchCompetitor(
                                id = ho.optString("id"),
                                name = ho.optString("name"),
                                shortName = ho.optString("shortName"),
                                abbr = ho.optString("abbr"),
                                logo = HttpClientProvider.normalizeHttps(ho.optString("logo")),
                                score = ho.optString("score"),
                                winner = ho.optBoolean("winner", false),
                                homeAway = "home"
                            ),
                            away = MatchCompetitor(
                                id = ao.optString("id"),
                                name = ao.optString("name"),
                                shortName = ao.optString("shortName"),
                                abbr = ao.optString("abbr"),
                                logo = HttpClientProvider.normalizeHttps(ao.optString("logo")),
                                score = ao.optString("score"),
                                winner = ao.optBoolean("winner", false),
                                homeAway = "away"
                            ),
                            isRfef = true,
                            rfefGroup = o.optInt("rfefGroup", 1).takeIf { it > 0 },
                            rfefRound = o.optInt("rfefRound", 0).takeIf { it > 0 },
                            sourceUrl = o.optString("sourceUrl")
                        )
                    )
                }
            }
            if (events.isEmpty()) return@runCatching null
            val tables = mutableMapOf<Int, List<StandingRow>>()
            val tablesObj = root.optJSONObject("tables")
            tablesObj?.keys()?.forEach { gk ->
                val grp = gk.toIntOrNull() ?: return@forEach
                val rowsArr = tablesObj.optJSONArray(gk) ?: return@forEach
                tables[grp] = buildList {
                    for (j in 0 until rowsArr.length()) {
                        val r = rowsArr.optJSONObject(j) ?: continue
                        add(
                            StandingRow(
                                id = r.optString("id"),
                                rank = r.optInt("rank"),
                                name = r.optString("name"),
                                shortName = r.optString("shortName"),
                                logo = HttpClientProvider.normalizeHttps(r.optString("logo")),
                                played = r.optInt("played"),
                                wins = r.optInt("wins"),
                                draws = r.optInt("draws"),
                                losses = r.optInt("losses"),
                                gf = r.optInt("gf"),
                                ga = r.optInt("ga"),
                                gd = r.optInt("gd"),
                                points = r.optInt("points"),
                                zone = runCatching { StandingZone.valueOf(r.optString("zone")) }.getOrDefault(StandingZone.NONE),
                                isRfef = true
                            )
                        )
                    }
                }
            }
            savedAt to RfefSeasonBundle(leagueId, events, tables, isFallback = false, updatedAt = updatedAt)
        }.getOrNull()
    }

    private suspend fun saveDiskCache(leagueId: String, bundle: RfefSeasonBundle) = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject()
                .put("savedAt", System.currentTimeMillis())
                .put("updatedAt", bundle.updatedAt)
            val eventsArr = JSONArray()
            bundle.events.forEach { ev ->
                eventsArr.put(
                    JSONObject()
                        .put("id", ev.id)
                        .put("leagueId", ev.leagueId)
                        .put("leagueName", ev.leagueName)
                        .put("dateIso", ev.dateIso)
                        .put("epochMs", ev.epochMs)
                        .put("state", ev.state.name)
                        .put("statusDetail", ev.statusDetail)
                        .put("clock", ev.clock)
                        .put("round", ev.round)
                        .put("note", ev.note)
                        .put("rfefGroup", ev.rfefGroup ?: 1)
                        .put("rfefRound", ev.rfefRound ?: 0)
                        .put("sourceUrl", ev.sourceUrl)
                        .put("home", JSONObject()
                            .put("id", ev.home.id)
                            .put("name", ev.home.name)
                            .put("shortName", ev.home.shortName)
                            .put("abbr", ev.home.abbr)
                            .put("logo", ev.home.logo)
                            .put("score", ev.home.score)
                            .put("winner", ev.home.winner))
                        .put("away", JSONObject()
                            .put("id", ev.away.id)
                            .put("name", ev.away.name)
                            .put("shortName", ev.away.shortName)
                            .put("abbr", ev.away.abbr)
                            .put("logo", ev.away.logo)
                            .put("score", ev.away.score)
                            .put("winner", ev.away.winner))
                )
            }
            root.put("events", eventsArr)
            val tablesObj = JSONObject()
            bundle.tablesByGroup.forEach { (grp, rows) ->
                val arr = JSONArray()
                rows.forEach { r ->
                    arr.put(
                        JSONObject()
                            .put("id", r.id)
                            .put("rank", r.rank)
                            .put("name", r.name)
                            .put("shortName", r.shortName)
                            .put("logo", r.logo)
                            .put("played", r.played)
                            .put("wins", r.wins)
                            .put("draws", r.draws)
                            .put("losses", r.losses)
                            .put("gf", r.gf)
                            .put("ga", r.ga)
                            .put("gd", r.gd)
                            .put("points", r.points)
                            .put("zone", r.zone.name)
                    )
                }
                tablesObj.put(grp.toString(), arr)
            }
            root.put("tables", tablesObj)
            val file = File(context.filesDir, "rfef_cache_${leagueId.replace('.', '_')}.json")
            file.writeText(root.toString())
        }
    }

    private suspend fun fetchLiveFotMob(
        leagueId: String,
        fotmobId: Int,
        groupsExpected: List<Int>
    ): RfefSeasonBundle? = withContext(Dispatchers.Default) {
        val slug = if (leagueId == "rfef.2") "segunda-federacion" else "primera-federacion"
        val prefix = if (leagueId == "rfef.2") "rfef2" else "rfef"
        val headers = mapOf(
            "Referer" to "https://www.fotmob.com/",
            "Origin" to "https://www.fotmob.com",
            "Accept" to "application/json, text/plain, */*"
        )
        val teamGroupMap = buildMap<String, Int> {
            if (leagueId == "rfef.2") {
                segundaRfefGroups().forEach { (grp, clubs) ->
                    clubs.forEach { (cid, _) -> put(cid, grp) }
                }
            }
        }

        val apiJson = runCatching {
            HttpClientProvider.fetchJson("$FOTMOB/api/leagues?id=$fotmobId", headers)
        }.getOrNull() ?: runCatching {
            HttpClientProvider.fetchJson("$FOTMOB/api/data/leagues?id=$fotmobId", headers)
        }.getOrNull()

        val allMatches = mutableListOf<JSONObject>()
        val officialTables = mutableMapOf<Int, List<StandingRow>>()

        if (apiJson != null) {
            val matchesArr = apiJson.optJSONObject("matches")?.optJSONArray("allMatches")
                ?: apiJson.optJSONObject("fixtures")?.optJSONArray("allMatches")
                ?: apiJson.optJSONObject("overview")?.optJSONObject("matches")?.optJSONArray("allMatches")
            if (matchesArr != null) {
                for (i in 0 until matchesArr.length()) {
                    matchesArr.optJSONObject(i)?.let { allMatches.add(it) }
                }
            }
            parseFotMobTables(
                apiJson.optJSONArray("table") ?: apiJson.optJSONObject("overview")?.optJSONArray("table"),
                officialTables,
                prefix
            )
        }

        if (allMatches.isEmpty() || officialTables.isEmpty()) {
            for (url in listOf("$FOTMOB/leagues/$fotmobId/fixtures/$slug")) {
                val html = runCatching {
                    HttpClientProvider.fetchText(url, mapOf("Referer" to "https://www.fotmob.com/"))
                }.getOrNull()
                if (!html.isNullOrBlank()) {
                    val marker = Regex("""id=["']__NEXT_DATA__["'][^>]*>""").find(html)
                    if (marker != null) {
                        val start = marker.range.last + 1
                        val end = html.indexOf("</script>", start)
                        if (end > start) {
                            val nextData = JSONObject(html.substring(start, end))
                            val props = nextData.optJSONObject("props")?.optJSONObject("pageProps")
                            if (allMatches.isEmpty()) {
                                val matchesArr = props?.optJSONObject("fixtures")?.optJSONArray("allMatches")
                                    ?: props?.optJSONObject("matches")?.optJSONArray("allMatches")
                                    ?: props?.optJSONObject("overview")?.optJSONObject("matches")?.optJSONArray("allMatches")
                                if (matchesArr != null) {
                                    for (i in 0 until matchesArr.length()) {
                                        matchesArr.optJSONObject(i)?.let { allMatches.add(it) }
                                    }
                                }
                            }
                            if (officialTables.isEmpty()) {
                                parseFotMobTables(
                                    props?.optJSONArray("table") ?: props?.optJSONObject("overview")?.optJSONArray("table"),
                                    officialTables,
                                    prefix
                                )
                            }
                        }
                    }
                }
                if (allMatches.isNotEmpty() && officialTables.isNotEmpty()) break
            }
        }

        if (allMatches.isEmpty()) return@withContext null

        val comp = Competitions.get(leagueId)
        val events = allMatches.mapNotNull { m ->
            val st = m.optJSONObject("status") ?: return@mapNotNull null
            val homeObj = m.optJSONObject("home") ?: return@mapNotNull null
            val awayObj = m.optJSONObject("away") ?: return@mapNotNull null
            val homeId = homeObj.optString("id")
            val awayId = awayObj.optString("id")
            val homeName = homeObj.optString("name")
            val awayName = awayObj.optString("name")
            if (homeId.isBlank() || awayId.isBlank() || homeName.isBlank() || awayName.isBlank()) {
                return@mapNotNull null
            }

            val groupHintText = listOf(
                m.optString("group"),
                m.optString("groupName"),
                m.optJSONObject("tournament")?.optString("name").orEmpty()
            ).firstOrNull { it.isNotBlank() }.orEmpty()
            val group = m.optString("group").toIntOrNull()?.takeIf { it in 1..5 }
                ?: m.optInt("groupId", 0).takeIf { it in 1..5 }
                ?: Regex("""(\d)""").find(groupHintText)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..5 }
                ?: teamGroupMap[homeId]
                ?: teamGroupMap[awayId]
                ?: 1

            val utcTime = st.optString("utcTime")
            val epoch = EspnService.parseEpoch(utcTime)
            val scoreStr = st.optString("scoreStr")
            val scoreMatch = Regex("""^(\d{1,2})\s*-\s*(\d{1,2})$""").find(scoreStr)
            val homeScore = scoreMatch?.groupValues?.get(1)?.toIntOrNull()
            val awayScore = scoreMatch?.groupValues?.get(2)?.toIntOrNull()
            val finished = st.optBoolean("finished", false)
            val started = st.optBoolean("started", false)
            val cancelled = st.optBoolean("cancelled", false)
            val state = when {
                cancelled -> MatchState.UNKNOWN
                finished && homeScore != null && awayScore != null -> MatchState.POST
                started -> MatchState.LIVE
                else -> MatchState.PRE
            }
            val roundNum = m.optString("round").toIntOrNull() ?: m.optInt("round", 0).takeIf { it > 0 }
            val pageUrl = m.optString("pageUrl")
            val liveClock = st.optJSONObject("liveTime")?.optString("short").orEmpty()
            val statusDetail = when {
                cancelled -> "Aplazado"
                state == MatchState.POST -> "Final"
                state == MatchState.LIVE -> liveClock.ifBlank { "En directo" }
                else -> formatHourOnly(epoch)
            }
            MatchEvent(
                id = "$prefix-${m.optString("id")}",
                leagueId = leagueId,
                leagueName = comp.name,
                dateIso = utcTime,
                epochMs = epoch,
                state = state,
                statusDetail = statusDetail,
                clock = liveClock,
                venue = "",
                city = "",
                broadcast = "",
                round = roundNum?.let { "Jornada $it" }.orEmpty(),
                note = "Grupo $group",
                home = MatchCompetitor(
                    id = "$prefix-team-$homeId",
                    name = homeName,
                    shortName = homeName,
                    abbr = homeName.take(3).uppercase(Locale.ROOT),
                    logo = teamLogo(homeId),
                    score = homeScore?.toString().orEmpty(),
                    winner = state == MatchState.POST && (homeScore ?: 0) > (awayScore ?: 0),
                    homeAway = "home"
                ),
                away = MatchCompetitor(
                    id = "$prefix-team-$awayId",
                    name = awayName,
                    shortName = awayName,
                    abbr = awayName.take(3).uppercase(Locale.ROOT),
                    logo = teamLogo(awayId),
                    score = awayScore?.toString().orEmpty(),
                    winner = state == MatchState.POST && (awayScore ?: 0) > (homeScore ?: 0),
                    homeAway = "away"
                ),
                isRfef = true,
                rfefGroup = group,
                rfefRound = roundNum,
                sourceUrl = if (pageUrl.startsWith("/")) "$FOTMOB$pageUrl" else "$FOTMOB/leagues/$fotmobId/fixtures/$slug"
            )
        }.sortedBy { it.epochMs }

        if (events.isEmpty()) return@withContext null
        val tables = groupsExpected.associateWith { grp ->
            officialTables[grp]?.takeIf { it.isNotEmpty() }
                ?: computeTableFromEvents(events, grp, isRfef2 = leagueId == "rfef.2", prefix = prefix)
        }
        RfefSeasonBundle(
            leagueId = leagueId,
            events = events,
            tablesByGroup = tables,
            isFallback = false,
            updatedAt = nowIso()
        )
    }

    private fun parseFotMobTables(
        tableArr: JSONArray?,
        out: MutableMap<Int, List<StandingRow>>,
        prefix: String
    ) {
        if (tableArr == null) return
        for (i in 0 until tableArr.length()) {
            val block = tableArr.optJSONObject(i) ?: continue
            val dataObj = block.optJSONObject("data") ?: continue
            val tables = dataObj.optJSONArray("tables")
            if (tables != null) {
                for (j in 0 until tables.length()) {
                    val t = tables.optJSONObject(j) ?: continue
                    val grpName = t.optString("leagueName")
                    val grpNum = Regex("""(\d)""").find(grpName)?.groupValues?.get(1)?.toIntOrNull() ?: (j + 1)
                    val rowsArr = t.optJSONObject("table")?.optJSONArray("all") ?: continue
                    out[grpNum] = parseFotMobRows(rowsArr, prefix)
                }
            } else {
                val rowsArr = dataObj.optJSONObject("table")?.optJSONArray("all")
                if (rowsArr != null) {
                    out[i + 1] = parseFotMobRows(rowsArr, prefix)
                }
            }
        }
    }

    private fun parseFotMobRows(arr: JSONArray, prefix: String): List<StandingRow> {
        return buildList {
            for (i in 0 until arr.length()) {
                val r = arr.optJSONObject(i) ?: continue
                val id = r.optString("id")
                val name = r.optString("name")
                val scoresStr = r.optString("scoresStr") // e.g. "28-14"
                val parts = scoresStr.split("-")
                val gf = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: 0
                val ga = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
                val zoneColor = r.optString("qualColor").lowercase(Locale.ROOT)
                val zone = when {
                    i == 0 || zoneColor.contains("2e7d32") || zoneColor.contains("00985f") -> StandingZone.PROMOTION_OR_UCL
                    i in 1..4 || zoneColor.contains("1976d2") || zoneColor.contains("005bb5") -> StandingZone.PLAYOFF_OR_UEL
                    i >= 15 || zoneColor.contains("c62828") || zoneColor.contains("ff0000") -> StandingZone.RELEGATION
                    else -> StandingZone.NONE
                }
                add(
                    StandingRow(
                        id = "$prefix-team-$id",
                        rank = r.optInt("idx", i + 1),
                        name = name,
                        shortName = r.optString("shortName").ifBlank { name },
                        logo = teamLogo(id),
                        played = r.optInt("played", 0),
                        wins = r.optInt("wins", 0),
                        draws = r.optInt("draws", 0),
                        losses = r.optInt("losses", 0),
                        gf = gf,
                        ga = ga,
                        gd = r.optInt("goalConDiff", gf - ga),
                        points = r.optInt("pts", 0),
                        zone = zone,
                        isRfef = true
                    )
                )
            }
        }.sortedBy { it.rank }
    }

    private suspend fun loadRfef1SnapshotFallback(): RfefSeasonBundle = withContext(Dispatchers.IO) {
        val raw = runCatching {
            context.assets.open("rfef1_snapshot.json").bufferedReader().use { it.readText() }
        }.getOrNull() ?: return@withContext RfefSeasonBundle("rfef.1", emptyList(), emptyMap(), true, "")

        val json = JSONObject(raw)
        val at = json.optString("at")
        val teams = json.optJSONObject("teams") ?: JSONObject()
        val rows = json.optJSONArray("rows") ?: JSONArray()
        val comp = Competitions.get("rfef.1")
        val events = buildList {
            for (i in 0 until rows.length()) {
                val r = rows.optJSONArray(i) ?: continue
                val id = r.optString(0)
                val group = r.optInt(1, 1)
                val dateIso = r.optString(2)
                val homeId = r.optString(3)
                val awayId = r.optString(4)
                val code = r.optString(5)
                val hs = if (r.isNull(6)) null else r.optInt(6)
                val asScore = if (r.isNull(7)) null else r.optInt(7)
                val path = r.optString(8)
                val homeName = teams.optString(homeId)
                val awayName = teams.optString(awayId)
                if (homeName.isBlank() || awayName.isBlank()) continue
                val epoch = EspnService.parseEpoch(dateIso)
                val state = when {
                    code == "f" && hs != null && asScore != null -> MatchState.POST
                    code == "l" -> MatchState.LIVE
                    code == "p" -> MatchState.PRE
                    else -> MatchState.UNKNOWN
                }
                add(
                    MatchEvent(
                        id = "rfef-$id",
                        leagueId = "rfef.1",
                        leagueName = comp.name,
                        dateIso = dateIso,
                        epochMs = epoch,
                        state = state,
                        statusDetail = if (state == MatchState.POST) "Final" else formatHourOnly(epoch),
                        clock = "",
                        venue = "",
                        city = "",
                        broadcast = "",
                        round = "",
                        note = "Grupo $group",
                        home = MatchCompetitor(
                            id = "rfef-team-$homeId",
                            name = homeName,
                            shortName = homeName,
                            abbr = homeName.take(3).uppercase(Locale.ROOT),
                            logo = teamLogo(homeId),
                            score = hs?.toString().orEmpty(),
                            winner = state == MatchState.POST && (hs ?: 0) > (asScore ?: 0),
                            homeAway = "home"
                        ),
                        away = MatchCompetitor(
                            id = "rfef-team-$awayId",
                            name = awayName,
                            shortName = awayName,
                            abbr = awayName.take(3).uppercase(Locale.ROOT),
                            logo = teamLogo(awayId),
                            score = asScore?.toString().orEmpty(),
                            winner = state == MatchState.POST && (asScore ?: 0) > (hs ?: 0),
                            homeAway = "away"
                        ),
                        isRfef = true,
                        rfefGroup = group,
                        sourceUrl = if (path.startsWith("/")) "$FOTMOB$path" else comp.officialUrl
                    )
                )
            }
        }.sortedBy { it.epochMs }

        val tables = listOf(1, 2).associateWith { g -> computeTableFromEvents(events, g, isRfef2 = false) }
        RfefSeasonBundle("rfef.1", events, tables, isFallback = true, updatedAt = at)
    }

    private fun loadRfef2BaselineFallback(): RfefSeasonBundle {
        val groups = segundaRfefGroups()
        val tables = mutableMapOf<Int, List<StandingRow>>()
        groups.forEach { (groupNum, clubs) ->
            tables[groupNum] = clubs.mapIndexed { idx, (cid, cname) ->
                val zone = when {
                    idx == 0 -> StandingZone.PROMOTION_OR_UCL
                    idx in 1..4 -> StandingZone.PLAYOFF_OR_UEL
                    idx >= clubs.size - 5 -> StandingZone.RELEGATION
                    else -> StandingZone.NONE
                }
                StandingRow(
                    id = "rfef2-team-$cid",
                    rank = idx + 1,
                    name = cname,
                    shortName = cname,
                    logo = teamLogo(cid),
                    played = 0,
                    wins = 0,
                    draws = 0,
                    losses = 0,
                    gf = 0,
                    ga = 0,
                    gd = 0,
                    points = 0,
                    zone = zone,
                    isRfef = true
                )
            }
        }
        return RfefSeasonBundle(
            leagueId = "rfef.2",
            events = emptyList(),
            tablesByGroup = tables,
            isFallback = true,
            updatedAt = nowIso(),
            unavailableReason = "No se pudieron obtener los marcadores en directo de 2ª RFEF en este momento. Consulta los marcadores oficiales actualizados en RFEF o FotMob."
        )
    }

    private fun computeTableFromEvents(
        events: List<MatchEvent>,
        group: Int,
        isRfef2: Boolean,
        prefix: String = if (isRfef2) "rfef2" else "rfef"
    ): List<StandingRow> {
        data class Acc(
            val id: String,
            val name: String,
            val logo: String,
            var played: Int = 0,
            var wins: Int = 0,
            var draws: Int = 0,
            var losses: Int = 0,
            var gf: Int = 0,
            var ga: Int = 0,
            var pts: Int = 0
        )

        val map = LinkedHashMap<String, Acc>()
        fun accFor(c: MatchCompetitor): Acc = map.getOrPut(c.id.ifBlank { "$prefix-team-${c.name}" }) { Acc(c.id, c.name, c.logo) }

        events.filter { it.rfefGroup == group }.forEach { ev ->
            val h = accFor(ev.home)
            val a = accFor(ev.away)
            if (ev.state != MatchState.POST) return@forEach
            val hs = ev.home.score.toIntOrNull() ?: return@forEach
            val asScore = ev.away.score.toIntOrNull() ?: return@forEach
            h.played++; a.played++
            h.gf += hs; h.ga += asScore
            a.gf += asScore; a.ga += hs
            when {
                hs > asScore -> { h.wins++; h.pts += 3; a.losses++ }
                hs < asScore -> { a.wins++; a.pts += 3; h.losses++ }
                else -> { h.draws++; a.draws++; h.pts++; a.pts++ }
            }
        }

        val sorted = map.values.sortedWith(
            compareByDescending<Acc> { it.pts }
                .thenByDescending { it.gf - it.ga }
                .thenByDescending { it.gf }
                .thenBy { it.name }
        )
        return sorted.mapIndexed { idx, acc ->
            val relegationCutoff = if (isRfef2) sorted.size - 5 else 15
            val zone = when {
                idx == 0 -> StandingZone.PROMOTION_OR_UCL
                idx in 1..4 -> StandingZone.PLAYOFF_OR_UEL
                idx >= relegationCutoff -> StandingZone.RELEGATION
                else -> StandingZone.NONE
            }
            StandingRow(
                id = acc.id,
                rank = idx + 1,
                name = acc.name,
                shortName = acc.name,
                logo = acc.logo,
                played = acc.played,
                wins = acc.wins,
                draws = acc.draws,
                losses = acc.losses,
                gf = acc.gf,
                ga = acc.ga,
                gd = acc.gf - acc.ga,
                points = acc.pts,
                zone = zone,
                isRfef = true
            )
        }
    }

    suspend fun loadRfefPlayerProfile(playerId: String, nameHint: String): PlayerProfile? = withContext(Dispatchers.Default) {
        val cleanId = playerId.filter { it.isDigit() }
        if (cleanId.isBlank()) return@withContext null
        val headers = mapOf(
            "Referer" to "https://www.fotmob.com/",
            "Origin" to "https://www.fotmob.com"
        )
        val json = runCatching {
            HttpClientProvider.fetchJson("$FOTMOB/api/playerData?id=$cleanId", headers)
        }.getOrNull() ?: return@withContext null
        parseFotMobPlayer(cleanId, nameHint, json)
    }

    suspend fun searchPlayerCareerByName(name: String, teamHint: String = ""): List<PlayerCareerGroup> = withContext(Dispatchers.Default) {
        val clean = name.trim()
        if (clean.length < 2) return@withContext emptyList()
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val headers = mapOf(
            "Referer" to "https://www.fotmob.com/",
            "Origin" to "https://www.fotmob.com"
        )
        val suggest = runCatching {
            HttpClientProvider.fetchText("$FOTMOB/api/search/suggest?term=$encoded&lang=es", headers)
        }.getOrNull() ?: return@withContext emptyList()

        val rootArr = runCatching { JSONArray(suggest) }.getOrNull() ?: return@withContext emptyList()
        var candidateId = ""
        outer@ for (i in 0 until rootArr.length()) {
            val section = rootArr.optJSONObject(i) ?: continue
            val suggestions = section.optJSONArray("suggestions") ?: continue
            for (j in 0 until suggestions.length()) {
                val s = suggestions.optJSONObject(j) ?: continue
                if (s.optString("type") == "player") {
                    candidateId = s.optString("id")
                    val teamName = s.optString("teamName").lowercase(Locale.ROOT)
                    if (teamHint.isBlank() || teamName.contains(teamHint.lowercase(Locale.ROOT))) {
                        break@outer
                    }
                }
            }
        }
        if (candidateId.isBlank()) return@withContext emptyList()
        val pJson = runCatching {
            HttpClientProvider.fetchJson("$FOTMOB/api/playerData?id=$candidateId", headers)
        }.getOrNull() ?: return@withContext emptyList()
        parseCareerGroups(pJson)
    }

    suspend fun loadTeamSquadFromFotMob(teamId: String): List<SquadPlayer> = withContext(Dispatchers.IO) {
        val cleanId = teamId.substringAfterLast("-").trim()
        if (cleanId.isBlank() || !cleanId.all(Char::isDigit)) return@withContext emptyList()
        val headers = mapOf(
            "Referer" to "https://www.fotmob.com/",
            "Origin" to "https://www.fotmob.com",
            "Accept" to "application/json, text/plain, */*"
        )
        var teamJson = runCatching {
            HttpClientProvider.fetchJson("$FOTMOB/api/teams?id=$cleanId", headers)
        }.getOrNull() ?: runCatching {
            HttpClientProvider.fetchJson("$FOTMOB/api/data/teams?id=$cleanId", headers)
        }.getOrNull()

        if (teamJson == null) {
            val html = runCatching {
                HttpClientProvider.fetchText("$FOTMOB/teams/$cleanId/overview", mapOf("Referer" to "https://www.fotmob.com/"))
            }.getOrNull()
            if (!html.isNullOrBlank()) {
                val marker = Regex("""id=["']__NEXT_DATA__["'][^>]*>""").find(html)
                if (marker != null) {
                    val start = marker.range.last + 1
                    val end = html.indexOf("</script>", start)
                    if (end > start) {
                        val nextData = runCatching { JSONObject(html.substring(start, end)) }.getOrNull()
                        val props = nextData?.optJSONObject("props")?.optJSONObject("pageProps")
                        teamJson = props?.optJSONObject("initialData") ?: props
                    }
                }
            }
        }
        if (teamJson == null) return@withContext emptyList()

        val groups = teamJson.optJSONObject("squad")?.optJSONArray("squad")
            ?: teamJson.optJSONArray("squad")
            ?: teamJson.optJSONObject("overview")?.optJSONObject("squad")?.optJSONArray("squad")
            ?: return@withContext emptyList()

        val out = mutableListOf<SquadPlayer>()
        val seenIds = HashSet<String>()
        fun addMember(m: JSONObject?, groupTitle: String) {
            if (m == null) return
            val roleKey = (m.optJSONObject("role")?.optString("key") ?: groupTitle).lowercase(Locale.ROOT)
            if (roleKey.contains("coach") || roleKey.contains("manager") || groupTitle.equals("coach", ignoreCase = true)) return
            val pid = m.optString("id").trim()
            val name = m.optString("name").trim()
            if (pid.isBlank() || name.isBlank() || !seenIds.add(pid)) return
            val rawPos = m.optJSONObject("role")?.optString("fallback")
                ?.ifBlank { m.optString("position") }
                ?.ifBlank { groupTitle }
                .orEmpty()
            val posEs = POSITION_ES[rawPos.lowercase(Locale.ROOT)] ?: when {
                groupTitle.contains("keep", true) -> "Portero"
                groupTitle.contains("def", true) -> "Defensa"
                groupTitle.contains("mid", true) -> "Centrocampista"
                groupTitle.contains("att", true) || groupTitle.contains("forw", true) -> "Delantero"
                else -> rawPos
            }
            val jersey = m.optString("shirtNumber").ifBlank { m.optString("jersey") }
                .takeIf { it != "null" && it.isNotBlank() }.orEmpty()
            val age = if (m.has("age") && !m.isNull("age")) m.optInt("age", 0).takeIf { it > 0 } else null
            val country = m.optString("cname").ifBlank { m.optString("ccode") }
            val goals = if (m.has("goals") && !m.isNull("goals")) m.optInt("goals") else null
            val assists = if (m.has("assists") && !m.isNull("assists")) m.optInt("assists") else null
            val matches = if (m.has("matches") && !m.isNull("matches")) m.optInt("matches") else null
            val photo = playerPhoto(pid)
            out.add(
                SquadPlayer(
                    id = "fm:$pid",
                    name = name,
                    jersey = jersey,
                    position = posEs,
                    slot = rawPos.take(3).uppercase(Locale.ROOT),
                    age = age,
                    nationality = country,
                    stats = PlayerSeasonStats(goals = goals, assists = assists, matches = matches),
                    photoUrl = photo,
                    fallbackPhotoUrl = photo,
                    isRfef = true
                )
            )
        }

        for (i in 0 until groups.length()) {
            val g = groups.optJSONObject(i) ?: continue
            val gTitle = g.optString("title")
            val members = g.optJSONArray("members")
            if (members != null) {
                for (j in 0 until members.length()) addMember(members.optJSONObject(j), gTitle)
            } else {
                addMember(g, "")
            }
        }
        out
    }

    suspend fun loadRfefMatchDetail(event: MatchEvent): MatchDetail? = withContext(Dispatchers.IO) {
        val cleanId = event.id.substringAfterLast("-").trim()
        if (cleanId.isBlank() || !cleanId.all(Char::isDigit)) return@withContext null
        val headers = mapOf(
            "Referer" to "https://www.fotmob.com/",
            "Origin" to "https://www.fotmob.com",
            "Accept" to "application/json, text/plain, */*"
        )
        val json = runCatching {
            HttpClientProvider.fetchJson("$FOTMOB/api/matchDetails?matchId=$cleanId", headers)
        }.getOrNull() ?: return@withContext null

        val content = json.optJSONObject("content") ?: JSONObject()
        val infoBox = content.optJSONObject("matchFacts")?.optJSONObject("infoBox")
        val venue = infoBox?.optJSONObject("Stadium")?.optString("name").orEmpty().ifBlank { event.venue }
        val referee = infoBox?.optJSONObject("Referee")?.optString("text").orEmpty()
        val officials = listOfNotNull(referee.takeIf { it.isNotBlank() })

        val rosters = mutableListOf<MatchRoster>()
        val lineup = content.optJSONObject("lineup")
        val sides = listOf(lineup?.optJSONObject("homeTeam"), lineup?.optJSONObject("awayTeam"))
        sides.forEachIndexed { idx, teamObj ->
            if (teamObj == null) return@forEachIndexed
            val isHome = idx == 0
            val tid = teamObj.optString("id").ifBlank { if (isHome) event.home.id else event.away.id }
            val tname = teamObj.optString("name").ifBlank { if (isHome) event.home.name else event.away.name }
            val formation = teamObj.optString("formation")
            val players = mutableListOf<MatchRosterPlayer>()
            fun collectGroup(arr: JSONArray?, starter: Boolean) {
                if (arr == null) return
                for (i in 0 until arr.length()) {
                    val p = arr.optJSONObject(i) ?: continue
                    val pid = p.optString("id").trim()
                    val pname = p.optString("name").trim()
                    if (pname.isBlank()) continue
                    val photo = if (pid.isNotBlank()) playerPhoto(pid) else ""
                    val posRaw = p.optString("usualPlayingPositionName").ifBlank { p.optString("position") }
                    players.add(
                        MatchRosterPlayer(
                            id = if (pid.isNotBlank()) "fm:$pid" else "",
                            name = pname,
                            jersey = p.optString("shirtNumber").takeIf { it != "null" }.orEmpty(),
                            starter = starter,
                            position = POSITION_ES[posRaw.lowercase(Locale.ROOT)] ?: posRaw,
                            subbedIn = false,
                            subbedOut = false,
                            photoUrl = photo,
                            fallbackPhotoUrl = photo,
                            isRfef = true
                        )
                    )
                }
            }
            val startersArr = teamObj.optJSONArray("starters")
            if (startersArr != null) {
                for (i in 0 until startersArr.length()) {
                    val maybeRow = startersArr.opt(i)
                    if (maybeRow is JSONArray) collectGroup(maybeRow, true)
                    else if (maybeRow is JSONObject) {
                        val rowArr = maybeRow.optJSONArray("players")
                        if (rowArr != null) collectGroup(rowArr, true)
                        else collectGroup(JSONArray().put(maybeRow), true)
                    }
                }
            }
            collectGroup(teamObj.optJSONArray("subs"), false)
            if (players.isNotEmpty()) {
                rosters.add(
                    MatchRoster(
                        teamId = tid,
                        teamName = tname,
                        logo = teamLogo(tid.substringAfterLast("-")),
                        formation = formation,
                        players = players
                    )
                )
            }
        }

        val keyEvents = mutableListOf<MatchKeyEvent>()
        val eventsArr = content.optJSONObject("matchFacts")?.optJSONObject("events")?.optJSONArray("events")
        if (eventsArr != null) {
            for (i in 0 until eventsArr.length()) {
                val e = eventsArr.optJSONObject(i) ?: continue
                val type = e.optString("type")
                if (type.isBlank() || type.equals("HalfTime", true) || type.equals("FullTime", true)) continue
                val min = e.optString("timeStr").ifBlank { e.optInt("time", 0).takeIf { it > 0 }?.let { "$it'" }.orEmpty() }
                val playerName = e.optJSONObject("player")?.optString("name").orEmpty()
                    .ifBlank { e.optString("nameStr") }
                val assistName = e.optJSONObject("assistInput")?.optString("name").orEmpty()
                val names = listOfNotNull(playerName.takeIf { it.isNotBlank() }, assistName.takeIf { it.isNotBlank() })
                keyEvents.add(
                    MatchKeyEvent(
                        type = if (type.equals("Goal", true)) "Gol" else if (type.equals("Card", true)) "Tarjeta" else type,
                        clock = min,
                        teamId = if (e.optBoolean("isHome", true)) event.home.id else event.away.id,
                        scoring = type.equals("Goal", true),
                        players = names,
                        text = e.optString("overloadTimeStr").ifBlank { names.joinToString(" · ") }
                    )
                )
            }
        }

        val statPairs = mutableListOf<StatPair>()
        val statsGroups = content.optJSONObject("stats")?.optJSONObject("Periods")?.optJSONObject("All")?.optJSONArray("stats")
            ?: content.optJSONObject("stats")?.optJSONArray("stats")
        if (statsGroups != null) {
            for (i in 0 until statsGroups.length()) {
                val items = statsGroups.optJSONObject(i)?.optJSONArray("stats") ?: continue
                for (j in 0 until items.length()) {
                    val s = items.optJSONObject(j) ?: continue
                    val vals = s.optJSONArray("stats") ?: continue
                    if (vals.length() >= 2) {
                        val title = s.optString("title")
                        if (title.isNotBlank()) {
                            statPairs.add(
                                StatPair(
                                    key = s.optString("key").ifBlank { title },
                                    label = title,
                                    homeValue = vals.optString(0),
                                    awayValue = vals.optString(1)
                                )
                            )
                        }
                    }
                }
            }
        }

        MatchDetail(
            event = event,
            venue = venue,
            attendance = 0,
            officials = officials,
            stats = statPairs,
            rosters = rosters,
            keyEvents = keyEvents,
            commentary = emptyList()
        )
    }

    suspend fun loadRfefLeagueLeaders(leagueId: String): LeagueLeaders? = withContext(Dispatchers.IO) {
        val fotmobId = if (leagueId == "rfef.2") 9138 else 8968
        val headers = mapOf(
            "Referer" to "https://www.fotmob.com/",
            "Origin" to "https://www.fotmob.com",
            "Accept" to "application/json, text/plain, */*"
        )
        val apiJson = runCatching {
            HttpClientProvider.fetchJson("$FOTMOB/api/leagues?id=$fotmobId", headers)
        }.getOrNull() ?: return@withContext null

        val playerStatsArr = apiJson.optJSONObject("stats")?.optJSONArray("players")
            ?: apiJson.optJSONObject("overview")?.optJSONObject("topPlayers")?.let { topObj ->
                val list = JSONArray()
                topObj.optJSONArray("byGoals")?.let { g ->
                    list.put(JSONObject().put("fetchAllUrl", "").put("header", "goals").put("topThree", g))
                }
                topObj.optJSONArray("byAssists")?.let { a ->
                    list.put(JSONObject().put("fetchAllUrl", "").put("header", "assists").put("topThree", a))
                }
                list
            }
            ?: return@withContext null

        val scorers = mutableListOf<LeaderEntry>()
        val assisters = mutableListOf<LeaderEntry>()

        fun parseStatArray(arr: JSONArray?, target: MutableList<LeaderEntry>) {
            if (arr == null) return
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val pid = item.optString("id").ifBlank { item.optString("ParticipantId") }.trim()
                val name = item.optString("name").ifBlank { item.optString("ParticipantName") }.trim()
                if (pid.isBlank() || name.isBlank()) continue
                val tid = item.optString("teamId").ifBlank { item.optString("TeamId") }.trim()
                val teamName = item.optString("teamName").ifBlank { item.optString("TeamName") }.trim()
                val value = item.optDouble("value", Double.NaN).takeIf { !it.isNaN() }
                    ?: item.optDouble("StatValue", Double.NaN).takeIf { !it.isNaN() }
                    ?: item.optDouble("statValue", 0.0)
                val photo = playerPhoto(pid)
                target.add(
                    LeaderEntry(
                        id = "fm:$pid",
                        name = name,
                        team = teamName,
                        teamId = if (tid.isNotBlank()) "${if (leagueId == "rfef.2") "rfef2" else "rfef"}-team-$tid" else "",
                        logo = if (tid.isNotBlank()) teamLogo(tid) else "",
                        value = value,
                        games = item.optInt("matchesPlayed", 0).takeIf { it > 0 },
                        leagueId = leagueId,
                        photoUrl = photo,
                        fallbackPhotoUrl = photo
                    )
                )
            }
        }

        for (i in 0 until playerStatsArr.length()) {
            val block = playerStatsArr.optJSONObject(i) ?: continue
            val header = (block.optString("header") + " " + block.optString("name") + " " + block.optString("localizedTitleId")).lowercase(Locale.ROOT)
            val fetchUrl = block.optString("fetchAllUrl")
            var itemsArr = block.optJSONArray("topThree")
            if (fetchUrl.startsWith("http")) {
                val fullJson = runCatching { HttpClientProvider.fetchJson(fetchUrl, headers) }.getOrNull()
                val topLists = fullJson?.optJSONArray("TopLists")?.optJSONObject(0)?.optJSONArray("StatList")
                if (topLists != null && topLists.length() > 0) itemsArr = topLists
            }
            if ((header.contains("goal") || header.contains("gol")) && !header.contains("conced") && scorers.isEmpty()) {
                parseStatArray(itemsArr, scorers)
            } else if (header.contains("assist") && assisters.isEmpty()) {
                parseStatArray(itemsArr, assisters)
            }
        }
        if (scorers.isEmpty() && assisters.isEmpty()) return@withContext null
        LeagueLeaders(2026, scorers, assisters)
    }

    private fun parseFotMobPlayer(id: String, nameHint: String, json: JSONObject): PlayerProfile {
        val name = json.optString("name").ifBlank { nameHint }
        val teamName = json.optJSONObject("primaryTeam")?.optString("teamName").orEmpty()
        val meta = json.optJSONArray("playerInformation") ?: JSONArray()
        var age: Int? = null
        var country = ""
        var position = ""
        for (i in 0 until meta.length()) {
            val item = meta.optJSONObject(i) ?: continue
            val title = item.optString("translationKey").ifBlank { item.optString("title") }.lowercase(Locale.ROOT)
            val valObj = item.optJSONObject("value")
            val fallbackVal = valObj?.optString("fallback").orEmpty()
            when {
                title.contains("age") -> age = fallbackVal.filter(Char::isDigit).toIntOrNull()
                title.contains("country") || title.contains("nationality") -> country = fallbackVal
                title.contains("position") -> position = POSITION_ES[fallbackVal.lowercase(Locale.ROOT)] ?: fallbackVal
            }
        }
        if (position.isBlank()) {
            val posDesc = json.optJSONObject("positionDescription")?.optJSONObject("primaryPosition")?.optString("label").orEmpty()
            position = POSITION_ES[posDesc.lowercase(Locale.ROOT)] ?: posDesc
        }
        return PlayerProfile(
            id = id,
            name = name,
            photoUrl = playerPhoto(id),
            clubId = json.optJSONObject("primaryTeam")?.optString("teamId"),
            clubName = teamName,
            nationality = country,
            age = age,
            position = position,
            activeLeagueId = "rfef.1",
            activeSeasonYear = 2026,
            availableLeagues = listOf("rfef.1"),
            availableYears = listOf(2026),
            stats = null,
            career = parseCareerGroups(json),
            isRfef = true
        )
    }

    private fun parseCareerGroups(json: JSONObject): List<PlayerCareerGroup> {
        val itemsObj = json.optJSONObject("careerHistory")?.optJSONObject("careerItems") ?: return emptyList()
        val groups = mutableListOf<PlayerCareerGroup>()
        val order = listOf("senior", "national team", "national team youth", "youth")
        for (key in order) {
            val arr = itemsObj.optJSONArray(key) ?: continue
            val entries = buildList {
                for (i in 0 until arr.length()) {
                    val e = arr.optJSONObject(i) ?: continue
                    val team = e.optString("team")
                    if (team.isBlank()) continue
                    val start = e.optString("startDate").take(4)
                    val end = e.optString("endDate").take(4)
                    add(
                        PlayerCareerEntry(
                            team = team,
                            startYear = start,
                            endYear = end,
                            active = e.optBoolean("active", false),
                            apps = if (e.has("appearances") && !e.isNull("appearances")) e.optInt("appearances") else null,
                            goals = if (e.has("goals") && !e.isNull("goals")) e.optInt("goals") else null,
                            assists = if (e.has("assists") && !e.isNull("assists")) e.optInt("assists") else null
                        )
                    )
                }
            }
            if (entries.isNotEmpty()) {
                groups.add(PlayerCareerGroup(KIND_LABELS[key] ?: key, entries))
            }
        }
        return groups
    }

    private val hourFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    }

    private val isoUtcFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    private fun formatHourOnly(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        return hourFmt.get()!!.format(epochMs)
    }

    private fun formatIso(epochMs: Long): String {
        return isoUtcFmt.get()!!.format(epochMs)
    }

    private fun nowIso(): String = formatIso(System.currentTimeMillis())

    private fun segundaRfefGroups(): Map<Int, List<Pair<String, String>>> = mapOf(
        1 to listOf(
            "7860" to "Real Valladolid Promesas", "161745" to "Deportivo Fabril",
            "189614" to "Numancia", "8386" to "Compostela",
            "8382" to "Langreo", "189598" to "Marino de Luanco",
            "8375" to "Real Ávila", "161845" to "Salamanca UDS",
            "189600" to "Gimnástica Segoviana", "8385" to "Guijuelo",
            "189605" to "Rayo Cantabria", "189608" to "Laredo",
            "189603" to "Bergantiños", "189604" to "Coruxo",
            "189607" to "Escobedo", "189609" to "Llanera",
            "189610" to "Real Avilés B", "189611" to "Arenteiro B"
        ),
        2 to listOf(
            "7880" to "UD Logroñés", "189620" to "SD Logroñés",
            "189621" to "Eibar B", "189622" to "Alavés B",
            "189623" to "Real Sociedad C", "189624" to "Tudelano",
            "189625" to "Utebo", "189626" to "Barbastro",
            "189627" to "Ejea", "189628" to "Teruel",
            "189629" to "Alfaro", "189630" to "Anguiano",
            "189632" to "Calahorra", "189633" to "Izarra",
            "189634" to "Subiza", "189635" to "Gernika",
            "189636" to "Arenas Club", "189637" to "Vitoria"
        ),
        3 to listOf(
            "8229" to "Sant Andreu", "189639" to "CE Europa",
            "189640" to "Sabadell", "189641" to "Espanyol B",
            "189642" to "Valencia Mestalla", "189643" to "Elche Ilicitano",
            "189644" to "Atlético Baleares", "189645" to "Peña Deportiva",
            "189646" to "Lleida CF", "189647" to "Terrassa",
            "189648" to "Badalona Futur", "189649" to "Olot",
            "189650" to "Cornellà", "189651" to "Torrent",
            "189652" to "Alzira", "189653" to "Andratx",
            "189654" to "Ibiza Islas Pitiusas", "189655" to "Mallorca B"
        ),
        4 to listOf(
            "7799" to "Real Jaén", "189660" to "UCAM Murcia",
            "189661" to "Xerez CD", "189662" to "Xerez Deportivo",
            "189663" to "Recreativo Granada", "189664" to "Almería B",
            "189665" to "Cádiz Mirandilla", "189666" to "San Fernando",
            "189667" to "Balompédica Linense", "189668" to "Estepona",
            "189669" to "Juventud Torremolinos", "189670" to "Linares Deportivo",
            "189671" to "Antoniano", "189672" to "La Unión Atlético",
            "189673" to "Águilas FC", "189675" to "Minera",
            "189676" to "Orihuela", "189677" to "Don Benito"
        ),
        5 to listOf(
            "189674" to "Rayo Majadahonda", "189680" to "Getafe B",
            "189681" to "Real Madrid C", "189682" to "Sanse",
            "189683" to "Navalcarnero", "189684" to "Unión Adarve",
            "189685" to "Moscardó", "189686" to "Móstoles URJC",
            "189687" to "Illescas", "189688" to "Guadalajara",
            "189689" to "Talavera de la Reina", "189690" to "Conquense",
            "189691" to "Cacereño", "189692" to "Coria",
            "189693" to "Tenerife B", "189694" to "Atlético Paso",
            "189695" to "Unión Sur Yaiza", "189696" to "Melilla"
        )
    )
}
