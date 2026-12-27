const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid_01";
const BOB = "bob_uid_02";
const CAROL = "carol_uid_03";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast() {
  return new Date(Date.now() - 2000);
}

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write profiles, friendships, arenas, or voice", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE).get());
  await assertFails(unauth.collection("public_profiles").get());
  await assertFails(unauth.collection("friendships").get());
  await assertFails(unauth.collection("arenas").doc("royal_palace").get());
  await assertFails(unauth.collection("voice_sessions").get());
});

test("Owner can create and update private user doc; cross-user read/write blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      playerCode: "DG-A1B2",
      username: "QueenAlice",
      selectedSkinId: "golden_royal",
      selectedArenaId: "royal_palace",
      bestScore: 0,
      totalScore: 0,
      crownsWon: 0,
      matchesPlayed: 0,
      eliminations: 0,
      achievements: [],
      blockedUserIds: [],
      allowFriendRequests: true,
      allowVoiceFromFriends: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      selectedSkinId: "diamond",
      bestScore: 1200,
      updatedAt: nowPast(),
    })
  );

  // Cross-user read/write forbidden
  await assertFails(bobDb.collection("users").doc(ALICE).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE).update({ bestScore: 999999, updatedAt: nowPast() })
  );

  // Ghost field & future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({ isAdmin: true, updatedAt: nowPast() })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      bestScore: 1500,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Friendship workflow: requester sends PENDING, only recipient accepts, outsider blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL).firestore();
  const fid = `${ALICE}_${BOB}`;
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("friendships").doc(fid).set({
      memberUids: [ALICE, BOB],
      requesterId: ALICE,
      recipientId: BOB,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Requester cannot self-accept
  await assertFails(
    aliceDb.collection("friendships").doc(fid).update({
      status: "ACCEPTED",
      updatedAt: nowPast(),
    })
  );

  // Filtered query succeeds; unfiltered query fails
  await assertSucceeds(
    bobDb.collection("friendships").where("memberUids", "array-contains", BOB).get()
  );
  await assertFails(carolDb.collection("friendships").get());
  await assertFails(carolDb.collection("friendships").doc(fid).get());

  // Recipient accepts
  await assertSucceeds(
    bobDb.collection("friendships").doc(fid).update({
      status: "ACCEPTED",
      updatedAt: nowPast(),
    })
  );
});

test("Arena players: owner controls own snake state; filtered online query works", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("arenas").doc("royal_palace").set({
      worldId: "royal_palace",
      title: "Royal Golden Palace",
      crownScore: 0,
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("arenas").doc("royal_palace").collection("players").doc(ALICE).set({
      userId: ALICE,
      playerCode: "DG-A1B2",
      username: "QueenAlice",
      skinId: "golden_royal",
      score: 420,
      length: 14,
      posX: 12.5,
      posZ: -4.2,
      heading: 1.2,
      alive: true,
      voiceReady: true,
      crown: true,
      online: true,
      lastHeartbeatAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    bobDb
      .collection("arenas")
      .doc("royal_palace")
      .collection("players")
      .where("online", "==", true)
      .get()
  );

  // Bob cannot hijack Alice's snake
  await assertFails(
    bobDb
      .collection("arenas")
      .doc("royal_palace")
      .collection("players")
      .doc(ALICE)
      .update({ score: 0, alive: false, updatedAt: nowPast() })
  );
});

test("Voice sessions: explicit member isolation & terminal ENDED lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("voice_sessions").doc("vs_1").set({
      memberUids: [ALICE, BOB],
      hostId: ALICE,
      roomType: "PRIVATE",
      roomTitle: "Royal Voice",
      status: "RINGING",
      acceptedUids: [ALICE],
      mutedUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Carol cannot snoop
  await assertFails(carolDb.collection("voice_sessions").doc("vs_1").get());
  await assertFails(carolDb.collection("voice_sessions").get());

  // Bob accepts and adds ICE candidate
  await assertSucceeds(
    bobDb.collection("voice_sessions").doc("vs_1").update({
      status: "ACTIVE",
      acceptedUids: [ALICE, BOB],
      updatedAt: nowPast(),
    })
  );

  await assertSucceeds(
    bobDb.collection("voice_sessions").doc("vs_1").collection("candidates").doc("c1").set({
      memberUids: [ALICE, BOB],
      senderId: BOB,
      candidate: "candidate:1 1 udp 2122260223 192.0.2.1 54321 typ host",
      sdpMid: "audio",
      sdpMLineIndex: 0,
      createdAt: nowPast(),
    })
  );

  // Ending call locks terminal state
  await assertSucceeds(
    aliceDb.collection("voice_sessions").doc("vs_1").update({
      status: "ENDED",
      updatedAt: nowPast(),
    })
  );

  await assertFails(
    bobDb.collection("voice_sessions").doc("vs_1").update({
      status: "ACTIVE",
      updatedAt: nowPast(),
    })
  );
});

test("Notifications & Reports enforce sender/reporter integrity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();

  // Alice sends Bob a friend request notification
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB).collection("notifications").doc("n1").set({
      recipientId: BOB,
      senderId: ALICE,
      senderName: "QueenAlice",
      type: "FRIEND_REQUEST",
      message: "wants to join your royal circle",
      read: false,
      createdAt: nowPast(),
    })
  );

  // Alice cannot read Bob's inbox
  await assertFails(aliceDb.collection("users").doc(BOB).collection("notifications").get());
  // Bob reads and marks read
  await assertSucceeds(
    bobDb.collection("users").doc(BOB).collection("notifications").doc("n1").update({
      read: true,
    })
  );

  // Alice files safety report against Bob
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep1").set({
      reporterId: ALICE,
      reportedUserId: BOB,
      reason: "VOICE_ABUSE",
      details: "Disruptive audio",
      status: "OPEN",
      createdAt: nowPast(),
    })
  );

  // Bob cannot read Alice's report
  await assertFails(bobDb.collection("reports").doc("rep1").get());
});
