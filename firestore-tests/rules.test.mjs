// Security rules tests for firestore.rules, run against the Firestore emulator:
//   firebase emulators:exec --only firestore --project demo-care "npm --prefix firestore-tests test"
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, test } from "node:test";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import { arrayUnion, deleteField, doc, getDoc, setDoc, updateDoc, collection, query, where, getDocs, deleteDoc } from "firebase/firestore";

const TARGET = "target-uid";
const OWNER = "owner-uid";
const NURSE = "nurse-uid";
const STRANGER = "stranger-uid";
const NOW = Date.now();

let env;

const target = () => env.authenticatedContext(TARGET, { firebase: { sign_in_provider: "anonymous" } }).firestore();
const user = (uid) => env.authenticatedContext(uid, { email: `${uid}@x.com`, firebase: { sign_in_provider: "password" } }).firestore();
const anon = () => env.unauthenticatedContext().firestore();

async function seed(extra = {}) {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, "devices", TARGET), {
      deviceId: TARGET,
      name: "جهاز",
      pairedMonitorIds: [OWNER, NURSE],
      ownerUserId: OWNER,
      memberEmails: { [OWNER]: "o@x.com", [NURSE]: "n@x.com" },
      memberExpiry: {},
      currentDb: 30,
      ...extra,
    });
    await setDoc(doc(db, `devices/${TARGET}/messages/m1`), { senderRole: "PATIENT", senderId: TARGET, text: "hi", timestamp: NOW });
    await setDoc(doc(db, "pairing_codes", "123456"), { deviceId: TARGET, expiresAt: NOW + 5 * 60 * 1000 });
    await setDoc(doc(db, "pairing_codes", "999999"), { deviceId: TARGET, expiresAt: NOW - 1000 });
  });
}

before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-care",
    firestore: { rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8") },
  });
});
after(async () => env.cleanup());
beforeEach(async () => {
  await env.clearFirestore();
  await seed();
});

