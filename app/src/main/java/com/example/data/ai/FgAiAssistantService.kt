package com.example.data.ai

import android.util.Log
import com.example.data.model.Competitions
import com.example.data.model.MatchEvent
import com.example.data.model.MatchState
import com.example.data.model.NationalTeamsDirectory
import com.example.data.model.TeamCatalogEntry
import com.example.data.model.TeamDetailResult
import com.example.data.repository.FootballRepository
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val modelUsed: String = "",
    val matchedTeams: List<TeamCatalogEntry> = emptyList(),
    val matchedMatches: List<MatchEvent> = emptyList(),
    val contextLabel: String = "",
    val isError: Boolean = false
)

sealed interface AiStreamUpdate {
    data class Loading(
        val statusNote: String,
        val matchedTeams: List<TeamCatalogEntry> = emptyList(),
        val matchedMatches: List<MatchEvent> = emptyList(),
        val contextLabel: String = ""
    ) : AiStreamUpdate

    data class Streaming(
        val text: String,
        val matchedTeams: List<TeamCatalogEntry> = emptyList(),
        val matchedMatches: List<MatchEvent> = emptyList(),
        val contextLabel: String = ""
    ) : AiStreamUpdate

    data class Success(
        val text: String,
        val modelUsed: String,
        val matchedTeams: List<TeamCatalogEntry> = emptyList(),
        val matchedMatches: List<MatchEvent> = emptyList(),
        val contextLabel: String = ""
    ) : AiStreamUpdate

    data class Error(val message: String) : AiStreamUpdate
}

private data class GroundedFootballContext(
    val promptContext: String,
    val matchedTeams: List<TeamCatalogEntry>,
    val matchedMatches: List<MatchEvent>,
    val contextLabel: String
)

