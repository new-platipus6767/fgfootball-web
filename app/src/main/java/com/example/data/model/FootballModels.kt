package com.example.data.model

enum class ThemeMode(val label: String) {
    DARK("Oscuro"),
    LIGHT("Claro"),
    SYSTEM("Sistema")
}

enum class ThemeColor(val label: String, val darkHex: Long, val lightHex: Long) {
    CORAL_RED("Rojo Coral", 0xFFFF4D2EL, 0xFFE63B1CL),
    CRIMSON("Rojo Intenso", 0xFFEF233CL, 0xFFD90429L),
    ROYAL_BLUE("Azul Real", 0xFF4D8DFFL, 0xFF2364DBL),
    EMERALD("Verde Césped", 0xFF22C55EL, 0xFF15803DL),
    GOLD("Oro Campeón", 0xFFFFB703L, 0xFFB45309L),
    VIOLET("Morado Real", 0xFFA855F7L, 0xFF7E22CEL)
}

enum class AlertScope(val label: String) {
    ALL("Todos los partidos"),
    FAVORITES("Solo equipos seguidos"),
    OFF("Silenciadas")
}

enum class MainDockTab(val route: String, val label: String) {
    HOME("home", "Inicio"),
    SEARCH("search", "Buscar"),
    AI("ai", "IA"),
    FAVORITES("favorites", "Favoritos"),
    ACCOUNT("account", "Cuenta"),
    PLUS("plus", "Plus")
}

enum class HomeSection(val label: String) {
    INICIO("Inicio"),
    RESULTADOS("Resultados"),
    CLASIFICACION("Clasificación"),
    SELECCIONES("Selecciones"),
    ESTADISTICAS("Estadísticas"),
    NOTICIAS("Noticias"),
    FICHAJES("Fichajes"),
    FUTBOL_BASE("Fútbol Base")
}

enum class PlusSection(val label: String) {
    PIZARRA("Pizarra táctica"),
    AVANZADAS("Stats avanzadas"),
    COMPARADOR("Comparador"),
    HISTORICAS("Históricas")
}

data class CompetitionInfo(
    val id: String,
    val name: String,
    val shortName: String,
    val code: String,
    val isRfef: Boolean = false,
    val rfefGroups: List<Int> = emptyList(),
    val isCup: Boolean = false,
    val isNational: Boolean = false,
    val officialUrl: String = "",
    val logoUrl: String = "",
    val fallbackLogoUrl: String = "",
    val parentId: String? = null,
    val darkBadge: Boolean = false
)

object Competitions {
    private fun espnLeagueLogo(id: String) = "https://a.espncdn.com/i/leaguelogos/soccer/500/$id.png"
    private fun fotmobLeagueLogo(id: Int) = "https://images.fotmob.com/image_resources/logo/leaguelogo/$id.png"

