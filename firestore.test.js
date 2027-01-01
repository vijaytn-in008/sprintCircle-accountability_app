const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const USER_A = "user_a_uid";
const USER_B = "user_b_uid";
const USER_C = "user_c_uid";
const CIRCLE_1 = "circle_ab";
const CIRCLE_2 = "circle_ac";
const INVITE_SINGLE = "AB34CD";
const INVITE_APPROVAL = "EF56GH";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTime = () => new Date(Date.now() - 5000);
const futureTime = (days = 7) => new Date(Date.now() + days * 24 * 60 * 60 * 1000);

function memberDoc(uid, role, overrides = {}) {
  const now = pastTime();
  return {
    uid,
    displayName: `Name_${uid}`,
    avatarColor: "#FF2E88",
    role,
    sharingConfigured: true,
    shareProgress: "ALL",
    shareProgressWith: [],
    shareReflections: "NONE",
    shareReflectionsWith: [],
    joinedAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function publishedSummary(ownerUid) {
  return {
    ownerUid,
    sprintId: "sprint_1",
    sprintTitle: "Dec 16 - Dec 31, 2026",
    startDate: "2026-12-16",
    endDate: "2026-12-31",
    habits: [
      { id: "h1", name: "Workout", type: "TO_PURSUE", identity: "Athlete", target: "1 hr", masked: false, order: 0 },
      { id: "h2", name: "Private habit", type: "TO_QUIT", identity: "", target: "", masked: true, order: 1 },
    ],
    overallRatePercent: 80,
    totalDone: 8,
    totalPossible: 10,
    activeHabitsCount: 2,
    currentStreak: 4,
    todayPercent: 100,
    todayDate: "2026-12-16",
    updatedAt: pastTime(),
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

test("Private user area: owner has full access; other users and unauth are completely blocked", async () => {
  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = pastTime();

  await assertSucceeds(
    dbA.collection("users").doc(USER_A).set({
      displayName: "A",
      avatarColor: "#FF2E88",
      onboardingCompleted: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).collection("sprints").doc("s1").set({
      title: "Dec 16 - Dec 31, 2026",
      startDate: "2026-12-16",
      endDate: "2026-12-31",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).collection("sprints").doc("s1").collection("habits").doc("h1").set({
      name: "Secret Habit",
      type: "TO_QUIT",
      identity: "",
      target: "",
      order: 0,
      archived: false,
      privacy: "PRIVATE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).collection("sprints").doc("s1").collection("days").doc("2026-12-16").set({
      date: "2026-12-16",
      doneHabitIds: ["h1"],
      freshness: 8,
      dayRating: 9,
      win: "Private win",
      updatedAt: now,
    })
  );

  // User B and unauthenticated cannot read ANY private doc of A
  await assertFails(dbB.collection("users").doc(USER_A).get());
  await assertFails(dbB.collection("users").doc(USER_A).collection("sprints").get());
  await assertFails(dbB.collection("users").doc(USER_A).collection("sprints").doc("s1").collection("habits").get());
  await assertFails(dbB.collection("users").doc(USER_A).collection("sprints").doc("s1").collection("days").get());
  await assertFails(unauth.collection("users").doc(USER_A).get());

  // Reserved screen time grants denied in v1
  await assertFails(dbA.collection("users").doc(USER_A).collection("screenTimeGrants").doc("g1").set({ status: "ok" }));
});

test("Acceptance #1: Single-use invite lets B join atomically, and cannot be reused by C", async () => {
  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const dbC = testEnv.authenticatedContext(USER_C).firestore();
  const now = pastTime();

  // A creates circle + own member record
  const createBatch = dbA.batch();
  createBatch.set(dbA.collection("circles").doc(CIRCLE_1), {
    name: "Crew One",
    ownerUid: USER_A,
    adminUids: [],
    memberUids: [USER_A],
    requireApproval: false,
    createdAt: now,
    updatedAt: now,
  });
  createBatch.set(dbA.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A), memberDoc(USER_A, "OWNER"));
  await assertSucceeds(createBatch.commit());

  // A creates single-use invite (maxUses = 1)
  await assertSucceeds(
    dbA.collection("invites").doc(INVITE_SINGLE).set({
      circleId: CIRCLE_1,
      circleName: "Crew One",
      createdBy: USER_A,
      expiresAt: futureTime(7),
      maxUses: 1,
      uses: 0,
      revoked: false,
      createdAt: now,
    })
  );

  // Invites are never listable, only direct get
  await assertFails(dbB.collection("invites").get());
  await assertSucceeds(dbB.collection("invites").doc(INVITE_SINGLE).get());

  // B joins atomically consuming the single-use invite
  const joinB = dbB.batch();
  joinB.update(dbB.collection("invites").doc(INVITE_SINGLE), { uses: 1 });
  joinB.update(dbB.collection("circles").doc(CIRCLE_1), {
    memberUids: [USER_A, USER_B],
    lastJoinCode: INVITE_SINGLE,
    updatedAt: pastTime(),
  });
  joinB.set(dbB.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B), memberDoc(USER_B, "MEMBER"));
  await assertSucceeds(joinB.commit());

  // C attempts to reuse the same single-use code -> REJECTED!
  const joinC = dbC.batch();
  joinC.update(dbC.collection("invites").doc(INVITE_SINGLE), { uses: 2 });
  joinC.update(dbC.collection("circles").doc(CIRCLE_1), {
    memberUids: [USER_A, USER_B, USER_C],
    lastJoinCode: INVITE_SINGLE,
    updatedAt: pastTime(),
  });
  joinC.set(dbC.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_C), memberDoc(USER_C, "MEMBER"));
  await assertFails(joinC.commit());
});

test("Acceptance #2 & #4: Mutual Progress and Mutual Reflections rules enforce bidirectional visibility", async () => {
  const now = pastTime();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("circles").doc(CIRCLE_1).set({
      name: "Mutual Circle",
      ownerUid: USER_A,
      adminUids: [],
      memberUids: [USER_A, USER_B],
      requireApproval: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A).set(
      memberDoc(USER_A, "OWNER", { shareProgress: "ALL", shareReflections: "NONE" })
    );
    await db.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B).set(
      memberDoc(USER_B, "MEMBER", { shareProgress: "ALL", shareReflections: "ALL" })
    );
  });

  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();

  // Both publish progress and reflections
  await assertSucceeds(dbA.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).set(publishedSummary(USER_A)));
  await assertSucceeds(
    dbA.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("days").doc("2026-12-16").set({
      ownerUid: USER_A,
      date: "2026-12-16",
      doneHabitIds: ["h1"],
      updatedAt: now,
    })
  );
  await assertSucceeds(
    dbA.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("reflections").doc("2026-12-16").set({
      ownerUid: USER_A,
      date: "2026-12-16",
      freshness: 8,
      dayRating: 9,
      win: "A's win",
      updatedAt: now,
    })
  );
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_B).set(publishedSummary(USER_B)));
  await assertSucceeds(
    dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_B).collection("reflections").doc("2026-12-16").set({
      ownerUid: USER_B,
      date: "2026-12-16",
      freshness: 7,
      dayRating: 8,
      win: "B's win",
      updatedAt: now,
    })
  );

  // Both share progress -> both can read each other's published progress & days!
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).get());
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("days").get());
  await assertSucceeds(dbA.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_B).get());

  // A has shareReflections = NONE -> NEITHER A nor B can read the other's reflections!
  await assertFails(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("reflections").get());
  await assertFails(dbA.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_B).collection("reflections").get());

  // A turns on reflections for SELECTED [USER_B] -> NOW both can read each other's reflections!
  await assertSucceeds(
    dbA.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A).update({
      shareReflections: "SELECTED",
      shareReflectionsWith: [USER_B],
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("reflections").get());
  await assertSucceeds(dbA.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_B).collection("reflections").get());

  // Now B stops sharing progress (shareProgress = NONE) -> B loses access to A AND A loses access to B!
  await assertSucceeds(
    dbB.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B).update({
      shareProgress: "NONE",
      updatedAt: pastTime(),
    })
  );
  await assertFails(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).get());
  await assertFails(dbA.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_B).get());
});

