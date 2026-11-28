/**
 * Runs against the Firestore emulator (npm run test:emulator). Google Play and Gemini are fakes.
 */
import { beforeEach, describe, expect, it } from "vitest";
import { initializeApp, getApps } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
import { AiClient } from "../src/gemini";
import { Server } from "../src/handlers";
import { OneTimePurchase, PlayVerifier, SubscriptionPurchase } from "../src/play";

if (!getApps().length) initializeApp({ projectId: "demo-maxility" });
const db = getFirestore();

class FakePlay implements PlayVerifier {
  products = new Map<string, OneTimePurchase>();
  subs = new Map<string, SubscriptionPurchase>();
  consumed: string[] = [];
  async getProduct(_p: string, token: string) {
    const p = this.products.get(token);
    if (!p) throw new Error("unknown token");
    return p;
  }
  async consume(_p: string, token: string) { this.consumed.push(token); }
  async getSubscription(token: string) {
    const s = this.subs.get(token);
    if (!s) throw new Error("unknown token");
    return s;
  }
}

class FakeAi implements AiClient {
  fail = false;
  calls: string[] = [];
  async generate(model: string, _parts: unknown, opts: { search: boolean }) {
    this.calls.push(model);
    if (this.fail) throw new Error("model down");
    const text = opts.search
      ? JSON.stringify({ person: { role: "Head of Ops" }, company: { about: "Logistics" }, tag: "warm", confidence: "high", talkingPoints: ["a"] })
      : JSON.stringify({ transcript: "Met at booth 12, wants pricing.", summary: "Wants pricing.", tags: ["pricing"], stage: "prospect", followUpDate: "" });
    return { text, sources: [], model };
  }
}

let play: FakePlay;
let ai: FakeAi;
let clock: number;
let server: Server;
const NOW = Date.UTC(2026, 10, 27, 12);
const DAY = 86_400_000;

async function wipe() {
  for (const c of ["users", "orders", "purchases", "config"]) await db.recursiveDelete(db.collection(c));
}

async function buy(uid: string, researches: number, voiceNotes: number, token: string, quantity?: number) {
  const order = await server.preparePurchase(uid, { researches, voiceNotes });
  expect(order.productId).toBe(`ai_pack_${order.packs}`);
  play.products.set(token, { purchaseState: 0, consumptionState: 0, quantity: quantity ?? 1, obfuscatedExternalProfileId: order.orderId, orderId: "GPA.1" });
  return server.confirmPurchase(uid, { orderId: order.orderId, purchaseToken: token });
}

beforeEach(async () => {
  await wipe();
  play = new FakePlay();
  ai = new FakeAi();
  clock = NOW;
  server = new Server(db, play, () => ai, () => clock);
});

