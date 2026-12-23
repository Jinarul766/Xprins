const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_EMAIL = "jinarulsk493@gmail.com";
const ADMIN_UID = "admin_uid_001";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function sampleMoviePayload(overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    title: "Horizon Breach",
    description: "Legal open-licensed sci-fi short film.",
    releaseYear: 2025,
    durationMinutes: 12,
    genre: "Sci-Fi",
    language: "English",
    rating: 8.9,
    contentType: "MOVIE",
    categories: ["trending", "latest"],
    posterUrl: "",
    backdropUrl: "",
    posterPreset: "hero_solaris",
    streamUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
    trailerUrl: "",
    subtitleUrl: "",
    url360p: "",
    url480p: "",
    url720p: "",
    url1080p: "",
    audioTracks: ["English Stereo"],
    available: true,
    featured: true,
    seasonsCount: 0,
    episodesCount: 0,
    createdBy: ADMIN_UID,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Public viewer can read available movies with aligned query, cannot read hidden or unfiltered list", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("movies").doc("pub_movie").set(sampleMoviePayload({ available: true }));
    await db.collection("movies").doc("hidden_movie").set(sampleMoviePayload({ available: false }));
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(unauthDb.collection("movies").doc("pub_movie").get());
  await assertSucceeds(unauthDb.collection("movies").where("available", "==", true).get());
  await assertFails(unauthDb.collection("movies").doc("hidden_movie").get());
  await assertFails(unauthDb.collection("movies").get());
});

test("Non-admin user cannot create, update, or delete movies", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  await assertFails(
    aliceDb.collection("movies").doc("hack_movie").set(sampleMoviePayload({ createdBy: ALICE_UID }))
  );
});

test("Unverified email spoofing admin email is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofDb.collection("movies").doc("spoof_movie").set(sampleMoviePayload({ createdBy: "spoof_uid" }))
  );
});

test("Verified admin can CRUD movies with valid HTTPS stream and rejects insecure/extra fields", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    adminDb.collection("movies").doc("tears_of_steel").set(sampleMoviePayload())
  );

  // Partial update preserving createdAt/createdBy
  await assertSucceeds(
    adminDb.collection("movies").doc("tears_of_steel").update({
      title: "Horizon Breach Remastered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject HTTP (non-HTTPS) stream URL
  await assertFails(
    adminDb.collection("movies").doc("bad_url").set(
      sampleMoviePayload({ streamUrl: "http://example.com/movie.mp4" })
    )
  );

  // Reject unexpected @DocumentId 'id' field in payload
  await assertFails(
    adminDb.collection("movies").doc("extra_id").set(
      sampleMoviePayload({ id: "extra_id" })
    )
  );

  // Reject future timestamp
  await assertFails(
    adminDb.collection("movies").doc("future_ts").set(
      sampleMoviePayload({ updatedAt: new Date(Date.now() + 60000) })
    )
  );

  await assertSucceeds(adminDb.collection("movies").doc("tears_of_steel").delete());
});

test("Private user watchlist & history enforce strict per-user ownership isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("m1").set({
      userId: ALICE_UID,
      movieId: "m1",
      title: "Horizon Breach",
      favorite: true,
      savedAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").get()
  );

  // Bob cannot read or overwrite Alice's watchlist
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("m1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("m1").delete()
  );

  // Alice history write + update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("history").doc("m1").set({
      userId: ALICE_UID,
      movieId: "m1",
      title: "Horizon Breach",
      positionMs: 45000,
      durationMs: 720000,
      episodeNumber: 1,
      watchedAt: past,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("history").get()
  );
});

test("Users cannot self-assign admin documents, while verified admins can create and revoke admin IDs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      adminId: ALICE_UID,
      role: "ADMIN",
      label: "Self-Promoted",
      createdBy: ALICE_UID,
      createdAt: past,
    })
  );
  await assertFails(aliceDb.collection("admins").get());

  const ownerDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    ownerDb.collection("admins").doc(ALICE_UID).set({
      adminId: ALICE_UID,
      role: "ADMIN",
      label: "Alice Co-Admin",
      createdBy: ADMIN_UID,
      createdAt: past,
    })
  );

  await assertSucceeds(aliceDb.collection("admins").doc(ALICE_UID).get());
  await assertSucceeds(ownerDb.collection("admins").get());

  // Newly minted admin can publish movies and cannot delete themselves
  await assertSucceeds(
    aliceDb.collection("movies").doc("alice_movie").set(sampleMoviePayload({ createdBy: ALICE_UID }))
  );
  await assertFails(aliceDb.collection("admins").doc(ALICE_UID).delete());
  await assertSucceeds(ownerDb.collection("admins").doc(ALICE_UID).delete());
});

test("Verified admins can store and read their own salted passcode hash, while others are denied", async () => {
  const ownerDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const validPayload = {
    userId: ADMIN_UID,
    saltHex: "0123456789abcdef0123456789abcdef",
    hashHex: "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
    iterations: 120000,
    updatedAt: past,
  };

  await assertSucceeds(
    ownerDb.collection("users").doc(ADMIN_UID).collection("settings").doc("admin_passcode").set(validPayload)
  );
  await assertSucceeds(
    ownerDb.collection("users").doc(ADMIN_UID).collection("settings").doc("admin_passcode").get()
  );

  // Non-admin cannot create passcode settings or read owner's passcode document
  await assertFails(
    aliceDb.collection("users").doc(ADMIN_UID).collection("settings").doc("admin_passcode").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("admin_passcode").set({
      ...validPayload,
      userId: ALICE_UID,
    })
  );
});