    val ALL = listOf(
        CompetitionInfo(
            id = "esp.1",
            name = "LaLiga EA Sports",
            shortName = "LaLiga EA Sports",
            code = "LL",
            logoUrl = espnLeagueLogo("esp.1"),
            fallbackLogoUrl = fotmobLeagueLogo(87)
        ),
        CompetitionInfo(
            id = "esp.2",
            name = "LaLiga Hypermotion",
            shortName = "LaLiga Hypermotion",
            code = "L2",
            logoUrl = espnLeagueLogo("esp.2"),
            fallbackLogoUrl = fotmobLeagueLogo(140),
            parentId = "esp.1"
        ),
        CompetitionInfo(
            id = "rfef.1",
            name = "1ª RFEF · Primera Federación",
            shortName = "1ª RFEF",
            code = "1R",
            isRfef = true,
            rfefGroups = listOf(1, 2),
            officialUrl = "https://rfef.es/es/competiciones/primera-federacion",
            logoUrl = fotmobLeagueLogo(8968),
            fallbackLogoUrl = fotmobLeagueLogo(87),
            parentId = "esp.1"
        ),
        CompetitionInfo(
            id = "rfef.2",
            name = "2ª RFEF · Segunda Federación",
            shortName = "2ª RFEF",
            code = "2R",
            isRfef = true,
            rfefGroups = listOf(1, 2, 3, 4, 5),
            officialUrl = "https://rfef.es/es/competiciones/segunda-federacion",
            logoUrl = fotmobLeagueLogo(9138),
            fallbackLogoUrl = fotmobLeagueLogo(10048),
            parentId = "esp.1"
        ),
        CompetitionInfo(
            id = "esp.copa_del_rey",
            name = "Copa del Rey",
            shortName = "Copa del Rey",
            code = "CR",
            isCup = true,
            logoUrl = espnLeagueLogo("esp.copa_del_rey"),
            fallbackLogoUrl = fotmobLeagueLogo(138)
        ),
        CompetitionInfo(
            id = "esp.w.1",
            name = "Liga F",
            shortName = "Liga F",
            code = "LF",
            logoUrl = espnLeagueLogo("esp.w.1"),
            fallbackLogoUrl = fotmobLeagueLogo(9490)
        ),
        CompetitionInfo(
            id = "eng.1",
            name = "Premier League",
            shortName = "Premier League",
            code = "PL",
            logoUrl = espnLeagueLogo("eng.1"),
            fallbackLogoUrl = fotmobLeagueLogo(47)
        ),
        CompetitionInfo(
            id = "ger.1",
            name = "Bundesliga",
            shortName = "Bundesliga",
            code = "BL",
            logoUrl = espnLeagueLogo("ger.1"),
            fallbackLogoUrl = fotmobLeagueLogo(54)
        ),
        CompetitionInfo(
            id = "ita.1",
            name = "Serie A",
            shortName = "Serie A",
            code = "SA",
            logoUrl = espnLeagueLogo("ita.1"),
            fallbackLogoUrl = fotmobLeagueLogo(55),
            darkBadge = true
        ),
        CompetitionInfo(
            id = "fra.1",
            name = "Ligue 1",
            shortName = "Ligue 1",
            code = "L1",
            logoUrl = espnLeagueLogo("fra.1"),
            fallbackLogoUrl = fotmobLeagueLogo(53),
            darkBadge = true
        ),
        CompetitionInfo(
            id = "uefa.champions",
            name = "Champions League",
            shortName = "Champions League",
            code = "CL",
            logoUrl = espnLeagueLogo("uefa.champions"),
            fallbackLogoUrl = fotmobLeagueLogo(42),
            darkBadge = true
        ),
        CompetitionInfo(
            id = "uefa.europa",
            name = "Europa League",
            shortName = "Europa League",
            code = "EL",
            logoUrl = espnLeagueLogo("uefa.europa"),
            fallbackLogoUrl = fotmobLeagueLogo(73),
            darkBadge = true
        ),
        CompetitionInfo(
            id = "fifa.world",
            name = "Mundial FIFA",
            shortName = "Mundial FIFA",
            code = "WC",
            isCup = true,
            isNational = true,
            logoUrl = espnLeagueLogo("fifa.world"),
            fallbackLogoUrl = fotmobLeagueLogo(77),
            darkBadge = true
        ),
        CompetitionInfo(
            id = "uefa.nations",
            name = "UEFA Nations League",
            shortName = "Nations League",
            code = "NL",
            isNational = true,
            logoUrl = espnLeagueLogo("uefa.nations"),
            fallbackLogoUrl = fotmobLeagueLogo(9806),
            darkBadge = true
        ),
        CompetitionInfo(
            id = "fifa.worldq.uefa",
            name = "Clasificación Mundial (UEFA)",
            shortName = "Clasif. Mundial",
            code = "CM",
            isNational = true,
            logoUrl = espnLeagueLogo("fifa.worldq.uefa"),
            fallbackLogoUrl = fotmobLeagueLogo(77),
            darkBadge = true
        ),
        CompetitionInfo(
            id = "uefa.euro",
            name = "Eurocopa UEFA",
            shortName = "Eurocopa",
            code = "EU",
            isCup = true,
            isNational = true,
            logoUrl = espnLeagueLogo("uefa.euro"),
            fallbackLogoUrl = fotmobLeagueLogo(50),
            darkBadge = true
        ),
        CompetitionInfo(
            id = "conmebol.america",
            name = "Copa América",
            shortName = "Copa América",
            code = "CA",
            isCup = true,
            isNational = true,
            logoUrl = espnLeagueLogo("conmebol.america"),
            fallbackLogoUrl = fotmobLeagueLogo(44)
        ),
        CompetitionInfo(
            id = "fifa.friendly",
            name = "Amistosos Internacionales",
            shortName = "Amistosos Sel.",
            code = "AM",
            isCup = true,
            isNational = true,
            logoUrl = espnLeagueLogo("fifa.friendly"),
            fallbackLogoUrl = fotmobLeagueLogo(77),
            darkBadge = true
        )
    )

