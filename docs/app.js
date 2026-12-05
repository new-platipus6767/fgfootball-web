(function () {
  const S = window.FF.Store;
  const V = window.FF.Views;
  const appEl = document.getElementById('app');
  const modalRootEl = document.getElementById('modalRoot');

  let draggingNodeIdx = null;

  function render() {
    const activeEl = document.activeElement;
    const focusId = activeEl && activeEl.id ? activeEl.id : null;
    const selStart = focusId && typeof activeEl.selectionStart === 'number' ? activeEl.selectionStart : null;
    const selEnd = focusId && typeof activeEl.selectionEnd === 'number' ? activeEl.selectionEnd : null;

    appEl.innerHTML = V.renderApp();
    modalRootEl.innerHTML = V.renderModals();

    if (focusId) {
      const target = document.getElementById(focusId);
      if (target) {
        target.focus({ preventScroll: true });
        if (selStart != null && typeof target.setSelectionRange === 'function') {
          try { target.setSelectionRange(selStart, selEnd); } catch { /* ignore */ }
        }
      }
    }
  }

  S.subscribe(render);

  function closeBackdrop(kind) {
    if (kind === 'match') S.closeMatch();
    else if (kind === 'team') S.closeTeam();
    else if (kind === 'player') S.closePlayer();
    else if (kind === 'comp') S.openCompetitionPicker(false);
    else if (kind === 'datepicker') { S.state.showDatePicker = false; S.notify(); }
    else if (kind === 'rumour') { S.state.showAddRumourModal = false; S.notify(); }
    else if (kind === 'comparator') { S.state.comparatorPickSide = null; S.notify(); }
    else if (kind === 'editprofile') { S.state.showEditProfileModal = false; S.notify(); }
    else if (kind === 'youthclub') S.closeYouthClub();
    else if (kind === 'searchai') S.closeSearchAiMenu();
    else if (kind === 'legal') { S.state.showLegalModal = false; S.state.showAuthPrivacyModal = false; S.notify(); }
    else if (kind === 'player-scope') { S.state.playerScopeMenuOpen = false; S.notify(); }
    else if (kind === 'player-year') { S.state.playerYearMenuOpen = false; S.notify(); }
  }

  document.addEventListener('click', (e) => {
    if (e.target.classList.contains('modal-backdrop') || e.target.classList.contains('liquid-glass-backdrop')) {
      closeBackdrop(e.target.dataset.backdropClose);
      return;
    }

    const el = e.target.closest('[data-action]');
    if (!el) return;
    const action = el.dataset.action;
    if (!action) return;

    if (action === 'toggle-save-news' || action === 'share-transfer' || action === 'delete-rumour' || action === 'toggle-youth') {
      e.stopPropagation();
    }

    switch (action) {
      case 'set-auth-mode':
        S.setAuthMode(el.dataset.mode);
        break;
      case 'toggle-pw': {
        const field = el.dataset.field;
        if (field) {
          S.state[field] = !S.state[field];
          S.notify();
        }
        break;
      }
      case 'open-auth-privacy':
        S.state.showAuthPrivacyModal = true;
        S.notify();
        break;
      case 'google-sign-in':
        S.signInWithGoogle();
        break;
      case 'delete-local-account':
        if (window.confirm('Se eliminará tu cuenta local de este dispositivo. ¿Continuar?')) {
          S.deleteLocalAccount();
        }
        break;
      case 'toggle-dev-mode':
        S.toggleDevModeForm();
        break;
      case 'go-home':
        S.selectDockTab('home');
        S.selectHomeSection('INICIO');
        break;
      case 'select-dock':
        S.selectDockTab(el.dataset.target);
        break;
      case 'select-section':
        S.selectHomeSection(el.dataset.target);
        break;
      case 'select-plus':
        S.selectPlusSection(el.dataset.sec);
        break;
      case 'open-comp-picker':
        S.openCompetitionPicker(true);
        break;
      case 'close-comp-picker':
        S.openCompetitionPicker(false);
        break;
      case 'select-league':
        S.selectLeague(el.dataset.leagueId);
        break;
      case 'refresh-home':
        S.refreshHome();
        break;
      case 'refresh-results':
        S.refreshResults();
        break;
      case 'set-date':
        S.setResultsDate(el.dataset.ymd);
        break;
      case 'set-results-filter':
        S.setResultsFilter(el.dataset.filter);
        break;
      case 'open-date-picker':
        S.state.showDatePicker = true;
        S.notify();
        break;
      case 'close-date-picker':
        S.state.showDatePicker = false;
        S.notify();
        break;
      case 'refresh-standings':
        S.refreshActiveStandings(S.state.activeLeagueId);
        break;
      case 'refresh-hypermotion':
        S.refreshHypermotionStandings();
        break;
      case 'toggle-rounds':
        S.state.showAllRounds = !S.state.showAllRounds;
        S.notify();
        break;
      case 'set-rfef1-group':
        S.state.rfef1Group = Number(el.dataset.group);
        S.notify();
        break;
      case 'refresh-rfef1':
        S.refreshRfef1();
        break;
      case 'set-rfef2-group':
        S.state.rfef2Group = Number(el.dataset.group);
        S.notify();
        break;
      case 'refresh-rfef2':
        S.refreshRfef2();
        break;
      case 'toggle-rfef-matches':
        S.state.rfefShowAllMatches = !S.state.rfefShowAllMatches;
        S.notify();
        break;
      case 'select-national-comp':
        S.selectNationalCompetition(el.dataset.leagueId);
        break;
      case 'refresh-national':
        S.refreshNationalTeams();
        break;
      case 'refresh-stats':
        S.refreshStats();
        break;
      case 'set-stats-tab':
        S.state.statsTab = Number(el.dataset.tab);
        S.notify();
        break;
      case 'set-news-lang':
        S.setNewsLanguage(el.dataset.lang);
        break;
      case 'refresh-news':
        S.refreshNews();
        break;
      case 'toggle-save-news': {
        const id = el.dataset.newsId;
        const article = (S.state.newsState.data || []).find((n) => n.id === id) || S.persisted.savedNews.find((n) => n.id === id);
        if (article) S.toggleSaveNews(article);
        break;
      }
      case 'unsave-news': {
        const article = S.persisted.savedNews.find((n) => n.id === el.dataset.newsId);
        if (article) S.toggleSaveNews(article);
        break;
      }
      case 'refresh-transfers':
        S.refreshTransfers();
        break;
      case 'set-transfer-filter':
        S.state.transferFilter = el.dataset.status || null;
        S.notify();
        break;
      case 'open-add-rumour':
        S.state.showAddRumourModal = true;
        S.notify();
        break;
      case 'close-add-rumour':
        S.state.showAddRumourModal = false;
        S.notify();
        break;
      case 'delete-rumour':
        S.deleteRumour(el.dataset.id);
        break;
      case 'share-transfer':
        if (navigator.share) {
          navigator.share({ title: el.dataset.title, text: `${el.dataset.title}\n${el.dataset.desc}\n— Vía FGFootBall` }).catch(() => {});
        } else if (navigator.clipboard) {
          navigator.clipboard.writeText(`${el.dataset.title}\n${el.dataset.desc}`).catch(() => {});
        }
        break;
      case 'toggle-youth':
        S.toggleYouthClub(el.dataset.club, el.dataset.cat);
        break;
      case 'set-youth-cat':
        S.setYouthCategory(el.dataset.cat);
        break;
      case 'set-youth-reg':
        S.setYouthRegion(el.dataset.reg);
        break;
      case 'open-youth-club':
        S.openYouthClub(el.dataset.clubId);
        break;
      case 'close-youth-club':
        S.closeYouthClub();
        break;
      case 'clear-youth-search':
        S.setYouthQuery('');
        break;
      case 'quick-search':
        S.updateSearchQuery(el.dataset.term);
        break;
      case 'clear-search':
        S.updateSearchQuery('');
        break;
      case 'ask-search-ai':
        S.askInSearchAiMenu(el.dataset.prompt || S.state.searchQuery);
        break;
      case 'close-search-ai':
        S.closeSearchAiMenu();
        break;
      case 'retry-search-ai':
        S.askInSearchAiMenu(S.state.searchAiQuery);
        break;
      case 'continue-search-ai-tab':
        S.continueSearchInAiTab();
        break;
      case 'ask-ai-quick':
        S.sendAiTabMessage(el.dataset.prompt);
        break;
      case 'clear-ai-chat':
        S.clearAiChat();
        break;
      case 'retry-ai-last': {
        const lastU = [...(S.state.aiChatMessages || [])].reverse().find((m) => m.isUser)?.text;
        if (lastU) S.sendAiTabMessage(lastU);
        break;
      }
      case 'open-match': {
        if (el.dataset.fromSearchAi) S.closeSearchAiMenu();
        const id = el.dataset.matchId;
        const pool = [
          ...(S.state.homeEvents.data || []),
          ...(S.state.resultsState.data || []),
          ...(S.state.seasonGames || []),
          ...(S.state.rfef1Bundle.data?.events || []),
          ...(S.state.rfef2Bundle.data?.events || []),
          ...(S.state.nationalMatchesState.data || []),
          ...(S.state.teamDetail?.data?.events || []),
          ...(S.state.aiMatchPool || [])
        ];
        const found = pool.find((m) => m.id === id);
        if (found) {
          if (S.state.teamDetail) S.state.teamDetail = null;
          S.openMatch(found);
        }
        break;
      }
      case 'close-match':
        S.closeMatch();
        break;
      case 'set-match-tab':
        S.state.matchTab = Number(el.dataset.tab);
        S.notify();
        break;
      case 'open-team-from-match':
        S.closeMatch();
        S.openTeam(el.dataset.teamId, el.dataset.teamName, el.dataset.leagueId);
        break;
      case 'open-team':
        if (el.dataset.fromSearchAi) S.closeSearchAiMenu();
        S.openTeam(el.dataset.teamId, el.dataset.teamName, el.dataset.leagueId);
        break;
      case 'close-team':
        S.closeTeam();
        break;
      case 'set-team-tab':
        S.state.teamTab = Number(el.dataset.tab);
        S.notify();
        break;
      case 'toggle-follow-team': {
        const t = S.state.teamDetail?.data;
        if (t) S.toggleFollowTeam(t.id, t.name, t.name, t.logo, t.leagueId, t.isRfef);
        break;
      }
      case 'unfollow-team': {
        const t = S.persisted.favoriteTeams.find((x) => x.id === el.dataset.teamId);
        if (t) S.toggleFollowTeam(t.id, t.name, t.shortName, t.logo, t.leagueId, t.isRfef);
        break;
      }
      case 'open-player':
        S.openPlayer(el.dataset.playerId, el.dataset.playerName, el.dataset.leagueId || '', null, el.dataset.clubId || null, el.dataset.clubName || '');
        break;
      case 'open-player-from-team': {
        const team = S.state.teamDetail?.data;
        S.closeTeam();
        S.openPlayer(
          el.dataset.playerId,
          el.dataset.playerName,
          el.dataset.leagueId || '',
          null,
          el.dataset.clubId || null,
          el.dataset.clubName || '',
          team ? { id: team.id, name: team.name, leagueId: team.leagueId } : null
        );
        break;
      }
      case 'close-player':
        S.closePlayer();
        break;
      case 'open-player-scope-menu':
        S.state.playerScopeMenuOpen = true;
        S.state.playerYearMenuOpen = false;
        S.notify();
        break;
      case 'close-player-scope-menu':
        S.state.playerScopeMenuOpen = false;
        S.notify();
        break;
      case 'select-player-scope': {
        const p = S.state.playerProfile?.data;
        if (p) S.changePlayerScope(el.dataset.leagueId || '', p.activeSeasonYear, el.dataset.scopeId || null);
        break;
      }
      case 'open-player-year-menu':
        S.state.playerYearMenuOpen = true;
        S.state.playerScopeMenuOpen = false;
        S.notify();
        break;
      case 'close-player-year-menu':
        S.state.playerYearMenuOpen = false;
        S.notify();
        break;
      case 'select-player-year': {
        const p = S.state.playerProfile?.data;
        if (p) S.changePlayerScope(p.activeLeagueId, Number(el.dataset.year), p.activeScopeId || null);
        break;
      }
      case 'toggle-follow-player': {
        const p = S.state.playerProfile?.data;
        if (p) S.toggleFollowPlayer(p.id, p.name, p.clubName, p.activeLeagueId, p.photoUrl, p.isRfef);
        break;
      }
      case 'unfollow-player': {
        const p = S.persisted.favoritePlayers.find((x) => x.id === el.dataset.playerId);
        if (p) S.toggleFollowPlayer(p.id, p.name, p.detail, p.leagueId, p.photoUrl, p.isRfef);
        break;
      }
      case 'set-theme':
        S.setThemeMode(el.dataset.mode);
        break;
      case 'set-theme-color':
        S.setThemeColor(el.dataset.color);
        break;
      case 'set-alert-scope':
        S.setAlertScope(el.dataset.scope);
        break;
      case 'clear-alerts':
        S.clearAlerts();
        break;
      case 'open-edit-profile':
        S.state.showEditProfileModal = true;
        S.notify();
        break;
      case 'close-edit-profile':
        S.state.showEditProfileModal = false;
        S.notify();
        break;
      case 'open-legal':
        S.state.showLegalModal = true;
        S.notify();
        break;
      case 'close-legal':
        S.state.showLegalModal = false;
        S.state.showAuthPrivacyModal = false;
        S.notify();
        break;
      case 'sign-out':
        S.signOut();
        break;
      case 'dismiss-goal':
        S.state.goalBanner = null;
        S.notify();
        break;
      case 'set-formation':
        S.state.tacticFormation = el.dataset.formation;
        S.state.tacticNodes = window.FF.formationPreset(el.dataset.formation);
        S.notify();
        break;
      case 'toggle-tactic-side':
        S.state.tacticSide = S.state.tacticSide === 'Local' ? 'Visitante' : 'Local';
        S.notify();
        break;
      case 'save-lineup':
        S.saveTacticalLineup();
        break;
      case 'load-lineup':
        S.loadTacticalLineup(Number(el.dataset.id));
        break;
      case 'delete-lineup':
        S.deleteTacticalLineup(Number(el.dataset.id));
        break;
      case 'open-comparator-pick':
        S.state.comparatorPickSide = el.dataset.side;
        S.state.comparatorQuery = '';
        S.state.comparatorResults = [];
        S.notify();
        break;
      case 'close-comparator-pick':
        S.state.comparatorPickSide = null;
        S.notify();
        break;
      case 'pick-comparator-item':
        S.pickComparatorPlayer(S.state.comparatorPickSide, {
          id: el.dataset.id,
          name: el.dataset.name,
          defaultLeague: el.dataset.league,
          detail: el.dataset.detail
        });
        break;
      case 'clear-comparator':
        S.state.comparatorLeft = null;
        S.state.comparatorRight = null;
        S.notify();
        break;
      case 'select-history-year':
        S.selectHistoryYear(S.state.activeLeagueId, Number(el.dataset.year));
        break;
      case 'open-url':
        if (el.dataset.url && /^https?:\/\//i.test(el.dataset.url)) {
          window.open(el.dataset.url, '_blank', 'noopener,noreferrer');
        }
        break;
      default:
        break;
    }
  });

  document.addEventListener('input', (e) => {
    const t = e.target;
    if (t.id === 'globalSearchInput') S.updateSearchQuery(t.value);
    else if (t.id === 'aiChatInput') { S.state.aiTabInput = t.value; }
    else if (t.id === 'youthSearchInput') S.setYouthQuery(t.value);
    else if (t.id === 'nationalSearchInput') { S.state.nationalSearch = t.value; S.notify(); }
    else if (t.id === 'standingsSearchInput') { S.state.standingsSearch = t.value; S.notify(); }
    else if (t.id === 'compSearchInput') S.setCompetitionFilter(t.value);
    else if (t.id === 'comparatorSearchInput') S.searchComparator(t.value);
    else if (t.id === 'lineupNameInput') S.state.tacticName = t.value;
    else if (t.id === 'devCodeInput') S.setDevCodeInput(t.value);
    else if (t.id === 'loginEmailInput') S.state.authDraft.loginEmail = t.value;
    else if (t.id === 'loginPwInput') S.state.authDraft.loginPassword = t.value;
    else if (t.id === 'regNameInput') S.state.authDraft.regName = t.value;
    else if (t.id === 'regUserInput') S.state.authDraft.regUsername = t.value;
    else if (t.id === 'regEmailInput') S.state.authDraft.regEmail = t.value;
    else if (t.id === 'regPw1Input') {
      S.state.authDraft.regPassword = t.value;
      const sc = S.passwordScore(t.value);
      const col = sc <= 1 ? 'var(--danger)' : sc === 2 ? 'var(--warn)' : 'var(--live)';
      const lbl = !t.value ? 'Usa mayúsculas, números y símbolos' : (sc <= 1 ? 'Seguridad baja' : sc === 2 ? 'Seguridad media' : sc === 3 ? 'Seguridad buena' : 'Contraseña muy segura');
      const bars = document.querySelectorAll('#regPwMeterBars span');
      bars.forEach((b, idx) => { b.style.background = idx < sc ? col : 'var(--surface3)'; });
      const txt = document.getElementById('regPwMeterText');
      if (txt) {
        txt.textContent = lbl;
        txt.style.color = t.value ? col : 'var(--text-faint)';
      }
    }
    else if (t.id === 'regPw2Input') S.state.authDraft.regPassword2 = t.value;
    else if (t.id === 'resetEmailInput') S.state.authDraft.resetEmail = t.value;
    else if (t.id === 'resetUserInput') S.state.authDraft.resetUsername = t.value;
    else if (t.id === 'resetCurInput') S.state.authDraft.resetCurrent = t.value;
    else if (t.id === 'resetNewInput') S.state.authDraft.resetNew = t.value;
  });

  document.addEventListener('change', (e) => {
    const t = e.target;
    if (t.id === 'defaultLeagueSelect') S.setDefaultLeague(t.value);
    else if (t.id === 'loginRememberCheck') S.state.authDraft.rememberMe = !!t.checked;
    else if (t.id === 'regTermsCheck') S.state.authDraft.regTerms = !!t.checked;
    else if (t.id === 'playerLeagueSelect') {
      S.changePlayerScope(t.value, S.state.playerProfile.data.activeSeasonYear);
    } else if (t.id === 'playerYearSelect') {
      S.changePlayerScope(S.state.playerProfile.data.activeLeagueId, Number(t.value));
    } else if (t.id === 'avatarFileInput' && t.files?.[0]) {
      const file = t.files[0];
      const reader = new FileReader();
      reader.onload = () => {
        if (typeof reader.result !== 'string') return;
        const img = new Image();
        img.onload = () => {
          try {
            const size = 128;
            const canvas = document.createElement('canvas');
            canvas.width = size;
            canvas.height = size;
            const ctx = canvas.getContext('2d');
            const minSide = Math.min(img.width, img.height) || size;
            const sx = Math.max(0, (img.width - minSide) / 2);
            const sy = Math.max(0, (img.height - minSide) / 2);
            ctx.drawImage(img, sx, sy, minSide, minSide, 0, 0, size, size);
            let out = canvas.toDataURL('image/jpeg', 0.72);
            for (const q of [0.62, 0.5, 0.38]) {
              if (out.length <= 24576) break;
              out = canvas.toDataURL('image/jpeg', q);
            }
            if (out.length <= 24576) S.setAvatarUri(out);
          } catch {
            if (reader.result.length <= 24576) S.setAvatarUri(reader.result);
          }
        };
        img.src = reader.result;
      };
      reader.readAsDataURL(file);
    }
  });

  document.addEventListener('submit', (e) => {
    const f = e.target;
    if (f.id === 'emailLoginForm') {
      e.preventDefault();
      S.loginWithEmail({
        email: document.getElementById('loginEmailInput')?.value,
        password: document.getElementById('loginPwInput')?.value,
        remember: document.getElementById('loginRememberCheck')?.checked
      });
    } else if (f.id === 'emailRegisterForm') {
      e.preventDefault();
      S.registerWithEmail({
        name: document.getElementById('regNameInput')?.value,
        username: document.getElementById('regUserInput')?.value,
        email: document.getElementById('regEmailInput')?.value,
        password: document.getElementById('regPw1Input')?.value,
        password2: document.getElementById('regPw2Input')?.value,
        terms: document.getElementById('regTermsCheck')?.checked
      });
    } else if (f.id === 'emailResetForm') {
      e.preventDefault();
      S.resetEmailPassword({
        email: document.getElementById('resetEmailInput')?.value,
        username: document.getElementById('resetUserInput')?.value,
        current: document.getElementById('resetCurInput')?.value,
        nextPassword: document.getElementById('resetNewInput')?.value
      });
    } else if (f.id === 'devCodeForm') {
      e.preventDefault();
      const code = document.getElementById('devCodeInput')?.value;
      S.enterDeveloperMode(code);
    } else if (f.id === 'datePickerForm') {
      e.preventDefault();
      const val = document.getElementById('datePickerInput')?.value;
      if (val) S.setResultsDate(window.FF.Format.ymdFromIsoInput(val));
    } else if (f.id === 'addRumourForm') {
      e.preventDefault();
      const title = document.getElementById('rumourTitleInput')?.value;
      const desc = document.getElementById('rumourDescInput')?.value;
      const status = document.getElementById('rumourStatusSelect')?.value || 'RUMOUR';
      S.submitRumour(title, desc, status);
    } else if (f.id === 'editProfileForm') {
      e.preventDefault();
      const name = document.getElementById('editNameInput')?.value;
      const handle = document.getElementById('editHandleInput')?.value;
      S.updateProfile(name, handle);
    } else if (f.id === 'aiChatForm') {
      e.preventDefault();
      const q = document.getElementById('aiChatInput')?.value || S.state.aiTabInput;
      if (String(q || '').trim()) S.sendAiTabMessage(q);
    }
  });

  // Tactical Pitch Drag & Drop
  document.addEventListener('pointerdown', (e) => {
    const node = e.target.closest('.pitch-node');
    if (!node) return;
    draggingNodeIdx = Number(node.dataset.nodeIdx);
    node.setPointerCapture?.(e.pointerId);
  });

  document.addEventListener('pointermove', (e) => {
    if (draggingNodeIdx == null) return;
    const pitch = document.getElementById('tacticalPitch');
    if (!pitch) { draggingNodeIdx = null; return; }
    const rect = pitch.getBoundingClientRect();
    if (!rect.width || !rect.height) return;
    const x = Math.min(0.92, Math.max(0.08, (e.clientX - rect.left) / rect.width));
    const y = Math.min(0.92, Math.max(0.08, (e.clientY - rect.top) / rect.height));
    const item = S.state.tacticNodes[draggingNodeIdx];
    if (item) {
      item.xFraction = x;
      item.yFraction = y;
      const domNode = pitch.querySelector(`.pitch-node[data-node-idx="${draggingNodeIdx}"]`);
      if (domNode) {
        domNode.style.left = `${x * 100}%`;
        domNode.style.top = `${y * 100}%`;
      }
    }
  });

  document.addEventListener('pointerup', () => { draggingNodeIdx = null; });
  document.addEventListener('pointercancel', () => { draggingNodeIdx = null; });

  document.addEventListener('keydown', (e) => {
    if (e.key === 'Enter' && e.target?.id === 'globalSearchInput') {
      const clean = String(e.target.value || '').trim();
      if (clean.length >= 2) {
        e.preventDefault();
        S.askInSearchAiMenu(clean);
      }
      return;
    }
    if (e.key === 'Escape') {
      if (S.state.showLegalModal || S.state.showAuthPrivacyModal) {
        S.state.showLegalModal = false;
        S.state.showAuthPrivacyModal = false;
      } else if (S.state.searchAiOpen) return S.closeSearchAiMenu();
      else if (S.state.showEditProfileModal) S.state.showEditProfileModal = false;
      else if (S.state.comparatorPickSide) S.state.comparatorPickSide = null;
      else if (S.state.showAddRumourModal) S.state.showAddRumourModal = false;
      else if (S.state.showDatePicker) S.state.showDatePicker = false;
      else if (S.state.youthClubDetail) return S.closeYouthClub();
      else if (S.state.playerProfile) return S.closePlayer();
      else if (S.state.teamDetail) return S.closeTeam();
      else if (S.state.matchDetail) return S.closeMatch();
      else if (S.state.showCompetitionPicker) return S.openCompetitionPicker(false);
      else return;
      S.notify();
    }
  });

  S.init();
})();
