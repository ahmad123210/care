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
};

function inQuietHours(d: Device, hour: number): boolean {
  const s = d.quietHoursStart ?? -1;
  const e = d.quietHoursEnd ?? -1;
  if (s < 0 || e < 0 || s === e) return false;
  return s < e ? hour >= s && hour < e : hour >= s || hour < e;
}

function displayName(d: Device): string {
  return d.patientDisplayName || d.name || "جهاز الرعاية";
}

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
  title: string,
  body: string,
  urgent: boolean,
): Promise<void> {
  const uids = activeMonitors(d);
  if (uids.length === 0) return;

  const tokenDocs = (
    await Promise.all(uids.map((uid) => db.collection(`users/${uid}/tokens`).get()))
  ).flatMap((snap) => snap.docs);
  const tokens = tokenDocs.map((doc) => doc.id);
  if (tokens.length === 0) return;

  const res = await getMessaging().sendEachForMulticast({
    tokens,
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
        return tokenDocs[i].ref.delete();
      }
      return Promise.resolve();
    }),
  );
  logger.info("notified", { deviceId, title, sent: res.successCount, failed: res.failureCount });
}

export const onDeviceUpdated = onDocumentUpdated("devices/{deviceId}", async (event) => {
  const before = event.data?.before.data() as Device | undefined;
  const after = event.data?.after.data() as Device | undefined;
  if (!before || !after) return;
  const id = event.params.deviceId;
  const name = displayName(after);

  if (after.isFallDetected && !before.isFallDetected) {
    await notify(id, after, "🚨 رصد سقوط", `رصد سقوط مفاجئ لدى ${name}`, true);
  }

  const req = after.activeRequest;
  if (req && req.timestamp && req.timestamp !== before.activeRequest?.timestamp) {
    const urgent = req.type === "SOS";
    await notify(id, after, `${req.emoji ?? "✋"} ${req.title ?? "طلب جديد"}`, `طلب من ${name}`, urgent);
  }

  if (after.missedMedicineAt && after.missedMedicineAt !== before.missedMedicineAt && after.missedMedicineAlert) {
    await notify(id, after, "💊 دواء لم يُؤخذ", `${name}: ${after.missedMedicineAlert}`, true);
  }

  const lowNow = (after.batteryLevel ?? 100) < LOW_BATTERY_PCT && !after.isCharging;
  const lowBefore = (before.batteryLevel ?? 100) < LOW_BATTERY_PCT && !before.isCharging;
  if (lowNow && !lowBefore) {
    await notify(id, after, "🔋 بطارية منخفضة", `بطارية جهاز ${name} ${after.batteryLevel}%`, false);
  }

  // Crying: at most one push every 5 minutes, and none during quiet hours.
  // (Hours use the server's time zone; set TZ on the function for local time.)
  if (after.isCrying && !before.isCrying) {
    const now = Date.now();
    if (now - (after.lastCryNotifiedAt ?? 0) > 5 * 60 * 1000 && !inQuietHours(after, new Date().getHours())) {
      await event.data?.after.ref.update({ lastCryNotifiedAt: now });
      await notify(id, after, "👶 بكاء", `رُصد بكاء لدى ${name}`, false);
    }
  }

  if (after.isOutsideGeofence && !before.isOutsideGeofence) {
    await notify(id, after, "📍 خارج المنطقة الآمنة", `${name} خرج من نطاق المنزل`, true);
  }

  if (after.isOnline && before.isOnline === false) {
    await notify(id, after, "✅ عاد الاتصال", `جهاز ${name} متصل مجدداً`, false);
  }
});

export const onPatientMessage = onDocumentCreated("devices/{deviceId}/messages/{messageId}", async (event) => {
  const msg = event.data?.data();
  if (!msg || msg.senderRole !== "PATIENT") return;
  const deviceSnap = await db.doc(`devices/${event.params.deviceId}`).get();
  const d = deviceSnap.data() as Device | undefined;
  if (!d) return;
  const body = msg.audioBase64 || msg.audioUrl ? "🎤 رسالة صوتية" : String(msg.text ?? "").slice(0, 120);
  await notify(event.params.deviceId, d, `رسالة من ${displayName(d)}`, body, false);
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
      await notify(doc.id, d, "📴 انقطع الاتصال", `لم يصل أي تحديث من جهاز ${displayName(d)} منذ عدة دقائق`, true);
    }
  }
});
