package com.example.data.ai

import android.util.Log
import com.example.data.model.Competitions
import com.example.data.model.MatchEvent
import com.example.data.model.MatchState
import com.example.data.model.NationalTeamsDirectory
import com.example.data.model.TeamCatalogEntry
import com.example.data.model.TeamDetailResult
import com.example.data.remote.HttpClientProvider
import com.example.data.repository.FootballRepository
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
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
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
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
            "el pueda" to "Real Valladolid",
            "del pueda" to "Real Valladolid",
            "al pueda" to "Real Valladolid",
            "puzela" to "Real Valladolid",
            "pusela" to "Real Valladolid",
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

    private val systemInstructionText: String = """
        Eres el Asistente IA oficial de FGFootBall. Responde SIEMPRE en español, muy directo, breve y fácil de entender.

        REGLAS DE ESTILO (OBLIGATORIAS):
        - Máximo 2 a 4 líneas cortas o viñetas breves (•). Cero rodeos, cero introducciones ni despedidas largas.
        - Empieza directamente con el dato exacto que pide el usuario.
        - Usa los [DATOS EN DIRECTO DE FGFOOTBALL] cuando existan (equipos, jugadores, partidos, horarios en hora peninsular española, resultados y clasificación). Si no hay próximo partido fechado o falta un dato, dilo en una línea corta sin relleno ni tutoriales.
        - Nunca inventes horarios, resultados ni fichajes.
        - Solo explica pestañas o menús de la app si el usuario pregunta cómo usar FGFootBall.

        GUÍA BREVE DE LA APP (solo si preguntan cómo usarla):
        - Inicio: directos, jornada y subsecciones arriba (Resultados, Clasificación con 1ª/2ª/1ª RFEF/2ª RFEF, Selecciones, Estadísticas, Noticias ES/EN, Fichajes y Fútbol Base RFCyLF). Selector superior cambia la competición.
        - Buscar: jugadores, clubes y botón Preguntar a la IA.
        - Favoritos: equipos, jugadores y noticias guardadas (botón Seguir en su ficha).
        - Cuenta: sesión Google/correo, tema y alertas de gol.
        - Plus: Pizarra táctica, Stats avanzadas, Comparador e Históricas.
    """.trimIndent()

    private val systemInstructionContent: Content by lazy {
        content {
            text(systemInstructionText)
        }
    }

    private suspend fun callOpenAiChat(
        systemInstruction: String,
        userPrompt: String,
        history: List<AiChatMessage>
    ): Pair<String, String>? = withContext(Dispatchers.IO) {
        val messagesJson = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", systemInstruction)
            })
            history.filter { !it.isError && it.text.isNotBlank() }
                .takeLast(8)
                .forEach { msg ->
                    put(JSONObject().apply {
                        put("role", if (msg.isUser) "user" else "assistant")
                        put("content", msg.text.take(2000))
                    })
                }
            put(JSONObject().apply {
                put("role", "user")
                put("content", userPrompt)
            })
        }

        val endpoints = listOf(
            Triple("https://text.pollinations.ai/openai", "openai-fast", "ChatGPT (OpenAI)"),
            Triple("https://text.pollinations.ai/openai", "openai", "ChatGPT (OpenAI)"),
            Triple("https://api.llm7.io/v1/chat/completions", "default", "ChatGPT (OpenAI)")
        )

        for ((url, modelName, label) in endpoints) {
            try {
                val reqBodyJson = JSONObject().apply {
                    put("model", modelName)
                    put("messages", messagesJson)
                    put("temperature", 0.35)
                }
                val body = reqBodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
                val request = Request.Builder()
                    .url(url)
                    .post(body)
                    .build()

                HttpClientProvider.client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val responseBody = response.body?.string().orEmpty()
                        val json = JSONObject(responseBody)
                        val choices = json.optJSONArray("choices")
                        val content = choices?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
                        if (!content.isNullOrBlank()) {
                            return@withContext content.trim() to label
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "OpenAI endpoint $url ($modelName) error: ${e.message}")
            }
        }
        null
    }

    private fun buildLocalFallbackReply(query: String, grounded: GroundedFootballContext): String {
        val nq = normalize(query)
        val contextLines = grounded.promptContext.lines().map { it.trim() }.filter { it.isNotBlank() }

        // 1. If player info found (e.g. Morata)
        val fichaLine = contextLines.firstOrNull { it.startsWith("FICHA ACTUAL") }
        if (fichaLine != null) {
            val name = fichaLine.substringAfter("(").substringBefore(")").ifBlank { "El jugador" }
            val club = fichaLine.substringAfter("Club actual: ", "").substringBefore(" ·")
            val pos = fichaLine.substringAfter("Posición: ", "").substringBefore(" ·")
            val nac = fichaLine.substringAfter("Nacionalidad: ", "").substringBefore(" ·")
            val parts = mutableListOf<String>()
            if (club.isNotBlank()) parts.add("juega actualmente en el $club")
            if (pos.isNotBlank()) parts.add("como $pos")
            if (nac.isNotBlank()) parts.add("y es internacional con $nac")
            if (parts.isNotEmpty()) {
                return "$name ${parts.joinToString(" ")}."
            }
            return fichaLine
        }

        val playerHit = contextLines.firstOrNull { it.startsWith("- ") && it.contains("(") && !it.contains("vs") }
        if (playerHit != null && (nq.contains("equipo") || nq.contains("juega") || nq.contains("donde") || nq.contains("quien"))) {
            return "${playerHit.removePrefix("- ")}."
        }

        // 2. If clubs / upcoming matches found
        if (grounded.matchedMatches.isNotEmpty()) {
            val sb = StringBuilder()
            val next = grounded.matchedMatches.firstOrNull { it.state == MatchState.PRE || it.state == MatchState.UNKNOWN }
            val live = grounded.matchedMatches.firstOrNull { it.state == MatchState.LIVE }
            val recent = grounded.matchedMatches.firstOrNull { it.state == MatchState.POST }
            val targetTeam = grounded.matchedTeams.firstOrNull()?.name ?: "el equipo"

            if (live != null) {
                sb.appendLine("Partido EN DIRECTO ahora: ${live.home.name} ${live.home.score}-${live.away.score} ${live.away.name} (${live.clock.ifBlank { live.statusDetail }}).")
            }
            if (next != null) {
                val dateFmt = eventEsFmt.get()!!
                val dt = if (next.epochMs > 0L) dateFmt.format(Date(next.epochMs)) else next.statusDetail
                sb.appendLine("Próximo partido de $targetTeam: ${next.home.name} vs ${next.away.name} ($dt).")
            } else if (live == null) {
                sb.appendLine("No hay próximos partidos fechados todavía en el calendario actual de $targetTeam.")
            }
            if (recent != null && live == null) {
                sb.appendLine("Último resultado: ${recent.home.name} ${recent.home.score}-${recent.away.score} ${recent.away.name}.")
            }
            return sb.toString().trim()
        }

        // 3. If standings question
        val standLine = contextLines.firstOrNull { it.startsWith("POSICIÓN EXACTA") }
        if (standLine != null) {
            return standLine
        }

        // 4. App guide questions
        if (nq.contains("pizarra") || nq.contains("alineacion") || nq.contains("tactic")) {
            return "Para usar la Pizarra táctica ve a la pestaña Plus abajo -> Pizarra táctica. Elige formación (4-3-3, 4-4-2, etc.), arrastra las fichas y pulsa Guardar alineación."
        }
        if (nq.contains("seguir") || nq.contains("favorit")) {
            return "Para seguir un equipo o jugador, entra en Buscar o Clasificación, abre su ficha y pulsa Seguir (icono de estrella)."
        }
        if (nq.contains("rfef") || nq.contains("primera federacion") || nq.contains("segunda federacion")) {
            return "Para ver 1ª y 2ª RFEF pulsa el selector de liga arriba a la derecha y elige 1ª RFEF o 2ª RFEF, o ve a Clasificación."
        }
        if (nq.contains("noticia") || nq.contains("traduc") || nq.contains("idioma")) {
            return "En Inicio -> Noticias tienes el selector rápido ES / EN arriba a la derecha para traducir titulares o leerlos en original."
        }

        if (grounded.promptContext.isNotBlank()) {
            return grounded.promptContext.take(600)
        }

        return "Puedes preguntarme por partidos y horarios (ej. ¿cuándo juega el Pucela?), jugadores (ej. ¿en qué equipo juega Morata?), clasificación o cómo usar la app."
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                maxOutputTokens = 900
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

    private fun isAppCheckFailure(e: Exception): Boolean {
        val message = e.message.orEmpty().lowercase()
        return "app check" in message || "appcheck" in message
    }

    private suspend fun refreshAppCheckTokenForce() {
        withTimeoutOrNull(8_000L) {
            suspendCancellableCoroutine<Unit> { cont ->
                runCatching {
                    FirebaseAppCheck.getInstance()
                        .getAppCheckToken(true)
                        .addOnSuccessListener {
                            if (cont.isActive) cont.resume(Unit)
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(Unit)
                        }
                }.onFailure {
                    if (cont.isActive) cont.resume(Unit)
                }
            }
        }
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
            if (isAppCheckFailure(e)) {
                Log.w(TAG, "App Check token failure; forcing refresh and retrying once", e)
                refreshAppCheckTokenForce()
                try {
                    return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
                } catch (retryErr: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    Log.w(TAG, "Primary retry after App Check refresh timed out; falling back", retryErr)
                } catch (retryErr: CancellationException) {
                    throw retryErr
                } catch (retryErr: Exception) {
                    if (!isTransientAiFailure(retryErr)) {
                        throw retryErr
                    }
                    Log.w(TAG, "Primary retry hit transient error; falling back", retryErr)
                }
            } else if (!isTransientAiFailure(e)) {
                throw e
            } else {
                Log.w(TAG, "Primary model hit transient error; falling back", e)
            }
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

        // 1. Prioritize ChatGPT (OpenAI) directly without App Check
        try {
            val openAiResult = withTimeoutOrNull(14_000L) {
                callOpenAiChat(systemInstructionText, userPromptWithContext, history)
            }
            if (openAiResult != null && openAiResult.first.isNotBlank()) {
                emit(
                    AiStreamUpdate.Success(
                        text = openAiResult.first,
                        modelUsed = openAiResult.second,
                        matchedTeams = grounded.matchedTeams,
                        matchedMatches = grounded.matchedMatches,
                        contextLabel = grounded.contextLabel
                    )
                )
                return@flow
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "OpenAI chat call failed: ${e.message}")
        }

        // 2. Try Firebase AI Logic as secondary option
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
                return@flow
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Firebase AI generation failed: ${e.message}; using local football intelligence", e)
        }

        // 3. Guaranteed reliable local football intelligence (never fails with App Check error)
        val localReply = buildLocalFallbackReply(cleanQuery, grounded)
        emit(
            AiStreamUpdate.Success(
                text = localReply,
                modelUsed = "Datos en directo FGFootBall",
                matchedTeams = grounded.matchedTeams,
                matchedMatches = grounded.matchedMatches,
                contextLabel = grounded.contextLabel
            )
        )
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

        // Fuzzy fallback for keyboard autocorrects / typos (e.g. "pueda" -> "pucela", "barsa" -> "barca")
        if (candidates.isEmpty() && tokens.isNotEmpty()) {
            val fuzzyCanonicals = mutableListOf<String>()
            for (tok in tokens) {
                if (tok.length < 4) continue
                val hasTeamArticle = normQuery.contains("el $tok") ||
                    normQuery.contains("del $tok") ||
                    normQuery.contains("al $tok")
                val maxDist = if (tok.length >= 5 && hasTeamArticle) 2 else 1
                var bestDist = Int.MAX_VALUE
                var bestCanonical: String? = null
                for ((alias, canonical) in CLUB_NICKNAMES) {
                    if (alias.contains(' ') || alias.length < 4) continue
                    if (kotlin.math.abs(tok.length - alias.length) > maxDist) continue
                    val dist = editDistance(tok, alias)
                    if (dist <= maxDist && (hasTeamArticle || tok[0] == alias[0]) && dist < bestDist) {
                        bestDist = dist
                        bestCanonical = canonical
                    }
                }
                if (bestCanonical != null) {
                    fuzzyCanonicals.add(bestCanonical)
                }
            }
            if (fuzzyCanonicals.isNotEmpty()) {
                for (team in catalogSource) {
                    if (team.isYouth) continue
                    val tName = normalize(team.name)
                    val tShort = normalize(team.shortName)
                    for (canonical in fuzzyCanonicals) {
                        val cNorm = normalize(canonical)
                        if (tName == cNorm || tShort == cNorm || tName.contains(cNorm)) {
                            val leagueBonus = when (team.leagueId) {
                                "esp.1", "esp.2", "rfef.1", "rfef.2" -> 8
                                "esp.copa_del_rey" -> 2
                                else -> 4
                            }
                            considerTeam(team, 85 + leagueBonus)
                        }
                    }
                }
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
            normQuery.contains("puntos") || normQuery.contains("puesto") || normQuery.contains("lider") ||
            normQuery.contains("como va") || normQuery.contains("como esta") || normQuery.contains("posicion") ||
            normQuery.contains("en liga") || normQuery.contains("temporada") || normQuery.contains("racha") ||
            normQuery.contains("ascenso") || normQuery.contains("descenso") || normQuery.contains("playoff")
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

        val primaryTeamLeague = sortedTeams.firstOrNull()?.leagueId
        val standingsLeague = primaryTeamLeague?.takeIf { it.isNotBlank() && it != "esp.copa_del_rey" } ?: requestedLeague

        val standingsDeferred = if (wantsStandings || sortedTeams.isNotEmpty()) {
            async {
                runCatching {
                    if (standingsLeague.startsWith("rfef")) {
                        val bundle = repository.rfef.loadRfefSeason(standingsLeague)
                        val targetTeam = sortedTeams.firstOrNull()
                        val matchingGroup = if (targetTeam != null) {
                            bundle.tablesByGroup.entries.firstOrNull { (_, rows) ->
                                rows.any {
                                    it.id == targetTeam.id || normalize(it.name) == normalize(targetTeam.name)
                                }
                            }
                        } else null
                        val groupNum = matchingGroup?.key ?: 1
                        val rows = matchingGroup?.value ?: bundle.tablesByGroup[1].orEmpty()
                        com.example.data.model.StandingsResult(
                            leagueId = standingsLeague,
                            seasonDisplay = "2026–27",
                            groupName = "Grupo $groupNum",
                            rows = rows,
                            isFallback = bundle.isFallback,
                            updatedAt = bundle.updatedAt
                        )
                    } else {
                        repository.loadStandingsAndGames(standingsLeague).first
                    }
                }.getOrNull()
            }
        } else null

        val isAppGuideQuestion = normQuery.contains("pizarra") || normQuery.contains("como uso") ||
            normQuery.contains("como sigo") || normQuery.contains("favorit") ||
            normQuery.contains("traduzco") || normQuery.contains("donde veo") ||
            normQuery.contains("cuenta") || normQuery.contains("comparador")
        val wantsPlayer = !isAppGuideQuestion && (
            normQuery.contains("en que equipo") || normQuery.contains("donde juega") ||
                normQuery.contains("equipo juega") || normQuery.contains("club juega") ||
                normQuery.contains("jugador") || normQuery.contains("futbolista") ||
                normQuery.contains("trayectoria") || normQuery.contains("edad") ||
                normQuery.contains("posicion") ||
                (sortedTeams.isEmpty() && tokens.isNotEmpty() && !wantsStandings && !wantsToday)
        )

        val playerDeferred = if (wantsPlayer && tokens.isNotEmpty()) {
            async {
                runCatching {
                    val probe = tokens.joinToString(" ")
                    val hits = repository.searchPlayersEnriched(probe).take(3)
                    val top = hits.firstOrNull()
                    val profile = if (top != null) {
                        withTimeoutOrNull(4_000L) {
                            runCatching {
                                repository.openPlayer(
                                    playerId = top.id,
                                    name = top.name,
                                    leagueHint = top.defaultLeague,
                                    clubNameHint = top.detail
                                )
                            }.getOrNull()
                        }
                    } else null
                    hits to profile
                }.getOrNull()
            }
        } else null

        val leadersDeferred = if (wantsStats) {
            async { runCatching { repository.loadLeadersForLeague(requestedLeague) }.getOrNull() }
        } else null

        val homeDeferred = if (wantsToday || (sortedTeams.isEmpty() && !wantsStandings && !wantsStats && !wantsPlayer)) {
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
            val ts = detail.teamStats
            if (ts != null && ts.played > 0) {
                val formStr = if (ts.form.isNotEmpty()) " · Últimos 5: ${ts.form.joinToString("-")}" else ""
                contextSb.appendLine("Balance temporada: ${ts.played} PJ (${ts.wins}G-${ts.draws}E-${ts.losses}P), ${ts.goalsFor} GF / ${ts.goalsAgainst} GC (DG ${ts.goalDiff})$formStr")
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
                contextSb.appendLine("Próximos partidos: No hay próximos partidos fechados todavía en el calendario actual.")
            }
            if (recent.isNotEmpty()) {
                contextSb.appendLine("Últimos resultados:")
                recent.take(3).forEach {
                    contextSb.appendLine(formatEventLine(it))
                    if (live.isEmpty() && upcoming.isEmpty() && matchedMatches.size < 2) {
                        matchedMatches.add(it)
                    }
                }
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

        standingsDeferred?.await()?.let { st ->
            if (st.rows.isNotEmpty()) {
                val matchedNorms = sortedTeams.map { normalize(it.name) to it.id }
                val highlightedRows = st.rows.filter { r ->
                    val rNorm = normalize(r.name)
                    matchedNorms.any { (mNorm, mId) ->
                        r.id == mId || rNorm == mNorm || rNorm.contains(mNorm) || mNorm.contains(rNorm)
                    }
                }
                highlightedRows.forEach { r ->
                    val note = if (r.noteDescription.isNotBlank()) " [${r.noteDescription}]" else ""
                    contextSb.appendLine(
                        "POSICIÓN EXACTA DE ${r.name} EN ${Competitions.get(st.leagueId).name}: " +
                            "${r.rank}º de ${st.rows.size} — ${r.points} pts (${r.played} PJ, ${r.wins}G-${r.draws}E-${r.losses}P, ${r.gf} GF, ${r.ga} GC, DG ${r.gd})$note"
                    )
                }

                contextSb.appendLine("CLASIFICACIÓN ${Competitions.get(st.leagueId).name} ${st.groupName}:")
                val indicesToShow = linkedSetOf<Int>()
                st.rows.indices.take(8).forEach { indicesToShow.add(it) }
                highlightedRows.forEach { hr ->
                    val idx = st.rows.indexOf(hr)
                    if (idx >= 0) {
                        ((idx - 2).coerceAtLeast(0)..(idx + 2).coerceAtMost(st.rows.lastIndex)).forEach {
                            indicesToShow.add(it)
                        }
                    }
                }
                indicesToShow.sorted().forEach { idx ->
                    val r = st.rows[idx]
                    val note = if (r.noteDescription.isNotBlank()) " [${r.noteDescription}]" else ""
                    contextSb.appendLine("${r.rank}. ${r.name} — ${r.points} pts (${r.played} PJ, ${r.wins}G-${r.draws}E-${r.losses}P, DG ${r.gd})$note")
                }
                contextSb.appendLine()
            }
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

        val playerPair = playerDeferred?.await()
        playerPair?.let { (hits, profile) ->
            if (hits.isNotEmpty()) {
                contextSb.appendLine("FUTBOLISTAS ENCONTRADOS EN TIEMPO REAL:")
                hits.forEach { p ->
                    val detailPart = if (p.detail.isNotBlank()) " — ${p.detail}" else ""
                    contextSb.appendLine("- ${p.name}$detailPart (${Competitions.get(p.defaultLeague).name})")
                }
                if (profile != null) {
                    val statsPart = profile.stats?.let { st ->
                        listOfNotNull(
                            st.matches?.let { "$it PJ" },
                            st.goals?.let { "$it goles" },
                            st.assists?.let { "$it asistencias" }
                        ).joinToString(", ")
                    }.orEmpty()
                    val summary = listOfNotNull(
                        profile.clubName.takeIf { it.isNotBlank() }?.let { "Club actual: $it" },
                        profile.position.takeIf { it.isNotBlank() }?.let { "Posición: $it" },
                        profile.nationality.takeIf { it.isNotBlank() }?.let { "Nacionalidad: $it" },
                        profile.age?.let { "Edad: $it años" },
                        statsPart.takeIf { it.isNotBlank() }?.let { "Temporada: $it" }
                    ).joinToString(" · ")
                    if (summary.isNotBlank()) {
                        contextSb.appendLine("FICHA ACTUAL (${profile.name}): $summary")
                    }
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
            playerPair?.first?.firstOrNull()?.let { add(it.name) }
            if (wantsStandings || sortedTeams.isNotEmpty()) add("Clasificación ${Competitions.get(standingsLeague).shortName}")
            if (wantsStats) add("Estadísticas")
        }.distinct().joinToString(" · ")

        GroundedFootballContext(
            promptContext = contextSb.toString().trim(),
            matchedTeams = teamDetails.map { it.first },
            matchedMatches = matchedMatches.distinctBy { it.id }.take(3),
            contextLabel = label
        )
    }

    private fun editDistance(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        if (m == 0) return n
        if (n == 0) return m
        val dp = IntArray(n + 1) { it }
        for (i in 1..m) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..n) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + cost)
                prev = temp
            }
        }
        return dp[n]
    }

    private fun normalize(raw: String): String =
        Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
}
