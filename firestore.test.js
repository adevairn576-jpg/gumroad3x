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

function sampleProduct(title) {
  return {
    title,
    recommendedPrice: 15.0,
    anchorPrice: 29.0,
    pricingTier: "Core System $15–$19",
    netPayoutDirect: 13.0,
    netPayoutDiscover: 10.5,
    pricingRationale: "Saves 4+ hours of manual workflow setup.",
    practicalGuide: "Step 1: Duplicate template...",
    actionChecklists: ["Duplicate workspace", "Configure triggers"],
    frameworks: "3-Step Execution Loop",
    templatesAndPrompts: "Act as a senior growth marketer...",
    salesTitle: "Launch-Ready Solopreneur OS",
    hook: "Stop wasting hours rebuilding client trackers.",
    bulletBenefits: ["Ready in 5 minutes", "Tested with 100+ freelancers"],
    whatsIncluded: ["Notion Dashboard", "AI Prompt Pack"],
    shortFaq: [{ question: "Do I need Notion Plus?", answer: "No, works on Free." }],
    gumroadTags: ["notion", "productivity", "solopreneur", "templates", "workflow"],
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

test("Unauthenticated user: cannot read or write batches", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const col = unauthDb.collection("users").doc(ALICE_UID).collection("batches");
  await assertFails(col.get());
  await assertFails(
    col.doc("batch_1").set({
      userId: ALICE_UID,
      date: "04/12/2026",
      niche: "Prompts e Fluxos de IA",
      focusKeyword: "Geral",
      products: [sampleProduct("Product 1")],
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: valid Kotlin create, list, partial update & delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("batches");
  const created = new Date(Date.now() - 10000);

  // Empty list query succeeds on user-scoped subcollection
  await assertSucceeds(col.get());

  // Valid create (matches Kotlin StudioRepository payload; NO @DocumentId `id` field)
  await assertSucceeds(
    col.doc("batch_1").set({
      userId: ALICE_UID,
      date: "04/12/2026",
      niche: "Templates Notion e Produtividade",
      focusKeyword: "CRM Freelancer",
      products: [
        sampleProduct("Product 1"),
        sampleProduct("Product 2"),
        sampleProduct("Product 3"),
      ],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Read & list succeed
  await assertSucceeds(col.doc("batch_1").get());
  await assertSucceeds(col.get());

  // Partial update on allowed fields succeeds
  await assertSucceeds(
    col.doc("batch_1").update({
      focusKeyword: "CRM Agency",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete succeeds
  await assertSucceeds(col.doc("batch_1").delete());
});

test("Security bounds: reject extra id field, tampered timestamps, ghost fields, and invalid products", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("batches");
  const created = new Date(Date.now() - 10000);

  // Reject extra @DocumentId `id` field inside body
  await assertFails(
    col.doc("batch_bad_id").set({
      id: "batch_bad_id",
      userId: ALICE_UID,
      date: "04/12/2026",
      niche: "Prompts e Fluxos de IA",
      focusKeyword: "Geral",
      products: [sampleProduct("P1")],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    col.doc("batch_future").set({
      userId: ALICE_UID,
      date: "04/12/2026",
      niche: "Prompts e Fluxos de IA",
      focusKeyword: "Geral",
      products: [sampleProduct("P1")],
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // Reject empty products array
  await assertFails(
    col.doc("batch_empty").set({
      userId: ALICE_UID,
      date: "04/12/2026",
      niche: "Prompts e Fluxos de IA",
      focusKeyword: "Geral",
      products: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject >3 products array
  await assertFails(
    col.doc("batch_4").set({
      userId: ALICE_UID,
      date: "04/12/2026",
      niche: "Prompts e Fluxos de IA",
      focusKeyword: "Geral",
      products: [
        sampleProduct("P1"),
        sampleProduct("P2"),
        sampleProduct("P3"),
        sampleProduct("P4"),
      ],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create valid doc to test update guards
  await assertSucceeds(
    col.doc("batch_valid").set({
      userId: ALICE_UID,
      date: "04/12/2026",
      niche: "Planilhas e Finanças",
      focusKeyword: "SaaS",
      products: [sampleProduct("P1")],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    col.doc("batch_valid").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field on update
  await assertFails(
    col.doc("batch_valid").update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Alice cannot read, list, create, update, or delete Bob's batches", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("batches")
      .doc("bob_batch")
      .set({
        userId: BOB_UID,
        date: "04/12/2026",
        niche: "Contratos e Sistemas Freelance",
        focusKeyword: "Geral",
        products: [sampleProduct("Bob Product")],
        createdAt: new Date(Date.now() - 10000),
        updatedAt: new Date(Date.now() - 10000),
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobCol = aliceDb.collection("users").doc(BOB_UID).collection("batches");

  await assertFails(bobCol.get());
  await assertFails(bobCol.doc("bob_batch").get());
  await assertFails(
    bobCol.doc("bob_batch").update({
      focusKeyword: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobCol.doc("bob_batch").delete());
  await assertFails(
    bobCol.doc("alice_in_bob").set({
      userId: ALICE_UID,
      date: "04/12/2026",
      niche: "Prompts e Fluxos de IA",
      focusKeyword: "Geral",
      products: [sampleProduct("Spoofed")],
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