    val NATIONAL = ALL.filter { it.isNational }

    val SELECTABLE = ALL.filter { it.parentId == null }

    val SPANISH_LEAGUE_IDS = listOf("esp.1", "esp.2", "rfef.1", "rfef.2")

    val byId = ALL.associateBy { it.id }

    fun childrenOf(parentId: String): List<CompetitionInfo> = ALL.filter { it.parentId == parentId }

    fun normalizeSelectableId(id: String): String = get(id).parentId ?: get(id).id

    fun get(id: String): CompetitionInfo = byId[id] ?: ALL.first()
}

data class MatchCompetitor(
    val id: String,
    val name: String,
    val shortName: String,
    val abbr: String,
    val logo: String,
    val score: String,
    val winner: Boolean,
    val homeAway: String,
    val form: String = "",
    val record: String = "",
    val stats: Map<String, String> = emptyMap()
)

data class MatchKeyEvent(
    val type: String,
    val clock: String,
    val teamId: String,
    val scoring: Boolean,
    val players: List<String>,
    val text: String = ""
)

enum class MatchState { PRE, LIVE, POST, UNKNOWN }

data class MatchEvent(
    val id: String,
    val leagueId: String,
    val leagueName: String,
    val dateIso: String,
    val epochMs: Long,
    val state: MatchState,
    val statusDetail: String,
    val clock: String,
    val venue: String,
    val city: String,
    val broadcast: String,
    val round: String,
    val note: String,
    val home: MatchCompetitor,
    val away: MatchCompetitor,
    val details: List<MatchKeyEvent> = emptyList(),
    val isRfef: Boolean = false,
    val rfefGroup: Int? = null,
    val rfefRound: Int? = null,
    val sourceUrl: String = ""
)

data class MatchRosterPlayer(
    val id: String,
    val name: String,
    val jersey: String,
    val starter: Boolean,
    val position: String,
    val subbedIn: Boolean,
    val subbedOut: Boolean,
    val photoUrl: String = "",
    val fallbackPhotoUrl: String = "",
    val isRfef: Boolean = false
)

data class MatchRoster(
    val teamId: String,
    val teamName: String,
    val logo: String,
    val formation: String,
    val players: List<MatchRosterPlayer>
)

data class CommentaryItem(
    val clock: String,
    val text: String
)

data class StatPair(
    val key: String,
    val label: String,
    val homeValue: String,
    val awayValue: String
)

data class MatchDetail(
    val event: MatchEvent,
    val venue: String,
    val attendance: Int,
    val officials: List<String>,
    val stats: List<StatPair>,
    val rosters: List<MatchRoster>,
    val keyEvents: List<MatchKeyEvent>,
    val commentary: List<CommentaryItem>
)

enum class StandingZone {
    PROMOTION_OR_UCL,
    PLAYOFF_OR_UEL,
    CONFERENCE,
    RELEGATION,
    NONE
}

data class StandingRow(
    val id: String,
    val rank: Int,
    val name: String,
    val shortName: String,
    val logo: String,
    val played: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val gf: Int,
    val ga: Int,
    val gd: Int,
    val points: Int,
    val noteDescription: String = "",
    val zone: StandingZone = StandingZone.NONE,
    val isRfef: Boolean = false
)

data class StandingsResult(
    val leagueId: String,
    val seasonDisplay: String,
    val groupName: String,
    val rows: List<StandingRow>,
    val isFallback: Boolean = false,
    val updatedAt: String = ""
)

data class LeaderEntry(
    val id: String,
    val name: String,
    val team: String,
    val teamId: String,
    val logo: String,
    val value: Double,
    val games: Int?,
    val leagueId: String,
    val photoUrl: String = "",
    val fallbackPhotoUrl: String = ""
)

data class LeagueLeaders(
    val seasonYear: Int?,
    val scorers: List<LeaderEntry>,
    val assisters: List<LeaderEntry>
)

data class NewsArticle(
    val id: String,
    val title: String,
    val description: String,
    val dateIso: String,
    val imageUrl: String,
    val articleUrl: String,
    val byline: String,
    val categories: List<String>
)

enum class TransferStatus(val label: String) {
    CONFIRMED("Confirmado"),
    RUMOUR("Rumor"),
    SCOUTING("Seguimiento")
}

