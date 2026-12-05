window.FF = window.FF || {};

(function (FF) {
  FF.MainDockTab = [
    { route: 'home', label: 'Inicio', icon: 'home' },
    { route: 'search', label: 'Buscar', icon: 'search' },
    { route: 'ai', label: 'IA', icon: 'smart_toy' },
    { route: 'favorites', label: 'Favoritos', icon: 'favorite' },
    { route: 'account', label: 'Cuenta', icon: 'person' },
    { route: 'plus', label: 'Plus', icon: 'auto_awesome' }
  ];

  FF.ThemeColor = [
    { id: 'CORAL_RED', label: 'Rojo Coral', darkHex: '#FF4D2E', lightHex: '#E63B1C' },
    { id: 'CRIMSON', label: 'Rojo Intenso', darkHex: '#EF233C', lightHex: '#D90429' },
    { id: 'ROYAL_BLUE', label: 'Azul Real', darkHex: '#4D8DFF', lightHex: '#2364DB' },
    { id: 'EMERALD', label: 'Verde Césped', darkHex: '#22C55E', lightHex: '#15803D' },
    { id: 'GOLD', label: 'Oro Campeón', darkHex: '#FFB703', lightHex: '#B45309' },
    { id: 'VIOLET', label: 'Morado Real', darkHex: '#A855F7', lightHex: '#7E22CE' }
  ];

  FF.HomeSection = [
    { id: 'INICIO', label: 'Inicio', icon: 'home' },
    { id: 'RESULTADOS', label: 'Resultados', icon: 'calendar_month' },
    { id: 'CLASIFICACION', label: 'Clasificación', icon: 'table_chart' },
    { id: 'SELECCIONES', label: 'Selecciones', icon: 'public' },
    { id: 'ESTADISTICAS', label: 'Estadísticas', icon: 'bar_chart' },
    { id: 'NOTICIAS', label: 'Noticias', icon: 'newspaper' },
    { id: 'FICHAJES', label: 'Fichajes', icon: 'swap_horiz' },
    { id: 'FUTBOL_BASE', label: 'Fútbol Base', icon: 'school' }
  ];

  FF.PlusSection = [
    { id: 'PIZARRA', label: 'Pizarra táctica' },
    { id: 'AVANZADAS', label: 'Stats avanzadas' },
    { id: 'COMPARADOR', label: 'Comparador' },
    { id: 'HISTORICAS', label: 'Históricas' }
  ];

  FF.ResultsFilter = [
    { id: 'ALL', label: 'Todos' },
    { id: 'LIVE', label: 'En directo' },
    { id: 'POST', label: 'Finalizados' },
    { id: 'PRE', label: 'Próximos' },
    { id: 'FAVORITES', label: 'Mis equipos' }
  ];

  const espnLeagueLogo = (id) => `https://a.espncdn.com/i/leaguelogos/soccer/500/${id}.png`;
  const fotmobLeagueLogo = (id) => `https://images.fotmob.com/image_resources/logo/leaguelogo/${id}.png`;

  const COMPETITIONS = [
    {
      id: 'esp.1',
      name: 'LaLiga EA Sports',
      shortName: 'LaLiga EA Sports',
      code: 'LL',
      logoUrl: espnLeagueLogo('esp.1'),
      fallbackLogoUrl: fotmobLeagueLogo(87)
    },
    {
      id: 'esp.2',
      name: 'LaLiga Hypermotion',
      shortName: 'LaLiga Hypermotion',
      code: 'L2',
      logoUrl: espnLeagueLogo('esp.2'),
      fallbackLogoUrl: fotmobLeagueLogo(140),
      parentId: 'esp.1'
    },
    {
      id: 'rfef.1',
      name: '1ª RFEF · Primera Federación',
      shortName: '1ª RFEF',
      code: '1R',
      isRfef: true,
      rfefGroups: [1, 2],
      officialUrl: 'https://rfef.es/es/competiciones/primera-federacion',
      logoUrl: fotmobLeagueLogo(8968),
      fallbackLogoUrl: fotmobLeagueLogo(87),
      parentId: 'esp.1'
    },
    {
      id: 'rfef.2',
      name: '2ª RFEF · Segunda Federación',
      shortName: '2ª RFEF',
      code: '2R',
      isRfef: true,
      rfefGroups: [1, 2, 3, 4, 5],
      officialUrl: 'https://rfef.es/es/competiciones/segunda-federacion',
      logoUrl: fotmobLeagueLogo(9138),
      fallbackLogoUrl: fotmobLeagueLogo(10048),
      parentId: 'esp.1'
    },
    { id: 'esp.copa_del_rey', name: 'Copa del Rey', shortName: 'Copa del Rey', code: 'CR', isCup: true, logoUrl: espnLeagueLogo('esp.copa_del_rey'), fallbackLogoUrl: fotmobLeagueLogo(138) },
    { id: 'esp.w.1', name: 'Liga F', shortName: 'Liga F', code: 'LF', logoUrl: espnLeagueLogo('esp.w.1'), fallbackLogoUrl: fotmobLeagueLogo(9490) },
    { id: 'eng.1', name: 'Premier League', shortName: 'Premier League', code: 'PL', logoUrl: espnLeagueLogo('eng.1'), fallbackLogoUrl: fotmobLeagueLogo(47) },
    { id: 'ger.1', name: 'Bundesliga', shortName: 'Bundesliga', code: 'BL', logoUrl: espnLeagueLogo('ger.1'), fallbackLogoUrl: fotmobLeagueLogo(54) },
    { id: 'ita.1', name: 'Serie A', shortName: 'Serie A', code: 'SA', darkBadge: true, logoUrl: espnLeagueLogo('ita.1'), fallbackLogoUrl: fotmobLeagueLogo(55) },
    { id: 'fra.1', name: 'Ligue 1', shortName: 'Ligue 1', code: 'L1', darkBadge: true, logoUrl: espnLeagueLogo('fra.1'), fallbackLogoUrl: fotmobLeagueLogo(53) },
    { id: 'uefa.champions', name: 'Champions League', shortName: 'Champions League', code: 'CL', darkBadge: true, logoUrl: espnLeagueLogo('uefa.champions'), fallbackLogoUrl: fotmobLeagueLogo(42) },
    { id: 'uefa.europa', name: 'Europa League', shortName: 'Europa League', code: 'EL', darkBadge: true, logoUrl: espnLeagueLogo('uefa.europa'), fallbackLogoUrl: fotmobLeagueLogo(73) },
    { id: 'fifa.world', name: 'Mundial FIFA', shortName: 'Mundial FIFA', code: 'WC', isCup: true, isNational: true, darkBadge: true, logoUrl: espnLeagueLogo('fifa.world'), fallbackLogoUrl: fotmobLeagueLogo(77) },
    { id: 'uefa.nations', name: 'UEFA Nations League', shortName: 'Nations League', code: 'NL', isNational: true, darkBadge: true, logoUrl: espnLeagueLogo('uefa.nations'), fallbackLogoUrl: fotmobLeagueLogo(9806) },
    { id: 'fifa.worldq.uefa', name: 'Clasificación Mundial (UEFA)', shortName: 'Clasif. Mundial', code: 'CM', isNational: true, darkBadge: true, logoUrl: espnLeagueLogo('fifa.worldq.uefa'), fallbackLogoUrl: fotmobLeagueLogo(77) },
    { id: 'uefa.euro', name: 'Eurocopa UEFA', shortName: 'Eurocopa', code: 'EU', isCup: true, isNational: true, darkBadge: true, logoUrl: espnLeagueLogo('uefa.euro'), fallbackLogoUrl: fotmobLeagueLogo(50) },
    { id: 'conmebol.america', name: 'Copa América', shortName: 'Copa América', code: 'CA', isCup: true, isNational: true, logoUrl: espnLeagueLogo('conmebol.america'), fallbackLogoUrl: fotmobLeagueLogo(44) },
    { id: 'fifa.friendly', name: 'Amistosos Internacionales', shortName: 'Amistosos Sel.', code: 'AM', isCup: true, isNational: true, darkBadge: true, logoUrl: espnLeagueLogo('fifa.friendly'), fallbackLogoUrl: fotmobLeagueLogo(77) }
  ];

  const byId = Object.fromEntries(COMPETITIONS.map((c) => [c.id, c]));

  FF.Competitions = {
    ALL: COMPETITIONS,
    NATIONAL: COMPETITIONS.filter((c) => c.isNational),
    SELECTABLE: COMPETITIONS.filter((c) => !c.parentId),
    SPANISH_LEAGUE_IDS: ['esp.1', 'esp.2', 'rfef.1', 'rfef.2'],
    byId,
    childrenOf(parentId) {
      return COMPETITIONS.filter((c) => c.parentId === parentId);
    },
    normalizeSelectableId(id) {
      const c = byId[id] || COMPETITIONS[0];
      return c.parentId || c.id;
    },
    get(id) {
      return byId[id] || COMPETITIONS[0];
    }
  };

  FF.YOUTH_CATEGORY_FILTERS = [
    { id: 'ALL', label: 'Todas' },
    { id: 'Juvenil', label: 'Juvenil' },
    { id: 'Cadete', label: 'Cadete' },
    { id: 'Infantil', label: 'Infantil' },
    { id: 'Alevín', label: 'Alevín' },
    { id: 'Benjamín', label: 'Benjamín' },
    { id: 'Prebenjamín', label: 'Prebenjamín' },
    { id: 'Femenino', label: 'Femenino' }
  ];

  FF.YOUTH_REGION_FILTERS = [
    { id: 'ALL', label: 'Toda CyL' },
    { id: 'Valladolid', label: 'Valladolid' },
    { id: 'Castilla y León', label: 'Regional CyL' }
  ];

  const espnLogo = (id) => `https://a.espncdn.com/i/teamlogos/soccer/500/${id}.png`;

  FF.YOUTH_CLUBS = [
    { id: 'youth-rvalladolid', name: 'Real Valladolid CF Cantera', city: 'Valladolid', region: 'Valladolid', abbr: 'RVC', color: '#6E2B8B', logo: espnLogo('95'), categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín', 'Femenino'], divisions: 'División de Honor Juvenil · Liga Nacional · Regional Cadete/Infantil · F7 Provincial' },
    { id: 'youth-udsur', name: 'UD Sur', city: 'Valladolid', region: 'Valladolid', abbr: 'UDS', color: '#D32F2F', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: 'Liga Nacional Juvenil · 1ª Regional Cadete/Infantil · Provincial Valladolid' },
    { id: 'youth-parquesol', name: 'CD Parquesol', city: 'Valladolid', region: 'Valladolid', abbr: 'CDP', color: '#E65100', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín', 'Femenino'], divisions: 'Liga Nacional Juvenil · Regional Cadete/Infantil · Liga Gonalpi Femenino' },
    { id: 'youth-arces', name: 'CD Arces', city: 'Valladolid', region: 'Valladolid', abbr: 'ARC', color: '#1565C0', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: '1ª y 2ª División Provincial Valladolid RFCyLF' },
    { id: 'youth-victoria', name: 'Victoria CF', city: 'Valladolid', region: 'Valladolid', abbr: 'VIC', color: '#2E7D32', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: 'Regional y 1ª División Provincial Valladolid' },
    { id: 'youth-laguna', name: 'CD Laguna', city: 'Laguna de Duero', region: 'Valladolid', abbr: 'LAG', color: '#0277BD', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: '1ª Regional y Provincial Valladolid RFCyLF' },
    { id: 'youth-simancas', name: 'CD Villa de Simancas', city: 'Simancas', region: 'Valladolid', abbr: 'SIM', color: '#C62828', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín', 'Femenino'], divisions: '1ª Regional Cadete/Infantil · F7 Valladolid · Femenino Regional' },
    { id: 'youth-betis', name: 'CD Betis CF', city: 'Valladolid', region: 'Valladolid', abbr: 'BET', color: '#1B5E20', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: '1ª y 2ª Provincial Valladolid RFCyLF' },
    { id: 'youth-sanagustin', name: 'CD San Agustín', city: 'Valladolid', region: 'Valladolid', abbr: 'SAG', color: '#00838F', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: '1ª y 2ª División Provincial Valladolid' },
    { id: 'youth-rondilla', name: 'CD Juventud Rondilla', city: 'Valladolid', region: 'Valladolid', abbr: 'JRO', color: '#AD1457', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: 'Provincial Fútbol 11 y Fútbol 7 Valladolid' },
    { id: 'youth-donbosco', name: 'CD Don Bosco', city: 'Valladolid', region: 'Valladolid', abbr: 'DBO', color: '#283593', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: '1ª y 2ª Provincial Valladolid RFCyLF' },
    { id: 'youth-boecillo', name: 'CD Boecillo', city: 'Boecillo', region: 'Valladolid', abbr: 'BOE', color: '#558B2F', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: 'Provincial Valladolid Fútbol 11 y F7' },
    { id: 'youth-iscar', name: 'CD Íscar', city: 'Íscar', region: 'Valladolid', abbr: 'ISC', color: '#B71C1C', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín'], divisions: 'Provincial Valladolid Zona Sur' },
    { id: 'youth-cisterniga', name: 'CD La Cistérniga', city: 'La Cistérniga', region: 'Valladolid', abbr: 'CIS', color: '#EF6C00', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: '1ª y 2ª Provincial Valladolid RFCyLF' },
    { id: 'youth-zaratan', name: 'CD Zaratán Sport', city: 'Zaratán', region: 'Valladolid', abbr: 'ZAR', color: '#6A1B9A', logo: '', categories: ['Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: 'Fútbol Base Provincial Valladolid' },
    { id: 'youth-arroyo', name: 'CD Arroyo Pisuerga', city: 'Arroyo de la Encomienda', region: 'Valladolid', abbr: 'ARP', color: '#00695C', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: 'Provincial Valladolid F11 y F7' },
    { id: 'youth-unionarroyo', name: 'CD Unión Arroyo', city: 'Arroyo de la Encomienda', region: 'Valladolid', abbr: 'UAR', color: '#1E88E5', logo: '', categories: ['Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: 'Fútbol Base Provincial Valladolid' },
    { id: 'youth-tudela', name: 'CDF Tudela', city: 'Tudela de Duero', region: 'Valladolid', abbr: 'TUD', color: '#D84315', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín'], divisions: 'Provincial Valladolid F11 y F7' },
    { id: 'youth-mojados', name: 'CD Mojados', city: 'Mojados', region: 'Valladolid', abbr: 'MOJ', color: '#F9A825', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín'], divisions: '1ª Provincial y Fútbol 7 Valladolid' },
    { id: 'youth-tordesillas', name: 'CD Atlético Tordesillas Base', city: 'Tordesillas', region: 'Valladolid', abbr: 'TOR', color: '#880E4F', logo: espnLogo('131465'), categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín'], divisions: 'Regional Juvenil y Provincial Valladolid' },
    { id: 'youth-pincia', name: 'CD Atlético Pincia', city: 'Valladolid', region: 'Valladolid', abbr: 'PIN', color: '#4527A0', logo: '', categories: ['Alevín', 'Benjamín', 'Prebenjamín'], divisions: 'Fútbol 7 Formativo Valladolid' },
    { id: 'youth-sanpio', name: 'CD San Pío X', city: 'Valladolid', region: 'Valladolid', abbr: 'SPX', color: '#C2185B', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Femenino'], divisions: 'Provincial Valladolid y Femenino Base' },
    { id: 'youth-rayovall', name: 'CD Rayo Vallisoletano', city: 'Valladolid', region: 'Valladolid', abbr: 'RYV', color: '#E53935', logo: '', categories: ['Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: '2ª y 3ª Provincial Valladolid' },
    { id: 'youth-sanviator', name: 'CD San Viator', city: 'Valladolid', region: 'Valladolid', abbr: 'SVI', color: '#1976D2', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín'], divisions: 'Provincial Valladolid F11 y F7' },
    { id: 'youth-medinense', name: 'CD Gimnástica Medinense', city: 'Medina del Campo', region: 'Valladolid', abbr: 'MED', color: '#B71C1C', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín'], divisions: 'Provincial Valladolid Zona Medina' },
    { id: 'youth-cigales', name: 'CD Cigales', city: 'Cigales', region: 'Valladolid', abbr: 'CIG', color: '#7B1FA2', logo: '', categories: ['Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: 'Provincial Valladolid F7 y F11' },
    { id: 'youth-renedo', name: 'CD Renedo de Esgueva', city: 'Renedo de Esgueva', region: 'Valladolid', abbr: 'REN', color: '#00796B', logo: '', categories: ['Cadete', 'Infantil', 'Alevín', 'Benjamín'], divisions: 'Provincial Valladolid RFCyLF' },
    { id: 'youth-santovenia', name: 'CD Santovenia', city: 'Santovenia de Pisuerga', region: 'Valladolid', abbr: 'SAN', color: '#303F9F', logo: '', categories: ['Infantil', 'Alevín', 'Benjamín', 'Prebenjamín'], divisions: 'Fútbol Base Valladolid' },
    { id: 'youth-viana', name: 'CD Viana de Cega', city: 'Viana de Cega', region: 'Valladolid', abbr: 'VIA', color: '#388E3C', logo: '', categories: ['Alevín', 'Benjamín', 'Prebenjamín'], divisions: 'Fútbol 7 Valladolid' },
    { id: 'youth-penafiel', name: 'CD Peñafiel', city: 'Peñafiel', region: 'Valladolid', abbr: 'PEÑ', color: '#5D4037', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín'], divisions: 'Provincial Valladolid Ribera del Duero' },
    { id: 'youth-burgos', name: 'Burgos CF Cantera', city: 'Burgos', region: 'Castilla y León', abbr: 'BCF', color: '#212121', logo: espnLogo('12597'), categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Femenino'], divisions: 'División de Honor / Liga Nacional Juvenil · Regional CyL' },
    { id: 'youth-riovena', name: 'CD Río Vena', city: 'Burgos', region: 'Castilla y León', abbr: 'RVE', color: '#0097A7', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín'], divisions: '1ª Regional Cadete/Infantil · Liga Recoletas' },
    { id: 'youth-mirandes', name: 'CD Mirandés Cantera', city: 'Miranda de Ebro', region: 'Castilla y León', abbr: 'MIR', color: '#C62828', logo: espnLogo('4515'), categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín'], divisions: 'Liga Nacional Juvenil · Regional CyL' },
    { id: 'youth-cultural', name: 'Cultural Leonesa Cantera', city: 'León', region: 'Castilla y León', abbr: 'CUL', color: '#37474F', logo: espnLogo('10629'), categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín', 'Femenino'], divisions: 'Liga Nacional Juvenil · 1ª Regional CyL' },
    { id: 'youth-ponfe', name: 'SD Ponferradina Cantera', city: 'Ponferrada', region: 'Castilla y León', abbr: 'SDP', color: '#1565C0', logo: espnLogo('5463'), categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín'], divisions: 'Liga Nacional Juvenil · Regional CyL' },
    { id: 'youth-unionistas', name: 'Unionistas de Salamanca Base', city: 'Salamanca', region: 'Castilla y León', abbr: 'UNI', color: '#263238', logo: espnLogo('19294'), categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín'], divisions: 'División de Honor / Liga Nacional · 1ª Regional CyL' },
    { id: 'youth-salamancauds', name: 'Salamanca CF UDS Base', city: 'Salamanca', region: 'Castilla y León', abbr: 'SUD', color: '#424242', logo: espnLogo('22440'), categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Femenino'], divisions: 'Liga Nacional Juvenil · Regional CyL · Liga Gonalpi' },
    { id: 'youth-numancia', name: 'CD Numancia Cantera', city: 'Soria', region: 'Castilla y León', abbr: 'NUM', color: '#B71C1C', logo: espnLogo('100'), categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín'], divisions: 'Liga Nacional Juvenil · 1ª Regional CyL' },
    { id: 'youth-segoviana', name: 'Gimnástica Segoviana Base', city: 'Segovia', region: 'Castilla y León', abbr: 'GSC', color: '#0D47A1', logo: espnLogo('6825'), categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín'], divisions: 'Liga Nacional Juvenil · Regional CyL' },
    { id: 'youth-zamora', name: 'Zamora CF Cantera', city: 'Zamora', region: 'Castilla y León', abbr: 'ZAM', color: '#B71C1C', logo: espnLogo('17565'), categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín'], divisions: 'Regional Juvenil · 1ª Regional CyL' },
    { id: 'youth-avila', name: 'Real Ávila CF Base', city: 'Ávila', region: 'Castilla y León', abbr: 'AVI', color: '#AD1457', logo: espnLogo('22439'), categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín'], divisions: 'Regional CyL y Provincial Ávila' },
    { id: 'youth-palencia', name: 'CD Palencia Cristo At. Base', city: 'Palencia', region: 'Castilla y León', abbr: 'PCA', color: '#4A148C', logo: '', categories: ['Juvenil', 'Cadete', 'Infantil', 'Alevín', 'Benjamín'], divisions: 'Regional CyL y Provincial Palencia' }
  ];

  FF.YOUTH_CATEGORIES = [
    {
      id: 'cadete',
      title: 'Cadete Regional · Valladolid',
      subtitle: '1ª y 2ª División Provincial y Regional RFCyLF',
      officialUrl: 'https://www.fcylf.es/competiciones',
      clubs: ['Real Valladolid CF Cantera', 'UD Sur', 'CD Parquesol', 'CD Arces', 'Victoria CF', 'CD Laguna', 'CD Villa de Simancas', 'CD Betis CF']
    }
  ];

  FF.formationPreset = function (formation) {
    if (formation === '4-4-2') {
      return [
        { id: '1', label: 'POR', number: '1', xFraction: 0.50, yFraction: 0.88 },
        { id: '2', label: 'LD', number: '2', xFraction: 0.84, yFraction: 0.70 },
        { id: '3', label: 'DFC', number: '4', xFraction: 0.62, yFraction: 0.72 },
        { id: '4', label: 'DFC', number: '5', xFraction: 0.38, yFraction: 0.72 },
        { id: '5', label: 'LI', number: '3', xFraction: 0.16, yFraction: 0.70 },
        { id: '6', label: 'MD', number: '7', xFraction: 0.84, yFraction: 0.48 },
        { id: '7', label: 'MC', number: '8', xFraction: 0.62, yFraction: 0.50 },
        { id: '8', label: 'MC', number: '6', xFraction: 0.38, yFraction: 0.50 },
        { id: '9', label: 'MI', number: '11', xFraction: 0.16, yFraction: 0.48 },
        { id: '10', label: 'DC', number: '9', xFraction: 0.62, yFraction: 0.22 },
        { id: '11', label: 'DC', number: '10', xFraction: 0.38, yFraction: 0.22 }
      ];
    }
    if (formation === '4-2-3-1') {
      return [
        { id: '1', label: 'POR', number: '1', xFraction: 0.50, yFraction: 0.88 },
        { id: '2', label: 'LD', number: '2', xFraction: 0.84, yFraction: 0.72 },
        { id: '3', label: 'DFC', number: '4', xFraction: 0.62, yFraction: 0.74 },
        { id: '4', label: 'DFC', number: '5', xFraction: 0.38, yFraction: 0.74 },
        { id: '5', label: 'LI', number: '3', xFraction: 0.16, yFraction: 0.72 },
        { id: '6', label: 'MCD', number: '6', xFraction: 0.38, yFraction: 0.56 },
        { id: '7', label: 'MCD', number: '8', xFraction: 0.62, yFraction: 0.56 },
        { id: '8', label: 'ED', number: '7', xFraction: 0.82, yFraction: 0.38 },
        { id: '9', label: 'MCO', number: '10', xFraction: 0.50, yFraction: 0.36 },
        { id: '10', label: 'EI', number: '11', xFraction: 0.18, yFraction: 0.38 },
        { id: '11', label: 'DC', number: '9', xFraction: 0.50, yFraction: 0.17 }
      ];
    }
    if (formation === '3-5-2') {
      return [
        { id: '1', label: 'POR', number: '1', xFraction: 0.50, yFraction: 0.88 },
        { id: '2', label: 'DFC', number: '4', xFraction: 0.74, yFraction: 0.72 },
        { id: '3', label: 'DFC', number: '5', xFraction: 0.50, yFraction: 0.74 },
        { id: '4', label: 'DFC', number: '3', xFraction: 0.26, yFraction: 0.72 },
        { id: '5', label: 'CAD', number: '2', xFraction: 0.86, yFraction: 0.50 },
        { id: '6', label: 'MC', number: '8', xFraction: 0.66, yFraction: 0.52 },
        { id: '7', label: 'MCD', number: '6', xFraction: 0.50, yFraction: 0.56 },
        { id: '8', label: 'MC', number: '10', xFraction: 0.34, yFraction: 0.52 },
        { id: '9', label: 'CAI', number: '11', xFraction: 0.14, yFraction: 0.50 },
        { id: '10', label: 'DC', number: '9', xFraction: 0.62, yFraction: 0.22 },
        { id: '11', label: 'DC', number: '7', xFraction: 0.38, yFraction: 0.22 }
      ];
    }
    return [
      { id: '1', label: 'POR', number: '1', xFraction: 0.50, yFraction: 0.88 },
      { id: '2', label: 'LD', number: '2', xFraction: 0.84, yFraction: 0.70 },
      { id: '3', label: 'DFC', number: '4', xFraction: 0.62, yFraction: 0.73 },
      { id: '4', label: 'DFC', number: '5', xFraction: 0.38, yFraction: 0.73 },
      { id: '5', label: 'LI', number: '3', xFraction: 0.16, yFraction: 0.70 },
      { id: '6', label: 'MC', number: '8', xFraction: 0.70, yFraction: 0.48 },
      { id: '7', label: 'MCD', number: '6', xFraction: 0.50, yFraction: 0.54 },
      { id: '8', label: 'MC', number: '10', xFraction: 0.30, yFraction: 0.48 },
      { id: '9', label: 'ED', number: '7', xFraction: 0.80, yFraction: 0.23 },
      { id: '10', label: 'DC', number: '9', xFraction: 0.50, yFraction: 0.17 },
      { id: '11', label: 'EI', number: '11', xFraction: 0.20, yFraction: 0.23 }
    ];
  };

  FF.Format = {
    esc(str) {
      return String(str == null ? '' : str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
    },
    ymd(date) {
      const d = date instanceof Date ? date : new Date(date);
      const y = d.getFullYear();
      const m = String(d.getMonth() + 1).padStart(2, '0');
      const day = String(d.getDate()).padStart(2, '0');
      return `${y}${m}${day}`;
    },
    ymdFromIsoInput(val) {
      return String(val || '').replace(/-/g, '');
    },
    isoInputFromYmd(ymd) {
      if (!ymd || ymd.length !== 8) return '';
      return `${ymd.slice(0, 4)}-${ymd.slice(4, 6)}-${ymd.slice(6, 8)}`;
    },
    formatShortDay(ymd) {
      if (!ymd || ymd.length !== 8) return ymd || '';
      const d = new Date(Number(ymd.slice(0, 4)), Number(ymd.slice(4, 6)) - 1, Number(ymd.slice(6, 8)));
      return d.toLocaleDateString('es-ES', { weekday: 'short', day: 'numeric', month: 'short' }).replace(/\./g, '');
    },
    formatMatchTopLabel(ev) {
      if (ev.state === 'LIVE') {
        return ev.clock ? `EN DIRECTO · ${ev.clock}` : 'EN DIRECTO';
      }
      if (!ev.epochMs) return String(ev.statusDetail || '').toUpperCase();
      const d = new Date(ev.epochMs);
      return d.toLocaleString('es-ES', {
        weekday: 'short',
        day: 'numeric',
        month: 'short',
        hour: '2-digit',
        minute: '2-digit'
      }).toUpperCase().replace(/\./g, '');
    },
    formatFullDate(epochMs) {
      if (!epochMs) return '';
      const s = new Date(epochMs).toLocaleString('es-ES', {
        weekday: 'long',
        day: 'numeric',
        month: 'long',
        hour: '2-digit',
        minute: '2-digit'
      });
      return s.charAt(0).toUpperCase() + s.slice(1);
    },
    formatRelativeDate(iso) {
      if (!iso) return '';
      const t = Date.parse(iso);
      if (Number.isNaN(t)) return String(iso).slice(0, 10);
      return new Date(t).toLocaleDateString('es-ES', { day: 'numeric', month: 'short', year: 'numeric' });
    },
    formatNumber(v) {
      return v == null || Number.isNaN(v) ? '—' : String(v);
    },
    formatDecimal(v) {
      return v == null || Number.isNaN(v) ? '—' : Number(v).toFixed(2).replace('.', ',');
    }
  };
})(window.FF);
