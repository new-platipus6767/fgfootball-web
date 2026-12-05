import { initializeApp } from 'https://www.gstatic.com/firebasejs/10.14.1/firebase-app.js';
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signOut as fbSignOut,
  onAuthStateChanged
} from 'https://www.gstatic.com/firebasejs/10.14.1/firebase-auth.js';
import {
  getFirestore,
  doc,
  collection,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  onSnapshot,
  serverTimestamp
} from 'https://www.gstatic.com/firebasejs/10.14.1/firebase-firestore.js';

window.FF = window.FF || {};

const FIREBASE_CONFIG = {
  apiKey: 'AIzaSyCII2eCKj7VBzP7a3Imu8P4JczfJZmEYF0',
  authDomain: 'gen-lang-client-0170236143.firebaseapp.com',
  projectId: 'gen-lang-client-0170236143',
  storageBucket: 'gen-lang-client-0170236143.firebasestorage.app',
  messagingSenderId: '254154002667'
};

const FIRESTORE_DATABASE_ID = 'ai-studio-android-3d61ce6f-adc9-4335-8d83-6ab3bcc89964';

const app = initializeApp(FIREBASE_CONFIG);
const auth = getAuth(app);
const db = getFirestore(app, FIRESTORE_DATABASE_ID);
const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: 'select_account' });

function sanitizeId(raw) {
  const s = String(raw || '').trim().replace(/[^a-zA-Z0-9_\-]/g, '_').slice(0, 120);
  if (s) return s;
  let hash = 0;
  const str = String(raw || '');
  for (let i = 0; i < str.length; i += 1) {
    hash = ((hash << 5) - hash + str.charCodeAt(i)) >>> 0;
  }
  return `doc_${hash}`;
}

function userDocRef(uid) {
  return doc(db, 'users', uid);
}

function mapFirebaseAuthError(err) {
  const code = err?.code || '';
  if (code === 'auth/unauthorized-domain') {
    const host = window.location.hostname || 'este dominio';
    return `Añade "${host}" en Firebase Console → Authentication → Settings → Authorized domains para iniciar sesión con Google.`;
  }
  if (code === 'auth/popup-closed-by-user' || code === 'auth/cancelled-popup-request') {
    return '';
  }
  if (code === 'auth/popup-blocked') {
    return 'El navegador bloqueó la ventana de Google. Permite ventanas emergentes e inténtalo de nuevo.';
  }
  return err?.message || 'No se pudo iniciar sesión con Google.';
}

