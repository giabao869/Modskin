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

test("Unauthenticated user cannot read or write saved_mods or settings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("saved_mods").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("saved_mods").doc("mod_1").set({
      userId: ALICE_UID,
      title: "Allain Vtk",
      category: "SKIN_CO_BAN",
      downloadUrl: "https://www.mediafire.com/file/bpa9w3oai26gseo/file",
      fileName: "[adr] 30-11 Allain Vtk dạng thần.zip",
      downloaded: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("prefs").get()
  );
});

test("Owner can create, update, list, and delete saved_mods with Kotlin-mirrored payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const modsRef = aliceDb.collection("users").doc(ALICE_UID).collection("saved_mods");

  await assertSucceeds(
    modsRef.doc("mod_allain").set({
      userId: ALICE_UID,
      title: "Allain Vtk dạng thần",
      category: "SKIN_CO_BAN",
      downloadUrl: "https://www.mediafire.com/file/bpa9w3oai26gseo/file",
      fileName: "[adr] 30-11 Allain Vtk dạng thần.zip",
      note: "Mod skin LQ",
      downloaded: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(modsRef.get());

  await assertSucceeds(
    modsRef.doc("mod_allain").update({
      downloaded: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost fields and @DocumentId `id` key
  await assertFails(
    modsRef.doc("mod_ghost").set({
      id: "mod_ghost",
      userId: ALICE_UID,
      title: "Invalid",
      category: "SKIN_CO_BAN",
      downloadUrl: "https://example.com/a.zip",
      fileName: "a.zip",
      downloaded: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject tampering with createdAt on update
  await assertFails(
    modsRef.doc("mod_allain").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    modsRef.doc("mod_future").set({
      userId: ALICE_UID,
      title: "Future",
      category: "SKIN_CO_BAN",
      downloadUrl: "https://example.com/a.zip",
      fileName: "a.zip",
      downloaded: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(modsRef.doc("mod_allain").delete());
});

test("Cross-user access to saved_mods and settings is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const bobDb = context.firestore();
    await bobDb.collection("users").doc(BOB_UID).collection("saved_mods").doc("bob_mod").set({
      userId: BOB_UID,
      title: "Bob Mod",
      category: "GOI_SKIN",
      downloadUrl: "https://example.com/bob.zip",
      fileName: "bob.zip",
      downloaded: true,
      createdAt: new Date(Date.now() - 10000),
      updatedAt: new Date(Date.now() - 10000),
    });
    await bobDb.collection("users").doc(BOB_UID).collection("settings").doc("prefs").set({
      userId: BOB_UID,
      notifyOnComplete: true,
      autoResolveDirectLink: true,
      createdAt: new Date(Date.now() - 10000),
      updatedAt: new Date(Date.now() - 10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("saved_mods").doc("bob_mod").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("saved_mods").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("settings").doc("prefs").get()
  );
});

test("Owner can create and update settings document", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const prefsDoc = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("prefs");

  await assertSucceeds(
    prefsDoc.set({
      userId: ALICE_UID,
      notifyOnComplete: true,
      autoResolveDirectLink: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    prefsDoc.update({
      notifyOnComplete: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