test("Acceptance #5 & #6: Cross-circle isolation (C1 vs C2) and instant revocation on removal", async () => {
  const now = pastTime();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    // Circle 1: A & B
    await db.collection("circles").doc(CIRCLE_1).set({
      name: "Circle AB", ownerUid: USER_A, adminUids: [], memberUids: [USER_A, USER_B],
      requireApproval: false, createdAt: now, updatedAt: now,
    });
    await db.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A).set(memberDoc(USER_A, "OWNER"));
    await db.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B).set(memberDoc(USER_B, "MEMBER"));
    await db.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).set(publishedSummary(USER_A));

    // Circle 2: A & C
    await db.collection("circles").doc(CIRCLE_2).set({
      name: "Circle AC", ownerUid: USER_A, adminUids: [], memberUids: [USER_A, USER_C],
      requireApproval: false, createdAt: now, updatedAt: now,
    });
    await db.collection("circles").doc(CIRCLE_2).collection("members").doc(USER_A).set(memberDoc(USER_A, "OWNER"));
    await db.collection("circles").doc(CIRCLE_2).collection("members").doc(USER_C).set(memberDoc(USER_C, "MEMBER"));
    await db.collection("circles").doc(CIRCLE_2).collection("published").doc(USER_A).set(publishedSummary(USER_A));
  });

  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const dbC = testEnv.authenticatedContext(USER_C).firestore();

  // B cannot read Circle 2; C cannot read Circle 1
  await assertFails(dbB.collection("circles").doc(CIRCLE_2).get());
  await assertFails(dbB.collection("circles").doc(CIRCLE_2).collection("published").doc(USER_A).get());
  await assertFails(dbC.collection("circles").doc(CIRCLE_1).get());
  await assertFails(dbC.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).get());

  // A removes B from Circle 1 -> B loses access immediately
  const removeBatch = dbA.batch();
  removeBatch.delete(dbA.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B));
  removeBatch.update(dbA.collection("circles").doc(CIRCLE_1), {
    memberUids: [USER_A],
    updatedAt: pastTime(),
  });
  await assertSucceeds(removeBatch.commit());

  await assertFails(dbB.collection("circles").doc(CIRCLE_1).get());
  await assertFails(dbB.collection("circles").doc(CIRCLE_1).collection("members").get());
  await assertFails(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).get());
});

test("Approval-required circle: non-member submits joinRequest, owner approves atomically", async () => {
  const now = pastTime();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("circles").doc(CIRCLE_1).set({
      name: "Gated Circle", ownerUid: USER_A, adminUids: [], memberUids: [USER_A],
      requireApproval: true, createdAt: now, updatedAt: now,
    });
    await db.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A).set(memberDoc(USER_A, "OWNER"));
    await db.collection("invites").doc(INVITE_APPROVAL).set({
      circleId: CIRCLE_1, circleName: "Gated Circle", createdBy: USER_A,
      expiresAt: futureTime(7), maxUses: 5, uses: 0, revoked: false, createdAt: now,
    });
  });

  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();

  // Direct join is blocked when requireApproval == true
  const directBatch = dbB.batch();
  directBatch.update(dbB.collection("invites").doc(INVITE_APPROVAL), { uses: 1 });
  directBatch.update(dbB.collection("circles").doc(CIRCLE_1), {
    memberUids: [USER_A, USER_B], lastJoinCode: INVITE_APPROVAL, updatedAt: pastTime(),
  });
  directBatch.set(dbB.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B), memberDoc(USER_B, "MEMBER"));
  await assertFails(directBatch.commit());

  // B submits a joinRequest
  await assertSucceeds(
    dbB.collection("circles").doc(CIRCLE_1).collection("joinRequests").doc(USER_B).set({
      uid: USER_B,
      displayName: "B",
      avatarColor: "#E6194B",
      inviteCode: INVITE_APPROVAL,
      createdAt: pastTime(),
    })
  );

  // A approves B atomically
  const approveBatch = dbA.batch();
  approveBatch.update(dbA.collection("invites").doc(INVITE_APPROVAL), { uses: 1 });
  approveBatch.update(dbA.collection("circles").doc(CIRCLE_1), {
    memberUids: [USER_A, USER_B],
    updatedAt: pastTime(),
  });
  approveBatch.set(dbA.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B), memberDoc(USER_B, "MEMBER"));
  approveBatch.delete(dbA.collection("circles").doc(CIRCLE_1).collection("joinRequests").doc(USER_B));
  await assertSucceeds(approveBatch.commit());

  // B is now a member
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).get());
});

