const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write user profile or subcollections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("favoriteTeams").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      handle: "@hacker",
      defaultLeagueId: "esp.1",
      themeMode: "DARK",
      alertScope: "FAVORITES",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can create, partially update, and read user profile; spoofing or extra keys fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Carlos FG",
      handle: "@carlosfg",
      defaultLeagueId: "esp.1",
      themeMode: "DARK",
      alertScope: "FAVORITES",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "LIGHT",
      defaultLeagueId: "rfef.1",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Reject ghost field (shadow update)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Allow compact JPEG data-URI avatar up to 24576 chars
  const compactAvatar = "data:image/jpeg;base64," + "A".repeat(14000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      avatarUri: compactAvatar,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Reject oversized avatar (> 24576 chars)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      avatarUri: "data:image/jpeg;base64," + "A".repeat(25000),
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future tampered timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject creating another user's profile
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Spoof",
      handle: "@spoof",
      defaultLeagueId: "esp.1",
      themeMode: "DARK",
      alertScope: "FAVORITES",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const past = new Date(Date.now() - 5000);
    await db.collection("users").doc(ALICE_UID).collection("favoritePlayers").doc("194654").set({
      name: "Kylian Mbappé",
      detail: "Real Madrid",
      leagueId: "esp.1",
      photoUrl: "https://example.com/mbappe.png",
      rfefPlayer: false,
      createdAt: past,
      updatedAt: past,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favoritePlayers").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favoritePlayers").doc("194654").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favoritePlayers").doc("194654").delete());
});

test("Owner can CRUD favoriteTeams, favoritePlayers, savedNews, youthClubs, lineups, and rumours mirroring Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 4000);

  // Empty subcollection list must succeed (no existing() access in allow list)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("favoriteTeams").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("lineups").get());

  // Favorite team
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favoriteTeams").doc("rfef-team-86").set({
      name: "Real Madrid",
      shortName: "Real Madrid",
      logo: "https://a.espncdn.com/i/teamlogos/soccer/500/86.png",
      leagueId: "esp.1",
      rfefClub: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject `@DocumentId` id field leaking into document body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("favoriteTeams").doc("83").set({
      id: "83",
      name: "Barcelona",
      shortName: "Barcelona",
      logo: "",
      leagueId: "esp.1",
      rfefClub: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Favorite player
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favoritePlayers").doc("194654").set({
      name: "Kylian Mbappé",
      detail: "Real Madrid",
      leagueId: "esp.1",
      photoUrl: "https://www.thesportsdb.com/images/media/player/cutout/mbappe.png",
      rfefPlayer: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Saved news
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedNews").doc("news_123").set({
      title: "Mbappé firma un doblete",
      description: "Victoria en el Bernabéu",
      dateIso: "2026-11-26T18:00:00Z",
      imageUrl: "",
      articleUrl: "https://www.espn.com",
      byline: "ESPN",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Youth club
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("youthClubs").doc("club_valladolid").set({
      name: "Real Valladolid Cadete A",
      categoryTitle: "Cadete Regional · Valladolid",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Tactical lineup (native list of maps)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("lineups").doc("lineup_1").set({
      name: "4-3-3 Ofensivo",
      formation: "4-3-3",
      side: "Local",
      teamName: "Real Madrid",
      players: [
        { id: "p1", label: "Courtois", number: "1", xFraction: 0.5, yFraction: 0.9 },
        { id: "p2", label: "Mbappé", number: "9", xFraction: 0.5, yFraction: 0.15 },
      ],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Rumour
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rumours").doc("rumour_1").set({
      title: "Posible fichaje de invierno",
      description: "El club sigue a un lateral derecho",
      statusName: "RUMOUR",
      source: "Comunidad FGFootBall",
      dateIso: "2026-11-26T18:00:00Z",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Invalid enum in rumour must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rumours").doc("rumour_bad").set({
      title: "Bad status",
      description: "Desc",
      statusName: "INVALID_ENUM",
      source: "User",
      dateIso: "2026-11-26T18:00:00Z",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Deletes succeed for owner
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("favoriteTeams").doc("rfef-team-86").delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("lineups").doc("lineup_1").delete());
});
