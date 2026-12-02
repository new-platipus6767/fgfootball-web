FGFootBall · Versión Web convertida directamente del código fuente de la APK/AAB Android
===================================================================================

Esta carpeta (`fgfootball-apk-web/`) contiene la conversión completa a lenguajes web estándar (HTML, CSS y JavaScript) de la aplicación Android FGFootBall actual:
- `AuthScreen.kt` + Modo Desarrollador (código `4526` para entrar sin iniciar sesión)
- `NationalTeamsScreen.kt` (Selecciones: Mundial FIFA, Nations League, Clasif. Mundial, Eurocopa, Copa América y Amistosos)
- `HomeScreen.kt`, `ResultsScreen.kt`, `StandingsAndRfefScreen.kt` (LaLiga, 1ª RFEF, 2ª RFEF, Copas)
- `StatsNewsTransfersScreen.kt`, `SearchAndPlayerScreen.kt`, `FavoritesAndYouthScreen.kt`
- `PlusScreen.kt` (Pizarra táctica arrastrable, Stats avanzadas, Comparador de jugadores, Históricas)
- `AccountSettingsScreen.kt` (Tema Oscuro/Claro/Sistema, Liga inicial, Alertas y Buzón)
- `MatchAndTeamSheets.kt` (Modales completos de Partido, Club/Selección y Ficha de Jugador con datos reales de ESPN, FotMob, TheSportsDB y Wikipedia/Wikidata)

Cómo ejecutarla en local (Windows / Mac / Linux):
1. Abre PowerShell o Terminal dentro de esta carpeta (`fgfootball-apk-web`).
2. Ejecuta:
   npx serve .
3. Abre en tu navegador la URL que aparece (normalmente http://localhost:3000).
   Nota: es necesario abrirla mediante `npx serve .` (o cualquier servidor web) para que carguen los JSON de `data/` (no abrir `index.html` con doble clic `file://`).