const Cloud = {
  projectId: FIREBASE_CONFIG.projectId,
  databaseId: FIRESTORE_DATABASE_ID,
  sanitizeId,

  getCurrentUser() {
    return auth.currentUser;
  },

  onAuthChange(cb) {
    return onAuthStateChanged(auth, cb);
  },

  async signInWithGoogle() {
    try {
      const cred = await signInWithPopup(auth, googleProvider);
      return cred.user;
    } catch (err) {
      const msg = mapFirebaseAuthError(err);
      if (!msg) return null;
      const e = new Error(msg);
      e.code = err?.code;
      throw e;
    }
  },

  async signOut() {
    try {
      await fbSignOut(auth);
    } catch {
      // Ignore sign-out errors
    }
  },

  async ensureUserProfile(user, fallbackSettings = {}) {
    if (!user?.uid) return;
    const ref = userDocRef(user.uid);
    const snap = await getDoc(ref);
    const rawAvatar = String(fallbackSettings.avatarUri || user.photoURL || '').trim();
    if (snap.exists()) {
      const existingAvatar = String(snap.data()?.avatarUri || '');
      if (!existingAvatar && rawAvatar && rawAvatar.startsWith('data:image/') && rawAvatar.length <= 24576) {
        await updateDoc(ref, { avatarUri: rawAvatar, updatedAt: serverTimestamp() });
      }
      return;
    }

    const googleName = String(user.displayName || '').slice(0, 60).trim()
      || String(fallbackSettings.userName || 'Aficionado').slice(0, 60);
    const emailPrefix = String(user.email || '').split('@')[0].slice(0, 38);
    const handle = (emailPrefix ? `@${emailPrefix}` : String(fallbackSettings.userHandle || '@fgfootball')).slice(0, 40);
    const themeMode = ['DARK', 'LIGHT', 'SYSTEM'].includes(fallbackSettings.themeMode)
      ? fallbackSettings.themeMode
      : 'DARK';
    const alertScope = ['ALL', 'FAVORITES', 'OFF'].includes(fallbackSettings.alertScope)
      ? fallbackSettings.alertScope
      : 'FAVORITES';

    const payload = {
      userId: user.uid,
      displayName: googleName || 'Aficionado',
      handle: handle || '@fgfootball',
      defaultLeagueId: String(fallbackSettings.defaultLeagueId || 'esp.1').slice(0, 40) || 'esp.1',
      themeMode,
      alertScope,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    };

    if (rawAvatar && rawAvatar.length <= 24576) {
      payload.avatarUri = rawAvatar;
    }
    await setDoc(ref, payload);
  },

  observeAll(uid, handlers = {}) {
    if (!uid) return () => {};
    const unsubs = [];
    const safeErr = (err) => {
      if (handlers.onError) handlers.onError(err);
    };

    unsubs.push(
      onSnapshot(userDocRef(uid), (snap) => {
        if (!snap.exists()) return;
        const d = snap.data() || {};
        handlers.onSettings?.({
          userName: d.displayName || 'Aficionado',
          userHandle: d.handle || '@fgfootball',
          defaultLeagueId: d.defaultLeagueId || 'esp.1',
          themeMode: d.themeMode || 'DARK',
          alertScope: d.alertScope || 'FAVORITES',
          avatarUri: d.avatarUri || ''
        });
      }, safeErr)
    );

    unsubs.push(
      onSnapshot(collection(db, 'users', uid, 'favoriteTeams'), (snap) => {
        const items = snap.docs
          .map((docSnap) => {
            const d = docSnap.data() || {};
            return {
              id: docSnap.id,
              name: d.name || '',
              shortName: d.shortName || d.name || '',
              logo: d.logo || '',
              leagueId: d.leagueId || 'esp.1',
              isRfef: !!d.rfefClub,
              _ts: d.createdAt?.toMillis?.() || 0
            };
          })
          .sort((a, b) => b._ts - a._ts)
          .map(({ _ts, ...rest }) => rest);
        handlers.onFavoriteTeams?.(items);
      }, safeErr)
    );

    unsubs.push(
      onSnapshot(collection(db, 'users', uid, 'favoritePlayers'), (snap) => {
        const items = snap.docs
          .map((docSnap) => {
            const d = docSnap.data() || {};
            return {
              id: docSnap.id,
              name: d.name || '',
              detail: d.detail || '',
              leagueId: d.leagueId || 'esp.1',
              photoUrl: d.photoUrl || '',
              isRfef: !!d.rfefPlayer,
              _ts: d.createdAt?.toMillis?.() || 0
            };
          })
          .sort((a, b) => b._ts - a._ts)
          .map(({ _ts, ...rest }) => rest);
        handlers.onFavoritePlayers?.(items);
      }, safeErr)
    );

    unsubs.push(
      onSnapshot(collection(db, 'users', uid, 'savedNews'), (snap) => {
        const items = snap.docs
          .map((docSnap) => {
            const d = docSnap.data() || {};
            return {
              id: docSnap.id,
              title: d.title || '',
              description: d.description || '',
              dateIso: d.dateIso || '',
              imageUrl: d.imageUrl || '',
              articleUrl: d.articleUrl || '',
              byline: d.byline || '',
              _ts: d.createdAt?.toMillis?.() || 0
            };
          })
          .sort((a, b) => b._ts - a._ts)
          .map(({ _ts, ...rest }) => rest);
        handlers.onSavedNews?.(items);
      }, safeErr)
    );

    unsubs.push(
      onSnapshot(collection(db, 'users', uid, 'youthClubs'), (snap) => {
        const items = snap.docs
          .map((docSnap) => {
            const d = docSnap.data() || {};
            return {
              name: d.name || '',
              categoryTitle: d.categoryTitle || 'RFCyLF',
              _ts: d.createdAt?.toMillis?.() || 0
            };
          })
          .sort((a, b) => b._ts - a._ts)
          .map(({ _ts, ...rest }) => rest);
        handlers.onYouthClubs?.(items);
      }, safeErr)
    );

    unsubs.push(
      onSnapshot(collection(db, 'users', uid, 'lineups'), (snap) => {
        const items = snap.docs
          .map((docSnap) => {
            const d = docSnap.data() || {};
            return {
              id: docSnap.id,
              cloudDocId: docSnap.id,
              name: d.name || 'Pizarra táctica',
              formation: d.formation || '4-3-3',
              side: d.side || 'Local',
              teamName: d.teamName || '',
              players: Array.isArray(d.players) ? d.players : [],
              _ts: d.createdAt?.toMillis?.() || 0
            };
          })
          .sort((a, b) => b._ts - a._ts)
          .map(({ _ts, ...rest }) => rest);
        handlers.onLineups?.(items);
      }, safeErr)
    );

    unsubs.push(
      onSnapshot(collection(db, 'users', uid, 'rumours'), (snap) => {
        const items = snap.docs
          .map((docSnap) => {
            const d = docSnap.data() || {};
            return {
              id: `cloud-${docSnap.id}`,
              title: d.title || '',
              description: d.description || '',
              status: d.statusName || 'RUMOUR',
              dateIso: d.dateIso || '',
              source: d.source || 'Comunidad FGFootBall',
              isUserSubmitted: true,
              _ts: d.createdAt?.toMillis?.() || 0
            };
          })
          .sort((a, b) => b._ts - a._ts)
          .map(({ _ts, ...rest }) => rest);
        handlers.onRumours?.(items);
      }, safeErr)
    );

    return () => {
      unsubs.forEach((u) => {
        try { u(); } catch {}
      });
    };
  },

  async updateProfileFields(uid, updates) {
    if (!uid) return;
    const safe = { updatedAt: serverTimestamp() };
    if (updates.displayName !== undefined) safe.displayName = String(updates.displayName || 'Aficionado').slice(0, 60) || 'Aficionado';
    if (updates.handle !== undefined) safe.handle = String(updates.handle || '@fgfootball').slice(0, 40) || '@fgfootball';
    if (updates.defaultLeagueId !== undefined) safe.defaultLeagueId = String(updates.defaultLeagueId || 'esp.1').slice(0, 40) || 'esp.1';
    if (updates.themeMode !== undefined && ['DARK', 'LIGHT', 'SYSTEM'].includes(updates.themeMode)) safe.themeMode = updates.themeMode;
    if (updates.alertScope !== undefined && ['ALL', 'FAVORITES', 'OFF'].includes(updates.alertScope)) safe.alertScope = updates.alertScope;
    if (updates.avatarUri !== undefined) {
      const av = String(updates.avatarUri || '').trim();
      if (av.length <= 24576) safe.avatarUri = av;
    }
    const ref = userDocRef(uid);
    const snap = await getDoc(ref);
    if (!snap.exists()) {
      const fbUser = auth.currentUser;
      const emailPrefix = String(fbUser?.email || '').split('@')[0].slice(0, 38);
      await setDoc(ref, {
        userId: uid,
        displayName: String(fbUser?.displayName || 'Aficionado').slice(0, 60) || 'Aficionado',
        handle: (emailPrefix ? `@${emailPrefix}` : '@fgfootball').slice(0, 40),
        defaultLeagueId: 'esp.1',
        themeMode: 'DARK',
        alertScope: 'FAVORITES',
        createdAt: serverTimestamp(),
        ...safe
      });
    } else {
      await updateDoc(ref, safe);
    }
  },

  async setFavoriteTeam(uid, team, follow) {
    if (!uid) return;
    const docId = sanitizeId(team.id);
    const ref = doc(db, 'users', uid, 'favoriteTeams', docId);
    if (!follow) {
      await deleteDoc(ref);
      return;
    }
    const name = String(team.name || 'Club').slice(0, 100) || 'Club';
    await setDoc(ref, {
      name,
      shortName: String(team.shortName || name).slice(0, 60) || 'Club',
      logo: String(team.logo || '').slice(0, 500),
      leagueId: String(team.leagueId || 'esp.1').slice(0, 40) || 'esp.1',
      rfefClub: !!team.isRfef,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  },

  async setFavoritePlayer(uid, player, follow) {
    if (!uid) return;
    const docId = sanitizeId(player.id);
    const ref = doc(db, 'users', uid, 'favoritePlayers', docId);
    if (!follow) {
      await deleteDoc(ref);
      return;
    }
    await setDoc(ref, {
      name: String(player.name || 'Jugador').slice(0, 100) || 'Jugador',
      detail: String(player.detail || '').slice(0, 120),
      leagueId: String(player.leagueId || 'esp.1').slice(0, 40) || 'esp.1',
      photoUrl: String(player.photoUrl || '').slice(0, 600),
      rfefPlayer: !!player.isRfef,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  },

  async setSavedNews(uid, article, save) {
    if (!uid) return;
    const docId = sanitizeId(article.id);
    const ref = doc(db, 'users', uid, 'savedNews', docId);
    if (!save) {
      await deleteDoc(ref);
      return;
    }
    await setDoc(ref, {
      title: String(article.title || 'Noticia').slice(0, 300) || 'Noticia',
      description: String(article.description || '').slice(0, 1500),
      dateIso: String(article.dateIso || '').slice(0, 60),
      imageUrl: String(article.imageUrl || '').slice(0, 600),
      articleUrl: String(article.articleUrl || '').slice(0, 600),
      byline: String(article.byline || '').slice(0, 120),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  },

  async setYouthClub(uid, name, categoryTitle, follow) {
    if (!uid) return;
    const docId = sanitizeId(name);
    const ref = doc(db, 'users', uid, 'youthClubs', docId);
    if (!follow) {
      await deleteDoc(ref);
      return;
    }
    await setDoc(ref, {
      name: String(name || 'Club Base').slice(0, 120) || 'Club Base',
      categoryTitle: String(categoryTitle || 'RFCyLF').slice(0, 120) || 'RFCyLF',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  },

  async saveLineup(uid, lineup) {
    if (!uid) return;
    const docId = sanitizeId(lineup.cloudDocId || `lineup_${Date.now()}`);
    const ref = doc(db, 'users', uid, 'lineups', docId);
    const playerMaps = (lineup.players || []).slice(0, 25).map((p) => ({
      id: String(p.id || ''),
      label: String(p.label || ''),
      number: String(p.number || ''),
      xFraction: Number(p.xFraction ?? 0.5),
      yFraction: Number(p.yFraction ?? 0.5)
    }));
    await setDoc(ref, {
      name: String(lineup.name || 'Pizarra táctica').slice(0, 100) || 'Pizarra táctica',
      formation: String(lineup.formation || '4-3-3').slice(0, 20) || '4-3-3',
      side: String(lineup.side || 'Local').slice(0, 30) || 'Local',
      teamName: String(lineup.teamName || '').slice(0, 100),
      players: playerMaps,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  },

  async deleteLineup(uid, id) {
    if (!uid) return;
    const docId = sanitizeId(id);
    await deleteDoc(doc(db, 'users', uid, 'lineups', docId));
  },

  async addRumour(uid, rumour) {
    if (!uid) return;
    const docId = `rumour_${Date.now()}`;
    const statusName = ['CONFIRMED', 'RUMOUR', 'SCOUTING'].includes(rumour.status)
      ? rumour.status
      : 'RUMOUR';
    await setDoc(doc(db, 'users', uid, 'rumours', docId), {
      title: String(rumour.title || '').trim().slice(0, 200),
      description: String(rumour.description || '').trim().slice(0, 1500),
      statusName,
      source: 'Comunidad FGFootBall',
      dateIso: String(rumour.dateIso || new Date().toISOString()).slice(0, 60),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  },

  async deleteRumour(uid, id) {
    if (!uid) return;
    const docId = sanitizeId(String(id || '').replace(/^cloud-/, ''));
    await deleteDoc(doc(db, 'users', uid, 'rumours', docId));
  }
};

window.FF.Cloud = Cloud;
window.dispatchEvent(new CustomEvent('fg-firebase-ready', { detail: Cloud }));