test("Role hierarchy & invites: Admin can remove MEMBER and manage circle invites, but cannot remove OWNER or change settings; Owner can transfer ownership", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await admin.collection("circles").doc(CIRCLE_1).set({
      name: "Hierarchy Circle",
      ownerUid: USER_A,
      adminUids: [USER_B],
      memberUids: [USER_A, USER_B, USER_C],
      requireApproval: false,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    });
    await admin.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A).set(memberDoc(USER_A, "OWNER"));
    await admin.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B).set(memberDoc(USER_B, "ADMIN"));
    await admin.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_C).set(memberDoc(USER_C, "MEMBER"));
  });

  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const dbC = testEnv.authenticatedContext(USER_C).firestore();

  // Admin B creates an invite (both top-level and circle index)
  const inviteData = {
    circleId: CIRCLE_1,
    circleName: "Hierarchy Circle",
    createdBy: USER_B,
    expiresAt: futureTime(),
    maxUses: 3,
    uses: 0,
    revoked: false,
    createdAt: pastTime(),
  };
  await assertSucceeds(dbB.collection("invites").doc("ADM234").set(inviteData));
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("invites").doc("ADM234").set(inviteData));

  // Regular member C CANNOT list circle invites
  await assertFails(dbC.collection("circles").doc(CIRCLE_1).collection("invites").get());
  // Admin B CAN list circle invites and revoke
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("invites").get());
  await assertSucceeds(dbB.collection("invites").doc("ADM234").update({ revoked: true }));
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("invites").doc("ADM234").update({ revoked: true }));

  // Admin B CANNOT rename circle or delete Owner A
  await assertFails(dbB.collection("circles").doc(CIRCLE_1).update({ name: "Hijacked", updatedAt: pastTime() }));
  await assertFails(dbB.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A).delete());

  // Admin B CAN remove regular member C
  const removeCBatch = dbB.batch();
  removeCBatch.update(dbB.collection("circles").doc(CIRCLE_1), {
    memberUids: [USER_A, USER_B],
    updatedAt: pastTime(),
  });
  removeCBatch.delete(dbB.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_C));
  await assertSucceeds(removeCBatch.commit());

  // Owner A transfers ownership to B
  const transferBatch = dbA.batch();
  transferBatch.update(dbA.collection("circles").doc(CIRCLE_1), {
    ownerUid: USER_B,
    adminUids: [USER_A],
    updatedAt: pastTime(),
  });
  transferBatch.update(dbA.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B), {
    role: "OWNER",
    updatedAt: pastTime(),
  });
  transferBatch.update(dbA.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A), {
    role: "ADMIN",
    updatedAt: pastTime(),
  });
  await assertSucceeds(transferBatch.commit());

  // New Owner B can now rename the circle
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).update({ name: "B's Circle", updatedAt: pastTime() }));
});

test("Prompt 2: Shared circle to-do can be ticked by any member; Goals, Reviews, and Schedule enforce mutual sharing", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await admin.collection("circles").doc(CIRCLE_1).set({
      name: "Plan Circle",
      ownerUid: USER_A,
      adminUids: [],
      memberUids: [USER_A, USER_B],
      requireApproval: false,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    });
    await admin.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A).set({
      ...memberDoc(USER_A, "OWNER"),
      shareGoals: "ALL",
      shareGoalsWith: [],
      shareReviews: "ALL",
      shareReviewsWith: [],
      shareSchedule: "BUSY_ONLY",
      shareScheduleAudience: "ALL",
      shareScheduleWith: [],
    });
    await admin.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B).set({
      ...memberDoc(USER_B, "MEMBER"),
      shareGoals: "NONE",
      shareGoalsWith: [],
      shareReviews: "NONE",
      shareReviewsWith: [],
      shareSchedule: "NONE",
      shareScheduleAudience: "NONE",
      shareScheduleWith: [],
    });
  });

  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const dbC = testEnv.authenticatedContext(USER_C).firestore();

  // Private to-do stays private to A
  await assertSucceeds(dbA.collection("users").doc(USER_A).collection("todos").doc("t1").set({
    title: "Private errand", done: false, createdAt: pastTime(), updatedAt: pastTime(),
  }));
  await assertFails(dbB.collection("users").doc(USER_A).collection("todos").doc("t1").get());

  // Shared circle to-do created by A, ticked by B, blocked for non-member C
  const circleTodoRef = dbA.collection("circles").doc(CIRCLE_1).collection("todos").doc("ct1");
  await assertSucceeds(circleTodoRef.set({
    title: "Book court", createdBy: USER_A, done: false, updatedBy: USER_A, createdAt: pastTime(), updatedAt: pastTime(),
  }));
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("todos").doc("ct1").update({
    done: true, updatedBy: USER_B, updatedAt: pastTime(),
  }));
  await assertFails(dbC.collection("circles").doc(CIRCLE_1).collection("todos").doc("ct1").get());

  // A publishes a goal, review, and busy-only schedule block
  await assertSucceeds(dbA.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("goals").doc("g1").set({
    ownerUid: USER_A, title: "Run 20km", periodType: "WEEKLY", periodKey: "2026-W51", progress: 50, updatedAt: pastTime(),
  }));
  await assertSucceeds(dbA.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("schedule").doc("ev1").set({
    ownerUid: USER_A, title: "Busy", date: "2026-12-16", startMinute: 540, endMinute: 600, notes: "", busyOnly: true, updatedAt: pastTime(),
  }));

  // B cannot read A's goals or schedule yet (not mutual)
  await assertFails(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("goals").doc("g1").get());
  await assertFails(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("schedule").doc("ev1").get());

  // Once B also shares goals & schedule, mutual reads succeed!
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B).update({
    shareGoals: "ALL", shareSchedule: "FULL", shareScheduleAudience: "ALL", updatedAt: pastTime(),
  }));
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("goals").doc("g1").get());
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("schedule").doc("ev1").get());
});

