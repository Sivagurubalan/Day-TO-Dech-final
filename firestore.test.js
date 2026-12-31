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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

test("unauthenticated reads and writes are denied", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("notes").doc("n1").set({
    category: "focus",
    body: "test",
    createdAt: new Date(Date.now() - 1000),
  }));
});

test("owner can create, read, and update profile and notes; cross-user denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set({
    displayName: "Alice",
    themeMode: "dark",
    quietHoursEnabled: false,
    vaultLocked: true,
    createdAt: now,
    updatedAt: now,
  }));
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).update({
    themeMode: "light",
    updatedAt: new Date(Date.now() - 500),
  }));
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ themeMode: "dark" }));

  // Future timestamp rejected
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("notes").doc("bad_ts").set({
    category: "focus",
    body: "Future note",
    createdAt: new Date(Date.now() + 60000),
  }));

  // Shadow field rejected
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("notes").doc("shadow").set({
    category: "focus",
    body: "Shadow note",
    isAdmin: true,
    createdAt: now,
  }));

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("notes").doc("n1").set({
    category: "focus",
    body: "Protected morning plan",
    createdAt: now,
  }));
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("notes").get());
});

test("emails and alerts allow valid creates and partial updates only", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("emails").doc("m1").set({
    sender: "billing@citypower.example",
    subject: "Electricity bill due tomorrow",
    snippet: "Due tomorrow at 5pm",
    body: "Full body here",
    categoryKey: "finance",
    verdict: "authentic",
    priority: "High",
    trustScore: 91,
    importanceScore: 90,
    important: true,
    read: false,
    spamSignals: [],
    urgentSignals: ["Deadline: tomorrow"],
    createdAt: now,
  }));
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("emails").doc("m1").update({
    read: true,
    updatedAt: new Date(Date.now() - 500),
  }));
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("emails").doc("m1").update({
    sender: "spoofed@evil.xyz",
  }));
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("emails").doc("m1").get());

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("events").doc("e1").set({
    title: "Evening vitamins",
    category: "health",
    tier: "critical",
    escalationLevel: 0,
    firedAt: now,
    createdAt: now,
  }));
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("events").doc("e1").update({
    choice: "done",
    resolvedAt: new Date(Date.now() - 500),
    updatedAt: new Date(Date.now() - 500),
  }));
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("events").doc("e1").update({
    escalationLevel: 99,
  }));
});

test("15 email categories and optional location/automation fields validate strictly", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set({
    displayName: "Alice",
    themeMode: "dark",
    quietHoursEnabled: false,
    vaultLocked: true,
    country: "India",
    postalCode: "600001",
    createdAt: now,
    updatedAt: now,
  }));

  const categories = [
    "important", "urgent", "work", "personal", "education", "finance",
    "bills", "shopping", "shipping", "travel", "promotions", "social",
    "newsletters", "technology", "jobs", "government", "security",
    "subscriptions", "events", "receipts", "spam", "needs_review", "other",
  ];
  for (let i = 0; i < categories.length; i++) {
    await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("emails").doc(`cat_${i}`).set({
      sender: "sender@example.com",
      subject: `Test ${categories[i]}`,
      snippet: "Snippet",
      body: "Body content",
      categoryKey: categories[i],
      secondaryCategories: i % 2 === 0 ? ["important"] : [],
      verdict: categories[i] === "spam" ? "fake_spam" : "authentic",
      priority: i % 3 === 0 ? "Critical" : "Normal",
      priorityLevel: i % 3 === 0 ? "critical" : "normal",
      trustScore: 80,
      importanceScore: 60,
      confidence: 88,
      important: categories[i] === "important",
      read: false,
      needsReply: i % 2 === 0,
      replyReason: i % 2 === 0 ? "Sender requested confirmation" : null,
      suggestedReply: i % 2 === 0 ? "Thanks, confirmed!" : null,
      gmailLabelApplied: true,
      externalMessageId: `msg_${i}`,
      threadId: `thr_${i}`,
      recipients: "alice@gmail.com",
      cc: "",
      gmailLabels: ["INBOX"],
      attachmentNames: ["invoice.pdf"],
      accountEmail: "alice@gmail.com",
      gmailUrl: `https://mail.google.com/mail/u/0/#all/thr_${i}`,
      spamSignals: [],
      urgentSignals: [],
      createdAt: now,
    }));
  }

  // Invalid category must be rejected
  await assertFails(alice.collection("users").doc(ALICE_UID).collection("emails").doc("bad_cat").set({
    sender: "sender@example.com",
    subject: "Bad category",
    snippet: "Snippet",
    body: "Body",
    categoryKey: "not_a_real_category",
    verdict: "authentic",
    priority: "Low",
    trustScore: 80,
    importanceScore: 20,
    important: false,
    read: false,
    spamSignals: [],
    urgentSignals: [],
    createdAt: now,
  }));

  // Partial category correction + priority override + Gmail label status update succeeds
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("emails").doc("cat_0").update({
    categoryKey: "bills",
    priorityLevel: "high",
    priority: "High",
    needsReply: true,
    gmailLabelApplied: true,
    updatedAt: new Date(Date.now() - 500),
  }));
});

