const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_100";
const BOB_UID = "bob_uid_200";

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

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated users cannot read or write any Sonora collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("liked_tracks").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("playlists").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Intruder",
      eqPreset: "FLAT",
      totalListeningSeconds: 0,
      tracksPlayedCount: 0,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("UserProfile: owner create, partial updates, and strict rejection of ghost fields and cross-user access", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Listener",
      preferredGenre: "Tudo",
      eqPreset: "FLAT",
      eqBands: [0, 0, 0, 0, 0],
      bassBoostStrength: 0,
      playbackSpeed: 1.0,
      totalListeningSeconds: 0,
      tracksPlayedCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Sync audio preferences across devices
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      eqPreset: "BASS_BOOST",
      eqBands: [500, 350, 0, 100, 150],
      bassBoostStrength: 700,
      playbackSpeed: 1.25,
      updatedAt: pastDate(1000),
    })
  );

  // Update profile preferences
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Studio",
      preferredGenre: "Lo-Fi",
      updatedAt: pastDate(750),
    })
  );

  // Update listening stats
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      totalListeningSeconds: 245,
      tracksPlayedCount: 2,
      updatedAt: pastDate(500),
    })
  );

  // Shadow update with ghost field must fail
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      eqPreset: "VOCAL",
      eqBands: [-150, 100, 450, 350, 100],
      bassBoostStrength: 150,
      playbackSpeed: 1.0,
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp must fail
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Future",
      preferredGenre: "Rock",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user read/write must fail
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      displayName: "Bob Hijack",
      preferredGenre: "Rock",
      updatedAt: pastDate(500),
    })
  );
  // Root /users list must be denied
  await assertFails(alice.collection("users").get());
});

test("LikedTracks: owner CRUD succeeds and rejects @DocumentId id key or cross-user access", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("liked_tracks").doc("audius_D7Ky5").set({
      userId: ALICE_UID,
      trackId: "audius_D7Ky5",
      title: "Midnight Neon",
      artist: "Luna Wave",
      album: "Night Sessions",
      artworkUrl: "https://example.com/art.jpg",
      audioUrl: "https://api.audius.co/v1/tracks/D7Ky5/stream?app_name=Sonora",
      durationMs: 215000,
      sourceType: "AUDIUS",
      genre: "Electronic",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("liked_tracks").get()
  );

  // Reject redundant `id` key in payload
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("liked_tracks").doc("audius_X99").set({
      id: "audius_X99",
      userId: ALICE_UID,
      trackId: "audius_X99",
      title: "Bad Payload",
      artist: "Artist",
      album: "",
      artworkUrl: "",
      audioUrl: "https://example.com/a.mp3",
      durationMs: 1000,
      sourceType: "AUDIUS",
      genre: "Pop",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user list & delete must fail
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("liked_tracks").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("liked_tracks").doc("audius_D7Ky5").delete());
});

test("Playlists & PlaylistTracks: parent existence check, track add/list/delete, and isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(8000);

  // Adding track to non-existent playlist must fail
  await assertFails(
    alice.collection("users").doc(ALICE_UID)
      .collection("playlists").doc("missing_pl")
      .collection("tracks").doc("track_1").set({
        userId: ALICE_UID,
        playlistId: "missing_pl",
        trackId: "audius_1",
        title: "Orphan Track",
        artist: "Someone",
        album: "",
        artworkUrl: "",
        audioUrl: "https://example.com/1.mp3",
        durationMs: 180000,
        sourceType: "AUDIUS",
        genre: "Lo-Fi",
        position: 0,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Create playlist
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_chill").set({
      userId: ALICE_UID,
      name: "Late Night Focus",
      description: "Deep ambient and lo-fi beats",
      coverUrl: "",
      trackCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Add track to existing playlist
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID)
      .collection("playlists").doc("pl_chill")
      .collection("tracks").doc("audius_1").set({
        userId: ALICE_UID,
        playlistId: "pl_chill",
        trackId: "audius_1",
        title: "Rainy Glass",
        artist: "Velvet Echo",
        album: "Nocturne",
        artworkUrl: "https://example.com/cover.jpg",
        audioUrl: "https://example.com/stream.mp3",
        durationMs: 194000,
        sourceType: "AUDIUS",
        genre: "Lo-Fi",
        position: 0,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Update playlist trackCount & coverUrl
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_chill").update({
      trackCount: 1,
      coverUrl: "https://example.com/cover.jpg",
      updatedAt: pastDate(1000),
    })
  );

  // List tracks in playlist
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_chill").collection("tracks").get()
  );

  // Cross-user access denied
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_chill").collection("tracks").get()
  );
});