test("Prompt 3: Screen time requires explicit owner consent; TOTAL_ONLY blocks topApps; revoke hides immediately; outsiders blocked", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await admin.collection("circles").doc(CIRCLE_1).set({
      name: "Focus Circle",
      ownerUid: USER_A,
      adminUids: [],
      memberUids: [USER_A, USER_B],
      requireApproval: false,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    });
    await admin.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A).set(memberDoc(USER_A, "OWNER"));
    await admin.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B).set(memberDoc(USER_B, "MEMBER"));
  });

  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const dbC = testEnv.authenticatedContext(USER_C).firestore();

  // A publishes daily screenTime total & topApps
  await assertSucceeds(dbA.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("screenTime").doc("2026-12-16").set({
    ownerUid: USER_A, date: "2026-12-16", totalMinutes: 145, updatedAt: pastTime(),
  }));
  await assertSucceeds(dbA.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("screenTimeApps").doc("2026-12-16").set({
    ownerUid: USER_A, date: "2026-12-16", topApps: [{ appName: "YouTube", packageName: "com.google.android.youtube", minutes: 60 }], updatedAt: pastTime(),
  }));

  // Outsider C CANNOT request A's screen time in CIRCLE_1
  await assertFails(dbC.collection("circles").doc(CIRCLE_1).collection("screenTimeGrants").doc(`${USER_A}__${USER_C}`).set({
    ownerUid: USER_A, viewerUid: USER_C, requesterUid: USER_C, ownerName: "A", viewerName: "C",
    status: "PENDING", level: "TOTAL_ONLY", createdAt: pastTime(), updatedAt: pastTime(),
  }));

  // B cannot read A's screen time without an ACCEPTED grant
  await assertFails(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("screenTime").doc("2026-12-16").get());

  // B sends a PENDING request to A
  const grantId = `${USER_A}__${USER_B}`;
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("screenTimeGrants").doc(grantId).set({
    ownerUid: USER_A, viewerUid: USER_B, requesterUid: USER_B, ownerName: "A", viewerName: "B",
    status: "PENDING", level: "TOTAL_ONLY", createdAt: pastTime(), updatedAt: pastTime(),
  }));

  // B CANNOT self-accept the grant!
  await assertFails(dbB.collection("circles").doc(CIRCLE_1).collection("screenTimeGrants").doc(grantId).update({
    status: "ACCEPTED", updatedAt: pastTime(),
  }));

  // Owner A accepts at TOTAL_ONLY level
  await assertSucceeds(dbA.collection("circles").doc(CIRCLE_1).collection("screenTimeGrants").doc(grantId).update({
    status: "ACCEPTED", level: "TOTAL_ONLY", updatedAt: pastTime(),
  }));

  // B CAN read total screenTime, but is BLOCKED from screenTimeApps!
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("screenTime").doc("2026-12-16").get());
  await assertFails(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("screenTimeApps").doc("2026-12-16").get());

  // Owner A upgrades B to TOTAL_AND_APPS -> B can now read topApps
  await assertSucceeds(dbA.collection("circles").doc(CIRCLE_1).collection("screenTimeGrants").doc(grantId).update({
    level: "TOTAL_AND_APPS", updatedAt: pastTime(),
  }));
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("screenTimeApps").doc("2026-12-16").get());

  // Owner A pauses/revokes -> B is immediately blocked from both
  await assertSucceeds(dbA.collection("circles").doc(CIRCLE_1).collection("screenTimeGrants").doc(grantId).update({
    status: "REVOKED", updatedAt: pastTime(),
  }));
  await assertFails(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("screenTime").doc("2026-12-16").get());
  await assertFails(dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("screenTimeApps").doc("2026-12-16").get());
});

test("Prompt 4: Cheers are allowed ONLY on days the cheerer can see", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await admin.collection("circles").doc(CIRCLE_1).set({
      name: "Cheer Circle",
      ownerUid: USER_A,
      adminUids: [],
      memberUids: [USER_A, USER_B],
      requireApproval: false,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    });
    await admin.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A).set(memberDoc(USER_A, "OWNER", { shareProgress: "ALL" }));
    await admin.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B).set(memberDoc(USER_B, "MEMBER", { shareProgress: "NONE" }));
  });

  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const cheerRef = dbB.collection("circles").doc(CIRCLE_1)
    .collection("published").doc(USER_A)
    .collection("days").doc("2026-12-16")
    .collection("cheers").doc(USER_B);

  // B cannot cheer A's day while B isn't sharing progress with A
  await assertFails(cheerRef.set({
    ownerUid: USER_A, date: "2026-12-16", cheererUid: USER_B, cheererName: "B", emoji: "🔥", updatedAt: pastTime(),
  }));

  // Once B shares progress with A, B can cheer A's day!
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B).update({
    shareProgress: "ALL", updatedAt: pastTime(),
  }));
  await assertSucceeds(cheerRef.set({
    ownerUid: USER_A, date: "2026-12-16", cheererUid: USER_B, cheererName: "B", emoji: "🔥", updatedAt: pastTime(),
  }));
});

