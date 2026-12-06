/** AI card reading against the Firestore emulator (npm run test:emulator). Claude is a fake. */
import { beforeEach, describe, expect, it } from "vitest";
import { initializeApp, getApps } from "firebase-admin/app";
import { getFirestore, Timestamp } from "firebase-admin/firestore";
import { CardReaderAi, CardReadResult, LIMIT_DEFAULTS, Limits } from "../src/cardread";
import { ScanService } from "../src/scans";

if (!getApps().length) initializeApp({ projectId: "demo-maxility" });
const db = getFirestore();
const IMG = "x".repeat(200);
const NOW = Date.parse("2026-12-08T08:00:00Z");
const DAY = 86_400_000;

class FakeReader implements CardReaderAi {
  fail = false;
  calls = 0;
  async read(): Promise<CardReadResult> {
    this.calls++;
    if (this.fail) throw new Error("down");
    return {
      fields: { name: "Jane Doe", title: "CEO", company: "Acme", phones: [{ number: "+971 50 000 0000", label: "Mobile" }],
        emails: ["jane@acme.test"], websites: ["acme.test"], address: "", social: [], services: "", otherInfo: "" },
      inputTokens: 2000, outputTokens: 400, cost: 0.0004, model: "claude-haiku-5-5",
    };
  }
}

let reader: FakeReader;
let limits: Limits;
let clock: number;
let svc: ScanService;

beforeEach(async () => {
  for (const c of ["scans", "aiUsage", "aiUsers", "aiBudget", "config", "promoCodes", "promoRedemptions", "purchases"]) {
    await db.recursiveDelete(db.collection(c));
  }
  reader = new FakeReader();
  limits = { ...LIMIT_DEFAULTS };
  clock = NOW;
  svc = new ScanService(db, () => reader, async () => limits, () => clock);
});

const scans = async (uid: string) => (await db.collection("scans").where("uid", "==", uid).get()).docs.map((d) => d.data());

describe("readCard", () => {
  it("reads with AI, logs the scan with its cost, counts the user and the budget", async () => {
    const r = await svc.readCard("u1", { imageBase64: IMG, app: "1.0.60" });
    expect(r.reader).toBe("ai");
    if (r.reader === "ai") expect(r.fields.name).toBe("Jane Doe");
    const s = await scans("u1");
    expect(s).toHaveLength(1);
    expect(s[0]).toMatchObject({ reader: "ai", cost: 0.0004, inputTokens: 2000, app: "1.0.60" });
    const u = (await db.doc("aiUsage/u1").get()).data()!;
    expect(u.total).toBe(1);
    expect(u.month).toBe(1);
    const b = (await db.doc("aiBudget/2026-12-07").get()).data()!;
    expect(b.spent).toBeCloseTo(0.0004);
    expect(b.days["2026-12-08"]).toBeCloseTo(0.0004);
  });

  it("falls back to the phone when Claude fails, and logs why", async () => {
    reader.fail = true;
    const r = await svc.readCard("u1", { imageBase64: IMG });
    expect(r).toMatchObject({ reader: "phone", reason: "error" });
    expect((await scans("u1"))[0]).toMatchObject({ reader: "phone", reason: "error", cost: 0 });
  });

  it("free users stop at the limit", async () => {
    await db.doc("aiUsage/u1").set({ firstAiAt: Timestamp.fromMillis(NOW - DAY), total: 60, monthKey: "2026-12", month: 60 });
    expect(await svc.readCard("u1", { imageBase64: IMG })).toMatchObject({ reader: "phone", reason: "limit" });
    expect(reader.calls).toBe(0);
  });

  it("a promo code (GITEX26) gives 300 during the pass", async () => {
    await db.doc("aiUsage/u1").set({ firstAiAt: Timestamp.fromMillis(NOW - DAY), total: 60, monthKey: "2026-12", month: 60 });
    await db.doc("promoCodes/GITEX26").set({ days: 7, active: true, uses: 1, maxUses: 100 });
    await db.doc("promoRedemptions/GITEX26_phone1").set({ code: "GITEX26", uid: "u1", at: Timestamp.fromMillis(NOW - DAY) });
    expect((await svc.readCard("u1", { imageBase64: IMG })).reader).toBe("ai");
    expect((await db.doc("aiUsage/u1").get()).get("pass")).toBe(1);
    clock = NOW + 7 * DAY; // pass over → back to the free limit
    expect(await svc.readCard("u1", { imageBase64: IMG })).toMatchObject({ reader: "phone", reason: "limit" });
  });

  it("the owner can switch AI off for one user or give a custom limit", async () => {
    await db.doc("aiUsers/u1").set({ aiDisabled: true });
    expect(await svc.readCard("u1", { imageBase64: IMG })).toMatchObject({ reason: "disabled" });
    await db.doc("aiUsers/u2").set({ aiLimit: 1 });
    expect((await svc.readCard("u2", { imageBase64: IMG })).reader).toBe("ai");
    expect(await svc.readCard("u2", { imageBase64: IMG })).toMatchObject({ reason: "limit" });
  });

  it("the kill switch and the daily cap", async () => {
    limits.ai_scan_enabled = false;
    expect(await svc.readCard("u1", { imageBase64: IMG })).toMatchObject({ reason: "disabled" });
    limits.ai_scan_enabled = true;
    // 8 Dec: nothing spent before today, 6 days left → $7/6 ≈ $1.17 today
    await db.doc("aiBudget/2026-12-07").set({ spent: 1.2, days: { "2026-12-08": 1.2 } });
    expect(await svc.readCard("u1", { imageBase64: IMG })).toMatchObject({ reason: "cap" });
    clock = NOW + DAY; // next day: (7 − 1.2) / 5 = $1.16 → open again
    expect((await svc.readCard("u1", { imageBase64: IMG })).reader).toBe("ai");
  });

  it("refuses a missing photo", async () => {
    await expect(svc.readCard("u1", { imageBase64: "" })).rejects.toThrow();
  });
});

describe("logScan", () => {
  it("logs phone scans the app reports (no internet)", async () => {
    await svc.logScan("u1", { reason: "offline", ms: 900, app: "1.0.60" });
    expect((await scans("u1"))[0]).toMatchObject({ reader: "phone", reason: "offline", reportedByApp: true });
    await expect(svc.logScan("u1", { reason: "limit" })).rejects.toThrow();
  });
  it("account deletion keeps the scans without the user", async () => {
    await svc.readCard("u1", { imageBase64: IMG });
    await svc.deleteUser("u1");
    expect(await scans("u1")).toHaveLength(0);
    expect((await db.doc("aiUsage/u1").get()).exists).toBe(false);
  });
});
