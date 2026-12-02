window.FF = window.FF || {};

(function (FF) {
  const WEB = 'https://site.web.api.espn.com/apis';
  const CORE = 'https://sports.core.api.espn.com/v2/sports/soccer/leagues';

  const POSITIONS_ES = {
    G: 'Portero',
    GK: 'Portero',
    D: 'Defensa',
    M: 'Centrocampista',
    F: 'Delantero'
  };

  const EXTRA_LEAGUES = {
    'usa.1': 'MLS',
    'fifa.world': 'FIFA World Cup',
    'uefa.nations': 'UEFA Nations League',
    'uefa.euro': 'UEFA Euro',
    'ned.1': 'Eredivisie',
    'por.1': 'Liga Portugal',
    'ksa.1': 'Saudi Pro League',
    'arg.1': 'Liga Profesional Argentina',
    'bra.1': 'Brasileirão',
    'mex.1': 'Liga MX',
    'tur.1': 'Süper Lig',
    'bel.1': 'Pro League',
    'sco.1': 'Scottish Premiership',
    'eng.w.1': 'Women’s Super League',
    'esp.super_cup': 'Supercopa de España',
    'eng.fa': 'FA Cup',
    'eng.league_cup': 'Carabao Cup'
  };

  const jsonCache = new Map();

  async function fetchJson(url, ttlMs = 60000) {
    const now = Date.now();
    const hit = jsonCache.get(url);
    if (hit && hit.expiresAt > now) return hit.data;
    try {
      const resp = await fetch(url);
      if (!resp.ok) return null;
      const data = await resp.json();
      if (jsonCache.size > 220) jsonCache.clear();
      jsonCache.set(url, { expiresAt: now + ttlMs, data });
      return data;
    } catch {
      return null;
    }
  }

  function normalizeHttps(raw) {
    const s = String(raw || '').trim();
    if (!s) return '';
    if (s.startsWith('//')) return `https:${s}`;
    if (s.startsWith('http://')) return `https://${s.slice(7)}`;
    return s;
  }

  function espnPlayerPhoto(id) {
    return /^\d+$/.test(String(id || ''))
      ? `https://a.espncdn.com/i/headshots/soccer/players/full/${id}.png`
      : '';
  }

  function extractTeamLogo(team) {
    if (!team) return '';
    const direct = normalizeHttps(team.logo);
    if (direct.startsWith('https://')) return direct;
    const href = normalizeHttps(team.logos?.[0]?.href || '');
    if (href.startsWith('https://')) return href;
    const id = String(team.id || '');
    return /^\d+$/.test(id) ? `https://a.espncdn.com/i/teamlogos/soccer/500/${id}.png` : '';
  }

  function translateStatLabel(raw) {
    const l = String(raw || '').toLowerCase();
    if (l === 'possession' || l === 'possession %') return 'Posesión (%)';
    if (l === 'shots' || l === 'total shots') return 'Tiros totales';
    if (l === 'shots on target') return 'Tiros a puerta';
    if (l === 'fouls committed' || l === 'fouls') return 'Faltas';
    if (l === 'yellow cards') return 'Tarjetas amarillas';
    if (l === 'red cards') return 'Tarjetas rojas';
    if (l === 'offsides') return 'Fueras de juego';
    if (l === 'won corners' || l === 'corners') return 'Córneres';
    if (l === 'saves') return 'Paradas';
    return raw || '';
  }

  function classifyZone(desc, color) {
    const d = String(desc || '').toLowerCase();
    const c = String(color || '').toLowerCase();
    if (d.includes('releg') || d.includes('descenso') || c.includes('ff0000') || c.includes('d00')) return 'RELEGATION';
    if (d.includes('champions') || d.includes('promotion') || d.includes('ascenso')) return 'PROMOTION_OR_UCL';
    if (d.includes('europa') || d.includes('playoff') || d.includes('promoción')) return 'PLAYOFF_OR_UEL';
    if (d.includes('conference')) return 'CONFERENCE';
    return 'NONE';
  }

  function normCompetitor(c) {
    const team = c.team || {};
    const scoreRaw = c.score;
    const scoreStr = scoreRaw && typeof scoreRaw === 'object' ? (scoreRaw.displayValue || '') : (scoreRaw == null ? '' : String(scoreRaw));
    const stats = {};
    (c.statistics || []).forEach((s) => {
      if (s && s.name) stats[s.name] = s.displayValue || '';
    });
    return {
      id: String(team.id || ''),
      name: team.displayName || team.name || '',
      shortName: team.shortDisplayName || team.abbreviation || team.displayName || '',
      abbr: team.abbreviation || '',
      logo: extractTeamLogo(team),
      score: scoreStr,
      winner: Boolean(c.winner),
      homeAway: c.homeAway || '',
      form: c.form || '',
      record: c.records?.[0]?.summary || '',
      stats
    };
  }

  function normEvent(e, leagueId, leagueName) {
    if (!e) return null;
    const comp = e.competitions?.[0];
    const competitors = comp?.competitors;
    if (!comp || !competitors || competitors.length < 2) return null;
    const homeObj = competitors.find((c) => c.homeAway === 'home') || competitors[0];
    const awayObj = competitors.find((c) => c.homeAway === 'away') || competitors[1];
    const status = e.status || comp.status;
    const stType = status?.type;
    if (!stType) return null;
    const rawState = stType.state;
    const state = rawState === 'in' ? 'LIVE' : rawState === 'post' ? 'POST' : rawState === 'pre' ? 'PRE' : 'UNKNOWN';
    const details = (comp.details || []).map((d) => ({
      type: d.type?.text || '',
      clock: d.clock?.displayValue || '',
      teamId: String(d.team?.id || ''),
      scoring: Boolean(d.scoringPlay),
      players: (d.athletesInvolved || []).map((a) => a.displayName).filter(Boolean),
      text: ''
    }));
    const note = (comp.notes || []).map((n) => n.headline || n.text).filter(Boolean).join(' · ');
    const broadcast = (comp.broadcasts || []).flatMap((b) => b.names || []).filter(Boolean).join(', ');
    const dateIso = e.date || '';
    const epochMs = Date.parse(dateIso) || 0;
    return {
      id: String(e.id || ''),
      leagueId,
      leagueName,
      dateIso,
      epochMs,
      state,
      statusDetail: stType.shortDetail || stType.detail || '',
      clock: status.displayClock || '',
      venue: comp.venue?.fullName || '',
      city: comp.venue?.address?.city || '',
      broadcast,
      round: e.season?.slug || '',
      note,
      home: normCompetitor(homeObj),
      away: normCompetitor(awayObj),
      details,
      isRfef: false
    };
  }

  function findStandingsGroup(root) {
    if (!root) return null;
    if (root.standings?.entries?.length) return root;
    for (const ch of root.children || []) {
      const hit = findStandingsGroup(ch);
      if (hit) return hit;
    }
    return null;
  }

  function parseSplitsStats(splits) {
    const cats = splits?.categories;
    if (!cats) return null;
    const map = {};
    for (const cat of cats) {
      for (const s of cat.stats || []) {
        if (s && s.name && typeof s.value === 'number' && !Number.isNaN(s.value)) {
          map[s.name] = s.value;
        }
      }
    }
    if (!Object.keys(map).length) return null;
    const goals = map.totalGoals != null ? Math.round(map.totalGoals) : null;
    const matches = map.appearances != null ? Math.round(map.appearances) : null;
    return {
      starts: map.starts != null ? Math.round(map.starts) : null,
      subs: map.subIns != null ? Math.round(map.subIns) : null,
      goalsPerMatch: goals != null && matches > 0 ? goals / matches : null,
      goals,
      assists: map.goalAssists != null ? Math.round(map.goalAssists) : null,
      yellowCards: map.yellowCards != null ? Math.round(map.yellowCards) : null,
      redCards: map.redCards != null ? Math.round(map.redCards) : null,
      matches,
      minutes: map.minutes != null ? Math.round(map.minutes) : null
    };
  }

  function parseLeaderList(arr, leagueId) {
    return (arr || []).slice(0, 40).map((l) => {
      const athlete = l.athlete;
      if (!athlete?.displayName) return null;
      const team = athlete.team;
      const dv = String(l.displayValue || '');
      const gm = dv.match(/(?:Goals|Assists):\s*(\d+)/i);
      const pm = dv.match(/Matches:\s*(\d+)/i);
      const aid = String(athlete.id || '');
      const fallbackPhotoUrl = espnPlayerPhoto(aid);
      const photoUrl = normalizeHttps(athlete.headshot?.href || '') || fallbackPhotoUrl;
      return {
        id: aid,
        name: athlete.displayName,
        team: team?.displayName || '',
        teamId: String(team?.id || ''),
        logo: extractTeamLogo(team),
        photoUrl,
        fallbackPhotoUrl,
        value: gm ? Number(gm[1]) : Number(l.value || 0),
        games: pm ? Number(pm[1]) : null,
        leagueId
      };
    }).filter(Boolean);
  }

  FF.EspnService = {
    clearCache() {
      jsonCache.clear();
    },
    normalizeHttps,
    espnPlayerPhoto,
    leagueDisplayName(id) {
      return FF.Competitions.byId[id]?.name || EXTRA_LEAGUES[id] || id;
    },
    async scoreboard(leagueId, dateYmd = null) {
      if (dateYmd) {
        const q = `?dates=${encodeURIComponent(dateYmd)}`;
        const json = await fetchJson(`${WEB}/site/v2/sports/soccer/${leagueId}/scoreboard${q}`, 20000);
        if (!json) return { seasonYear: null, events: [] };
        const lgObj = json.leagues?.[0];
        const leagueName = lgObj?.name || FF.Competitions.get(leagueId).name;
        const seasonYear = lgObj?.season?.year || null;
        const events = (json.events || []).map((ev) => normEvent(ev, leagueId, leagueName)).filter(Boolean);
        return { seasonYear, events };
      }

      const now = new Date();
      const end = new Date(now.getTime() + 10 * 86400000);
      const rangeQuery = `${FF.Format.ymd(now)}-${FF.Format.ymd(end)}`;
      const [baseJson, upcomingJson] = await Promise.all([
        fetchJson(`${WEB}/site/v2/sports/soccer/${leagueId}/scoreboard`, 60000),
        fetchJson(`${WEB}/site/v2/sports/soccer/${leagueId}/scoreboard?dates=${rangeQuery}`, 60000)
      ]);
      const lgObj = baseJson?.leagues?.[0] || upcomingJson?.leagues?.[0];
      const leagueName = lgObj?.name || FF.Competitions.get(leagueId).name;
      const seasonYear = lgObj?.season?.year || null;
      const merged = new Map();
      for (const root of [baseJson, upcomingJson]) {
        for (const raw of root?.events || []) {
          const ev = normEvent(raw, leagueId, leagueName);
          if (ev) merged.set(ev.id, ev);
        }
      }
      return { seasonYear, events: [...merged.values()].sort((a, b) => a.epochMs - b.epochMs) };
    },
    async seasonGames(leagueId) {
      const base = await fetchJson(`${WEB}/site/v2/sports/soccer/${leagueId}/scoreboard`, 120000);
      const season = base?.leagues?.[0]?.season;
      if (!season) return [];
      const years = [...new Set([String(season.startDate || '').slice(0, 4), String(season.endDate || '').slice(0, 4)].filter((y) => y.length === 4))];
      if (!years.length) return [];
      const startMs = Date.parse(season.startDate) || 0;
      const endMs = Date.parse(season.endDate) || 0;
      const responses = await Promise.all(years.map((y) => fetchJson(`${WEB}/site/v2/sports/soccer/${leagueId}/scoreboard?dates=${y}&limit=1000`, 600000)));
      const map = new Map();
      for (const resp of responses) {
        if (!resp) continue;
        const lgName = resp.leagues?.[0]?.name || FF.Competitions.get(leagueId).name;
        for (const obj of resp.events || []) {
          const ev = normEvent(obj, leagueId, lgName);
          if (!ev) continue;
          if (startMs && endMs && (ev.epochMs < startMs || ev.epochMs > endMs)) continue;
          map.set(ev.id, ev);
        }
      }
      return [...map.values()].sort((a, b) => a.epochMs - b.epochMs);
    },
    async matchSummary(leagueId, event) {
      const json = await fetchJson(`${WEB}/site/v2/sports/soccer/${leagueId}/summary?event=${encodeURIComponent(event.id)}`, 20000);
      if (!json) {
        return { event, venue: event.venue, attendance: 0, officials: [], stats: [], rosters: [], keyEvents: event.details || [], commentary: [] };
      }
      const homeStats = {};
      const awayStats = {};
      for (const t of json.boxscore?.teams || []) {
        const target = String(t.team?.id || '') === event.home.id ? homeStats : awayStats;
        for (const s of t.statistics || []) {
          if (s?.name) target[s.name] = [s.label || s.name, s.displayValue || '0'];
        }
      }
      const keys = [...new Set([...Object.keys(homeStats), ...Object.keys(awayStats)])];
      const stats = keys.map((key) => ({
        key,
        label: translateStatLabel(homeStats[key]?.[0] || awayStats[key]?.[0] || key),
        homeValue: homeStats[key]?.[1] || '0',
        awayValue: awayStats[key]?.[1] || '0'
      }));
      const rosters = (json.rosters || []).map((r) => ({
        teamId: String(r.team?.id || ''),
        teamName: r.team?.displayName || '',
        logo: extractTeamLogo(r.team),
        formation: r.formation || '',
        players: (r.roster || []).map((p) => {
          const a = p.athlete;
          const pname = a?.displayName || a?.shortName || '';
          if (!pname) return null;
          const pid = /^\d+$/.test(String(a.id || '')) ? String(a.id) : '';
          const fallbackPhoto = espnPlayerPhoto(pid);
          return {
            id: pid,
            name: pname,
            jersey: p.jersey || '',
            starter: Boolean(p.starter),
            position: p.position?.abbreviation || p.position?.name || '',
            subbedIn: Boolean(p.subbedIn),
            subbedOut: Boolean(p.subbedOut),
            photoUrl: normalizeHttps(a.headshot?.href || '') || fallbackPhoto,
            fallbackPhotoUrl: fallbackPhoto,
            isRfef: false
          };
        }).filter(Boolean)
      }));
      const keyEvents = (json.keyEvents || []).map((k) => ({
        type: k.type?.text || '',
        clock: k.clock?.displayValue || '',
        teamId: String(k.team?.id || ''),
        scoring: Boolean(k.scoringPlay),
        players: (k.participants || []).map((p) => p.athlete?.displayName).filter(Boolean),
        text: k.text || ''
      }));
      const commentary = (json.commentary || []).slice().reverse().map((c) => ({
        clock: c.time?.displayValue || '',
        text: c.text || ''
      })).filter((c) => c.text);
      const info = json.gameInfo || {};
      return {
        event,
        venue: info.venue?.fullName || event.venue,
        attendance: info.attendance || 0,
        officials: (info.officials || []).map((o) => o.displayName || o.fullName).filter(Boolean),
        stats,
        rosters,
        keyEvents,
        commentary
      };
    },
    async standings(leagueId, seasonYear = null) {
      const q = seasonYear ? `?season=${seasonYear}` : '';
      const json = await fetchJson(`${WEB}/v2/sports/soccer/${leagueId}/standings${q}`, 120000);
      const group = findStandingsGroup(json);
      if (!group) return { leagueId, seasonDisplay: '', groupName: '', rows: [] };
      const rows = (group.standings.entries || []).map((en, idx) => {
        const team = en.team;
        if (!team?.id) return null;
        const map = {};
        (en.stats || []).forEach((s) => {
          if (s?.name && typeof s.value === 'number' && !Number.isNaN(s.value)) map[s.name] = s.value;
        });
        const gf = Math.round(map.pointsFor || 0);
        const ga = Math.round(map.pointsAgainst || 0);
        return {
          id: String(team.id),
          rank: Math.round(map.rank || idx + 1),
          name: team.displayName || '',
          shortName: team.shortDisplayName || team.abbreviation || team.displayName || '',
          logo: extractTeamLogo(team),
          played: Math.round(map.gamesPlayed || 0),
          wins: Math.round(map.wins || 0),
          draws: Math.round(map.ties || 0),
          losses: Math.round(map.losses || 0),
          gf,
          ga,
          gd: Math.round(map.pointDifferential ?? (gf - ga)),
          points: Math.round(map.points || 0),
          noteDescription: en.note?.description || '',
          zone: classifyZone(en.note?.description, en.note?.color),
          isRfef: false
        };
      }).filter(Boolean).sort((a, b) => a.rank - b.rank);
      const seasonDisplay = group.standings.seasonDisplayName || json.seasons?.[0]?.displayName || '';
      return { leagueId, seasonDisplay, groupName: group.name || '', rows };
    },
    async availableSeasons(leagueId) {
      const json = await fetchJson(`${WEB}/v2/sports/soccer/${leagueId}/standings`, 600000);
      const map = new Map();
      for (const s of json?.seasons || []) {
        if (s?.year > 2000) {
          map.set(s.year, s.displayName || `${s.year}–${String(s.year + 1).slice(-2)}`);
        }
      }
      const cur = json?.season?.year > 2000 ? json.season.year : 2026;
      if (!map.size) {
        for (let y = cur; y >= cur - 12; y--) map.set(y, `${y}–${String(y + 1).slice(-2)}`);
      }
      return [...map.entries()].sort((a, b) => b[0] - a[0]);
    },
    async news(leagueId, limit = 30) {
      const json = await fetchJson(`${WEB}/site/v2/sports/soccer/${leagueId}/news?limit=${limit}`, 300000);
      return (json?.articles || []).map((a, i) => ({
        id: String(a.id || a.dataSourceIdentifier || `news_${i}`),
        title: a.headline || '',
        description: a.description || '',
        dateIso: a.published || '',
        imageUrl: normalizeHttps(a.images?.[0]?.url || ''),
        articleUrl: a.links?.web?.href || '',
        byline: a.byline || 'ESPN',
        categories: (a.categories || []).map((c) => c.description).filter(Boolean)
      })).filter((a) => a.title);
    },
    async leaders(leagueId) {
      const json = await fetchJson(`${WEB}/site/v3/sports/soccer/${leagueId}/leaders`, 600000);
      let scorers = [];
      let assisters = [];
      if (json?.leaders?.categories) {
        for (const cat of json.leaders.categories) {
          const n = String(cat.name || '').toLowerCase();
          const list = parseLeaderList(cat.leaders, leagueId);
          if ((n.includes('goal') || n === 'scoring') && !scorers.length) scorers = list;
          else if (n.includes('assist') && !assisters.length) assisters = list;
        }
        if (scorers.length || assisters.length) {
          return { seasonYear: json.requestedSeason?.year || null, scorers, assisters };
        }
      }
      const statJson = await fetchJson(`${WEB}/site/v2/sports/soccer/${leagueId}/statistics`, 600000);
      for (const cat of statJson?.stats || []) {
        const n = String(cat.name || '').toLowerCase();
        const list = parseLeaderList(cat.leaders, leagueId);
        if (n.includes('goal') && !scorers.length) scorers = list;
        if (n.includes('assist') && !assisters.length) assisters = list;
      }
      return { seasonYear: statJson?.season?.year || null, scorers, assisters };
    },
    async searchPlayers(query) {
      const clean = String(query || '').trim();
      if (clean.length < 2) return [];
      const json = await fetchJson(`${WEB}/search/v2?type=player&limit=18&query=${encodeURIComponent(clean)}`, 300000);
      const out = new Map();
      for (const group of json?.results || []) {
        if (group.type !== 'player') continue;
        for (const p of group.contents || []) {
          if (p.sport !== 'soccer') continue;
          const m = String(p.uid || '').match(/~a:(\d+)$/);
          if (!m || !p.displayName) continue;
          const fallbackPhoto = espnPlayerPhoto(m[1]);
          out.set(m[1], {
            id: m[1],
            name: p.displayName,
            detail: p.subtitle || '',
            defaultLeague: p.defaultLeagueSlug || '',
            photoUrl: normalizeHttps(p.image?.default || '') || fallbackPhoto,
            fallbackPhotoUrl: fallbackPhoto,
            isRfef: false
          });
        }
      }
      return [...out.values()];
    },
    async searchTeams(query) {
      const clean = String(query || '').trim();
      if (clean.length < 2) return [];
      const json = await fetchJson(`${WEB}/search/v2?type=team&limit=15&query=${encodeURIComponent(clean)}`, 300000);
      const out = new Map();
      for (const group of json?.results || []) {
        if (group.type !== 'team') continue;
        for (const t of group.contents || []) {
          if (t.sport !== 'soccer') continue;
          const m = String(t.uid || '').match(/~t:(\d+)$/);
          const tid = m ? m[1] : String(t.id || '').replace(/\D+/g, '');
          const name = t.displayName || t.name || '';
          if (!tid || !name) continue;
          const logo = extractTeamLogo({ id: tid, logo: t.image?.default, logos: t.logos });
          const leagueId = t.defaultLeagueSlug || 'esp.1';
          out.set(`${leagueId}:${tid}`, {
            id: tid,
            name,
            shortName: t.shortDisplayName || name,
            abbr: t.abbreviation || name.slice(0, 3).toUpperCase(),
            logo,
            leagueId,
            subtitle: t.subtitle || '',
            isRfef: false
          });
        }
      }
      return [...out.values()];
    },
    async loadPlayerProfile(playerId, playerNameHint, leagueHint = '', seasonYearHint = null, clubIdHint = null, clubNameHint = '', allowPrevYearFallback = false, alternateLeagues = []) {
      const isManual = seasonYearHint != null;
      const cleanHint = leagueHint && !leagueHint.startsWith('rfef') ? leagueHint : '';
      const domestic = [...new Set([
        ...(cleanHint && /^[a-z]{2,3}\.\d+$/.test(cleanHint) ? [cleanHint] : []),
        ...FF.Competitions.ALL.filter((c) => !c.isRfef && !c.isCup && c.id !== 'esp.w.1').map((c) => c.id),
        'usa.1', 'ned.1', 'por.1', 'arg.1', 'bra.1', 'ksa.1', 'mex.1'
      ])];
      const candidates = [...new Set([...(cleanHint ? [cleanHint] : []), ...domestic])];

      let resolvedLeague = cleanHint || 'esp.1';
      let bioJson = null;
      if (isManual && cleanHint) {
        bioJson = await fetchJson(`${CORE}/${cleanHint}/athletes/${playerId}`, 3600000);
      } else {
        const probes = await Promise.all(candidates.slice(0, 9).map(async (lg) => [lg, await fetchJson(`${CORE}/${lg}/athletes/${playerId}`, 3600000)]));
        const extractLg = (ref) => (String(ref || '').match(/\/leagues\/([^/?]+)(?:[/?]|$)/) || [])[1] || '';
        const domesticHit = probes.find(([lg, obj]) => {
          const ref = obj?.team?.$ref;
          const refLg = extractLg(ref);
          return /^[a-z]{2,3}\.\d+$/.test(lg) && ref && (!refLg || refLg === lg);
        });
        const teamHit = probes.find(([lg, obj]) => {
          const ref = obj?.team?.$ref;
          const refLg = extractLg(ref);
          return ref && (!refLg || refLg === lg);
        });
        const anyRefHit = probes.find(([, obj]) => obj?.team?.$ref);
        const anyHit = probes.find(([, obj]) => obj);
        const picked = domesticHit || teamHit || anyRefHit || anyHit;
        if (picked) {
          const refLg = extractLg(picked[1]?.team?.$ref);
          resolvedLeague = (!isManual && refLg) ? refLg : picked[0];
          bioJson = picked[1];
        }
      }

      const refTeam = bioJson?.team?.$ref || '';
      const yearMatch = refTeam.match(/\/seasons\/(\d{4})(?:[/?]|$)/);
      const teamMatch = refTeam.match(/\/teams\/(\d+)(?:[/?]|$)/);
      const typeMatch = (bioJson?.statistics?.$ref || '').match(/\/types\/(\d+)\//);
      const currentYear = (yearMatch && Number(yearMatch[1])) || seasonYearHint || (await this.scoreboard(resolvedLeague)).seasonYear || 2026;
      let targetYear = seasonYearHint || currentYear;
      const clubId = clubIdHint || (teamMatch ? teamMatch[1] : null);
      const typeId = typeMatch ? typeMatch[1] : '1';

      async function fetchStatsFor(lg, yr) {
        const urls = [];
        if (clubId) urls.push(`${CORE}/${lg}/seasons/${yr}/types/${typeId}/teams/${clubId}/athletes/${playerId}/statistics`);
        urls.push(`${CORE}/${lg}/seasons/${yr}/types/${typeId}/athletes/${playerId}/statistics/0`);
        urls.push(`${CORE}/${lg}/seasons/${yr}/types/${typeId}/athletes/${playerId}/statistics`);
        for (const u of urls) {
          const j = await fetchJson(u, 600000);
          const parsed = parseSplitsStats(j?.splits);
          if (parsed) return parsed;
        }
        return null;
      }

      const clubNamePromise = clubNameHint
        ? Promise.resolve(clubNameHint)
        : (clubId && resolvedLeague ? fetchJson(`${CORE}/${resolvedLeague}/seasons/${currentYear}/teams/${clubId}`, 3600000).then((j) => j?.displayName || j?.name || '') : Promise.resolve(''));

      let stats = null;
      if (resolvedLeague) {
        const leagueCandidates = [...new Set([resolvedLeague, ...(alternateLeagues || [])].filter(Boolean))];
        outer: for (const lg of leagueCandidates) {
          const triedYears = [...new Set([
            targetYear,
            ...((!isManual || allowPrevYearFallback) && targetYear - 1 >= 1995 ? [targetYear - 1] : [])
          ])];
          for (const yr of triedYears) {
            const foundStats = await fetchStatsFor(lg, yr);
            if (foundStats) {
              stats = foundStats;
              targetYear = yr;
              resolvedLeague = lg;
              break outer;
            }
          }
        }
        if (!stats && !isManual) stats = parseSplitsStats(bioJson?.statistics?.splits);
      }
      const clubNameResolved = await clubNamePromise;

      const minYears = [...new Set([
        targetYear,
        ...(!isManual && targetYear - 1 >= 1995 ? [targetYear - 1] : [])
      ])].sort((a, b) => b - a);

      const abbr = bioJson?.position?.abbreviation || '';
      return {
        id: String(playerId),
        name: bioJson?.displayName || bioJson?.fullName || playerNameHint,
        photoUrl: espnPlayerPhoto(playerId),
        clubId,
        clubName: clubNameResolved || clubNameHint || '',
        nationality: bioJson?.citizenship || '',
        age: bioJson?.age || null,
        position: POSITIONS_ES[abbr] || bioJson?.position?.displayName || '',
        activeLeagueId: resolvedLeague,
        activeSeasonYear: targetYear,
        availableLeagues: resolvedLeague ? [resolvedLeague] : [],
        availableYears: minYears,
        stats,
        career: [],
        isRfef: false
      };
    },
    async teamDetail(teamId, leagueIdHint) {
      const effectiveLeague = leagueIdHint && !leagueIdHint.startsWith('rfef') ? leagueIdHint : 'esp.1';
      const [sched, fix, rosterJson] = await Promise.all([
        fetchJson(`${WEB}/site/v2/sports/soccer/all/teams/${teamId}/schedule`, 300000),
        fetchJson(`${WEB}/site/v2/sports/soccer/all/teams/${teamId}/schedule?fixture=true`, 300000),
        fetchJson(`${WEB}/site/v2/sports/soccer/${effectiveLeague}/teams/${teamId}/roster`, 600000)
      ]);
      const teamObj = sched?.team || fix?.team || rosterJson?.team || {};
      const evMap = new Map();
      [sched, fix].filter(Boolean).forEach((root) => {
        for (const obj of root.events || []) {
          const lgSlug = obj.league?.slug || effectiveLeague;
          const lgName = obj.league?.shortName || obj.league?.name || '';
          const ev = normEvent(obj, lgSlug, lgName);
          if (ev) evMap.set(ev.id, ev);
        }
      });
      const squad = [];
      for (const item of rosterJson?.athletes || []) {
        const list = item.items || [item];
        for (const a of list) {
          if (!a?.id || !(a.displayName || a.fullName)) continue;
          const abbr = a.position?.abbreviation || '';
          const pid = String(a.id);
          const fallbackPhoto = espnPlayerPhoto(pid);
          squad.push({
            id: pid,
            name: a.displayName || a.fullName,
            jersey: a.jersey || '',
            position: POSITIONS_ES[abbr] || a.position?.displayName || '',
            slot: abbr,
            age: a.age || null,
            nationality: a.citizenship || '',
            photoUrl: normalizeHttps(a.headshot?.href || '') || fallbackPhoto,
            fallbackPhotoUrl: fallbackPhoto,
            stats: parseSplitsStats(a.statistics?.splits) || {},
            isRfef: false
          });
        }
      }
      return {
        id: String(teamId),
        name: teamObj.displayName || teamObj.name || '',
        logo: extractTeamLogo(teamObj),
        leagueId: effectiveLeague,
        standingSummary: teamObj.standingSummary || '',
        events: [...evMap.values()].sort((a, b) => a.epochMs - b.epochMs),
        squad,
        isRfef: false
      };
    },
    async competitionTeams(leagueId) {
      const map = new Map();
      const json = await fetchJson(`${WEB}/site/v2/sports/soccer/${leagueId}/teams?limit=120`, 600000);
      const teamsArr = json?.sports?.[0]?.leagues?.[0]?.teams || [];
      for (const wrapper of teamsArr) {
        const t = wrapper.team || wrapper;
        const tid = String(t?.id || '');
        const name = t?.displayName || t?.name || '';
        if (!tid || !name) continue;
        map.set(tid, {
          id: tid,
          name,
          shortName: t.shortDisplayName || name,
          abbr: t.abbreviation || name.slice(0, 3).toUpperCase(),
          logo: extractTeamLogo(t),
          leagueId,
          isRfef: false
        });
      }
      if (!map.size) {
        const [st, sb] = await Promise.all([
          this.standings(leagueId).catch(() => null),
          this.scoreboard(leagueId).catch(() => ({ events: [] }))
        ]);
        for (const r of st?.rows || []) {
          map.set(r.id, {
            id: r.id,
            name: r.name,
            shortName: r.shortName || r.name,
            abbr: (r.shortName || r.name).slice(0, 3).toUpperCase(),
            logo: r.logo,
            leagueId,
            isRfef: false
          });
        }
        for (const ev of sb?.events || []) {
          for (const c of [ev.home, ev.away]) {
            if (c?.id && c?.name && !map.has(c.id)) {
              map.set(c.id, {
                id: c.id,
                name: c.name,
                shortName: c.shortName || c.name,
                abbr: c.abbr || c.name.slice(0, 3).toUpperCase(),
                logo: c.logo,
                leagueId,
                isRfef: false
              });
            }
          }
        }
      }
      return [...map.values()].sort((a, b) => a.name.localeCompare(b.name, 'es'));
    }
  };

  function computeRfefTable(events, group, isRfef2) {
    const map = new Map();
    const accFor = (c) => {
      if (!map.has(c.id)) {
        map.set(c.id, { id: c.id, name: c.name, logo: c.logo, played: 0, wins: 0, draws: 0, losses: 0, gf: 0, ga: 0, points: 0 });
      }
      return map.get(c.id);
    };
    for (const ev of events) {
      if (ev.rfefGroup !== group) continue;
      const h = accFor(ev.home);
      const a = accFor(ev.away);
      if (ev.state !== 'POST') continue;
      const hs = Number(ev.home.score);
      const as = Number(ev.away.score);
      if (Number.isNaN(hs) || Number.isNaN(as)) continue;
      h.played++; a.played++;
      h.gf += hs; h.ga += as;
      a.gf += as; a.ga += hs;
      if (hs > as) { h.wins++; h.points += 3; a.losses++; }
      else if (hs < as) { a.wins++; a.points += 3; h.losses++; }
      else { h.draws++; a.draws++; h.points++; a.points++; }
    }
    const sorted = [...map.values()].sort((a, b) => (b.points - a.points) || ((b.gf - b.ga) - (a.gf - a.ga)) || (b.gf - a.gf) || a.name.localeCompare(b.name));
    const relCut = isRfef2 ? sorted.length - 5 : 15;
    return sorted.map((acc, idx) => ({
      ...acc,
      rank: idx + 1,
      shortName: acc.name,
      gd: acc.gf - acc.ga,
      zone: idx === 0 ? 'PROMOTION_OR_UCL' : idx <= 4 ? 'PLAYOFF_OR_UEL' : idx >= relCut ? 'RELEGATION' : 'NONE',
      isRfef: true
    }));
  }

  let catalogCache = null;

  function normStr(raw) {
    return String(raw || '').trim().toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
  }

  function parseFotMobRowsWeb(arr, leagueId) {
    const prefix = leagueId === 'rfef.2' ? 'rfef2-team-' : 'rfef-team-';
    return (arr || []).map((r, i) => {
      const id = String(r.id || '');
      const name = r.name || '';
      const parts = String(r.scoresStr || '').split('-');
      const gf = Number(parts[0]?.trim()) || 0;
      const ga = Number(parts[1]?.trim()) || 0;
      const zc = String(r.qualColor || '').toLowerCase();
      const relCut = leagueId === 'rfef.2' ? Math.max(13, arr.length - 5) : 15;
      const zone = (i === 0 || zc.includes('2e7d32') || zc.includes('00985f'))
        ? 'PROMOTION_OR_UCL'
        : (i <= 4 || zc.includes('1976d2') || zc.includes('005bb5'))
          ? 'PLAYOFF_OR_UEL'
          : (i >= relCut || zc.includes('c62828') || zc.includes('ff0000'))
            ? 'RELEGATION'
            : 'NONE';
      return {
        id: `${prefix}${id}`,
        rank: Number(r.idx) || (i + 1),
        name,
        shortName: r.shortName || name,
        logo: `https://images.fotmob.com/image_resources/logo/teamlogo/${id}.png`,
        played: Number(r.played) || 0,
        wins: Number(r.wins) || 0,
        draws: Number(r.draws) || 0,
        losses: Number(r.losses) || 0,
        gf,
        ga,
        gd: r.goalConDiff != null ? Number(r.goalConDiff) : (gf - ga),
        points: Number(r.pts) || 0,
        zone,
        isRfef: true
      };
    }).sort((a, b) => a.rank - b.rank);
  }

  function extractRfefGroupNum(rawGroup, homeId, awayId, homeName, awayName, teamGroupMap) {
    const direct = Number(rawGroup);
    if (direct >= 1 && direct <= 5) return direct;
    const m = String(rawGroup || '').match(/(\d)/);
    if (m) {
      const n = Number(m[1]);
      if (n >= 1 && n <= 5) return n;
    }
    if (teamGroupMap) {
      return teamGroupMap.get(`id:${homeId}`) || teamGroupMap.get(`id:${awayId}`) ||
        teamGroupMap.get(`name:${normStr(homeName)}`) || teamGroupMap.get(`name:${normStr(awayName)}`) || 1;
    }
    return 1;
  }

  FF.RfefService = {
    teamLogo(id) {
      return `https://images.fotmob.com/image_resources/logo/teamlogo/${id}.png`;
    },
    async loadTeamCatalog() {
      if (catalogCache) return catalogCache;
      const entries = [];
      const [catJson, rfef1Json, rfef2Json] = await Promise.all([
        fetch('./data/team_catalog.json').then((r) => (r.ok ? r.json() : {})).catch(() => ({})),
        fetch('./data/rfef1_snapshot.json').then((r) => (r.ok ? r.json() : {})).catch(() => ({})),
        fetch('./data/rfef2_groups.json').then((r) => (r.ok ? r.json() : {})).catch(() => ({}))
      ]);
      for (const [lgId, arr] of Object.entries(catJson || {})) {
        for (const t of arr || []) {
          if (t?.id && t?.name) {
            entries.push({
              id: String(t.id),
              name: t.name,
              shortName: t.short || t.name,
              abbr: t.abbr || '',
              logo: t.logo || '',
              leagueId: lgId,
              isRfef: false
            });
          }
        }
      }
      for (const [tid, name] of Object.entries(rfef1Json?.teams || {})) {
        if (!name) continue;
        entries.push({
          id: `rfef-team-${tid}`,
          name,
          shortName: name,
          abbr: String(name).slice(0, 3).toUpperCase(),
          logo: this.teamLogo(tid),
          leagueId: 'rfef.1',
          isRfef: true
        });
      }
      for (const clubs of Object.values(rfef2Json || {})) {
        for (const club of clubs || []) {
          const tid = String(club?.id ?? club?.[0] ?? '');
          const name = String(club?.name ?? club?.[1] ?? '').trim();
          if (!tid || !name) continue;
          entries.push({
            id: `rfef2-team-${tid}`,
            name,
            shortName: name,
            abbr: name.slice(0, 3).toUpperCase(),
            logo: this.teamLogo(tid),
            leagueId: 'rfef.2',
            isRfef: true
          });
        }
      }
      for (const y of FF.YOUTH_CLUBS || []) {
        entries.push({
          id: y.id,
          name: y.name,
          shortName: y.name,
          abbr: y.abbr,
          logo: y.logo || '',
          leagueId: 'rfef.youth',
          isRfef: false,
          isYouth: true,
          city: y.city
        });
      }
      const dedup = new Map();
      entries.forEach((e) => dedup.set(`${e.leagueId}:${e.id}`, e));
      catalogCache = [...dedup.values()];
      return catalogCache;
    },
    async loadRfefSeason(leagueId) {
      const fotmobId = leagueId === 'rfef.2' ? 9138 : 8968;
      const slug = leagueId === 'rfef.2' ? 'segunda-federacion' : 'primera-federacion';
      const comp = FF.Competitions.get(leagueId);
      const rfef2Groups = leagueId === 'rfef.2'
        ? await fetch('./data/rfef2_groups.json').then((r) => (r.ok ? r.json() : {})).catch(() => ({}))
        : {};
      const teamGroupMap = new Map();
      if (leagueId === 'rfef.2') {
        for (const [gKey, clubs] of Object.entries(rfef2Groups || {})) {
          const gNum = Number(gKey);
          for (const club of clubs || []) {
            const cid = String(club?.id ?? club?.[0] ?? '');
            const cname = String(club?.name ?? club?.[1] ?? '').trim();
            if (cid) teamGroupMap.set(`id:${cid}`, gNum);
            if (cname) teamGroupMap.set(`name:${normStr(cname)}`, gNum);
          }
        }
      }

      // Attempt live FotMob JSON when accessible (e.g. local/CORS-enabled hosts)
      const liveJson = await fetchJson(`https://www.fotmob.com/api/leagues?id=${fotmobId}`, 120000);
      if (liveJson) {
        const rawMatches = liveJson?.matches?.allMatches || liveJson?.fixtures?.allMatches || liveJson?.overview?.matches || [];
        const prefix = leagueId === 'rfef.2' ? 'rfef2' : 'rfef';
        const officialTables = {};
        for (const block of liveJson?.table || []) {
          const dataObj = block?.data;
          if (!dataObj) continue;
          if (Array.isArray(dataObj.tables)) {
            dataObj.tables.forEach((t, j) => {
              const gMatch = String(t?.leagueName || '').match(/(\d)/);
              const gNum = gMatch ? Number(gMatch[1]) : (j + 1);
              if (Array.isArray(t?.table?.all)) officialTables[gNum] = parseFotMobRowsWeb(t.table.all, leagueId);
            });
          } else if (Array.isArray(dataObj.table?.all)) {
            officialTables[1] = parseFotMobRowsWeb(dataObj.table.all, leagueId);
          }
        }
        const liveEvents = (rawMatches || []).map((m) => {
          const st = m?.status;
          const h = m?.home;
          const a = m?.away;
          if (!st || !h?.id || !a?.id) return null;
          const grp = extractRfefGroupNum(
            m.group || m.groupId || m.tournament?.name || '',
            h.id, a.id, h.name, a.name, teamGroupMap
          );
          const epochMs = Date.parse(st.utcTime || '') || 0;
          const sm = String(st.scoreStr || '').match(/^(\d{1,2})\s*-\s*(\d{1,2})$/);
          const hs = sm ? Number(sm[1]) : null;
          const as = sm ? Number(sm[2]) : null;
          const state = st.cancelled ? 'UNKNOWN' : (st.finished && hs != null && as != null) ? 'POST' : st.started ? 'LIVE' : 'PRE';
          const roundNum = Number(m.round) || null;
          return {
            id: `${prefix}-${m.id}`,
            leagueId,
            leagueName: comp.name,
            dateIso: st.utcTime || '',
            epochMs,
            state,
            statusDetail: st.cancelled ? 'Aplazado' : state === 'POST' ? 'Final' : state === 'LIVE' ? (st.liveTime?.short || 'En directo') : (epochMs ? new Date(epochMs).toLocaleTimeString('es-ES', { hour: '2-digit', minute: '2-digit' }) : ''),
            clock: st.liveTime?.short || '',
            venue: '',
            city: '',
            broadcast: '',
            round: roundNum ? `Jornada ${roundNum}` : '',
            note: `Grupo ${grp}`,
            home: { id: `${prefix}-team-${h.id}`, name: h.name, shortName: h.name, abbr: String(h.name).slice(0, 3).toUpperCase(), logo: this.teamLogo(h.id), score: hs == null ? '' : String(hs), winner: state === 'POST' && hs > as, homeAway: 'home' },
            away: { id: `${prefix}-team-${a.id}`, name: a.name, shortName: a.name, abbr: String(a.name).slice(0, 3).toUpperCase(), logo: this.teamLogo(a.id), score: as == null ? '' : String(as), winner: state === 'POST' && as > hs, homeAway: 'away' },
            isRfef: true,
            rfefGroup: grp,
            rfefRound: roundNum,
            sourceUrl: m.pageUrl && String(m.pageUrl).startsWith('/') ? `https://www.fotmob.com${m.pageUrl}` : `https://www.fotmob.com/leagues/${fotmobId}/fixtures/${slug}`
          };
        }).filter(Boolean).sort((a, b) => a.epochMs - b.epochMs);

        if (liveEvents.length || Object.keys(officialTables).length) {
          const expected = leagueId === 'rfef.2' ? [1, 2, 3, 4, 5] : [1, 2];
          const tablesByGroup = {};
          expected.forEach((g) => {
            tablesByGroup[g] = officialTables[g]?.length ? officialTables[g] : computeRfefTable(liveEvents, g, leagueId === 'rfef.2');
          });
          return { leagueId, events: liveEvents, tablesByGroup, isFallback: false, updatedAt: new Date().toISOString(), unavailableReason: '' };
        }
      }

      if (leagueId === 'rfef.1') {
        const snap = await fetch('./data/rfef1_snapshot.json').then((r) => (r.ok ? r.json() : null)).catch(() => null);
        if (!snap) return { leagueId, events: [], tablesByGroup: {}, isFallback: true, updatedAt: '', unavailableReason: '' };
        const teams = snap.teams || {};
        const events = (snap.rows || []).map((r) => {
          const [id, group, dateIso, homeId, awayId, code, hs, as, path] = r;
          const homeName = teams[homeId];
          const awayName = teams[awayId];
          if (!homeName || !awayName) return null;
          const epochMs = Date.parse(dateIso) || 0;
          const state = code === 'f' && hs != null && as != null ? 'POST' : code === 'l' ? 'LIVE' : code === 'p' ? 'PRE' : 'UNKNOWN';
          return {
            id: `rfef-${id}`,
            leagueId: 'rfef.1',
            leagueName: comp.name,
            dateIso,
            epochMs,
            state,
            statusDetail: state === 'POST' ? 'Final' : (epochMs ? new Date(epochMs).toLocaleTimeString('es-ES', { hour: '2-digit', minute: '2-digit' }) : ''),
            clock: '',
            venue: '',
            city: '',
            broadcast: '',
            round: '',
            note: `Grupo ${group}`,
            home: { id: `rfef-team-${homeId}`, name: homeName, shortName: homeName, abbr: homeName.slice(0, 3).toUpperCase(), logo: this.teamLogo(homeId), score: hs == null ? '' : String(hs), winner: state === 'POST' && hs > as, homeAway: 'home' },
            away: { id: `rfef-team-${awayId}`, name: awayName, shortName: awayName, abbr: awayName.slice(0, 3).toUpperCase(), logo: this.teamLogo(awayId), score: as == null ? '' : String(as), winner: state === 'POST' && as > hs, homeAway: 'away' },
            isRfef: true,
            rfefGroup: Number(group) || 1,
            sourceUrl: path && String(path).startsWith('/') ? `https://www.fotmob.com${path}` : comp.officialUrl
          };
        }).filter(Boolean).sort((a, b) => a.epochMs - b.epochMs);
        return {
          leagueId: 'rfef.1',
          events,
          tablesByGroup: { 1: computeRfefTable(events, 1, false), 2: computeRfefTable(events, 2, false) },
          isFallback: true,
          updatedAt: snap.at || '',
          unavailableReason: ''
        };
      }

      // 2ª RFEF: parse {id, name} objects cleanly without inventing fake 0-0 pairings
      const tablesByGroup = {};
      for (const [gKey, clubs] of Object.entries(rfef2Groups || {})) {
        const gNum = Number(gKey);
        const list = clubs || [];
        tablesByGroup[gNum] = list.map((club, idx) => {
          const cid = String(club?.id ?? club?.[0] ?? '');
          const cname = String(club?.name ?? club?.[1] ?? '').trim();
          return {
            id: `rfef2-team-${cid}`,
            rank: idx + 1,
            name: cname,
            shortName: cname,
            logo: this.teamLogo(cid),
            played: 0, wins: 0, draws: 0, losses: 0, gf: 0, ga: 0, gd: 0, points: 0,
            zone: idx === 0 ? 'PROMOTION_OR_UCL' : idx <= 4 ? 'PLAYOFF_OR_UEL' : idx >= list.length - 5 ? 'RELEGATION' : 'NONE',
            isRfef: true
          };
        });
      }
      return {
        leagueId: 'rfef.2',
        events: [],
        tablesByGroup,
        isFallback: true,
        updatedAt: new Date().toISOString(),
        unavailableReason: 'Los marcadores en directo de 2ª RFEF desde FotMob están bloqueados por CORS en navegador web; usa la APK Android o abre la ficha oficial en RFEF / FotMob.'
      };
    }
  };

  const photoCache = new Map();
  const clubRosterCache = new Map();
  const imgProbeCache = new Map();

  function sharesSigToken(aNorm, bNorm) {
    const aTokens = String(aNorm || '').split(/[^a-z0-9]+/).filter((t) => t.length >= 3);
    const bTokens = String(bNorm || '').split(/[^a-z0-9]+/).filter((t) => t.length >= 3);
    if (!aTokens.length || !bTokens.length) return true;
    return aTokens.some((at) => bTokens.some((bt) => bt === at || bt.startsWith(at) || at.startsWith(bt)));
  }

  function sharesClubToken(clubName, candidateTitle) {
    const skip = new Set(['club', 'deportivo', 'union', 'real', 'atletico', 'sporting', 'futbol', 'football', 'ciudad', 'villa', 'escudo', 'cantera', 'cf', 'cd', 'ud', 'sd', 'rc', 'rcd', 'ad', 'ca', 'ce']);
    const aTokens = normStr(clubName).split(/[^a-z0-9]+/).filter((t) => t.length >= 3 && !skip.has(t));
    const bNorm = normStr(candidateTitle);
    if (!aTokens.length) return bNorm.includes(normStr(clubName).slice(0, 4));
    return aTokens.some((tok) => bNorm.includes(tok));
  }

  function levenshtein(a, b) {
    if (a === b) return 0;
    if (!a) return b.length;
    if (!b) return a.length;
    const prev = Array.from({ length: b.length + 1 }, (_, i) => i);
    const curr = new Array(b.length + 1);
    for (let i = 1; i <= a.length; i++) {
      curr[0] = i;
      for (let j = 1; j <= b.length; j++) {
        const cost = a[i - 1] === b[j - 1] ? 0 : 1;
        curr[j] = Math.min(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost);
      }
      for (let j = 0; j <= b.length; j++) prev[j] = curr[j];
    }
    return prev[b.length];
  }

  function sharesFullNameOrSurname(aNorm, titleNorm) {
    const aTokens = String(aNorm || '').split(/[^a-z0-9]+/).filter((t) => t.length >= 3);
    if (!aTokens.length) return false;
    const bTokens = String(titleNorm || '').split(/[^a-z0-9]+/).filter((t) => t.length >= 3);
    const matches = aTokens.filter((at) => bTokens.some((bt) => bt === at || bt.startsWith(at) || at.startsWith(bt) || levenshtein(at, bt) <= 1)).length;
    return aTokens.length >= 2 ? matches >= 2 : matches >= 1;
  }

  function looksLikeFootballText(desc, extract, clubHint = '') {
    const dLow = normStr(desc);
    const txt = normStr(`${desc || ''} ${extract || ''}`);
    if (!txt) return false;
    const isCoachOrRef = /\b(entrenador|exentrenador|director tecnico|seleccionador|manager|head coach|exfutbolista|arbitro|referee)\b/.test(dLow)
      || /\b(es un entrenador|is a [a-z ]*football manager|is a [a-z ]*head coach|is a retired|exfutbolista)\b/.test(txt);
    const strong = /(futbolista|footballer|footballeur|futebolista|calciatore|fussballspieler|fuszballspieler|soccer player|jugador de futbol|guardameta|portero|goalkeeper|delantero|centrocampista|mediocampista|defensa|midfielder|forward|defender|winger|striker)/.test(txt);
    if (isCoachOrRef) {
      const clubMatched = clubHint && sharesClubToken(clubHint, `${desc || ''} ${extract || ''}`);
      if (!clubMatched || /\b(entrenador|manager|coach)\b/.test(dLow)) return false;
    }
    const isPlace = /(capital|ciudad|city|municipio|municipality|distrito|estado|pais|country|provincia|region)/.test(dLow);
    if (isPlace && !strong) return false;
    return strong || /(futbol|football|soccer)/.test(txt);
  }

  function translateTsdbPos(raw) {
    const low = String(raw || '').toLowerCase();
    if (/keep|goalie/.test(low)) return 'Portero';
    if (/back|defend/.test(low)) return 'Defensa';
    if (/mid/.test(low)) return 'Centrocampista';
    if (/wing/.test(low)) return 'Extremo';
    if (/forw|strik|attack/.test(low)) return 'Delantero';
    return raw || '';
  }

  function translateFotMobPos(raw, title = '') {
    const low = `${raw || ''} ${title || ''}`.toLowerCase();
    if (/keep/.test(low)) return 'Portero';
    if (/back|def/.test(low)) return 'Defensa';
    if (/mid/.test(low)) return 'Centrocampista';
    if (/wing|att|forw|strik/.test(low)) return 'Delantero';
    return raw || '';
  }

  FF.PlayerMediaService = {
    probeImage(url, timeoutMs = 4500) {
      const clean = normalizeHttps(url);
      if (!clean || !clean.startsWith('https://')) return Promise.resolve(false);
      if (imgProbeCache.has(clean)) return Promise.resolve(imgProbeCache.get(clean));
      if (typeof Image === 'undefined') return Promise.resolve(true);
      return new Promise((resolve) => {
        let done = false;
        const img = new Image();
        const finish = (ok) => {
          if (done) return;
          done = true;
          clearTimeout(timer);
          img.onload = null;
          img.onerror = null;
          if (imgProbeCache.size > 1000) imgProbeCache.clear();
          imgProbeCache.set(clean, ok);
          resolve(ok);
        };
        const timer = setTimeout(() => finish(false), timeoutMs);
        img.onload = () => finish((img.naturalWidth || 1) > 0);
        img.onerror = () => finish(false);
        img.src = clean;
      });
    },
    matchCandidatesFromRosterMap(playerName, clubPhotoMap) {
      if (!clubPhotoMap || !playerName) return [];
      const norm = normStr(playerName);
      if (clubPhotoMap[norm]?.length) return clubPhotoMap[norm];
      const tokens = norm.split(/[^a-z0-9]+/).filter((t) => t.length >= 2);
      if (tokens.length >= 2) {
        const firstLast = `${tokens[0]} ${tokens[tokens.length - 1]}`;
        if (clubPhotoMap[firstLast]?.length) return clubPhotoMap[firstLast];
        const initLast = `${tokens[0][0]} ${tokens[tokens.length - 1]}`;
        if (clubPhotoMap[initLast]?.length) return clubPhotoMap[initLast];
      }
      const last = tokens[tokens.length - 1] || '';
      if (last.length >= 4 && clubPhotoMap[`surname:${last}`]?.length) {
        return clubPhotoMap[`surname:${last}`];
      }
      // Fuzzy match inside same club roster (handles typos like "Adrián Arnun" vs "Adrián Arnu")
      if (tokens.length >= 2 && last.length >= 3) {
        const firstTok = tokens[0];
        let bestDist = 3;
        let bestUrls = null;
        for (const [k, urls] of Object.entries(clubPhotoMap)) {
          if (k.startsWith('surname:') || !urls?.length) continue;
          const kTokens = k.split(/[^a-z0-9]+/).filter(Boolean);
          if (kTokens.length < 2) continue;
          const kFirst = kTokens[0];
          const kLast = kTokens[kTokens.length - 1];
          if (kLast.length < 3) continue;
          const firstMatches = kFirst === firstTok
            || (firstTok.length >= 3 && kFirst.length >= 3 && (kFirst.startsWith(firstTok.slice(0, 3)) || firstTok.startsWith(kFirst.slice(0, 3))))
            || (kFirst.length === 1 && firstTok.startsWith(kFirst))
            || (firstTok.length === 1 && kFirst.startsWith(firstTok));
          if (!firstMatches) continue;
          const dist = levenshtein(last, kLast);
          const prefixMatch = last.length >= 4 && kLast.length >= 4 && (last.startsWith(kLast) || kLast.startsWith(last));
          if (dist <= 2 || prefixMatch) {
            const eff = prefixMatch ? Math.min(dist, 1) : dist;
            if (eff < bestDist) {
              bestDist = eff;
              bestUrls = urls;
            }
          }
        }
        if (bestUrls?.length) return bestUrls;
      }
      if (last.length >= 5 && clubPhotoMap[`surname:${last.slice(0, -1)}`]?.length) {
        return clubPhotoMap[`surname:${last.slice(0, -1)}`];
      }
      return [];
    },
    async findTheSportsDbTeamId(teamName) {
      const clean = String(teamName || '').trim();
      if (clean.length < 2) return null;
      const stripped = clean.replace(/^(CD|UD|CF|AD|RC|RCD|SD|CA|CE|Real Club Deportivo|Real Club|Club Deportivo|Atlético|Atletico)\s+/i, '').trim();
      const queries = [...new Set([clean, stripped].filter((q) => q.length >= 3))];
      for (const q of queries.slice(0, 2)) {
        const json = await fetchJson(`https://www.thesportsdb.com/api/v1/json/3/searchteams.php?t=${encodeURIComponent(q)}`, 600000);
        const arr = json?.teams || [];
        let bestId = null;
        let bestScore = -1;
        for (const t of arr.slice(0, 8)) {
          const sp = String(t.strSport || '').toLowerCase();
          if (sp && sp !== 'soccer' && sp !== 'football') continue;
          const tName = t.strTeam || '';
          if (!sharesClubToken(clean, tName)) continue;
          const nt = normStr(clean);
          const nc = normStr(tName);
          let sc = 1;
          if (nc === nt) sc += 10;
          else if (nc.includes(nt) || nt.includes(nc)) sc += 5;
          if (/spain|españa/i.test(t.strCountry || '')) sc += 4;
          if (sc > bestScore) { bestScore = sc; bestId = t.idTeam; }
        }
        if (bestId) return bestId;
      }
      return null;
    },
    async fetchTheSportsDbTeamRoster(teamName) {
      const tid = await this.findTheSportsDbTeamId(teamName).catch(() => null);
      if (!tid) return [];
      const json = await fetchJson(`https://www.thesportsdb.com/api/v1/json/3/lookup_all_players.php?id=${tid}`, 600000);
      return (json?.player || []).map((p) => {
        const pid = String(p.idPlayer || '').trim();
        const pname = String(p.strPlayer || '').trim();
        const pos = String(p.strPosition || '').trim();
        const photo = normalizeHttps(p.strCutout || p.strThumb || p.strRender || '');
        if (!pid || !pname || /manager|coach/i.test(pos)) return null;
        return {
          id: `tsdb:${pid}`,
          name: pname,
          jersey: p.strNumber && p.strNumber !== '0' ? String(p.strNumber) : '',
          position: translateTsdbPos(pos),
          slot: pos.slice(0, 3).toUpperCase(),
          age: null,
          nationality: p.strNationality || '',
          stats: {},
          photoUrl: photo,
          fallbackPhotoUrl: photo,
          isRfef: true
        };
      }).filter(Boolean);
    },
    async tryLoadFotMobTeamSquad(teamIdHint, teamName = '') {
      let cleanId = String(teamIdHint || '').split('-').pop().replace(/\D+/g, '');
      if (!cleanId && teamName) {
        const stripped = teamName.replace(/^(CD|UD|CF|AD|RC|RCD|SD|CA|CE|Real Club|Club Deportivo)\s+/i, '').trim();
        const normTarget = normStr(teamName);
        const wantsSub = /\b(promesas|castilla|atletico|atletic|madrileno|deportivo|femenino|women|juvenil|b|c)\b/.test(normTarget);
        let bestId = '';
        let bestScore = -999;
        for (const q of [...new Set([teamName, stripped].filter((x) => x.length >= 3))].slice(0, 2)) {
          const suggest = await fetchJson(`https://www.fotmob.com/api/search/suggest?term=${encodeURIComponent(q)}&lang=es`, 300000);
          if (Array.isArray(suggest)) {
            for (const sec of suggest) {
              for (const s of sec?.suggestions || []) {
                if (s.type !== 'team' || !s.id || !sharesClubToken(teamName, s.name || '')) continue;
                const nc = normStr(s.name || '');
                let sc = 1;
                if (nc === normTarget) sc += 25;
                else if (nc.includes(normTarget) || normTarget.includes(nc)) sc += 10;
                if (!wantsSub && /\b(promesas|castilla|atletico|atletic|madrileno|femenino|women|juvenil|u19|b|c)\b/.test(nc)) sc -= 18;
                if (sc > bestScore) { bestScore = sc; bestId = String(s.id); }
              }
            }
          }
          if (bestScore >= 20) break;
        }
        cleanId = bestId;
      }
      if (!cleanId) return [];
      const json = await fetchJson(`https://www.fotmob.com/api/teams?id=${cleanId}`, 300000)
        || await fetchJson(`https://www.fotmob.com/api/data/teams?id=${cleanId}`, 300000);
      const groups = json?.squad?.squad || json?.squad || json?.overview?.squad?.squad;
      if (!Array.isArray(groups)) return [];
      const out = [];
      const seen = new Set();
      const addM = (m, title) => {
        if (!m || !m.id || !m.name) return;
        const rk = String(m.role?.key || title || '').toLowerCase();
        if (/coach|manager/.test(rk)) return;
        const pid = String(m.id);
        if (seen.has(pid)) return;
        seen.add(pid);
        const photo = `https://images.fotmob.com/image_resources/playerimages/${pid}.png`;
        out.push({
          id: `fm:${pid}`,
          name: m.name,
          jersey: m.shirtNumber != null && m.shirtNumber !== 'null' ? String(m.shirtNumber) : '',
          position: translateFotMobPos(m.role?.fallback || m.position || '', title),
          slot: String(m.role?.fallback || title || '').slice(0, 3).toUpperCase(),
          age: m.age || null,
          nationality: m.cname || m.ccode || '',
          stats: {
            goals: m.goals != null ? Number(m.goals) : null,
            assists: m.assists != null ? Number(m.assists) : null,
            matches: m.matches != null ? Number(m.matches) : null
          },
          photoUrl: photo,
          fallbackPhotoUrl: photo,
          isRfef: true
        });
      };
      for (const g of groups) {
        if (Array.isArray(g?.members)) g.members.forEach((m) => addM(m, g.title || ''));
        else addM(g, '');
      }
      return out;
    },
    async resolveClubSquadPhotoMap(teamName, fotmobTeamIdHint = '') {
      const cleanTeam = String(teamName || '').trim();
      const cleanFm = String(fotmobTeamIdHint || '').split('-').pop().replace(/\D+/g, '');
      if (!cleanTeam && !cleanFm) return {};
      const ckey = `${normStr(cleanTeam)}|${cleanFm}`;
      if (clubRosterCache.has(ckey)) return clubRosterCache.get(ckey);

      const [tsdbSquad, fmSquad] = await Promise.all([
        this.fetchTheSportsDbTeamRoster(cleanTeam).catch(() => []),
        this.tryLoadFotMobTeamSquad(cleanFm, cleanTeam).catch(() => [])
      ]);
      const buckets = new Map();
      const surnameOwners = new Map();
      const reg = (pname, url) => {
        const u = normalizeHttps(url);
        if (!pname || !u) return;
        const norm = normStr(pname);
        const addKey = (k) => {
          if (!buckets.has(k)) buckets.set(k, new Set());
          buckets.get(k).add(u);
        };
        addKey(norm);
        const tokens = norm.split(/[^a-z0-9]+/).filter((t) => t.length >= 2);
        if (tokens.length >= 2) {
          addKey(`${tokens[0]} ${tokens[tokens.length - 1]}`);
          addKey(`${tokens[0][0]} ${tokens[tokens.length - 1]}`);
        }
        const last = tokens[tokens.length - 1] || '';
        if (last.length >= 4) {
          if (!surnameOwners.has(last)) surnameOwners.set(last, new Set());
          surnameOwners.get(last).add(norm);
          addKey(`cand_sur:${last}`);
        }
      };
      tsdbSquad.forEach((p) => reg(p.name, p.photoUrl));
      fmSquad.forEach((p) => reg(p.name, p.photoUrl));
      const out = {};
      for (const [k, set] of buckets.entries()) {
        if (!k.startsWith('cand_sur:')) out[k] = [...set];
      }
      for (const [sur, owners] of surnameOwners.entries()) {
        if (owners.size === 1 && buckets.has(`cand_sur:${sur}`)) {
          out[`surname:${sur}`] = [...buckets.get(`cand_sur:${sur}`)];
        }
      }
      if (Object.keys(out).length) {
        if (clubRosterCache.size > 120) clubRosterCache.clear();
        clubRosterCache.set(ckey, out);
      }
      return out;
    },
    async searchSportsDbRaw(query) {
      const json = await fetchJson(`https://www.thesportsdb.com/api/v1/json/3/searchplayers.php?p=${encodeURIComponent(query)}`, 600000);
      return json?.player || [];
    },
    async fetchTheSportsDb(name, clubHint) {
      const plain = normStr(name);
      const tokens = plain.split(/\s+/).filter((t) => t.length >= 2);
      const firstLast = tokens.length >= 3 ? `${tokens[0]} ${tokens[tokens.length - 1]}` : '';
      const queries = [...new Set([String(name || '').trim(), plain, firstLast].filter((x) => x.length >= 2))];
      let arr = [];
      for (const q of queries) {
        const hit = await this.searchSportsDbRaw(q);
        if (hit.length) { arr = hit; break; }
      }
      const nq = plain;
      const nt = normStr(clubHint);
      let best = null;
      let bestScore = -1;
      for (const p of arr) {
        const sp = String(p.strSport || '').toLowerCase();
        if (sp && sp !== 'soccer' && sp !== 'football') continue;
        const pos = String(p.strPosition || '').toLowerCase();
        if (/manager|coach|referee/.test(pos)) continue;
        const rawTeam = String(p.strTeam || '').trim();
        if (nt && /^_retired/i.test(rawTeam)) continue;
        const pn = normStr(p.strPlayer);
        if (!sharesSigToken(nq, pn)) continue;
        let sc = 1;
        if (pn === nq) sc += 10;
        else if (pn.includes(nq) || nq.includes(pn)) sc += 5;
        const pt = normStr(rawTeam);
        if (nt && pt && (pt.includes(nt) || nt.includes(pt) || sharesClubToken(clubHint, rawTeam))) sc += 12;
        if (p.strCutout || p.strThumb) sc += 2;
        if (sc > bestScore) { bestScore = sc; best = p; }
      }
      if (!best) return null;
      const photo = normalizeHttps(best.strCutout || best.strThumb || best.strRender || '');
      const currentTeam = best.strTeam && !/^_retired/i.test(best.strTeam) ? best.strTeam : '';
      const nationalTeam = best.strNationalTeam || '';
      const former = best.idPlayer ? await fetchJson(`https://www.thesportsdb.com/api/v1/json/3/lookupformerteams.php?id=${best.idPlayer}`, 600000) : null;
      const clubEntries = [];
      const natEntries = [];
      for (const f of former?.formerteams || []) {
        const team = String(f.strFormerTeam || '').trim();
        if (!team) continue;
        const startYear = String(f.strJoined || '').slice(0, 4);
        const endYear = String(f.strDeparted || '').slice(0, 4);
        const entry = { team, startYear, endYear, active: !endYear && team.toLowerCase() === currentTeam.toLowerCase(), apps: null, goals: null, assists: null };
        if (/national/i.test(f.strMoveType || '') || team.toLowerCase() === nationalTeam.toLowerCase()) natEntries.push(entry);
        else clubEntries.push(entry);
      }
      if (currentTeam && !clubEntries.some((e) => e.team.toLowerCase() === currentTeam.toLowerCase() && e.active)) {
        clubEntries.unshift({ team: currentTeam, startYear: '', endYear: '', active: true, apps: null, goals: null, assists: null });
      }
      if (nationalTeam && !natEntries.some((e) => e.team.toLowerCase() === nationalTeam.toLowerCase())) {
        natEntries.unshift({ team: nationalTeam, startYear: '', endYear: '', active: true, apps: null, goals: null, assists: null });
      }
      const career = [];
      if (clubEntries.length) career.push({ kindLabel: 'Clubes', entries: clubEntries });
      if (natEntries.length) career.push({ kindLabel: 'Selección', entries: natEntries });
      return { photoUrl: photo, career, nationalityHint: best.strNationality || '', clubHint: currentTeam };
    },
    async findFotMobPlayerPhoto(name, clubHint = '') {
      const nq = normStr(name);
      const tokens = nq.split(/\s+/).filter((t) => t.length >= 2);
      const fl = tokens.length >= 3 ? `${tokens[0]} ${tokens[tokens.length - 1]}` : '';
      const queries = [...new Set([String(name || '').trim(), nq, fl].filter((x) => x.length >= 2))];
      const nt = normStr(clubHint);
      let bestId = '';
      let bestScore = -1;
      for (const q of queries) {
        const suggest = await fetchJson(`https://www.fotmob.com/api/search/suggest?term=${encodeURIComponent(q)}&lang=es`, 300000).catch(() => null);
        if (!Array.isArray(suggest)) continue;
        for (const sec of suggest) {
          for (const s of sec?.suggestions || []) {
            if (s.type !== 'player' || !s.id) continue;
            const pn = normStr(s.name || '');
            if (!sharesSigToken(nq, pn)) continue;
            let sc = 1;
            if (pn === nq) sc += 10;
            else if (pn.includes(nq) || nq.includes(pn)) sc += 5;
            const pt = normStr(s.teamName || '');
            if (nt && pt && (pt.includes(nt) || nt.includes(pt))) sc += 8;
            if (sc > bestScore) { bestScore = sc; bestId = String(s.id); }
          }
        }
        if (bestScore >= 11) break;
      }
      return bestId ? `https://images.fotmob.com/image_resources/playerimages/${bestId}.png` : '';
    },
    async fetchWikiSummary(name, clubHint = '') {
      const nIn = normStr(name);
      let bestSum = null;
      let bestScore = -999;

      const searchLang = async (lang, suffix) => {
        const queries = [...new Set([clubHint ? `${name} ${clubHint}` : '', `${name} ${suffix}`].filter(Boolean))];
        for (const rawQ of queries) {
          const search = await fetchJson(`https://${lang}.wikipedia.org/w/api.php?action=query&list=search&srsearch=${encodeURIComponent(rawQ)}&srlimit=4&format=json&origin=*`, 3600000);
          const hits = search?.query?.search || [];
          for (let i = 0; i < hits.length; i++) {
            const hit = hits[i];
            if (!hit?.title || !sharesSigToken(nIn, normStr(hit.title))) continue;
            const s2 = await fetchJson(`https://${lang}.wikipedia.org/api/rest_v1/page/summary/${encodeURIComponent(hit.title.replace(/ /g, '_'))}`, 3600000);
            if (s2?.type !== 'standard' || !looksLikeFootballText(s2.description, s2.extract, clubHint)) continue;
            const hasImg = Boolean(s2.thumbnail?.source || s2.originalimage?.source);
            if (!hasImg && !s2.wikibase_item) continue;
            const clubMatch = Boolean(clubHint && sharesClubToken(clubHint, `${s2.description || ''} ${s2.extract || ''}`));
            const sc = (clubMatch ? 40 : 0) + (hasImg ? 10 : 0) - i;
            if (sc > bestScore) { bestScore = sc; bestSum = s2; }
            if (clubMatch && hasImg) return;
          }
        }
      };

      for (const [lang, suffix] of [['es', 'futbolista'], ['en', 'footballer']]) {
        const direct = await fetchJson(`https://${lang}.wikipedia.org/api/rest_v1/page/summary/${encodeURIComponent(name.replace(/ /g, '_'))}`, 3600000);
        if (direct?.type === 'standard' && sharesSigToken(nIn, normStr(direct.title)) && looksLikeFootballText(direct.description, direct.extract, clubHint)) {
          const hasImg = Boolean(direct.thumbnail?.source || direct.originalimage?.source);
          const clubMatch = !clubHint || sharesClubToken(clubHint, `${direct.description || ''} ${direct.extract || ''}`);
          if (clubMatch && hasImg) return direct;
          const sc = (clubMatch ? 35 : 5) + (hasImg ? 8 : 0);
          if (sc > bestScore) { bestScore = sc; bestSum = direct; }
        }
        await searchLang(lang, suffix);
        if (bestScore >= 40) return bestSum;
      }

      if (!bestSum || !(bestSum.thumbnail?.source || bestSum.originalimage?.source)) {
        for (const [lang, suffix] of [['fr', 'footballeur'], ['ca', 'futbolista'], ['pt', 'futebolista'], ['it', 'calciatore'], ['de', 'fußballspieler']]) {
          await searchLang(lang, suffix);
          if (bestScore >= 40) break;
        }
      }
      return bestSum;
    },
    async fetchWikidataPlayerPhoto(name, clubHint = '') {
      const normIn = normStr(name);
      const candidates = new Map();
      for (const lang of ['es', 'en', 'fr', 'ca']) {
        const searchJson = await fetchJson(
          `https://www.wikidata.org/w/api.php?action=wbsearchentities&search=${encodeURIComponent(name)}&language=${lang}&uselang=${lang}&limit=5&format=json&origin=*`,
          3600000
        );
        for (const h of searchJson?.search || []) {
          if (!h?.id || !sharesSigToken(normIn, normStr(h.label))) continue;
          const dLow = normStr(h.description || '');
          if (/\b(entrenador|manager|coach|arbitro|referee)\b/.test(dLow)) continue;
          if (!candidates.has(h.id)) candidates.set(h.id, h.description || '');
        }
        if (candidates.size >= 6) break;
      }
      if (!candidates.size) return '';

      const entJson = await fetchJson(
        `https://www.wikidata.org/w/api.php?action=wbgetentities&ids=${[...candidates.keys()].slice(0, 6).join('|')}&props=claims&format=json&origin=*`,
        3600000
      );
      const entities = entJson?.entities || {};
      let bestUrl = '';
      let bestScore = -999;
      for (const [qid, desc] of candidates.entries()) {
        const claims = entities[qid]?.claims || {};
        const p18 = claims.P18?.[0]?.mainsnak?.datavalue?.value;
        if (!p18) continue;
        const occIds = new Set((claims.P106 || []).map((c) => c?.mainsnak?.datavalue?.value?.id).filter(Boolean));
        const isPlayerOcc = occIds.has('Q937857') || occIds.has('Q18515758') || occIds.has('Q21057452');
        const isCoachOcc = occIds.has('Q628099');
        const hasTeams = (claims.P54 || []).length > 0;
        const textFoot = desc ? looksLikeFootballText(desc, '', clubHint) : false;
        if (isCoachOcc && !isPlayerOcc) continue;
        if (!isPlayerOcc && !hasTeams && !textFoot) continue;
        let sc = (isPlayerOcc ? 20 : 0) + (hasTeams ? 10 : 0) + (textFoot ? 8 : 0);
        if (clubHint && sharesClubToken(clubHint, desc)) sc += 25;
        if (sc > bestScore) {
          bestScore = sc;
          bestUrl = `https://commons.wikimedia.org/wiki/Special:FilePath/${encodeURIComponent(String(p18).replace(/ /g, '_'))}?width=480`;
        }
      }
      return bestUrl;
    },
    async fetchWikimediaCommonsPlayerPhoto(name, clubHint = '') {
      const normIn = normStr(name);
      const queries = [...new Set([clubHint ? `${name} ${clubHint}` : '', `${name} football`].filter(Boolean))];
      const forbidden = /\b(stadium|estadio|logo|escudo|map|flag|bandera|shirt|jersey|kit|chart|graph|icon|signature|firma|coach|entrenador|manager|training|ground|crest|badge)\b/;
      for (const q of queries) {
        const commons = await fetchJson(
          `https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrsearch=${encodeURIComponent(q)}&gsrnamespace=6&gsrlimit=6&prop=imageinfo&iiprop=url|mime&iiurlwidth=480&format=json&origin=*`,
          3600000
        ).catch(() => null);
        const pages = commons?.query?.pages || {};
        for (const p of Object.values(pages)) {
          const titleNorm = normStr(String(p.title || '').replace(/^File:/i, ''));
          if (forbidden.test(titleNorm) || !sharesFullNameOrSurname(normIn, titleNorm)) continue;
          const ii = p.imageinfo?.[0];
          const mime = String(ii?.mime || '').toLowerCase();
          if (!mime.startsWith('image/') || mime.includes('svg')) continue;
          const url = normalizeHttps(ii?.thumburl || ii?.url || '');
          if (url) return url;
        }
      }
      return '';
    },
    async fetchWikiAndWikidata(name, clubHint = '') {
      const summary = await this.fetchWikiSummary(name, clubHint);
      if (!summary) return null;
      const photoUrl = normalizeHttps(summary.thumbnail?.source || summary.originalimage?.source || '');
      const qid = summary.wikibase_item || '';
      if (!qid) return { photoUrl, career: [] };
      const entJson = await fetchJson(`https://www.wikidata.org/w/api.php?action=wbgetentities&ids=${qid}&props=claims&format=json&origin=*`, 3600000);
      const p54 = entJson?.entities?.[qid]?.claims?.P54 || [];
      if (!p54.length) return { photoUrl, career: [] };
      const spells = [];
      const qids = new Set();
      for (const c of p54) {
        const tq = c?.mainsnak?.datavalue?.value?.id;
        if (!tq) continue;
        qids.add(tq);
        const qf = c.qualifiers || {};
        const yr = (arr) => (arr?.[0]?.datavalue?.value?.time || '').match(/(\d{4})/)?.[1] || '';
        const num = (arr) => {
          const a = arr?.[0]?.datavalue?.value?.amount;
          return a != null ? Math.round(Number(String(a).replace('+', ''))) : null;
        };
        spells.push({ teamQid: tq, startYear: yr(qf.P580), endYear: yr(qf.P582), apps: num(qf.P1350), goals: num(qf.P1351) });
      }
      const listIds = [...qids].slice(0, 40);
      const labelsJson = listIds.length ? await fetchJson(`https://www.wikidata.org/w/api.php?action=wbgetentities&ids=${listIds.join('|')}&props=labels|claims&languages=es|en&format=json&origin=*`, 3600000) : null;
      const entities = labelsJson?.entities || {};
      const clubs = [];
      const nat = [];
      const youth = [];
      for (const sp of spells) {
        const ent = entities[sp.teamQid];
        if (!ent) continue;
        const label = ent.labels?.es?.value || ent.labels?.en?.value || '';
        if (!label) continue;
        const isNatClaim = (ent.claims?.P31 || []).some((cl) => ['Q6979593', 'Q23847779'].includes(cl?.mainsnak?.datavalue?.value?.id));
        const low = label.toLowerCase();
        const entry = { team: label, startYear: sp.startYear, endYear: sp.endYear, active: Boolean(sp.startYear && !sp.endYear), apps: sp.apps, goals: sp.goals, assists: null };
        if (/(sub-|u17|u19|u20|u21|u23|under-)/.test(low)) youth.push(entry);
        else if (isNatClaim || low.includes('selección') || low.includes('national')) nat.push(entry);
        else clubs.push(entry);
      }
      const sorter = (a, b) => (Number(b.active) - Number(a.active)) || ((Number(b.startYear) || 0) - (Number(a.startYear) || 0));
      const career = [];
      if (clubs.length) career.push({ kindLabel: 'Clubes', entries: clubs.sort(sorter) });
      if (nat.length) career.push({ kindLabel: 'Selección', entries: nat.sort(sorter) });
      if (youth.length) career.push({ kindLabel: 'Selección · categorías inferiores', entries: youth.sort(sorter) });
      return { photoUrl, career };
    },
    async resolveQuickPhoto(name, clubHint = '', clubPhotoMap = null) {
      const clean = String(name || '').trim();
      if (!clean) return '';
      const key = `${normStr(clean)}|${normStr(clubHint)}`;
      if (photoCache.has(key)) return photoCache.get(key);
      if (!clubHint && photoCache.has(normStr(clean))) return photoCache.get(normStr(clean));

      const rosterHits = this.matchCandidatesFromRosterMap(clean, clubPhotoMap);
      for (const rc of rosterHits) {
        if (await this.probeImage(rc)) {
          photoCache.set(key, rc);
          photoCache.set(normStr(clean), rc);
          return rc;
        }
      }

      const [sdb, fm, sum] = await Promise.all([
        this.fetchTheSportsDb(clean, clubHint).catch(() => null),
        this.findFotMobPlayerPhoto(clean, clubHint).catch(() => ''),
        this.fetchWikiSummary(clean, clubHint).catch(() => null)
      ]);
      const cands = [
        sdb?.photoUrl,
        fm,
        sum?.thumbnail?.source || sum?.originalimage?.source
      ].map((u) => normalizeHttps(u || '')).filter(Boolean);

      for (const c of [...new Set(cands)]) {
        if (await this.probeImage(c)) {
          photoCache.set(key, c);
          photoCache.set(normStr(clean), c);
          return c;
        }
      }

      const wd = normalizeHttps(await this.fetchWikidataPlayerPhoto(clean, clubHint).catch(() => ''));
      if (wd && await this.probeImage(wd)) {
        photoCache.set(key, wd);
        photoCache.set(normStr(clean), wd);
        return wd;
      }

      const commons = normalizeHttps(await this.fetchWikimediaCommonsPlayerPhoto(clean, clubHint).catch(() => ''));
      if (commons && await this.probeImage(commons)) {
        photoCache.set(key, commons);
        photoCache.set(normStr(clean), commons);
        return commons;
      }

      // Surname typo trim fallback (e.g. ESPN "Adrián Arnun" -> "Adrián Arnu")
      const parts = clean.split(/\s+/).filter(Boolean);
      if (parts.length >= 2 && parts[parts.length - 1].length >= 5) {
        const altName = [...parts.slice(0, -1), parts[parts.length - 1].slice(0, -1)].join(' ');
        const altFm = normalizeHttps(await this.findFotMobPlayerPhoto(altName, clubHint).catch(() => ''));
        if (altFm && await this.probeImage(altFm)) {
          photoCache.set(key, altFm);
          photoCache.set(normStr(clean), altFm);
          return altFm;
        }
      }
      return '';
    },
    async resolveMediaAndCareer(name, clubHint = '') {
      const [sdb, wiki, wdPhoto] = await Promise.all([
        this.fetchTheSportsDb(name, clubHint).catch(() => null),
        this.fetchWikiAndWikidata(name, clubHint).catch(() => null),
        this.fetchWikidataPlayerPhoto(name, clubHint).catch(() => '')
      ]);
      const rawCands = [...new Set([sdb?.photoUrl, wiki?.photoUrl, wdPhoto].map((u) => normalizeHttps(u || '')).filter(Boolean))];
      let primary = '';
      for (const c of rawCands) {
        if (await this.probeImage(c)) { primary = c; break; }
      }
      if (!primary) {
        const commons = normalizeHttps(await this.fetchWikimediaCommonsPlayerPhoto(name, clubHint).catch(() => ''));
        if (commons && await this.probeImage(commons)) primary = commons;
      }
      if (!primary) primary = rawCands[0] || '';
      const secondary = rawCands.find((c) => c !== primary) || '';
      if (primary && normStr(name)) photoCache.set(normStr(name), primary);
      return {
        photoUrl: primary,
        fallbackPhotoUrl: secondary,
        career: wiki?.career?.length ? wiki.career : (sdb?.career || []),
        nationalityHint: sdb?.nationalityHint || '',
        clubHint: sdb?.clubHint || ''
      };
    }
  };

  const newsEsCache = new Map();
  FF.NewsTranslator = {
    alreadySpanish(text) {
      const t = String(text || '').trim();
      if (t.length < 4) return true;
      const low = ` ${t.toLowerCase()} `;
      if (/[áéíóúñü¿¡ÁÉÍÓÚÑÜ]/.test(t)) {
        const enMarkers = [' the ', ' with ', ' from ', ' after ', ' against ', ' wins ', ' scores ', ' match ', ' coach ', ' transfer '];
        if (!enMarkers.some((m) => low.includes(m))) return true;
      }
      const esHits = [' el ', ' la ', ' los ', ' las ', ' del ', ' con ', ' para ', ' por ', ' una ', ' sobre ', ' partido ', ' goles ', ' fichaje ', ' entrenador ', ' selección '].filter((m) => low.includes(m)).length;
      const enHits = [' the ', ' with ', ' from ', ' for ', ' after ', ' before ', ' against ', ' wins ', ' scores ', ' match ', ' coach ', ' manager '].filter((m) => low.includes(m)).length;
      return esHits >= 2 && enHits === 0;
    },
    async callGtx(text) {
      try {
        const resp = await fetch(`https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=es&dt=t&q=${encodeURIComponent(text)}`);
        if (!resp.ok) return null;
        const json = await resp.json();
        const segs = Array.isArray(json?.[0]) ? json[0] : null;
        if (!segs) return null;
        return segs.map((s) => (s && s[0] && s[0] !== 'null' ? s[0] : '')).join('').trim() || null;
      } catch {
        return null;
      }
    },
    async translateSingleFallback(text) {
      const g = await this.callGtx(text);
      if (g) return g;
      try {
        const resp = await fetch(`https://api.mymemory.translated.net/get?q=${encodeURIComponent(text.slice(0, 450))}&langpair=en|es`);
        if (!resp.ok) return text;
        const j = await resp.json();
        if (j?.responseStatus === 200 && j?.responseData?.translatedText) return j.responseData.translatedText.trim();
      } catch {}
      return text;
    },
    async translateBatchToSpanish(rawTexts) {
      const result = new Map();
      const pending = [];
      const seen = new Set();
      for (const raw of rawTexts || []) {
        const clean = String(raw || '').trim();
        if (!clean || this.alreadySpanish(clean)) { result.set(raw, raw); continue; }
        if (newsEsCache.has(clean)) { result.set(raw, newsEsCache.get(clean)); continue; }
        if (!seen.has(clean)) { seen.add(clean); pending.push(clean); }
      }
      if (!pending.length) return result;

      const chunks = [];
      let cur = [];
      let len = 0;
      for (const item of pending) {
        if (cur.length >= 8 || (cur.length && len + item.length > 1200)) {
          chunks.push(cur); cur = []; len = 0;
        }
        cur.push(item); len += item.length + 14;
      }
      if (cur.length) chunks.push(cur);

      const resolved = new Map();
      await Promise.all(chunks.map(async (chunk) => {
        const joined = chunk.join('\n[[FG9182]]\n');
        const out = await this.callGtx(joined);
        const parts = out ? out.split(/\s*\[\[\s*FG9182\s*\]\]\s*/i).map((p) => p.trim()) : [];
        if (parts.length === chunk.length && parts.every(Boolean)) {
          chunk.forEach((src, i) => resolved.set(src, parts[i]));
        } else {
          await Promise.all(chunk.map(async (s) => {
            resolved.set(s, await this.translateSingleFallback(s));
          }));
        }
      }));
      for (const [src, dst] of resolved.entries()) {
        if (dst) {
          if (newsEsCache.size > 600) newsEsCache.clear();
          newsEsCache.set(src, dst);
        }
      }
      for (const raw of rawTexts || []) {
        if (!result.has(raw)) result.set(raw, resolved.get(String(raw || '').trim()) || raw);
      }
      return result;
    },
    async translateNews(articles, lang = 'es') {
      if (lang !== 'es' || !articles?.length) return articles || [];
      const map = await this.translateBatchToSpanish(articles.flatMap((a) => [a.title, a.description]));
      return articles.map((a) => ({
        ...a,
        title: map.get(a.title) || a.title,
        description: map.get(a.description) || a.description
      }));
    },
    async translateTransfers(items, lang = 'es') {
      if (lang !== 'es' || !items?.length) return items || [];
      const map = await this.translateBatchToSpanish(items.flatMap((a) => [a.title, a.description]));
      return items.map((a) => ({
        ...a,
        title: map.get(a.title) || a.title,
        description: map.get(a.description) || a.description
      }));
    }
  };

  function pickClosestWindow(events) {
    if (!events.length) return [];
    const live = events.filter((e) => e.state === 'LIVE');
    if (live.length) return live.slice(0, 20);
    const now = Date.now();
    const upcoming = events
      .filter((e) => e.state === 'PRE' && (e.epochMs === 0 || e.epochMs >= now - 2 * 3600000))
      .sort((a, b) => a.epochMs - b.epochMs);
    if (upcoming.length) {
      const firstEpoch = upcoming[0].epochMs;
      if (firstEpoch > 0) {
        const roundWindow = upcoming.filter((e) => e.epochMs > 0 && e.epochMs <= firstEpoch + 7 * 86400000);
        if (roundWindow.length) return roundWindow.slice(0, 24);
      }
      return upcoming.slice(0, 20);
    }
    const win = events.filter((e) => Math.abs(e.epochMs - now) <= 4 * 86400000);
    if (win.length) return win.slice(0, 20);
    return events.slice(-15);
  }

  FF.Repo = {
    async loadHomeScoreboard(leagueId) {
      if (leagueId === 'esp.1') {
        const [esp1R, esp2R, rfef1R, rfef2R] = await Promise.allSettled([
          FF.EspnService.scoreboard('esp.1'),
          FF.EspnService.scoreboard('esp.2'),
          FF.RfefService.loadRfefSeason('rfef.1'),
          FF.RfefService.loadRfefSeason('rfef.2')
        ]);
        const esp1 = esp1R.status === 'fulfilled' ? (esp1R.value.events || []) : [];
        const esp2 = esp2R.status === 'fulfilled' ? (esp2R.value.events || []) : [];
        const rfef1B = rfef1R.status === 'fulfilled' ? rfef1R.value : null;
        const rfef2B = rfef2R.status === 'fulfilled' ? rfef2R.value : null;
        return {
          events: [
            ...esp1,
            ...esp2,
            ...pickClosestWindow(rfef1B?.events || []),
            ...pickClosestWindow(rfef2B?.events || [])
          ],
          isFallback: Boolean(rfef1B?.isFallback || rfef2B?.isFallback)
        };
      }
      if (leagueId.startsWith('rfef')) {
        const bundle = await FF.RfefService.loadRfefSeason(leagueId);
        return { events: pickClosestWindow(bundle.events), isFallback: bundle.isFallback };
      }
      const res = await FF.EspnService.scoreboard(leagueId);
      return { events: res.events, isFallback: false };
    },
    async loadScoreboardByDate(leagueId, dateYmd) {
      if (leagueId === 'esp.1') {
        const [esp1R, esp2R, rfef1R, rfef2R] = await Promise.allSettled([
          FF.EspnService.scoreboard('esp.1', dateYmd),
          FF.EspnService.scoreboard('esp.2', dateYmd),
          FF.RfefService.loadRfefSeason('rfef.1'),
          FF.RfefService.loadRfefSeason('rfef.2')
        ]);
        const esp1 = esp1R.status === 'fulfilled' ? (esp1R.value.events || []) : [];
        const esp2 = esp2R.status === 'fulfilled' ? (esp2R.value.events || []) : [];
        const rfef1B = rfef1R.status === 'fulfilled' ? rfef1R.value : null;
        const rfef2B = rfef2R.status === 'fulfilled' ? rfef2R.value : null;
        const filterRfef = (b) => {
          const all = b?.events || [];
          return dateYmd ? all.filter((e) => e.epochMs > 0 && FF.Format.ymd(e.epochMs) === dateYmd) : pickClosestWindow(all);
        };
        return {
          events: [...esp1, ...esp2, ...filterRfef(rfef1B), ...filterRfef(rfef2B)],
          isFallback: Boolean(rfef1B?.isFallback || rfef2B?.isFallback)
        };
      }
      if (leagueId.startsWith('rfef')) {
        const bundle = await FF.RfefService.loadRfefSeason(leagueId);
        const filtered = dateYmd ? bundle.events.filter((e) => e.epochMs > 0 && FF.Format.ymd(e.epochMs) === dateYmd) : pickClosestWindow(bundle.events);
        return { events: filtered, isFallback: bundle.isFallback };
      }
      const res = await FF.EspnService.scoreboard(leagueId, dateYmd);
      return { events: res.events, isFallback: false };
    },
    async loadStandingsAndGames(leagueId) {
      if (leagueId.startsWith('rfef')) {
        const bundle = await FF.RfefService.loadRfefSeason(leagueId);
        return {
          standings: { leagueId, seasonDisplay: '2026–27', groupName: 'Grupo 1', rows: bundle.tablesByGroup[1] || [], isFallback: bundle.isFallback, updatedAt: bundle.updatedAt },
          games: bundle.events
        };
      }
      const [standings, games] = await Promise.all([
        FF.EspnService.standings(leagueId),
        FF.EspnService.seasonGames(leagueId).catch(() => [])
      ]);
      return { standings, games };
    },
    loadNationalTeams(leagueId) {
      return FF.EspnService.competitionTeams(leagueId);
    },
    async loadNews(leagueId, lang = 'es') {
      const effective = leagueId.startsWith('rfef') ? 'esp.1' : leagueId;
      const articles = await FF.EspnService.news(effective, 30);
      return FF.NewsTranslator.translateNews(articles, lang);
    },
    async loadTransfers(leagueId, lang = 'es') {
      const effective = leagueId.startsWith('rfef') ? 'esp.1' : leagueId;
      const articles = await FF.EspnService.news(effective, 35);
      const keywords = ['fichaj', 'traspas', 'cesión', 'cesion', 'refuerz', 'contrato', 'renueva', 'transfer', 'sign', 'signing', 'loan', 'deal', 'rumor', 'rumour', 'target', 'bid'];
      const filtered = articles.filter((a) => {
        const txt = `${a.title} ${a.description} ${(a.categories || []).join(' ')}`.toLowerCase();
        return keywords.some((k) => txt.includes(k));
      }).map((a) => {
        const txt = `${a.title} ${a.description}`.toLowerCase();
        const status = /(oficial|confirm|signs|signed|completed|renueva|done deal)/.test(txt)
          ? 'CONFIRMED'
          : /(rumor|rumour|link|interest|interesa|pretende|suena)/.test(txt)
            ? 'RUMOUR'
            : 'SCOUTING';
        return { id: a.id, title: a.title, description: a.description, status, dateIso: a.dateIso, source: a.byline, imageUrl: a.imageUrl, url: a.articleUrl };
      });
      const baseList = filtered.length ? filtered : articles.slice(0, 8).map((a) => ({
        id: a.id, title: a.title, description: a.description, status: 'SCOUTING', dateIso: a.dateIso, source: a.byline, imageUrl: a.imageUrl, url: a.articleUrl
      }));
      return FF.NewsTranslator.translateTransfers(baseList, lang);
    },
    async searchPlayersEnriched(query) {
      const base = await FF.EspnService.searchPlayers(query);
      if (!base.length) return [];
      const out = [...base];
      for (let i = 0; i < out.length; i += 6) {
        const batch = out.slice(i, i + 6);
        const enriched = await Promise.all(batch.map(async (item) => {
          const cands = [...new Set([item.photoUrl, item.fallbackPhotoUrl].map((u) => normalizeHttps(u || '')).filter(Boolean))];
          for (const c of cands) {
            if (await FF.PlayerMediaService.probeImage(c)) {
              return { ...item, photoUrl: c, fallbackPhotoUrl: cands.find((x) => x !== c) || '' };
            }
          }
          const resolved = await FF.PlayerMediaService.resolveQuickPhoto(item.name, item.detail).catch(() => '');
          return resolved ? { ...item, photoUrl: resolved, fallbackPhotoUrl: cands[0] || '' } : item;
        }));
        enriched.forEach((p, idx) => { out[i + idx] = p; });
      }
      return out;
    },
    searchTeams(query) {
      return FF.EspnService.searchTeams(query);
    },
    async enrichLeadersPhotos(leaders) {
      if (!leaders) return leaders;
      const enrichList = async (arr) => {
        const out = [...(arr || [])];
        for (let i = 0; i < out.length; i += 6) {
          const batch = out.slice(i, i + 6);
          const enriched = await Promise.all(batch.map(async (l) => {
            const cands = [...new Set([l.photoUrl, l.fallbackPhotoUrl, FF.EspnService.espnPlayerPhoto(String(l.id || '').replace(/^fm:/, ''))].map((u) => normalizeHttps(u || '')).filter(Boolean))];
            for (const c of cands) {
              if (await FF.PlayerMediaService.probeImage(c)) {
                return { ...l, photoUrl: c, fallbackPhotoUrl: cands.find((x) => x !== c) || '' };
              }
            }
            const photoUrl = await FF.PlayerMediaService.resolveQuickPhoto(l.name, l.team).catch(() => '');
            return photoUrl ? { ...l, photoUrl, fallbackPhotoUrl: cands[0] || '' } : l;
          }));
          enriched.forEach((p, idx) => { out[i + idx] = p; });
        }
        return out;
      };
      const [scorers, assisters] = await Promise.all([
        enrichList(leaders.scorers),
        enrichList(leaders.assisters)
      ]);
      return { ...leaders, scorers, assisters };
    },
    async enrichSquadPhotos(squad, teamName, fotmobTeamIdHint = '', onBatchUpdated = null) {
      if (!squad?.length) return squad || [];
      const clubMap = await FF.PlayerMediaService.resolveClubSquadPhotoMap(teamName, fotmobTeamIdHint).catch(() => ({}));
      const out = [...squad];
      const indices = out.map((_, idx) => idx).sort((a, b) => {
        const sa = ((out[a].stats?.goals || 0) * 3) + (out[a].stats?.assists || 0);
        const sb = ((out[b].stats?.goals || 0) * 3) + (out[b].stats?.assists || 0);
        if (sb !== sa) return sb - sa;
        if (Boolean(out[a].photoUrl) !== Boolean(out[b].photoUrl)) return out[a].photoUrl ? 1 : -1;
        return a - b;
      });
      for (let pos = 0; pos < indices.length; pos += 6) {
        const batchIdx = indices.slice(pos, pos + 6);
        const enriched = await Promise.all(batchIdx.map(async (idx) => {
          const p = out[idx];
          const cleanId = String(p.id || '').replace(/^fm:/, '').replace(/^tsdb:/, '');
          const rosterHits = FF.PlayerMediaService.matchCandidatesFromRosterMap(p.name, clubMap);
          const espnFb = !p.isRfef && /^\d+$/.test(cleanId) ? FF.EspnService.espnPlayerPhoto(cleanId) : '';
          const cands = [...new Set([p.photoUrl, p.fallbackPhotoUrl, ...rosterHits, espnFb].map((u) => normalizeHttps(u || '')).filter(Boolean))];
          for (const c of cands) {
            if (await FF.PlayerMediaService.probeImage(c)) {
              return [idx, { ...p, photoUrl: c, fallbackPhotoUrl: cands.find((x) => x !== c) || '' }];
            }
          }
          const resolved = await FF.PlayerMediaService.resolveQuickPhoto(p.name, teamName, clubMap).catch(() => '');
          return [idx, resolved ? { ...p, photoUrl: resolved, fallbackPhotoUrl: cands[0] || '' } : p];
        }));
        let changed = false;
        enriched.forEach(([idx, np]) => {
          if (np.photoUrl !== out[idx].photoUrl) changed = true;
          out[idx] = np;
        });
        if (changed && onBatchUpdated) onBatchUpdated([...out]);
      }
      return out;
    },
    async loadMatchDetail(ev) {
      if (ev.isRfef) {
        const cleanId = String(ev.id || '').split('-').pop().replace(/\D+/g, '');
        if (cleanId) {
          const fmJson = await fetchJson(`https://www.fotmob.com/api/matchDetails?matchId=${cleanId}`, 30000).catch(() => null);
          const content = fmJson?.content;
          if (content) {
            const rosters = [];
            for (const [idx, side] of [content.lineup?.homeTeam, content.lineup?.awayTeam].entries()) {
              if (!side) continue;
              const isHome = idx === 0;
              const players = [];
              const collect = (arr, starter) => {
                for (const p of arr || []) {
                  if (!p?.name) continue;
                  const pid = String(p.id || '');
                  const photo = pid ? `https://images.fotmob.com/image_resources/playerimages/${pid}.png` : '';
                  players.push({
                    id: pid ? `fm:${pid}` : '',
                    name: p.name,
                    jersey: p.shirtNumber && p.shirtNumber !== 'null' ? String(p.shirtNumber) : '',
                    starter,
                    position: p.usualPlayingPositionName || p.position || '',
                    photoUrl: photo,
                    fallbackPhotoUrl: photo,
                    isRfef: true
                  });
                }
              };
              for (const row of side.starters || []) {
                if (Array.isArray(row)) collect(row, true);
                else if (Array.isArray(row?.players)) collect(row.players, true);
                else collect([row], true);
              }
              collect(side.subs || [], false);
              if (players.length) {
                rosters.push({
                  teamId: String(side.id || (isHome ? ev.home.id : ev.away.id)),
                  teamName: side.name || (isHome ? ev.home.name : ev.away.name),
                  logo: FF.RfefService.teamLogo(String(side.id || '').split('-').pop()),
                  formation: side.formation || '',
                  players
                });
              }
            }
            const infoBox = content.matchFacts?.infoBox;
            return {
              event: ev,
              venue: infoBox?.Stadium?.name || ev.venue,
              attendance: 0,
              officials: infoBox?.Referee?.text ? [infoBox.Referee.text] : [],
              stats: [],
              rosters,
              keyEvents: (content.matchFacts?.events?.events || []).filter((k) => k?.type && !/HalfTime|FullTime/i.test(k.type)).map((k) => ({
                type: k.type === 'Goal' ? 'Gol' : k.type === 'Card' ? 'Tarjeta' : k.type,
                clock: k.timeStr || (k.time ? `${k.time}'` : ''),
                teamId: k.isHome ? ev.home.id : ev.away.id,
                scoring: k.type === 'Goal',
                players: [k.player?.name || k.nameStr, k.assistInput?.name].filter(Boolean),
                text: k.overloadTimeStr || ''
              })),
              commentary: []
            };
          }
        }
        return { event: ev, venue: ev.venue, attendance: 0, officials: [], stats: [], rosters: [], keyEvents: ev.details || [], commentary: [] };
      }
      return FF.EspnService.matchSummary(ev.leagueId, ev);
    },
    async enrichMatchDetailPhotos(detail, onUpdated = null) {
      if (!detail?.rosters?.length) return detail;
      const maps = {};
      await Promise.all(detail.rosters.map(async (r) => {
        const fmHint = detail.event?.isRfef ? r.teamId : '';
        maps[r.teamId] = await FF.PlayerMediaService.resolveClubSquadPhotoMap(r.teamName, fmHint).catch(() => ({}));
      }));
      const updatedRosters = detail.rosters.map((r) => ({ ...r, players: [...r.players] }));
      for (let rIdx = 0; rIdx < updatedRosters.length; rIdx++) {
        const roster = updatedRosters[rIdx];
        const clubMap = maps[roster.teamId] || {};
        for (let i = 0; i < roster.players.length; i += 6) {
          const batch = roster.players.slice(i, i + 6);
          const enriched = await Promise.all(batch.map(async (p) => {
            const cleanId = String(p.id || '').replace(/^fm:/, '');
            const rosterHits = FF.PlayerMediaService.matchCandidatesFromRosterMap(p.name, clubMap);
            const espnFb = !p.isRfef && /^\d+$/.test(cleanId) ? FF.EspnService.espnPlayerPhoto(cleanId) : '';
            const cands = [...new Set([p.photoUrl, p.fallbackPhotoUrl, ...rosterHits, espnFb].map((u) => normalizeHttps(u || '')).filter(Boolean))];
            for (const c of cands) {
              if (await FF.PlayerMediaService.probeImage(c)) {
                return { ...p, photoUrl: c, fallbackPhotoUrl: cands.find((x) => x !== c) || '' };
              }
            }
            const resolved = await FF.PlayerMediaService.resolveQuickPhoto(p.name, roster.teamName, clubMap).catch(() => '');
            return resolved ? { ...p, photoUrl: resolved, fallbackPhotoUrl: cands[0] || '' } : p;
          }));
          let changed = false;
          enriched.forEach((np, idx) => {
            if (np.photoUrl !== roster.players[i + idx].photoUrl) changed = true;
            roster.players[i + idx] = np;
          });
          if (changed && onUpdated) onUpdated({ ...detail, rosters: updatedRosters.map((r) => ({ ...r, players: [...r.players] })) });
        }
      }
      return { ...detail, rosters: updatedRosters };
    },
    yearsForScopeOption(option, activeSeasonYear, maxSeasonYear = Math.max(activeSeasonYear || 2026, 2026)) {
      if (!option || option.startYear == null) {
        return [...new Set([activeSeasonYear, activeSeasonYear - 1].filter((y) => y >= 1995))].sort((a, b) => b - a);
      }
      const endRaw = option.active ? maxSeasonYear : (option.endYear ?? option.startYear);
      const clampedEnd = Math.max(option.startYear, Math.min(endRaw, maxSeasonYear));
      const years = [];
      for (let y = clampedEnd; y >= option.startYear; y--) {
        if (y >= 1995) years.push(y);
      }
      if (activeSeasonYear >= option.startYear && activeSeasonYear <= maxSeasonYear && !years.includes(activeSeasonYear)) {
        years.push(activeSeasonYear);
      }
      return [...new Set(years)].sort((a, b) => b - a);
    },
    async enrichPlayedScopeOptions(profile) {
      const catalog = await FF.RfefService.loadTeamCatalog().catch(() => []);
      const isWomens = profile.activeLeagueId === 'esp.w.1' || profile.activeLeagueId === 'eng.w.1';
      const scopedCatalog = isWomens ? catalog : catalog.filter((t) => t.leagueId !== 'esp.w.1' && t.leagueId !== 'eng.w.1');
      const currentSeason = Math.max(profile.activeSeasonYear || 2026, 2026);

      const CLUB_ALIASES = {
        'paris saint germain': 'paris saint germain',
        'psg': 'paris saint germain',
        'bayern de munich': 'bayern munich',
        'bayern munchen': 'bayern munich',
        'inter de milan': 'internazionale',
        'inter milan': 'internazionale',
        'inter': 'internazionale',
        'atletico de madrid': 'atletico madrid',
        'club atletico de madrid': 'atletico madrid',
        'monaco': 'as monaco',
        'milan': 'ac milan',
        'napoles': 'napoli',
        'oporto': 'fc porto',
        'porto': 'fc porto',
        'sporting de portugal': 'sporting cp',
        'sporting clube de portugal': 'sporting cp',
        'sporting lisboa': 'sporting cp',
        'dortmund': 'borussia dortmund',
        'leverkusen': 'bayer leverkusen',
        'bayer 04 leverkusen': 'bayer leverkusen',
        'bayer 04 leverkusen fussball': 'bayer leverkusen',
        '1 fsv mainz 05': 'mainz',
        'fsv mainz 05': 'mainz',
        'mainz 05': 'mainz',
        '1 cologne': 'fc cologne',
        '1 koln': 'fc cologne',
        'koln': 'fc cologne',
        'colonia': 'fc cologne',
        '1 colonia': 'fc cologne',
        'tsg 1899 hoffenheim': 'hoffenheim',
        '1899 hoffenheim': 'hoffenheim',
        'hamburger': 'hamburg',
        'hamburgo': 'hamburg',
        'olympique de marsella': 'marseille',
        'marsella': 'marseille',
        'olympique de lyon': 'lyon',
        'rennes': 'stade rennais',
        'athletic de bilbao': 'athletic club',
        'athletic bilbao': 'athletic club',
        'athletic club de bilbao': 'athletic club',
        'celta de vigo': 'celta vigo',
        'real club celta de vigo': 'celta vigo',
        'real celta de vigo': 'celta vigo',
        'celta': 'celta vigo',
        'celta de vigo b': 'celta fortuna',
        'real club celta de vigo b': 'celta fortuna',
        'celta b': 'celta fortuna',
        'racing de santander': 'racing santander',
        'real racing club de santander': 'racing santander',
        'deportivo de la coruna': 'deportivo',
        'real club deportivo de la coruna': 'deportivo',
        'man city': 'manchester city',
        'man utd': 'manchester united',
        'spurs': 'tottenham hotspur',
        'tottenham': 'tottenham hotspur',
        'real betis balompie': 'real betis',
        'betis': 'real betis',
        'espanyol de barcelona': 'espanyol',
        'real club deportivo espanyol de barcelona': 'espanyol',
        'real club deportivo espanyol': 'espanyol',
        'mallorca': 'mallorca',
        'real club deportivo mallorca': 'mallorca',
        'real sociedad de futbol': 'real sociedad',
        'rayo vallecano de madrid': 'rayo vallecano',
        'deportivo alaves': 'alaves',
        'real sporting de gijon': 'sporting gijon',
        'sporting de gijon': 'sporting gijon',
        'cultural y deportiva leonesa': 'cultural leonesa'
      };
      const EXT_HINTS = {
        'ajax': 'ned.1', 'psv': 'ned.1', 'psv eindhoven': 'ned.1', 'feyenoord': 'ned.1',
        'benfica': 'por.1', 'fc porto': 'por.1', 'sporting cp': 'por.1', 'braga': 'por.1',
        'al nassr': 'ksa.1', 'al hilal': 'ksa.1', 'al ittihad': 'ksa.1',
        'inter miami': 'usa.1', 'lafc': 'usa.1', 'la galaxy': 'usa.1',
        'river plate': 'arg.1', 'boca juniors': 'arg.1', 'racing club': 'arg.1',
        'flamengo': 'bra.1', 'palmeiras': 'bra.1', 'santos': 'bra.1', 'corinthians': 'bra.1',
        'galatasaray': 'tur.1', 'fenerbahce': 'tur.1', 'besiktas': 'tur.1',
        'celtic': 'sco.1', 'rangers': 'sco.1', 'club brugge': 'bel.1', 'anderlecht': 'bel.1',
        'real madrid castilla': 'rfef.1', 'barcelona atletic': 'rfef.1', 'bilbao athletic': 'rfef.1'
      };
      const NAT_ENTRIES = [
        { es: 'España', en: 'Spain', abbr: 'ESP', conf: 'uefa.nations', aliases: ['espana', 'la roja'], espnId: '860' },
        { es: 'Francia', en: 'France', abbr: 'FRA', conf: 'uefa.nations', aliases: ['les bleus'], espnId: '802' },
        { es: 'Alemania', en: 'Germany', abbr: 'GER', conf: 'uefa.nations', aliases: ['deutschland'], espnId: '810' },
        { es: 'Inglaterra', en: 'England', abbr: 'ENG', conf: 'uefa.nations', aliases: ['three lions'], espnId: '846' },
        { es: 'Portugal', en: 'Portugal', abbr: 'POR', conf: 'uefa.nations', aliases: [], espnId: '847' },
        { es: 'Italia', en: 'Italy', abbr: 'ITA', conf: 'uefa.nations', aliases: [], espnId: '824' },
        { es: 'Países Bajos', en: 'Netherlands', abbr: 'NED', conf: 'uefa.nations', aliases: ['holanda', 'holland'], espnId: '838' },
        { es: 'Bélgica', en: 'Belgium', abbr: 'BEL', conf: 'uefa.nations', aliases: ['belgica'], espnId: '785' },
        { es: 'Croacia', en: 'Croatia', abbr: 'CRO', conf: 'uefa.nations', aliases: [], espnId: '791' },
        { es: 'Suiza', en: 'Switzerland', abbr: 'SUI', conf: 'uefa.nations', aliases: [] },
        { es: 'Noruega', en: 'Norway', abbr: 'NOR', conf: 'uefa.nations', aliases: [] },
        { es: 'Dinamarca', en: 'Denmark', abbr: 'DEN', conf: 'uefa.nations', aliases: [] },
        { es: 'Argentina', en: 'Argentina', abbr: 'ARG', conf: 'conmebol.america', aliases: ['albiceleste'], espnId: '775' },
        { es: 'Brasil', en: 'Brazil', abbr: 'BRA', conf: 'conmebol.america', aliases: ['canarinha'], espnId: '797' },
        { es: 'Uruguay', en: 'Uruguay', abbr: 'URU', conf: 'conmebol.america', aliases: [], espnId: '856' },
        { es: 'Colombia', en: 'Colombia', abbr: 'COL', conf: 'conmebol.america', aliases: [], espnId: '790' },
        { es: 'Chile', en: 'Chile', abbr: 'CHI', conf: 'conmebol.america', aliases: [] },
        { es: 'Ecuador', en: 'Ecuador', abbr: 'ECU', conf: 'conmebol.america', aliases: [] },
        { es: 'Estados Unidos', en: 'United States', abbr: 'USA', conf: 'fifa.world', aliases: ['eeuu', 'usmnt'], espnId: '853' },
        { es: 'México', en: 'Mexico', abbr: 'MEX', conf: 'fifa.world', aliases: [], espnId: '833' },
        { es: 'Marruecos', en: 'Morocco', abbr: 'MAR', conf: 'fifa.world', aliases: [], espnId: '835' },
        { es: 'Japón', en: 'Japan', abbr: 'JPN', conf: 'fifa.world', aliases: ['japon'] },
        { es: 'Corea del Sur', en: 'South Korea', abbr: 'KOR', conf: 'fifa.world', aliases: [] }
      ];

      const normKey = (raw) => {
        const s = String(raw || '').trim().toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '')
          .replace(/[.'\"()\-_/]+/g, ' ')
          .replace(/\s+/g, ' ')
          .replace(/\b(f c|fc|c f|cf|s a d|sad|a s|s s c|ssc|s d|sd|u d|ud|c d|cd|r c d|rcd|r c|rc|a c|ac|afc|sc|sv|tsg|vfb|vfl|fsv|s l|sl|real club deportivo|real club|club deportivo|balompie|fussball|de futbol|seleccion de futbol de|seleccion de|seleccion)\b/g, ' ')
          .replace(/\s+/g, ' ').trim();
        return CLUB_ALIASES[s] || s;
      };
      const compactKey = (raw) => normKey(raw)
        .replace(/\b(club|de|del|la|las|los|04|05|07|96|98|1899|1909|1)\b/g, ' ')
        .replace(/\s+/g, ' ').trim();
      const isYouth = (raw) => {
        const low = String(raw || '').toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
        return /\b(sub-?[1-2]\d|u-?[1-2]\d|youth|reserves?|espoirs|juvenil|cadete|infantil|alevin|benjamin|cantera)\b/.test(low);
      };
      const findCatalog = (name, prefLg = '') => {
        const k = normKey(name);
        if (!k) return null;
        const exact = scopedCatalog.filter((t) => normKey(t.name) === k || normKey(t.shortName) === k);
        if (exact.length) {
          return exact.find((t) => t.leagueId === prefLg)
            || exact.find((t) => !FF.Competitions.get(t.leagueId).isCup && !t.isRfef)
            || exact.find((t) => !FF.Competitions.get(t.leagueId).isCup)
            || exact[0];
        }
        const ck = compactKey(name);
        if (ck.length >= 4) {
          const compact = scopedCatalog.filter((t) => compactKey(t.name) === ck || compactKey(t.shortName) === ck);
          if (compact.length) {
            return compact.find((t) => t.leagueId === prefLg)
              || compact.find((t) => !FF.Competitions.get(t.leagueId).isCup && !t.isRfef)
              || compact.find((t) => !FF.Competitions.get(t.leagueId).isCup)
              || compact[0];
          }
        }
        if (k.length < 4) return null;
        const part = scopedCatalog.filter((t) => {
          const a = normKey(t.name);
          const b = normKey(t.shortName);
          return (a.length >= 4 && (a.includes(k) || k.includes(a))) || (b.length >= 4 && (b.includes(k) || k.includes(b)));
        });
        return part.find((t) => t.leagueId === prefLg)
          || part.find((t) => !FF.Competitions.get(t.leagueId).isCup && !t.isRfef)
          || part[0] || null;
      };
      const findNat = (name) => {
        const cleaned = String(name || '').replace(/\b(olympic|olimpic[ao]|u-?\d+|sub-?\d+|youth|reserves?|espoirs)\b/gi, '').trim();
        const k = normKey(cleaned.length ? cleaned : name);
        return NAT_ENTRIES.find((n) => normKey(n.es) === k || normKey(n.en) === k || n.aliases.some((a) => normKey(a) === k))
          || NAT_ENTRIES.find((n) => k.length >= 3 && (normKey(n.es).includes(k) || normKey(n.en).includes(k)));
      };

      const played = [];
      for (const grp of profile.career || []) {
        const kind = String(grp.kindLabel || '').toLowerCase();
        if (kind === 'clubes') {
          for (const e of grp.entries || []) if (e.team) played.push({ entry: e, isNat: false });
        } else if (kind === 'selección' || kind === 'seleccion') {
          for (const e of grp.entries || []) if (e.team && !isYouth(e.team)) played.push({ entry: e, isNat: true });
        }
      }

      const toSearch = [];
      for (const item of played) {
        if (item.isNat) {
          const nat = findNat(item.entry.team);
          if (nat && !nat.espnId) {
            toSearch.push({ orig: item.entry.team, q: nat.en });
          }
        } else {
          const cat = findCatalog(item.entry.team);
          const hk = normKey(item.entry.team);
          const hasHint = EXT_HINTS[hk] || Object.keys(EXT_HINTS).some((x) => hk.includes(x) || x.includes(hk));
          if (!cat && !hasHint && !isYouth(item.entry.team)) {
            toSearch.push({ orig: item.entry.team, q: compactKey(item.entry.team) || item.entry.team });
          }
        }
      }
      const remoteMap = {};
      if (toSearch.length) {
        const uniq = [...new Map(toSearch.map((x) => [x.orig, x])).values()]
          .sort((a, b) => (/\b[bc]\b/i.test(a.orig) ? 1 : 0) - (/\b[bc]\b/i.test(b.orig) ? 1 : 0))
          .slice(0, 10);
        await Promise.all(uniq.map(async (u) => {
          const found = await FF.EspnService.searchTeams(u.q).catch(() => []);
          const pick = found.find((c) => normKey(c.name) === normKey(u.q) || normKey(c.shortName) === normKey(u.q) || compactKey(c.name) === compactKey(u.q)) || found[0];
          if (pick) remoteMap[u.orig] = pick;
        }));
      }

      const merged = [];
      const upsert = (cand) => {
        const ck = normKey(cand.teamName);
        const cCompact = compactKey(cand.teamName);
        const idx = merged.findIndex((o) => (o.isNational === cand.isNational && (normKey(o.teamName) === ck || (cCompact.length >= 4 && compactKey(o.teamName) === cCompact))) || (cand.clubId && o.clubId === cand.clubId && o.leagueId === cand.leagueId));
        if (idx >= 0) {
          const prev = merged[idx];
          const starts = [prev.startYear, cand.startYear].filter((v) => v != null);
          const ends = [prev.endYear, cand.endYear].filter((v) => v != null);
          const appVals = [prev.apps, cand.apps].filter((v) => v != null);
          const goalVals = [prev.goals, cand.goals].filter((v) => v != null);
          merged[idx] = {
            ...prev,
            teamName: (!prev.active && cand.active && cand.teamName) ? cand.teamName : prev.teamName,
            leagueId: prev.leagueId || cand.leagueId,
            leagueName: prev.leagueName || cand.leagueName,
            clubId: prev.clubId || cand.clubId,
            teamLogo: prev.teamLogo || cand.teamLogo,
            startYear: starts.length ? Math.min(...starts) : null,
            endYear: ends.length ? Math.max(...ends) : null,
            active: prev.active || cand.active,
            apps: appVals.length ? appVals.reduce((a, b) => a + b, 0) : null,
            goals: goalVals.length ? goalVals.reduce((a, b) => a + b, 0) : null
          };
        } else {
          merged.push(cand);
        }
      };

      const actCat = profile.clubName ? findCatalog(profile.clubName, profile.activeLeagueId) : null;
      if (profile.clubName || profile.activeLeagueId) {
        const actLg = profile.activeLeagueId;
        const actName = profile.clubName || FF.EspnService.leagueDisplayName(actLg);
        const actLogo = actCat?.logo || (profile.clubId && /^\d+$/.test(String(profile.clubId)) ? `https://a.espncdn.com/i/teamlogos/soccer/500/${profile.clubId}.png` : '');
        upsert({
          id: `scope_${actLg}_${profile.clubId || normKey(actName)}`,
          teamName: actName,
          leagueId: actLg,
          leagueName: profile.isRfef ? '1ª / 2ª RFEF' : FF.EspnService.leagueDisplayName(actLg),
          clubId: profile.clubId || actCat?.id || null,
          teamLogo: actLogo,
          startYear: null,
          endYear: profile.activeSeasonYear,
          isNational: FF.Competitions.NATIONAL.some((c) => c.id === actLg),
          active: true,
          apps: null,
          goals: null
        });
      }

      for (const { entry, isNat } of played) {
        const sy = /^\d{4}$/.test(String(entry.startYear || '').trim()) ? Number(entry.startYear.trim()) : null;
        const ey = /^\d{4}$/.test(String(entry.endYear || '').trim()) ? Number(entry.endYear.trim()) : (entry.active ? currentSeason : sy);
        if (isNat) {
          const nat = findNat(entry.team);
          const rawTeam = entry.team;
          const isFrance = nat?.es === 'Francia' || /franc/i.test(rawTeam);
          const resolvedNat = nat || (isFrance ? findNat('Francia') : (/aleman|germany/i.test(rawTeam) ? findNat('Alemania') : (/argentin/i.test(rawTeam) ? findNat('Argentina') : (/brasil|brazil/i.test(rawTeam) ? findNat('Brasil') : (/inglaterr|england/i.test(rawTeam) ? findNat('Inglaterra') : (/portug/i.test(rawTeam) ? findNat('Portugal') : (/ital/i.test(rawTeam) ? findNat('Italia') : null)))))));
          const disp = resolvedNat?.es || rawTeam.replace(/^selecci[oó]n\s+de\s+(f[uú]tbol\s+de\s+)?/i, '').trim();
          const lg = resolvedNat?.conf || 'fifa.world';
          const abbr = (resolvedNat?.abbr || 'esp').toLowerCase();
          const espnId = resolvedNat?.espnId || (isFrance ? '802' : (/aleman|germany/i.test(rawTeam) ? '810' : (/argentin/i.test(rawTeam) ? '775' : (/brasil|brazil/i.test(rawTeam) ? '797' : (/inglaterr|england/i.test(rawTeam) ? '846' : (/portug/i.test(rawTeam) ? '847' : (/ital/i.test(rawTeam) ? '824' : '')))))));
          const logo = espnId ? `https://a.espncdn.com/i/teamlogos/soccer/500/${espnId}.png` : `https://a.espncdn.com/i/teamlogos/countries/500/${abbr}.png`;
          upsert({
            id: `scope_nat_${normKey(disp)}`,
            teamName: disp,
            leagueId: lg,
            leagueName: `Selección · ${FF.EspnService.leagueDisplayName(lg)}`,
            clubId: null,
            teamLogo: logo,
            startYear: sy,
            endYear: ey,
            isNational: true,
            active: !!entry.active,
            apps: entry.apps ?? null,
            goals: entry.goals ?? null
          });
        } else {
          const cat = findCatalog(entry.team);
          const rem = remoteMap[entry.team];
          const hk = normKey(entry.team);
          const hintLg = EXT_HINTS[hk] || (Object.entries(EXT_HINTS).find(([k]) => hk.includes(k) || k.includes(hk)) || [])[1] || '';
          const lg = (cat && !FF.Competitions.get(cat.leagueId).isCup) ? cat.leagueId
            : (rem?.leagueId && !FF.Competitions.get(rem.leagueId).isCup) ? rem.leagueId
              : hintLg || cat?.leagueId || rem?.leagueId || '';
          const cid = cat?.id || rem?.id || null;
          const logo = cat?.logo || rem?.logo || (cid && /^\d+$/.test(String(cid)) ? `https://a.espncdn.com/i/teamlogos/soccer/500/${cid}.png` : '');
          upsert({
            id: `scope_club_${normKey(entry.team)}_${lg || 'hist'}`,
            teamName: (cat && (normKey(cat.name) === normKey(entry.team) || (compactKey(cat.name).length >= 4 && compactKey(cat.name) === compactKey(entry.team)))) ? cat.name : entry.team,
            leagueId: lg,
            leagueName: lg ? FF.EspnService.leagueDisplayName(lg) : 'Club histórico',
            clubId: cid,
            teamLogo: logo,
            startYear: sy,
            endYear: ey,
            isNational: false,
            active: !!entry.active,
            apps: entry.apps ?? null,
            goals: entry.goals ?? null
          });
        }
      }

      merged.sort((a, b) => {
        const aTop = a.active && !a.isNational ? 1 : 0;
        const bTop = b.active && !b.isNational ? 1 : 0;
        if (aTop !== bTop) return bTop - aTop;
        if (a.isNational !== b.isNational) return a.isNational ? 1 : -1;
        return (b.endYear ?? b.startYear ?? 0) - (a.endYear ?? a.startYear ?? 0);
      });

      const activeOpt = merged.find((o) => o.leagueId === profile.activeLeagueId && (!profile.clubName || normKey(o.teamName) === normKey(profile.clubName))) || merged[0] || null;
      const validYears = this.yearsForScopeOption(activeOpt, profile.activeSeasonYear, currentSeason);
      const validLeagues = [...new Set(merged.map((o) => o.leagueId).filter(Boolean))];
      return {
        ...profile,
        availableLeagues: validLeagues.length ? validLeagues : (profile.activeLeagueId ? [profile.activeLeagueId] : []),
        availableYears: validYears,
        activeScopeId: activeOpt?.id || '',
        scopeOptions: merged
      };
    },
    async openPlayer(playerId, name, leagueHint = '', yearHint = null, clubIdHint = null, clubNameHint = '') {
      const idStr = String(playerId || '');
      const isRfefPlayer = idStr.startsWith('fm:') || idStr.startsWith('tsdb:') || String(leagueHint).startsWith('rfef');
      if (isRfefPlayer) {
        const fmId = idStr.startsWith('fm:') ? idStr.slice(3) : '';
        const fmPhoto = /^\d+$/.test(fmId) ? `https://images.fotmob.com/image_resources/playerimages/${fmId}.png` : '';
        const media = await FF.PlayerMediaService.resolveMediaAndCareer(name, clubNameHint);
        const fmOk = fmPhoto ? await FF.PlayerMediaService.probeImage(fmPhoto) : false;
        const primary = fmOk ? fmPhoto : (media.photoUrl || fmPhoto);
        const fallback = media.fallbackPhotoUrl || (primary !== fmPhoto ? fmPhoto : '');
        return this.enrichPlayedScopeOptions({
          id: idStr || `rfef:${name}`,
          name,
          photoUrl: primary,
          fallbackPhotoUrl: fallback,
          clubId: clubIdHint,
          clubName: clubNameHint || media.clubHint || '',
          nationality: media.nationalityHint || '',
          age: null,
          position: '',
          activeLeagueId: leagueHint || 'rfef.1',
          activeSeasonYear: yearHint || 2026,
          availableLeagues: [leagueHint || 'rfef.1'],
          availableYears: [2026],
          stats: null,
          career: media.career || [],
          isRfef: true
        });
      }
      const [profile, media] = await Promise.all([
        FF.EspnService.loadPlayerProfile(playerId, name, leagueHint, yearHint, clubIdHint, clubNameHint),
        FF.PlayerMediaService.resolveMediaAndCareer(name, clubNameHint)
      ]);
      const primary = media.photoUrl || profile.photoUrl;
      const fallback = media.fallbackPhotoUrl || (primary !== profile.photoUrl ? profile.photoUrl : '');
      return this.enrichPlayedScopeOptions({
        ...profile,
        photoUrl: primary,
        fallbackPhotoUrl: fallback,
        clubName: profile.clubName || media.clubHint,
        nationality: profile.nationality || media.nationalityHint,
        career: media.career
      });
    },
    async loadTeamDetail(teamId, teamName, leagueId) {
      if (String(teamId).startsWith('rfef') || String(leagueId).startsWith('rfef')) {
        const effLeague = String(leagueId).startsWith('rfef') ? leagueId : 'rfef.1';
        const numId = String(teamId).split('-').pop();
        const [bundle, fmSquad] = await Promise.all([
          FF.RfefService.loadRfefSeason(effLeague),
          FF.PlayerMediaService.tryLoadFotMobTeamSquad(numId, teamName).catch(() => [])
        ]);
        const squad = fmSquad.length
          ? fmSquad
          : await FF.PlayerMediaService.fetchTheSportsDbTeamRoster(teamName).catch(() => []);
        return {
          id: teamId,
          name: teamName,
          logo: FF.RfefService.teamLogo(numId),
          leagueId: effLeague,
          standingSummary: effLeague === 'rfef.2' ? '2ª RFEF · Federación' : '1ª RFEF · Federación',
          events: bundle.events.filter((e) => e.home.id === teamId || e.away.id === teamId),
          squad,
          isRfef: true
        };
      }
      return FF.EspnService.teamDetail(teamId, leagueId);
    }
  };
})(window.FF);