test("Circle Default Sprint: only admin/owner can set defaultSprint; sharedLocked habits cannot be switched away from SHARED", async () => {
  const now = pastTime();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await admin.collection("circles").doc(CIRCLE_1).set({
      name: "Default Sprint Circle",
      ownerUid: USER_A,
      adminUids: [USER_B],
      memberUids: [USER_A, USER_B, USER_C],
      requireApproval: false,
      createdAt: now,
      updatedAt: now,
    });
    await admin.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A).set(memberDoc(USER_A, "OWNER"));
    await admin.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B).set(memberDoc(USER_B, "ADMIN"));
    await admin.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_C).set(memberDoc(USER_C, "MEMBER"));
  });

  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const dbC = testEnv.authenticatedContext(USER_C).firestore();

  const settingsRefB = dbB.collection("circles").doc(CIRCLE_1).collection("settings").doc("defaultSprint");
  const settingsRefC = dbC.collection("circles").doc(CIRCLE_1).collection("settings").doc("defaultSprint");

  // Regular member C CANNOT write defaultSprint
  await assertFails(
    settingsRefC.set({
      title: "Unauthorized Sprint",
      sprintType: "14-Day Sprint",
      durationDays: 14,
      habits: [{ name: "Run", type: "TO_PURSUE", identity: "", target: "5km" }],
      updatedBy: USER_C,
      updatedAt: pastTime(),
    })
  );

  // Admin B CAN set defaultSprint
  await assertSucceeds(
    settingsRefB.set({
      title: "Morning Reset",
      sprintType: "14-Day Sprint",
      durationDays: 14,
      habits: [{ name: "Morning Walk", type: "TO_PURSUE", identity: "Mover", target: "30m" }],
      updatedBy: USER_B,
      updatedAt: pastTime(),
    })
  );

  // Member C CAN read defaultSprint
  await assertSucceeds(settingsRefC.get());

  // Member C creates personal sprint + sharedLocked habit from circle default
  const sprintRefC = dbC.collection("users").doc(USER_C).collection("sprints").doc("cs1");
  await assertSucceeds(
    sprintRefC.set({
      title: "Morning Reset",
      startDate: "2026-12-18",
      endDate: "2026-12-31",
      createdAt: now,
      updatedAt: now,
    })
  );

  const lockedHabitRef = sprintRefC.collection("habits").doc("lh1");
  // Cannot create a sharedLocked habit with PRIVATE privacy
  await assertFails(
    sprintRefC.collection("habits").doc("bad_lh").set({
      name: "Morning Walk",
      type: "TO_PURSUE",
      identity: "Mover",
      target: "30m",
      order: 0,
      archived: false,
      privacy: "PRIVATE",
      sharedLocked: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    lockedHabitRef.set({
      name: "Morning Walk",
      type: "TO_PURSUE",
      identity: "Mover",
      target: "30m",
      order: 0,
      archived: false,
      privacy: "SHARED",
      sharedLocked: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member C CAN edit the habit's name & target while keeping privacy SHARED
  await assertSucceeds(
    lockedHabitRef.update({
      name: "Morning Brisk Walk",
      target: "45m",
      privacy: "SHARED",
      updatedAt: pastTime(),
    })
  );

  // Member C CANNOT switch sharedLocked habit to MASKED or PRIVATE
  await assertFails(
    lockedHabitRef.update({
      privacy: "PRIVATE",
      updatedAt: pastTime(),
    })
  );
  await assertFails(
    lockedHabitRef.update({
      privacy: "MASKED",
      updatedAt: pastTime(),
    })
  );

  // Member C CAN delete their own sprint
  await assertSucceeds(sprintRefC.delete());
});

test("Zero-Knowledge E2EE: vault backup owner-only, keyEnvelopes same-circle only, and encrypted enc payloads accepted", async () => {
  const now = pastTime();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await admin.collection("users").doc(USER_A).set({
      displayName: "A",
      avatarColor: "#FF2E88",
      onboardingCompleted: true,
      e2eePublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE_TEST_KEY_A",
      createdAt: now,
      updatedAt: now,
    });
    await admin.collection("circles").doc(CIRCLE_1).set({
      name: "Encrypted Circle",
      ownerUid: USER_A,
      adminUids: [],
      memberUids: [USER_A, USER_B],
      requireApproval: false,
      createdAt: now,
      updatedAt: now,
    });
    await admin.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A).set(
      memberDoc(USER_A, "OWNER", { e2eePublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE_TEST_KEY_A" })
    );
    await admin.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B).set(
      memberDoc(USER_B, "MEMBER", { e2eePublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE_TEST_KEY_B" })
    );
  });

  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const dbC = testEnv.authenticatedContext(USER_C).firestore();

  // 1. Owner A can save encrypted recovery vault backup; B is strictly blocked
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).collection("vault").doc("backup").set({
      cipher: "e2ee:v1:dGVzdGl2:Y2lwaGVydGV4dA==",
      salt: "c2FsdDEyMzQ1Njc4",
      iterations: 150000,
      kdf: "PBKDF2_HMAC_SHA256",
      updatedAt: pastTime(),
    })
  );
  await assertFails(dbB.collection("users").doc(USER_A).collection("vault").doc("backup").get());
  await assertFails(
    dbB.collection("users").doc(USER_A).collection("vault").doc("backup").set({
      cipher: "evil", salt: "c2FsdDEyMzQ1Njc4", iterations: 150000, kdf: "PBKDF2_HMAC_SHA256", updatedAt: pastTime(),
    })
  );

  // 2. Owner A can seal a circle keyEnvelope for fellow member B, but NOT for non-member C; outsider C cannot read envelopes
  await assertSucceeds(
    dbA.collection("circles").doc(CIRCLE_1).collection("keyEnvelopes").doc(USER_B).set({
      recipientUid: USER_B,
      senderUid: USER_A,
      senderPublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE_TEST_KEY_A",
      encryptedCircleKey: "e2ee:v1:aXYxMjM0NTY=:ZW5jX2tleQ==",
      version: 1,
      updatedAt: pastTime(),
    })
  );
  await assertSucceeds(dbB.collection("circles").doc(CIRCLE_1).collection("keyEnvelopes").doc(USER_B).get());
  await assertFails(dbC.collection("circles").doc(CIRCLE_1).collection("keyEnvelopes").doc(USER_B).get());
  await assertFails(
    dbA.collection("circles").doc(CIRCLE_1).collection("keyEnvelopes").doc(USER_C).set({
      recipientUid: USER_C,
      senderUid: USER_A,
      senderPublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE_TEST_KEY_A",
      encryptedCircleKey: "e2ee:v1:aXY=:ZW5j",
      version: 1,
      updatedAt: pastTime(),
    })
  );

  // 2b. Rotating circle key envelope to version 2 succeeds; downgrading back to version 1 fails
  await assertSucceeds(
    dbA.collection("circles").doc(CIRCLE_1).collection("keyEnvelopes").doc(USER_B).set({
      recipientUid: USER_B,
      senderUid: USER_A,
      senderPublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE_TEST_KEY_A",
      encryptedCircleKey: "e2ee:v1:aXYxMjM0NTY=:cm90YXRlZF9rZXk=",
      version: 2,
      updatedAt: pastTime(),
    })
  );
  await assertFails(
    dbA.collection("circles").doc(CIRCLE_1).collection("keyEnvelopes").doc(USER_B).set({
      recipientUid: USER_B,
      senderUid: USER_A,
      senderPublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE_TEST_KEY_A",
      encryptedCircleKey: "e2ee:v1:aXYxMjM0NTY=:ZG93bmdyYWRl",
      version: 1,
      updatedAt: pastTime(),
    })
  );

  // 2c. Admin/Owner can delete a member's keyEnvelope upon removal; joinRequest accepts optional e2eePublicKey
  await assertSucceeds(
    dbA.collection("circles").doc(CIRCLE_1).collection("keyEnvelopes").doc(USER_B).delete()
  );
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("invites").doc("E2EE99").set({
      circleId: CIRCLE_1,
      circleName: "Encrypted Circle",
      createdBy: USER_A,
      expiresAt: futureTime(),
      maxUses: 10,
      uses: 0,
      revoked: false,
      createdAt: now,
    });
  });
  await assertSucceeds(
    dbC.collection("circles").doc(CIRCLE_1).collection("joinRequests").doc(USER_C).set({
      uid: USER_C,
      displayName: "Charlie",
      avatarColor: "#3B82F6",
      inviteCode: "E2EE99",
      e2eePublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE_TEST_KEY_C",
      createdAt: pastTime(),
    })
  );

  // 3. Encrypted personal habit & encrypted circle to-do & encrypted published summary are accepted
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).collection("sprints").doc("es1").set({
      title: "•", startDate: "1970-01-01", endDate: "1970-01-01",
      enc: "e2ee:v1:dGVzdA==:Y2lwaGVy", createdAt: now, updatedAt: now,
    })
  );
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).collection("sprints").doc("es1").collection("habits").doc("eh1").set({
      name: "•", type: "TO_PURSUE", identity: "", target: "", order: 0, archived: false, privacy: "PRIVATE",
      enc: "e2ee:v1:dGVzdA==:aGFiaXQ=", createdAt: now, updatedAt: now,
    })
  );
  await assertSucceeds(
    dbA.collection("circles").doc(CIRCLE_1).collection("todos").doc("et1").set({
      title: "•", createdBy: USER_A, done: false, updatedBy: USER_A,
      enc: "e2ee:v1:dGVzdA==:dG9kbw==", createdAt: pastTime(), updatedAt: pastTime(),
    })
  );
  await assertSucceeds(
    dbB.collection("circles").doc(CIRCLE_1).collection("todos").doc("et1").update({
      done: false, enc: "e2ee:v1:dGVzdDI=:dG9kbzI=", updatedBy: USER_B, updatedAt: pastTime(),
    })
  );
});