class FgAiAssistantService(
    private val repository: FootballRepository
) {
    private companion object {
        const val TAG = "FgAiAssistant"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L

        private val madridTz = TimeZone.getTimeZone("Europe/Madrid")
        private val esLocale = Locale("es", "ES")

        private val nowEsFmt = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat =
                SimpleDateFormat("EEEE d 'de' MMMM 'de' yyyy, HH:mm", esLocale).apply {
                    timeZone = madridTz
                }
        }

        private val eventEsFmt = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat =
                SimpleDateFormat("EEE dd/MM/yyyy HH:mm", esLocale).apply {
                    timeZone = madridTz
                }
        }

        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )

        val STOP_WORDS = setOf(
            "cuando", "juega", "jugara", "juegan", "juegue", "proximo", "proxima", "partido", "partidos",
            "contra", "quien", "donde", "como", "esta", "estan", "va", "van", "horario", "hora", "dia",
            "fecha", "resultado", "resultados", "clasificacion", "tabla", "puntos", "goles", "goleador",
            "pichichi", "asistencias", "fichajes", "noticias", "equipo", "club", "seleccion", "liga",
            "primera", "segunda", "rfef", "copa", "del", "las", "los", "una", "uno", "para", "con",
            "por", "que", "cual", "dime", "dame", "sobre", "sobrela", "app", "usar", "funciona",
            "puedo", "hacer", "ver", "hoy", "manana", "ayer", "semana", "este", "esta", "favoritos"
        )

        val CLUB_NICKNAMES: List<Pair<String, String>> = listOf(
            "pucela" to "Real Valladolid",
            "blanquivioletas" to "Real Valladolid",
            "valladolid" to "Real Valladolid",
            "atleti" to "Atlético Madrid",
            "colchoneros" to "Atlético Madrid",
            "indios" to "Atlético Madrid",
            "barca" to "Barcelona",
            "cules" to "Barcelona",
            "blaugrana" to "Barcelona",
            "culer" to "Barcelona",
            "merengues" to "Real Madrid",
            "vikingos" to "Real Madrid",
            "madridistas" to "Real Madrid",
            "leones" to "Athletic Club",
            "athletic bilbao" to "Athletic Club",
            "txuri urdin" to "Real Sociedad",
            "txuriurdin" to "Real Sociedad",
            "la real" to "Real Sociedad",
            "erreal" to "Real Sociedad",
            "verdiblancos" to "Real Betis",
            "betis" to "Real Betis",
            "heliopolitanos" to "Real Betis",
            "nervion" to "Sevilla",
            "palanganas" to "Sevilla",
            "che" to "Valencia",
            "valencianistas" to "Valencia",
            "murcielagos" to "Valencia",
            "submarino amarillo" to "Villarreal",
            "groguets" to "Villarreal",
            "pericos" to "Espanyol",
            "periquitos" to "Espanyol",
            "bermellones" to "Mallorca",
            "azulones" to "Getafe",
            "franjirrojos" to "Rayo Vallecano",
            "rayo" to "Rayo Vallecano",
            "celestes" to "Celta Vigo",
            "olivicos" to "Celta Vigo",
            "celta" to "Celta Vigo",
            "rojillos" to "Osasuna",
            "babazorros" to "Alavés",
            "alaves" to "Alavés",
            "pio pio" to "Las Palmas",
            "pepineros" to "Leganés",
            "leganes" to "Leganés",
            "granotas" to "Levante",
            "manos" to "Real Zaragoza",
            "zaragoza" to "Real Zaragoza",
            "sporting" to "Sporting Gijón",
            "gijon" to "Sporting Gijón",
            "carbayones" to "Real Oviedo",
            "oviedo" to "Real Oviedo",
            "santander" to "Racing Santander",
            "racing" to "Racing Santander",
            "depor" to "Deportivo",
            "herculinos" to "Deportivo",
            "coruna" to "Deportivo",
            "cultu" to "Cultural Leonesa",
            "leonesa" to "Cultural Leonesa",
            "cultural" to "Cultural Leonesa",
            "jabatos" to "Mirandés",
            "mirandes" to "Mirandés",
            "burgos" to "Burgos",
            "ponfe" to "Ponferradina",
            "ponferradina" to "Ponferradina",
            "unionistas" to "Unionistas",
            "zamora" to "Zamora",
            "numancia" to "Numancia",
            "segoviana" to "Gimnástica Segoviana",
            "avila" to "Real Ávila",
            "boquerones" to "Málaga",
            "malaga" to "Málaga",
            "nazaries" to "Granada",
            "cadiz" to "Cádiz",
            "almeria" to "Almería",
            "elche" to "Elche",
            "franjiverdes" to "Elche",
            "tenerife" to "Tenerife",
            "chicharreros" to "Tenerife",
            "castilla" to "Real Madrid Castilla",
            "barca atletic" to "Barcelona Atlètic",
            "la roja" to "España",
            "espanola" to "España",
            "albiceleste" to "Argentina",
            "canarinha" to "Brasil",
            "psg" to "Paris Saint-Germain",
            "city" to "Manchester City",
            "united" to "Manchester United",
            "barcelona" to "Barcelona",
            "real madrid" to "Real Madrid"
        )
    }

    private val systemInstructionContent: Content by lazy {
        content {
            text(
                """
                Eres el Asistente IA oficial integrado dentro de FGFootBall.
                Responde siempre en español claro, directo y útil (con emojis discretos solo si ayudan a leer fechas o resultados).

                TIENES DOS MISIONES PRINCIPALES:
                1. RESPONDER SOBRE FÚTBOL EN TIEMPO REAL usando los [DATOS EN DIRECTO DE FGFOOTBALL] que te adjuntamos en cada consulta:
                   - Si preguntan "¿cuándo juega el Pucela?", "¿cuándo juega el Valladolid?", "próximo partido del Madrid", "a qué hora juega el Barça", etc., prioriza las fechas, horas (hora peninsular española), rivales, estadio y competición que aparecen en [DATOS EN DIRECTO DE FGFOOTBALL].
                   - Si hay un partido EN DIRECTO, indícalo primero con el marcador y minuto.
                   - Si hay PRÓXIMOS PARTIDOS, muestra el próximo encuentro destacado (fecha, hora, rival, local/visitante, competición y estadio) y, si hay más próximos, añade los 1-2 siguientes.
                   - Si no aparece ningún próximo partido programado en la ventana actual del calendario, dilo honestamente y menciona su último resultado y posición actual.
                   - Nunca inventes horarios ni marcadores que no estén en los datos reales.

                2. EXPLICAR CÓMO USAR CUALQUIER PARTE DE LA APP FGFOOTBALL:
                   - Barra inferior (o barra lateral en tablet):
                     * Inicio: resumen con partidos en directo, partidos de la jornada y accesos rápidos. Incluye arriba las subsecciones: Inicio, Resultados (filtro por fecha y estado: Todos, En directo, Finalizados, Próximos, Mis equipos), Clasificación (1ª División EA Sports, 2ª División Hypermotion, 1ª RFEF Grupos 1 y 2, y 2ª RFEF Grupos 1 al 5), Selecciones (Mundial, Nations League, Eurocopa, Copa América, Clasif. Mundial y Amistosos), Estadísticas (Pichichis/goleadores y asistentes), Noticias (con selector rápido ES / EN para traducir al español o leer en inglés y botón guardar), Fichajes (mercado + botón para publicar tus propios rumores), y Fútbol Base (categorías y clubes de Castilla y León RFCyLF).
                     * Selector superior de competición: arriba a la derecha permite cambiar entre LaLiga EA Sports (que engloba 1ª, 2ª, 1ª RFEF y 2ª RFEF), Copa del Rey, Liga F, Premier, Bundesliga, Serie A, Ligue 1, Champions, Europa League y Selecciones.
                     * Buscar: busca jugadores (ficha completa con foto, estadísticas por temporada y trayectoria), clubes, selecciones o pregunta directamente a la IA con el botón "Preguntar a la IA".
                     * IA (esta pestaña): chat con memoria de la conversación para consultar partidos, horarios, clasificaciones o dudas de la app.
                     * Favoritos: equipos seguidos, jugadores seguidos y noticias guardadas. Para seguir un club o jugador abre su ficha y pulsa "Seguir".
                     * Cuenta: perfil, inicio de sesión con Google (sincronización en la nube) o correo, tema Oscuro/Claro/Sistema, liga por defecto y configuración de alertas de gol.
                     * Plus: Pizarra táctica (elige formación, mueve fichas, guarda/carga alineaciones), Stats avanzadas, Comparador (enfrenta dos futbolistas lado a lado) e Históricas (clasificaciones de temporadas pasadas).
                """.trimIndent()
            )
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                maxOutputTokens = 2048
            },
            systemInstruction = systemInstructionContent
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH and rejects MINIMAL with HTTP 400; LOW minimizes latency safely.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun streamAsk(
        query: String,
        history: List<AiChatMessage>,
        activeLeagueId: String,
        teamCatalog: List<TeamCatalogEntry>
    ): Flow<AiStreamUpdate> = flow {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            emit(AiStreamUpdate.Error("Escribe una pregunta para el asistente."))
            return@flow
        }

        emit(AiStreamUpdate.Loading("Consultando datos en directo de FGFootBall…"))

        val grounded = runCatching {
            buildGroundedFootballContext(cleanQuery, activeLeagueId, teamCatalog)
        }.getOrElse {
            GroundedFootballContext(
                promptContext = "",
                matchedTeams = emptyList(),
                matchedMatches = emptyList(),
                contextLabel = ""
            )
        }

        val statusLabel = if (grounded.contextLabel.isNotBlank()) {
            "Analizando con IA (${grounded.contextLabel})…"
        } else {
            "Pensando respuesta con IA…"
        }
        emit(
            AiStreamUpdate.Loading(
                statusNote = statusLabel,
                matchedTeams = grounded.matchedTeams,
                matchedMatches = grounded.matchedMatches,
                contextLabel = grounded.contextLabel
            )
        )

        val nowStr = nowEsFmt.get()!!.format(Date())

        val userPromptWithContext = buildString {
            appendLine("Fecha y hora actual (España): $nowStr")
            appendLine("Competición activa en la app: ${Competitions.get(activeLeagueId).name} ($activeLeagueId)")
            if (grounded.promptContext.isNotBlank()) {
                appendLine()
                appendLine("[DATOS EN DIRECTO DE FGFOOTBALL]")
                appendLine(grounded.promptContext)
            }
            appendLine()
            append("Pregunta del usuario: $cleanQuery")
        }

        val chatHistory = history
            .filter { !it.isError && it.text.isNotBlank() }
            .takeLast(8)
            .map { turn ->
                content(if (turn.isUser) "user" else "model") {
                    text(turn.text.take(2500))
                }
            }

        try {
            var usedModelName = "Gemini 4"
            val fullText = runWithFallback { model ->
                usedModelName = if (model === fallbackModel) "Gemini 3.5 Lite" else "Gemini 4"
                val chat = model.startChat(history = chatHistory)
                val buffer = StringBuilder()
                chat.sendMessageStream(userPromptWithContext).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(
                            AiStreamUpdate.Streaming(
                                text = buffer.toString(),
                                matchedTeams = grounded.matchedTeams,
                                matchedMatches = grounded.matchedMatches,
                                contextLabel = grounded.contextLabel
                            )
                        )
                    }
                }
                buffer.toString()
            }

            if (fullText.isNotBlank()) {
                emit(
                    AiStreamUpdate.Success(
                        text = fullText.trim(),
                        modelUsed = usedModelName,
                        matchedTeams = grounded.matchedTeams,
                        matchedMatches = grounded.matchedMatches,
                        contextLabel = grounded.contextLabel
                    )
                )
            } else {
                emit(AiStreamUpdate.Error("El modelo devolvió una respuesta vacía. Inténtalo de nuevo."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI generation timed out after fallback attempt", e)
            emit(AiStreamUpdate.Error("La consulta con la IA tardó demasiado. Pulsa Reintentar."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            emit(
                AiStreamUpdate.Error(
                    e.localizedMessage ?: "No se pudo conectar con Firebase AI Logic."
                )
            )
        }
    }

    private suspend fun buildGroundedFootballContext(
        query: String,
        activeLeagueId: String,
        teamCatalog: List<TeamCatalogEntry>
    ): GroundedFootballContext = withContext(Dispatchers.Default) {
        val normQuery = normalize(query)
        val aliasMatches = mutableListOf<String>()
        for ((alias, canonical) in CLUB_NICKNAMES) {
            if (Regex("\\b${Regex.escape(alias)}\\b").containsMatchIn(normQuery) || normQuery.contains(alias)) {
                aliasMatches.add(canonical)
            }
        }

        val tokens = normQuery
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in STOP_WORDS }

        val candidates = LinkedHashMap<String, Pair<TeamCatalogEntry, Int>>()

        fun considerTeam(team: TeamCatalogEntry, score: Int) {
            val key = "${team.leagueId}:${team.id}"
            val existing = candidates[key]
            if (existing == null || score > existing.second) {
                candidates[key] = team to score
            }
        }

        val catalogSource = teamCatalog.ifEmpty {
            runCatching { repository.rfef.loadTeamCatalog() }.getOrDefault(emptyList())
        }

        for (team in catalogSource) {
            if (team.isYouth) continue
            val tName = normalize(team.name)
            val tShort = normalize(team.shortName)
            val tAliases = normalize(team.aliases)
            var score = 0

            for (canonical in aliasMatches) {
                val cNorm = normalize(canonical)
                if (tName == cNorm || tShort == cNorm) score += 100
                else if (tName.contains(cNorm) || cNorm.contains(tName) || tShort.contains(cNorm)) score += 75
            }

            if (tokens.isNotEmpty()) {
                val matchedTokens = tokens.count { tok ->
                    tName.contains(tok) || tShort.contains(tok) || tAliases.contains(tok)
                }
                if (matchedTokens > 0) {
                    score += matchedTokens * 25
                    if (tokens.any { it == tName || it == tShort }) score += 45
                }
            }

            val national = NationalTeamsDirectory.findByAnyName(team.name, team.abbr)
            if (national != null && tokens.any { tok ->
                    normalize(national.esName).contains(tok) ||
                        normalize(national.enName).contains(tok) ||
                        national.aliases.any { normalize(it).contains(tok) }
                }
            ) {
                score += 40
            }

            if (score > 0) {
                // Prefer primary league entry over cup duplicate when scores tie
                val leagueBonus = when (team.leagueId) {
                    "esp.1", "esp.2", "rfef.1", "rfef.2" -> 8
                    "esp.copa_del_rey" -> 2
                    else -> 4
                }
                considerTeam(team, score + leagueBonus)
            }
        }

        // Fallback live search if user typed a club/nickname not in local catalog
        if (candidates.isEmpty() && (aliasMatches.isNotEmpty() || tokens.isNotEmpty())) {
            val probe = aliasMatches.firstOrNull() ?: tokens.joinToString(" ")
            val liveFound = runCatching { repository.searchTeams(probe) }.getOrDefault(emptyList())
            liveFound.take(4).forEachIndexed { idx, team ->
                considerTeam(team, 60 - idx * 5)
            }
        }

        val sortedTeams = candidates.values
            .sortedByDescending { it.second }
            .map { it.first }
            .distinctBy { "${normalize(it.name)}:${it.id}" }
            .take(3)

        val detailsDeferred = sortedTeams.take(2).map { team ->
            async {
                runCatching {
                    team to repository.loadTeamDetail(team.id, team.name, team.leagueId)
                }.getOrNull()
            }
        }

        val wantsStandings = normQuery.contains("clasificacion") || normQuery.contains("tabla") ||
            normQuery.contains("puntos") || normQuery.contains("puesto") || normQuery.contains("lider")
        val wantsStats = normQuery.contains("pichichi") || normQuery.contains("goleador") ||
            normQuery.contains("asist") || normQuery.contains("estadistic")
        val wantsToday = normQuery.contains("hoy") || normQuery.contains("directo") ||
            normQuery.contains("ahora") || normQuery.contains("jornada")

        val requestedLeague = when {
            normQuery.contains("2 rfef") || normQuery.contains("segunda rfef") || normQuery.contains("segunda federacion") -> "rfef.2"
            normQuery.contains("1 rfef") || normQuery.contains("primera rfef") || normQuery.contains("primera federacion") -> "rfef.1"
            normQuery.contains("hypermotion") || normQuery.contains("segunda division") -> "esp.2"
            normQuery.contains("champions") -> "uefa.champions"
            normQuery.contains("premier") -> "eng.1"
            normQuery.contains("laliga") || normQuery.contains("primera division") -> "esp.1"
            else -> activeLeagueId
        }

        val standingsDeferred = if (wantsStandings) {
            async { runCatching { repository.loadStandingsAndGames(requestedLeague) }.getOrNull() }
        } else null

        val leadersDeferred = if (wantsStats) {
            async { runCatching { repository.loadLeadersForLeague(requestedLeague) }.getOrNull() }
        } else null

        val homeDeferred = if (wantsToday || (sortedTeams.isEmpty() && !wantsStandings && !wantsStats)) {
            async { runCatching { repository.loadHomeScoreboard(requestedLeague) }.getOrNull() }
        } else null

        val teamDetails = detailsDeferred.awaitAll().filterNotNull()
        val matchedMatches = mutableListOf<MatchEvent>()
        val contextSb = StringBuilder()

        val dateFmt = eventEsFmt.get()!!

        fun formatEventLine(ev: MatchEvent): String {
            val dt = if (ev.epochMs > 0L) dateFmt.format(Date(ev.epochMs)) else ev.statusDetail
            val scorePart = when (ev.state) {
                MatchState.LIVE -> "EN DIRECTO ${ev.home.score}-${ev.away.score} (${ev.clock.ifBlank { ev.statusDetail }})"
                MatchState.POST -> "FINAL ${ev.home.score}-${ev.away.score}"
                else -> "PRÓXIMO ($dt)"
            }
            val venuePart = if (ev.venue.isNotBlank()) " · Estadio: ${ev.venue}" else ""
            val compPart = if (ev.leagueName.isNotBlank()) " [${ev.leagueName}]" else ""
            return "- ${ev.home.name} vs ${ev.away.name} | $scorePart$compPart$venuePart"
        }

        teamDetails.forEach { (team, detail: TeamDetailResult) ->
            val compName = Competitions.get(detail.leagueId).name
            contextSb.appendLine("CLUB: ${detail.name} ($compName)")
            if (detail.standingSummary.isNotBlank()) {
                contextSb.appendLine("Situación en tabla: ${detail.standingSummary}")
            }
            val live = detail.events.filter { it.state == MatchState.LIVE }
            val upcoming = detail.events
                .filter { it.state == MatchState.PRE || (it.state == MatchState.UNKNOWN && it.epochMs > System.currentTimeMillis()) }
                .sortedBy { if (it.epochMs > 0L) it.epochMs else Long.MAX_VALUE }
            val recent = detail.events
                .filter { it.state == MatchState.POST }
                .sortedByDescending { it.epochMs }

            if (live.isNotEmpty()) {
                contextSb.appendLine("Partido EN DIRECTO:")
                live.forEach {
                    contextSb.appendLine(formatEventLine(it))
                    matchedMatches.add(it)
                }
            }
            if (upcoming.isNotEmpty()) {
                contextSb.appendLine("Próximos partidos:")
                upcoming.take(4).forEach {
                    contextSb.appendLine(formatEventLine(it))
                    if (matchedMatches.size < 4) matchedMatches.add(it)
                }
            } else {
                contextSb.appendLine("Próximos partidos: No hay próximos partidos fechados todavía en el calendario de $compName.")
            }
            if (recent.isNotEmpty()) {
                contextSb.appendLine("Últimos resultados:")
                recent.take(3).forEach { contextSb.appendLine(formatEventLine(it)) }
            }
            if (detail.squad.isNotEmpty()) {
                val topPlayers = detail.squad.sortedByDescending { it.stats.goals ?: 0 }.take(5)
                    .joinToString(", ") { p ->
                        val g = p.stats.goals ?: 0
                        if (g > 0) "${p.name} ($g goles)" else p.name
                    }
                contextSb.appendLine("Jugadores destacados: $topPlayers")
            }
            contextSb.appendLine()
        }

        standingsDeferred?.await()?.first?.let { st ->
            contextSb.appendLine("CLASIFICACIÓN ${Competitions.get(st.leagueId).name} ${st.groupName}:")
            st.rows.take(12).forEach { r ->
                contextSb.appendLine("${r.rank}. ${r.name} — ${r.points} pts (${r.played} PJ, ${r.wins}G-${r.draws}E-${r.losses}P, DG ${r.gd})")
            }
            contextSb.appendLine()
        }

        leadersDeferred?.await()?.let { ld ->
            if (ld.scorers.isNotEmpty()) {
                contextSb.appendLine("MÁXIMOS GOLEADORES (${Competitions.get(requestedLeague).name}):")
                ld.scorers.take(6).forEachIndexed { idx, s ->
                    contextSb.appendLine("${idx + 1}. ${s.name} (${s.team}): ${s.value.toInt()} goles")
                }
                contextSb.appendLine()
            }
            if (ld.assisters.isNotEmpty()) {
                contextSb.appendLine("MÁXIMOS ASISTENTES:")
                ld.assisters.take(5).forEachIndexed { idx, a ->
                    contextSb.appendLine("${idx + 1}. ${a.name} (${a.team}): ${a.value.toInt()} asistencias")
                }
                contextSb.appendLine()
            }
        }

        homeDeferred?.await()?.first?.let { events ->
            if (events.isNotEmpty()) {
                contextSb.appendLine("PARTIDOS DE LA JORNADA EN ${Competitions.get(requestedLeague).name}:")
                events.take(8).forEach { ev ->
                    contextSb.appendLine(formatEventLine(ev))
                    if (matchedMatches.size < 4) matchedMatches.add(ev)
                }
            }
        }

        val label = buildList {
            if (teamDetails.isNotEmpty()) add(teamDetails.joinToString(", ") { it.second.name })
            if (wantsStandings) add("Clasificación ${Competitions.get(requestedLeague).shortName}")
            if (wantsStats) add("Estadísticas")
        }.joinToString(" · ")

        GroundedFootballContext(
            promptContext = contextSb.toString().trim(),
            matchedTeams = teamDetails.map { it.first },
            matchedMatches = matchedMatches.distinctBy { it.id }.take(3),
            contextLabel = label
        )
    }

    private fun normalize(raw: String): String =
        Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
}
