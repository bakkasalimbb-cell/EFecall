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
const ADMIN_EMAIL = "tv0664788@gmail.com";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("countries").where("enabled", "==", true).get());
  await assertFails(unauth.collection("servers").where("active", "==", true).get());
  await assertFails(unauth.collection("chats").where("participantUids", "array-contains", ALICE_UID).get());
});

test("User profile creation, update, and PII / block-flag isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates her own profile (unblocked)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Oman",
      email: "alice@example.com",
      phoneNumber: "91234567",
      countryCode: "+968",
      countryName: "Oman",
      phoneVerified: true,
      about: "Available on EFecall",
      blocked: false,
      active: true,
      selectedServerId: "srv_muscat_free",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice cannot create a profile with blocked=true or ghost field `id`
  await assertFails(
    aliceDb.collection("users").doc("alice_bad").set({
      id: "alice_bad",
      userId: ALICE_UID,
      displayName: "Bad",
      countryCode: "+968",
      countryName: "Oman",
      phoneVerified: false,
      blocked: false,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice can update her own about & phoneNumber
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      about: "Updated status",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice CANNOT unblock or block herself
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      blocked: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob CANNOT read or update Alice's profile (PII isolation)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: now }));
});

test("Admin Panel: bootstrapped verified email can list users, block/unblock, manage countries & free servers", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_1", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const realAdminDb = testEnv.authenticatedContext("admin_1", { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      countryCode: "+968",
      countryName: "Oman",
      phoneVerified: true,
      blocked: false,
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unverified email spoof fails
  await assertFails(spoofAdminDb.collection("users").get());
  await assertFails(
    spoofAdminDb.collection("servers").doc("srv_free_1").set({
      name: "Muscat Free #1",
      region: "Oman",
      host: "free1.efecall.net",
      port: 5060,
      freeServer: true,
      active: true,
      latencyMs: 18,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Real verified admin succeeds
  await assertSucceeds(realAdminDb.collection("users").get());
  await assertSucceeds(
    realAdminDb.collection("users").doc(ALICE_UID).update({
      blocked: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin creates Country & Free Server
  await assertSucceeds(
    realAdminDb.collection("countries").doc("om").set({
      name: "Oman",
      dialCode: "+968",
      flagEmoji: "🇴🇲",
      enabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    realAdminDb.collection("servers").doc("srv_free_1").set({
      name: "Muscat Free #1",
      region: "Oman",
      host: "free1.efecall.net",
      port: 5060,
      freeServer: true,
      active: true,
      latencyMs: 18,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Regular user can query active servers and enabled countries with matching filter, not unfiltered
  await assertSucceeds(aliceDb.collection("countries").where("enabled", "==", true).get());
  await assertSucceeds(aliceDb.collection("servers").where("active", "==", true).get());
  await assertFails(aliceDb.collection("servers").get());
  await assertFails(aliceDb.collection("countries").get());
});

test("Contacts, Calls, Chats, and Messages isolation and schema parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Contacts & Calls under users/{uid}
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("contacts").doc("c1").set({
      userId: ALICE_UID,
      name: "Tariq",
      countryCode: "+968",
      phoneNumber: "92223333",
      favorite: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("contacts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("contacts").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("calls").doc("call1").set({
      userId: ALICE_UID,
      peerName: "Tariq",
      peerPhone: "+968 92223333",
      callType: "VIDEO",
      direction: "OUTGOING",
      durationSec: 45,
      serverName: "Muscat Free #1",
      freeCall: true,
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("calls").get());

  // Chat & Messages
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").set({
      participantUids: [ALICE_UID],
      peerName: "Tariq",
      peerPhone: "+968 92223333",
      lastMessage: "Salam!",
      lastMessageType: "TEXT",
      unreadCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("chats").get());
  await assertFails(bobDb.collection("chats").doc("chat_1").get());

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").collection("messages").doc("m1").set({
      chatId: "chat_1",
      senderId: ALICE_UID,
      participantUids: [ALICE_UID],
      messageType: "VOICE",
      text: "Voice message (0:08)",
      mediaName: "voice_note.m4a",
      mediaMeta: "0:08",
      durationSec: 8,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").collection("messages")
      .where("participantUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("chats").doc("chat_1").collection("messages").get());
});

test("Real-time call signals and phone directory security", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_789").firestore();
  const now = new Date(Date.now() - 2000);

  // Bob registers phone directory entry
  await assertSucceeds(
    bobDb.collection("phone_directory").doc("96891234567").set({
      ownerUid: BOB_UID,
      displayName: "Bob Muscat",
      phoneDisplay: "+968 91234567",
      updatedAt: now,
    })
  );

  // Alice can look up specific phone doc, cannot list entire directory
  await assertSucceeds(aliceDb.collection("phone_directory").doc("96891234567").get());
  await assertFails(aliceDb.collection("phone_directory").get());

  // Alice sends real-time call signal to Bob
  await assertSucceeds(
    aliceDb.collection("call_signals").doc("sig_1").set({
      callerUid: ALICE_UID,
      callerName: "Alice",
      callerPhone: "+968 99887766",
      calleeUid: BOB_UID,
      calleePhone: "+968 91234567",
      callType: "VIDEO",
      serverName: "Muscat Free VoIP #1",
      freeCall: true,
      status: "RINGING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob listens to incoming ringing calls
  await assertSucceeds(
    bobDb.collection("call_signals")
      .where("calleeUid", "==", BOB_UID)
      .where("status", "==", "RINGING")
      .get()
  );

  // Bob answers call
  await assertSucceeds(
    bobDb.collection("call_signals").doc("sig_1").update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Unrelated Charlie cannot read or tamper with the call signal
  await assertFails(charlieDb.collection("call_signals").doc("sig_1").get());
  await assertFails(
    charlieDb.collection("call_signals").doc("sig_1").update({
      status: "DECLINED",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