test("appConfig/androidUpdate: signed-in users can read; unauthenticated users and all client writes are denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("appConfig").doc("androidUpdate").set({
      latestVersionCode: 2,
      latestVersionName: "1.1",
      apkUrl: "https://github.com/example/sprintcircle/releases/download/v1.1/app-release.apk",
      releaseNotes: "Bug fixes and smoother circle invites.",
      forceUpdate: false,
      updatedAt: pastTime(),
    });
  });

  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(dbA.collection("appConfig").doc("androidUpdate").get());
  await assertFails(unauth.collection("appConfig").doc("androidUpdate").get());
  await assertFails(dbA.collection("appConfig").get());
  await assertFails(dbA.collection("appConfig").doc("otherDoc").get());
  await assertFails(
    dbA.collection("appConfig").doc("androidUpdate").set({
      latestVersionCode: 99,
      latestVersionName: "9.9",
      apkUrl: "https://evil.example/bad.apk",
    })
  );
  await assertFails(
    dbA.collection("appConfig").doc("androidUpdate").update({ latestVersionCode: 99 })
  );
  await assertFails(dbA.collection("appConfig").doc("androidUpdate").delete());
});

test("SELECTED habit privacy, view-only published/todos, and private partner interactions enforce rules", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = pastTime();
    await db.collection("circles").doc(CIRCLE_1).set({
      name: "Mutual Circle",
      ownerUid: USER_A,
      adminUids: [USER_A],
      memberUids: [USER_A, USER_B, USER_C],
      requireApproval: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A).set(
      memberDoc(USER_A, "OWNER", { shareTasks: "ALL", shareTasksWith: [] })
    );
    await db.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B).set(
      memberDoc(USER_B, "MEMBER", { shareTasks: "SELECTED", shareTasksWith: [USER_A] })
    );
    await db.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_C).set(
      memberDoc(USER_C, "MEMBER", { shareTasks: "NONE", shareTasksWith: [] })
    );
  });

  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const dbC = testEnv.authenticatedContext(USER_C).firestore();
  const now = pastTime();

  // 1. Personal habit with 'SELECTED' privacy is accepted
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).collection("sprints").doc("s1").collection("habits").doc("h_sel").set({
      name: "Study 1h",
      type: "TO_PURSUE",
      identity: "",
      target: "",
      order: 0,
      archived: false,
      privacy: "SELECTED",
      visibleToUids: [USER_B],
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. View-only published tasks: A writes, mutual partner B reads, B cannot edit/delete, C blocked
  await assertSucceeds(
    dbA.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("todos").doc("t1").set({
      ownerUid: USER_A,
      done: false,
      enc: "e2ee:v1:dGVzdA==:dG9kbw==",
      updatedAt: now,
    })
  );
  await assertSucceeds(
    dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("todos").doc("t1").get()
  );
  await assertFails(
    dbB.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("todos").doc("t1").update({
      done: true,
      updatedAt: now,
    })
  );
  await assertFails(
    dbC.collection("circles").doc(CIRCLE_1).collection("published").doc(USER_A).collection("todos").doc("t1").get()
  );

  // 3. Partner interactions: A sends to B; B reads and replies; C blocked; A cannot fake reply
  await assertSucceeds(
    dbA.collection("circles").doc(CIRCLE_1).collection("interactions").doc("int1").set({
      circleId: CIRCLE_1,
      senderUid: USER_A,
      recipientUid: USER_B,
      kind: "QUESTION",
      presetId: "q_how_going",
      status: "PENDING",
      enc: "e2ee:v1:dGVzdA==:cXVlc3Rpb24=",
      createdAt: now,
    })
  );
  await assertSucceeds(
    dbB.collection("circles").doc(CIRCLE_1).collection("interactions").doc("int1").get()
  );
  await assertFails(
    dbC.collection("circles").doc(CIRCLE_1).collection("interactions").doc("int1").get()
  );
  await assertFails(
    dbA.collection("circles").doc(CIRCLE_1).collection("interactions").doc("int1").update({
      status: "REPLIED",
      enc: "e2ee:v1:dGVzdA==:ZmFrZQ==",
      respondedAt: now,
    })
  );
  await assertSucceeds(
    dbB.collection("circles").doc(CIRCLE_1).collection("interactions").doc("int1").update({
      status: "REPLIED",
      enc: "e2ee:v1:dGVzdDI=:cmVwbHk=",
      respondedAt: now,
    })
  );
});