test("History: owner create, update playedAt, list, and cross-user denial", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("history").doc("podcast_ep1").set({
      userId: ALICE_UID,
      trackId: "podcast_ep1",
      title: "Episódio 1: O Futuro do Áudio",
      artist: "Podcast Sonora",
      artworkUrl: "https://example.com/pod.jpg",
      audioUrl: "https://example.com/ep1.mp3",
      durationMs: 1800000,
      sourceType: "PODCAST",
      genre: "Technology",
      playedAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("history").doc("podcast_ep1").update({
      playedAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("history").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("history").get());
});

test("PublicTracks: public filtered read allowed, unfiltered list denied, signed-in creator CRUD and strict validation", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  const validTrack = {
    publisherId: ALICE_UID,
    publisherName: "Alice Creator",
    title: "Sol Nascente",
    artistName: "MC Alice",
    album: "Verão 2026",
    genre: "Hip-Hop",
    description: "Faixa independente lançada no Spotycraft",
    audioUrl: "https://cdn.example.com/tracks/sol-nascente.mp3",
    coverUrl: "https://cdn.example.com/covers/sol-nascente.jpg",
    durationMs: 204000,
    visibility: "public",
    playsCount: 0,
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated create must fail
  await assertFails(unauth.collection("public_tracks").doc("pub_track_1").set(validTrack));

  // Unfiltered list must fail
  await assertFails(unauth.collection("public_tracks").get());

  // Invalid audio URL (content:// or non-http) must fail
  await assertFails(
    alice.collection("public_tracks").doc("pub_track_bad_url").set({
      ...validTrack,
      audioUrl: "content://media/external/audio/123",
    })
  );

  // Ghost field must fail
  await assertFails(
    alice.collection("public_tracks").doc("pub_track_ghost").set({
      ...validTrack,
      featuredAdmin: true,
    })
  );

  // Impersonating another publisherId must fail
  await assertFails(
    bob.collection("public_tracks").doc("pub_track_spoof").set(validTrack)
  );

  // Valid authenticated publish succeeds
  await assertSucceeds(alice.collection("public_tracks").doc("pub_track_1").set(validTrack));

  // Any user (including unauthenticated) can read single public track & list with visibility == "public"
  await assertSucceeds(unauth.collection("public_tracks").doc("pub_track_1").get());
  await assertSucceeds(
    unauth.collection("public_tracks").where("visibility", "==", "public").get()
  );

  // Owner can edit metadata
  await assertSucceeds(
    alice.collection("public_tracks").doc("pub_track_1").update({
      title: "Sol Nascente (Remix)",
      updatedAt: pastDate(1000),
    })
  );

  // Another signed-in user cannot hijack metadata or delete Alice's track
  await assertFails(
    bob.collection("public_tracks").doc("pub_track_1").update({
      title: "Hijacked",
      updatedAt: pastDate(800),
    })
  );
  await assertFails(bob.collection("public_tracks").doc("pub_track_1").delete());

  // Authenticated listener can increment playsCount by +1
  await assertSucceeds(
    bob.collection("public_tracks").doc("pub_track_1").update({
      playsCount: 1,
      updatedAt: pastDate(500),
    })
  );

  // Cannot jump playsCount by +5
  await assertFails(
    bob.collection("public_tracks").doc("pub_track_1").update({
      playsCount: 6,
      updatedAt: pastDate(400),
    })
  );

  // Owner can delete their own track
  await assertSucceeds(alice.collection("public_tracks").doc("pub_track_1").delete());
});

test("PublicPlaylists & Tracks: public read, owner publish/sync, and cross-user protection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  const validPlaylist = {
    ownerId: ALICE_UID,
    ownerName: "Alice DJ",
    name: "Night Drive Online",
    description: "Synthwave e beats noturnos",
    coverUrl: "https://cdn.example.com/covers/night-drive.jpg",
    genre: "Electronic",
    trackCount: 1,
    visibility: "public",
    likesCount: 0,
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated cannot create public playlist or list without filter
  await assertFails(unauth.collection("public_playlists").doc("pub_pl_1").set(validPlaylist));
  await assertFails(unauth.collection("public_playlists").get());

  // Bob cannot spoof Alice's ownerId
  await assertFails(bob.collection("public_playlists").doc("pub_pl_1").set(validPlaylist));

  // Alice creates public playlist
  await assertSucceeds(alice.collection("public_playlists").doc("pub_pl_1").set(validPlaylist));

  const validTrack = {
    ownerId: ALICE_UID,
    playlistId: "pub_pl_1",
    visibility: "public",
    trackId: "audius_777",
    title: "Neon Highway",
    artist: "Midnight Runner",
    album: "Horizon",
    artworkUrl: "https://cdn.example.com/covers/neon.jpg",
    audioUrl: "https://api.audius.co/v1/tracks/777/stream?app_name=Spotycraft",
    durationMs: 210000,
    sourceType: "AUDIUS",
    genre: "Electronic",
    position: 0,
    createdAt: now,
    updatedAt: now,
  };

  // Bob cannot inject tracks into Alice's public playlist
  await assertFails(
    bob.collection("public_playlists").doc("pub_pl_1").collection("tracks").doc("audius_777").set({
      ...validTrack,
      ownerId: BOB_UID,
    })
  );

  // Alice adds track to public playlist
  await assertSucceeds(
    alice.collection("public_playlists").doc("pub_pl_1").collection("tracks").doc("audius_777").set(validTrack)
  );

  // Anyone (including unauthenticated) can browse public playlists and tracks
  await assertSucceeds(
    unauth.collection("public_playlists").where("visibility", "==", "public").get()
  );
  await assertSucceeds(
    unauth.collection("public_playlists").doc("pub_pl_1").collection("tracks").where("visibility", "==", "public").get()
  );

  // Bob can like (+1) but cannot modify name or delete
  await assertSucceeds(
    bob.collection("public_playlists").doc("pub_pl_1").update({
      likesCount: 1,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bob.collection("public_playlists").doc("pub_pl_1").update({
      name: "Hijacked Playlist",
      updatedAt: pastDate(900),
    })
  );
  await assertFails(bob.collection("public_playlists").doc("pub_pl_1").delete());

  // Owner can delete track and playlist
  await assertSucceeds(
    alice.collection("public_playlists").doc("pub_pl_1").collection("tracks").doc("audius_777").delete()
  );
  await assertSucceeds(alice.collection("public_playlists").doc("pub_pl_1").delete());
});


