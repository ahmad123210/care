/** Push notification texts. Each caregiver gets them in the language their app uses. */
export type Lang = "ar" | "en";

export interface Text {
  title: string;
  body: string;
}

type Builder = (name: string, extra?: string) => Text;

const catalog: Record<string, Record<Lang, Builder>> = {
  fall: {
    ar: (n) => ({ title: "🚨 رصد سقوط", body: `رصد سقوط مفاجئ لدى ${n}` }),
    en: (n) => ({ title: "🚨 Fall detected", body: `A sudden fall was detected for ${n}` }),
  },
  request: {
    ar: (n) => ({ title: "", body: `طلب من ${n}` }),
    en: (n) => ({ title: "", body: `Request from ${n}` }),
  },
  newRequest: {
    ar: () => ({ title: "طلب جديد", body: "" }),
    en: () => ({ title: "New request", body: "" }),
  },
  missedMedicine: {
    ar: (n, x) => ({ title: "💊 دواء لم يُؤخذ", body: `${n}: ${x}` }),
    en: (n, x) => ({ title: "💊 Missed medicine", body: `${n}: ${x}` }),
  },
  lowBattery: {
    ar: (n, x) => ({ title: "🔋 بطارية منخفضة", body: `بطارية جهاز ${n} ${x}%` }),
    en: (n, x) => ({ title: "🔋 Low battery", body: `${n}'s phone battery is at ${x}%` }),
  },
  crying: {
    ar: (n) => ({ title: "👶 بكاء", body: `رُصد بكاء لدى ${n}` }),
    en: (n) => ({ title: "👶 Crying", body: `Crying detected for ${n}` }),
  },
  leftZone: {
    ar: (n) => ({ title: "📍 خارج المنطقة الآمنة", body: `${n} خرج من نطاق المنزل` }),
    en: (n) => ({ title: "📍 Outside the safe zone", body: `${n} left the home area` }),
  },
  backOnline: {
    ar: (n) => ({ title: "✅ عاد الاتصال", body: `جهاز ${n} متصل مجدداً` }),
    en: (n) => ({ title: "✅ Back online", body: `${n}'s phone is connected again` }),
  },
  message: {
    ar: (n, x) => ({ title: `رسالة من ${n}`, body: x ?? "" }),
    en: (n, x) => ({ title: `Message from ${n}`, body: x ?? "" }),
  },
  voiceMessage: {
    ar: () => ({ title: "", body: "🎤 رسالة صوتية" }),
    en: () => ({ title: "", body: "🎤 Voice message" }),
  },
  offline: {
    ar: (n) => ({ title: "📴 انقطع الاتصال", body: `لم يصل أي تحديث من جهاز ${n} منذ عدة دقائق` }),
    en: (n) => ({ title: "📴 Connection lost", body: `No update from ${n}'s phone for several minutes` }),
  },
  vitals: {
    ar: (n) => ({ title: "❤️ تنبيه صحي", body: `إحدى القراءات الصحية لدى ${n} خارج النطاق المعتاد. اطمئن عليه.` }),
    en: (n) => ({ title: "❤️ Health alert", body: `One of ${n}'s health readings is outside the usual range. Please check on them.` }),
  },
  careDevice: {
    ar: () => ({ title: "جهاز الرعاية", body: "" }),
    en: () => ({ title: "Care phone", body: "" }),
  },
};

export function langOf(value: unknown): Lang {
  return value === "en" ? "en" : "ar";
}

export function text(key: keyof typeof catalog, lang: Lang, name = "", extra?: string): Text {
  return catalog[key][lang](name, extra);
}