test("Phase 1 Identity: users/{uid}/identity/current is strictly owner-only", async () => {
  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const dbAnon = testEnv.unauthenticatedContext().firestore();
  const now = pastTime();

  const refA = dbA.collection("users").doc(USER_A).collection("identity").doc("current");
  await assertSucceeds(
    refA.set({
      enc: "e2ee:v1:dGVzdA==:aWRlbnRpdHk=",
      schemaVersion: 1,
      updatedAt: now,
    })
  );
  await assertSucceeds(refA.get());

  // Other user and unauthenticated denied
  await assertFails(dbB.collection("users").doc(USER_A).collection("identity").doc("current").get());
  await assertFails(
    dbB.collection("users").doc(USER_A).collection("identity").doc("current").set({
      enc: "e2ee:v1:dGVzdA==:ZmFrZQ==",
      schemaVersion: 1,
      updatedAt: now,
    })
  );
  await assertFails(dbB.collection("users").doc(USER_A).collection("identity").doc("current").delete());
  await assertFails(dbAnon.collection("users").doc(USER_A).collection("identity").doc("current").get());

  // Wrong doc ID denied on create/update
  await assertFails(
    dbA.collection("users").doc(USER_A).collection("identity").doc("other").set({
      enc: "e2ee:v1:dGVzdA==:aWRlbnRpdHk=",
      updatedAt: now,
    })
  );

  // Unexpected plaintext field denied
  await assertFails(
    refA.set({
      enc: "e2ee:v1:dGVzdA==:aWRlbnRpdHk=",
      currentStatement: "should not be plaintext",
      updatedAt: now,
    })
  );

  await assertSucceeds(refA.delete());
});

test("Phase 2: handles, PRIVATE un-listable, blocks, direct invites, circleDirectory, publicProfiles & reports", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = pastTime();
    await db.collection("circles").doc(CIRCLE_1).set({
      name: "Open Crew",
      ownerUid: USER_A,
      adminUids: [USER_A],
      memberUids: [USER_A],
      requireApproval: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A).set(
      memberDoc(USER_A, "OWNER")
    );
  });

  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const dbC = testEnv.authenticatedContext(USER_C).firestore();
  const now = pastTime();
  const exp7d = futureTime(7);

  // 1. Handle uniqueness & ownership; PRIVATE handle is never listable
  await assertSucceeds(
    dbA.collection("handles").doc("alice_dev").set({
      uid: USER_A, searchable: true, displayName: "Alice", avatarColor: "#FF2E88"
    })
  );
  await assertSucceeds(
    dbB.collection("handles").doc("bob_priv").set({
      uid: USER_B, searchable: false, displayName: "Bob", avatarColor: "#00B4D8"
    })
  );
  // B cannot overwrite A's handle
  await assertFails(
    dbB.collection("handles").doc("alice_dev").set({
      uid: USER_B, searchable: true, displayName: "Evil", avatarColor: "#000000"
    })
  );
  // PRIVATE handle is NOT discoverable even by exact lookup (only owner can read)
  await assertFails(dbC.collection("handles").doc("bob_priv").get());
  await assertSucceeds(dbB.collection("handles").doc("bob_priv").get());
  // PUBLIC handle IS readable by exact lookup
  await assertSucceeds(dbC.collection("handles").doc("alice_dev").get());
  // Listing only searchable==true succeeds; unfiltered list fails (PRIVATE never listable)
  await assertSucceeds(dbC.collection("handles").where("searchable", "==", true).get());
  await assertFails(dbC.collection("handles").get());

  // 2. Public profile: owner writes allowed fields; private fields rejected
  await assertSucceeds(
    dbA.collection("publicProfiles").doc(USER_A).set({
      handle: "alice_dev",
      displayName: "Alice",
      avatarColor: "#FF2E88",
      desiredStatement: "Consistent builder",
      updatedAt: now,
    })
  );
  await assertFails(
    dbA.collection("publicProfiles").doc(USER_A).set({
      displayName: "Alice",
      avatarColor: "#FF2E88",
      ifContinueText: "MUST NOT BE PUBLIC",
      updatedAt: now,
    })
  );
  await assertSucceeds(dbC.collection("publicProfiles").doc(USER_A).get());
  await assertFails(dbC.collection("publicProfiles").get());

  // 3. Block list prevents invite & public profile read
  await assertSucceeds(
    dbB.collection("users").doc(USER_B).collection("blocks").doc(USER_A).set({
      blockedUid: USER_A, blockedAt: now,
    })
  );
  await assertFails(
    dbA.collection("users").doc(USER_B).collection("circleInvites").doc(`${CIRCLE_1}_${USER_A}`).set({
      circleId: CIRCLE_1, circleName: "Open Crew", fromUid: USER_A, fromName: "Alice", toUid: USER_B, expiresAt: exp7d, createdAt: now
    })
  );
  // Unblocked user C can receive invite from owner A
  await assertSucceeds(
    dbA.collection("users").doc(USER_C).collection("circleInvites").doc(`${CIRCLE_1}_${USER_A}`).set({
      circleId: CIRCLE_1, circleName: "Open Crew", fromUid: USER_A, fromName: "Alice", toUid: USER_C, expiresAt: exp7d, createdAt: now
    })
  );
  // Non-admin C cannot send invite for CIRCLE_1
  await assertFails(
    dbC.collection("users").doc(USER_B).collection("circleInvites").doc(`${CIRCLE_1}_${USER_C}`).set({
      circleId: CIRCLE_1, circleName: "Open Crew", fromUid: USER_C, fromName: "Carl", toUid: USER_B, expiresAt: exp7d, createdAt: now
    })
  );
  // When A blocks C, C can no longer read A's public profile
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).collection("blocks").doc(USER_C).set({
      blockedUid: USER_C, blockedAt: now,
    })
  );
  await assertFails(dbC.collection("publicProfiles").doc(USER_A).get());

  // 4. circleDirectory rejects private fields; non-members cannot read OPEN circle data
  await assertSucceeds(
    dbA.collection("circleDirectory").doc(CIRCLE_1).set({
      name: "Open Crew", description: "Daily runners", categories: ["WORKOUT"],
      joinMode: "OPEN", memberCount: 1, createdAt: now, lastActiveAt: now,
    })
  );
  await assertFails(
    dbA.collection("circleDirectory").doc(CIRCLE_1).set({
      name: "Open Crew", description: "Leak", categories: ["WORKOUT"],
      joinMode: "OPEN", memberCount: 1, memberUids: [USER_A], createdAt: now, lastActiveAt: now,
    })
  );
  await assertSucceeds(dbB.collection("circleDirectory").get());
  await assertFails(dbB.collection("circles").doc(CIRCLE_1).get());

  // 5. Reports are create-only (unreadable by clients)
  await assertSucceeds(
    dbB.collection("reports").doc("rep_1").set({
      targetType: "CIRCLE", targetId: CIRCLE_1, reporterUid: USER_B, reason: "Spam", note: "test", createdAt: now
    })
  );
  await assertFails(dbB.collection("reports").doc("rep_1").get());
  await assertFails(dbA.collection("reports").get());

  // 6. Version skew: legacy v1.0.2 profile without accountVisibility/handle still writes cleanly
  await assertSucceeds(
    dbC.collection("users").doc(USER_C).set({
      displayName: "Legacy Carl", avatarColor: "#22C58B", onboardingCompleted: true, createdAt: now, updatedAt: now
    })
  );
});

