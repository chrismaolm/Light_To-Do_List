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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTask(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "整理设计规范",
    category: "WORK",
    priority: "HIGH",
    completed: false,
    starred: false,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write tasks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set(validTask(ALICE_UID))
  );
});

test("Owner can create, read, list, toggle, edit, and delete valid tasks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tasksRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks");

  // Create without optional fields (mirrors Kotlin filterValues { it != null })
  await assertSucceeds(tasksRef.doc("task_1").set(validTask(ALICE_UID)));

  // Create with optional notes and dueDateMillis
  await assertSucceeds(
    tasksRef.doc("task_2").set(
      validTask(ALICE_UID, {
        notes: "同步确认毛玻璃弹窗动画与触觉反馈",
        dueDateMillis: Date.now() + 86400000,
      })
    )
  );

  // List matching Kotlin repository observation query
  await assertSucceeds(tasksRef.get());

  // Toggle completed partial update
  await assertSucceeds(
    tasksRef.doc("task_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Toggle starred partial update
  await assertSucceeds(
    tasksRef.doc("task_1").update({
      starred: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Full edit preserving createdAt & userId
  await assertSucceeds(
    tasksRef.doc("task_1").update({
      title: "整理设计规范 v2",
      notes: "已完成评审",
      category: "PERSONAL",
      priority: "MEDIUM",
      completed: false,
      starred: false,
      dueDateMillis: Date.now() + 172800000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete own task
  await assertSucceeds(tasksRef.doc("task_2").delete());
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("tasks")
      .doc("bob_task")
      .set(validTask(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobTasks = aliceDb.collection("users").doc(BOB_UID).collection("tasks");

  await assertFails(bobTasks.get());
  await assertFails(bobTasks.doc("bob_task").get());
  await assertFails(bobTasks.doc("bob_task").update({ completed: true, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobTasks.doc("bob_task").delete());
  await assertFails(bobTasks.doc("spoofed").set(validTask(BOB_UID)));
});

test("Invalid payloads, ghost fields, future timestamps, and immutable mutations are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tasksRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks");

  // Extra @DocumentId 'id' field rejected
  await assertFails(tasksRef.doc("bad_id_field").set(validTask(ALICE_UID, { id: "bad_id_field" })));

  // Ghost field rejected
  await assertFails(tasksRef.doc("ghost").set(validTask(ALICE_UID, { isAdmin: true })));

  // Spoofed userId rejected
  await assertFails(tasksRef.doc("spoof_uid").set(validTask(BOB_UID)));

  // Invalid enum rejected
  await assertFails(tasksRef.doc("bad_cat").set(validTask(ALICE_UID, { category: "UNKNOWN" })));
  await assertFails(tasksRef.doc("bad_prio").set(validTask(ALICE_UID, { priority: "URGENT" })));

  // Oversized title rejected
  await assertFails(tasksRef.doc("long_title").set(validTask(ALICE_UID, { title: "a".repeat(121) })));

  // Empty title rejected
  await assertFails(tasksRef.doc("empty_title").set(validTask(ALICE_UID, { title: "" })));

  // Explicit null optional field rejected (Kotlin strips nulls before writing)
  await assertFails(tasksRef.doc("null_notes").set(validTask(ALICE_UID, { notes: null })));

  // Future timestamp rejected
  await assertFails(
    tasksRef.doc("future_ts").set(validTask(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Seed valid task and test immutable createdAt update failure
  await assertSucceeds(tasksRef.doc("task_immut").set(validTask(ALICE_UID)));
  await assertFails(
    tasksRef.doc("task_immut").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    tasksRef.doc("task_immut").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
