package com.example.data.remote

import com.example.data.model.PlayerCareerEntry
import com.example.data.model.PlayerCareerGroup
import com.example.data.model.PlayerSearchResult
import com.example.data.model.PlayerSeasonStats
import com.example.data.model.SquadPlayer
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class PlayerMediaAndCareerBundle(
    val photoUrl: String = "",
    val fallbackPhotoUrl: String = "",
    val career: List<PlayerCareerGroup> = emptyList(),
    val nationalityHint: String = "",
    val clubHint: String = ""
)

class PlayerMediaAndCareerService(
    private val fotMobService: FotMobRfefService
) {
    private val bundleCache = ConcurrentHashMap<String, PlayerMediaAndCareerBundle>()
    private val photoCache = ConcurrentHashMap<String, String>()
    private val crestCache = ConcurrentHashMap<String, String>()
    private val clubRosterCache = ConcurrentHashMap<String, Map<String, List<String>>>()

    suspend fun resolveMediaAndCareer(
        playerName: String,
        clubNameHint: String = ""
    ): PlayerMediaAndCareerBundle = coroutineScope {
        val cleanName = playerName.trim()
        if (cleanName.isBlank()) return@coroutineScope PlayerMediaAndCareerBundle()

        val cacheKey = "${cleanName.lowercase(Locale.ROOT)}|${clubNameHint.lowercase(Locale.ROOT)}"
        bundleCache[cacheKey]?.let { return@coroutineScope it }

        val fotMobDef = async {
            runCatching { fetchFotMobPlayerBundle(cleanName, clubNameHint) }.getOrNull()
        }
        val sportsDbDef = async {
            runCatching { fetchTheSportsDbBundle(cleanName, clubNameHint) }.getOrNull()
        }
        val wikiDef = async {
            runCatching { fetchWikipediaAndWikidataBundle(cleanName, clubNameHint) }.getOrNull()
        }
        val wikidataPhotoDef = async {
            runCatching { fetchWikidataPlayerPhoto(cleanName, clubNameHint) }.getOrNull()
        }

        val fotMob = fotMobDef.await()
        val sportsDb = sportsDbDef.await()
        val wiki = wikiDef.await()
        val wdPhoto = wikidataPhotoDef.await().orEmpty()

        val rawCandidates = listOfNotNull(
            HttpClientProvider.normalizeHttps(sportsDb?.photoUrl).takeIf { it.isNotBlank() },
            HttpClientProvider.normalizeHttps(fotMob?.photoUrl).takeIf { it.isNotBlank() },
            HttpClientProvider.normalizeHttps(wiki?.photoUrl).takeIf { it.isNotBlank() },
            HttpClientProvider.normalizeHttps(wdPhoto).takeIf { it.isNotBlank() }
        ).distinct()

        var verified = rawCandidates.firstOrNull { HttpClientProvider.urlExists(it) }
        if (verified == null) {
            val commonsFallback = HttpClientProvider.normalizeHttps(
                runCatching { fetchWikimediaCommonsPlayerPhoto(cleanName, clubNameHint) }.getOrNull().orEmpty()
            )
            if (commonsFallback.isNotBlank() && HttpClientProvider.urlExists(commonsFallback)) {
                verified = commonsFallback
            }
        }
        val bestPhoto = verified ?: rawCandidates.firstOrNull().orEmpty()
        val fallbackPhoto = rawCandidates.firstOrNull { it != bestPhoto }.orEmpty()

        val bestCareer = listOfNotNull(
            fotMob?.career?.takeIf { it.isNotEmpty() },
            wiki?.career?.takeIf { it.isNotEmpty() },
            sportsDb?.career?.takeIf { it.isNotEmpty() }
        ).firstOrNull().orEmpty()

        val result = PlayerMediaAndCareerBundle(
            photoUrl = bestPhoto,
            fallbackPhotoUrl = fallbackPhoto,
            career = bestCareer,
            nationalityHint = sportsDb?.nationalityHint.orEmpty().ifBlank { wiki?.nationalityHint.orEmpty() },
            clubHint = sportsDb?.clubHint.orEmpty()
        )
        if (bestPhoto.isNotBlank()) {
            photoCache[cleanName.lowercase(Locale.ROOT)] = bestPhoto
        }
        if (bestPhoto.isNotBlank() || bestCareer.isNotEmpty()) {
            if (bundleCache.size > 150) bundleCache.clear()
            bundleCache[cacheKey] = result
        }
        result
    }

    fun matchCandidatesFromRosterMap(
        playerName: String,
        clubPhotoMap: Map<String, List<String>>
    ): List<String> {
        if (clubPhotoMap.isEmpty() || playerName.isBlank()) return emptyList()
        val norm = normalize(playerName)
        clubPhotoMap[norm]?.let { if (it.isNotEmpty()) return it }
        val tokens = norm.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }
        if (tokens.size >= 2) {
            val firstLast = "${tokens.first()} ${tokens.last()}"
            clubPhotoMap[firstLast]?.let { if (it.isNotEmpty()) return it }
            val initLast = "${tokens.first().first()} ${tokens.last()}"
            clubPhotoMap[initLast]?.let { if (it.isNotEmpty()) return it }
        }
        val last = tokens.lastOrNull().orEmpty()
        if (last.length >= 4) {
            clubPhotoMap["surname:$last"]?.let { if (it.isNotEmpty()) return it }
        }
        // Fuzzy match within same club roster (handles typos like "Adrián Arnun" vs "Adrián Arnu")
        if (tokens.size >= 2 && last.length >= 3) {
            val firstTok = tokens.first()
            var bestDist = 3
            var bestUrls: List<String>? = null
            for ((k, urls) in clubPhotoMap) {
                if (k.startsWith("surname:") || urls.isEmpty()) continue
                val kTokens = k.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
                if (kTokens.size < 2) continue
                val kFirst = kTokens.first()
                val kLast = kTokens.last()
                if (kLast.length < 3) continue
                val firstMatches = kFirst == firstTok ||
                    (firstTok.length >= 3 && kFirst.length >= 3 && (kFirst.startsWith(firstTok.take(3)) || firstTok.startsWith(kFirst.take(3)))) ||
                    (kFirst.length == 1 && firstTok.startsWith(kFirst)) ||
                    (firstTok.length == 1 && kFirst.startsWith(firstTok))
                if (!firstMatches) continue
                val dist = levenshtein(last, kLast)
                val prefixMatch = (last.length >= 4 && kLast.length >= 4 && (last.startsWith(kLast) || kLast.startsWith(last)))
                if (dist <= 2 || prefixMatch) {
                    val effective = if (prefixMatch) minOf(dist, 1) else dist
                    if (effective < bestDist) {
                        bestDist = effective
                        bestUrls = urls
                    }
                }
            }
            if (!bestUrls.isNullOrEmpty()) return bestUrls
        }
        if (last.length >= 5) {
            val trimmedLast = last.dropLast(1)
            clubPhotoMap["surname:$trimmedLast"]?.let { if (it.isNotEmpty()) return it }
        }
        return emptyList()
    }

    suspend fun resolveClubSquadPhotoMap(
        teamName: String,
        fotmobTeamIdHint: String = ""
    ): Map<String, List<String>> = coroutineScope {
        val cleanTeam = teamName.trim()
        val cleanFmId = fotmobTeamIdHint.substringAfterLast("-").trim().takeIf { it.all(Char::isDigit) }.orEmpty()
        if (cleanTeam.isBlank() && cleanFmId.isBlank()) return@coroutineScope emptyMap()
        val cacheKey = "${normalize(cleanTeam)}|$cleanFmId"
        clubRosterCache[cacheKey]?.let { return@coroutineScope it }

        val queries = listOf(
            cleanTeam,
            cleanTeam.replace(Regex("^(CD|UD|CF|AD|RC|RCD|SD|CA|CE|Real Club Deportivo|Real Club|Club Deportivo|Atlético|Atletico)\\s+", RegexOption.IGNORE_CASE), "").trim()
        ).filter { it.length >= 3 }.distinct()

        val fotmobDef = async {
            val idToLoad = cleanFmId.ifBlank { findFotMobTeamId(cleanTeam, queries) }
            if (idToLoad.isNotBlank()) {
                runCatching { fotMobService.loadTeamSquadFromFotMob(idToLoad) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
        }

        val tsdbDef = async {
            runCatching { fetchTheSportsDbTeamPlayers(cleanTeam, queries) }.getOrDefault(emptyList())
        }

        val fmPlayers = fotmobDef.await()
        val tsdbPlayers = tsdbDef.await()

        val rawBuckets = LinkedHashMap<String, LinkedHashSet<String>>()
        val surnameOwners = HashMap<String, MutableSet<String>>()

        fun registerEntry(name: String, url: String) {
            val normUrl = HttpClientProvider.normalizeHttps(url)
            if (name.isBlank() || normUrl.isBlank()) return
            val norm = normalize(name)
            rawBuckets.getOrPut(norm) { LinkedHashSet() }.add(normUrl)
            val tokens = norm.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }
            if (tokens.size >= 2) {
                val firstLast = "${tokens.first()} ${tokens.last()}"
                rawBuckets.getOrPut(firstLast) { LinkedHashSet() }.add(normUrl)
                val initLast = "${tokens.first().first()} ${tokens.last()}"
                rawBuckets.getOrPut(initLast) { LinkedHashSet() }.add(normUrl)
            }
            val last = tokens.lastOrNull().orEmpty()
            if (last.length >= 4) {
                surnameOwners.getOrPut(last) { HashSet() }.add(norm)
                rawBuckets.getOrPut("candidate_surname:$last") { LinkedHashSet() }.add(normUrl)
            }
        }

        // Prefer TSDB cutouts/thumbs when present, alongside FotMob portraits
        tsdbPlayers.forEach { (name, photo) -> registerEntry(name, photo) }
        fmPlayers.forEach { sp -> registerEntry(sp.name, sp.photoUrl) }

        val finalMap = LinkedHashMap<String, List<String>>()
        rawBuckets.forEach { (k, urls) ->
            if (!k.startsWith("candidate_surname:")) {
                finalMap[k] = urls.toList()
            }
        }
        surnameOwners.forEach { (surname, owners) ->
            if (owners.size == 1) {
                rawBuckets["candidate_surname:$surname"]?.let { urls ->
                    finalMap["surname:$surname"] = urls.toList()
                }
            }
        }
        if (finalMap.isNotEmpty()) {
            if (clubRosterCache.size > 120) clubRosterCache.clear()
            clubRosterCache[cacheKey] = finalMap
        }
        finalMap
    }

    suspend fun buildFallbackRfefSquad(teamName: String): List<SquadPlayer> = coroutineScope {
        val clean = teamName.trim()
        if (clean.length < 2) return@coroutineScope emptyList()
        val queries = listOf(
            clean,
            clean.replace(Regex("^(CD|UD|CF|AD|RC|RCD|SD|CA|CE|Real Club|Club Deportivo)\\s+", RegexOption.IGNORE_CASE), "").trim()
        ).filter { it.length >= 3 }.distinct()

        val fmId = findFotMobTeamId(clean, queries)
        if (fmId.isNotBlank()) {
            val fmSquad = runCatching { fotMobService.loadTeamSquadFromFotMob(fmId) }.getOrDefault(emptyList())
            if (fmSquad.isNotEmpty()) return@coroutineScope fmSquad
        }

        val tsdbTeamId = findTheSportsDbTeamId(clean, queries) ?: return@coroutineScope emptyList()
        val json = runCatching {
            HttpClientProvider.fetchJson("https://www.thesportsdb.com/api/v1/json/3/lookup_all_players.php?id=$tsdbTeamId")
        }.getOrNull() ?: return@coroutineScope emptyList()
        val arr = json.optJSONArray("player") ?: return@coroutineScope emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                val pid = p.optString("idPlayer").trim()
                val pname = p.optString("strPlayer").trim()
                if (pid.isBlank() || pname.isBlank()) continue
                val posRaw = p.optString("strPosition").trim()
                if (posRaw.contains("Manager", true) || posRaw.contains("Coach", true)) continue
                val photo = HttpClientProvider.normalizeHttps(
                    p.optString("strCutout").ifBlank { p.optString("strThumb") }.ifBlank { p.optString("strRender") }
                )
                add(
                    SquadPlayer(
                        id = "tsdb:$pid",
                        name = pname,
                        jersey = p.optString("strNumber").takeIf { it != "0" }.orEmpty(),
                        position = translateTsdbPosition(posRaw),
                        slot = posRaw.take(3).uppercase(Locale.ROOT),
                        age = null,
                        nationality = p.optString("strNationality"),
                        stats = PlayerSeasonStats(),
                        photoUrl = photo,
                        fallbackPhotoUrl = photo,
                        isRfef = true
                    )
                )
            }
        }
    }

    private fun translateTsdbPosition(raw: String): String {
        val low = raw.lowercase(Locale.ROOT)
        return when {
            low.contains("keep") || low.contains("goalie") -> "Portero"
            low.contains("back") || low.contains("defend") -> "Defensa"
            low.contains("mid") -> "Centrocampista"
            low.contains("wing") -> "Extremo"
            low.contains("forw") || low.contains("strik") || low.contains("attack") -> "Delantero"
            else -> raw
        }
    }

    private suspend fun findFotMobTeamId(cleanTeam: String, queries: List<String>): String {
        val headers = mapOf("Referer" to "https://www.fotmob.com/", "Origin" to "https://www.fotmob.com")
        val normTarget = normalize(cleanTeam)
        val wantsSub = Regex("\\b(promesas|castilla|atletico|atletic|madrileno|deportivo|femenino|women|juvenil|b|c)\\b").containsMatchIn(normTarget)
        var bestId = ""
        var bestScore = Int.MIN_VALUE
        for (q in queries.take(2)) {
            val enc = URLEncoder.encode(q, "UTF-8")
            val txt = runCatching {
                HttpClientProvider.fetchText("https://www.fotmob.com/api/search/suggest?term=$enc&lang=es", headers)
            }.getOrNull() ?: continue
            val arr = runCatching { JSONArray(txt) }.getOrNull() ?: continue
            for (i in 0 until arr.length()) {
                val sugs = arr.optJSONObject(i)?.optJSONArray("suggestions") ?: continue
                for (j in 0 until sugs.length()) {
                    val s = sugs.optJSONObject(j) ?: continue
                    if (s.optString("type") != "team") continue
                    val tid = s.optString("id").trim()
                    val tName = s.optString("name").trim()
                    if (tid.isBlank() || !sharesClubToken(cleanTeam, tName)) continue
                    val normCand = normalize(tName)
                    var score = 1
                    if (normCand == normTarget) score += 25
                    else if (normCand.contains(normTarget) || normTarget.contains(normCand)) score += 10
                    if (!wantsSub && Regex("\\b(promesas|castilla|atletico|atletic|madrileno|femenino|women|juvenil|u19|b|c)\\b").containsMatchIn(normCand)) {
                        score -= 18
                    }
                    if (score > bestScore) {
                        bestScore = score
                        bestId = tid
                    }
                }
            }
            if (bestScore >= 20) break
        }
        return bestId
    }

    private suspend fun findTheSportsDbTeamId(cleanTeam: String, queries: List<String>): String? {
        for (q in queries.take(2)) {
            val enc = URLEncoder.encode(q, "UTF-8")
            val json = runCatching {
                HttpClientProvider.fetchJson("https://www.thesportsdb.com/api/v1/json/3/searchteams.php?t=$enc")
            }.getOrNull() ?: continue
            val arr = json.optJSONArray("teams") ?: continue
            var bestId: String? = null
            var bestScore = -1
            for (i in 0 until minOf(arr.length(), 8)) {
                val t = arr.optJSONObject(i) ?: continue
                val sp = t.optString("strSport")
                if (sp.isNotBlank() && !sp.equals("Soccer", true) && !sp.equals("Football", true)) continue
                val tName = t.optString("strTeam")
                if (!sharesClubToken(cleanTeam, tName)) continue
                val normTarget = normalize(cleanTeam)
                val normCand = normalize(tName)
                var score = 1
                if (normCand == normTarget) score += 10
                else if (normCand.contains(normTarget) || normTarget.contains(normCand)) score += 5
                if (t.optString("strCountry").contains("Spain", true)) score += 4
                if (score > bestScore) {
                    bestScore = score
                    bestId = t.optString("idTeam")
                }
            }
            if (!bestId.isNullOrBlank()) return bestId
        }
        return null
    }

    private suspend fun fetchTheSportsDbTeamPlayers(cleanTeam: String, queries: List<String>): List<Pair<String, String>> {
        val teamId = findTheSportsDbTeamId(cleanTeam, queries) ?: return emptyList()
        val json = runCatching {
            HttpClientProvider.fetchJson("https://www.thesportsdb.com/api/v1/json/3/lookup_all_players.php?id=$teamId")
        }.getOrNull() ?: return emptyList()
        val arr = json.optJSONArray("player") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                val pname = p.optString("strPlayer").trim()
                val photo = HttpClientProvider.normalizeHttps(
                    p.optString("strCutout").ifBlank { p.optString("strThumb") }.ifBlank { p.optString("strRender") }
                )
                if (pname.isNotBlank() && photo.isNotBlank()) {
                    add(pname to photo)
                }
            }
        }
    }

    suspend fun resolveQuickPhoto(
        playerName: String,
        clubHint: String = "",
        clubPhotoMap: Map<String, List<String>> = emptyMap()
    ): String = coroutineScope {
        val clean = playerName.trim()
        if (clean.isBlank()) return@coroutineScope ""
        val key = "${clean.lowercase(Locale.ROOT)}|${clubHint.lowercase(Locale.ROOT)}"
        photoCache[key]?.let { if (it.isNotBlank()) return@coroutineScope it }
        if (clubHint.isBlank()) {
            photoCache[clean.lowercase(Locale.ROOT)]?.let { if (it.isNotBlank()) return@coroutineScope it }
        }

        val rosterCandidates = matchCandidatesFromRosterMap(clean, clubPhotoMap)
            .map { HttpClientProvider.normalizeHttps(it) }
            .filter { it.isNotBlank() }
            .distinct()
        for (rc in rosterCandidates) {
            if (HttpClientProvider.urlExists(rc)) {
                photoCache[key] = rc
                photoCache[clean.lowercase(Locale.ROOT)] = rc
                return@coroutineScope rc
            }
        }

        val sportsDef = async {
            runCatching { fetchTheSportsDbPlayer(clean, clubHint)?.first.orEmpty() }.getOrNull().orEmpty()
        }
        val fotMobDef = async {
            runCatching { findFotMobPlayerPhoto(clean, clubHint) }.getOrNull().orEmpty()
        }
        val wikiDef = async {
            runCatching { fetchWikipediaSummary(clean, clubHint)?.photoUrl.orEmpty() }.getOrNull().orEmpty()
        }

        val candidates = listOf(sportsDef.await(), fotMobDef.await(), wikiDef.await())
            .map { HttpClientProvider.normalizeHttps(it) }
            .filter { it.isNotBlank() }
            .distinct()

        for (candidate in candidates) {
            if (HttpClientProvider.urlExists(candidate)) {
                photoCache[key] = candidate
                photoCache[clean.lowercase(Locale.ROOT)] = candidate
                return@coroutineScope candidate
            }
        }

        val wdPhoto = HttpClientProvider.normalizeHttps(
            runCatching { fetchWikidataPlayerPhoto(clean, clubHint) }.getOrNull().orEmpty()
        )
        if (wdPhoto.isNotBlank() && HttpClientProvider.urlExists(wdPhoto)) {
            photoCache[key] = wdPhoto
            photoCache[clean.lowercase(Locale.ROOT)] = wdPhoto
            return@coroutineScope wdPhoto
        }

        val commonsPhoto = HttpClientProvider.normalizeHttps(
            runCatching { fetchWikimediaCommonsPlayerPhoto(clean, clubHint) }.getOrNull().orEmpty()
        )
        if (commonsPhoto.isNotBlank() && HttpClientProvider.urlExists(commonsPhoto)) {
            photoCache[key] = commonsPhoto
            photoCache[clean.lowercase(Locale.ROOT)] = commonsPhoto
            return@coroutineScope commonsPhoto
        }

        // Typo variant fallback on surname (e.g., ESPN "Adrián Arnun" -> "Adrián Arnu")
        val parts = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.size >= 2 && parts.last().length >= 5) {
            val altName = (parts.dropLast(1) + parts.last().dropLast(1)).joinToString(" ")
            val altFm = runCatching { findFotMobPlayerPhoto(altName, clubHint) }.getOrNull().orEmpty()
            val altWiki = if (altFm.isBlank()) runCatching { fetchWikipediaSummary(altName, clubHint)?.photoUrl.orEmpty() }.getOrNull().orEmpty() else ""
            val altUrl = HttpClientProvider.normalizeHttps(altFm.ifBlank { altWiki })
            if (altUrl.isNotBlank() && HttpClientProvider.urlExists(altUrl)) {
                photoCache[key] = altUrl
                photoCache[clean.lowercase(Locale.ROOT)] = altUrl
                return@coroutineScope altUrl
            }
        }

        ""
    }

    suspend fun searchFotMobPlayers(query: String): List<PlayerSearchResult> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val headers = mapOf(
            "Referer" to "https://www.fotmob.com/",
            "Origin" to "https://www.fotmob.com"
        )
        val suggest = runCatching {
            HttpClientProvider.fetchText("https://www.fotmob.com/api/search/suggest?term=$encoded&lang=es", headers)
        }.getOrNull() ?: return emptyList()
        val rootArr = runCatching { JSONArray(suggest) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<PlayerSearchResult>()
        val seen = HashSet<String>()
        for (i in 0 until rootArr.length()) {
            val section = rootArr.optJSONObject(i) ?: continue
            val suggestions = section.optJSONArray("suggestions") ?: continue
            for (j in 0 until suggestions.length()) {
                val s = suggestions.optJSONObject(j) ?: continue
                if (s.optString("type") != "player") continue
                val id = s.optString("id").trim()
                val name = s.optString("name").trim()
                if (id.isBlank() || name.isBlank() || !seen.add(id)) continue
                val teamName = s.optString("teamName").trim()
                val rawPhoto = HttpClientProvider.normalizeHttps(FotMobRfefService.playerPhoto(id))
                out.add(
                    PlayerSearchResult(
                        id = "fm:$id",
                        name = name,
                        detail = teamName.ifBlank { "FotMob" },
                        defaultLeague = "esp.1",
                        photoUrl = rawPhoto,
                        fallbackPhotoUrl = rawPhoto,
                        isRfef = true
                    )
                )
                if (out.size >= 12) return out
            }
        }
        return out
    }

    suspend fun resolveClubCrest(clubName: String, city: String = ""): String = coroutineScope {
        val clean = clubName.trim()
        if (clean.isBlank()) return@coroutineScope ""
        val key = "${normalize(clean)}|${normalize(city)}"
        crestCache[key]?.let { if (it.isNotBlank()) return@coroutineScope it }

        val candidates = linkedSetOf<String>()
        val queries = listOf(
            clean,
            clean.replace(Regex("\\b(Cantera|Base)\\b", RegexOption.IGNORE_CASE), "").trim(),
            clean.replace(Regex("^(CD|UD|CF|AD|RC|SD|Atlético|Atletico)\\s+", RegexOption.IGNORE_CASE), "").trim()
        ).filter { it.length >= 3 }.distinct()

        // 1. FotMob team suggest
        for (q in queries.take(2)) {
            val enc = URLEncoder.encode(q, "UTF-8")
            val txt = runCatching {
                HttpClientProvider.fetchText(
                    "https://www.fotmob.com/api/search/suggest?term=$enc&lang=es",
                    mapOf("Referer" to "https://www.fotmob.com/", "Origin" to "https://www.fotmob.com")
                )
            }.getOrNull() ?: continue
            val arr = runCatching { JSONArray(txt) }.getOrNull() ?: continue
            for (i in 0 until arr.length()) {
                val sugs = arr.optJSONObject(i)?.optJSONArray("suggestions") ?: continue
                for (j in 0 until sugs.length()) {
                    val s = sugs.optJSONObject(j) ?: continue
                    if (s.optString("type") != "team") continue
                    val id = s.optString("id").trim()
                    val tName = s.optString("name").trim()
                    if (id.isBlank()) continue
                    if (sharesClubToken(clean, tName)) {
                        candidates.add(HttpClientProvider.normalizeHttps(FotMobRfefService.teamLogo(id)))
                    }
                }
            }
        }

        // 2. TheSportsDB searchteams
        for (q in queries.take(2)) {
            val enc = URLEncoder.encode(q, "UTF-8")
            val tsdb = runCatching {
                HttpClientProvider.fetchJson("https://www.thesportsdb.com/api/v1/json/3/searchteams.php?t=$enc")
            }.getOrNull()
            val arr = tsdb?.optJSONArray("teams") ?: continue
            for (i in 0 until minOf(arr.length(), 6)) {
                val t = arr.optJSONObject(i) ?: continue
                val sport = t.optString("strSport")
                if (sport.isNotBlank() && !sport.equals("Soccer", ignoreCase = true) && !sport.equals("Football", ignoreCase = true)) continue
                val tName = t.optString("strTeam")
                if (!sharesClubToken(clean, tName)) continue
                val badge = HttpClientProvider.normalizeHttps(
                    t.optString("strBadge").ifBlank { t.optString("strTeamBadge") }
                )
                if (badge.isNotBlank()) candidates.add(badge)
            }
        }

        for (c in candidates) {
            if (HttpClientProvider.urlExists(c)) {
                crestCache[key] = c
                return@coroutineScope c
            }
        }
        if (candidates.isNotEmpty()) {
            val best = candidates.first()
            crestCache[key] = best
            return@coroutineScope best
        }

        // 3. Wikipedia ES club article thumbnail
        val wikiSearchQueries = listOfNotNull(
            "$clean club de fútbol",
            clean.takeIf { it.contains("FC", true) || it.contains("CD", true) || it.contains("UD", true) || it.contains("CF", true) },
            "Escudo $clean"
        ).distinct()
        for (wq in wikiSearchQueries) {
            val enc = URLEncoder.encode(wq, "UTF-8")
            val searchJson = runCatching {
                HttpClientProvider.fetchJson(
                    "https://es.wikipedia.org/w/api.php?action=query&list=search&srsearch=$enc&srlimit=3&format=json"
                )
            }.getOrNull()
            val hits = searchJson?.optJSONObject("query")?.optJSONArray("search") ?: continue
            for (i in 0 until hits.length()) {
                val title = hits.optJSONObject(i)?.optString("title").orEmpty()
                if (title.isBlank() || !sharesClubToken(clean, title)) continue
                val encTitle = URLEncoder.encode(title.replace(' ', '_'), "UTF-8")
                val sum = runCatching {
                    HttpClientProvider.fetchJson("https://es.wikipedia.org/api/rest_v1/page/summary/$encTitle")
                }.getOrNull() ?: continue
                if (sum.optString("type") != "standard") continue
                val desc = sum.optString("description")
                val ext = sum.optString("extract")
                if (!looksLikeFootballClubPage(desc, ext)) continue
                val img = HttpClientProvider.normalizeHttps(
                    sum.optJSONObject("thumbnail")?.optString("source").orEmpty()
                        .ifBlank { sum.optJSONObject("originalimage")?.optString("source").orEmpty() }
                )
                if (img.isNotBlank()) {
                    crestCache[key] = img
                    return@coroutineScope img
                }
            }
        }

        // 4. Wikimedia Commons shield search (request iiurlwidth=240 so SVGs generate PNG thumburl)
        val commonsQ = URLEncoder.encode("Escudo $clean", "UTF-8")
        val commons = runCatching {
            HttpClientProvider.fetchJson(
                "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrsearch=$commonsQ&gsrnamespace=6&gsrlimit=6&prop=imageinfo&iiprop=url|mime&iiurlwidth=240&format=json"
            )
        }.getOrNull()
        val pages = commons?.optJSONObject("query")?.optJSONObject("pages")
        if (pages != null) {
            val keys = pages.keys()
            while (keys.hasNext()) {
                val p = pages.optJSONObject(keys.next()) ?: continue
                val pTitle = p.optString("title")
                if (!sharesClubToken(clean, pTitle)) continue
                val ii = p.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                val mime = ii.optString("mime").lowercase(Locale.ROOT)
                val thumbUrl = HttpClientProvider.normalizeHttps(ii.optString("thumburl"))
                val rawUrl = HttpClientProvider.normalizeHttps(ii.optString("url"))
                val pickedUrl = if (thumbUrl.isNotBlank()) thumbUrl else rawUrl
                if (pickedUrl.isNotBlank() && (thumbUrl.isNotBlank() || (!mime.contains("svg") && mime.startsWith("image/")))) {
                    crestCache[key] = pickedUrl
                    return@coroutineScope pickedUrl
                }
            }
        }

        ""
    }

    private suspend fun findFotMobPlayerPhoto(name: String, teamHint: String): String {
        val headers = mapOf(
            "Referer" to "https://www.fotmob.com/",
            "Origin" to "https://www.fotmob.com"
        )
        val normQuery = normalize(name)
        val tokens = normQuery.split(Regex("\\s+")).filter { it.length >= 2 }
        val firstLast = if (tokens.size >= 3) "${tokens.first()} ${tokens.last()}" else ""
        val queries = listOf(name.trim(), normQuery, firstLast).filter { it.length >= 2 }.distinct()
        val normTeam = normalize(teamHint)
        var bestId = ""
        var bestScore = -1
        for (q in queries) {
            val encoded = URLEncoder.encode(q, "UTF-8")
            val suggest = HttpClientProvider.fetchText(
                "https://www.fotmob.com/api/search/suggest?term=$encoded&lang=es",
                headers
            ) ?: continue
            val rootArr = runCatching { JSONArray(suggest) }.getOrNull() ?: continue
            for (i in 0 until rootArr.length()) {
                val section = rootArr.optJSONObject(i) ?: continue
                val suggestions = section.optJSONArray("suggestions") ?: continue
                for (j in 0 until suggestions.length()) {
                    val s = suggestions.optJSONObject(j) ?: continue
                    if (s.optString("type") != "player") continue
                    val id = s.optString("id").trim()
                    val pName = normalize(s.optString("name"))
                    val pTeam = normalize(s.optString("teamName"))
                    if (id.isBlank() || !sharesSignificantToken(normQuery, pName)) continue
                    var score = 1
                    if (pName == normQuery) score += 10
                    else if (pName.contains(normQuery) || normQuery.contains(pName)) score += 5
                    if (normTeam.isNotBlank() && (pTeam.contains(normTeam) || normTeam.contains(pTeam))) score += 8
                    if (score > bestScore) {
                        bestScore = score
                        bestId = id
                    }
                }
            }
            if (bestScore >= 11) break
        }
        return if (bestId.isNotBlank()) FotMobRfefService.playerPhoto(bestId) else ""
    }

    private suspend fun fetchFotMobPlayerBundle(
        name: String,
        teamHint: String
    ): PlayerMediaAndCareerBundle? {
        val encoded = URLEncoder.encode(name, "UTF-8")
        val headers = mapOf(
            "Referer" to "https://www.fotmob.com/",
            "Origin" to "https://www.fotmob.com"
        )
        val suggest = HttpClientProvider.fetchText(
            "https://www.fotmob.com/api/search/suggest?term=$encoded&lang=es",
            headers
        ) ?: return null
        val rootArr = runCatching { JSONArray(suggest) }.getOrNull() ?: return null
        val normQuery = normalize(name)
        var candidateId = ""
        outer@ for (i in 0 until rootArr.length()) {
            val section = rootArr.optJSONObject(i) ?: continue
            val suggestions = section.optJSONArray("suggestions") ?: continue
            for (j in 0 until suggestions.length()) {
                val s = suggestions.optJSONObject(j) ?: continue
                if (s.optString("type") == "player") {
                    val id = s.optString("id")
                    val sName = normalize(s.optString("name"))
                    if (!sharesSignificantToken(normQuery, sName)) continue
                    if (candidateId.isBlank()) candidateId = id
                    val teamName = s.optString("teamName").lowercase(Locale.ROOT)
                    if (teamHint.isNotBlank() && teamName.contains(teamHint.lowercase(Locale.ROOT))) {
                        candidateId = id
                        break@outer
                    }
                }
            }
        }
        if (candidateId.isBlank()) return null
        val profile = fotMobService.loadRfefPlayerProfile(candidateId, name)
        return PlayerMediaAndCareerBundle(
            photoUrl = FotMobRfefService.playerPhoto(candidateId),
            career = profile?.career.orEmpty(),
            nationalityHint = profile?.nationality.orEmpty(),
            clubHint = profile?.clubName.orEmpty()
        )
    }

    private suspend fun fetchTheSportsDbPlayer(
        name: String,
        teamHint: String
    ): Pair<String, JSONObject>? {
        val normQuery = normalize(name)
        val tokens = normQuery.split(Regex("\\s+")).filter { it.length >= 2 }
        val firstLast = if (tokens.size >= 3) "${tokens.first()} ${tokens.last()}" else ""
        val queries = listOf(name.trim(), normQuery, firstLast).filter { it.isNotBlank() }.distinct()
        var arr: JSONArray? = null
        for (q in queries) {
            val encoded = URLEncoder.encode(q, "UTF-8")
            val json = HttpClientProvider.fetchJson(
                "https://www.thesportsdb.com/api/v1/json/3/searchplayers.php?p=$encoded"
            )
            val candidateArr = json?.optJSONArray("player")
            if (candidateArr != null && candidateArr.length() > 0) {
                arr = candidateArr
                break
            }
        }
        if (arr == null || arr.length() == 0) return null
        val normTeam = normalize(teamHint)
        var best: JSONObject? = null
        var bestScore = -1
        for (i in 0 until arr.length()) {
            val p = arr.optJSONObject(i) ?: continue
            val sport = p.optString("strSport").lowercase(Locale.ROOT)
            if (sport.isNotBlank() && sport != "soccer" && sport != "football") continue
            val pos = p.optString("strPosition").lowercase(Locale.ROOT)
            if (pos.contains("manager") || pos.contains("coach") || pos.contains("referee")) continue
            val rawTeam = p.optString("strTeam").trim()
            if (normTeam.isNotBlank() && rawTeam.equals("_Retired Soccer", ignoreCase = true)) continue
            val pName = normalize(p.optString("strPlayer"))
            val pTeam = normalize(rawTeam)
            if (!sharesSignificantToken(normQuery, pName)) continue
            var score = 1
            if (pName == normQuery) score += 10
            else if (pName.contains(normQuery) || normQuery.contains(pName)) score += 5
            if (normTeam.isNotBlank() && (pTeam.contains(normTeam) || normTeam.contains(pTeam) || sharesClubToken(teamHint, rawTeam))) score += 12
            if (p.optString("strCutout").isNotBlank() || p.optString("strThumb").isNotBlank()) score += 2
            if (score > bestScore) {
                bestScore = score
                best = p
            }
        }
        val picked = best ?: return null
        val photo = HttpClientProvider.normalizeHttps(
            picked.optString("strCutout")
                .ifBlank { picked.optString("strThumb") }
                .ifBlank { picked.optString("strRender") }
        )
        return photo to picked
    }

    private suspend fun fetchTheSportsDbBundle(
        name: String,
        teamHint: String
    ): PlayerMediaAndCareerBundle? {
        val (photo, picked) = fetchTheSportsDbPlayer(name, teamHint) ?: return null
        val idPlayer = picked.optString("idPlayer")
        val currentTeam = picked.optString("strTeam")
            .takeIf { it.isNotBlank() && !it.equals("_Retired Soccer", ignoreCase = true) }
            .orEmpty()
        val nationalTeam = picked.optString("strNationalTeam").orEmpty()
        val nationality = picked.optString("strNationality").orEmpty()

        val clubEntries = mutableListOf<PlayerCareerEntry>()
        val nationalEntries = mutableListOf<PlayerCareerEntry>()

        if (idPlayer.isNotBlank()) {
            val formerJson = runCatching {
                HttpClientProvider.fetchJson(
                    "https://www.thesportsdb.com/api/v1/json/3/lookupformerteams.php?id=$idPlayer"
                )
            }.getOrNull()
            val formerArr = formerJson?.optJSONArray("formerteams")
            if (formerArr != null) {
                for (i in 0 until formerArr.length()) {
                    val f = formerArr.optJSONObject(i) ?: continue
                    val team = f.optString("strFormerTeam").trim()
                    if (team.isBlank()) continue
                    val start = f.optString("strJoined").take(4)
                    val end = f.optString("strDeparted").take(4)
                    val isNat = f.optString("strMoveType").contains("National", ignoreCase = true) ||
                        team.equals(nationalTeam, ignoreCase = true)
                    val entry = PlayerCareerEntry(
                        team = team,
                        startYear = start,
                        endYear = end,
                        active = end.isBlank() && team.equals(currentTeam, ignoreCase = true),
                        apps = null,
                        goals = null,
                        assists = null
                    )
                    if (isNat) nationalEntries.add(entry) else clubEntries.add(entry)
                }
            }
        }

        if (currentTeam.isNotBlank() && clubEntries.none { it.team.equals(currentTeam, ignoreCase = true) && it.active }) {
            val lastEnd = clubEntries.mapNotNull { it.endYear.toIntOrNull() }.maxOrNull()
            clubEntries.add(
                PlayerCareerEntry(
                    team = currentTeam,
                    startYear = lastEnd?.toString().orEmpty(),
                    endYear = "",
                    active = true,
                    apps = null,
                    goals = null,
                    assists = null
                )
            )
        }
        if (nationalTeam.isNotBlank() && nationalEntries.none { it.team.equals(nationalTeam, ignoreCase = true) }) {
            nationalEntries.add(
                PlayerCareerEntry(
                    team = nationalTeam,
                    startYear = "",
                    endYear = "",
                    active = true,
                    apps = null,
                    goals = null,
                    assists = null
                )
            )
        }

        val sortedClubs = clubEntries.sortedWith(
            compareByDescending<PlayerCareerEntry> { it.active }
                .thenByDescending { it.startYear.toIntOrNull() ?: 0 }
        )
        val groups = buildList {
            if (sortedClubs.isNotEmpty()) add(PlayerCareerGroup("Clubes", sortedClubs))
            if (nationalEntries.isNotEmpty()) add(PlayerCareerGroup("Selección", nationalEntries))
        }
        return PlayerMediaAndCareerBundle(
            photoUrl = photo,
            career = groups,
            nationalityHint = nationality,
            clubHint = currentTeam
        )
    }

    private data class WikiSummaryResult(
        val photoUrl: String,
        val wikibaseId: String,
        val description: String
    )

    private suspend fun fetchWikipediaSummary(name: String, clubHint: String = ""): WikiSummaryResult? {
        val normInput = normalize(name)
        var bestFallback: WikiSummaryResult? = null
        var bestScore = Int.MIN_VALUE

        suspend fun searchAndScoreLang(lang: String, suffix: String) {
            val queries = listOfNotNull(
                if (clubHint.isNotBlank()) "$name $clubHint" else null,
                "$name $suffix"
            ).distinct()
            for (rawQ in queries) {
                val q = URLEncoder.encode(rawQ, "UTF-8")
                val searchJson = runCatching {
                    HttpClientProvider.fetchJson(
                        "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$q&srlimit=4&format=json"
                    )
                }.getOrNull()
                val hits = searchJson?.optJSONObject("query")?.optJSONArray("search") ?: continue
                for (hIdx in 0 until hits.length()) {
                    val title = hits.optJSONObject(hIdx)?.optString("title").orEmpty()
                    if (title.isBlank() || !sharesSignificantToken(normInput, normalize(title))) continue
                    val encTitle = URLEncoder.encode(title.replace(' ', '_'), "UTF-8")
                    val sum = runCatching {
                        HttpClientProvider.fetchJson("https://$lang.wikipedia.org/api/rest_v1/page/summary/$encTitle")
                    }.getOrNull() ?: continue
                    if (sum.optString("type") != "standard") continue
                    val desc = sum.optString("description")
                    val ext = sum.optString("extract")
                    if (!looksLikeFootballPage(desc, ext, clubHint)) continue
                    val img = HttpClientProvider.normalizeHttps(
                        sum.optJSONObject("thumbnail")?.optString("source").orEmpty()
                            .ifBlank { sum.optJSONObject("originalimage")?.optString("source").orEmpty() }
                    )
                    val qid = sum.optString("wikibase_item")
                    if (img.isBlank() && qid.isBlank()) continue
                    val clubMatch = clubHint.isNotBlank() && sharesClubToken(clubHint, "$desc $ext")
                    val score = (if (clubMatch) 40 else 0) + (if (img.isNotBlank()) 10 else 0) - hIdx
                    val cand = WikiSummaryResult(img, qid, desc)
                    if (score > bestScore) {
                        bestScore = score
                        bestFallback = cand
                    }
                    if (clubMatch && img.isNotBlank()) return
                }
            }
        }

        val primaryLangs = listOf("es" to "futbolista", "en" to "footballer")
        for ((lang, suffix) in primaryLangs) {
            val encodedName = URLEncoder.encode(name.replace(' ', '_'), "UTF-8")
            val direct = runCatching {
                HttpClientProvider.fetchJson("https://$lang.wikipedia.org/api/rest_v1/page/summary/$encodedName")
            }.getOrNull()
            val validDirect = direct?.takeIf {
                val type = it.optString("type")
                val pageTitle = normalize(it.optString("title"))
                type == "standard" &&
                    sharesSignificantToken(normInput, pageTitle) &&
                    looksLikeFootballPage(it.optString("description"), it.optString("extract"), clubHint)
            }
            if (validDirect != null) {
                val desc = validDirect.optString("description")
                val ext = validDirect.optString("extract")
                val img = HttpClientProvider.normalizeHttps(
                    validDirect.optJSONObject("thumbnail")?.optString("source").orEmpty()
                        .ifBlank { validDirect.optJSONObject("originalimage")?.optString("source").orEmpty() }
                )
                val qid = validDirect.optString("wikibase_item")
                val clubMatch = clubHint.isBlank() || sharesClubToken(clubHint, "$desc $ext")
                val cand = WikiSummaryResult(img, qid, desc)
                if (clubMatch && img.isNotBlank()) return cand
                val score = (if (clubMatch) 35 else 5) + (if (img.isNotBlank()) 8 else 0)
                if (score > bestScore) {
                    bestScore = score
                    bestFallback = cand
                }
            }
            searchAndScoreLang(lang, suffix)
            if (bestScore >= 40) return bestFallback
        }

        if (bestFallback == null || bestFallback?.photoUrl.isNullOrBlank()) {
            val secondaryLangs = listOf(
                "fr" to "footballeur",
                "ca" to "futbolista",
                "pt" to "futebolista",
                "it" to "calciatore",
                "de" to "fußballspieler"
            )
            for ((lang, suffix) in secondaryLangs) {
                searchAndScoreLang(lang, suffix)
                if (bestScore >= 40) break
            }
        }
        return bestFallback
    }

    private suspend fun fetchWikidataPlayerPhoto(name: String, clubHint: String = ""): String {
        val normInput = normalize(name)
        val enc = URLEncoder.encode(name, "UTF-8")
        val candidates = LinkedHashMap<String, Pair<String, String>>() // qid -> (desc, label)
        for (lang in listOf("es", "en", "fr", "ca")) {
            val searchJson = runCatching {
                HttpClientProvider.fetchJson(
                    "https://www.wikidata.org/w/api.php?action=wbsearchentities&search=$enc&language=$lang&uselang=$lang&limit=5&format=json"
                )
            }.getOrNull() ?: continue
            val hits = searchJson.optJSONArray("search") ?: continue
            for (i in 0 until hits.length()) {
                val h = hits.optJSONObject(i) ?: continue
                val qid = h.optString("id")
                val label = normalize(h.optString("label"))
                val desc = h.optString("description")
                if (qid.isBlank() || !sharesSignificantToken(normInput, label)) continue
                val descLow = normalize(desc)
                if (descLow.contains("entrenador") || descLow.contains("manager") || descLow.contains("coach") ||
                    descLow.contains("arbitro") || descLow.contains("referee")
                ) continue
                candidates.putIfAbsent(qid, desc to h.optString("label"))
            }
            if (candidates.size >= 6) break
        }
        if (candidates.isEmpty()) return ""

        val idsParam = candidates.keys.take(6).joinToString("|")
        val entJson = runCatching {
            HttpClientProvider.fetchJson(
                "https://www.wikidata.org/w/api.php?action=wbgetentities&ids=$idsParam&props=claims&format=json"
            )
        }.getOrNull() ?: return ""
        val entities = entJson.optJSONObject("entities") ?: return ""

        var bestUrl = ""
        var bestScore = Int.MIN_VALUE
        for ((qid, pair) in candidates) {
            val (desc, _) = pair
            val claims = entities.optJSONObject(qid)?.optJSONObject("claims") ?: continue
            val p18 = claims.optJSONArray("P18")
                ?.optJSONObject(0)
                ?.optJSONObject("mainsnak")
                ?.optJSONObject("datavalue")
                ?.optString("value")
                .orEmpty()
            if (p18.isBlank()) continue

            val occIds = extractClaimEntityIds(claims.optJSONArray("P106"))
            val isPlayerOcc = "Q937857" in occIds || "Q18515758" in occIds || "Q21057452" in occIds
            val isCoachOcc = "Q628099" in occIds
            val hasTeams = (claims.optJSONArray("P54")?.length() ?: 0) > 0
            val textFootball = desc.isNotBlank() && looksLikeFootballPage(desc, "", clubHint)
            if (isCoachOcc && !isPlayerOcc) continue
            if (!isPlayerOcc && !hasTeams && !textFootball) continue

            var score = 0
            if (isPlayerOcc) score += 20
            if (hasTeams) score += 10
            if (textFootball) score += 8
            if (clubHint.isNotBlank() && sharesClubToken(clubHint, desc)) score += 25
            if (score > bestScore) {
                bestScore = score
                val fileEnc = URLEncoder.encode(p18.replace(' ', '_'), "UTF-8")
                bestUrl = "https://commons.wikimedia.org/wiki/Special:FilePath/$fileEnc?width=480"
            }
        }
        return bestUrl
    }

    private fun extractClaimEntityIds(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val set = HashSet<String>()
        for (i in 0 until arr.length()) {
            val q = arr.optJSONObject(i)
                ?.optJSONObject("mainsnak")
                ?.optJSONObject("datavalue")
                ?.optJSONObject("value")
                ?.optString("id")
                .orEmpty()
            if (q.isNotBlank()) set.add(q)
        }
        return set
    }

    private suspend fun fetchWikimediaCommonsPlayerPhoto(name: String, clubHint: String): String {
        val normInput = normalize(name)
        val queries = listOfNotNull(
            if (clubHint.isNotBlank()) "$name $clubHint" else null,
            "$name football"
        ).distinct()
        val forbidden = Regex("\\b(stadium|estadio|logo|escudo|map|flag|bandera|shirt|jersey|kit|chart|graph|icon|signature|firma|coach|entrenador|manager|training|ground|crest|badge)\\b")
        for (q in queries) {
            val enc = URLEncoder.encode(q, "UTF-8")
            val commons = runCatching {
                HttpClientProvider.fetchJson(
                    "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrsearch=$enc&gsrnamespace=6&gsrlimit=6&prop=imageinfo&iiprop=url|mime&iiurlwidth=480&format=json"
                )
            }.getOrNull() ?: continue
            val pages = commons.optJSONObject("query")?.optJSONObject("pages") ?: continue
            val keys = pages.keys()
            while (keys.hasNext()) {
                val p = pages.optJSONObject(keys.next()) ?: continue
                val titleNorm = normalize(p.optString("title").removePrefix("File:"))
                if (forbidden.containsMatchIn(titleNorm)) continue
                if (!sharesFullNameOrSurname(normInput, titleNorm)) continue
                val ii = p.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                val mime = ii.optString("mime").lowercase(Locale.ROOT)
                if (!mime.startsWith("image/") || mime.contains("svg")) continue
                val thumb = HttpClientProvider.normalizeHttps(ii.optString("thumburl"))
                val raw = HttpClientProvider.normalizeHttps(ii.optString("url"))
                val url = thumb.ifBlank { raw }
                if (url.isNotBlank()) return url
            }
        }
        return ""
    }

    private suspend fun fetchWikipediaAndWikidataBundle(name: String, clubHint: String = ""): PlayerMediaAndCareerBundle? {
        val summary = fetchWikipediaSummary(name, clubHint) ?: return null
        val qid = summary.wikibaseId
        if (qid.isBlank()) {
            return PlayerMediaAndCareerBundle(photoUrl = summary.photoUrl)
        }

        val entityJson = runCatching {
            HttpClientProvider.fetchJson(
                "https://www.wikidata.org/w/api.php?action=wbgetentities&ids=$qid&props=claims&format=json"
            )
        }.getOrNull()

        val p54 = entityJson?.optJSONObject("entities")
            ?.optJSONObject(qid)
            ?.optJSONObject("claims")
            ?.optJSONArray("P54")

        if (p54 == null || p54.length() == 0) {
            return PlayerMediaAndCareerBundle(photoUrl = summary.photoUrl)
        }

        data class RawSpell(
            val teamQid: String,
            val startYear: String,
            val endYear: String,
            val apps: Int?,
            val goals: Int?
        )

        val spells = mutableListOf<RawSpell>()
        val teamQids = LinkedHashSet<String>()
        for (i in 0 until p54.length()) {
            val claim = p54.optJSONObject(i) ?: continue
            val teamQid = claim.optJSONObject("mainsnak")
                ?.optJSONObject("datavalue")
                ?.optJSONObject("value")
                ?.optString("id")
                .orEmpty()
            if (teamQid.isBlank()) continue
            teamQids.add(teamQid)
            val qualifiers = claim.optJSONObject("qualifiers")
            val startYear = extractWikidataYear(qualifiers?.optJSONArray("P580"))
            val endYear = extractWikidataYear(qualifiers?.optJSONArray("P582"))
            val apps = extractWikidataNumber(qualifiers?.optJSONArray("P1350"))
            val goals = extractWikidataNumber(qualifiers?.optJSONArray("P1351"))
            spells.add(RawSpell(teamQid, startYear, endYear, apps, goals))
        }

        if (teamQids.isEmpty()) {
            return PlayerMediaAndCareerBundle(photoUrl = summary.photoUrl)
        }

        val labelsAndTypes = fetchWikidataTeamLabels(teamQids.toList().take(40))
        val clubs = mutableListOf<PlayerCareerEntry>()
        val nationalSenior = mutableListOf<PlayerCareerEntry>()
        val nationalYouth = mutableListOf<PlayerCareerEntry>()

        for (sp in spells) {
            val (label, kind) = labelsAndTypes[sp.teamQid] ?: continue
            if (label.isBlank()) continue
            val entry = PlayerCareerEntry(
                team = label,
                startYear = sp.startYear,
                endYear = sp.endYear,
                active = sp.startYear.isNotBlank() && sp.endYear.isBlank(),
                apps = sp.apps,
                goals = sp.goals,
                assists = null
            )
            when (kind) {
                TeamKind.NATIONAL_YOUTH -> nationalYouth.add(entry)
                TeamKind.NATIONAL_SENIOR -> nationalSenior.add(entry)
                TeamKind.CLUB -> clubs.add(entry)
            }
        }

        fun sortSpells(list: List<PlayerCareerEntry>) = list.sortedWith(
            compareByDescending<PlayerCareerEntry> { it.active }
                .thenByDescending { it.startYear.toIntOrNull() ?: 0 }
                .thenByDescending { it.endYear.toIntOrNull() ?: 0 }
        )

        val groups = buildList {
            val sortedClubs = sortSpells(clubs)
            val sortedNat = sortSpells(nationalSenior)
            val sortedYouth = sortSpells(nationalYouth)
            if (sortedClubs.isNotEmpty()) add(PlayerCareerGroup("Clubes", sortedClubs))
            if (sortedNat.isNotEmpty()) add(PlayerCareerGroup("Selección", sortedNat))
            if (sortedYouth.isNotEmpty()) add(PlayerCareerGroup("Selección · categorías inferiores", sortedYouth))
        }

        return PlayerMediaAndCareerBundle(
            photoUrl = summary.photoUrl,
            career = groups
        )
    }

    private enum class TeamKind { CLUB, NATIONAL_SENIOR, NATIONAL_YOUTH }

    private suspend fun fetchWikidataTeamLabels(qids: List<String>): Map<String, Pair<String, TeamKind>> {
        if (qids.isEmpty()) return emptyMap()
        val idsParam = qids.joinToString("|")
        val json = runCatching {
            HttpClientProvider.fetchJson(
                "https://www.wikidata.org/w/api.php?action=wbgetentities&ids=$idsParam&props=labels|claims&languages=es|en&format=json"
            )
        }.getOrNull() ?: return emptyMap()
        val entities = json.optJSONObject("entities") ?: return emptyMap()
        val out = mutableMapOf<String, Pair<String, TeamKind>>()
        for (qid in qids) {
            val ent = entities.optJSONObject(qid) ?: continue
            val labels = ent.optJSONObject("labels")
            val label = labels?.optJSONObject("es")?.optString("value").orEmpty()
                .ifBlank { labels?.optJSONObject("en")?.optString("value").orEmpty() }
            val p31Arr = ent.optJSONObject("claims")?.optJSONArray("P31")
            var isNational = false
            if (p31Arr != null) {
                for (i in 0 until p31Arr.length()) {
                    val tid = p31Arr.optJSONObject(i)
                        ?.optJSONObject("mainsnak")
                        ?.optJSONObject("datavalue")
                        ?.optJSONObject("value")
                        ?.optString("id")
                    if (tid == "Q6979593" || tid == "Q23847779") isNational = true
                }
            }
            val low = label.lowercase(Locale.ROOT)
            val kind = when {
                low.contains("sub-") || low.contains("u17") || low.contains("u19") ||
                    low.contains("u20") || low.contains("u21") || low.contains("u23") ||
                    low.contains("under-") -> TeamKind.NATIONAL_YOUTH
                isNational || low.contains("selección") || low.contains("national") -> TeamKind.NATIONAL_SENIOR
                else -> TeamKind.CLUB
            }
            out[qid] = label to kind
        }
        return out
    }

    private fun extractWikidataYear(arr: JSONArray?): String {
        val time = arr?.optJSONObject(0)
            ?.optJSONObject("datavalue")
            ?.optJSONObject("value")
            ?.optString("time")
            .orEmpty()
        return Regex("(\\d{4})").find(time)?.groupValues?.get(1).orEmpty()
    }

    private fun extractWikidataNumber(arr: JSONArray?): Int? {
        val amount = arr?.optJSONObject(0)
            ?.optJSONObject("datavalue")
            ?.optJSONObject("value")
            ?.optString("amount")
            .orEmpty()
        return amount.removePrefix("+").toDoubleOrNull()?.toInt()
    }

    private fun looksLikeFootballPage(description: String, extract: String, clubHint: String = ""): Boolean {
        val descLow = normalize(description)
        val txt = normalize("$description $extract")
        if (txt.isBlank()) return false
        val isCoachOrRef = Regex("\\b(entrenador|exentrenador|director tecnico|seleccionador|manager|head coach|exfutbolista|arbitro|referee)\\b").containsMatchIn(descLow) ||
            Regex("\\b(es un entrenador|is a [a-z ]*football manager|is a [a-z ]*head coach|is a retired|exfutbolista)\\b").containsMatchIn(txt)
        val strongPlayer = txt.contains("futbolista") || txt.contains("footballer") ||
            txt.contains("footballeur") || txt.contains("futebolista") || txt.contains("calciatore") ||
            txt.contains("fuszballspieler") || txt.contains("fussballspieler") ||
            txt.contains("soccer player") || txt.contains("jugador de futbol") ||
            txt.contains("guardameta") || txt.contains("portero") || txt.contains("goalkeeper") ||
            txt.contains("delantero") || txt.contains("centrocampista") || txt.contains("mediocampista") ||
            txt.contains("defensa") || txt.contains("midfielder") || txt.contains("forward") ||
            txt.contains("defender") || txt.contains("winger") || txt.contains("striker")
        if (isCoachOrRef) {
            val clubMatched = clubHint.isNotBlank() && sharesClubToken(clubHint, "$description $extract")
            if (!clubMatched || descLow.contains("entrenador") || descLow.contains("manager")) return false
        }
        val isPlace = descLow.contains("capital") || descLow.contains("ciudad") || descLow.contains("city") ||
            descLow.contains("municipio") || descLow.contains("municipality") || descLow.contains("distrito") ||
            descLow.contains("estado") || descLow.contains("pais") || descLow.contains("country") ||
            descLow.contains("provincia") || descLow.contains("region")
        if (isPlace && !strongPlayer) return false
        return strongPlayer || txt.contains("futbol") || txt.contains("football") || txt.contains("soccer")
    }

    private fun looksLikeFootballClubPage(description: String, extract: String): Boolean {
        val txt = normalize("$description $extract")
        return txt.contains("club de futbol") || txt.contains("football club") ||
            txt.contains("soccer club") || txt.contains("equipo de futbol") ||
            txt.contains("club deportivo") || txt.contains("balompie") ||
            (txt.contains("futbol") && (
                txt.contains("club") || txt.contains("entidad") || txt.contains("equipo") ||
                    txt.contains("valladolid") || txt.contains("castilla y leon") ||
                    txt.contains("regional") || txt.contains("tercera") || txt.contains("preferente")
                ))
    }

    private fun sharesSignificantToken(aNorm: String, bNorm: String): Boolean {
        val aTokens = aNorm.split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }
        val bTokens = bNorm.split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }
        if (aTokens.isEmpty() || bTokens.isEmpty()) return true
        return aTokens.any { at -> bTokens.any { bt -> bt == at || bt.startsWith(at) || at.startsWith(bt) } }
    }

    private fun sharesFullNameOrSurname(aNorm: String, titleNorm: String): Boolean {
        val aTokens = aNorm.split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }
        if (aTokens.isEmpty()) return false
        val bTokens = titleNorm.split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }
        val matches = aTokens.count { at -> bTokens.any { bt -> bt == at || bt.startsWith(at) || at.startsWith(bt) || levenshtein(at, bt) <= 1 } }
        return if (aTokens.size >= 2) matches >= 2 else matches >= 1
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }

    private fun sharesClubToken(clubName: String, candidateTitle: String): Boolean {
        val skip = setOf("club", "deportivo", "union", "real", "atletico", "sporting", "futbol", "football", "ciudad", "villa", "escudo", "cantera")
        val aTokens = normalize(clubName).split(Regex("[^a-z0-9]+")).filter { it.length >= 3 && it !in skip }
        val bNorm = normalize(candidateTitle)
        if (aTokens.isEmpty()) return bNorm.contains(normalize(clubName).take(4))
        return aTokens.any { tok -> bNorm.contains(tok) }
    }

    private fun normalize(raw: String): String =
        Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace("ß", "ss")
}
