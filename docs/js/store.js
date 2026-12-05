window.FF = window.FF || {};

(function (FF) {
  const STORAGE_KEY = 'fgfootball_apk_web_v2';
  const USERS_KEY = 'fgfootball_local_users_v1';
  const SESSION_KEY = 'fgfootball_local_session_v1';
  const DEV_CODE = '4526';
  const PBKDF2_ITERATIONS = 150000;
  const MAX_ATTEMPTS = 5;
  const LOCK_MINUTES = 5;
  const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;
  const USER_RE = /^[a-zA-Z0-9_]{3,20}$/;
  const GOOGLE_WEB_CLIENT_ID = '254154002667-hepa2a2fhljdj0qcgo9dn8caf6aeuksm.apps.googleusercontent.com';

  const DEFAULT_PERSISTED = {
    authenticated: false,
    isDeveloperMode: false,
    authProvider: '', // 'email' | 'google' | 'dev'
    userEmail: '',
    settings: {
      themeMode: 'DARK',
      themeColor: 'CORAL_RED',
      defaultLeagueId: 'esp.1',
      alertScope: 'FAVORITES',
      userName: 'Aficionado',
      userHandle: '@fgfootball',
      avatarUri: '',
      newsLanguage: 'es'
    },
    favoriteTeams: [],
    favoritePlayers: [],
    savedNews: [],
    favoriteYouthClubs: [],
    userRumours: [],
    savedLineups: [],
    alertLogs: []
  };

  function readSession() {
    try {
      const raw = localStorage.getItem(SESSION_KEY) || sessionStorage.getItem(SESSION_KEY);
      if (!raw) return null;
      const s = JSON.parse(raw);
      if (s.expires && Date.now() > s.expires) {
        clearSessionStorage();
        return null;
      }
      return s;
    } catch {
      return null;
    }
  }

  function clearSessionStorage() {
    try { localStorage.removeItem(SESSION_KEY); } catch {}
    try { sessionStorage.removeItem(SESSION_KEY); } catch {}
  }

  function writeSessionStorage(session, remember) {
    clearSessionStorage();
    try {
      (remember ? localStorage : sessionStorage).setItem(SESSION_KEY, JSON.stringify(session));
    } catch {}
  }

  const localUsersRepo = {
    all() {
      try {
        return JSON.parse(localStorage.getItem(USERS_KEY) || '{}') || {};
      } catch {
        return {};
      }
    },
    saveAll(map) {
      localStorage.setItem(USERS_KEY, JSON.stringify(map));
    },
    byEmail(email) {
      return this.all()[String(email || '').trim().toLowerCase()] || null;
    },
    byUsername(username) {
      const u = String(username || '').trim().toLowerCase();
      return Object.values(this.all()).find((x) => (x.username || '').toLowerCase() === u) || null;
    },
    put(user) {
      const map = this.all();
      map[user.email] = user;
      this.saveAll(map);
    },
    remove(email) {
      const map = this.all();
      delete map[String(email || '').trim().toLowerCase()];
      this.saveAll(map);
    }
  };

  const textEnc = new TextEncoder();
  const toHex = (buf) => Array.from(new Uint8Array(buf)).map((b) => b.toString(16).padStart(2, '0')).join('');
  const fromHex = (hex) => new Uint8Array((hex.match(/.{2}/g) || []).map((h) => parseInt(h, 16)));

  function randomHex(bytes = 16) {
    const a = new Uint8Array(bytes);
    crypto.getRandomValues(a);
    return toHex(a);
  }

  async function hashPassword(password, saltHex) {
    if (!window.crypto || !crypto.subtle) {
      throw new Error('Tu navegador requiere HTTPS o localhost para cifrar contraseñas.');
    }
    const key = await crypto.subtle.importKey('raw', textEnc.encode(password), 'PBKDF2', false, ['deriveBits']);
    const bits = await crypto.subtle.deriveBits(
      { name: 'PBKDF2', hash: 'SHA-256', salt: fromHex(saltHex), iterations: PBKDF2_ITERATIONS },
      key,
      256
    );
    return toHex(bits);
  }

  function safeEqual(a, b) {
    if (!a || !b || a.length !== b.length) return false;
    let r = 0;
    for (let i = 0; i < a.length; i++) r |= a.charCodeAt(i) ^ b.charCodeAt(i);
    return r === 0;
  }

  function passwordScore(pw) {
    let s = 0;
    if (pw.length >= 8) s++;
    if (pw.length >= 12) s++;
    if (/[A-Z]/.test(pw) && /[a-z]/.test(pw)) s++;
    if (/\d/.test(pw)) s++;
    if (/[^A-Za-z0-9]/.test(pw)) s++;
    return Math.min(s, 4);
  }

  function decodeJwtPayload(jwt) {
    const part = String(jwt || '').split('.')[1];
    if (!part) return null;
    const base64 = part.replace(/-/g, '+').replace(/_/g, '/');
    const json = decodeURIComponent(
      atob(base64)
        .split('')
        .map((c) => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2))
        .join('')
    );
    return JSON.parse(json);
  }

  function loadPersisted() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      const base = raw ? JSON.parse(raw) : {};
      const out = {
        ...structuredClone(DEFAULT_PERSISTED),
        ...base,
        settings: { ...DEFAULT_PERSISTED.settings, ...(base.settings || {}) }
      };
      if (out.isDeveloperMode) {
        out.authenticated = true;
        out.authProvider = 'dev';
        return out;
      }
      if (out.authProvider === 'google' && EMAIL_RE.test(out.userEmail || '')) {
        out.authenticated = true;
        return out;
      }
      const sess = readSession();
      if (sess && sess.email) {
        const u = localUsersRepo.byEmail(sess.email);
        if (u) {
          out.authenticated = true;
          out.authProvider = 'email';
          out.userEmail = u.email;
          out.settings.userName = u.name || out.settings.userName;
          out.settings.userHandle = u.username ? `@${u.username}` : out.settings.userHandle;
          return out;
        }
      }
      out.authenticated = false;
      out.authProvider = '';
      out.userEmail = '';
      return out;
    } catch {
      return structuredClone(DEFAULT_PERSISTED);
    }
  }

  function savePersisted() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(FF.Store.persisted));
    } catch { /* ignore quota errors */ }
  }

  const persisted = loadPersisted();

  let cloudUid = '';
  let stopCloudListeners = null;

  function stopCloudSync() {
    cloudUid = '';
    if (stopCloudListeners) {
      try { stopCloudListeners(); } catch {}
      stopCloudListeners = null;
    }
  }

  function startCloudSync(uid) {
    if (!uid || !FF.Cloud) return;
    if (cloudUid === uid && stopCloudListeners) return;
    stopCloudSync();
    cloudUid = uid;
    stopCloudListeners = FF.Cloud.observeAll(uid, {
      onSettings(s) {
        persisted.settings = {
          ...persisted.settings,
          ...s,
          avatarUri: s.avatarUri || persisted.settings.avatarUri || ''
        };
        if (s.defaultLeagueId) {
          state.activeLeagueId = FF.Competitions.normalizeSelectableId(s.defaultLeagueId);
        }
        savePersisted();
        notify();
      },
      onFavoriteTeams(list) {
        persisted.favoriteTeams = list;
        savePersisted();
        notify();
      },
      onFavoritePlayers(list) {
        persisted.favoritePlayers = list;
        savePersisted();
        notify();
      },
      onSavedNews(list) {
        persisted.savedNews = list;
        savePersisted();
        notify();
      },
      onYouthClubs(list) {
        persisted.favoriteYouthClubs = list;
        savePersisted();
        notify();
      },
      onLineups(list) {
        persisted.savedLineups = list;
        savePersisted();
        notify();
      },
      onRumours(list) {
        persisted.userRumours = list;
        savePersisted();
        notify();
      }
    });
  }

  function syncAction(fn) {
    if (!cloudUid || !FF.Cloud) return;
    Promise.resolve(fn(cloudUid, FF.Cloud)).catch((err) => {
      console.warn('Firebase sync error:', err?.message || err);
    });
  }

  function waitForCloud(timeoutMs = 3000) {
    if (FF.Cloud) return Promise.resolve(FF.Cloud);
    return new Promise((resolve) => {
      let done = false;
      const timer = setTimeout(() => {
        if (done) return;
        done = true;
        resolve(FF.Cloud || null);
      }, timeoutMs);
      window.addEventListener('fg-firebase-ready', (ev) => {
        if (done) return;
        done = true;
        clearTimeout(timer);
        resolve(ev.detail || FF.Cloud || null);
      }, { once: true });
    });
  }

  function bindFirebaseAuthListener(cloud) {
    if (!cloud || cloud._boundToStore) return;
    cloud._boundToStore = true;
    cloud.onAuthChange(async (fbUser) => {
      if (fbUser && fbUser.uid) {
        if (persisted.isDeveloperMode || persisted.authProvider === 'email') return;
        const wasAuth = persisted.authenticated && persisted.authProvider === 'google';
        persisted.authenticated = true;
        persisted.isDeveloperMode = false;
        persisted.authProvider = 'google';
        persisted.userEmail = fbUser.email || persisted.userEmail || '';
        if (fbUser.displayName && (!persisted.settings.userName || persisted.settings.userName === 'Aficionado')) {
          persisted.settings.userName = fbUser.displayName;
        }
        if (fbUser.email && (!persisted.settings.userHandle || persisted.settings.userHandle === '@fgfootball')) {
          persisted.settings.userHandle = '@' + fbUser.email.split('@')[0].replace(/[^a-zA-Z0-9_]+/g, '').slice(0, 16);
        }
        if (!persisted.settings.avatarUri && fbUser.photoURL) {
          persisted.settings.avatarUri = fbUser.photoURL;
        }
        try {
          await cloud.ensureUserProfile(fbUser, persisted.settings);
        } catch {}
        startCloudSync(fbUser.uid);
        savePersisted();
        if (!wasAuth && typeof Store !== 'undefined') {
          Store.refreshHome();
        }
        notify();
      } else {
        stopCloudSync();
      }
    });
  }

  if (FF.Cloud) {
    bindFirebaseAuthListener(FF.Cloud);
  } else {
    window.addEventListener('fg-firebase-ready', (ev) => {
      bindFirebaseAuthListener(ev.detail || FF.Cloud);
    }, { once: true });
  }

  const state = {
    activeDockTab: 'home',
    activeHomeSection: 'INICIO',
    activePlusSection: 'PIZARRA',
    activeLeagueId: FF.Competitions.normalizeSelectableId(persisted.settings.defaultLeagueId || 'esp.1'),
    showCompetitionPicker: false,
    competitionFilter: '',

    // Auth UI state
    authMode: 'login', // 'login' | 'register' | 'forgot'
    authError: '',
    authSuccessMsg: '',
    authSubmitting: false,
    googleAuthLoading: false,
    googleAuthError: '',
    showPwLogin: false,
    showPwReg1: false,
    showPwReg2: false,
    showPwCur: false,
    showPwNew: false,
    authDraft: {
      loginEmail: '',
      loginPassword: '',
      rememberMe: true,
      regName: '',
      regUsername: '',
      regEmail: '',
      regPassword: '',
      regPassword2: '',
      regTerms: false,
      resetEmail: '',
      resetUsername: '',
      resetCurrent: '',
      resetNew: ''
    },
    showAuthPrivacyModal: false,
    showDevModeForm: false,
    devCodeInput: '',
    devCodeError: '',

    // Home
    homeEvents: { status: 'loading', data: [], error: '' },
    homeIsFallback: false,

    // Results
    resultsDateYmd: FF.Format.ymd(new Date()),
    resultsFilter: 'ALL',
    resultsState: { status: 'loading', data: [], error: '' },
    showDatePicker: false,

    // Standings
    standingsState: { status: 'loading', data: null, error: '' },
    seasonGames: [],
    hypermotionStandingsState: { status: 'loading', data: null, error: '' },
    hypermotionSeasonGames: [],
    showAllHypermotionRounds: false,
    standingsSearch: '',
    showAllRounds: false,

    // RFEF
    rfef1Group: 1,
    rfef1Bundle: { status: 'loading', data: null, error: '' },
    rfef2Group: 1,
    rfef2Bundle: { status: 'loading', data: null, error: '' },
    rfefShowAllMatches: false,

    // National Teams (Selecciones)
    selectedNationalLeagueId: FF.Competitions.get(persisted.settings.defaultLeagueId).isNational
      ? persisted.settings.defaultLeagueId
      : 'uefa.nations',
    nationalTeamsState: { status: 'loading', data: [], error: '' },
    nationalMatchesState: { status: 'loading', data: [], error: '' },
    nationalSearch: '',

    // Stats / News / Transfers
    statsTab: 0,
    leadersState: { status: 'loading', data: null, error: '' },
    newsState: { status: 'loading', data: [], error: '' },
    transfersState: { status: 'loading', data: [], error: '' },
    transferFilter: null,
    showAddRumourModal: false,

    // History (Plus)
    historyYears: [],
    historySelectedYear: null,
    historyStandingsState: { status: 'loading', data: null, error: '' },

    // Tactical Board (Plus)
    tacticFormation: '4-3-3',
    tacticSide: 'Local',
    tacticName: '',
    tacticNodes: FF.formationPreset('4-3-3'),

    // Comparator (Plus)
    comparatorLeft: null,
    comparatorRight: null,
    comparatorPickSide: null, // 'left' | 'right' | null
    comparatorQuery: '',
    comparatorResults: [],
    comparatorLoading: false,

    // Search & Catalog
    teamCatalog: [],
    searchQuery: '',
    playerSearchState: { status: 'success', data: [], error: '' },
    liveTeamResults: [],

    // Search AI Menu & dedicated IA Tab
    searchAiOpen: false,
    searchAiQuery: '',
    searchAiState: null,
    aiChatMessages: [],
    aiChatLoading: false,
    aiTabInput: '',
    aiMatchPool: [],

    // Fútbol Base (RFCyLF)
    youthQuery: '',
    youthCategory: 'ALL',
    youthRegion: 'ALL',
    youthClubDetail: null,

    // Modals
    matchDetail: null,
    matchTab: 0,
    teamDetail: null,
    teamTab: 0,
    playerProfile: null,
    playerScopeMenuOpen: false,
    playerYearMenuOpen: false,
    returnTeamCtx: null,
    currentPlayerArgs: null,

    // Account dialogs
    showEditProfileModal: false,
    showLegalModal: false,
    goalBanner: null
  };

  let listeners = [];
  let searchTimer = null;
  let compSearchTimer = null;
  const previousScores = new Map();

  function notify() {
    applyTheme();
    listeners.forEach((fn) => fn());
  }

  function hexToRgba(hex, alpha) {
    const clean = String(hex || '#FF4D2E').replace('#', '');
    const n = parseInt(clean.length === 3 ? clean.replace(/(.)/g, '$1$1') : clean, 16);
    if (Number.isNaN(n)) return `rgba(255, 77, 46, ${alpha})`;
    return `rgba(${(n >> 16) & 255}, ${(n >> 8) & 255}, ${n & 255}, ${alpha})`;
  }

  function applyTheme() {
    const mode = persisted.settings.themeMode;
    const isDark = mode === 'DARK' || (mode === 'SYSTEM' && window.matchMedia?.('(prefers-color-scheme: dark)').matches);
    document.documentElement.setAttribute('data-theme', isDark ? 'dark' : 'light');
    const palette = (FF.ThemeColor || []).find((c) => c.id === persisted.settings.themeColor) || (FF.ThemeColor || [])[0];
    const accentHex = palette ? (isDark ? palette.darkHex : palette.lightHex) : (isDark ? '#FF4D2E' : '#E63B1C');
    document.documentElement.style.setProperty('--accent', accentHex);
    document.documentElement.style.setProperty('--accent-soft', hexToRgba(accentHex, isDark ? 0.16 : 0.13));
    const metaTheme = document.querySelector('meta[name="theme-color"]');
    if (metaTheme) metaTheme.setAttribute('content', isDark ? '#080C17' : '#F4F1EA');
  }

  let nationalCatalogLoaded = false;
  let nationalCatalogPromise = null;

  async function initCatalog() {
    const base = await FF.RfefService.loadTeamCatalog();
    state.teamCatalog = base;
    if (state.searchQuery.trim().length >= 2) notify();
  }

  function ensureNationalCatalogLoaded() {
    if (nationalCatalogLoaded) return Promise.resolve();
    if (nationalCatalogPromise) return nationalCatalogPromise;
    const nationalIds = ['fifa.world', 'uefa.nations', 'uefa.euro', 'conmebol.america'];
    nationalCatalogPromise = Promise.all(
      nationalIds.map((lg) => FF.Repo.loadNationalTeams(lg).catch(() => []))
    ).then((lists) => {
      const merged = new Map();
      state.teamCatalog.forEach((t) => merged.set(`${t.leagueId}:${t.id}`, t));
      lists.flat().forEach((t) => merged.set(`${t.leagueId}:${t.id}`, t));
      state.teamCatalog = [...merged.values()];
      nationalCatalogLoaded = true;
      if (state.searchQuery.trim().length >= 2) notify();
    }).catch(() => {
      nationalCatalogPromise = null;
    });
    return nationalCatalogPromise;
  }

  const Store = {
    persisted,
    state,
    subscribe(fn) {
      listeners.push(fn);
      return () => { listeners = listeners.filter((x) => x !== fn); };
    },
    init() {
      applyTheme();
      initCatalog();
      if (persisted.authenticated) {
        this.refreshHome();
      }
      setInterval(() => {
        if (!persisted.authenticated || persisted.settings.alertScope === 'OFF') return;
        const lg = state.activeLeagueId;
        if (lg.startsWith('rfef')) return;
        FF.EspnService.scoreboard(lg).then(({ events }) => {
          const favIds = new Set(persisted.favoriteTeams.map((t) => t.id));
          events.forEach((ev) => {
            if (ev.state !== 'LIVE') return;
            const cur = `${ev.home.score}-${ev.away.score}`;
            const prev = previousScores.get(ev.id);
            if (prev && prev !== cur) {
              const rel = persisted.settings.alertScope === 'ALL' || favIds.has(ev.home.id) || favIds.has(ev.away.id);
              if (rel) {
                const msg = `¡GOL! ${ev.home.shortName} ${ev.home.score} - ${ev.away.score} ${ev.away.shortName} (${ev.clock})`;
                state.goalBanner = msg;
                persisted.alertLogs.unshift({ id: `${ev.id}-${cur}-${Date.now()}`, message: msg, timestampMs: Date.now() });
                persisted.alertLogs = persisted.alertLogs.slice(0, 25);
                savePersisted();
                notify();
              }
            }
            previousScores.set(ev.id, cur);
          });
        }).catch(() => {});
      }, 45000);
      notify();
    },

    // Auth (Mandatory Email/Password PBKDF2-SHA256, Google GIS, or Dev Mode 4526)
    passwordScore,
    setAuthMode(mode) {
      state.authMode = mode;
      state.authError = '';
      state.authSuccessMsg = '';
      if (mode === 'forgot' && !state.authDraft.resetEmail && state.authDraft.loginEmail) {
        state.authDraft.resetEmail = state.authDraft.loginEmail;
      }
      notify();
    },
    async loginWithEmail({ email, password, remember }) {
      const cleanEmail = String(email || '').trim().toLowerCase();
      state.authError = '';
      state.authSuccessMsg = '';
      if (!EMAIL_RE.test(cleanEmail)) {
        state.authError = 'Introduce un correo electrónico válido.';
        notify();
        return;
      }
      if (!password) {
        state.authError = 'Escribe tu contraseña.';
        notify();
        return;
      }
      const user = localUsersRepo.byEmail(cleanEmail);
      if (!user) {
        state.authError = 'Correo o contraseña incorrectos.';
        notify();
        return;
      }
      if (user.lockedUntil && Date.now() < user.lockedUntil) {
        const mins = Math.max(1, Math.ceil((user.lockedUntil - Date.now()) / 60000));
        state.authError = `Demasiados intentos. Vuelve a probar en ${mins} min.`;
        notify();
        return;
      }
      state.authSubmitting = true;
      notify();
      try {
        const hash = await hashPassword(password, user.salt);
        if (!safeEqual(hash, user.hash)) {
          user.failed = (user.failed || 0) + 1;
          if (user.failed >= MAX_ATTEMPTS) {
            user.lockedUntil = Date.now() + LOCK_MINUTES * 60000;
            user.failed = 0;
            state.authError = `Demasiados intentos fallidos. Cuenta bloqueada durante ${LOCK_MINUTES} minutos.`;
          } else {
            state.authError = 'Correo o contraseña incorrectos.';
          }
          localUsersRepo.put(user);
          state.authSubmitting = false;
          notify();
          return;
        }
        user.failed = 0;
        user.lockedUntil = 0;
        user.lastLogin = new Date().toISOString();
        localUsersRepo.put(user);

        writeSessionStorage(
          { email: user.email, token: randomHex(24), created: Date.now(), expires: remember ? Date.now() + 30 * 86400000 : null },
          !!remember
        );
        persisted.authenticated = true;
        persisted.isDeveloperMode = false;
        persisted.authProvider = 'email';
        persisted.userEmail = user.email;
        persisted.settings.userName = user.name || 'Aficionado';
        persisted.settings.userHandle = `@${user.username || 'fgfootball'}`;
        state.authSubmitting = false;
        state.authDraft.loginPassword = '';
        savePersisted();
        this.refreshHome();
        notify();
      } catch (err) {
        state.authSubmitting = false;
        state.authError = err?.message || 'No se pudo verificar tu contraseña.';
        notify();
      }
    },
    async registerWithEmail({ name, username, email, password, password2, terms }) {
      const cleanName = String(name || '').trim();
      const cleanUser = String(username || '').trim();
      const cleanEmail = String(email || '').trim().toLowerCase();
      state.authError = '';
      state.authSuccessMsg = '';

      if (cleanName.length < 2) {
        state.authError = 'El nombre debe tener al menos 2 caracteres.';
        notify();
        return;
      }
      if (!USER_RE.test(cleanUser)) {
        state.authError = 'El usuario debe tener entre 3 y 20 caracteres (letras, números o _).';
        notify();
        return;
      }
      if (!EMAIL_RE.test(cleanEmail)) {
        state.authError = 'El correo electrónico es obligatorio y debe ser válido.';
        notify();
        return;
      }
      if (String(password || '').length < 8) {
        state.authError = 'La contraseña debe tener al menos 8 caracteres.';
        notify();
        return;
      }
      if (password !== password2) {
        state.authError = 'Las contraseñas no coinciden.';
        notify();
        return;
      }
      if (!terms) {
        state.authError = 'Debes aceptar el aviso legal y la política de privacidad.';
        notify();
        return;
      }
      if (localUsersRepo.byEmail(cleanEmail)) {
        state.authError = 'Ya existe una cuenta registrada con este correo.';
        notify();
        return;
      }
      if (localUsersRepo.byUsername(cleanUser)) {
        state.authError = 'Este nombre de usuario ya está en uso.';
        notify();
        return;
      }

      state.authSubmitting = true;
      notify();
      try {
        const salt = randomHex(16);
        const hash = await hashPassword(password, salt);
        const now = new Date().toISOString();
        const user = {
          email: cleanEmail,
          username: cleanUser,
          name: cleanName,
          salt,
          hash,
          created: now,
          lastLogin: now,
          failed: 0,
          lockedUntil: 0
        };
        localUsersRepo.put(user);
        writeSessionStorage(
          { email: user.email, token: randomHex(24), created: Date.now(), expires: Date.now() + 30 * 86400000 },
          true
        );
        persisted.authenticated = true;
        persisted.isDeveloperMode = false;
        persisted.authProvider = 'email';
        persisted.userEmail = user.email;
        persisted.settings.userName = user.name;
        persisted.settings.userHandle = `@${user.username}`;
        state.authSubmitting = false;
        state.authDraft.regPassword = '';
        state.authDraft.regPassword2 = '';
        savePersisted();
        this.refreshHome();
        notify();
      } catch (err) {
        state.authSubmitting = false;
        state.authError = err?.message || 'No se pudo crear la cuenta.';
        notify();
      }
    },
    async resetEmailPassword({ email, username, current, nextPassword }) {
      const cleanEmail = String(email || '').trim().toLowerCase();
      const cleanUser = String(username || '').trim();
      state.authError = '';
      state.authSuccessMsg = '';
      if (!EMAIL_RE.test(cleanEmail)) {
        state.authError = 'Introduce un correo electrónico válido.';
        notify();
        return;
      }
      if (!cleanUser) {
        state.authError = 'Escribe tu nombre de usuario.';
        notify();
        return;
      }
      if (!current) {
        state.authError = 'Escribe tu contraseña actual.';
        notify();
        return;
      }
      if (String(nextPassword || '').length < 8) {
        state.authError = 'La nueva contraseña debe tener al menos 8 caracteres.';
        notify();
        return;
      }
      const user = localUsersRepo.byEmail(cleanEmail);
      if (!user || (user.username || '').toLowerCase() !== cleanUser.toLowerCase()) {
        state.authError = 'No encontramos una cuenta con ese correo y usuario.';
        notify();
        return;
      }
      state.authSubmitting = true;
      notify();
      try {
        const curHash = await hashPassword(current, user.salt);
        if (!safeEqual(curHash, user.hash)) {
          state.authSubmitting = false;
          state.authError = 'La contraseña actual es incorrecta.';
          notify();
          return;
        }
        user.salt = randomHex(16);
        user.hash = await hashPassword(nextPassword, user.salt);
        user.failed = 0;
        user.lockedUntil = 0;
        localUsersRepo.put(user);

        state.authSubmitting = false;
        state.authMode = 'login';
        state.authDraft.loginEmail = user.email;
        state.authDraft.loginPassword = '';
        state.authDraft.resetCurrent = '';
        state.authDraft.resetNew = '';
        state.authSuccessMsg = 'Contraseña actualizada correctamente. Ya puedes iniciar sesión.';
        notify();
      } catch (err) {
        state.authSubmitting = false;
        state.authError = err?.message || 'No se pudo actualizar la contraseña.';
        notify();
      }
    },
    async signInWithGoogle() {
      state.googleAuthError = '';
      state.googleAuthLoading = true;
      notify();

      const cloud = await waitForCloud(3000);
      if (cloud) {
        try {
          const fbUser = await cloud.signInWithGoogle();
          if (!fbUser) {
            state.googleAuthLoading = false;
            notify();
            return;
          }
          clearSessionStorage();
          persisted.authenticated = true;
          persisted.isDeveloperMode = false;
          persisted.authProvider = 'google';
          persisted.userEmail = fbUser.email || '';
          persisted.settings.userName = fbUser.displayName || fbUser.email?.split('@')[0] || 'Aficionado';
          persisted.settings.userHandle = '@' + (fbUser.email?.split('@')[0] || 'fgfootball').replace(/[^a-zA-Z0-9_]+/g, '').slice(0, 16);
          if (!persisted.settings.avatarUri && fbUser.photoURL) {
            persisted.settings.avatarUri = fbUser.photoURL;
          }
          await cloud.ensureUserProfile(fbUser, persisted.settings).catch(() => {});
          startCloudSync(fbUser.uid);
          state.googleAuthLoading = false;
          savePersisted();
          this.refreshHome();
          notify();
          return;
        } catch (err) {
          state.googleAuthLoading = false;
          state.googleAuthError = err?.message || 'No se pudo iniciar con Google. Usa correo y contraseña o la APK Android.';
          notify();
          return;
        }
      }

      const loadGsi = () => new Promise((resolve, reject) => {
        if (window.google?.accounts?.id) return resolve();
        const existing = document.querySelector('script[data-fg-gsi]');
        if (existing) {
          existing.addEventListener('load', () => resolve(), { once: true });
          existing.addEventListener('error', () => reject(new Error('No se pudo cargar Google Identity Services.')), { once: true });
          return;
        }
        const sc = document.createElement('script');
        sc.src = 'https://accounts.google.com/gsi/client';
        sc.async = true;
        sc.defer = true;
        sc.dataset.fgGsi = '1';
        sc.onload = () => resolve();
        sc.onerror = () => reject(new Error('No se pudo conectar con Google Sign-In.'));
        document.head.appendChild(sc);
      });

      try {
        await loadGsi();
        if (!window.google?.accounts?.id) {
          throw new Error('Servicio de Google no disponible.');
        }
        window.google.accounts.id.initialize({
          client_id: GOOGLE_WEB_CLIENT_ID,
          callback: (resp) => {
            try {
              const payload = decodeJwtPayload(resp?.credential);
              if (!payload?.email) throw new Error('Google no devolvió un correo electrónico válido.');
              clearSessionStorage();
              persisted.authenticated = true;
              persisted.isDeveloperMode = false;
              persisted.authProvider = 'google';
              persisted.userEmail = payload.email;
              persisted.settings.userName = payload.name || payload.email.split('@')[0];
              persisted.settings.userHandle = '@' + (payload.email.split('@')[0] || 'fgfootball').replace(/[^a-zA-Z0-9_]+/g, '').slice(0, 16);
              if (!persisted.settings.avatarUri && payload.picture) {
                persisted.settings.avatarUri = payload.picture;
              }
              state.googleAuthLoading = false;
              savePersisted();
              this.refreshHome();
              notify();
            } catch (e) {
              state.googleAuthLoading = false;
              state.googleAuthError = e?.message || 'Error al procesar la cuenta de Google.';
              notify();
            }
          }
        });
        window.google.accounts.id.prompt((notification) => {
          if (notification.isNotDisplayed() || notification.isSkippedMoment()) {
            state.googleAuthLoading = false;
            state.googleAuthError = 'Google Sign-In en navegador requiere un origen autorizado. Inicia sesión con tu correo electrónico y contraseña, o usa la APK Android.';
            notify();
          }
        });
      } catch (err) {
        state.googleAuthLoading = false;
        state.googleAuthError = err?.message || 'No se pudo iniciar con Google. Usa correo y contraseña o la APK Android.';
        notify();
      }
    },
    toggleDevModeForm() {
      state.showDevModeForm = !state.showDevModeForm;
      state.devCodeError = '';
      notify();
    },
    setDevCodeInput(val) {
      state.devCodeInput = val;
      if (state.devCodeError) {
        state.devCodeError = '';
        notify();
      }
    },
    enterDeveloperMode(code) {
      if (String(code || '').trim() !== DEV_CODE) {
        state.devCodeError = 'Código de desarrollador incorrecto';
        notify();
        return false;
      }
      stopCloudSync();
      clearSessionStorage();
      persisted.authenticated = true;
      persisted.isDeveloperMode = true;
      persisted.authProvider = 'dev';
      persisted.userEmail = '';
      state.devCodeError = '';
      state.devCodeInput = '';
      state.showDevModeForm = false;
      savePersisted();
      this.refreshHome();
      notify();
      return true;
    },
    signOut() {
      stopCloudSync();
      if (FF.Cloud) FF.Cloud.signOut();
      clearSessionStorage();
      persisted.authenticated = false;
      persisted.isDeveloperMode = false;
      persisted.authProvider = '';
      persisted.userEmail = '';
      state.authError = '';
      state.authSuccessMsg = '';
      state.googleAuthError = '';
      savePersisted();
      notify();
    },
    deleteLocalAccount() {
      if (persisted.authProvider === 'email' && persisted.userEmail) {
        localUsersRepo.remove(persisted.userEmail);
      }
      this.signOut();
    },

    // Navigation & League Picker
    selectDockTab(tab) {
      state.activeDockTab = tab;
      if (tab === 'plus' && state.activePlusSection === 'HISTORICAS') {
        this.loadHistorySeasons(state.activeLeagueId);
      }
      if (tab === 'plus' && state.activePlusSection === 'AVANZADAS') {
        this.refreshStandings();
        this.refreshStats();
      }
      notify();
    },
    selectHomeSection(section) {
      state.activeDockTab = 'home';
      state.activeHomeSection = section;
      notify();
      if (section === 'INICIO') this.refreshHome();
      else if (section === 'RESULTADOS') this.refreshResults();
      else if (section === 'CLASIFICACION') this.refreshActiveStandings(state.activeLeagueId);
      else if (section === 'SELECCIONES') this.refreshNationalTeams();
      else if (section === 'ESTADISTICAS') this.refreshStats();
      else if (section === 'NOTICIAS') this.refreshNews();
      else if (section === 'FICHAJES') this.refreshTransfers();
    },
    refreshActiveStandings(leagueId) {
      if (leagueId === 'esp.1') {
        this.refreshStandings();
        this.refreshHypermotionStandings();
        this.refreshRfef1();
        this.refreshRfef2();
      } else if (leagueId === 'rfef.1') {
        this.refreshRfef1();
      } else if (leagueId === 'rfef.2') {
        this.refreshRfef2();
      } else {
        this.refreshStandings();
      }
    },
    selectPlusSection(sec) {
      state.activePlusSection = sec;
      notify();
      if (sec === 'HISTORICAS') this.loadHistorySeasons(state.activeLeagueId);
      if (sec === 'AVANZADAS') {
        this.refreshStandings();
        this.refreshStats();
      }
    },
    openCompetitionPicker(open) {
      state.showCompetitionPicker = open;
      if (!open) state.competitionFilter = '';
      notify();
    },
    setCompetitionFilter(q) {
      state.competitionFilter = q;
      notify();
    },
    selectLeague(leagueId) {
      const targetId = FF.Competitions.normalizeSelectableId(leagueId);
      state.activeLeagueId = targetId;
      state.showCompetitionPicker = false;
      state.competitionFilter = '';
      if (FF.Competitions.get(targetId).isNational) {
        state.selectedNationalLeagueId = targetId;
      }
      notify();
      this.refreshHome();
      const s = state.activeHomeSection;
      if (s === 'RESULTADOS') this.refreshResults();
      else if (s === 'CLASIFICACION') this.refreshActiveStandings(targetId);
      else if (s === 'SELECCIONES') this.refreshNationalTeams();
      else if (s === 'ESTADISTICAS') this.refreshStats();
      else if (s === 'NOTICIAS') this.refreshNews();
      else if (s === 'FICHAJES') this.refreshTransfers();
      if (state.activeDockTab === 'plus') this.loadHistorySeasons(targetId);
    },

    // Loaders
    async refreshHome() {
      const lg = state.activeLeagueId;
      state.homeEvents = { status: 'loading', data: [], error: '' };
      notify();
      try {
        const res = await FF.Repo.loadHomeScoreboard(lg);
        if (state.activeLeagueId !== lg) return;
        state.homeEvents = { status: 'success', data: res.events, error: '' };
        state.homeIsFallback = res.isFallback;
      } catch {
        state.homeEvents = { status: 'error', data: [], error: 'No se pudieron cargar los partidos.' };
      }
      notify();
    },
    setResultsDate(ymd) {
      state.resultsDateYmd = ymd;
      state.showDatePicker = false;
      this.refreshResults();
    },
    setResultsFilter(f) {
      state.resultsFilter = f;
      notify();
    },
    async refreshResults() {
      const lg = state.activeLeagueId;
      const date = state.resultsDateYmd;
      state.resultsState = { status: 'loading', data: [], error: '' };
      notify();
      try {
        const res = await FF.Repo.loadScoreboardByDate(lg, date);
        state.resultsState = { status: 'success', data: res.events, error: '' };
      } catch {
        state.resultsState = { status: 'error', data: [], error: 'Error al cargar los resultados.' };
      }
      notify();
    },
    async refreshStandings() {
      const lg = state.activeLeagueId;
      state.standingsState = { status: 'loading', data: null, error: '' };
      notify();
      try {
        const res = await FF.Repo.loadStandingsAndGames(lg);
        state.standingsState = { status: 'success', data: res.standings, error: '' };
        state.seasonGames = res.games;
      } catch {
        state.standingsState = { status: 'error', data: null, error: 'No se pudo cargar la clasificación.' };
      }
      notify();
    },
    async refreshHypermotionStandings() {
      state.hypermotionStandingsState = { status: 'loading', data: null, error: '' };
      notify();
      try {
        const res = await FF.Repo.loadStandingsAndGames('esp.2');
        state.hypermotionStandingsState = { status: 'success', data: res.standings, error: '' };
        state.hypermotionSeasonGames = res.games;
      } catch {
        state.hypermotionStandingsState = { status: 'error', data: null, error: 'No se pudo cargar LaLiga Hypermotion.' };
      }
      notify();
    },
    async refreshRfef1() {
      state.rfef1Bundle = { status: 'loading', data: null, error: '' };
      notify();
      try {
        const b = await FF.RfefService.loadRfefSeason('rfef.1');
        state.rfef1Bundle = { status: 'success', data: b, error: '' };
      } catch {
        state.rfef1Bundle = { status: 'error', data: null, error: 'No se pudo cargar 1ª RFEF.' };
      }
      notify();
    },
    async refreshRfef2() {
      state.rfef2Bundle = { status: 'loading', data: null, error: '' };
      notify();
      try {
        const b = await FF.RfefService.loadRfefSeason('rfef.2');
        state.rfef2Bundle = { status: 'success', data: b, error: '' };
      } catch {
        state.rfef2Bundle = { status: 'error', data: null, error: 'No se pudo cargar 2ª RFEF.' };
      }
      notify();
    },
    selectNationalCompetition(leagueId) {
      state.selectedNationalLeagueId = leagueId;
      this.refreshNationalTeams();
    },
    async refreshNationalTeams() {
      const lg = state.selectedNationalLeagueId;
      state.nationalTeamsState = { status: 'loading', data: [], error: '' };
      state.nationalMatchesState = { status: 'loading', data: [], error: '' };
      notify();
      const [teamsRes, matchesRes] = await Promise.allSettled([
        FF.Repo.loadNationalTeams(lg),
        FF.Repo.loadHomeScoreboard(lg)
      ]);
      if (state.selectedNationalLeagueId !== lg) return;
      if (teamsRes.status === 'fulfilled') {
        state.nationalTeamsState = { status: 'success', data: teamsRes.value, error: '' };
      } else {
        state.nationalTeamsState = { status: 'error', data: [], error: 'No se pudieron cargar las selecciones.' };
      }
      if (matchesRes.status === 'fulfilled') {
        state.nationalMatchesState = { status: 'success', data: matchesRes.value.events || [], error: '' };
      } else {
        state.nationalMatchesState = { status: 'error', data: [], error: 'No se pudieron cargar los partidos internacionales.' };
      }
      notify();
    },
    async refreshStats() {
      const lg = state.activeLeagueId.startsWith('rfef') ? 'esp.1' : state.activeLeagueId;
      state.leadersState = { status: 'loading', data: null, error: '' };
      notify();
      try {
        const leaders = await FF.EspnService.leaders(lg);
        if (state.standingsState.status !== 'success') {
          const st = await FF.EspnService.standings(lg);
          state.standingsState = { status: 'success', data: st, error: '' };
        }
        state.leadersState = { status: 'success', data: leaders, error: '' };
        notify();
        FF.Repo.enrichLeadersPhotos(leaders).then((enriched) => {
          if (state.leadersState.status === 'success' && state.leadersState.data === leaders) {
            state.leadersState = { status: 'success', data: enriched, error: '' };
            notify();
          }
        }).catch(() => {});
        return;
      } catch {
        state.leadersState = { status: 'error', data: null, error: 'No se pudieron cargar las estadísticas.' };
      }
      notify();
    },
    async refreshNews() {
      const lg = state.activeLeagueId.startsWith('rfef') ? 'esp.1' : state.activeLeagueId;
      const lang = persisted.settings.newsLanguage || 'es';
      state.newsState = { status: 'loading', data: [], error: '' };
      notify();
      try {
        const list = await FF.Repo.loadNews(lg, lang);
        if ((persisted.settings.newsLanguage || 'es') !== lang) return;
        state.newsState = { status: 'success', data: list, error: '' };
      } catch {
        state.newsState = { status: 'error', data: [], error: 'No se pudieron cargar las noticias.' };
      }
      notify();
    },
    async refreshTransfers() {
      const lg = state.activeLeagueId;
      const lang = persisted.settings.newsLanguage || 'es';
      state.transfersState = { status: 'loading', data: [], error: '' };
      notify();
      try {
        const list = await FF.Repo.loadTransfers(lg, lang);
        if ((persisted.settings.newsLanguage || 'es') !== lang) return;
        state.transfersState = { status: 'success', data: list, error: '' };
      } catch {
        state.transfersState = { status: 'error', data: [], error: 'No se pudieron cargar los fichajes.' };
      }
      notify();
    },
    async loadHistorySeasons(leagueId) {
      const lg = leagueId.startsWith('rfef') ? 'esp.1' : leagueId;
      const seasons = await FF.EspnService.availableSeasons(lg).catch(() => []);
      state.historyYears = seasons;
      const target = seasons[1]?.[0] || seasons[0]?.[0] || null;
      notify();
      if (target) this.selectHistoryYear(lg, target);
    },
    async selectHistoryYear(leagueId, year) {
      const lg = leagueId.startsWith('rfef') ? 'esp.1' : leagueId;
      state.historySelectedYear = year;
      state.historyStandingsState = { status: 'loading', data: null, error: '' };
      notify();
      try {
        const st = await FF.EspnService.standings(lg, year);
        state.historyStandingsState = { status: 'success', data: st, error: '' };
      } catch {
        state.historyStandingsState = { status: 'error', data: null, error: `Sin datos históricos para ${year}.` };
      }
      notify();
    },

    // Search
    updateSearchQuery(q) {
      state.searchQuery = q;
      clearTimeout(searchTimer);
      const clean = q.trim();
      if (clean.length < 2) {
        state.playerSearchState = { status: 'success', data: [], error: '' };
        state.liveTeamResults = [];
        notify();
        return;
      }
      state.playerSearchState = { status: 'loading', data: [], error: '' };
      ensureNationalCatalogLoaded();
      notify();
      searchTimer = setTimeout(async () => {
        try {
          const [players, teams] = await Promise.all([
            FF.Repo.searchPlayersEnriched(clean),
            FF.Repo.searchTeams(clean).catch(() => [])
          ]);
          if (state.searchQuery.trim() !== clean) return;
          state.playerSearchState = { status: 'success', data: players, error: '' };
          state.liveTeamResults = teams || [];
        } catch {
          state.playerSearchState = { status: 'error', data: [], error: 'No se pudo completar la búsqueda en ESPN.' };
        }
        notify();
      }, 300);
    },
    matchingTeams(q) {
      const norm = (s) => String(s || '').trim().toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
      const clean = norm(q);
      if (clean.length < 2) return [];
      const localMatches = state.teamCatalog.filter((t) =>
        norm(t.name).includes(clean) ||
        norm(t.shortName).includes(clean) ||
        norm(t.abbr).includes(clean) ||
        norm(t.city).includes(clean)
      );
      const merged = [];
      const seen = new Set();
      [...localMatches, ...(state.liveTeamResults || [])].forEach((t) => {
        const key = `${t.leagueId || ''}:${t.id}`;
        const nameKey = `${norm(t.name)}:${t.leagueId || ''}`;
        if (!seen.has(key) && !seen.has(nameKey)) {
          seen.add(key);
          seen.add(nameKey);
          merged.push(t);
        }
      });
      return merged.slice(0, 24);
    },

    // Modals
    async openMatch(ev) {
      state.matchTab = 0;
      state.matchDetail = { status: 'loading', data: null };
      notify();
      const detail = await FF.Repo.loadMatchDetail(ev).catch(() => ({
        event: ev, venue: ev.venue, attendance: 0, officials: [], stats: [], rosters: [], keyEvents: ev.details || [], commentary: []
      }));
      state.matchDetail = { status: 'success', data: detail };
      notify();
      if (detail.rosters?.length) {
        FF.Repo.enrichMatchDetailPhotos(detail, (updated) => {
          if (state.matchDetail?.status === 'success' && state.matchDetail.data?.event?.id === ev.id) {
            state.matchDetail = { status: 'success', data: updated };
            notify();
          }
        }).catch(() => {});
      }
    },
    closeMatch() {
      state.matchDetail = null;
      notify();
    },
    async openTeam(teamId, teamName, leagueId) {
      if (String(teamId || '').startsWith('youth-') || leagueId === 'rfef.youth') {
        this.openYouthClub(teamId);
        return;
      }
      state.teamTab = 0;
      state.teamDetail = { status: 'loading', data: null, error: '' };
      notify();
      try {
        const res = await FF.Repo.loadTeamDetail(teamId, teamName, leagueId);
        state.teamDetail = { status: 'success', data: res, error: '' };
        notify();
        if (res.squad?.length) {
          const fmHint = res.isRfef ? String(res.id || '').split('-').pop() : '';
          FF.Repo.enrichSquadPhotos(res.squad, res.name, fmHint, (partialSquad) => {
            if (state.teamDetail?.status === 'success' && state.teamDetail.data?.id === res.id) {
              state.teamDetail = {
                status: 'success',
                data: { ...state.teamDetail.data, squad: partialSquad },
                error: ''
              };
              notify();
            }
          }).catch(() => {});
        }
        return;
      } catch {
        state.teamDetail = { status: 'error', data: null, error: 'No se pudo cargar la ficha del equipo.' };
      }
      notify();
    },
    closeTeam() {
      state.teamDetail = null;
      notify();
    },
    setYouthQuery(q) {
      state.youthQuery = q;
      notify();
    },
    setYouthCategory(cat) {
      state.youthCategory = cat;
      notify();
    },
    setYouthRegion(reg) {
      state.youthRegion = reg;
      notify();
    },
    openYouthClub(clubId) {
      const club = (FF.YOUTH_CLUBS || []).find((c) => c.id === clubId);
      if (!club) return;
      state.youthClubDetail = club;
      notify();
    },
    closeYouthClub() {
      state.youthClubDetail = null;
      notify();
    },
    async openPlayer(playerId, name, leagueHint = '', yearHint = null, clubIdHint = null, clubNameHint = '', fromTeam = null) {
      state.returnTeamCtx = fromTeam;
      state.playerScopeMenuOpen = false;
      state.playerYearMenuOpen = false;
      state.currentPlayerArgs = { id: playerId, name, leagueHint, yearHint, clubIdHint, clubNameHint };
      state.playerProfile = { status: 'loading', data: null, error: '' };
      notify();
      try {
        const p = await FF.Repo.openPlayer(playerId, name, leagueHint, yearHint, clubIdHint, clubNameHint);
        state.playerProfile = { status: 'success', data: p, error: '' };
      } catch {
        state.playerProfile = { status: 'error', data: null, error: `No se pudo cargar la ficha de ${name}.` };
      }
      notify();
    },
    async changePlayerScope(leagueId, year, scopeId = null) {
      const args = state.currentPlayerArgs;
      if (!args) return;
      const prev = state.playerProfile?.data;
      const selectedOption = (prev?.scopeOptions || []).find((o) => (scopeId ? o.id === scopeId : o.leagueId === leagueId)) || null;
      const effectiveLeague = selectedOption?.leagueId ?? leagueId;
      const isTeamSwitch = Boolean(selectedOption && selectedOption.id !== prev?.activeScopeId);
      const validYears = FF.Repo.yearsForScopeOption(selectedOption, prev?.activeSeasonYear || year);
      const targetYear = isTeamSwitch
        ? (validYears[0] || year)
        : ((validYears.length && !validYears.includes(year)) ? validYears[0] : year);

      state.playerScopeMenuOpen = false;
      state.playerYearMenuOpen = false;

      if (prev && (!effectiveLeague || effectiveLeague.startsWith('rfef') || prev.isRfef)) {
        state.playerProfile = {
          status: 'success',
          data: {
            ...prev,
            clubId: selectedOption?.clubId || prev.clubId,
            clubName: selectedOption?.teamName || prev.clubName || '',
            activeLeagueId: effectiveLeague || prev.activeLeagueId,
            activeSeasonYear: targetYear,
            availableYears: validYears.length ? validYears : [targetYear],
            stats: (!selectedOption || selectedOption.id === prev.activeScopeId) ? prev.stats : null,
            activeScopeId: selectedOption?.id || prev.activeScopeId || '',
            careerLoading: false
          },
          error: ''
        };
        notify();
        return;
      }

      if (prev) {
        state.playerProfile = {
          status: 'success',
          data: {
            ...prev,
            activeScopeId: selectedOption?.id || prev.activeScopeId || '',
            clubId: selectedOption?.clubId || prev.clubId,
            clubName: selectedOption?.teamName || prev.clubName || '',
            activeLeagueId: effectiveLeague,
            activeSeasonYear: targetYear,
            availableYears: validYears.length ? validYears : prev.availableYears,
            careerLoading: true
          },
          error: ''
        };
      } else {
        state.playerProfile = { status: 'loading', data: null, error: '' };
      }
      notify();

      const nationalAlts = selectedOption?.isNational
        ? ['uefa.euro', 'fifa.world', 'uefa.nations', 'conmebol.america', 'fifa.worldq.uefa', 'fifa.worldq.conmebol']
        : [];
      try {
        const updated = await FF.EspnService.loadPlayerProfile(
          args.id,
          prev?.name || args.name,
          effectiveLeague,
          targetYear,
          selectedOption?.clubId || null,
          selectedOption?.teamName || '',
          isTeamSwitch,
          nationalAlts
        );
        const resolvedYears = FF.Repo.yearsForScopeOption(selectedOption, updated.activeSeasonYear);
        state.playerProfile = {
          status: 'success',
          data: {
            ...updated,
            photoUrl: prev?.photoUrl || updated.photoUrl,
            fallbackPhotoUrl: prev?.fallbackPhotoUrl || updated.fallbackPhotoUrl || '',
            clubId: selectedOption?.clubId || updated.clubId || prev?.clubId,
            clubName: selectedOption?.teamName || updated.clubName || prev?.clubName || '',
            nationality: updated.nationality || prev?.nationality || '',
            age: updated.age || prev?.age || null,
            position: updated.position || prev?.position || '',
            availableLeagues: prev?.availableLeagues?.length ? prev.availableLeagues : updated.availableLeagues,
            availableYears: resolvedYears.length ? resolvedYears : updated.availableYears,
            career: prev?.career || [],
            activeScopeId: selectedOption?.id || prev?.activeScopeId || '',
            scopeOptions: prev?.scopeOptions || [],
            careerLoading: false
          },
          error: ''
        };
      } catch {
        if (prev) {
          state.playerProfile = {
            status: 'success',
            data: {
              ...prev,
              clubId: selectedOption?.clubId || prev.clubId,
              clubName: selectedOption?.teamName || prev.clubName || '',
              activeLeagueId: effectiveLeague,
              activeSeasonYear: targetYear,
              availableYears: validYears.length ? validYears : prev.availableYears,
              stats: null,
              activeScopeId: selectedOption?.id || prev.activeScopeId || '',
              careerLoading: false
            },
            error: ''
          };
        } else {
          state.playerProfile = { status: 'error', data: null, error: `Sin datos para ${effectiveLeague} en ${targetYear}.` };
        }
      }
      notify();
    },
    closePlayer() {
      state.playerProfile = null;
      state.playerScopeMenuOpen = false;
      state.playerYearMenuOpen = false;
      const ret = state.returnTeamCtx;
      state.returnTeamCtx = null;
      notify();
      if (ret) this.openTeam(ret.id, ret.name, ret.leagueId);
    },

    // Favorites, Rumours, Lineups, Settings
    toggleFollowTeam(id, name, shortName, logo, leagueId, isRfef = false) {
      const idx = persisted.favoriteTeams.findIndex((t) => t.id === id);
      const follow = idx < 0;
      const item = { id, name, shortName: shortName || name, logo, leagueId, isRfef };
      if (!follow) persisted.favoriteTeams.splice(idx, 1);
      else persisted.favoriteTeams.push(item);
      savePersisted();
      notify();
      syncAction((uid, c) => c.setFavoriteTeam(uid, item, follow));
    },
    toggleFollowPlayer(id, name, detail, leagueId, photoUrl, isRfef = false) {
      const idx = persisted.favoritePlayers.findIndex((p) => p.id === id);
      const follow = idx < 0;
      const item = { id, name, detail, leagueId, photoUrl, isRfef };
      if (!follow) persisted.favoritePlayers.splice(idx, 1);
      else persisted.favoritePlayers.push(item);
      savePersisted();
      notify();
      syncAction((uid, c) => c.setFavoritePlayer(uid, item, follow));
    },
    toggleSaveNews(article) {
      const idx = persisted.savedNews.findIndex((n) => n.id === article.id);
      const save = idx < 0;
      const item = {
        id: article.id,
        title: article.title,
        description: article.description,
        dateIso: article.dateIso,
        imageUrl: article.imageUrl,
        articleUrl: article.articleUrl,
        byline: article.byline
      };
      if (!save) persisted.savedNews.splice(idx, 1);
      else persisted.savedNews.unshift(item);
      savePersisted();
      notify();
      syncAction((uid, c) => c.setSavedNews(uid, item, save));
    },
    toggleYouthClub(name, categoryTitle) {
      const idx = persisted.favoriteYouthClubs.findIndex((c) => c.name === name);
      const follow = idx < 0;
      if (!follow) persisted.favoriteYouthClubs.splice(idx, 1);
      else persisted.favoriteYouthClubs.push({ name, categoryTitle });
      savePersisted();
      notify();
      syncAction((uid, c) => c.setYouthClub(uid, name, categoryTitle, follow));
    },
    submitRumour(title, description, status) {
      if (!String(title || '').trim()) return;
      const rumour = {
        id: `user-${Date.now()}`,
        title: String(title).trim(),
        description: String(description || '').trim(),
        status,
        dateIso: new Date().toISOString(),
        source: 'Comunidad FGFootBall',
        isUserSubmitted: true
      };
      persisted.userRumours.unshift(rumour);
      state.showAddRumourModal = false;
      savePersisted();
      notify();
      syncAction((uid, c) => c.addRumour(uid, rumour));
    },
    deleteRumour(id) {
      persisted.userRumours = persisted.userRumours.filter((r) => r.id !== id);
      savePersisted();
      notify();
      syncAction((uid, c) => c.deleteRumour(uid, id));
    },
    saveTacticalLineup() {
      const title = state.tacticName.trim() || `XI ${state.tacticFormation} · ${state.tacticSide}`;
      const docId = `lineup_${Date.now()}`;
      const lineup = {
        id: cloudUid ? docId : Date.now(),
        cloudDocId: docId,
        name: title,
        formation: state.tacticFormation,
        side: state.tacticSide,
        teamName: '',
        players: structuredClone(state.tacticNodes)
      };
      persisted.savedLineups.unshift(lineup);
      state.tacticName = '';
      savePersisted();
      notify();
      syncAction((uid, c) => c.saveLineup(uid, lineup));
    },
    loadTacticalLineup(id) {
      const found = persisted.savedLineups.find((l) => l.id === id);
      if (!found) return;
      state.tacticFormation = found.formation;
      state.tacticSide = found.side;
      state.tacticNodes = structuredClone(found.players);
      notify();
    },
    deleteTacticalLineup(id) {
      const found = persisted.savedLineups.find((l) => l.id === id);
      persisted.savedLineups = persisted.savedLineups.filter((l) => l.id !== id);
      savePersisted();
      notify();
      syncAction((uid, c) => c.deleteLineup(uid, found?.cloudDocId || String(id)));
    },
    searchComparator(q) {
      state.comparatorQuery = q;
      clearTimeout(compSearchTimer);
      if (q.trim().length < 2) {
        state.comparatorResults = [];
        state.comparatorLoading = false;
        notify();
        return;
      }
      state.comparatorLoading = true;
      notify();
      compSearchTimer = setTimeout(async () => {
        const list = await FF.Repo.searchPlayersEnriched(q.trim()).catch(() => []);
        state.comparatorResults = list.slice(0, 6);
        state.comparatorLoading = false;
        notify();
      }, 280);
    },
    async pickComparatorPlayer(side, item) {
      state.comparatorPickSide = null;
      state.comparatorQuery = '';
      state.comparatorResults = [];
      notify();
      const profile = await FF.Repo.openPlayer(item.id, item.name, item.defaultLeague, null, null, item.detail).catch(() => null);
      if (!profile) return;
      if (side === 'left') state.comparatorLeft = profile;
      else state.comparatorRight = profile;
      notify();
    },
    setThemeMode(mode) {
      persisted.settings.themeMode = mode;
      savePersisted();
      notify();
      syncAction((uid, c) => c.updateProfileFields(uid, { themeMode: mode }));
    },
    setThemeColor(colorId) {
      const valid = (FF.ThemeColor || []).some((c) => c.id === colorId) ? colorId : 'CORAL_RED';
      persisted.settings.themeColor = valid;
      savePersisted();
      notify();
    },
    setDefaultLeague(leagueId) {
      persisted.settings.defaultLeagueId = leagueId;
      savePersisted();
      this.selectLeague(leagueId);
      syncAction((uid, c) => c.updateProfileFields(uid, { defaultLeagueId: leagueId }));
    },
    setAlertScope(scope) {
      persisted.settings.alertScope = scope;
      savePersisted();
      notify();
      syncAction((uid, c) => c.updateProfileFields(uid, { alertScope: scope }));
    },
    setNewsLanguage(lang) {
      persisted.settings.newsLanguage = lang === 'en' ? 'en' : 'es';
      savePersisted();
      this.refreshNews();
      this.refreshTransfers();
    },
    updateProfile(name, handle) {
      persisted.settings.userName = String(name || '').trim() || 'Aficionado';
      let h = String(handle || '').trim() || '@fgfootball';
      if (!h.startsWith('@')) h = '@' + h;
      persisted.settings.userHandle = h;
      state.showEditProfileModal = false;
      savePersisted();
      notify();
      syncAction((uid, c) => c.updateProfileFields(uid, {
        displayName: persisted.settings.userName,
        handle: persisted.settings.userHandle
      }));
    },
    setAvatarUri(uri) {
      persisted.settings.avatarUri = uri;
      savePersisted();
      notify();
      syncAction((uid, c) => c.updateProfileFields(uid, { avatarUri: uri }));
    },
    clearAlerts() {
      persisted.alertLogs = [];
      savePersisted();
      notify();
    },

    // AI Assistant (Search AI Menu & Dedicated IA Tab)
    async askInSearchAiMenu(query) {
      const clean = String(query || '').trim();
      if (!clean) return;
      ensureNationalCatalogLoaded();
      state.searchAiQuery = clean;
      state.searchAiOpen = true;
      state.searchAiState = { status: 'loading', statusNote: 'Consultando datos en directo de FGFootBall…' };
      notify();
      try {
        const res = await FF.AiAssistant.ask(clean, [], state.activeLeagueId, state.teamCatalog);
        if (state.searchAiQuery !== clean) return;
        if (res.error) {
          state.searchAiState = { status: 'error', error: res.error };
        } else {
          const pool = new Map((state.aiMatchPool || []).map((m) => [m.id, m]));
          (res.matchedMatches || []).forEach((m) => pool.set(m.id, m));
          state.aiMatchPool = [...pool.values()];
          state.searchAiState = { status: 'success', ...res };
        }
      } catch (err) {
        if (state.searchAiQuery !== clean) return;
        state.searchAiState = { status: 'error', error: err?.message || 'No se pudo consultar al asistente IA.' };
      }
      notify();
    },
    closeSearchAiMenu() {
      state.searchAiOpen = false;
      notify();
    },
    continueSearchInAiTab() {
      const q = String(state.searchAiQuery || '').trim();
      const s = state.searchAiState;
      if (q && s && s.status === 'success') {
        const lastUser = [...state.aiChatMessages].reverse().find((m) => m.isUser)?.text;
        if (lastUser !== q) {
          const ts = Date.now();
          state.aiChatMessages.push(
            { id: `u_${ts}`, isUser: true, text: q },
            {
              id: `a_${ts + 1}`,
              isUser: false,
              text: s.text,
              modelUsed: s.modelUsed || '',
              matchedTeams: s.matchedTeams || [],
              matchedMatches: s.matchedMatches || [],
              contextLabel: s.contextLabel || ''
            }
          );
        }
      } else if (q) {
        state.aiTabInput = q;
      }
      state.searchAiOpen = false;
      state.activeDockTab = 'ai';
      notify();
    },
    async sendAiTabMessage(query) {
      const clean = String(query || '').trim();
      if (!clean || state.aiChatLoading) return;
      ensureNationalCatalogLoaded();
      const historyBefore = [...state.aiChatMessages];
      state.aiChatMessages.push({ id: `u_${Date.now()}`, isUser: true, text: clean });
      state.aiTabInput = '';
      state.aiChatLoading = true;
      notify();
      try {
        const res = await FF.AiAssistant.ask(clean, historyBefore, state.activeLeagueId, state.teamCatalog);
        if (res.error) {
          state.aiChatMessages.push({ id: `e_${Date.now()}`, isUser: false, text: res.error, isError: true });
        } else {
          const pool = new Map((state.aiMatchPool || []).map((m) => [m.id, m]));
          (res.matchedMatches || []).forEach((m) => pool.set(m.id, m));
          state.aiMatchPool = [...pool.values()];
          state.aiChatMessages.push({
            id: `a_${Date.now()}`,
            isUser: false,
            text: res.text,
            modelUsed: res.modelUsed || '',
            matchedTeams: res.matchedTeams || [],
            matchedMatches: res.matchedMatches || [],
            contextLabel: res.contextLabel || ''
          });
        }
      } catch (err) {
        state.aiChatMessages.push({
          id: `e_${Date.now()}`,
          isUser: false,
          text: err?.message || 'No se pudo conectar con el asistente IA.',
          isError: true
        });
      }
      state.aiChatLoading = false;
      notify();
    },
    clearAiChat() {
      state.aiChatMessages = [];
      state.aiChatLoading = false;
      notify();
    },
    notify
  };

  FF.Store = Store;
})(window.FF);