data class TransferItem(
    val id: String,
    val title: String,
    val description: String,
    val status: TransferStatus,
    val dateIso: String,
    val source: String,
    val imageUrl: String = "",
    val url: String = "",
    val isUserSubmitted: Boolean = false
)

data class TeamCatalogEntry(
    val id: String,
    val name: String,
    val shortName: String,
    val abbr: String,
    val logo: String,
    val leagueId: String,
    val isRfef: Boolean = false,
    val city: String = "",
    val isYouth: Boolean = false,
    val aliases: String = "",
    val isNational: Boolean = false
)

data class TeamStatsSummary(
    val played: Int = 0,
    val wins: Int = 0,
    val draws: Int = 0,
    val losses: Int = 0,
    val goalsFor: Int = 0,
    val goalsAgainst: Int = 0,
    val goalDiff: Int = 0,
    val cleanSheets: Int = 0,
    val winRatePct: Int = 0,
    val goalsPerMatch: Double = 0.0,
    val concededPerMatch: Double = 0.0,
    val form: List<String> = emptyList(),
    val extraStats: List<Pair<String, String>> = emptyList()
)

object NationalTeamsDirectory {
    data class Entry(
        val esName: String,
        val enName: String,
        val abbr: String,
        val aliases: List<String> = emptyList(),
        val espnId: String = ""
    )

    val all: List<Entry> = listOf(
        Entry("España", "Spain", "ESP", listOf("La Roja", "Seleccion Espanola", "Espana"), "860"),
        Entry("Alemania", "Germany", "GER", listOf("Deutschland", "Die Mannschaft"), "810"),
        Entry("Francia", "France", "FRA", listOf("Les Bleus"), "802"),
        Entry("Inglaterra", "England", "ENG", listOf("Three Lions"), "846"),
        Entry("Portugal", "Portugal", "POR", listOf("Selecao"), "847"),
        Entry("Italia", "Italy", "ITA", listOf("Azzurra", "Italia"), "824"),
        Entry("Países Bajos", "Netherlands", "NED", listOf("Holanda", "Holland", "Oranje"), "838"),
        Entry("Bélgica", "Belgium", "BEL", listOf("Belgica", "Diablos Rojos"), "785"),
        Entry("Croacia", "Croatia", "CRO", listOf("Hrvatska"), "791"),
        Entry("Suiza", "Switzerland", "SUI", listOf("Schweiz")),
        Entry("Dinamarca", "Denmark", "DEN", listOf("Danmark")),
        Entry("Suecia", "Sweden", "SWE", listOf("Sverige")),
        Entry("Noruega", "Norway", "NOR", listOf("Norge")),
        Entry("Polonia", "Poland", "POL", listOf("Polska")),
        Entry("Austria", "Austria", "AUT"),
        Entry("Hungría", "Hungary", "HUN", listOf("Hungria")),
        Entry("República Checa", "Czechia", "CZE", listOf("Czech Republic", "Chequia")),
        Entry("Turquía", "Turkiye", "TUR", listOf("Turkey", "Turquia")),
        Entry("Grecia", "Greece", "GRE", listOf("Hellas")),
        Entry("Escocia", "Scotland", "SCO"),
        Entry("Gales", "Wales", "WAL"),
        Entry("Irlanda", "Republic of Ireland", "IRL", listOf("Ireland")),
        Entry("Serbia", "Serbia", "SRB"),
        Entry("Ucrania", "Ukraine", "UKR"),
        Entry("Rumanía", "Romania", "ROU", listOf("Rumania")),
        Entry("Eslovaquia", "Slovakia", "SVK"),
        Entry("Eslovenia", "Slovenia", "SVN"),
        Entry("Georgia", "Georgia", "GEO"),
        Entry("Finlandia", "Finland", "FIN"),
        Entry("Islandia", "Iceland", "ISL"),
        Entry("Albania", "Albania", "ALB"),
        Entry("Bosnia y Herzegovina", "Bosnia and Herzegovina", "BIH", listOf("Bosnia")),
        Entry("Argentina", "Argentina", "ARG", listOf("Albiceleste"), "775"),
        Entry("Brasil", "Brazil", "BRA", listOf("Canarinha"), "797"),
        Entry("Uruguay", "Uruguay", "URU", listOf("Celeste"), "856"),
        Entry("Colombia", "Colombia", "COL", listOf("Cafetera"), "790"),
        Entry("Chile", "Chile", "CHI"),
        Entry("Ecuador", "Ecuador", "ECU"),
        Entry("Paraguay", "Paraguay", "PAR"),
        Entry("Perú", "Peru", "PER"),
        Entry("Venezuela", "Venezuela", "VEN", listOf("Vinotinto")),
        Entry("Bolivia", "Bolivia", "BOL"),
        Entry("Estados Unidos", "United States", "USA", listOf("EEUU", "USMNT"), "853"),
        Entry("México", "Mexico", "MEX", listOf("El Tri"), "833"),
        Entry("Canadá", "Canada", "CAN"),
        Entry("Costa Rica", "Costa Rica", "CRC"),
        Entry("Panamá", "Panama", "PAN"),
        Entry("Honduras", "Honduras", "HON"),
        Entry("Jamaica", "Jamaica", "JAM"),
        Entry("Marruecos", "Morocco", "MAR", listOf("Atlas Lions"), "835"),
        Entry("Senegal", "Senegal", "SEN"),
        Entry("Egipto", "Egypt", "EGY"),
        Entry("Nigeria", "Nigeria", "NGA"),
        Entry("Argelia", "Algeria", "ALG"),
        Entry("Túnez", "Tunisia", "TUN", listOf("Tunez")),
        Entry("Camerún", "Cameroon", "CMR", listOf("Camerun")),
        Entry("Costa de Marfil", "Ivory Coast", "CIV", listOf("Cote d'Ivoire")),
        Entry("Ghana", "Ghana", "GHA"),
        Entry("Sudáfrica", "South Africa", "RSA", listOf("Sudafrica")),
        Entry("Mali", "Mali", "MLI"),
        Entry("Japón", "Japan", "JPN", listOf("Japon"), "827"),
        Entry("Corea del Sur", "South Korea", "KOR", listOf("Korea Republic"), "831"),
        Entry("Australia", "Australia", "AUS", listOf("Socceroos")),
        Entry("Irán", "Iran", "IRN"),
        Entry("Arabia Saudí", "Saudi Arabia", "KSA", listOf("Arabia Saudita")),
        Entry("Catar", "Qatar", "QAT", listOf("Qatar")),
        Entry("Emiratos Árabes Unidos", "United Arab Emirates", "UAE"),
        Entry("Irak", "Iraq", "IRQ"),
        Entry("Uzbekistán", "Uzbekistan", "UZB"),
        Entry("China", "China PR", "CHN", listOf("China")),
        Entry("Nueva Zelanda", "New Zealand", "NZL")
    )