describe("devices", () => {
  test("nobody unauthenticated can read or write", async () => {
    await assertFails(getDoc(doc(anon(), "devices", TARGET)));
    await assertFails(setDoc(doc(anon(), "devices", "x"), { a: 1 }));
  });

  test("a stranger cannot read a device", async () => {
    await assertFails(getDoc(doc(user(STRANGER), "devices", TARGET)));
  });

  test("the target and paired caregivers can read", async () => {
    await assertSucceeds(getDoc(doc(target(), "devices", TARGET)));
    await assertSucceeds(getDoc(doc(user(NURSE), "devices", TARGET)));
  });

  test("caregivers list only their devices", async () => {
    await assertSucceeds(getDocs(query(collection(user(NURSE), "devices"), where("pairedMonitorIds", "array-contains", NURSE))));
    await assertFails(getDocs(collection(user(NURSE), "devices")));
  });

  test("an expired caregiver cannot read the device or its messages", async () => {
    await env.clearFirestore();
    await seed({ memberExpiry: { [NURSE]: NOW - 1000 } });
    await assertFails(getDoc(doc(user(NURSE), "devices", TARGET)));
    await assertFails(getDoc(doc(user(NURSE), `devices/${TARGET}/messages/m1`)));
    await assertSucceeds(getDoc(doc(user(OWNER), `devices/${TARGET}/messages/m1`)));
  });

  test("a target cannot create its device with pre-seeded caregivers", async () => {
    await env.clearFirestore();
    await assertFails(setDoc(doc(target(), "devices", TARGET), { pairedMonitorIds: [STRANGER] }));
    await assertSucceeds(setDoc(doc(target(), "devices", TARGET), { pairedMonitorIds: [] }));
  });

  test("nobody can create another phone's device document", async () => {
    await assertFails(setDoc(doc(user(STRANGER), "devices", "someone-else"), { pairedMonitorIds: [] }));
  });

  test("a caregiver cannot add itself or others", async () => {
    await assertFails(updateDoc(doc(user(STRANGER), "devices", TARGET), { pairedMonitorIds: arrayUnion(STRANGER) }));
    await assertFails(updateDoc(doc(user(NURSE), "devices", TARGET), { pairedMonitorIds: arrayUnion(STRANGER) }));
  });

  test("a caregiver cannot fake telemetry", async () => {
    await assertFails(updateDoc(doc(user(NURSE), "devices", TARGET), { currentDb: 90 }));
    await assertFails(updateDoc(doc(user(NURSE), "devices", TARGET), { ownerUserId: NURSE }));
  });

  test("a caregiver can send a reminder card and resolve requests", async () => {
    await assertSucceeds(updateDoc(doc(user(NURSE), "devices", TARGET), { activeReminderCard: { title: "ماء" } }));
    await assertSucceeds(updateDoc(doc(user(NURSE), "devices", TARGET), { activeRequest: null }));
  });

  test("settings need the owner or the settings permission", async () => {
    await assertFails(updateDoc(doc(user(NURSE), "devices", TARGET), { soundThresholdDb: 50 }));
    await assertSucceeds(updateDoc(doc(user(OWNER), "devices", TARGET), { soundThresholdDb: 50 }));
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `devices/${TARGET}/team/${NURSE}`), { canChangeSettings: true });
    });
    await assertSucceeds(updateDoc(doc(user(NURSE), "devices", TARGET), { soundThresholdDb: 55 }));
  });

  test("a caregiver can remove only itself", async () => {
    await assertSucceeds(updateDoc(doc(user(NURSE), "devices", TARGET), {
      pairedMonitorIds: [OWNER],
      [`memberEmails.${NURSE}`]: deleteField(),
    }));
  });

  test("the owner can remove a caregiver but not add one", async () => {
    await assertSucceeds(updateDoc(doc(user(OWNER), "devices", TARGET), { pairedMonitorIds: [OWNER] }));
    await assertFails(updateDoc(doc(user(OWNER), "devices", TARGET), { pairedMonitorIds: [OWNER, STRANGER] }));
  });

  test("photo requests respect canTakeSnapshot", async () => {
    await assertSucceeds(updateDoc(doc(user(NURSE), "devices", TARGET), { snapshotRequestAt: NOW }));
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `devices/${TARGET}/team/${NURSE}`), { canTakeSnapshot: false });
    });
    await assertFails(updateDoc(doc(user(NURSE), "devices", TARGET), { snapshotRequestAt: NOW + 1 }));
  });
});

describe("pairing", () => {
  test("codes can be read by id but not listed", async () => {
    await assertSucceeds(getDoc(doc(user(STRANGER), "pairing_codes", "123456")));
    await assertFails(getDocs(collection(user(STRANGER), "pairing_codes")));
    // A target phone may read back its own codes (to check incoming requests), not others'.
    await assertSucceeds(getDoc(doc(target(), "pairing_codes", "123456")));
    const otherTarget = env.authenticatedContext("other-target", { firebase: { sign_in_provider: "anonymous" } }).firestore();
    await assertFails(getDoc(doc(otherTarget, "pairing_codes", "123456")));
  });

  test("a caregiver can request pairing with a valid code only", async () => {
    const db = user(STRANGER);
    await assertSucceeds(setDoc(doc(db, `devices/${TARGET}/pairRequests/${STRANGER}`), { monitorUid: STRANGER, code: "123456", email: "s@x.com" }));
    await assertFails(setDoc(doc(db, `devices/${TARGET}/pairRequests/${STRANGER}`), { monitorUid: STRANGER, code: "999999" }));
    await assertFails(setDoc(doc(db, `devices/${TARGET}/pairRequests/${STRANGER}`), { monitorUid: STRANGER, code: "000000" }));
    await assertFails(setDoc(doc(db, `devices/${TARGET}/pairRequests/${OWNER}`), { monitorUid: OWNER, code: "123456" }));
  });

  test("only the target creates codes for itself, with a short expiry", async () => {
    await assertSucceeds(setDoc(doc(target(), "pairing_codes", "222222"), { deviceId: TARGET, expiresAt: Date.now() + 600000 }));
    await assertFails(setDoc(doc(target(), "pairing_codes", "333333"), { deviceId: TARGET, expiresAt: Date.now() + 86400000 }));
    await assertFails(setDoc(doc(user(STRANGER), "pairing_codes", "444444"), { deviceId: TARGET, expiresAt: Date.now() + 600000 }));
  });
});