describe("buying AI Packs", () => {
  it("grants the slider split after Google confirms the payment, and consumes it", async () => {
    const b = await buy("u1", 20, 50, "tok-1");
    expect(b.researches).toBe(20);
    expect(b.voiceNotes).toBe(50);
    expect(play.consumed).toEqual(["tok-1"]);
    const pack = b.packs[0];
    expect(new Date(pack.expiresAt).toISOString().slice(0, 10)).toBe("2027-11-27");
  });

  it("never grants the same receipt twice", async () => {
    const order = await server.preparePurchase("u1", { researches: 30, voiceNotes: 0 });
    play.products.set("tok-2", { purchaseState: 0, consumptionState: 0, quantity: 1, obfuscatedExternalProfileId: order.orderId });
    await server.confirmPurchase("u1", { orderId: order.orderId, purchaseToken: "tok-2" });
    const again = await server.confirmPurchase("u1", { orderId: order.orderId, purchaseToken: "tok-2" });
    expect(again.researches).toBe(30);
  });

  it("refuses unpaid receipts, other people's orders and receipts from another order", async () => {
    const order = await server.preparePurchase("u1", { researches: 5, voiceNotes: 0 });
    play.products.set("pending", { purchaseState: 2, consumptionState: 0, quantity: 1, obfuscatedExternalProfileId: order.orderId });
    await expect(server.confirmPurchase("u1", { orderId: order.orderId, purchaseToken: "pending" })).rejects.toThrow(/isn't complete/);
    await expect(server.confirmPurchase("u2", { orderId: order.orderId, purchaseToken: "pending" })).rejects.toThrow(/Unknown order/);
    play.products.set("other", { purchaseState: 0, consumptionState: 0, quantity: 1, obfuscatedExternalProfileId: "someone-else" });
    await expect(server.confirmPurchase("u1", { orderId: order.orderId, purchaseToken: "other" })).rejects.toThrow(/another order/);
  });

  it("follows the quantity actually paid in Google Play", async () => {
    const b = await buy("u1", 20, 50, "tok-3", 2);
    expect(b.researches).toBe(20);
    expect(b.voiceNotes).toBe(200);
  });

  it("uses the expiry period from config/app for new purchases", async () => {
    await db.doc("config/app").set({ expiryMonths: 6 });
    const b = await buy("u1", 1, 0, "tok-4");
    expect(new Date(b.packs[0].expiresAt).toISOString().slice(0, 10)).toBe("2027-05-27");
  });
});

describe("starter allowance", () => {
  it("3 researches + 3 voice notes for 30 days, once per premium purchase", async () => {
    play.subs.set("sub-1", { state: "SUBSCRIPTION_STATE_ACTIVE", productIds: ["event_pass"] });
    const b = await server.claimStarter("u1", { productId: "event_pass", purchaseToken: "sub-1" });
    expect(b).toMatchObject({ researches: 3, voiceNotes: 3 });
    expect(b.packs[0].expiresAt).toBe(NOW + 30 * DAY);
    const again = await server.claimStarter("u1", { productId: "event_pass", purchaseToken: "sub-1" });
    expect(again.researches).toBe(3);
  });
  it("refuses inactive plans and products without a starter", async () => {
    play.subs.set("sub-2", { state: "SUBSCRIPTION_STATE_EXPIRED", productIds: ["pro_yearly"] });
    await expect(server.claimStarter("u1", { productId: "pro_yearly", purchaseToken: "sub-2" })).rejects.toThrow(/isn't active/);
    await expect(server.claimStarter("u1", { productId: "ai_pack", purchaseToken: "x" })).rejects.toThrow(/no starter/);
  });
  it("lifetime is checked as a one-time purchase", async () => {
    play.products.set("life-1", { purchaseState: 0, consumptionState: 0, quantity: 1 });
    const b = await server.claimStarter("u1", { productId: "lifetime", purchaseToken: "life-1" });
    expect(b.researches).toBe(3);
  });
});

describe("using researches and voice notes", () => {
  it("research takes one from the pack that expires first", async () => {
    play.subs.set("s", { state: "SUBSCRIPTION_STATE_ACTIVE", productIds: ["event_pass"] });
    await server.claimStarter("u1", { productId: "event_pass", purchaseToken: "s" }); // expires in 30 days
    await buy("u1", 10, 0, "tok-5"); // expires in 12 months
    const r = await server.research("u1", { name: "Jordan Rivers", company: "Northwind" });
    expect(r.person.role).toBe("Head of Ops");
    const b = await server.balance("u1");
    expect(b.researches).toBe(12);
    const starter = b.packs.find((p) => p.kind === "starter")!;
    expect(starter.researchesLeft).toBe(2);
  });

  it("a long voice note counts as more than one", async () => {
    await buy("u1", 0, 10, "tok-6");
    const t = await server.transcribe("u1", { audioBase64: "AAAA", mimeType: "audio/mp4", durationSeconds: 250, name: "Jordan" });
    expect(t.voiceNotesUsed).toBe(5); // 250 s = 5 started minutes
    expect((await server.balance("u1")).voiceNotes).toBe(150 - 5);
  });

  it("nothing is used when the AI fails", async () => {
    await buy("u1", 5, 0, "tok-7");
    ai.fail = true;
    await expect(server.research("u1", { name: "A" })).rejects.toThrow(/Nothing was used/);
    expect((await server.balance("u1")).researches).toBe(5);
  });

  it("says clearly when there is nothing left", async () => {
    await expect(server.research("u1", { name: "A" })).rejects.toThrow(/No researches left/);
  });

  it("expired packs can't be used", async () => {
    await buy("u1", 5, 0, "tok-8");
    clock = NOW + 400 * DAY;
    await expect(server.research("u1", { name: "A" })).rejects.toThrow(/No researches left/);
  });

  it("daily limit protects the bill", async () => {
    await db.doc("config/app").set({ dailyResearchLimit: 2 });
    await buy("u1", 10, 0, "tok-9");
    await server.research("u1", { name: "A" });
    await server.research("u1", { name: "B" });
    await expect(server.research("u1", { name: "C" })).rejects.toThrow(/Daily limit/);
    clock = NOW + DAY;
    await expect(server.research("u1", { name: "C" })).resolves.toBeTruthy();
  });

  it("kill switch and budget guard pause AI", async () => {
    await buy("u1", 10, 0, "tok-10");
    await db.doc("config/app").set({ aiPaused: true });
    await expect(server.research("u1", { name: "A" })).rejects.toThrow(/paused/);
    await db.doc("config/app").set({ aiPaused: false, monthlyBudget: 50 });
    expect(await server.budgetAlert({ costAmount: 51, budgetAmount: 100 })).toBe(true);
    await expect(server.research("u1", { name: "A" })).rejects.toThrow(/paused/);
    expect(await server.budgetAlert({ costAmount: 0, budgetAmount: 100, costIntervalStart: "2026-12-01T00:00:00Z" })).toBe(false);
    await expect(server.research("u1", { name: "A" })).resolves.toBeTruthy();
  });

  it("uses the backup model when the first one fails", async () => {
    await buy("u1", 1, 0, "tok-11");
    const real = ai.generate.bind(ai);
    ai.generate = async (model, parts, opts) => {
      if (model === "gemini-2.5-flash") throw new Error("retired");
      return real(model, parts, opts);
    };
    const r = await server.research("u1", { name: "A" });
    expect(r.model).toBe("gemini-2.5-flash-lite");
  });

  it("admins use AI without packs, still within the daily limit", async () => {
    await db.doc("config/app").set({ admins: ["owner"], dailyResearchLimit: 2 });
    expect((await server.balance("owner")).admin).toBe(true);
    expect((await server.balance("u1")).admin).toBe(false);
    await server.research("owner", { name: "A" });
    await server.transcribe("owner", { audioBase64: "AAAA", mimeType: "audio/mp4", durationSeconds: 30 });
    await server.research("owner", { name: "B" });
    await expect(server.research("owner", { name: "C" })).rejects.toThrow(/Daily limit/);
    // A failed call gives the daily count back for admins too.
    clock = NOW + DAY;
    ai.fail = true;
    await expect(server.research("owner", { name: "D" })).rejects.toThrow(/Nothing was used/);
    ai.fail = false;
    await server.research("owner", { name: "E" });
    await server.research("owner", { name: "F" });
    await expect(server.research("u1", { name: "A" })).rejects.toThrow(/No researches left/);
  });

  it("admins are paused by the kill switch like everyone", async () => {
    await db.doc("config/app").set({ admins: ["owner"], aiPaused: true });
    await expect(server.research("owner", { name: "A" })).rejects.toThrow(/paused/);
  });

  it("rejects bad audio", async () => {
    await expect(server.transcribe("u1", { audioBase64: "", mimeType: "audio/mp4", durationSeconds: 10 })).rejects.toThrow(/missing/);
    await expect(server.transcribe("u1", { audioBase64: "AAAA", mimeType: "video/mp4", durationSeconds: 10 })).rejects.toThrow(/format/);
  });
});

describe("refunds and account deletion", () => {
  it("a refunded purchase loses what's left of it", async () => {
    await buy("u1", 10, 0, "tok-12");
    expect(await server.voided("tok-12")).toBe(true);
    expect((await server.balance("u1")).researches).toBe(0);
    expect(await server.voided("tok-12")).toBe(false);
  });

  it("deleting the account removes balances and orders but keeps the anonymous receipt record", async () => {
    await buy("u1", 10, 0, "tok-13");
    await server.deleteUserData("u1");
    expect((await db.collection("users/u1/packs").get()).empty).toBe(true);
    expect((await db.collection("orders").where("uid", "==", "u1").get()).empty).toBe(true);
    const receipts = await db.collection("purchases").get();
    expect(receipts.docs.every((d) => d.get("uid") === null)).toBe(true);
    // The same receipt can't be redeemed again after deleting and signing up anew.
    const order = await server.preparePurchase("u2", { researches: 10, voiceNotes: 0 });
    play.products.set("tok-13", { purchaseState: 0, consumptionState: 1, quantity: 1, obfuscatedExternalProfileId: order.orderId });
    const b = await server.confirmPurchase("u2", { orderId: order.orderId, purchaseToken: "tok-13" });
    expect(b.researches).toBe(0);
  });
});