    private fun norm(s: String): String =
        java.text.Normalizer.normalize(s.trim().lowercase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

    fun findByAnyName(raw: String, abbrHint: String = ""): Entry? {
        val cleaned = raw.replace(Regex("(?i)\\b(olympic|olimpic[ao]|u-?\\d+|sub-?\\d+|youth|reserves?|espoirs)\\b"), "").trim()
        val n = norm(cleaned.ifBlank { raw })
        val nAbbr = norm(abbrHint)
        if (n.isBlank() && nAbbr.isBlank()) return null
        return all.firstOrNull { entry ->
            (n.isNotBlank() && (norm(entry.esName) == n || norm(entry.enName) == n ||
                entry.aliases.any { norm(it) == n })) ||
                (nAbbr.isNotBlank() && norm(entry.abbr) == nAbbr && n.contains(norm(entry.enName).take(4)))
        } ?: all.firstOrNull { entry ->
            n.isNotBlank() && n.length >= 3 && (
                norm(entry.esName).contains(n) ||
                    norm(entry.enName).contains(n) ||
                    entry.aliases.any { norm(it).contains(n) }
                )
        }
    }

    fun englishQueriesFor(rawQuery: String): List<String> {
        val n = norm(rawQuery)
        if (n.length < 2) return emptyList()
        return all.filter { entry ->
            norm(entry.esName).contains(n) ||
                norm(entry.enName).contains(n) ||
                norm(entry.abbr) == n ||
                entry.aliases.any { norm(it).contains(n) }
        }.map { it.enName }.distinct().take(4)
    }

    fun localize(team: TeamCatalogEntry): TeamCatalogEntry {
        val matched = findByAnyName(team.name, team.abbr) ?: findByAnyName(team.shortName, team.abbr)
        val isNat = team.isNational || Competitions.NATIONAL.any { it.id == team.leagueId }
        if (matched == null) {
            return if (isNat) team.copy(isNational = true) else team
        }
        val combinedAliases = listOf(
            team.aliases,
            matched.esName,
            matched.enName,
            matched.abbr,
            matched.aliases.joinToString(" ")
        ).filter { it.isNotBlank() }.joinToString(" ")
        return team.copy(
            name = if (team.name.equals(matched.enName, ignoreCase = true) || team.name.equals(matched.esName, ignoreCase = true)) {
                matched.esName
            } else {
                team.name
            },
            shortName = matched.esName,
            abbr = team.abbr.ifBlank { matched.abbr },
            aliases = combinedAliases,
            isNational = true
        )
    }
}

data class PlayerSearchResult(
    val id: String,
    val name: String,
    val detail: String,
    val defaultLeague: String,
    val photoUrl: String = "",
    val fallbackPhotoUrl: String = "",
    val isRfef: Boolean = false
)

data class PlayerSeasonStats(
    val starts: Int? = null,
    val subs: Int? = null,
    val goalsPerMatch: Double? = null,
    val goals: Int? = null,
    val assists: Int? = null,
    val yellowCards: Int? = null,
    val redCards: Int? = null,
    val matches: Int? = null,
    val minutes: Int? = null
)

data class PlayerCareerEntry(
    val team: String,
    val startYear: String,
    val endYear: String,
    val active: Boolean,
    val apps: Int?,
    val goals: Int?,
    val assists: Int?
)

data class PlayerCareerGroup(
    val kindLabel: String,
    val entries: List<PlayerCareerEntry>
)

data class PlayerScopeOption(
    val id: String,
    val teamName: String,
    val leagueId: String,
    val leagueName: String,
    val clubId: String? = null,
    val teamLogo: String = "",
    val startYear: Int? = null,
    val endYear: Int? = null,
    val isNational: Boolean = false,
    val active: Boolean = false,
    val apps: Int? = null,
    val goals: Int? = null
)

data class PlayerProfile(
    val id: String,
    val name: String,
    val photoUrl: String,
    val clubId: String?,
    val clubName: String,
    val nationality: String,
    val age: Int?,
    val position: String,
    val activeLeagueId: String,
    val activeSeasonYear: Int,
    val availableLeagues: List<String>,
    val availableYears: List<Int>,
    val stats: PlayerSeasonStats?,
    val career: List<PlayerCareerGroup>,
    val isRfef: Boolean = false,
    val careerLoading: Boolean = false,
    val fallbackPhotoUrl: String = "",
    val activeScopeId: String = "",
    val scopeOptions: List<PlayerScopeOption> = emptyList()
)

data class SquadPlayer(
    val id: String,
    val name: String,
    val jersey: String,
    val position: String,
    val slot: String,
    val age: Int?,
    val nationality: String,
    val stats: PlayerSeasonStats,
    val isRfef: Boolean = false,
    val photoUrl: String = "",
    val fallbackPhotoUrl: String = ""
)

data class TeamDetailResult(
    val id: String,
    val name: String,
    val logo: String,
    val leagueId: String,
    val standingSummary: String,
    val events: List<MatchEvent>,
    val squad: List<SquadPlayer>,
    val isRfef: Boolean = false,
    val isNational: Boolean = false,
    val teamStats: TeamStatsSummary = TeamStatsSummary()
)

data class YouthCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val officialUrl: String,
    val clubs: List<String>
)

data class YouthClub(
    val id: String,
    val name: String,
    val city: String,
    val region: String,
    val abbr: String,
    val colorHex: Long,
    val logo: String = "",
    val categories: List<String>,
    val divisions: String
)

data class TacticalPlayerNode(
    val id: String,
    val label: String,
    val number: String,
    val xFraction: Float,
    val yFraction: Float
)

data class TacticalLineup(
    val id: Long = 0,
    val cloudDocId: String = "",
    val name: String,
    val formation: String,
    val side: String,
    val teamName: String,
    val players: List<TacticalPlayerNode>,
    val createdAt: Long = System.currentTimeMillis()
)

data class AlertLogItem(
    val id: String,
    val message: String,
    val timestampMs: Long
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val themeColor: ThemeColor = ThemeColor.CORAL_RED,
    val defaultLeagueId: String = "esp.1",
    val alertScope: AlertScope = AlertScope.FAVORITES,
    val userName: String = "Aficionado",
    val userHandle: String = "@fgfootball",
    val avatarUri: String = "",
    val newsLanguage: String = "es"
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