test("Phase 3: circle chat messages, reactions, tombstones, impersonation, oversize & admin removal", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = pastTime();
    await db.collection("circles").doc(CIRCLE_1).set({
      name: "Chat Crew",
      ownerUid: USER_A,
      adminUids: [USER_A],
      memberUids: [USER_A, USER_B],
      requireApproval: false,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_A).set(
      memberDoc(USER_A, "OWNER")
    );
    await db.collection("circles").doc(CIRCLE_1).collection("members").doc(USER_B).set(
      memberDoc(USER_B, "MEMBER")
    );
  });

  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const dbC = testEnv.authenticatedContext(USER_C).firestore(); // non-member
  const now = pastTime();
  const exp30d = futureTime(30);

  const msgsA = dbA.collection("circles").doc(CIRCLE_1).collection("messages");
  const msgsB = dbB.collection("circles").doc(CIRCLE_1).collection("messages");
  const msgsC = dbC.collection("circles").doc(CIRCLE_1).collection("messages");

  const validMsg = (sender, overrides = {}) => ({
    circleId: CIRCLE_1,
    senderUid: sender,
    type: "TEXT",
    enc: "e2ee:v1:dGVzdA==:Y2hhdG1zZw==",
    replyToId: "",
    reactions: {},
    deleted: false,
    deletedByRole: "",
    createdAt: now,
    updatedAt: now,
    expireAt: exp30d,
    ...overrides,
  });

  // Member B sends valid message & updates chatState
  await assertSucceeds(msgsB.doc("msg_1").set(validMsg(USER_B)));
  await assertSucceeds(
    dbB.collection("circles").doc(CIRCLE_1).collection("chatState").doc("meta").set({
      lastMessageAt: now, lastSenderUid: USER_B, updatedAt: now,
    })
  );
  // Both members can read
  await assertSucceeds(msgsA.doc("msg_1").get());
  await assertSucceeds(msgsB.get());

  // Non-member C cannot read or write
  await assertFails(msgsC.doc("msg_1").get());
  await assertFails(msgsC.doc("msg_x").set(validMsg(USER_C)));
  await assertFails(dbC.collection("circles").doc(CIRCLE_1).collection("chatState").doc("meta").get());

  // Impersonation denied
  await assertFails(msgsB.doc("msg_imp").set(validMsg(USER_A)));

  // Oversize enc denied (> 6000 bytes)
  await assertFails(msgsB.doc("msg_big").set(validMsg(USER_B, { enc: "e2ee:v1:" + "a".repeat(6005) })));

  // Plaintext extra field denied
  await assertFails(msgsB.doc("msg_plain").set({ ...validMsg(USER_B), text: "hello" }));

  // Reactions: A reacts as A -> succeeds; A reacts as B -> fails; invalid emoji -> fails
  await assertSucceeds(
    msgsA.doc("msg_1").update({ reactions: { [USER_A]: "🔥" }, updatedAt: now })
  );
  await assertFails(
    msgsA.doc("msg_1").update({ reactions: { [USER_A]: "🔥", [USER_B]: "👏" }, updatedAt: now })
  );
  await assertFails(
    msgsB.doc("msg_1").update({ reactions: { [USER_A]: "🔥", [USER_B]: "💩" }, updatedAt: now })
  );

  // Editing another member's message content denied
  await assertFails(
    msgsA.doc("msg_1").update({ enc: "e2ee:v1:dGVzdA==:ZWRpdGVk", updatedAt: now })
  );

  // Non-admin B cannot tombstone A's message
  await assertSucceeds(msgsA.doc("msg_a").set(validMsg(USER_A)));
  await assertFails(
    msgsB.doc("msg_a").update({ deleted: true, deletedByRole: "ADMIN", enc: "", updatedAt: now })
  );

  // Sender B can tombstone own message
  await assertSucceeds(
    msgsB.doc("msg_1").update({ deleted: true, deletedByRole: "SENDER", enc: "", updatedAt: now })
  );

  // Owner A can tombstone B's message
  await assertSucceeds(msgsB.doc("msg_2").set(validMsg(USER_B)));
  await assertSucceeds(
    msgsA.doc("msg_2").update({ deleted: true, deletedByRole: "ADMIN", enc: "", updatedAt: now })
  );

  // Owner-only chatMeta index
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).collection("chatMeta").doc("index").set({
      lastReadAtMs: { [CIRCLE_1]: 1700000000000 },
      mutedCircleIds: [],
      notificationsEnabled: true,
      updatedAt: now,
    })
  );
  await assertFails(
    dbB.collection("users").doc(USER_A).collection("chatMeta").doc("index").get()
  );
});

test("Phase 4: private friends list, message requests & block enforcement", async () => {
  const dbA = testEnv.authenticatedContext(USER_A).firestore();
  const dbB = testEnv.authenticatedContext(USER_B).firestore();
  const dbC = testEnv.authenticatedContext(USER_C).firestore();
  const now = pastTime();

  // Friends list is strictly owner-only
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).collection("friends").doc(USER_B).set({
      friendUid: USER_B, displayName: "Bob", handle: "bob_pub", avatarColor: "#00B4D8", addedAt: now
    })
  );
  await assertFails(dbB.collection("users").doc(USER_A).collection("friends").doc(USER_B).get());

  // Message request from B to A works when unblocked
  await assertSucceeds(
    dbB.collection("users").doc(USER_A).collection("messageRequests").doc(USER_B).set({
      fromUid: USER_B, fromName: "Bob", fromHandle: "bob_pub", message: "Hi! Want to sprint together?", status: "PENDING", createdAt: now
    })
  );
  // Recipient A can accept
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).collection("messageRequests").doc(USER_B).update({ status: "ACCEPTED" })
  );
  // When A blocks C, C cannot send a message request to A
  await assertSucceeds(
    dbA.collection("users").doc(USER_A).collection("blocks").doc(USER_C).set({
      blockedUid: USER_C, blockedAt: now
    })
  );
  await assertFails(
    dbC.collection("users").doc(USER_A).collection("messageRequests").doc(USER_C).set({
      fromUid: USER_C, fromName: "Carl", fromHandle: "carl_pub", message: "Blocked", status: "PENDING", createdAt: now
    })
  );
});

