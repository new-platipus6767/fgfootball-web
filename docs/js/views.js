window.FF = window.FF || {};

(function (FF) {
  const esc = FF.Format.esc;

  function logoSvg(size = 30) {
    return `
      <svg width="${size}" height="${size}" viewBox="0 0 64 64" style="border-radius:${Math.round(size * 0.28)}px;flex-shrink:0;" aria-hidden="true">
        <rect width="64" height="64" rx="18" fill="#FF4D2E"></rect>
        <path d="M16 16h17l-1.4 5H21.1l-1 3.6h8.8l-1.3 4.7h-8.8L17 36h-6zM52.4 16l-1.3 5H42l-2.7 10h6.9l.8-3.1h-4.4l1.1-4.1h10L50.3 36H36.8l-3.2-4.5 3.2-11.8 4.7-3.7z" fill="#090D18"></path>
        <circle cx="32" cy="47" r="8.8" fill="#F9F0E8" stroke="#090D18" stroke-width="1.8"></circle>
        <polygon points="32,42.3 36.5,45.6 34.8,50.8 29.2,50.8 27.5,45.6" fill="#090D18"></polygon>
      </svg>`;
  }

  function aiLogoSvg(size = 24, selected = true) {
    const r = Math.round(size * 0.28);
    const src = selected ? './assets/ai_logo.png' : './assets/ai_logo_unselected.png';
    return `
      <span class="ai-logo-photo${selected ? ' selected' : ' unselected'}" style="width:${size}px;height:${size}px;border-radius:${r}px;" aria-hidden="true">
        <img src="${src}" alt="" />
      </span>`;
  }

  function formatAiHtml(raw) {
    const safe = esc(raw || '');
    return safe
      .replace(/^###\s+(.+)$/gm, '<strong>$1</strong>')
      .replace(/^##\s+(.+)$/gm, '<strong>$1</strong>')
      .replace(/^#\s+(.+)$/gm, '<strong>$1</strong>')
      .replace(/^\s*[-*]\s+/gm, '• ')
      .replace(/\*\*([^*\n]+)\*\*/g, '<strong>$1</strong>')
      .replace(/`([^`\n]+)`/g, '<strong>$1</strong>')
      .replace(/\*([^*\n]+)\*/g, '<em>$1</em>')
      .replace(/\*\*/g, '');
  }

  function iconSpan(name, filled = false, extraStyle = '') {
    return `<span class="material-symbols-rounded${filled ? ' filled' : ''}" style="${extraStyle}">${name}</span>`;
  }

  function teamCrest(url, name, size = 22) {
    if (url) {
      return `<img class="crest" src="${esc(url)}" alt="${esc(name)}" style="width:${size}px;height:${size}px;" loading="lazy" onerror="this.style.display='none';this.nextElementSibling.style.display='inline-flex';" /><span class="crest-fallback" style="display:none;width:${size}px;height:${size}px;font-size:${Math.round(size * 0.38)}px;">${esc((name || '?').slice(0, 2).toUpperCase())}</span>`;
    }
    return `<span class="crest-fallback" style="width:${size}px;height:${size}px;font-size:${Math.round(size * 0.38)}px;">${esc((name || '?').slice(0, 2).toUpperCase())}</span>`;
  }

  function competitionLogoHtml(comp, size = 28, selected = false) {
    const primary = comp.logoUrl || '';
    const fallback = comp.fallbackLogoUrl || '';
    const pad = Math.max(2, Math.round(size * 0.14));
    const darkCls = comp.darkBadge ? ' dark-badge' : '';
    const onErr = fallback
      ? `if(!this.dataset.triedFallback){this.dataset.triedFallback='1';this.src='${esc(fallback)}';return;}this.parentElement.classList.add('fallback');this.style.display='none';this.nextElementSibling.style.display='inline-flex';`
      : `this.parentElement.classList.add('fallback');this.style.display='none';this.nextElementSibling.style.display='inline-flex';`;
    if (primary) {
      return `
        <span class="league-logo-wrap${selected ? ' selected' : ''}${darkCls}" style="width:${size}px;height:${size}px;padding:${pad}px;">
          <img src="${esc(primary)}" alt="${esc(comp.name)}" loading="lazy" onerror="${onErr}" />
          <span class="league-code-badge" style="display:none;width:100%;height:100%;font-size:${Math.max(9, Math.round(size * 0.36))}px;background:${selected ? 'var(--accent)' : 'var(--surface3)'};color:${selected ? '#fff' : 'var(--text)'};">${esc(comp.code)}</span>
        </span>`;
    }
    return `<span class="league-code-badge" style="width:${size}px;height:${size}px;font-size:${Math.max(9, Math.round(size * 0.36))}px;background:${selected ? 'var(--accent)' : 'var(--surface3)'};color:${selected ? '#fff' : 'var(--text)'};">${esc(comp.code)}</span>`;
  }

  function playerAvatar(url, name, size = 40, fallbackUrl = '') {
    const primary = url || fallbackUrl || '';
    const secondary = (fallbackUrl && fallbackUrl !== primary) ? fallbackUrl : '';
    const onErr = secondary
      ? `if(!this.dataset.triedFallback){this.dataset.triedFallback='1';this.src='${esc(secondary)}';return;}this.remove();`
      : `this.remove();`;
    return `
      <span class="player-avatar" style="width:${size}px;height:${size}px;">
        ${primary ? `<img src="${esc(primary)}" alt="${esc(name)}" loading="lazy" onload="if(this.nextElementSibling)this.nextElementSibling.style.display='none';" onerror="${onErr}" />` : ''}
        ${iconSpan('person', true, `font-size:${Math.round(size * 0.55)}px;color:var(--text-faint);`)}
      </span>`;
  }

  function youthClubCrest(club, size = 40) {
    if (club.logo) return teamCrest(club.logo, club.name, size);
    return `<span class="youth-crest-badge" style="width:${size}px;height:${size}px;background:${esc(club.color || '#FF4D2E')};font-size:${Math.round(size * 0.34)}px;">${esc(club.abbr || (club.name || '?').slice(0, 3).toUpperCase())}</span>`;
  }

  function loadingCard(msg = 'Cargando datos en directo…') {
    return `<div class="card row-gap-8" style="justify-content:center;padding:18px;"><div class="spinner"></div><span class="text-muted" style="font-size:14px;">${esc(msg)}</span></div>`;
  }

  function emptyOrErrorCard(msg, retryAction = null) {
    return `
      <div class="card col-gap-10">
        <div class="text-muted" style="font-size:14px;">${esc(msg)}</div>
        ${retryAction ? `<div><button class="btn-outlined accent" data-action="${retryAction}">Reintentar</button></div>` : ''}
      </div>`;
  }

  function matchCardHtml(ev) {
    const isLive = ev.state === 'LIVE';
    const showScores = isLive || ev.state === 'POST';
    const rightMeta = ev.venue || ev.note || ev.round || '';
    const renderRow = (c) => `
      <div class="competitor-row">
        ${teamCrest(c.logo, c.name, 22)}
        <span class="competitor-name${c.winner || !showScores ? '' : ' muted'}">${esc(c.name)}</span>
        ${showScores && c.score !== '' ? `<span class="competitor-score ${isLive ? 'live' : (c.winner ? 'win' : '')}">${esc(c.score)}</span>` : ''}
      </div>`;

    return `
      <button class="match-card${isLive ? ' live' : ''}" data-action="open-match" data-match-id="${esc(ev.id)}">
        <div class="match-meta">
          <span class="${isLive ? 'is-live' : ''}">${isLive ? '<span class="dot-live"></span>' : ''}${esc(FF.Format.formatMatchTopLabel(ev))}</span>
          ${rightMeta ? `<span class="right-meta">${esc(rightMeta)}</span>` : ''}
        </div>
        ${renderRow(ev.home)}
        ${renderRow(ev.away)}
        ${ev.state === 'POST' && ev.statusDetail ? `<div class="text-faint" style="font-size:11px;">${esc(ev.statusDetail)}</div>` : ''}
      </button>`;
  }

  function standingsTableHtml(rows, leagueId) {
    const zoneColor = (z) => z === 'PROMOTION_OR_UCL' ? 'var(--live)' : z === 'PLAYOFF_OR_UEL' ? 'var(--blue)' : z === 'CONFERENCE' ? 'var(--warn)' : z === 'RELEGATION' ? 'var(--danger)' : 'transparent';
    return `
      <div class="card standings-card">
        <div class="standings-head">
          <span></span><span>#</span><span></span><span>Equipo</span>
          <span class="num-col">PJ</span><span class="num-col">G</span><span class="num-col">E</span><span class="num-col">P</span><span class="num-col">DG</span>
          <span class="pts-col text-accent" style="font-size:11px;">PTS</span>
        </div>
        ${rows.map((r) => `
          <button class="standings-row" data-action="open-team" data-team-id="${esc(r.id)}" data-team-name="${esc(r.name)}" data-league-id="${esc(leagueId)}">
            <span class="zone-bar" style="background:${zoneColor(r.zone)};"></span>
            <span class="font-display text-muted" style="font-weight:700;font-size:14px;">${r.rank}</span>
            ${teamCrest(r.logo, r.name, 20)}
            <span style="font-size:13px;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(r.shortName || r.name)}</span>
            <span class="num-col">${r.played}</span>
            <span class="num-col">${r.wins}</span>
            <span class="num-col">${r.draws}</span>
            <span class="num-col">${r.losses}</span>
            <span class="num-col">${r.gd > 0 ? '+' + r.gd : r.gd}</span>
            <span class="pts-col">${r.points}</span>
          </button>`).join('')}
      </div>`;
  }

  function zoneLegendHtml(isRfef) {
    return `
      <div class="legend-row">
        <span class="legend-item"><span class="dot-live" style="background:var(--live);"></span>${isRfef ? 'Ascenso directo' : 'Champions / Ascenso'}</span>
        <span class="legend-item"><span class="dot-live" style="background:var(--blue);"></span>${isRfef ? 'Promoción' : 'Europa / Playoff'}</span>
        <span class="legend-item"><span class="dot-live" style="background:var(--danger);"></span>Descenso</span>
      </div>`;
  }

  // AuthScreen (Exact parity with Android AuthScreen.kt)
  function renderAuthScreen(state) {
    const d = state.authDraft;
    const mode = state.authMode || 'login';
    const score = FF.Store.passwordScore(d.regPassword || '');
    const meterColor = score <= 1 ? 'var(--danger)' : score === 2 ? 'var(--warn)' : 'var(--live)';
    const meterLabel = !d.regPassword ? 'Usa mayúsculas, números y símbolos' : (score <= 1 ? 'Seguridad baja' : score === 2 ? 'Seguridad media' : score === 3 ? 'Seguridad buena' : 'Contraseña muy segura');

    let emailFormHtml = '';
    if (mode === 'login') {
      emailFormHtml = `
        <form id="emailLoginForm" class="auth-form" novalidate>
          <label class="field-label">
            <span>Correo electrónico *</span>
            <div class="auth-input-wrap">
              <span class="auth-input-icon">${iconSpan('mail')}</span>
              <input id="loginEmailInput" class="input-box has-lead" type="email" autocomplete="email" required placeholder="tu-correo@ejemplo.com" value="${esc(d.loginEmail)}" />
            </div>
          </label>
          <label class="field-label">
            <span>Contraseña *</span>
            <div class="pw-wrap auth-input-wrap">
              <span class="auth-input-icon">${iconSpan('lock')}</span>
              <input id="loginPwInput" class="input-box has-lead" type="${state.showPwLogin ? 'text' : 'password'}" autocomplete="current-password" required placeholder="••••••••" value="${esc(d.loginPassword)}" />
              <button type="button" class="pw-toggle" data-action="toggle-pw" data-field="showPwLogin" aria-label="${state.showPwLogin ? 'Ocultar contraseña' : 'Mostrar contraseña'}">${iconSpan(state.showPwLogin ? 'visibility_off' : 'visibility')}</button>
            </div>
          </label>
          <div class="row-between">
            <label class="check-row">
              <input id="loginRememberCheck" type="checkbox"${d.rememberMe ? ' checked' : ''} />
              <span>Recordarme</span>
            </label>
            <button type="button" class="link-btn" data-action="set-auth-mode" data-mode="forgot">Cambiar contraseña</button>
          </div>
          <button type="submit" class="btn-primary auth-submit-btn" style="width:100%;"${state.authSubmitting ? ' disabled' : ''}>
            ${iconSpan('mail', true)}
            <span>${state.authSubmitting ? 'Verificando…' : 'Iniciar sesión con correo'}</span>
          </button>
          <div class="center-text text-muted" style="font-size:12.5px;">
            ¿No tienes cuenta? <button type="button" class="link-btn" data-action="set-auth-mode" data-mode="register">Regístrate gratis</button>
          </div>
        </form>`;
    } else if (mode === 'register') {
      emailFormHtml = `
        <form id="emailRegisterForm" class="auth-form" novalidate>
          <div class="auth-grid-2">
            <label class="field-label">
              <span>Nombre *</span>
              <input id="regNameInput" class="input-box" type="text" autocomplete="given-name" required placeholder="Tu nombre" value="${esc(d.regName)}" />
            </label>
            <label class="field-label">
              <span>Usuario *</span>
              <input id="regUserInput" class="input-box" type="text" autocomplete="username" required placeholder="aficion_9" value="${esc(d.regUsername)}" />
            </label>
          </div>
          <label class="field-label">
            <span>Correo electrónico *</span>
            <div class="auth-input-wrap">
              <span class="auth-input-icon">${iconSpan('mail')}</span>
              <input id="regEmailInput" class="input-box has-lead" type="email" autocomplete="email" required placeholder="tu-correo@ejemplo.com" value="${esc(d.regEmail)}" />
            </div>
          </label>
          <label class="field-label">
            <span>Contraseña (mín. 8) *</span>
            <div class="pw-wrap auth-input-wrap">
              <span class="auth-input-icon">${iconSpan('lock')}</span>
              <input id="regPw1Input" class="input-box has-lead" type="${state.showPwReg1 ? 'text' : 'password'}" autocomplete="new-password" required placeholder="Mínimo 8 caracteres" value="${esc(d.regPassword)}" />
              <button type="button" class="pw-toggle" data-action="toggle-pw" data-field="showPwReg1" aria-label="${state.showPwReg1 ? 'Ocultar contraseña' : 'Mostrar contraseña'}">${iconSpan(state.showPwReg1 ? 'visibility_off' : 'visibility')}</button>
            </div>
            <div id="regPwMeterBars" class="pw-meter-bars">
              ${[0, 1, 2, 3].map((i) => `<span style="background:${i < score ? meterColor : 'var(--surface3)'};"></span>`).join('')}
            </div>
            <span id="regPwMeterText" style="font-size:11px;color:${d.regPassword ? meterColor : 'var(--text-faint)'};">${meterLabel}</span>
          </label>
          <label class="field-label">
            <span>Repetir contraseña *</span>
            <div class="pw-wrap auth-input-wrap">
              <span class="auth-input-icon">${iconSpan('lock')}</span>
              <input id="regPw2Input" class="input-box has-lead" type="${state.showPwReg2 ? 'text' : 'password'}" autocomplete="new-password" required placeholder="Repite la contraseña" value="${esc(d.regPassword2)}" />
              <button type="button" class="pw-toggle" data-action="toggle-pw" data-field="showPwReg2" aria-label="${state.showPwReg2 ? 'Ocultar contraseña' : 'Mostrar contraseña'}">${iconSpan(state.showPwReg2 ? 'visibility_off' : 'visibility')}</button>
            </div>
          </label>
          <div class="row-between">
            <label class="check-row" style="flex:1;">
              <input id="regTermsCheck" type="checkbox"${d.regTerms ? ' checked' : ''} />
              <span>Acepto el aviso legal y la política de privacidad</span>
            </label>
            <button type="button" class="link-btn" data-action="open-auth-privacy">Ver</button>
          </div>
          <button type="submit" class="btn-primary auth-submit-btn" style="width:100%;"${state.authSubmitting ? ' disabled' : ''}>
            ${iconSpan('person_add', true)}
            <span>${state.authSubmitting ? 'Creando cuenta…' : 'Crear cuenta con correo'}</span>
          </button>
        </form>`;
    } else {
      emailFormHtml = `
        <form id="emailResetForm" class="auth-form" novalidate>
          <p class="text-muted" style="margin:0;font-size:12px;">
            Las cuentas locales con correo se cifran en tu dispositivo. Introduce tu correo, usuario y contraseña actual para cambiarla.
          </p>
          <label class="field-label">
            <span>Correo electrónico *</span>
            <input id="resetEmailInput" class="input-box" type="email" required value="${esc(d.resetEmail)}" />
          </label>
          <label class="field-label">
            <span>Usuario *</span>
            <input id="resetUserInput" class="input-box" type="text" required value="${esc(d.resetUsername)}" />
          </label>
          <label class="field-label">
            <span>Contraseña actual *</span>
            <div class="pw-wrap">
              <input id="resetCurInput" class="input-box" type="${state.showPwCur ? 'text' : 'password'}" autocomplete="current-password" required value="${esc(d.resetCurrent)}" />
              <button type="button" class="pw-toggle" data-action="toggle-pw" data-field="showPwCur" aria-label="${state.showPwCur ? 'Ocultar contraseña' : 'Mostrar contraseña'}">${iconSpan(state.showPwCur ? 'visibility_off' : 'visibility')}</button>
            </div>
          </label>
          <label class="field-label">
            <span>Nueva contraseña (mín. 8) *</span>
            <div class="pw-wrap">
              <input id="resetNewInput" class="input-box" type="${state.showPwNew ? 'text' : 'password'}" autocomplete="new-password" required value="${esc(d.resetNew)}" />
              <button type="button" class="pw-toggle" data-action="toggle-pw" data-field="showPwNew" aria-label="${state.showPwNew ? 'Ocultar contraseña' : 'Mostrar contraseña'}">${iconSpan(state.showPwNew ? 'visibility_off' : 'visibility')}</button>
            </div>
          </label>
          <button type="submit" class="btn-primary auth-submit-btn" style="width:100%;"${state.authSubmitting ? ' disabled' : ''}>
            Guardar nueva contraseña
          </button>
        </form>`;
    }

    return `
      <div class="auth-wrap">
        <div class="auth-card">
          <div class="row-gap-8" style="justify-content:center;">
            ${logoSvg(42)}
            <div class="brand-wordmark" style="font-size:30px;">FG<span>FootBall</span></div>
          </div>

          <h1 class="hero-title" style="font-size:32px;">El fútbol <span>no se para.</span></h1>
          <p class="text-muted" style="margin:0;font-size:13px;">
            Inicia sesión obligatoriamente con tu correo electrónico y contraseña, o continúa con tu cuenta de Google.
          </p>

          <div class="auth-tabs" role="tablist">
            <button type="button" class="auth-tab${mode === 'login' ? ' active' : ''}" data-action="set-auth-mode" data-mode="login">Iniciar sesión</button>
            <button type="button" class="auth-tab${mode === 'register' ? ' active' : ''}" data-action="set-auth-mode" data-mode="register">Registrarse</button>
            <button type="button" class="auth-tab${mode === 'forgot' ? ' active' : ''}" data-action="set-auth-mode" data-mode="forgot">Cambiar clave</button>
          </div>

          ${state.authSuccessMsg ? `<div class="auth-alert success">${esc(state.authSuccessMsg)}</div>` : ''}
          ${state.authError ? `<div class="auth-alert error">${esc(state.authError)}</div>` : ''}

          ${emailFormHtml}

          <div class="auth-divider"><span>o inicia con Google</span></div>

          ${state.googleAuthError ? `<div class="auth-alert error">${esc(state.googleAuthError)}</div>` : ''}

          <button type="button" class="btn-outlined auth-google-btn" style="width:100%;background:var(--surface2);color:var(--text);" data-action="google-sign-in"${state.googleAuthLoading ? ' disabled' : ''}>
            ${iconSpan('login', true, 'color:var(--accent);')}
            <span>${state.googleAuthLoading ? 'Conectando con Google…' : 'Continuar con Google (Nube)'}</span>
          </button>

          <button id="devModeToggleBtn" type="button" class="btn-outlined auth-dev-btn${state.showDevModeForm ? ' accent' : ''}" style="width:100%;" data-action="toggle-dev-mode">
            ${state.showDevModeForm ? 'Ocultar modo desarrollador' : 'Modo desarrollador'}
          </button>

          ${state.showDevModeForm ? `
            <form id="devCodeForm" class="dev-box">
              <div style="font-size:13.5px;font-weight:700;">Acceso Desarrollador (sin sesión)</div>
              <input id="devCodeInput" class="input-box" type="password" inputmode="numeric" placeholder="Código de acceso" value="${esc(state.devCodeInput)}" />
              ${state.devCodeError ? `<div class="text-danger" style="font-size:12.5px;font-weight:600;">${esc(state.devCodeError)}</div>` : ''}
              <button type="submit" class="btn-outlined accent" style="width:100%;background:var(--surface3);">
                Entrar sin iniciar sesión
              </button>
            </form>` : ''}
        </div>
      </div>`;
  }

  function renderHomeScreen(state, activeComp) {
    const quickItems = [
      { id: 'RESULTADOS', title: 'Resultados', icon: 'calendar_month', type: 'section' },
      { id: 'CLASIFICACION', title: 'Clasificación', icon: 'table_chart', type: 'section' },
      { id: 'SELECCIONES', title: 'Selecciones', icon: 'public', type: 'section' },
      { id: 'ESTADISTICAS', title: 'Estadísticas', icon: 'bar_chart', type: 'section' },
      { id: 'NOTICIAS', title: 'Noticias', icon: 'newspaper', type: 'section' },
      { id: 'FICHAJES', title: 'Fichajes', icon: 'swap_horiz', type: 'section' },
      { id: 'search', title: 'Ficha Jugador', icon: 'person_search', type: 'dock' },
      { id: 'FUTBOL_BASE', title: 'Fútbol Base', icon: 'school', type: 'section' },
      { id: 'plus', title: 'Plus', icon: 'auto_awesome', type: 'dock' }
    ];

    let matchesHtml = '';
    if (state.homeEvents.status === 'loading') matchesHtml = loadingCard();
    else if (state.homeEvents.status === 'error') matchesHtml = emptyOrErrorCard(state.homeEvents.error, 'refresh-home');
    else {
      const all = state.homeEvents.data || [];
      const live = all.filter((e) => e.state === 'LIVE');
      const prioritizeMatchday = (list) => {
        const pre = list.filter((e) => e.state === 'PRE').sort((a, b) => a.epochMs - b.epochMs);
        if (pre.length) return pre;
        return list.filter((e) => e.state !== 'LIVE').sort((a, b) => b.epochMs - a.epochMs);
      };
      const nonLive = prioritizeMatchday(all);
      const isLaLigaUnified = activeComp.id === 'esp.1';
      const srcLabel = isLaLigaUnified
        ? 'Datos en tiempo real · ESPN y FotMob · RFEF'
        : (activeComp.isRfef ? (state.homeIsFallback ? 'Datos: FotMob · RFEF (copia local)' : 'Datos: FotMob · RFEF') : 'Datos en tiempo real · ESPN');

      let matchdayHtml = '';
      if (!nonLive.length) {
        matchdayHtml = emptyOrErrorCard('No hay partidos próximos programados en esta jornada.', 'refresh-home');
      } else if (isLaLigaUnified) {
        matchdayHtml = FF.Competitions.SPANISH_LEAGUE_IDS.map((tierId) => {
          const tierEvents = prioritizeMatchday(all.filter((e) => e.leagueId === tierId)).slice(0, 6);
          if (!tierEvents.length) return '';
          const tierComp = FF.Competitions.get(tierId);
          return `
            <div class="row-gap-8" style="margin-top:6px;">
              ${competitionLogoHtml(tierComp, 24, tierId === 'esp.1')}
              <strong style="font-size:14px;">${esc(tierComp.name)}</strong>
            </div>
            <div class="match-list">${tierEvents.map(matchCardHtml).join('')}</div>`;
        }).join('');
      } else {
        matchdayHtml = `<div class="match-list">${nonLive.slice(0, 10).map(matchCardHtml).join('')}</div>`;
      }

      matchesHtml = `
        ${live.length === 0
          ? `<div class="card text-muted" style="font-size:14px;">No hay partidos en directo en este momento para esta competición.</div>`
          : `<div class="match-list">${live.map(matchCardHtml).join('')}</div>`}
        <div class="section-heading">Partidos de la jornada</div>
        ${matchdayHtml}
        <div class="center-text text-faint" style="font-size:11px;">${esc(srcLabel)}</div>`;
    }

    return `
      <div class="hero-card">
        <h1 class="hero-title">El fútbol <span>no se para.</span></h1>
        <p class="hero-sub">Marcadores en directo, 1ª y 2ª RFEF, selecciones, fichas de jugadores y pizarras tácticas.</p>
      </div>
      <div class="section-heading"><span class="dot-accent"></span><span>En directo · ${esc(activeComp.shortName)}</span></div>
      ${matchesHtml}
      <div class="section-heading">Accesos rápidos</div>
      <div class="quick-grid">
        ${quickItems.map((it) => `
          <button class="quick-card" data-action="${it.type === 'dock' ? 'select-dock' : 'select-section'}" data-target="${it.id}">
            ${iconSpan(it.icon, false)}
            <span class="quick-card-title">${esc(it.title)}</span>
          </button>`).join('')}
      </div>`;
  }

  function renderResultsScreen(state, activeComp, favTeamIds) {
    const quickDays = [];
    for (let off = -3; off <= 3; off++) {
      const d = new Date();
      d.setDate(d.getDate() + off);
      const ymd = FF.Format.ymd(d);
      const label = off === 0 ? 'Hoy' : off === -1 ? 'Ayer' : off === 1 ? 'Mañana' : FF.Format.formatShortDay(ymd);
      quickDays.push({ ymd, label });
    }

    let body = '';
    if (state.resultsState.status === 'loading') body = loadingCard();
    else if (state.resultsState.status === 'error') body = emptyOrErrorCard(state.resultsState.error, 'refresh-results');
    else {
      const filtered = (state.resultsState.data || []).filter((ev) => {
        if (state.resultsFilter === 'LIVE') return ev.state === 'LIVE';
        if (state.resultsFilter === 'POST') return ev.state === 'POST';
        if (state.resultsFilter === 'PRE') return ev.state === 'PRE';
        if (state.resultsFilter === 'FAVORITES') return favTeamIds.has(ev.home.id) || favTeamIds.has(ev.away.id);
        return true;
      });
      if (!filtered.length) {
        body = emptyOrErrorCard(
          state.resultsFilter === 'FAVORITES'
            ? `Ninguno de tus equipos favoritos juega este día en ${activeComp.shortName}.`
            : 'No hay partidos para esta fecha y filtro.',
          'refresh-results'
        );
      } else if (activeComp.id === 'esp.1') {
        body = FF.Competitions.SPANISH_LEAGUE_IDS.map((tierId) => {
          const tierList = filtered.filter((ev) => ev.leagueId === tierId);
          if (!tierList.length) return '';
          const tierComp = FF.Competitions.get(tierId);
          let inner = '';
          if (tierComp.isRfef) {
            const byGroup = new Map();
            tierList.forEach((ev) => {
              const g = ev.rfefGroup || 1;
              if (!byGroup.has(g)) byGroup.set(g, []);
              byGroup.get(g).push(ev);
            });
            inner = [...byGroup.keys()].sort((a, b) => a - b).map((g) => `
              <div class="text-accent" style="font-size:13px;font-weight:700;">Grupo ${g}</div>
              <div class="match-list">${byGroup.get(g).map(matchCardHtml).join('')}</div>`).join('');
          } else {
            inner = `<div class="match-list">${tierList.map(matchCardHtml).join('')}</div>`;
          }
          return `
            <div class="row-gap-8" style="margin-top:6px;">
              ${competitionLogoHtml(tierComp, 24, tierId === 'esp.1')}
              <strong style="font-size:14.5px;">${esc(tierComp.name)}</strong>
            </div>
            ${inner}`;
        }).join('');
      } else if (activeComp.isRfef) {
        const byGroup = new Map();
        filtered.forEach((ev) => {
          const g = ev.rfefGroup || 1;
          if (!byGroup.has(g)) byGroup.set(g, []);
          byGroup.get(g).push(ev);
        });
        body = [...byGroup.keys()].sort((a, b) => a - b).map((g) => `
          <div class="text-accent" style="font-size:13.5px;font-weight:700;">Grupo ${g}</div>
          <div class="match-list">${byGroup.get(g).map(matchCardHtml).join('')}</div>`).join('');
      } else {
        body = `<div class="match-list">${filtered.map(matchCardHtml).join('')}</div>`;
      }
    }

    return `
      <div class="screen-head">
        <div>
          <h2 class="screen-title">Resultados · ${esc(activeComp.shortName)}</h2>
          <p class="screen-sub">${esc(FF.Format.formatShortDay(state.resultsDateYmd))}</p>
        </div>
        <div class="row-gap-8">
          <button class="icon-btn" data-action="open-date-picker" aria-label="Elegir fecha">${iconSpan('calendar_today', true, 'color:var(--accent);')}</button>
          <button class="icon-btn" data-action="refresh-results" aria-label="Actualizar resultados">${iconSpan('refresh')}</button>
        </div>
      </div>
      <div class="pill-strip">
        ${quickDays.map((d) => `<button class="section-pill${d.ymd === state.resultsDateYmd ? ' active' : ''}" data-action="set-date" data-ymd="${d.ymd}">${esc(d.label)}</button>`).join('')}
      </div>
      <div class="pill-strip">
        ${FF.ResultsFilter.map((f) => `<button class="filter-chip${f.id === state.resultsFilter ? ' active' : ''}" data-action="set-results-filter" data-filter="${f.id}">${esc(f.label)}</button>`).join('')}
      </div>
      ${body}`;
  }

  function renderStandingsScreen(state, activeComp) {
    const q = state.standingsSearch.trim().toLowerCase();
    let tableHtml = '';
    if (state.standingsState.status === 'loading') tableHtml = loadingCard();
    else if (state.standingsState.status === 'error') tableHtml = emptyOrErrorCard(state.standingsState.error, 'refresh-standings');
    else {
      const rows = (state.standingsState.data?.rows || []).filter((r) => !q || r.name.toLowerCase().includes(q));
      if (rows.length) tableHtml = standingsTableHtml(rows, activeComp.id) + zoneLegendHtml(false);
      else if (!activeComp.isCup) tableHtml = emptyOrErrorCard(q ? `Sin equipos en ${activeComp.shortName} para "${state.standingsSearch}".` : 'Sin tabla disponible para esta competición.', q ? null : 'refresh-standings');
    }

    let roundsHtml = '';
    if (state.seasonGames.length) {
      const open = state.showAllRounds || activeComp.isCup;
      let listHtml = '';
      if (open) {
        const grouped = new Map();
        state.seasonGames.forEach((ev) => {
          const lbl = ev.note || ev.round || 'Jornada';
          if (!grouped.has(lbl)) grouped.set(lbl, []);
          grouped.get(lbl).push(ev);
        });
        listHtml = [...grouped.entries()].slice(0, 16).map(([lbl, ms]) => `
          <div class="text-accent" style="font-size:13px;font-weight:700;">${esc(lbl)}</div>
          <div class="match-list">${ms.map(matchCardHtml).join('')}</div>`).join('');
      }
      roundsHtml = `
        <button class="card row-between" data-action="toggle-rounds">
          <span style="font-size:14px;font-weight:700;">${activeComp.isCup ? `Eliminatorias y cruces (${state.seasonGames.length})` : `Todas las jornadas (${state.seasonGames.length} partidos)`}</span>
          ${iconSpan(open ? 'expand_less' : 'expand_more', true, 'color:var(--accent);')}
        </button>
        ${listHtml}`;
    }

    let embeddedSpanishHtml = '';
    if (activeComp.id === 'esp.1') {
      const hyperComp = FF.Competitions.get('esp.2');
      let hyperTable = '';
      if (state.hypermotionStandingsState.status === 'loading') hyperTable = loadingCard('Cargando LaLiga Hypermotion…');
      else if (state.hypermotionStandingsState.status === 'error') hyperTable = emptyOrErrorCard(state.hypermotionStandingsState.error, 'refresh-hypermotion');
      else {
        const hRows = (state.hypermotionStandingsState.data?.rows || []).filter((r) => !q || r.name.toLowerCase().includes(q));
        hyperTable = hRows.length
          ? standingsTableHtml(hRows, 'esp.2') + zoneLegendHtml(true)
          : emptyOrErrorCard(q ? `Sin equipos en LaLiga Hypermotion para "${state.standingsSearch}".` : 'Sin tabla disponible para LaLiga Hypermotion.', q ? null : 'refresh-hypermotion');
      }

      const rfef1Comp = FF.Competitions.get('rfef.1');
      const rfef2Comp = FF.Competitions.get('rfef.2');
      embeddedSpanishHtml = `
        <div class="row-gap-8" style="margin-top:8px;">
          ${competitionLogoHtml(hyperComp, 28, false)}
          <div>
            <div style="font-size:15px;font-weight:700;">${esc(hyperComp.name)}</div>
            <div class="text-muted" style="font-size:11.5px;">Segunda División</div>
          </div>
        </div>
        ${hyperTable}
        <div class="row-gap-8" style="margin-top:10px;">
          ${competitionLogoHtml(rfef1Comp, 28, false)}
          <div>
            <div style="font-size:15px;font-weight:700;">${esc(rfef1Comp.name)}</div>
            <div class="text-muted" style="font-size:11.5px;">Primera Federación · Grupos 1 y 2</div>
          </div>
        </div>
        ${renderRfefScreen(state, false, state.standingsSearch)}
        <div class="row-gap-8" style="margin-top:10px;">
          ${competitionLogoHtml(rfef2Comp, 28, false)}
          <div>
            <div style="font-size:15px;font-weight:700;">${esc(rfef2Comp.name)}</div>
            <div class="text-muted" style="font-size:11.5px;">Segunda Federación · Grupos 1 a 5</div>
          </div>
        </div>
        ${renderRfefScreen(state, true, state.standingsSearch)}`;
    }

    return `
      <div class="screen-head">
        <div class="row-gap-8">
          ${competitionLogoHtml(activeComp, 30, true)}
          <div>
            <h2 class="screen-title">${activeComp.isCup ? 'Cuadro' : 'Clasificación'} · ${esc(activeComp.shortName)}</h2>
            ${state.standingsState.data?.seasonDisplay ? `<p class="screen-sub">${esc(state.standingsState.data.seasonDisplay)}${activeComp.id === 'esp.1' ? ' · Incluye Hypermotion, 1ª RFEF y 2ª RFEF' : ''}</p>` : ''}
          </div>
        </div>
        <button class="icon-btn" data-action="refresh-standings" aria-label="Actualizar clasificación">${iconSpan('refresh')}</button>
      </div>
      ${!activeComp.isCup ? `
        <div class="search-wrap">
          <span class="search-icon">${iconSpan('search')}</span>
          <input id="standingsSearchInput" class="input-box" type="text" placeholder="Filtrar equipo..." value="${esc(state.standingsSearch)}" />
        </div>` : ''}
      ${tableHtml}
      ${roundsHtml}
      ${embeddedSpanishHtml}`;
  }

  function renderRfefScreen(state, isSecond, teamFilter = '') {
    const groups = isSecond ? [1, 2, 3, 4, 5] : [1, 2];
    const selectedGroup = isSecond ? state.rfef2Group : state.rfef1Group;
    const bundleState = isSecond ? state.rfef2Bundle : state.rfef1Bundle;
    const leagueId = isSecond ? 'rfef.2' : 'rfef.1';
    const title = isSecond ? '2ª RFEF · Segunda Federación' : '1ª RFEF · Primera Federación';
    const q = (teamFilter || '').trim().toLowerCase();

    let content = '';
    if (bundleState.status === 'loading') content = loadingCard(`Cargando ${title}…`);
    else if (bundleState.status === 'error') content = emptyOrErrorCard(bundleState.error, isSecond ? 'refresh-rfef2' : 'refresh-rfef1');
    else {
      const b = bundleState.data;
      const rows = (b.tablesByGroup[selectedGroup] || []).filter((r) => !q || r.name.toLowerCase().includes(q));
      const events = (b.events || []).filter((e) => (e.rfefGroup || 1) === selectedGroup);
      const visible = state.rfefShowAllMatches ? events : events.slice(0, 12);
      const matchesBlock = events.length
        ? `<div class="section-heading">Partidos del Grupo ${selectedGroup} (${events.length})</div>
           <div class="match-list">${visible.map(matchCardHtml).join('')}</div>
           ${events.length > 12 ? `<button class="btn-outlined accent" data-action="toggle-rfef-matches">${state.rfefShowAllMatches ? 'Ver menos partidos' : `Ver los ${events.length} partidos del grupo`}</button>` : ''}`
        : (isSecond
          ? `<div class="section-heading">Marcadores y calendario · Grupo ${selectedGroup}</div>
             <div class="card col-gap-10">
               <div class="text-muted" style="font-size:13px;">${esc(b.unavailableReason || 'Los marcadores en directo de 2ª RFEF no están accesibles directamente desde el navegador por restricciones CORS de FotMob/RFEF.')}</div>
               <div class="row-gap-8" style="flex-wrap:wrap;">
                 <button class="btn-outlined accent" data-action="open-url" data-url="https://rfef.es/es/competiciones/segunda-federacion">${iconSpan('open_in_new', false, 'font-size:16px;color:var(--accent);')}<span>Web oficial RFEF</span></button>
                 <button class="btn-outlined" data-action="open-url" data-url="https://www.fotmob.com/leagues/9138/fixtures/segunda-federacion">${iconSpan('sports_soccer', false, 'font-size:16px;')}<span>Marcadores en FotMob</span></button>
               </div>
             </div>`
          : emptyOrErrorCard(`Sin partidos registrados para el Grupo ${selectedGroup}.`, 'refresh-rfef1'));
      content = `
        ${b.isFallback ? `<div class="warn-banner">${isSecond ? 'Mostrando relación oficial de grupos y clubes de 2ª Federación.' : 'Mostrando datos locales guardados · Tabla calculada con los resultados oficiales de la temporada.'}</div>` : ''}
        ${rows.length ? standingsTableHtml(rows, leagueId) + zoneLegendHtml(true) : emptyOrErrorCard(q ? `Sin equipos en Grupo ${selectedGroup} para "${teamFilter}".` : `Sin clasificación disponible para el Grupo ${selectedGroup}.`)}
        ${matchesBlock}`;
    }

    return `
      <div class="row-between">
        <div class="pill-strip" style="flex:1;">
          ${groups.map((g) => `<button class="section-pill${g === selectedGroup ? ' active' : ''}" data-action="${isSecond ? 'set-rfef2-group' : 'set-rfef1-group'}" data-group="${g}">Grupo ${g}</button>`).join('')}
        </div>
        <button class="icon-btn" data-action="${isSecond ? 'refresh-rfef2' : 'refresh-rfef1'}" aria-label="Actualizar RFEF">${iconSpan('refresh', true, 'color:var(--accent);')}</button>
      </div>
      ${content}`;
  }

  // NationalTeamsScreen.kt
  function renderNationalTeamsScreen(state) {
    const activeComp = FF.Competitions.get(state.selectedNationalLeagueId);
    let matchesHtml = '';
    if (state.nationalMatchesState.status === 'loading') matchesHtml = loadingCard('Cargando partidos de selecciones…');
    else if (state.nationalMatchesState.status === 'error') matchesHtml = emptyOrErrorCard(state.nationalMatchesState.error, 'refresh-national');
    else {
      const list = (state.nationalMatchesState.data || []).slice(0, 10);
      matchesHtml = list.length
        ? `<div class="match-list">${list.map(matchCardHtml).join('')}</div>`
        : emptyOrErrorCard(`No hay partidos internacionales recientes en ${activeComp.shortName}.`, 'refresh-national');
    }

    let teamsHtml = '';
    if (state.nationalTeamsState.status === 'loading') teamsHtml = loadingCard('Cargando selecciones…');
    else if (state.nationalTeamsState.status === 'error') teamsHtml = emptyOrErrorCard(state.nationalTeamsState.error, 'refresh-national');
    else {
      const q = state.nationalSearch.trim().toLowerCase();
      const filtered = (state.nationalTeamsState.data || []).filter((t) =>
        !q || t.name.toLowerCase().includes(q) || t.shortName.toLowerCase().includes(q) || t.abbr.toLowerCase().includes(q)
      );
      teamsHtml = `
        <div class="section-heading">Selecciones (${filtered.length})</div>
        ${filtered.length === 0
          ? emptyOrErrorCard(q ? `No hay selecciones que coincidan con "${state.nationalSearch.trim()}".` : `Sin selecciones publicadas para ${activeComp.shortName}.`, 'refresh-national')
          : `<div class="team-grid">
              ${filtered.map((t) => `
                <button class="team-card-tile" data-action="open-team" data-team-id="${esc(t.id)}" data-team-name="${esc(t.name)}" data-league-id="${esc(t.leagueId)}">
                  ${teamCrest(t.logo, t.name, 32)}
                  <div style="min-width:0;flex:1;">
                    <div style="font-size:13.5px;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(t.shortName || t.name)}</div>
                    ${t.abbr ? `<div class="text-faint" style="font-size:11px;">${esc(t.abbr)}</div>` : ''}
                  </div>
                </button>`).join('')}
            </div>`}`;
    }

    return `
      <div class="screen-head">
        <div>
          <h2 class="screen-title">Selecciones · ${esc(activeComp.shortName)}</h2>
          <p class="screen-sub">Mundial, Eurocopa, Copa América, Nations League y amistosos</p>
        </div>
        <button class="icon-btn" data-action="refresh-national" aria-label="Actualizar selecciones">${iconSpan('refresh', true, 'color:var(--accent);')}</button>
      </div>
      <div class="pill-strip">
        ${FF.Competitions.NATIONAL.map((c) => `
          <button class="section-pill${c.id === state.selectedNationalLeagueId ? ' active' : ''}" data-action="select-national-comp" data-league-id="${esc(c.id)}">
            ${esc(c.shortName)}
          </button>`).join('')}
      </div>
      <div class="search-wrap">
        <span class="search-icon">${iconSpan('search')}</span>
        <input id="nationalSearchInput" class="input-box" type="text" placeholder="Filtrar selección..." value="${esc(state.nationalSearch)}" />
      </div>
      <div class="section-heading">Partidos internacionales</div>
      ${matchesHtml}
      ${teamsHtml}`;
  }

  function renderStatsScreen(state, activeComp) {
    const tabs = ['Pichichi', 'Asistentes', 'Goles club'];
    let body = '';
    if (state.statsTab < 2) {
      if (state.leadersState.status === 'loading') body = loadingCard();
      else if (state.leadersState.status === 'error') body = emptyOrErrorCard(state.leadersState.error, 'refresh-stats');
      else {
        const list = state.statsTab === 0 ? (state.leadersState.data?.scorers || []) : (state.leadersState.data?.assisters || []);
        body = !list.length
          ? emptyOrErrorCard('Sin líderes publicados para esta competición.', 'refresh-stats')
          : `<div class="col-gap-10">${list.map((l, idx) => `
              <button class="card row-gap-8" style="width:100%;text-align:left;" data-action="open-player" data-player-id="${esc(l.id)}" data-player-name="${esc(l.name)}" data-league-id="${esc(l.leagueId)}" data-club-id="${esc(l.teamId)}" data-club-name="${esc(l.team)}">
                <span class="font-display ${idx < 3 ? 'text-accent' : 'text-faint'}" style="font-size:19px;font-weight:800;width:24px;">${idx + 1}</span>
                ${playerAvatar(l.photoUrl || FF.EspnService.espnPlayerPhoto(l.id), l.name, 38, l.fallbackPhotoUrl || FF.EspnService.espnPlayerPhoto(l.id))}
                <div style="flex:1;min-width:0;">
                  <div style="font-size:14px;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(l.name)}</div>
                  <div class="row-gap-8 text-muted" style="font-size:11.5px;gap:5px;">
                    ${l.logo ? teamCrest(l.logo, l.team, 14) : ''}
                    <span style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(l.team)}${l.games != null ? ` · ${l.games} PJ` : ''}</span>
                  </div>
                </div>
                <span class="font-display text-accent" style="font-size:23px;font-weight:800;">${Math.round(l.value)}</span>
              </button>`).join('')}</div>`;
      }
    } else {
      if (state.standingsState.status === 'loading') body = loadingCard();
      else if (state.standingsState.status === 'error') body = emptyOrErrorCard(state.standingsState.error, 'refresh-stats');
      else {
        const top = (state.standingsState.data?.rows || []).slice(0, 10);
        const maxG = Math.max(1, ...top.map((r) => Math.max(r.gf, r.ga)));
        body = `
          <div class="card col-gap-12">
            <div style="font-size:14px;font-weight:700;">Balance Goles a Favor (GF) vs En Contra (GC)</div>
            ${top.map((r) => `
              <div style="display:flex;flex-direction:column;gap:4px;">
                <div class="row-between" style="font-size:12px;">
                  <strong>${esc(r.shortName)}</strong>
                  <span class="text-muted">${r.gf} GF · ${r.ga} GC</span>
                </div>
                <div class="bar-track"><div class="bar-fill" style="width:${Math.max(5, (r.gf / maxG) * 100)}%;background:var(--live);"></div></div>
                <div class="bar-track"><div class="bar-fill" style="width:${Math.max(5, (r.ga / maxG) * 100)}%;background:var(--danger);"></div></div>
              </div>`).join('')}
          </div>`;
      }
    }

    return `
      <div class="screen-head">
        <h2 class="screen-title">Estadísticas · ${esc(activeComp.shortName)}</h2>
        <button class="icon-btn" data-action="refresh-stats" aria-label="Actualizar estadísticas">${iconSpan('refresh')}</button>
      </div>
      <div class="pill-strip">
        ${tabs.map((t, i) => `<button class="section-pill${state.statsTab === i ? ' active' : ''}" data-action="set-stats-tab" data-tab="${i}">${t}</button>`).join('')}
      </div>
      ${body}`;
  }

  function renderNewsScreen(state, activeComp, savedIds, newsLanguage = 'es') {
    let body = '';
    if (state.newsState.status === 'loading') body = loadingCard();
    else if (state.newsState.status === 'error') body = emptyOrErrorCard(state.newsState.error, 'refresh-news');
    else if (!state.newsState.data.length) body = emptyOrErrorCard('No hay noticias recientes disponibles.', 'refresh-news');
    else {
      body = `<div class="col-gap-12">${state.newsState.data.map((a) => {
        const isSaved = savedIds.has(a.id);
        return `
          <article class="card news-card" data-action="open-url" data-url="${esc(a.articleUrl)}">
            ${a.imageUrl ? `<img class="cover" src="${esc(a.imageUrl)}" alt="${esc(a.title)}" loading="lazy" />` : ''}
            <div class="news-body">
              <div class="row-between">
                <span class="text-accent" style="font-size:11.5px;font-weight:700;">${esc(a.byline)} · ${esc(FF.Format.formatRelativeDate(a.dateIso))}</span>
                <button class="icon-btn" style="min-width:36px;min-height:36px;" data-action="toggle-save-news" data-news-id="${esc(a.id)}" aria-label="Guardar noticia">
                  ${iconSpan(isSaved ? 'bookmark' : 'bookmark_border', isSaved, `color:${isSaved ? 'var(--warn)' : 'var(--text-muted)'};`)}
                </button>
              </div>
              <h3 style="margin:4px 0 0;font-size:15.5px;font-weight:700;">${esc(a.title)}</h3>
              ${a.description ? `<p class="text-muted" style="margin:6px 0 0;font-size:13px;">${esc(a.description)}</p>` : ''}
            </div>
          </article>`;
      }).join('')}</div>`;
    }

    return `
      <div class="screen-head">
        <h2 class="screen-title">Noticias · ${esc(activeComp.shortName)}</h2>
        <div class="row-gap-8" style="gap:6px;align-items:center;">
          <button class="section-pill${newsLanguage !== 'en' ? ' active' : ''}" data-action="set-news-lang" data-lang="es" aria-label="Noticias en Español">ES</button>
          <button class="section-pill${newsLanguage === 'en' ? ' active' : ''}" data-action="set-news-lang" data-lang="en" aria-label="Noticias en Inglés">EN</button>
          <button class="icon-btn" data-action="refresh-news" aria-label="Actualizar noticias">${iconSpan('refresh')}</button>
        </div>
      </div>
      ${body}`;
  }

  function renderTransfersScreen(state, activeComp, userRumours) {
    const statuses = [
      { id: null, label: 'Todos' },
      { id: 'CONFIRMED', label: 'Confirmado' },
      { id: 'RUMOUR', label: 'Rumor' },
      { id: 'SCOUTING', label: 'Seguimiento' }
    ];
    const combined = [...userRumours, ...(state.transfersState.data || [])]
      .filter((it) => !state.transferFilter || it.status === state.transferFilter);

    let listHtml = '';
    if (state.transfersState.status === 'loading' && !combined.length) listHtml = loadingCard();
    else if (state.transfersState.status === 'error' && !combined.length) listHtml = emptyOrErrorCard(state.transfersState.error, 'refresh-transfers');
    else if (!combined.length) listHtml = emptyOrErrorCard('No hay movimientos para este filtro.', 'refresh-transfers');
    else {
      listHtml = `<div class="col-gap-12">${combined.map((it) => {
        const stColor = it.status === 'CONFIRMED' ? 'var(--live)' : it.status === 'RUMOUR' ? 'var(--warn)' : 'var(--blue)';
        const stBg = it.status === 'CONFIRMED' ? 'rgba(61,220,132,0.16)' : it.status === 'RUMOUR' ? 'rgba(255,194,61,0.16)' : 'rgba(77,141,255,0.16)';
        const stLbl = it.status === 'CONFIRMED' ? 'Confirmado' : it.status === 'RUMOUR' ? 'Rumor' : 'Seguimiento';
        return `
          <div class="card col-gap-10">
            <div class="row-between">
              <span class="status-badge" style="color:${stColor};background:${stBg};">${stLbl}</span>
              <div class="row-gap-8" style="gap:2px;">
                <button class="icon-btn" style="min-width:34px;min-height:34px;" data-action="share-transfer" data-title="${esc(it.title)}" data-desc="${esc(it.description)}">${iconSpan('share', false, 'font-size:18px;')}</button>
                ${it.isUserSubmitted
                  ? `<button class="icon-btn" style="min-width:34px;min-height:34px;" data-action="delete-rumour" data-id="${esc(it.id)}">${iconSpan('delete_outline', false, 'font-size:18px;color:var(--danger);')}</button>`
                  : (it.url ? `<button class="icon-btn" style="min-width:34px;min-height:34px;" data-action="open-url" data-url="${esc(it.url)}">${iconSpan('open_in_new', false, 'font-size:18px;color:var(--accent);')}</button>` : '')}
              </div>
            </div>
            <div style="font-size:14.5px;font-weight:700;">${esc(it.title)}</div>
            ${it.description ? `<div class="text-muted" style="font-size:13px;">${esc(it.description)}</div>` : ''}
            <div class="text-faint" style="font-size:11px;">${esc(it.source)} · ${esc(FF.Format.formatRelativeDate(it.dateIso))}</div>
          </div>`;
      }).join('')}</div>`;
    }

    return `
      <div class="card row-between" style="border-color:rgba(255,77,46,0.45);">
        <div>
          <div class="text-accent" style="font-size:11.5px;font-weight:800;letter-spacing:0.06em;">TRANSFER ZONE</div>
          <div style="font-size:16px;font-weight:700;">Mercado de fichajes · ${esc(activeComp.shortName)}</div>
        </div>
        <button class="btn-primary" style="min-height:40px;padding:8px 14px;" data-action="open-add-rumour">${iconSpan('add', true, 'font-size:18px;')}<span>Aportar</span></button>
      </div>
      <div class="pill-strip">
        ${statuses.map((s) => `<button class="filter-chip${state.transferFilter === s.id ? ' active' : ''}" data-action="set-transfer-filter" data-status="${s.id || ''}">${esc(s.label)}</button>`).join('')}
      </div>
      ${listHtml}`;
  }

  function renderYouthScreen(state, persisted) {
    const followed = new Set(persisted.favoriteYouthClubs.map((c) => c.name));
    const norm = (s) => String(s || '').trim().toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
    const q = norm(state.youthQuery);
    const cat = state.youthCategory || 'ALL';
    const reg = state.youthRegion || 'ALL';

    const clubs = (FF.YOUTH_CLUBS || []).filter((club) => {
      if (cat !== 'ALL' && !club.categories.includes(cat)) return false;
      if (reg !== 'ALL' && club.region !== reg) return false;
      if (!q) return true;
      return norm(club.name).includes(q) ||
        norm(club.city).includes(q) ||
        norm(club.divisions).includes(q) ||
        club.categories.some((c) => norm(c).includes(q));
    });

    return `
      <div class="screen-head">
        <div>
          <h2 class="screen-title">Fútbol Base · RFCyLF</h2>
          <p class="screen-sub">Buscador de clubes y canteras de Valladolid y Castilla y León (${clubs.length})</p>
        </div>
        <button class="icon-btn" data-action="open-url" data-url="https://www.fcylf.es/competiciones" aria-label="Competiciones FCyLF">${iconSpan('open_in_new', false, 'color:var(--accent);')}</button>
      </div>
      <div class="youth-banner">
        ${iconSpan('shield', true, 'color:var(--accent);flex-shrink:0;')}
        <div>
          <strong>Privacidad de menores (RGPD · RFCyLF):</strong> las actas, fichas federativas y fotografías de jugadores menores de edad están protegidas por la Intranet de la Federación de Castilla y León y no son públicas. Pulsa cualquier club para ver sus categorías y acceder al portal oficial.
        </div>
      </div>
      <div class="search-wrap">
        <span class="search-icon">${iconSpan('search', false, 'color:var(--accent);')}</span>
        <input id="youthSearchInput" class="input-box" type="text" placeholder="Buscar club, localidad o categoría (ej. Parquesol, Tordesillas)..." value="${esc(state.youthQuery)}" />
        ${state.youthQuery ? `<button class="icon-btn clear-btn" data-action="clear-youth-search" aria-label="Limpiar búsqueda">${iconSpan('close')}</button>` : ''}
      </div>
      <div class="pill-strip">
        ${(FF.YOUTH_CATEGORY_FILTERS || []).map((f) => `<button class="section-pill${cat === f.id ? ' active' : ''}" data-action="set-youth-cat" data-cat="${esc(f.id)}">${esc(f.label)}</button>`).join('')}
      </div>
      <div class="pill-strip">
        ${(FF.YOUTH_REGION_FILTERS || []).map((f) => `<button class="filter-chip${reg === f.id ? ' active' : ''}" data-action="set-youth-reg" data-reg="${esc(f.id)}">${esc(f.label)}</button>`).join('')}
      </div>
      ${clubs.length === 0
        ? emptyOrErrorCard('No hay clubes de fútbol base que coincidan con ese filtro o búsqueda.')
        : `<div class="col-gap-10">
            ${clubs.map((club) => {
              const isF = followed.has(club.name);
              return `
                <div class="card youth-club-card" style="border-color:${isF ? 'var(--warn)' : 'var(--line)'};" data-action="open-youth-club" data-club-id="${esc(club.id)}">
                  ${youthClubCrest(club, 40)}
                  <div style="flex:1;min-width:0;">
                    <div style="font-size:14px;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(club.name)}</div>
                    <div class="text-muted" style="font-size:11.5px;">${esc(club.city)} · ${esc(club.region)}</div>
                    <div style="display:flex;flex-wrap:wrap;gap:4px;margin-top:6px;">
                      ${club.categories.slice(0, 5).map((c) => `<span class="youth-tag">${esc(c)}</span>`).join('')}
                      ${club.categories.length > 5 ? `<span class="youth-tag">+${club.categories.length - 5}</span>` : ''}
                    </div>
                  </div>
                  <button class="icon-btn" data-action="toggle-youth" data-club="${esc(club.name)}" data-cat="${esc(club.divisions)}" aria-label="Seguir club">
                    ${iconSpan(isF ? 'star' : 'star_outline', isF, `font-size:20px;color:${isF ? 'var(--warn)' : 'var(--text-faint)'};`)}
                  </button>
                  ${iconSpan('chevron_right', false, 'color:var(--text-muted);')}
                </div>`;
            }).join('')}
          </div>`}`;
  }

  function renderAiEntityShortcuts(matchedTeams, matchedMatches, fromSearchModal = false) {
    const teams = matchedTeams || [];
    const matches = matchedMatches || [];
    if (!teams.length && !matches.length) return '';
    const extraAttr = fromSearchModal ? ' data-from-search-ai="1"' : '';
    return `
      <div class="col-gap-10" style="margin-top:8px;">
        ${teams.length ? `
          <div style="display:flex;flex-wrap:wrap;gap:8px;">
            ${teams.map((t) => `
              <button class="ai-entity-chip" data-action="open-team"${extraAttr} data-team-id="${esc(t.id)}" data-team-name="${esc(t.name)}" data-league-id="${esc(t.leagueId)}">
                ${teamCrest(t.logo, t.name, 22)}
                <span>
                  <strong style="display:block;font-size:12.5px;">${esc(t.name)}</strong>
                  <span class="text-muted" style="font-size:10.5px;">${esc(FF.Competitions.get(t.leagueId).shortName)}</span>
                </span>
                ${iconSpan('chevron_right', false, 'font-size:17px;color:var(--accent);')}
              </button>`).join('')}
          </div>` : ''}
        ${matches.length ? `
          <div class="col-gap-10" style="gap:6px;">
            ${matches.map((ev) => {
              const stText = ev.state === 'LIVE'
                ? `EN DIRECTO ${ev.home.score}-${ev.away.score}`
                : (ev.state === 'POST' ? `FINAL ${ev.home.score}-${ev.away.score}` : (ev.epochMs ? FF.Format.dateTime(ev.epochMs) : ev.statusDetail));
              return `
                <button class="ai-match-shortcut" data-action="open-match"${extraAttr} data-match-id="${esc(ev.id)}">
                  ${teamCrest(ev.home.logo, ev.home.name, 20)}
                  <span style="flex:1;min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-weight:600;font-size:12.5px;">${esc(ev.home.shortName || ev.home.name)} vs ${esc(ev.away.shortName || ev.away.name)}</span>
                  <span style="font-size:11px;font-weight:700;color:${ev.state === 'LIVE' ? 'var(--live)' : 'var(--accent)'};">${esc(stText)}</span>
                  ${iconSpan('chevron_right', false, 'font-size:17px;color:var(--text-muted);')}
                </button>`;
            }).join('')}
          </div>` : ''}
      </div>`;
  }

  function renderAiScreen(state, activeComp) {
    const footballPrompts = [
      '¿Cuándo juega el Pucela?',
      '¿Cuándo juega el Real Madrid?',
      '¿Cómo va la clasificación?',
      '¿Quién es el pichichi?'
    ];
    const appGuidePrompts = [
      '¿Cómo uso la Pizarra táctica?',
      '¿Cómo sigo a mi equipo favorito?',
      '¿Dónde veo 1ª y 2ª RFEF?',
      '¿Cómo traduzco las noticias?'
    ];

    const msgsHtml = state.aiChatMessages.map((msg) => {
      if (msg.isUser) {
        return `<div class="ai-bubble-row user"><div class="ai-bubble-user">${esc(msg.text)}</div></div>`;
      }
      return `
        <div class="ai-bubble-bot${msg.isError ? ' error' : ''}">
          <div class="ai-bubble-head">
            ${msg.isError ? iconSpan('error_outline', true, 'font-size:16px;color:var(--danger);') : aiLogoSvg(18, true)}
            <strong style="font-size:12px;color:${msg.isError ? 'var(--danger)' : 'var(--accent)'};">${msg.isError ? 'Error del asistente' : 'FGFootBall IA'}</strong>
            ${msg.contextLabel ? `<span class="ai-ctx-pill">${esc(msg.contextLabel)}</span>` : ''}
            ${msg.modelUsed ? `<span class="text-faint" style="margin-left:auto;font-size:11px;">${esc(msg.modelUsed)}</span>` : ''}
          </div>
          <div class="ai-bubble-text">${formatAiHtml(msg.text)}</div>
          ${msg.isError ? `<button class="btn-outlined" style="margin-top:8px;" data-action="retry-ai-last">${iconSpan('refresh', false, 'font-size:16px;')} Reintentar</button>` : ''}
          ${renderAiEntityShortcuts(msg.matchedTeams, msg.matchedMatches, false)}
        </div>`;
    }).join('');

    const loadingHtml = state.aiChatLoading ? `
      <div class="ai-bubble-bot">
        <div class="ai-bubble-head">
          <span class="spinner" style="width:16px;height:16px;border-width:2px;"></span>
          <strong style="font-size:12px;color:var(--accent);">Consultando datos en directo y preparando respuesta…</strong>
        </div>
      </div>` : '';

    const promptsHtml = (!state.aiChatMessages.length && !state.aiChatLoading) ? `
      <div class="col-gap-10" style="gap:8px;">
        <div class="text-accent" style="font-size:12.5px;font-weight:700;">Fútbol en directo y horarios</div>
        <div style="display:flex;flex-wrap:wrap;gap:8px;">
          ${footballPrompts.map((p) => `<button class="ai-prompt-chip" data-action="ask-ai-quick" data-prompt="${esc(p)}" ${state.aiChatLoading ? 'disabled' : ''}>${iconSpan('auto_awesome', false, 'font-size:15px;color:var(--accent);')}<span>${esc(p)}</span></button>`).join('')}
        </div>
        <div class="text-muted" style="font-size:12.5px;font-weight:700;margin-top:4px;">Preguntas sobre cómo usar la app</div>
        <div style="display:flex;flex-wrap:wrap;gap:8px;">
          ${appGuidePrompts.map((p) => `<button class="ai-prompt-chip" data-action="ask-ai-quick" data-prompt="${esc(p)}" ${state.aiChatLoading ? 'disabled' : ''}>${iconSpan('help_outline', false, 'font-size:15px;color:var(--accent);')}<span>${esc(p)}</span></button>`).join('')}
        </div>
      </div>` : '';

    return `
      <div class="ai-screen-wrap">
        <img class="ai-screen-bg" src="./assets/ai_bg.png" alt="" aria-hidden="true" />
        <div class="ai-screen-fg">
          <div class="card" style="border-color:color-mix(in srgb, var(--accent) 40%, transparent);">
            <div class="row-gap-8" style="gap:12px;">
              ${aiLogoSvg(44, true)}
              <div style="flex:1;min-width:0;">
                <h2 class="screen-title" style="font-size:22px;">Asistente IA</h2>
                <p class="screen-sub" style="margin-top:2px;">Horarios en directo (ej. Pucela, Barça, Atleti) y guía completa de FGFootBall · ${esc(activeComp.name)}</p>
              </div>
              ${state.aiChatMessages.length ? `<button class="icon-btn" data-action="clear-ai-chat" title="Limpiar chat" aria-label="Limpiar chat">${iconSpan('delete_sweep')}</button>` : ''}
            </div>
          </div>

          ${promptsHtml}

          ${(msgsHtml || loadingHtml) ? `<div class="col-gap-10">${msgsHtml}${loadingHtml}</div>` : ''}

          <form id="aiChatForm" class="card ai-composer">
            <input id="aiChatInput" class="input-box" type="text" placeholder="Pregunta por un partido (ej. ¿cuándo juega el Pucela?) o cómo usar la app..." value="${esc(state.aiTabInput)}" ${state.aiChatLoading ? 'disabled' : ''} />
            <button type="submit" class="btn-primary ai-send-btn" ${state.aiChatLoading ? 'disabled' : ''} aria-label="Enviar pregunta">
              ${iconSpan('send', false, 'font-size:19px;')}
            </button>
          </form>
        </div>
      </div>`;
  }

  function renderSearchScreen(state, matchingTeams) {
    const suggestions = ['Lamine Yamal', 'Kylian Mbappé', 'Vinícius Júnior', 'Jude Bellingham', 'Pedri', 'Real Madrid', 'Barcelona', 'Real Valladolid'];
    const aiSuggestions = ['¿Cuándo juega el Pucela?', '¿Cuándo juega el Real Madrid?', '¿Cómo va la clasificación de LaLiga?', '¿Cómo sigo a un equipo?'];
    const cleanQ = state.searchQuery.trim();
    let resultsHtml = '';
    if (cleanQ.length < 2) {
      resultsHtml = `
        <div class="text-accent" style="font-size:13.5px;font-weight:700;">Preguntar al Menú de IA</div>
        <div style="display:flex;flex-wrap:wrap;gap:8px;">
          ${aiSuggestions.map((p) => `<button class="ai-prompt-chip" data-action="ask-search-ai" data-prompt="${esc(p)}">${iconSpan('auto_awesome', false, 'font-size:15px;color:var(--accent);')}<span>${esc(p)}</span></button>`).join('')}
        </div>
        <div class="text-muted" style="font-size:13.5px;font-weight:600;margin-top:4px;">Búsquedas rápidas</div>
        <div class="pill-strip">
          ${suggestions.map((s) => `<button class="section-pill" data-action="quick-search" data-term="${esc(s)}">${esc(s)}</button>`).join('')}
        </div>`;
    } else {
      let playersBlock = '';
      if (state.playerSearchState.status === 'loading') playersBlock = loadingCard('Buscando en ESPN…');
      else if (state.playerSearchState.status === 'error') playersBlock = emptyOrErrorCard(state.playerSearchState.error);
      else if (!state.playerSearchState.data.length) playersBlock = emptyOrErrorCard(`No se encontraron futbolistas con "${state.searchQuery}".`);
      else {
        playersBlock = `<div class="col-gap-10">${state.playerSearchState.data.map((p) => `
          <button class="card row-gap-8" style="width:100%;text-align:left;" data-action="open-player" data-player-id="${esc(p.id)}" data-player-name="${esc(p.name)}" data-league-id="${esc(p.defaultLeague)}" data-club-name="${esc(p.detail)}">
            ${playerAvatar(p.photoUrl, p.name, 42, p.fallbackPhotoUrl || FF.EspnService.espnPlayerPhoto(p.id))}
            <div style="flex:1;min-width:0;">
              <div style="font-size:14px;font-weight:700;">${esc(p.name)}</div>
              ${p.detail ? `<div class="text-muted" style="font-size:12px;">${esc(p.detail)}</div>` : ''}
            </div>
            ${iconSpan('chevron_right', false, 'color:var(--accent);')}
          </button>`).join('')}</div>`;
      }

      const clubsBlock = matchingTeams.length ? `
        <div class="section-heading">Clubes y Selecciones (${matchingTeams.length})</div>
        <div class="col-gap-10">${matchingTeams.map((t) => `
          <button class="card row-gap-8" style="width:100%;text-align:left;" data-action="open-team" data-team-id="${esc(t.id)}" data-team-name="${esc(t.name)}" data-league-id="${esc(t.leagueId)}">
            ${teamCrest(t.logo, t.name, 32)}
            <div style="flex:1;min-width:0;">
              <div style="font-size:14px;font-weight:700;">${esc(t.name)}</div>
              <div class="text-muted" style="font-size:11.5px;">${esc(t.isYouth || t.leagueId === 'rfef.youth' ? `Fútbol Base RFCyLF · ${t.city || 'Castilla y León'}` : FF.Competitions.get(t.leagueId).name)}</div>
            </div>
            ${iconSpan('chevron_right', false, 'color:var(--text-muted);')}
          </button>`).join('')}</div>` : '';

      resultsHtml = `
        <div class="text-accent" style="font-size:13.5px;font-weight:700;">Futbolistas (Ficha de Jugador)</div>
        ${playersBlock}
        ${clubsBlock}`;
    }

    const aiBanner = cleanQ.length >= 2 ? `
      <button class="ai-banner-card" data-action="ask-search-ai" data-prompt="${esc(cleanQ)}">
        ${aiLogoSvg(32, true)}
        <div style="flex:1;min-width:0;text-align:left;">
          <div class="text-accent" style="font-size:12.5px;font-weight:700;">Menú de IA · Preguntar a la IA</div>
          <div style="font-size:12.5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">Consultar con datos en directo sobre «${esc(cleanQ)}»</div>
        </div>
        ${iconSpan('chevron_right', false, 'color:var(--accent);')}
      </button>` : '';

    return `
      <h2 class="screen-title">Buscar futbolistas, clubes o preguntar a la IA</h2>
      <p class="screen-sub">Busca jugadores, clubes y selecciones o pregunta en lenguaje natural (ej. «¿cuándo juega el Pucela?») para abrir el Menú de IA.</p>
      <div class="search-wrap">
        <span class="search-icon">${iconSpan('search', false, 'color:var(--accent);')}</span>
        <input id="globalSearchInput" class="input-box" style="${cleanQ.length >= 2 ? 'padding-right:84px;' : ''}" type="text" placeholder="Busca equipo, jugador o pregunta a la IA (ej. ¿cuándo juega el Pucela?)..." value="${esc(state.searchQuery)}" />
        ${cleanQ.length >= 2 ? `<button class="icon-btn" style="position:absolute;right:${state.searchQuery ? '44px' : '4px'};top:50%;transform:translateY(-50%);" data-action="ask-search-ai" data-prompt="${esc(cleanQ)}" aria-label="Preguntar a la IA">${aiLogoSvg(24, true)}</button>` : ''}
        ${state.searchQuery ? `<button class="icon-btn clear-btn" data-action="clear-search" aria-label="Limpiar">${iconSpan('close')}</button>` : ''}
      </div>
      ${aiBanner}
      ${resultsHtml}`;
  }

  function renderFavoritesScreen(persisted) {
    return `
      <h2 class="screen-title">Tus Favoritos</h2>
      <div class="text-accent" style="font-size:13.5px;font-weight:700;">Equipos seguidos (${persisted.favoriteTeams.length})</div>
      ${persisted.favoriteTeams.length === 0
        ? emptyOrErrorCard('Todavía no sigues ningún equipo. Abre cualquier club o selección y pulsa Seguir.')
        : `<div class="col-gap-10">${persisted.favoriteTeams.map((t) => `
          <div class="card row-gap-8">
            <button class="row-gap-8" style="flex:1;border:none;background:transparent;text-align:left;min-width:0;" data-action="open-team" data-team-id="${esc(t.id)}" data-team-name="${esc(t.name)}" data-league-id="${esc(t.leagueId)}">
              ${teamCrest(t.logo, t.name, 32)}
              <div style="min-width:0;">
                <div style="font-size:14px;font-weight:700;">${esc(t.name)}</div>
                <div class="text-muted" style="font-size:11.5px;">${esc(FF.Competitions.get(t.leagueId).shortName)}</div>
              </div>
            </button>
            <button class="icon-btn" data-action="unfollow-team" data-team-id="${esc(t.id)}">${iconSpan('star', true, 'color:var(--warn);')}</button>
          </div>`).join('')}</div>`}

      <div class="text-accent" style="font-size:13.5px;font-weight:700;">Futbolistas seguidos (${persisted.favoritePlayers.length})</div>
      ${persisted.favoritePlayers.length === 0
        ? `<div class="card col-gap-10">
            <div class="text-muted" style="font-size:13.5px;">Guarda futbolistas desde su Ficha de Jugador para consultar sus estadísticas al instante.</div>
            <div><button class="btn-outlined accent" data-action="select-dock" data-target="search">${iconSpan('person_search')}<span>Buscar futbolistas</span></button></div>
          </div>`
        : `<div class="col-gap-10">${persisted.favoritePlayers.map((p) => `
          <div class="card row-gap-8">
            <button class="row-gap-8" style="flex:1;border:none;background:transparent;text-align:left;min-width:0;" data-action="open-player" data-player-id="${esc(p.id)}" data-player-name="${esc(p.name)}" data-league-id="${esc(p.leagueId)}" data-club-name="${esc(p.detail)}">
              ${playerAvatar(p.photoUrl, p.name, 38, FF.EspnService.espnPlayerPhoto(p.id))}
              <div style="min-width:0;">
                <div style="font-size:14px;font-weight:700;">${esc(p.name)}</div>
                ${p.detail ? `<div class="text-muted" style="font-size:11.5px;">${esc(p.detail)}</div>` : ''}
              </div>
            </button>
            <button class="icon-btn" data-action="unfollow-player" data-player-id="${esc(p.id)}">${iconSpan('star', true, 'color:var(--warn);')}</button>
          </div>`).join('')}</div>`}

      <div class="text-accent" style="font-size:13.5px;font-weight:700;">Noticias guardadas (${persisted.savedNews.length})</div>
      ${persisted.savedNews.length === 0
        ? emptyOrErrorCard('Marca noticias con el icono de marcador para leerlas más tarde.')
        : `<div class="col-gap-10">${persisted.savedNews.map((n) => `
          <div class="card row-gap-8">
            <button style="flex:1;border:none;background:transparent;text-align:left;min-width:0;" data-action="open-url" data-url="${esc(n.articleUrl)}">
              <div style="font-size:14px;font-weight:700;">${esc(n.title)}</div>
              <div class="text-faint" style="font-size:11.5px;">${esc(n.byline)} · ${esc(FF.Format.formatRelativeDate(n.dateIso))}</div>
            </button>
            <button class="icon-btn" data-action="unsave-news" data-news-id="${esc(n.id)}">${iconSpan('bookmark_remove')}</button>
          </div>`).join('')}</div>`}`;
  }

  function renderAccountScreen(persisted) {
    const s = persisted.settings;
    const isDev = persisted.isDeveloperMode;
    const isEmailAccount = persisted.authProvider === 'email' && !!persisted.userEmail;
    const themeModes = [['DARK', 'Oscuro'], ['LIGHT', 'Claro'], ['SYSTEM', 'Sistema']];
    const alertScopes = [['ALL', 'Todos los partidos'], ['FAVORITES', 'Solo equipos seguidos'], ['OFF', 'Silenciadas']];

    return `
      <h2 class="screen-title">Cuenta y Ajustes</h2>
      <div class="card row-gap-8" style="gap:14px;">
        <label style="cursor:pointer;position:relative;">
          <input id="avatarFileInput" type="file" accept="image/*" style="display:none;" />
          <span class="player-avatar" style="width:62px;height:62px;border-color:var(--accent);">
            ${s.avatarUri ? `<img src="${esc(s.avatarUri)}" alt="Avatar" />` : iconSpan('person', true, 'font-size:30px;color:var(--accent);')}
          </span>
        </label>
        <div style="flex:1;min-width:0;">
          <div style="font-size:16px;font-weight:700;">${esc(s.userName)}</div>
          <div class="text-muted" style="font-size:13px;">${esc(s.userHandle)}</div>
          ${isDev
            ? `<div class="row-gap-8 text-warn" style="font-size:11.5px;margin-top:3px;gap:4px;">${iconSpan('code', true, 'font-size:14px;color:var(--warn);')}<span>Modo Desarrollador · Sin sesión (4526)</span></div>`
            : (isEmailAccount
              ? `<div class="row-gap-8 text-accent" style="font-size:11.5px;margin-top:3px;gap:4px;">${iconSpan('mail', true, 'font-size:14px;color:var(--accent);')}<span>Cuenta local · ${esc(persisted.userEmail)}</span></div>`
              : (persisted.userEmail ? `<div class="row-gap-8 text-live" style="font-size:11.5px;margin-top:3px;gap:4px;">${iconSpan('verified_user', true, 'font-size:14px;color:var(--live);')}<span>Google · ${esc(persisted.userEmail)}</span></div>` : ''))}
        </div>
        <button class="icon-btn" data-action="open-edit-profile" aria-label="Editar perfil">${iconSpan('edit', true, 'color:var(--accent);')}</button>
      </div>

      <div class="card col-gap-10">
        <div style="font-size:14px;font-weight:700;">Apariencia y color</div>
        <div class="text-muted" style="font-size:12px;font-weight:600;">Tema de la app</div>
        <div class="pill-strip">
          ${themeModes.map(([id, lbl]) => `<button class="filter-chip${s.themeMode === id ? ' active' : ''}" data-action="set-theme" data-mode="${id}">${lbl}</button>`).join('')}
        </div>
        <div style="height:1px;background:var(--line);margin:2px 0;"></div>
        <div class="text-muted" style="font-size:12px;font-weight:600;">Color principal</div>
        <div class="theme-color-grid">
          ${(FF.ThemeColor || []).map((tc) => {
            const isLightNow = document.documentElement.getAttribute('data-theme') === 'light';
            const hex = isLightNow ? tc.lightHex : tc.darkHex;
            const activeColor = (s.themeColor || 'CORAL_RED') === tc.id;
            return `
              <button class="theme-color-chip${activeColor ? ' active' : ''}" data-action="set-theme-color" data-color="${esc(tc.id)}" style="${activeColor ? `border-color:${hex};` : ''}">
                <span class="theme-swatch" style="background:${hex};">${activeColor ? iconSpan('check', true, 'font-size:13px;color:#fff;') : ''}</span>
                <span>${esc(tc.label)}</span>
              </button>`;
          }).join('')}
        </div>
      </div>

      <div class="card col-gap-10">
        <div style="font-size:14px;font-weight:700;">Liga inicial</div>
        <select id="defaultLeagueSelect" class="input-box">
          ${FF.Competitions.SELECTABLE.map((c) => `<option value="${esc(c.id)}"${c.id === FF.Competitions.normalizeSelectableId(s.defaultLeagueId) ? ' selected' : ''}>${esc(c.name)}</option>`).join('')}
        </select>
      </div>

      <div class="card col-gap-10">
        <div style="font-size:14px;font-weight:700;">Monitor de goles</div>
        ${alertScopes.map(([id, lbl]) => `
          <button class="row-gap-8" style="width:100%;padding:10px 12px;border-radius:12px;background:${s.alertScope === id ? 'var(--surface3)' : 'var(--surface2)'};border:1px solid ${s.alertScope === id ? 'var(--accent)' : 'var(--line)'};text-align:left;" data-action="set-alert-scope" data-scope="${id}">
            ${iconSpan(s.alertScope === id ? 'radio_button_checked' : 'radio_button_unchecked', true, `font-size:18px;color:${s.alertScope === id ? 'var(--accent)' : 'var(--text-muted)'};`)}
            <span style="font-size:13px;">${lbl}</span>
          </button>`).join('')}
      </div>

      <div class="card col-gap-10">
        <div class="row-between">
          <div style="font-size:14px;font-weight:700;">Buzón de alertas (${persisted.alertLogs.length})</div>
          ${persisted.alertLogs.length ? `<button style="border:none;background:transparent;color:var(--accent);font-weight:700;" data-action="clear-alerts">Limpiar</button>` : ''}
        </div>
        ${persisted.alertLogs.length === 0
          ? `<div class="text-muted" style="font-size:13px;">Sin avisos de goles recientes.</div>`
          : persisted.alertLogs.slice(0, 6).map((l) => `<div style="font-size:13px;">• ${esc(l.message)}</div>`).join('')}
      </div>

      <button class="card row-between" data-action="open-legal">
        <span style="font-size:14px;font-weight:600;">Privacidad, créditos y fuentes de datos</span>
        ${iconSpan('chevron_right', false, 'color:var(--text-muted);')}
      </button>

      <button class="btn-outlined danger" style="width:100%;" data-action="sign-out">
        ${iconSpan('logout', false, 'color:var(--danger);')}
        <span>${isDev ? 'Salir del modo desarrollador' : 'Cerrar sesión'}</span>
      </button>
      ${isEmailAccount ? `
        <button class="link-btn" style="align-self:center;color:var(--danger);padding:8px;" data-action="delete-local-account">
          Eliminar mi cuenta local
        </button>` : ''}`;
  }

  function renderPlusScreen(state, activeComp, persisted) {
    let secHtml = '';
    if (state.activePlusSection === 'PIZARRA') {
      const markerColor = state.tacticSide === 'Local' ? 'var(--accent)' : 'var(--blue)';
      secHtml = `
        <div class="pill-strip">
          ${['4-3-3', '4-4-2', '4-2-3-1', '3-5-2'].map((f) => `<button class="filter-chip${state.tacticFormation === f ? ' active' : ''}" data-action="set-formation" data-formation="${f}">${f}</button>`).join('')}
          <button class="filter-chip${state.tacticSide === 'Visitante' ? ' active' : ''}" data-action="toggle-tactic-side">${esc(state.tacticSide)}</button>
        </div>
        <div class="text-muted" style="font-size:12.5px;">Arrastra los jugadores sobre el campo para ajustar tu sistema táctico.</div>
        <div id="tacticalPitch" class="tactical-pitch">
          <svg viewBox="0 0 300 400" preserveAspectRatio="none" style="position:absolute;inset:0;width:100%;height:100%;pointer-events:none;">
            ${[0, 2, 4, 6].map((i) => `<rect x="0" y="${i * 50}" width="300" height="50" fill="rgba(21,105,63,0.45)"></rect>`).join('')}
            <rect x="14" y="14" width="272" height="372" fill="none" stroke="rgba(255,255,255,0.45)" stroke-width="2"></rect>
            <line x1="14" y1="200" x2="286" y2="200" stroke="rgba(255,255,255,0.45)" stroke-width="2"></line>
            <circle cx="150" cy="200" r="42" fill="none" stroke="rgba(255,255,255,0.45)" stroke-width="2"></circle>
            <rect x="72" y="14" width="156" height="64" fill="none" stroke="rgba(255,255,255,0.45)" stroke-width="2"></rect>
            <rect x="72" y="322" width="156" height="64" fill="none" stroke="rgba(255,255,255,0.45)" stroke-width="2"></rect>
          </svg>
          ${state.tacticNodes.map((n, idx) => `
            <div class="pitch-node" data-node-idx="${idx}" style="left:${n.xFraction * 100}%;top:${n.yFraction * 100}%;">
              <div class="pitch-token" style="background:${markerColor};">${esc(n.number)}</div>
              <div class="pitch-label">${esc(n.label)}</div>
            </div>`).join('')}
        </div>
        <div class="row-gap-8">
          <input id="lineupNameInput" class="input-box" type="text" placeholder="Nombre de la pizarra..." value="${esc(state.tacticName)}" />
          <button class="btn-primary" data-action="save-lineup">${iconSpan('save', true)}<span>Guardar</span></button>
        </div>
        ${persisted.savedLineups.length ? `
          <div class="section-heading">Pizarras guardadas (${persisted.savedLineups.length})</div>
          <div class="col-gap-10">${persisted.savedLineups.map((l) => `
            <div class="card row-between">
              <button style="flex:1;border:none;background:transparent;text-align:left;" data-action="load-lineup" data-id="${l.id}">
                <div style="font-size:14px;font-weight:700;">${esc(l.name)}</div>
                <div class="text-muted" style="font-size:11.5px;">${esc(l.formation)} · ${esc(l.side)}</div>
              </button>
              <button class="icon-btn" data-action="delete-lineup" data-id="${l.id}">${iconSpan('delete_outline', false, 'color:var(--danger);')}</button>
            </div>`).join('')}</div>` : ''}`;
    } else if (state.activePlusSection === 'AVANZADAS') {
      if (state.standingsState.status === 'loading') secHtml = loadingCard();
      else {
        const rows = state.standingsState.data?.rows || [];
        if (!rows.length) secHtml = emptyOrErrorCard('Selecciona una liga con clasificación activa para ver métricas avanzadas.');
        else {
          const bestAtk = rows.reduce((a, b) => (b.played && b.gf / b.played > (a.played ? a.gf / a.played : 0) ? b : a), rows[0]);
          const bestDef = rows.reduce((a, b) => (b.played && b.ga / b.played < (a.played ? a.ga / a.played : 99) ? b : a), rows[0]);
          const topScorer = state.leadersState.data?.scorers?.[0];
          secHtml = `
            <div class="col-gap-10">
              <div class="card"><div class="text-accent" style="font-size:12px;font-weight:700;">Mejor ataque</div><div style="font-size:16px;font-weight:700;margin-top:4px;">${esc(bestAtk.name)}</div><div class="text-muted" style="font-size:13px;">${bestAtk.gf} goles (${FF.Format.formatDecimal(bestAtk.played ? bestAtk.gf / bestAtk.played : 0)}/p)</div></div>
              <div class="card"><div class="text-accent" style="font-size:12px;font-weight:700;">Mejor defensa</div><div style="font-size:16px;font-weight:700;margin-top:4px;">${esc(bestDef.name)}</div><div class="text-muted" style="font-size:13px;">${bestDef.ga} encajados (${FF.Format.formatDecimal(bestDef.played ? bestDef.ga / bestDef.played : 0)}/p)</div></div>
              ${topScorer ? `<div class="card"><div class="text-accent" style="font-size:12px;font-weight:700;">Máximo realizador</div><div style="font-size:16px;font-weight:700;margin-top:4px;">${esc(topScorer.name)}</div><div class="text-muted" style="font-size:13px;">${Math.round(topScorer.value)} goles · ${esc(topScorer.team)}</div></div>` : ''}
            </div>`;
        }
      }
    } else if (state.activePlusSection === 'COMPARADOR') {
      const slot = (lbl, prof, side) => `
        <button class="card col-gap-10" style="flex:1;align-items:center;justify-content:center;min-height:100px;border-color:${prof ? 'var(--accent)' : 'var(--line)'};" data-action="open-comparator-pick" data-side="${side}">
          ${prof ? `${playerAvatar(prof.photoUrl, prof.name, 42)}<strong style="font-size:13.5px;">${esc(prof.name)}</strong><span class="text-faint" style="font-size:11px;">${esc(prof.clubName)}</span>` : `${iconSpan('person_add', true, 'color:var(--accent);')}<span class="text-muted" style="font-size:12.5px;">${lbl}</span>`}
        </button>`;
      const L = state.comparatorLeft;
      const R = state.comparatorRight;
      const metrics = L && R ? [
        ['Goles', L.stats?.goals || 0, R.stats?.goals || 0],
        ['Asistencias', L.stats?.assists || 0, R.stats?.assists || 0],
        ['Partidos', L.stats?.matches || 0, R.stats?.matches || 0],
        ['Titularidades', L.stats?.starts || 0, R.stats?.starts || 0],
        ['Minutos', L.stats?.minutes || 0, R.stats?.minutes || 0],
        ['Amarillas', L.stats?.yellowCards || 0, R.stats?.yellowCards || 0]
      ] : [];
      secHtml = `
        <div class="row-gap-8">${slot('Jugador 1', L, 'left')}${slot('Jugador 2', R, 'right')}</div>
        ${L && R ? `
          <div style="display:flex;justify-content:flex-end;"><button class="btn-outlined" data-action="clear-comparator">Reiniciar comparativa</button></div>
          <div class="card col-gap-12">
            ${metrics.map(([lbl, lv, rv]) => {
              const mx = Math.max(1, lv, rv);
              return `
                <div style="display:flex;flex-direction:column;gap:4px;">
                  <div class="row-between">
                    <span class="font-display text-accent" style="font-size:17px;font-weight:700;">${lv}</span>
                    <span class="text-muted" style="font-size:12px;">${lbl}</span>
                    <span class="font-display" style="font-size:17px;font-weight:700;color:var(--blue);">${rv}</span>
                  </div>
                  <div class="row-gap-8" style="gap:6px;">
                    <div class="bar-track" style="justify-content:flex-end;"><div class="bar-fill" style="width:${(lv / mx) * 100}%;background:var(--accent);"></div></div>
                    <div class="bar-track"><div class="bar-fill" style="width:${(rv / mx) * 100}%;background:var(--blue);"></div></div>
                  </div>
                </div>`;
            }).join('')}
          </div>` : ''}`;
    } else {
      let tbl = '';
      if (state.historyStandingsState.status === 'loading') tbl = loadingCard();
      else if (state.historyStandingsState.status === 'error') tbl = emptyOrErrorCard(state.historyStandingsState.error);
      else if (!(state.historyStandingsState.data?.rows || []).length) tbl = emptyOrErrorCard('Sin datos publicados para esta temporada histórica.');
      else tbl = standingsTableHtml(state.historyStandingsState.data.rows, state.historyStandingsState.data.leagueId);
      secHtml = `
        <p class="screen-sub">Archivo histórico · ${esc(activeComp.shortName)}</p>
        <div class="pill-strip">
          ${state.historyYears.map(([y, lbl]) => `<button class="section-pill${y === state.historySelectedYear ? ' active' : ''}" data-action="select-history-year" data-year="${y}">${esc(lbl)}</button>`).join('')}
        </div>
        ${tbl}`;
    }

    return `
      <h2 class="screen-title">FGFootBall Plus</h2>
      <div class="pill-strip">
        ${FF.PlusSection.map((s) => `<button class="section-pill${s.id === state.activePlusSection ? ' active' : ''}" data-action="select-plus" data-sec="${s.id}">${esc(s.label)}</button>`).join('')}
      </div>
      ${secHtml}`;
  }

  FF.Views = {
    renderApp() {
      const S = FF.Store;
      const state = S.state;
      const persisted = S.persisted;
      if (!persisted.authenticated) return renderAuthScreen(state);

      const activeComp = FF.Competitions.get(state.activeLeagueId);
      const favTeamIds = new Set(persisted.favoriteTeams.map((t) => t.id));
      const savedNewsIds = new Set(persisted.savedNews.map((n) => n.id));

      let mainBody = '';
      if (state.activeDockTab === 'home') {
        if (state.activeHomeSection === 'INICIO') mainBody = renderHomeScreen(state, activeComp);
        else if (state.activeHomeSection === 'RESULTADOS') mainBody = renderResultsScreen(state, activeComp, favTeamIds);
        else if (state.activeHomeSection === 'CLASIFICACION') {
          if (activeComp.id === 'rfef.1') mainBody = renderRfefScreen(state, false);
          else if (activeComp.id === 'rfef.2') mainBody = renderRfefScreen(state, true);
          else mainBody = renderStandingsScreen(state, activeComp);
        }
        else if (state.activeHomeSection === 'SELECCIONES') mainBody = renderNationalTeamsScreen(state);
        else if (state.activeHomeSection === 'ESTADISTICAS') mainBody = renderStatsScreen(state, activeComp);
        else if (state.activeHomeSection === 'NOTICIAS') mainBody = renderNewsScreen(state, activeComp, savedNewsIds, persisted.settings.newsLanguage || 'es');
        else if (state.activeHomeSection === 'FICHAJES') mainBody = renderTransfersScreen(state, activeComp, persisted.userRumours);
        else mainBody = renderYouthScreen(state, persisted);
      } else if (state.activeDockTab === 'search') {
        mainBody = renderSearchScreen(state, S.matchingTeams(state.searchQuery));
      } else if (state.activeDockTab === 'ai') {
        mainBody = renderAiScreen(state, activeComp);
      } else if (state.activeDockTab === 'favorites') {
        mainBody = renderFavoritesScreen(persisted);
      } else if (state.activeDockTab === 'account') {
        mainBody = renderAccountScreen(persisted);
      } else {
        mainBody = renderPlusScreen(state, activeComp, persisted);
      }

      return `
        <div class="app-shell">
          <aside class="nav-rail" aria-label="Navegación principal">
            ${FF.MainDockTab.map((t) => `
              <button class="rail-item${state.activeDockTab === t.route ? ' active' : ''}" data-action="select-dock" data-target="${t.route}">
                ${t.route === 'ai' ? aiLogoSvg(24, state.activeDockTab === t.route) : iconSpan(t.icon, state.activeDockTab === t.route)}
                <span>${esc(t.label)}</span>
              </button>`).join('')}
          </aside>

          <div class="main-column-wrap">
            <main class="main-column">
              <header class="top-header-bar">
                <button class="brand-btn" data-action="go-home">
                  ${logoSvg(30)}
                  <span class="brand-wordmark">FG<span>FootBall</span></span>
                </button>
                <button class="league-selector-pill" data-action="open-comp-picker">
                  ${competitionLogoHtml(activeComp, 26, true)}
                  <span class="league-pill-name">${esc(activeComp.shortName)}</span>
                  ${iconSpan('keyboard_arrow_down', false, 'font-size:18px;color:var(--text-muted);')}
                </button>
              </header>

              ${state.activeDockTab === 'home' ? `
                <nav class="pill-strip" aria-label="Secciones">
                  ${FF.HomeSection.map((s) => `
                    <button class="section-pill${state.activeHomeSection === s.id ? ' active' : ''}" data-action="select-section" data-target="${s.id}">
                      ${iconSpan(s.icon, false)}
                      <span>${esc(s.label)}</span>
                    </button>`).join('')}
                </nav>` : ''}

              ${state.goalBanner ? `<div class="goal-banner" data-action="dismiss-goal">${iconSpan('sports_soccer', true, 'color:var(--live);')}<span>${esc(state.goalBanner)}</span></div>` : ''}

              ${mainBody}
            </main>
          </div>
        </div>

        <div class="bottom-dock-wrap">
          <nav class="bottom-dock" aria-label="Menú inferior">
            ${FF.MainDockTab.map((t) => `
              <button class="dock-item${state.activeDockTab === t.route ? ' active' : ''}" data-action="select-dock" data-target="${t.route}">
                ${t.route === 'ai' ? aiLogoSvg(22, state.activeDockTab === t.route) : iconSpan(t.icon, state.activeDockTab === t.route)}
                <span>${esc(t.label)}</span>
              </button>`).join('')}
          </nav>
        </div>`;
    },

    renderModals() {
      const S = FF.Store;
      const state = S.state;
      const persisted = S.persisted;
      const modals = [];

      // 1. Competition Picker Dialog
      if (state.showCompetitionPicker) {
        const q = state.competitionFilter.trim().toLowerCase();
        const activeNormalizedId = FF.Competitions.normalizeSelectableId(state.activeLeagueId);
        const filtered = FF.Competitions.SELECTABLE.filter((c) => {
          if (!q) return true;
          const matchesSelf = c.name.toLowerCase().includes(q) || c.shortName.toLowerCase().includes(q) || c.code.toLowerCase().includes(q);
          const matchesChild = c.id === 'esp.1' && FF.Competitions.childrenOf('esp.1').some((ch) =>
            ch.name.toLowerCase().includes(q) || ch.shortName.toLowerCase().includes(q) || ch.code.toLowerCase().includes(q)
          );
          return matchesSelf || matchesChild;
        });

        modals.push(`
          <div class="modal-backdrop" data-backdrop-close="comp">
            <div class="modal-sheet compact" role="dialog" aria-label="Elegir competición">
              <div class="modal-header">
                <strong style="font-size:18px;">Elegir competición</strong>
                <button class="icon-btn" data-action="close-comp-picker">${iconSpan('close')}</button>
              </div>
              <div class="modal-body">
                <div class="search-wrap">
                  <span class="search-icon">${iconSpan('search')}</span>
                  <input id="compSearchInput" class="input-box" type="text" placeholder="Buscar competición..." value="${esc(state.competitionFilter)}" />
                </div>
                <div class="col-gap-10" style="gap:8px;">
                  ${filtered.map((c) => {
                    const sel = c.id === activeNormalizedId;
                    return `
                      <button class="row-gap-8" style="width:100%;padding:10px 12px;border-radius:14px;background:${sel ? 'var(--surface3)' : 'var(--surface2)'};border:1px solid ${sel ? 'var(--accent)' : 'var(--line)'};text-align:left;" data-action="select-league" data-league-id="${esc(c.id)}">
                        ${competitionLogoHtml(c, 32, sel)}
                        <span style="flex:1;">
                          <div style="font-size:14px;font-weight:600;">${esc(c.name)}</div>
                          ${c.id === 'esp.1' ? `<div class="text-faint" style="font-size:11px;">Incluye Hypermotion · 1ª RFEF · 2ª RFEF</div>` : (c.isNational ? `<div class="text-accent" style="font-size:11px;font-weight:600;">Selecciones</div>` : '')}
                        </span>
                        ${sel ? iconSpan('check_circle', true, 'color:var(--accent);') : ''}
                      </button>`;
                  }).join('')}
                </div>
              </div>
            </div>
          </div>`);
      }

      // 2. Match Detail Dialog
      if (state.matchDetail) {
        let body = '';
        if (state.matchDetail.status === 'loading') body = loadingCard('Cargando ficha del partido…');
        else {
          const d = state.matchDetail.data;
          const ev = d.event;
          const scoreTxt = ev.state === 'LIVE' || ev.state === 'POST' ? `${ev.home.score} - ${ev.away.score}` : 'VS';
          const tabs = ['Eventos', 'Estadísticas', 'Alineaciones', 'Minuto a minuto'];
          let tabBody = '';
          const showTabs = !ev.isRfef || d.rosters.length || d.keyEvents.length || d.stats.length;
          if (showTabs) {
            if (state.matchTab === 0) {
              tabBody = !d.keyEvents.length ? emptyOrErrorCard('Sin incidencias registradas todavía.') : d.keyEvents.map((k) => `
                <div class="card row-gap-8"><span class="font-display ${k.scoring ? 'text-live' : 'text-accent'}" style="width:46px;font-weight:700;font-size:16px;">${esc(k.clock)}</span><div><div class="text-muted" style="font-size:11px;">${esc(k.type || 'Evento')}</div><div style="font-size:13px;font-weight:600;">${esc((k.players || []).join(', ') || k.text)}</div></div></div>`).join('');
            } else if (state.matchTab === 1) {
              tabBody = !d.stats.length ? emptyOrErrorCard('Sin estadísticas disponibles.') : `<div class="card col-gap-10">${d.stats.map((s) => `<div class="row-between" style="font-size:13px;"><strong>${esc(s.homeValue)}</strong><span class="text-muted">${esc(s.label)}</span><strong>${esc(s.awayValue)}</strong></div>`).join('')}</div>`;
            } else if (state.matchTab === 2) {
              tabBody = !d.rosters.length ? emptyOrErrorCard('Alineaciones no publicadas.') : d.rosters.map((r) => `
                <div class="card col-gap-10" style="gap:6px;">
                  <div class="text-accent" style="font-size:14px;font-weight:700;">${esc(r.teamName)} ${r.formation ? `(${esc(r.formation)})` : ''}</div>
                  ${r.players.map((p) => {
                    const cleanPid = String(p.id || '').replace(/^fm:/, '');
                    const espnFb = !p.isRfef && /^\d+$/.test(cleanPid) ? FF.EspnService.espnPlayerPhoto(cleanPid) : '';
                    return `
                    <button class="row-gap-8" style="width:100%;border:none;background:transparent;padding:5px 0;text-align:left;" data-action="${p.id ? 'open-player' : ''}" data-player-id="${esc(p.id)}" data-player-name="${esc(p.name)}" data-league-id="${esc(ev.leagueId)}" data-club-name="${esc(r.teamName)}">
                      ${playerAvatar(p.photoUrl || espnFb, p.name, 32, p.fallbackPhotoUrl || espnFb)}
                      <span class="text-faint" style="width:24px;font-size:12px;">${esc(p.jersey || '—')}</span>
                      <span style="flex:1;font-size:13px;font-weight:${p.starter ? '600' : '400'};white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${esc(p.name)}</span>
                      <span class="text-muted" style="font-size:11.5px;">${esc(p.position)}</span>
                    </button>`;
                  }).join('')}
                </div>`).join('');
            } else {
              tabBody = !d.commentary.length ? emptyOrErrorCard('Sin narración minuto a minuto.') : d.commentary.slice(0, 40).map((c) => `
                <div class="card row-gap-8" style="align-items:flex-start;"><strong class="text-accent" style="width:42px;">${esc(c.clock || '•')}</strong><span style="font-size:13px;">${esc(c.text)}</span></div>`).join('');
            }
          }
          body = `
            <div class="card col-gap-10" style="align-items:center;text-align:center;">
              <div class="text-accent" style="font-size:12px;font-weight:700;">${esc(ev.leagueName)}${ev.note ? ' · ' + esc(ev.note) : ''}</div>
              <div class="row-between" style="width:100%;">
                <button style="flex:1;border:none;background:transparent;display:flex;flex-direction:column;align-items:center;gap:6px;" data-action="open-team-from-match" data-team-id="${esc(ev.home.id)}" data-team-name="${esc(ev.home.name)}" data-league-id="${esc(ev.leagueId)}">
                  ${teamCrest(ev.home.logo, ev.home.name, 48)}
                  <strong style="font-size:13.5px;">${esc(ev.home.shortName)}</strong>
                </button>
                <div style="padding:0 8px;">
                  <div class="font-display ${ev.state === 'LIVE' ? 'text-live' : ''}" style="font-size:34px;font-weight:800;">${esc(scoreTxt)}</div>
                  <div class="${ev.state === 'LIVE' ? 'text-live' : 'text-muted'}" style="font-size:11.5px;">${esc(ev.state === 'LIVE' ? ev.clock : ev.statusDetail)}</div>
                </div>
                <button style="flex:1;border:none;background:transparent;display:flex;flex-direction:column;align-items:center;gap:6px;" data-action="open-team-from-match" data-team-id="${esc(ev.away.id)}" data-team-name="${esc(ev.away.name)}" data-league-id="${esc(ev.leagueId)}">
                  ${teamCrest(ev.away.logo, ev.away.name, 48)}
                  <strong style="font-size:13.5px;">${esc(ev.away.shortName)}</strong>
                </button>
              </div>
              <div class="text-faint" style="font-size:11.5px;">${[FF.Format.formatFullDate(ev.epochMs), d.venue, d.officials[0] ? 'Árbitro: ' + d.officials[0] : ''].filter(Boolean).map(esc).join(' · ')}</div>
            </div>
            ${ev.isRfef && ev.sourceUrl ? `<button class="btn-outlined accent" data-action="open-url" data-url="${esc(ev.sourceUrl)}">${iconSpan('open_in_new', false, 'color:var(--accent);')}<span>Abrir ficha oficial en FotMob</span></button>` : ''}
            ${showTabs ? `<div class="pill-strip">${tabs.map((t, i) => `<button class="section-pill${state.matchTab === i ? ' active' : ''}" data-action="set-match-tab" data-tab="${i}">${t}</button>`).join('')}</div>${tabBody}` : ''}`;
        }
        modals.push(`
          <div class="modal-backdrop" data-backdrop-close="match">
            <div class="modal-sheet" role="dialog" aria-label="Detalle del partido">
              <div class="modal-header"><strong>Detalle del partido</strong><button class="icon-btn" data-action="close-match">${iconSpan('close')}</button></div>
              <div class="modal-body">${body}</div>
            </div>
          </div>`);
      }

      // 3. Team Detail Dialog
      if (state.teamDetail) {
        const team = state.teamDetail.data;
        const isFollowing = team && persisted.favoriteTeams.some((t) => t.id === team.id);
        let body = '';
        if (state.teamDetail.status === 'loading') body = loadingCard('Cargando plantilla y calendario…');
        else if (state.teamDetail.status === 'error') body = emptyOrErrorCard(state.teamDetail.error);
        else {
          body = `
            <div class="card row-gap-8" style="gap:14px;">
              ${teamCrest(team.logo, team.name, 54)}
              <div>
                <div class="font-display" style="font-size:24px;font-weight:800;">${esc(team.name)}</div>
                <div class="text-accent" style="font-size:12.5px;font-weight:600;">${esc(team.standingSummary || FF.Competitions.get(team.leagueId).name)}</div>
              </div>
            </div>
            <div class="row-gap-8">
              <button class="filter-chip${state.teamTab === 0 ? ' active' : ''}" data-action="set-team-tab" data-tab="0">Partidos (${team.events.length})</button>
              <button class="filter-chip${state.teamTab === 1 ? ' active' : ''}" data-action="set-team-tab" data-tab="1">Plantilla (${team.squad.length})</button>
            </div>
            ${state.teamTab === 0
              ? (team.events.length ? `<div class="match-list">${team.events.slice(0, 20).map(matchCardHtml).join('')}</div>` : emptyOrErrorCard('Sin partidos disponibles.'))
              : (!team.squad.length
                ? emptyOrErrorCard(team.isRfef ? 'Para ver jugadores RFEF, búscalos por nombre desde la pestaña Buscar.' : 'Plantilla no disponible para este club.')
                : `<div class="col-gap-10">${team.squad.map((p) => `
                  <button class="card row-gap-8" style="width:100%;text-align:left;" data-action="open-player-from-team" data-player-id="${esc(p.id)}" data-player-name="${esc(p.name)}" data-league-id="${esc(team.leagueId)}" data-club-id="${esc(team.id)}" data-club-name="${esc(team.name)}">
                    ${playerAvatar(p.photoUrl || FF.EspnService.espnPlayerPhoto(p.id), p.name, 36, p.fallbackPhotoUrl || FF.EspnService.espnPlayerPhoto(p.id))}
                    <span class="font-display text-accent" style="width:28px;font-size:18px;font-weight:800;">${esc(p.jersey || '—')}</span>
                    <div style="flex:1;min-width:0;">
                      <div style="font-size:14px;font-weight:700;">${esc(p.name)}</div>
                      <div class="text-muted" style="font-size:11.5px;">${[p.position, p.age ? `${p.age} años` : '', p.stats?.goals != null ? `${p.stats.goals} G` : '', p.stats?.matches != null ? `${p.stats.matches} PJ` : ''].filter(Boolean).map(esc).join(' · ')}</div>
                    </div>
                    ${iconSpan('chevron_right', false, 'color:var(--accent);')}
                  </button>`).join('')}</div>`)}`;
        }
        modals.push(`
          <div class="modal-backdrop" data-backdrop-close="team">
            <div class="modal-sheet" role="dialog" aria-label="Ficha del club">
              <div class="modal-header">
                <strong>Ficha del club</strong>
                <div class="row-gap-8" style="gap:2px;">
                  ${team ? `<button class="icon-btn" data-action="toggle-follow-team" aria-label="Seguir club">${iconSpan(isFollowing ? 'star' : 'star_outline', isFollowing, `color:${isFollowing ? 'var(--warn)' : 'var(--text-muted)'};`)}</button>` : ''}
                  <button class="icon-btn" data-action="close-team">${iconSpan('close')}</button>
                </div>
              </div>
              <div class="modal-body">${body}</div>
            </div>
          </div>`);
      }

      // 4. Player Profile Dialog
      if (state.playerProfile) {
        const p = state.playerProfile.data;
        const isFav = p && persisted.favoritePlayers.some((x) => x.id === p.id);
        const fmtScopeSpan = (opt) => {
          if (!opt) return '';
          if (opt.startYear != null && opt.active) return `${opt.startYear}–act.`;
          if (opt.startYear != null && opt.endYear != null && opt.endYear !== opt.startYear) return `${opt.startYear}–${opt.endYear}`;
          return String(opt.startYear ?? opt.endYear ?? '');
        };
        let body = '';
        if (state.playerProfile.status === 'loading') body = loadingCard('Consultando ficha del jugador…');
        else if (state.playerProfile.status === 'error') body = emptyOrErrorCard(state.playerProfile.error);
        else {
          const st = p.stats;
          const playedScopes = (p.scopeOptions && p.scopeOptions.length) ? p.scopeOptions : ((p.clubName || p.activeLeagueId) ? [{
            id: `fallback_${p.activeLeagueId}`,
            teamName: p.clubName || FF.EspnService.leagueDisplayName(p.activeLeagueId),
            leagueId: p.activeLeagueId,
            leagueName: p.isRfef ? '1ª / 2ª RFEF' : FF.EspnService.leagueDisplayName(p.activeLeagueId),
            clubId: p.clubId,
            teamLogo: p.clubId && /^\d+$/.test(String(p.clubId)) ? `https://a.espncdn.com/i/teamlogos/soccer/500/${p.clubId}.png` : '',
            endYear: p.activeSeasonYear,
            active: true
          }] : []);
          const activeOpt = playedScopes.find((o) => o.id === p.activeScopeId) || playedScopes.find((o) => o.leagueId === p.activeLeagueId) || playedScopes[0] || null;
          const activeTeamLabel = activeOpt?.teamName || p.clubName || FF.EspnService.leagueDisplayName(p.activeLeagueId);
          const activeCompLabel = activeOpt?.leagueName || FF.EspnService.leagueDisplayName(p.activeLeagueId);
          const activeSpan = fmtScopeSpan(activeOpt);
          const subText = [activeCompLabel, activeSpan].filter(Boolean).join(' · ');

          body = `
            <div class="card row-gap-8" style="gap:14px;">
              ${playerAvatar(p.photoUrl, p.name, 68, p.fallbackPhotoUrl || FF.EspnService.espnPlayerPhoto(p.id))}
              <div style="flex:1;min-width:0;">
                <div class="font-display" style="font-size:26px;font-weight:800;line-height:1.1;">${esc(p.name)}</div>
                <div class="text-accent" style="font-size:12.5px;font-weight:600;">${esc(activeTeamLabel)} · ${esc(activeCompLabel)} · ${p.activeSeasonYear}</div>
              </div>
            </div>
            ${playedScopes.length ? `
              <div class="row-gap-8">
                <button type="button" class="liquid-glass-pill" style="flex:1.48;" data-action="open-player-scope-menu">
                  ${activeOpt?.teamLogo ? `<span class="liquid-glass-crest">${teamCrest(activeOpt.teamLogo, activeTeamLabel, 22)}</span>` : ''}
                  <span class="liquid-glass-pill-txt">
                    <strong>${esc(activeTeamLabel)}</strong>
                    <small>${esc(subText)}</small>
                  </span>
                  <span class="liquid-glass-chevron">${iconSpan('keyboard_arrow_down')}</span>
                </button>
                <button type="button" class="liquid-glass-pill" style="flex:0.92;" data-action="open-player-year-menu">
                  <span class="liquid-glass-pill-txt">
                    <small>Temporada</small>
                    <strong>${p.activeSeasonYear}–${String(p.activeSeasonYear + 1).slice(-2)}</strong>
                  </span>
                  <span class="liquid-glass-chevron">${iconSpan('keyboard_arrow_down')}</span>
                </button>
              </div>
              ${p.careerLoading ? '<div class="liquid-glass-progress"><span></span></div>' : ''}
            ` : ''}
            <div class="metric-grid-2">
              <div class="metric-tile"><div class="lbl">Equipo</div><div class="val">${esc(p.clubName || '—')}</div></div>
              <div class="metric-tile"><div class="lbl">Nacionalidad</div><div class="val">${esc(p.nationality || '—')}</div></div>
              <div class="metric-tile"><div class="lbl">Edad actual</div><div class="val">${esc(p.age || '—')}</div></div>
              <div class="metric-tile"><div class="lbl">Posición</div><div class="val">${esc(p.position || '—')}</div></div>
            </div>
            <div class="section-heading">Estadísticas de la temporada</div>
            <div class="metric-grid-3">
              <div class="metric-tile"><div class="lbl">Titularidades</div><div class="val">${FF.Format.formatNumber(st?.starts)}</div></div>
              <div class="metric-tile"><div class="lbl">Suplente</div><div class="val">${FF.Format.formatNumber(st?.subs)}</div></div>
              <div class="metric-tile"><div class="lbl">Goles / part.</div><div class="val">${FF.Format.formatDecimal(st?.goalsPerMatch)}</div></div>
              <div class="metric-tile"><div class="lbl">Goles</div><div class="val">${FF.Format.formatNumber(st?.goals)}</div></div>
              <div class="metric-tile"><div class="lbl">Asistencias</div><div class="val">${FF.Format.formatNumber(st?.assists)}</div></div>
              <div class="metric-tile"><div class="lbl">Amarillas</div><div class="val">${FF.Format.formatNumber(st?.yellowCards)}</div></div>
              <div class="metric-tile"><div class="lbl">Rojas</div><div class="val">${FF.Format.formatNumber(st?.redCards)}</div></div>
              <div class="metric-tile"><div class="lbl">Partidos</div><div class="val">${FF.Format.formatNumber(st?.matches)}</div></div>
              <div class="metric-tile"><div class="lbl">Minutos</div><div class="val">${FF.Format.formatNumber(st?.minutes)}</div></div>
            </div>
            ${!st ? `<div class="text-muted" style="font-size:12.5px;">ESPN no publica estadísticas detalladas para esta competición y temporada.</div>` : ''}
            <div class="section-heading">Trayectoria histórica</div>
            ${!p.career?.length
              ? emptyOrErrorCard('La fuente no publica la trayectoria histórica de este futbolista.')
              : p.career.map((grp) => `
                <div class="card col-gap-10" style="gap:8px;">
                  <div class="text-accent" style="font-size:13px;font-weight:700;">${esc(grp.kindLabel)}</div>
                  ${grp.entries.map((e) => {
                    const yrs = e.startYear && e.active ? `${e.startYear} – act.` : (e.startYear && e.endYear ? `${e.startYear} – ${e.endYear}` : (e.startYear || e.endYear || '—'));
                    const meta = [e.apps != null ? `${e.apps} PJ` : '', e.goals != null ? `${e.goals} ${e.goals === 1 ? 'gol' : 'goles'}` : '', e.assists > 0 ? `${e.assists} asist.` : ''].filter(Boolean).join(' · ');
                    return `
                      <div class="row-gap-8" style="align-items:flex-start;">
                        <span class="${e.active ? 'text-live' : 'text-faint'}" style="width:94px;font-size:11.5px;flex-shrink:0;">${esc(yrs)}</span>
                        <div><div style="font-size:13px;font-weight:600;">${esc(e.team)}</div>${meta ? `<div class="text-muted" style="font-size:11px;">${esc(meta)}</div>` : ''}</div>
                      </div>`;
                  }).join('')}
                </div>`).join('')}`;
        }
        modals.push(`
          <div class="modal-backdrop" data-backdrop-close="player">
            <div class="modal-sheet" role="dialog" aria-label="Ficha de Jugador">
              <div class="modal-header">
                <div class="row-gap-8">
                  <button class="icon-btn" data-action="close-player">${iconSpan(state.returnTeamCtx ? 'arrow_back' : 'close')}</button>
                  <strong>Ficha de Jugador</strong>
                </div>
                ${p ? `<button class="icon-btn" data-action="toggle-follow-player">${iconSpan(isFav ? 'star' : 'star_outline', isFav, `color:${isFav ? 'var(--warn)' : 'var(--text-muted)'};`)}</button>` : ''}
              </div>
              <div class="modal-body">${body}</div>
            </div>
          </div>`);

        if (p && state.playerScopeMenuOpen) {
          const scopes = (p.scopeOptions && p.scopeOptions.length) ? p.scopeOptions : [];
          modals.push(`
            <div class="liquid-glass-backdrop" data-backdrop-close="player-scope">
              <div class="liquid-glass-sheet" role="dialog" aria-label="Equipos donde ha jugado">
                <div class="liquid-glass-handle"></div>
                <div class="row-between" style="margin-bottom:12px;">
                  <div>
                    <div style="font-size:16px;font-weight:800;">Equipos donde ha jugado</div>
                    <div class="text-muted" style="font-size:12px;">${esc(p.name)} · ${scopes.length} ${scopes.length === 1 ? 'equipo' : 'equipos'}</div>
                  </div>
                  <button class="liquid-glass-close" data-action="close-player-scope-menu">${iconSpan('close')}</button>
                </div>
                <div class="col-gap-10" style="overflow-y:auto;max-height:58vh;">
                  ${scopes.map((opt) => {
                    const selected = opt.id === p.activeScopeId;
                    const span = fmtScopeSpan(opt);
                    const cMeta = [opt.apps != null ? `${opt.apps} PJ` : '', opt.goals != null ? `${opt.goals} ${opt.goals === 1 ? 'gol' : 'goles'}` : ''].filter(Boolean).join(' · ');
                    const sub = [opt.leagueName, span, cMeta].filter(Boolean).join(' · ');
                    return `
                      <button type="button" class="liquid-glass-option${selected ? ' active' : ''}" data-action="select-player-scope" data-scope-id="${esc(opt.id)}" data-league-id="${esc(opt.leagueId)}">
                        <span class="liquid-glass-crest lg">${teamCrest(opt.teamLogo, opt.teamName, 28)}</span>
                        <span class="liquid-glass-option-body">
                          <span class="liquid-glass-option-title">
                            <strong>${esc(opt.teamName)}</strong>
                            ${opt.active && !opt.isNational ? '<span class="liquid-glass-tag live">Actual</span>' : ''}
                            ${opt.isNational ? '<span class="liquid-glass-tag nat">Selección</span>' : ''}
                          </span>
                          ${sub ? `<small>${esc(sub)}</small>` : ''}
                        </span>
                        <span class="${selected ? 'text-accent' : 'text-muted'}">${iconSpan(selected ? 'check_circle' : 'chevron_right', selected)}</span>
                      </button>`;
                  }).join('')}
                </div>
              </div>
            </div>`);
        }

        if (p && state.playerYearMenuOpen) {
          const activeOpt = (p.scopeOptions || []).find((o) => o.id === p.activeScopeId);
          const teamTitle = activeOpt?.teamName || p.clubName || FF.EspnService.leagueDisplayName(p.activeLeagueId);
          const yrs = (p.availableYears && p.availableYears.length) ? p.availableYears : [p.activeSeasonYear];
          modals.push(`
            <div class="liquid-glass-backdrop" data-backdrop-close="player-year">
              <div class="liquid-glass-sheet compact" role="dialog" aria-label="Temporada">
                <div class="liquid-glass-handle"></div>
                <div class="row-between" style="margin-bottom:12px;">
                  <div>
                    <div style="font-size:16px;font-weight:800;">Temporada</div>
                    <div class="text-muted" style="font-size:12px;">${esc(teamTitle)}</div>
                  </div>
                  <button class="liquid-glass-close" data-action="close-player-year-menu">${iconSpan('close')}</button>
                </div>
                <div class="col-gap-10" style="overflow-y:auto;max-height:52vh;">
                  ${yrs.map((y) => {
                    const selected = y === p.activeSeasonYear;
                    return `
                      <button type="button" class="liquid-glass-option${selected ? ' active' : ''}" data-action="select-player-year" data-year="${y}">
                        <strong>${y}–${String(y + 1).slice(-2)}</strong>
                        ${selected ? `<span class="text-accent">${iconSpan('check_circle', true)}</span>` : ''}
                      </button>`;
                  }).join('')}
                </div>
              </div>
            </div>`);
        }
      }

      // 5. Date Picker, Add Rumour, Comparator Picker, Edit Profile, Legal Modals
      if (state.showDatePicker) {
        modals.push(`
          <div class="modal-backdrop" data-backdrop-close="datepicker">
            <div class="modal-sheet compact">
              <div class="modal-header"><strong>Elegir fecha</strong><button class="icon-btn" data-action="close-date-picker">${iconSpan('close')}</button></div>
              <form id="datePickerForm" class="modal-body">
                <input id="datePickerInput" class="input-box" type="date" value="${esc(FF.Format.isoInputFromYmd(state.resultsDateYmd))}" required />
                <button type="submit" class="btn-primary">Aplicar</button>
              </form>
            </div>
          </div>`);
      }

      if (state.showAddRumourModal) {
        modals.push(`
          <div class="modal-backdrop" data-backdrop-close="rumour">
            <div class="modal-sheet compact">
              <div class="modal-header"><strong>Aportar movimiento o rumor</strong><button class="icon-btn" data-action="close-add-rumour">${iconSpan('close')}</button></div>
              <form id="addRumourForm" class="modal-body">
                <input id="rumourTitleInput" class="input-box" type="text" placeholder="Titular (ej. Jugador → Club)" required />
                <textarea id="rumourDescInput" class="input-box" rows="3" placeholder="Detalles"></textarea>
                <select id="rumourStatusSelect" class="input-box">
                  <option value="RUMOUR">Rumor</option>
                  <option value="CONFIRMED">Confirmado</option>
                  <option value="SCOUTING">Seguimiento</option>
                </select>
                <button type="submit" class="btn-primary">Publicar</button>
              </form>
            </div>
          </div>`);
      }

      if (state.comparatorPickSide) {
        modals.push(`
          <div class="modal-backdrop" data-backdrop-close="comparator">
            <div class="modal-sheet compact">
              <div class="modal-header"><strong>Elegir futbolista</strong><button class="icon-btn" data-action="close-comparator-pick">${iconSpan('close')}</button></div>
              <div class="modal-body">
                <input id="comparatorSearchInput" class="input-box" type="text" placeholder="Nombre del jugador..." value="${esc(state.comparatorQuery)}" />
                ${state.comparatorLoading ? loadingCard('Buscando…') : ''}
                ${state.comparatorResults.map((r) => `
                  <button class="card row-gap-8" style="width:100%;text-align:left;padding:10px 12px;" data-action="pick-comparator-item" data-id="${esc(r.id)}" data-name="${esc(r.name)}" data-league="${esc(r.defaultLeague)}" data-detail="${esc(r.detail)}">
                    ${playerAvatar(r.photoUrl || FF.EspnService.espnPlayerPhoto(String(r.id || '').replace(/^fm:/, '')), r.name, 34, r.fallbackPhotoUrl)}
                    <div style="flex:1;min-width:0;">
                      <strong style="display:block;">${esc(r.name)}</strong>
                      ${r.detail ? `<div class="text-muted" style="font-size:11.5px;">${esc(r.detail)}</div>` : ''}
                    </div>
                  </button>`).join('')}
              </div>
            </div>
          </div>`);
      }

      if (state.showEditProfileModal) {
        modals.push(`
          <div class="modal-backdrop" data-backdrop-close="editprofile">
            <div class="modal-sheet compact">
              <div class="modal-header"><strong>Editar perfil local</strong><button class="icon-btn" data-action="close-edit-profile">${iconSpan('close')}</button></div>
              <form id="editProfileForm" class="modal-body">
                <input id="editNameInput" class="input-box" type="text" value="${esc(persisted.settings.userName)}" placeholder="Nombre" required />
                <input id="editHandleInput" class="input-box" type="text" value="${esc(persisted.settings.userHandle)}" placeholder="Usuario (@)" required />
                <button type="submit" class="btn-primary">Guardar</button>
              </form>
            </div>
          </div>`);
      }

      if (state.showLegalModal || state.showAuthPrivacyModal) {
        modals.push(`
          <div class="modal-backdrop" data-backdrop-close="legal">
            <div class="modal-sheet compact">
              <div class="modal-header"><strong>FGFootBall · Privacidad e Información</strong><button class="icon-btn" data-action="close-legal">${iconSpan('close')}</button></div>
              <div class="modal-body">
                <p class="text-muted" style="margin:0;font-size:13.5px;">Los datos deportivos en directo, selecciones, clasificaciones, fichas, fotos y trayectorias se consultan en tiempo real desde ESPN, FotMob (1ª y 2ª RFEF), TheSportsDB y Wikipedia/Wikidata. Las cuentas con correo electrónico cifran tu contraseña localmente mediante PBKDF2-SHA256 con 150.000 iteraciones y sal aleatoria.</p>
                <button class="btn-primary" data-action="close-legal">Entendido</button>
              </div>
            </div>
          </div>`);
      }

      if (state.youthClubDetail) {
        const club = state.youthClubDetail;
        const isF = persisted.favoriteYouthClubs.some((c) => c.name === club.name);
        modals.push(`
          <div class="modal-backdrop" data-backdrop-close="youthclub">
            <div class="modal-sheet compact" role="dialog" aria-label="Club de Fútbol Base">
              <div class="modal-header">
                <strong>Fútbol Base · RFCyLF</strong>
                <div class="row-gap-8" style="gap:2px;">
                  <button class="icon-btn" data-action="toggle-youth" data-club="${esc(club.name)}" data-cat="${esc(club.divisions)}" aria-label="Seguir club">${iconSpan(isF ? 'star' : 'star_outline', isF, `color:${isF ? 'var(--warn)' : 'var(--text-muted)'};`)}</button>
                  <button class="icon-btn" data-action="close-youth-club">${iconSpan('close')}</button>
                </div>
              </div>
              <div class="modal-body">
                <div class="card row-gap-8" style="gap:14px;">
                  ${youthClubCrest(club, 54)}
                  <div style="flex:1;min-width:0;">
                    <div class="font-display" style="font-size:21px;font-weight:800;line-height:1.15;">${esc(club.name)}</div>
                    <div class="text-accent" style="font-size:12.5px;font-weight:600;">${esc(club.city)} · ${esc(club.region)}</div>
                  </div>
                </div>
                <div class="card col-gap-10" style="gap:8px;">
                  <div style="font-size:13px;font-weight:700;">Categorías y competiciones</div>
                  <div class="text-muted" style="font-size:12.5px;">${esc(club.divisions)}</div>
                  <div style="display:flex;flex-wrap:wrap;gap:6px;">
                    ${club.categories.map((c) => `<span class="youth-tag">${esc(c)}</span>`).join('')}
                  </div>
                </div>
                <div class="youth-banner">
                  ${iconSpan('info', true, 'color:var(--accent);flex-shrink:0;')}
                  <div>
                    <strong>Plantillas y fotos de cantera:</strong> conforme al RGPD y a la normativa de protección al menor de la Real Federación de Castilla y León de Fútbol, las fotografías y fichas de jugadores base solo se muestran a federados autorizados en la Intranet oficial de RFCyLF.
                  </div>
                </div>
                <div class="row-gap-8" style="flex-wrap:wrap;">
                  <button class="btn-primary" style="flex:1;" data-action="open-url" data-url="https://www.fcylf.es/competiciones">${iconSpan('open_in_new', false, 'font-size:18px;')}<span>Competiciones FCyLF</span></button>
                  <button class="btn-outlined accent" style="flex:1;" data-action="open-url" data-url="https://intranet.rfcylf.es/">${iconSpan('lock', false, 'font-size:18px;color:var(--accent);')}<span>Intranet RFCyLF</span></button>
                </div>
              </div>
            </div>
          </div>`);
      }

      if (state.searchAiOpen) {
        const s = state.searchAiState || { status: 'loading' };
        let bodyHtml = '';
        if (s.status === 'loading') {
          bodyHtml = loadingCard(s.statusNote || 'Consultando datos en directo de FGFootBall…');
        } else if (s.status === 'error') {
          bodyHtml = `
            <div class="card" style="border-color:color-mix(in srgb, var(--danger) 45%, transparent);">
              <p style="margin:0 0 10px;font-size:13.5px;">${esc(s.error || 'No se pudo conectar con la IA.')}</p>
              <button class="btn-primary" data-action="retry-search-ai">${iconSpan('refresh', false, 'font-size:17px;')} Reintentar</button>
            </div>`;
        } else {
          bodyHtml = `
            ${s.contextLabel ? `<div><span class="ai-ctx-pill">Datos en directo: ${esc(s.contextLabel)}</span></div>` : ''}
            <div class="ai-bubble-text">${formatAiHtml(s.text || '')}</div>
            ${renderAiEntityShortcuts(s.matchedTeams, s.matchedMatches, true)}`;
        }
        modals.push(`
          <div class="modal-backdrop" data-backdrop-close="searchai">
            <div class="modal-sheet compact" role="dialog" aria-label="Menú de IA">
              <div class="modal-header">
                <div class="row-gap-8" style="min-width:0;flex:1;">
                  ${aiLogoSvg(38, true)}
                  <div style="min-width:0;flex:1;">
                    <strong style="display:block;font-size:16px;">Menú de IA</strong>
                    <div class="text-muted" style="font-size:11.5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">«${esc(state.searchAiQuery)}»</div>
                  </div>
                </div>
                <button class="icon-btn" data-action="close-search-ai" aria-label="Cerrar">${iconSpan('close')}</button>
              </div>
              <div class="modal-body">
                ${bodyHtml}
                <div class="row-gap-8" style="margin-top:6px;flex-wrap:wrap;">
                  <button class="btn-outlined" data-action="close-search-ai">Cerrar</button>
                  <button class="btn-primary" style="flex:1;" data-action="continue-search-ai-tab">
                    ${aiLogoSvg(18, false)}
                    <span>Continuar en pestaña IA</span>
                  </button>
                </div>
              </div>
            </div>
          </div>`);
      }

      return modals.join('');
    }
  };
})(window.FF);
