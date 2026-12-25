const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_rider_1";
const BOB_UID = "bob_rider_2";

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

function buildValidRide(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    title: "Morning Coastal Loop",
    rideType: "ROAD",
    rideDateEpochMs: Date.now() - 3600000,
    distanceKm: 42.5,
    durationMinutes: 85.0,
    avgSpeedKmh: 30.0,
    maxSpeedKmh: 54.2,
    elevationGainM: 480,
    caloriesBurned: 920,
    avgHeartRateBpm: 148,
    maxHeartRateBpm: 176,
    avgCadenceRpm: 88,
    avgPowerWatts: 215,
    effortRating: 7,
    weather: "SUNNY",
    surface: "PAVED",
    bikeName: "Carbon Aero Road",
    routeNotes: "Steady tailwind on the return leg.",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function buildValidGoals(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    weeklyDistanceGoalKm: 120.0,
    monthlyDistanceGoalKm: 500.0,
    weeklyElevationGoalM: 1500,
    weeklyRidesGoal: 4,
    useMetricUnits: true,
    riderWeightKg: 72.0,
    defaultBikeName: "Carbon Aero Road",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write rides or goals", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("rides").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("rides").doc("ride_1").set(buildValidRide(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("goals").doc("targets").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("goals").doc("targets").set(buildValidGoals(ALICE_UID))
  );
});

test("Owner can create, list, partially update, and delete rides", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ridesCol = aliceDb.collection("users").doc(ALICE_UID).collection("rides");

  // Full Kotlin-mirrored payload (no `id` field)
  await assertSucceeds(ridesCol.doc("ride_1").set(buildValidRide(ALICE_UID)));

  // Minimal required payload (optional fields omitted)
  const now = new Date(Date.now() - 2000);
  await assertSucceeds(
    ridesCol.doc("ride_minimal").set({
      userId: ALICE_UID,
      title: "Quick Commute",
      rideType: "COMMUTE",
      rideDateEpochMs: Date.now() - 100000,
      distanceKm: 8.2,
      durationMinutes: 24.5,
      avgSpeedKmh: 20.1,
      elevationGainM: 45,
      caloriesBurned: 210,
      effortRating: 4,
      weather: "CLOUDY",
      surface: "PAVED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // List query matching Kotlin repository (orderBy rideDateEpochMs desc)
  await assertSucceeds(ridesCol.orderBy("rideDateEpochMs", "desc").get());

  // Partial update of mutable fields (createdAt & userId preserved)
  await assertSucceeds(
    ridesCol.doc("ride_1").update({
      title: "Coastal Tempo Loop",
      distanceKm: 45.0,
      avgSpeedKmh: 31.8,
      effortRating: 8,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete ride
  await assertSucceeds(ridesCol.doc("ride_minimal").delete());
});

test("Rejects invalid ride payloads, ghost fields, immutable mutation, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ridesCol = aliceDb.collection("users").doc(ALICE_UID).collection("rides");

  // Ghost / @DocumentId field rejected
  await assertFails(
    ridesCol.doc("ride_ghost").set(buildValidRide(ALICE_UID, { id: "ride_ghost" }))
  );

  // Out-of-range effortRating
  await assertFails(
    ridesCol.doc("ride_bad_rpe").set(buildValidRide(ALICE_UID, { effortRating: 11 }))
  );

  // Invalid rideType enum casing
  await assertFails(
    ridesCol.doc("ride_bad_enum").set(buildValidRide(ALICE_UID, { rideType: "road" }))
  );

  // Zero distance rejected
  await assertFails(
    ridesCol.doc("ride_zero_dist").set(buildValidRide(ALICE_UID, { distanceKm: 0 }))
  );

  // Future timestamp rejected
  await assertFails(
    ridesCol.doc("ride_future").set(buildValidRide(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Immutable createdAt mutation rejected
  await assertSucceeds(ridesCol.doc("ride_ok").set(buildValidRide(ALICE_UID)));
  await assertFails(
    ridesCol.doc("ride_ok").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Spoofed userId rejected
  await assertFails(
    ridesCol.doc("ride_spoof").set(buildValidRide(BOB_UID))
  );
});

test("Cross-user isolation prevents Bob from reading or modifying Alice's rides and goals", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(ALICE_UID).collection("rides").doc("alice_ride").set(buildValidRide(ALICE_UID));
    await adminDb.collection("users").doc(ALICE_UID).collection("goals").doc("targets").set(buildValidGoals(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("rides").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("rides").doc("alice_ride").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("rides").doc("alice_ride").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("rides").doc("alice_ride").delete());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("goals").doc("targets").get());
});

test("Owner can manage goals/targets and non-canonical goalId is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const goalsCol = aliceDb.collection("users").doc(ALICE_UID).collection("goals");

  await assertSucceeds(goalsCol.doc("targets").set(buildValidGoals(ALICE_UID)));
  await assertSucceeds(goalsCol.doc("targets").get());
  await assertSucceeds(
    goalsCol.doc("targets").update({
      weeklyDistanceGoalKm: 160.0,
      useMetricUnits: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(goalsCol.doc("arbitrary").set(buildValidGoals(ALICE_UID)));
});

test("Unknown top-level collection is denied by catch-all rule", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("rides").get());
  await assertFails(aliceDb.collection("rides").doc("r1").set(buildValidRide(ALICE_UID)));
});