describe("messages and medicines", () => {
  test("senders cannot impersonate", async () => {
    await assertSucceeds(setDoc(doc(user(NURSE), `devices/${TARGET}/messages/m2`), { senderRole: "CAREGIVER", senderId: NURSE, text: "x" }));
    await assertFails(setDoc(doc(user(NURSE), `devices/${TARGET}/messages/m3`), { senderRole: "PATIENT", senderId: TARGET, text: "x" }));
    await assertFails(setDoc(doc(user(STRANGER), `devices/${TARGET}/messages/m4`), { senderRole: "CAREGIVER", senderId: STRANGER, text: "x" }));
  });

  test("the target can only confirm doses", async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(doc(ctx.firestore(), `devices/${TARGET}/medicines/d1`), { name: "x", isTakenToday: false, lastTakenAt: 0 });
    });
    await assertSucceeds(updateDoc(doc(target(), `devices/${TARGET}/medicines/d1`), { isTakenToday: true, lastTakenAt: NOW }));
    await assertFails(updateDoc(doc(target(), `devices/${TARGET}/medicines/d1`), { name: "y" }));
    await assertSucceeds(updateDoc(doc(user(NURSE), `devices/${TARGET}/medicines/d1`), { name: "y" }));
  });

  test("the team can be changed by the owner only", async () => {
    await assertFails(setDoc(doc(user(NURSE), `devices/${TARGET}/team/${NURSE}`), { canChangeSettings: true }));
    await assertSucceeds(setDoc(doc(user(OWNER), `devices/${TARGET}/team/${NURSE}`), { canChangeSettings: true }));
    await assertFails(deleteDoc(doc(user(NURSE), `devices/${TARGET}/logs/l1`)));
  });
});

describe("live audio calls", () => {
  const call = (db, id = "c1") => doc(db, `devices/${TARGET}/calls/${id}`);

  test("only an active caregiver starts a call, as itself", async () => {
    await assertSucceeds(setDoc(call(user(NURSE)), { callerUid: NURSE, status: "ringing", createdAt: NOW }));
    await assertFails(setDoc(call(user(NURSE), "c2"), { callerUid: OWNER, status: "ringing" }));
    await assertFails(setDoc(call(user(STRANGER), "c3"), { callerUid: STRANGER, status: "ringing" }));
    await assertFails(setDoc(call(target(), "c4"), { callerUid: TARGET, status: "ringing" }));
  });

  test("the target answers; strangers cannot read or join", async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(call(ctx.firestore()), { callerUid: NURSE, status: "ringing", createdAt: NOW });
    });
    await assertSucceeds(updateDoc(call(target()), { answer: { type: "answer", sdp: "x" }, status: "active" }));
    await assertFails(getDoc(call(user(STRANGER))));
    await assertFails(updateDoc(call(user(OWNER)), { status: "ended" }));
    await assertSucceeds(updateDoc(call(user(NURSE)), { status: "ended" }));
  });

  test("each side adds only its own ICE candidates", async () => {
    await env.withSecurityRulesDisabled(async (ctx) => {
      await setDoc(call(ctx.firestore()), { callerUid: NURSE, status: "ringing", createdAt: NOW });
    });
    const cand = (db, id) => doc(db, `devices/${TARGET}/calls/c1/candidates/${id}`);
    await assertSucceeds(setDoc(cand(user(NURSE), "a"), { from: "caller", candidate: "x" }));
    await assertFails(setDoc(cand(user(NURSE), "b"), { from: "callee", candidate: "x" }));
    await assertSucceeds(setDoc(cand(target(), "c"), { from: "callee", candidate: "x" }));
    await assertFails(setDoc(cand(user(STRANGER), "d"), { from: "caller", candidate: "x" }));
  });
});

describe("users", () => {
  test("FCM tokens are private to their user", async () => {
    await assertSucceeds(setDoc(doc(user(NURSE), `users/${NURSE}/tokens/t1`), { token: "t1" }));
    await assertFails(getDoc(doc(user(STRANGER), `users/${NURSE}/tokens/t1`)));
  });
});
