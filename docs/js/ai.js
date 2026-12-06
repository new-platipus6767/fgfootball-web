window.FF = window.FF || {};

(function (FF) {
  const STOP_WORDS = new Set([
    'cuando', 'juega', 'jugara', 'juegan', 'juegue', 'proximo', 'proxima', 'partido', 'partidos',
    'contra', 'quien', 'donde', 'como', 'esta', 'estan', 'va', 'van', 'horario', 'hora', 'dia',
    'fecha', 'resultado', 'resultados', 'clasificacion', 'tabla', 'puntos', 'goles', 'goleador',
    'pichichi', 'asistencias', 'fichajes', 'noticias', 'equipo', 'club', 'seleccion', 'liga',
    'primera', 'segunda', 'rfef', 'copa', 'del', 'las', 'los', 'una', 'uno', 'para', 'con',
    'por', 'que', 'cual', 'dime', 'dame', 'sobre', 'app', 'usar', 'funciona', 'puedo',
    'hacer', 'ver', 'hoy', 'manana', 'ayer', 'semana', 'este', 'favoritos'
  ]);

  const CLUB_NICKNAMES = [
    ['pucela', 'Real Valladolid'],
    ['el pueda', 'Real Valladolid'],
    ['del pueda', 'Real Valladolid'],
    ['al pueda', 'Real Valladolid'],
    ['puzela', 'Real Valladolid'],
    ['pusela', 'Real Valladolid'],
    ['blanquivioletas', 'Real Valladolid'],
    ['valladolid', 'Real Valladolid'],
    ['atleti', 'Atlético Madrid'],
    ['colchoneros', 'Atlético Madrid'],
    ['indios', 'Atlético Madrid'],
    ['barca', 'Barcelona'],
    ['cules', 'Barcelona'],
    ['blaugrana', 'Barcelona'],
    ['culer', 'Barcelona'],
    ['merengues', 'Real Madrid'],
    ['vikingos', 'Real Madrid'],
    ['madridistas', 'Real Madrid'],
    ['leones', 'Athletic Club'],
    ['athletic bilbao', 'Athletic Club'],
    ['txuri urdin', 'Real Sociedad'],
    ['txuriurdin', 'Real Sociedad'],
    ['la real', 'Real Sociedad'],
    ['verdiblancos', 'Real Betis'],
    ['betis', 'Real Betis'],
    ['nervion', 'Sevilla'],
    ['palanganas', 'Sevilla'],
    ['che', 'Valencia'],
    ['valencianistas', 'Valencia'],
    ['murcielagos', 'Valencia'],
    ['submarino amarillo', 'Villarreal'],
    ['groguets', 'Villarreal'],
    ['pericos', 'Espanyol'],
    ['periquitos', 'Espanyol'],
    ['bermellones', 'Mallorca'],
    ['azulones', 'Getafe'],
    ['franjirrojos', 'Rayo Vallecano'],
    ['rayo', 'Rayo Vallecano'],
    ['celestes', 'Celta Vigo'],
    ['celta', 'Celta Vigo'],
    ['rojillos', 'Osasuna'],
    ['babazorros', 'Alavés'],
    ['alaves', 'Alavés'],
    ['pio pio', 'Las Palmas'],
    ['pepineros', 'Leganés'],
    ['leganes', 'Leganés'],
    ['granotas', 'Levante'],
    ['manos', 'Real Zaragoza'],
    ['zaragoza', 'Real Zaragoza'],
    ['sporting', 'Sporting Gijón'],
    ['gijon', 'Sporting Gijón'],
    ['carbayones', 'Real Oviedo'],
    ['oviedo', 'Real Oviedo'],
    ['santander', 'Racing Santander'],
    ['racing', 'Racing Santander'],
    ['depor', 'Deportivo'],
    ['coruna', 'Deportivo'],
    ['cultu', 'Cultural Leonesa'],
    ['leonesa', 'Cultural Leonesa'],
    ['cultural', 'Cultural Leonesa'],
    ['jabatos', 'Mirandés'],
    ['mirandes', 'Mirandés'],
    ['burgos', 'Burgos'],
    ['ponfe', 'Ponferradina'],
    ['ponferradina', 'Ponferradina'],
    ['unionistas', 'Unionistas'],
    ['zamora', 'Zamora'],
    ['numancia', 'Numancia'],
    ['segoviana', 'Gimnástica Segoviana'],
    ['avila', 'Real Ávila'],
    ['boquerones', 'Málaga'],
    ['malaga', 'Málaga'],
    ['nazaries', 'Granada'],
    ['cadiz', 'Cádiz'],
    ['almeria', 'Almería'],
    ['elche', 'Elche'],
    ['franjiverdes', 'Elche'],
    ['tenerife', 'Tenerife'],
    ['chicharreros', 'Tenerife'],
    ['castilla', 'Real Madrid Castilla'],
    ['barca atletic', 'Barcelona Atlètic'],
    ['la roja', 'España'],
    ['espanola', 'España'],
    ['albiceleste', 'Argentina'],
    ['canarinha', 'Brasil'],
    ['psg', 'Paris Saint-Germain'],
    ['city', 'Manchester City'],
    ['united', 'Manchester United'],
    ['barcelona', 'Barcelona'],
    ['real madrid', 'Real Madrid']
  ];

  const SYSTEM_INSTRUCTION = [
    'Eres el Asistente IA oficial de FGFootBall. Responde SIEMPRE en español, muy directo, breve y fácil de entender.',
    'REGLAS DE ESTILO (OBLIGATORIAS):',
    '- Máximo 2 a 4 líneas cortas o viñetas breves (•). Cero rodeos, cero introducciones ni despedidas largas.',
    '- Empieza directamente con el dato exacto que pide el usuario.',
    '- Usa los [DATOS EN DIRECTO DE FGFOOTBALL] cuando existan (equipos, jugadores, partidos, horarios peninsulares, resultados y tabla). Si falta un dato, dilo en una línea corta sin tutoriales.',
    '- Nunca inventes marcadores, horarios ni fichajes.',
    '- Solo explica pestañas o menús de la app si el usuario pregunta cómo usar FGFootBall.'
  ].join('\n');

  function editDistance(a, b) {
    const m = a.length;
    const n = b.length;
    if (!m) return n;
    if (!n) return m;
    const dp = Array.from({ length: n + 1 }, (_, i) => i);
    for (let i = 1; i <= m; i++) {
      let prev = dp[0];
      dp[0] = i;
      for (let j = 1; j <= n; j++) {
        const tmp = dp[j];
        const cost = a[i - 1] === b[j - 1] ? 0 : 1;
        dp[j] = Math.min(dp[j] + 1, dp[j - 1] + 1, prev + cost);
        prev = tmp;
      }
    }
    return dp[n];
  }

  function normalize(raw) {
    return String(raw || '')
      .trim()
      .toLowerCase()
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '');
  }

  function formatSpainDateTime(epochMs, fallbackText) {
    if (!epochMs || epochMs <= 0) return fallbackText || 'Por confirmar';
    try {
      return new Intl.DateTimeFormat('es-ES', {
        timeZone: 'Europe/Madrid',
        weekday: 'short',
        day: '2-digit',
        month: '2-digit',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit'
      }).format(new Date(epochMs));
    } catch {
      return new Date(epochMs).toLocaleString('es-ES');
    }
  }

  function formatEventLine(ev) {
    const dt = formatSpainDateTime(ev.epochMs, ev.statusDetail);
    let scorePart = `PRÓXIMO (${dt})`;
    if (ev.state === 'LIVE') {
      scorePart = `EN DIRECTO ${ev.home.score}-${ev.away.score} (${ev.clock || ev.statusDetail || ''})`;
    } else if (ev.state === 'POST') {
      scorePart = `FINAL ${ev.home.score}-${ev.away.score}`;
    }
    const venuePart = ev.venue ? ` · Estadio: ${ev.venue}` : '';
    const compPart = ev.leagueName ? ` [${ev.leagueName}]` : '';
    return `- ${ev.home.name} vs ${ev.away.name} | ${scorePart}${compPart}${venuePart}`;
  }

  async function buildGroundedContext(query, activeLeagueId, teamCatalog) {
    const normQuery = normalize(query);
    const aliasMatches = [];
    for (const [alias, canonical] of CLUB_NICKNAMES) {
      const re = new RegExp(`\\b${alias.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}\\b`);
      if (re.test(normQuery) || normQuery.includes(alias)) {
        aliasMatches.push(canonical);
      }
    }

    const tokens = normQuery
      .split(/[^a-z0-9]+/)
      .filter((t) => t.length >= 3 && !STOP_WORDS.has(t));

    const candidates = new Map();
    const consider = (team, score) => {
      const key = `${team.leagueId}:${team.id}`;
      const prev = candidates.get(key);
      if (!prev || score > prev.score) {
        candidates.set(key, { team, score });
      }
    };

    const catalog = (teamCatalog && teamCatalog.length)
      ? teamCatalog
      : await FF.RfefService.loadTeamCatalog().catch(() => []);

    for (const team of catalog) {
      if (team.isYouth) continue;
      const tName = normalize(team.name);
      const tShort = normalize(team.shortName);
      const tAliases = normalize(team.aliases || '');
      let score = 0;

      for (const canonical of aliasMatches) {
        const cNorm = normalize(canonical);
        if (tName === cNorm || tShort === cNorm) score += 100;
        else if (tName.includes(cNorm) || cNorm.includes(tName) || tShort.includes(cNorm)) score += 75;
      }

      if (tokens.length) {
        const matchedTokens = tokens.filter((tok) =>
          tName.includes(tok) || tShort.includes(tok) || tAliases.includes(tok)
        ).length;
        if (matchedTokens > 0) {
          score += matchedTokens * 25;
          if (tokens.some((tok) => tok === tName || tok === tShort)) score += 45;
        }
      }

      if (score > 0) {
        const leagueBonus = (team.leagueId === 'esp.1' || team.leagueId === 'esp.2' || team.leagueId === 'rfef.1' || team.leagueId === 'rfef.2')
          ? 8
          : (team.leagueId === 'esp.copa_del_rey' ? 2 : 4);
        consider(team, score + leagueBonus);
      }
    }

    if (candidates.size === 0 && tokens.length) {
      const fuzzyCanonicals = [];
      for (const tok of tokens) {
        if (tok.length < 4) continue;
        const hasArticle = normQuery.includes(`el ${tok}`) || normQuery.includes(`del ${tok}`) || normQuery.includes(`al ${tok}`);
        const maxDist = (tok.length >= 5 && hasArticle) ? 2 : 1;
        let bestDist = Infinity;
        let bestCanonical = null;
        for (const [alias, canonical] of CLUB_NICKNAMES) {
          if (alias.includes(' ') || alias.length < 4) continue;
          if (Math.abs(tok.length - alias.length) > maxDist) continue;
          const dist = editDistance(tok, alias);
          if (dist <= maxDist && (hasArticle || tok[0] === alias[0]) && dist < bestDist) {
            bestDist = dist;
            bestCanonical = canonical;
          }
        }
        if (bestCanonical) fuzzyCanonicals.push(bestCanonical);
      }
      if (fuzzyCanonicals.length) {
        for (const team of catalog) {
          if (team.isYouth) continue;
          const tName = normalize(team.name);
          const tShort = normalize(team.shortName);
          for (const canonical of fuzzyCanonicals) {
            const cNorm = normalize(canonical);
            if (tName === cNorm || tShort === cNorm || tName.includes(cNorm)) {
              const leagueBonus = (team.leagueId === 'esp.1' || team.leagueId === 'esp.2' || team.leagueId === 'rfef.1' || team.leagueId === 'rfef.2') ? 8 : 4;
              consider(team, 85 + leagueBonus);
            }
          }
        }
      }
    }

    if (candidates.size === 0 && (aliasMatches.length || tokens.length)) {
      const probe = aliasMatches[0] || tokens.join(' ');
      const liveFound = await FF.Repo.searchTeams(probe).catch(() => []);
      liveFound.slice(0, 4).forEach((team, idx) => consider(team, 60 - idx * 5));
    }

    const sortedTeams = [...candidates.values()]
      .sort((a, b) => b.score - a.score)
      .map((x) => x.team)
      .filter((t, idx, arr) => arr.findIndex((o) => normalize(o.name) === normalize(t.name) && o.id === t.id) === idx)
      .slice(0, 3);

    const wantsStandings = /clasificacion|tabla|puntos|puesto|lider|como va|como esta|posicion|en liga|temporada|racha|ascenso|descenso|playoff/.test(normQuery);
    const wantsStats = /pichichi|goleador|asist|estadistic/.test(normQuery);
    const wantsToday = /hoy|directo|ahora|jornada/.test(normQuery);
    const isAppGuide = /pizarra|como uso|como sigo|favorit|traduzco|donde veo|cuenta|comparador/.test(normQuery);
    const wantsPlayer = !isAppGuide && (/en que equipo|donde juega|equipo juega|club juega|jugador|futbolista|trayectoria|edad|posicion/.test(normQuery) || (sortedTeams.length === 0 && tokens.length > 0 && !wantsStandings && !wantsToday));

    let requestedLeague = activeLeagueId || 'esp.1';
    if (/2 rfef|segunda rfef|segunda federacion/.test(normQuery)) requestedLeague = 'rfef.2';
    else if (/1 rfef|primera rfef|primera federacion/.test(normQuery)) requestedLeague = 'rfef.1';
    else if (/hypermotion|segunda division/.test(normQuery)) requestedLeague = 'esp.2';
    else if (/champions/.test(normQuery)) requestedLeague = 'uefa.champions';
    else if (/premier/.test(normQuery)) requestedLeague = 'eng.1';
    else if (/laliga|primera division/.test(normQuery)) requestedLeague = 'esp.1';

    const primaryTeamLeague = sortedTeams[0]?.leagueId;
    const standingsLeague = (primaryTeamLeague && primaryTeamLeague !== 'esp.copa_del_rey') ? primaryTeamLeague : requestedLeague;

    const [teamPairs, standingsPair, leaders, homePair, playerHits] = await Promise.all([
      Promise.all(sortedTeams.slice(0, 2).map((team) =>
        FF.Repo.loadTeamDetail(team.id, team.name, team.leagueId)
          .then((detail) => ({ team, detail }))
          .catch(() => null)
      )),
      (wantsStandings || sortedTeams.length > 0) ? FF.Repo.loadStandingsAndGames(standingsLeague).catch(() => null) : Promise.resolve(null),
      wantsStats ? FF.Repo.loadLeagueLeaders(requestedLeague).catch(() => null) : Promise.resolve(null),
      (wantsToday || (sortedTeams.length === 0 && !wantsStandings && !wantsStats && !wantsPlayer))
        ? FF.Repo.loadHomeScoreboard(requestedLeague).catch(() => null)
        : Promise.resolve(null),
      (wantsPlayer && tokens.length && FF.Repo.searchPlayersEnriched)
        ? FF.Repo.searchPlayersEnriched(tokens.join(' ')).then((l) => (l || []).slice(0, 3)).catch(() => [])
        : Promise.resolve([])
    ]);

    const validDetails = teamPairs.filter(Boolean);
    const matchedMatches = [];
    const lines = [];

    for (const { detail } of validDetails) {
      const compName = FF.Competitions.get(detail.leagueId).name;
      lines.push(`CLUB: ${detail.name} (${compName})`);
      if (detail.standingSummary) lines.push(`Situación en tabla: ${detail.standingSummary}`);
      const events = detail.events || [];
      const live = events.filter((e) => e.state === 'LIVE');
      const upcoming = events
        .filter((e) => e.state === 'PRE' || (e.state === 'UNKNOWN' && e.epochMs > Date.now()))
        .sort((a, b) => (a.epochMs || Number.MAX_SAFE_INTEGER) - (b.epochMs || Number.MAX_SAFE_INTEGER));
      const recent = events
        .filter((e) => e.state === 'POST')
        .sort((a, b) => (b.epochMs || 0) - (a.epochMs || 0));

      if (live.length) {
        lines.push('Partido EN DIRECTO:');
        live.forEach((ev) => {
          lines.push(formatEventLine(ev));
          matchedMatches.push(ev);
        });
      }
      if (upcoming.length) {
        lines.push('Próximos partidos:');
        upcoming.slice(0, 4).forEach((ev) => {
          lines.push(formatEventLine(ev));
          if (matchedMatches.length < 4) matchedMatches.push(ev);
        });
      } else {
        lines.push(`Próximos partidos: No hay próximos partidos fechados todavía en el calendario actual.`);
      }
      if (recent.length) {
        lines.push('Últimos resultados:');
        recent.slice(0, 3).forEach((ev) => {
          lines.push(formatEventLine(ev));
          if (!live.length && !upcoming.length && matchedMatches.length < 2) matchedMatches.push(ev);
        });
      }
      if (detail.squad?.length) {
        const top = [...detail.squad]
          .sort((a, b) => (b.stats?.goals || 0) - (a.stats?.goals || 0))
          .slice(0, 5)
          .map((p) => (p.stats?.goals > 0 ? `${p.name} (${p.stats.goals} goles)` : p.name));
        lines.push(`Jugadores destacados: ${top.join(', ')}`);
      }
      lines.push('');
    }

    if (standingsPair && standingsPair[0]?.rows?.length) {
      const st = standingsPair[0];
      const matchedNorms = sortedTeams.map((t) => ({ norm: normalize(t.name), id: t.id }));
      const highlighted = st.rows.filter((r) => {
        const rn = normalize(r.name);
        return matchedNorms.some((m) => r.id === m.id || rn === m.norm || rn.includes(m.norm) || m.norm.includes(rn));
      });
      highlighted.forEach((r) => {
        lines.push(`POSICIÓN EXACTA DE ${r.name} EN ${FF.Competitions.get(st.leagueId).name}: ${r.rank}º de ${st.rows.length} — ${r.points} pts (${r.played} PJ, ${r.wins}G-${r.draws}E-${r.losses}P, DG ${r.gd})`);
      });
      const idxs = new Set();
      st.rows.slice(0, 8).forEach((_, i) => idxs.add(i));
      highlighted.forEach((hr) => {
        const i = st.rows.indexOf(hr);
        if (i >= 0) {
          for (let k = Math.max(0, i - 2); k <= Math.min(st.rows.length - 1, i + 2); k++) idxs.add(k);
        }
      });
      lines.push(`CLASIFICACIÓN ${FF.Competitions.get(st.leagueId).name} ${st.groupName || ''}:`);
      [...idxs].sort((a, b) => a - b).forEach((i) => {
        const r = st.rows[i];
        lines.push(`${r.rank}. ${r.name} — ${r.points} pts (${r.played} PJ, ${r.wins}G-${r.draws}E-${r.losses}P, DG ${r.gd})`);
      });
      lines.push('');
    }

    if (leaders) {
      if (leaders.scorers?.length) {
        lines.push(`MÁXIMOS GOLEADORES (${FF.Competitions.get(requestedLeague).name}):`);
        leaders.scorers.slice(0, 6).forEach((s, idx) => {
          lines.push(`${idx + 1}. ${s.name} (${s.team}): ${Math.round(s.value)} goles`);
        });
        lines.push('');
      }
      if (leaders.assisters?.length) {
        lines.push('MÁXIMOS ASISTENTES:');
        leaders.assisters.slice(0, 5).forEach((a, idx) => {
          lines.push(`${idx + 1}. ${a.name} (${a.team}): ${Math.round(a.value)} asistencias`);
        });
        lines.push('');
      }
    }

    if (playerHits?.length) {
      lines.push('FUTBOLISTAS ENCONTRADOS EN TIEMPO REAL:');
      playerHits.forEach((p) => {
        const compN = FF.Competitions.get(p.defaultLeague).name;
        lines.push(`- ${p.name}${p.detail ? ` — ${p.detail}` : ''} (${compN})`);
      });
      lines.push('');
    }

    if (homePair && Array.isArray(homePair[0]) && homePair[0].length) {
      lines.push(`PARTIDOS DE LA JORNADA EN ${FF.Competitions.get(requestedLeague).name}:`);
      homePair[0].slice(0, 8).forEach((ev) => {
        lines.push(formatEventLine(ev));
        if (matchedMatches.length < 4) matchedMatches.push(ev);
      });
    }

    const labelParts = [];
    if (validDetails.length) labelParts.push(validDetails.map((d) => d.detail.name).join(', '));
    if (playerHits?.[0]?.name) labelParts.push(playerHits[0].name);
    if (wantsStandings || sortedTeams.length > 0) labelParts.push(`Clasificación ${FF.Competitions.get(standingsLeague).shortName}`);
    if (wantsStats) labelParts.push('Estadísticas');

    const dedupMatches = [];
    const seenIds = new Set();
    for (const m of matchedMatches) {
      if (m?.id && !seenIds.has(m.id)) {
        seenIds.add(m.id);
        dedupMatches.push(m);
      }
    }

    return {
      promptContext: lines.join('\n').trim(),
      matchedTeams: validDetails.map((d) => d.team),
      matchedMatches: dedupMatches.slice(0, 3),
      contextLabel: [...new Set(labelParts)].join(' · '),
      validDetails
    };
  }

  function buildLocalFallbackReply(query, grounded) {
    const nq = normalize(query);
    if (grounded.validDetails?.length) {
      return grounded.validDetails.map(({ detail }) => {
        const compName = FF.Competitions.get(detail.leagueId).name;
        const events = detail.events || [];
        const live = events.filter((e) => e.state === 'LIVE');
        const next = events
          .filter((e) => e.state === 'PRE' || (e.state === 'UNKNOWN' && e.epochMs > Date.now()))
          .sort((a, b) => (a.epochMs || Number.MAX_SAFE_INTEGER) - (b.epochMs || Number.MAX_SAFE_INTEGER));
        const recent = events.filter((e) => e.state === 'POST').sort((a, b) => (b.epochMs || 0) - (a.epochMs || 0));

        const out = [`${detail.name} (${compName})`];
        if (detail.standingSummary) out.push(`Tabla: ${detail.standingSummary}`);
        if (live.length) out.push(`En directo ahora: ${formatEventLine(live[0]).replace(/^- /, '')}`);
        if (next.length) {
          out.push(`Próximo partido: ${formatEventLine(next[0]).replace(/^- /, '')}`);
          if (next[1]) out.push(`Siguiente: ${formatEventLine(next[1]).replace(/^- /, '')}`);
        } else {
          out.push('No hay próximos partidos fechados todavía en el calendario actual.');
        }
        if (recent.length) out.push(`Último resultado: ${formatEventLine(recent[0]).replace(/^- /, '')}`);
        return out.join('\n');
      }).join('\n\n');
    }

    const contextLines = (grounded.promptContext || '').split('\n').map((l) => l.trim()).filter(Boolean);
    const playerHit = contextLines.find((l) => l.startsWith('- ') && l.includes('(') && !l.includes('vs'));
    if (playerHit && /equipo|juega|donde|quien|futbolista/.test(nq)) {
      return playerHit.replace(/^- /, '') + '.';
    }

    if (/pizarra|alineacion|tactic/.test(nq)) {
      return 'Para usar la Pizarra táctica abre la pestaña Plus abajo -> Pizarra táctica. Elige una formación (4-3-3, 4-4-2, etc.), arrastra las fichas sobre el campo y pulsa Guardar alineación para recuperarla cuando quieras.';
    }
    if (/seguir|favorit/.test(nq)) {
      return 'Para seguir un equipo o jugador, entra en Buscar o Clasificación, abre su ficha y pulsa Seguir (estrella). Aparecerá en la pestaña Favoritos y podrás filtrar Resultados por "Mis equipos".';
    }
    if (/rfef|primera federacion|segunda federacion/.test(nq)) {
      return 'Para ver 1ª y 2ª RFEF pulsa el selector de competición arriba a la derecha, entra en LaLiga EA Sports o elige directamente 1ª RFEF / 2ª RFEF, y luego abre la sección Clasificación para cambiar de grupo.';
    }
    if (/noticia|traduc|idioma/.test(nq)) {
      return 'En Inicio -> Noticias tienes un selector rápido ES / EN arriba a la derecha para traducir titulares al español o leerlos en su idioma original, además del icono de marcador para guardarlas en Favoritos.';
    }
    if (grounded.promptContext) {
      return grounded.promptContext.slice(0, 600);
    }
    return 'Puedes preguntarme cuándo juega cualquier equipo (por ejemplo: "¿Cuándo juega el Pucela?" o "¿Cuándo juega el Real Madrid?"), jugadores (ej. "¿En qué equipo juega Morata?"), clasificación o cómo usar la app.';
  }

  async function callOpenAiCompatible(url, body, timeoutMs) {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    try {
      const res = await fetch(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
        signal: controller.signal
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const json = await res.json();
      const text = json?.choices?.[0]?.message?.content;
      if (!text || !String(text).trim()) throw new Error('Respuesta vacía');
      return String(text).trim();
    } finally {
      clearTimeout(timer);
    }
  }

  FF.AiAssistant = {
    async ask(query, history, activeLeagueId, teamCatalog) {
      const cleanQuery = String(query || '').trim();
      if (!cleanQuery) {
        return { error: 'Escribe una pregunta para el asistente.' };
      }

      const grounded = await buildGroundedContext(cleanQuery, activeLeagueId, teamCatalog);
      const nowStr = formatSpainDateTime(Date.now(), '');
      const compName = FF.Competitions.get(activeLeagueId || 'esp.1').name;

      const userPrompt = [
        `Fecha y hora actual (España): ${nowStr}`,
        `Competición activa en la app: ${compName} (${activeLeagueId})`,
        grounded.promptContext ? `\n[DATOS EN DIRECTO DE FGFOOTBALL]\n${grounded.promptContext}` : '',
        `\nPregunta del usuario: ${cleanQuery}`
      ].filter(Boolean).join('\n');

      const messages = [
        { role: 'system', content: SYSTEM_INSTRUCTION },
        ...(history || [])
          .filter((m) => !m.isError && m.text)
          .slice(-8)
          .map((m) => ({ role: m.isUser ? 'user' : 'assistant', content: String(m.text).slice(0, 2000) })),
        { role: 'user', content: userPrompt }
      ];

      let text = '';
      let modelUsed = '';

      try {
        text = await callOpenAiCompatible(
          'https://text.pollinations.ai/openai',
          { model: 'openai-fast', messages, temperature: 0.35 },
          14000
        );
        modelUsed = 'ChatGPT (OpenAI)';
      } catch {
        try {
          text = await callOpenAiCompatible(
            'https://text.pollinations.ai/openai',
            { model: 'openai', messages, temperature: 0.35 },
            14000
          );
          modelUsed = 'ChatGPT (OpenAI)';
        } catch {
          try {
            text = await callOpenAiCompatible(
              'https://api.llm7.io/v1/chat/completions',
              { model: 'default', messages, temperature: 0.35 },
              16000
            );
            modelUsed = 'ChatGPT (OpenAI)';
          } catch {
            text = buildLocalFallbackReply(cleanQuery, grounded);
            modelUsed = 'Datos en directo FGFootBall';
          }
        }
      }

      return {
        text,
        modelUsed,
        matchedTeams: grounded.matchedTeams,
        matchedMatches: grounded.matchedMatches,
        contextLabel: grounded.contextLabel
      };
    }
  };
})(window.FF);
