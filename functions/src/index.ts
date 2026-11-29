/**
 * Care Monitor push alerts.
 *
 * Sends FCM notifications to every caregiver paired with a target device when:
 *  - a fall is detected
 *  - the patient sends an SOS (or any quick request)
 *  - a medicine dose was not confirmed in time
 *  - the battery drops below 15%
 *  - the device stops sending heartbeats (checked every 5 minutes)
 *  - the patient / child sends a chat message
 *
 * Tokens live in users/{uid}/tokens/{token}; invalid tokens are removed.
 * Requires the Firebase Blaze plan.
 */
import { initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
import { getMessaging } from "firebase-admin/messaging";
import { onDocumentCreated, onDocumentUpdated } from "firebase-functions/v2/firestore";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { Lang, Text, langOf, text } from "./messages";
import { logger } from "firebase-functions";

initializeApp();
const db = getFirestore();

const LOW_BATTERY_PCT = 15;
const OFFLINE_AFTER_MS = 3 * 60 * 1000;

type Device = {
  name?: string;
  patientDisplayName?: string;
  pairedMonitorIds?: string[];
  memberExpiry?: Record<string, number>;
  ownerUserId?: string;
  isFallDetected?: boolean;
  batteryLevel?: number;
  isCharging?: boolean;
  isOnline?: boolean;
  isMonitoringActive?: boolean;
  lastHeartbeat?: number;
  activeRequest?: { type?: string; title?: string; emoji?: string; timestamp?: number } | null;
  missedMedicineAlert?: string | null;
  missedMedicineAt?: number;
  isOutsideGeofence?: boolean;
  isCrying?: boolean;
  lastCryNotifiedAt?: number;
  quietHoursStart?: number;
  quietHoursEnd?: number;
  mode?: string;
  health?: {
    heartRateBpm?: number;
    spo2Pct?: number;
    systolic?: number;
    diastolic?: number;
    updatedAt?: number;
  } | null;
  lastHealthNotifiedAt?: number;
};

/** Same ranges as HealthSnapshot in the app. Only prompts a check-in, never a diagnosis. */
function vitalsNeedAttention(h: Device["health"]): boolean {
  if (!h) return false;
  const hr = h.heartRateBpm ?? 0;
  const spo2 = h.spo2Pct ?? 0;
  return (
    (hr > 0 && (hr < 45 || hr > 120)) ||
    (spo2 > 0 && spo2 < 92) ||
    (h.systolic ?? 0) >= 160 ||
    (h.diastolic ?? 0) >= 100
  );
}

function inQuietHours(d: Device, hour: number): boolean {
  const s = d.quietHoursStart ?? -1;
  const e = d.quietHoursEnd ?? -1;
  if (s < 0 || e < 0 || s === e) return false;
  return s < e ? hour >= s && hour < e : hour >= s || hour < e;
}

function displayName(d: Device, lang: Lang): string {
  return d.patientDisplayName || d.name || text("careDevice", lang).title;
}

/** Builds the notification for one language. */
type Compose = (lang: Lang) => Text;

/** Caregivers whose access has not expired. */
function activeMonitors(d: Device): string[] {
  const now = Date.now();
  return (d.pairedMonitorIds ?? []).filter((uid) => {
    if (uid === d.ownerUserId) return true;
    const exp = d.memberExpiry?.[uid] ?? 0;
    return exp === 0 || exp > now;
  });
}

async function notify(
  deviceId: string,
  d: Device,
  compose: Compose,
  urgent: boolean,
): Promise<void> {
  const uids = activeMonitors(d);
  if (uids.length === 0) return;

  const tokenDocs = (
    await Promise.all(uids.map((uid) => db.collection(`users/${uid}/tokens`).get()))
  ).flatMap((snap) => snap.docs);
  if (tokenDocs.length === 0) return;

  // One multicast per language, so each caregiver reads the alert in their app language.
  const byLang = new Map<Lang, typeof tokenDocs>();
  for (const doc of tokenDocs) {
    const lang = langOf(doc.get("lang"));
    byLang.set(lang, [...(byLang.get(lang) ?? []), doc]);
  }

  for (const [lang, docs] of byLang) {
    const { title, body } = compose(lang);
    const res = await getMessaging().sendEachForMulticast({
      tokens: docs.map((doc) => doc.id),
      data: { title, body, deviceId, priority: urgent ? "urgent" : "normal" },
      android: { priority: "high", ttl: urgent ? 0 : 3600 * 1000 },
    });

    // Drop tokens that are no longer valid.
    await Promise.all(
      res.responses.map((r, i) => {
        const code = r.error?.code ?? "";
        if (
          code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-registration-token"
        ) {
          return docs[i].ref.delete();
        }
        return Promise.resolve();
      }),
    );
    logger.info("notified", { deviceId, lang, title, sent: res.successCount, failed: res.failureCount });
  }
}

export const onDeviceUpdated = onDocumentUpdated("devices/{deviceId}", async (event) => {
  const before = event.data?.before.data() as Device | undefined;
  const after = event.data?.after.data() as Device | undefined;
  if (!before || !after) return;
  const id = event.params.deviceId;
  const name = (lang: Lang) => displayName(after, lang);

  if (after.isFallDetected && !before.isFallDetected) {
    await notify(id, after, (l) => text("fall", l, name(l)), true);
  }

  const req = after.activeRequest;
  if (req && req.timestamp && req.timestamp !== before.activeRequest?.timestamp) {
    const urgent = req.type === "SOS";
    await notify(
      id,
      after,
      (l) => ({
        title: `${req.emoji ?? "✋"} ${req.title ?? text("newRequest", l).title}`,
        body: text("request", l, name(l)).body,
      }),
      urgent,
    );
  }

  if (after.missedMedicineAt && after.missedMedicineAt !== before.missedMedicineAt && after.missedMedicineAlert) {
    await notify(id, after, (l) => text("missedMedicine", l, name(l), after.missedMedicineAlert ?? ""), true);
  }

  const lowNow = (after.batteryLevel ?? 100) < LOW_BATTERY_PCT && !after.isCharging;
  const lowBefore = (before.batteryLevel ?? 100) < LOW_BATTERY_PCT && !before.isCharging;
  if (lowNow && !lowBefore) {
    await notify(id, after, (l) => text("lowBattery", l, name(l), String(after.batteryLevel)), false);
  }

  // Crying: at most one push every 5 minutes, and none during quiet hours.
  // (Hours use the server's time zone; set TZ on the function for local time.)
  if (after.isCrying && !before.isCrying) {
    const now = Date.now();
    if (now - (after.lastCryNotifiedAt ?? 0) > 5 * 60 * 1000 && !inQuietHours(after, new Date().getHours())) {
      await event.data?.after.ref.update({ lastCryNotifiedAt: now });
      await notify(id, after, (l) => text("crying", l, name(l)), false);
    }
  }

  // Vital signs from Health Connect: at most one push every 30 minutes.
  const newReading = (after.health?.updatedAt ?? 0) !== (before.health?.updatedAt ?? 0);
  if (after.mode === "ELDER" && newReading && vitalsNeedAttention(after.health)) {
    const now = Date.now();
    if (now - (after.lastHealthNotifiedAt ?? 0) > 30 * 60 * 1000) {
      await event.data?.after.ref.update({ lastHealthNotifiedAt: now });
      await notify(id, after, (l) => text("vitals", l, name(l)), true);
    }
  }

  if (after.isOutsideGeofence && !before.isOutsideGeofence) {
    await notify(id, after, (l) => text("leftZone", l, name(l)), true);
  }

  if (after.isOnline && before.isOnline === false) {
    await notify(id, after, (l) => text("backOnline", l, name(l)), false);
  }
});

export const onPatientMessage = onDocumentCreated("devices/{deviceId}/messages/{messageId}", async (event) => {
  const msg = event.data?.data();
  if (!msg || msg.senderRole !== "PATIENT") return;
  const deviceSnap = await db.doc(`devices/${event.params.deviceId}`).get();
  const d = deviceSnap.data() as Device | undefined;
  if (!d) return;
  const isVoice = Boolean(msg.audioBase64 || msg.audioUrl);
  await notify(
    event.params.deviceId,
    d,
    (l) => {
      const body = isVoice ? text("voiceMessage", l).body : String(msg.text ?? "").slice(0, 120);
      return text("message", l, displayName(d, l), body);
    },
    false,
  );
});

/** Marks devices offline when they stop sending heartbeats, and alerts caregivers once. */
export const detectOfflineDevices = onSchedule("every 5 minutes", async () => {
  const cutoff = Date.now() - OFFLINE_AFTER_MS;
  const snap = await db
    .collection("devices")
    .where("isOnline", "==", true)
    .where("lastHeartbeat", "<", cutoff)
    .get();
  for (const doc of snap.docs) {
    const d = doc.data() as Device;
    await doc.ref.update({ isOnline: false });
    if (d.isMonitoringActive !== false) {
      await notify(doc.id, d, (l) => text("offline", l, displayName(d, l)), true);
    }
  }
});
