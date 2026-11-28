/**
 * What each server function does, independent of how it is called (so tests can call it directly).
 *
 * Firestore layout (only the server writes; rules let a user read their own `users/{uid}` and packs):
 *   config/app                  owner settings (see config.ts), config/budget  set by the budget guard
 *   users/{uid}                 { createdAt }
 *   users/{uid}/packs/{id}      { kind: pack|starter, researches, voiceNotes, researchesLeft, voiceLeft, expiresAt, ... }
 *   users/{uid}/usage/{yyyymmdd} { research, voice }   per-day counters for the limits
 *   orders/{orderId}            the slider split chosen before paying
 *   purchases/{sha256(token)}   one per Google Play purchase, so nothing is granted twice
 */
import { createHash, randomBytes } from "crypto";
import { Firestore, FieldValue, Timestamp } from "firebase-admin/firestore";
import { AppConfig, withDefaults } from "./config";
import { addMonths, dayKey, LedgerError, PackBalance, planDeduction, planPurchase, Split, totals, voiceNotesFor } from "./ledger";
import { PlayVerifier } from "./play";
import {
  AiClient, generateWithFallback, readResearch, readTranscribe, researchPrompt, ResearchInput, ResearchResult,
  transcribePrompt, TranscribeInput, TranscribeResult,
} from "./gemini";

export class AppError extends Error {
  constructor(
    public code: "invalid-argument" | "resource-exhausted" | "failed-precondition" | "permission-denied" | "not-found" | "unavailable",
    message: string,
  ) {
    super(message);
  }
}

const hash = (token: string) => createHash("sha256").update(token).digest("hex");
const MAX_AUDIO_BASE64 = 14_000_000; // ~10 MB of audio

export interface Balance {
  researches: number;
  voiceNotes: number;
  nextExpiry: number | null;
  packs: { id: string; kind: string; researchesLeft: number; voiceLeft: number; expiresAt: number }[];
  aiPaused: boolean;
  /** Admin account: AI isn't taken from packs, and the app unlocks every paid feature. */
  admin: boolean;
}

export class Server {
  constructor(
    private db: Firestore,
    private play: PlayVerifier,
    private ai: () => AiClient,
    private now: () => number = Date.now,
  ) {}

  async config(): Promise<AppConfig> {
    const snap = await this.db.doc("config/app").get();
    return withDefaults(snap.exists ? (snap.data() as Partial<AppConfig>) : undefined);
  }

  private async paused(cfg: AppConfig): Promise<boolean> {
    if (cfg.aiPaused) return true;
    const b = await this.db.doc("config/budget").get();
    return b.exists && b.get("paused") === true;
  }

  private isAdmin(uid: string, cfg: AppConfig): boolean {
    return cfg.admins.includes(uid);
  }

  private packsRef(uid: string) {
    return this.db.collection("users").doc(uid).collection("packs");
  }

  async balance(uid: string): Promise<Balance> {
    const cfg = await this.config();
    const snap = await this.packsRef(uid).get();
    const now = this.now();
    const packs = snap.docs.map((d) => ({
      id: d.id,
      kind: (d.get("kind") as string) ?? "pack",
      researchesLeft: (d.get("researchesLeft") as number) ?? 0,
      voiceLeft: (d.get("voiceLeft") as number) ?? 0,
      expiresAt: (d.get("expiresAt") as Timestamp).toMillis(),
    }));
    const t = totals(packs, now);
    return {
      researches: t.researches,
      voiceNotes: t.voiceNotes,
      nextExpiry: t.nextExpiry,
      packs: packs.filter((p) => p.expiresAt > now && (p.researchesLeft > 0 || p.voiceLeft > 0)).sort((a, b) => a.expiresAt - b.expiresAt),
      aiPaused: await this.paused(cfg),
      admin: this.isAdmin(uid, cfg),
    };
  }

  // ---------- buying ----------

  /** Step 1: the app sends the slider choice; we store it and return an order id to pass to Google Play. */
  async preparePurchase(uid: string, req: { researches: number; voiceNotes: number; packs?: number }): Promise<Split & { orderId: string; productId: string }> {
    const cfg = await this.config();
    const split = wrap(() => planPurchase(req, cfg));
    const orderId = randomBytes(12).toString("hex");
    const productId = `${cfg.aiPackProductPrefix}${split.packs}`;
    await this.db.doc(`orders/${orderId}`).set({ uid, ...split, productId, status: "pending", createdAt: FieldValue.serverTimestamp() });
    return { ...split, orderId, productId };
  }

  /** Step 2: after Google Play says it's paid, the app sends the receipt; we check it with Google and add the pack. */
  async confirmPurchase(uid: string, req: { orderId: string; purchaseToken: string }): Promise<Balance> {
    if (!req.orderId || !req.purchaseToken) throw new AppError("invalid-argument", "Missing order or receipt.");
    const cfg = await this.config();
    const purchaseRef = this.db.doc(`purchases/${hash(req.purchaseToken)}`);
    if ((await purchaseRef.get()).exists) return this.balance(uid); // already granted (e.g. the app retried)

    const order = await this.db.doc(`orders/${req.orderId}`).get();
    if (!order.exists || order.get("uid") !== uid) throw new AppError("not-found", "Unknown order.");
    const productId = order.get("productId") as string;
    const p = await this.play.getProduct(productId, req.purchaseToken);
    if (p.purchaseState !== 0) throw new AppError("failed-precondition", "The payment isn't complete yet.");
    if (p.obfuscatedExternalProfileId && p.obfuscatedExternalProfileId !== req.orderId) {
      throw new AppError("permission-denied", "This receipt belongs to another order.");
    }
    const split = fitToQuantity(
      { packs: order.get("packs"), researches: order.get("researches"), voiceNotes: order.get("voiceNotes") },
      order.get("packs") * Math.max(1, p.quantity), cfg,
    );
    const now = this.now();
    const packRef = this.packsRef(uid).doc();
    await this.db.runTransaction(async (tx) => {
      if ((await tx.get(purchaseRef)).exists) return;
      tx.set(this.db.doc(`users/${uid}`), { createdAt: FieldValue.serverTimestamp() }, { merge: true });
      tx.set(packRef, {
        kind: "pack", packs: split.packs, researches: split.researches, voiceNotes: split.voiceNotes,
        researchesLeft: split.researches, voiceLeft: split.voiceNotes,
        expiresAt: Timestamp.fromMillis(addMonths(now, cfg.expiryMonths)),
        orderId: req.orderId, playOrderId: p.orderId ?? null, createdAt: Timestamp.fromMillis(now),
      });
      tx.set(purchaseRef, { uid, kind: "pack", packIds: [packRef.id], productId, consumed: false, createdAt: Timestamp.fromMillis(now) });
      tx.update(order.ref, { status: "granted", packId: packRef.id });
    });
    // Consuming lets the same pack be bought again. If it fails now, the purchase stays recorded and
    // the next confirm / notification retries it; the grant itself is already safe.
    try {
      if (p.consumptionState === 0) await this.play.consume(productId, req.purchaseToken);
      await purchaseRef.update({ consumed: true });
    } catch { /* retried later */ }
    return this.balance(uid);
  }

  /** The 3 researches + 3 voice notes that come with a premium purchase (once per purchase, 30 days). */
  async claimStarter(uid: string, req: { productId: string; purchaseToken: string }): Promise<Balance> {
    const cfg = await this.config();
    if (!cfg.starterProducts.includes(req.productId)) throw new AppError("invalid-argument", "This plan has no starter allowance.");
    const purchaseRef = this.db.doc(`purchases/${hash(req.purchaseToken)}`);
    if ((await purchaseRef.get()).exists) return this.balance(uid);
    const ok = req.productId === "lifetime"
      ? (await this.play.getProduct(req.productId, req.purchaseToken)).purchaseState === 0
      : ["SUBSCRIPTION_STATE_ACTIVE", "SUBSCRIPTION_STATE_IN_GRACE_PERIOD"].includes((await this.play.getSubscription(req.purchaseToken)).state);
    if (!ok) throw new AppError("failed-precondition", "This plan isn't active.");
    const now = this.now();
    const packRef = this.packsRef(uid).doc();
    await this.db.runTransaction(async (tx) => {
      if ((await tx.get(purchaseRef)).exists) return;
      tx.set(this.db.doc(`users/${uid}`), { createdAt: FieldValue.serverTimestamp() }, { merge: true });
      tx.set(packRef, {
        kind: "starter", packs: 0, researches: cfg.starterResearches, voiceNotes: cfg.starterVoiceNotes,
        researchesLeft: cfg.starterResearches, voiceLeft: cfg.starterVoiceNotes,
        expiresAt: Timestamp.fromMillis(now + cfg.starterDays * 86_400_000), productId: req.productId, createdAt: Timestamp.fromMillis(now),
      });
      tx.set(purchaseRef, { uid, kind: "starter", packIds: [packRef.id], productId: req.productId, createdAt: Timestamp.fromMillis(now) });
    });
    return this.balance(uid);
  }

  // ---------- using ----------

  /** Takes researches / voice notes (soonest expiry first) and counts today's use; returns what was taken. */
  private async take(uid: string, kind: "research" | "voice", count: number, cfg: AppConfig): Promise<Map<string, number>> {
    if (await this.paused(cfg)) throw new AppError("unavailable", "AI is paused for now. Please try again later.");
    const now = this.now();
    const usageRef = this.db.doc(`users/${uid}/usage/${dayKey(now)}`);
    return this.db.runTransaction(async (tx) => {
      const usage = await tx.get(usageRef);
      const used = (usage.exists ? (usage.get(kind) as number) : 0) ?? 0;
      const limit = kind === "research" ? cfg.dailyResearchLimit : cfg.dailyVoiceLimit;
      if (used + count > limit) throw new AppError("resource-exhausted", "Daily limit reached. Please try again tomorrow.");
      // Admins: counted for the daily limit, but nothing is taken from packs.
      if (this.isAdmin(uid, cfg)) {
        tx.set(usageRef, { [kind]: FieldValue.increment(count) }, { merge: true });
        return new Map<string, number>();
      }
      const snap = await tx.get(this.packsRef(uid));
      const packs: PackBalance[] = snap.docs.map((d) => ({
        id: d.id, researchesLeft: d.get("researchesLeft") ?? 0, voiceLeft: d.get("voiceLeft") ?? 0,
        expiresAt: (d.get("expiresAt") as Timestamp).toMillis(),
      }));
      const plan = wrap(() => planDeduction(packs, kind, count, now));
      const field = kind === "research" ? "researchesLeft" : "voiceLeft";
      for (const [id, n] of plan) tx.update(this.packsRef(uid).doc(id), { [field]: FieldValue.increment(-n) });
      tx.set(usageRef, { [kind]: FieldValue.increment(count) }, { merge: true });
      return plan;
    });
  }

  /** Gives back what [take] took when the AI call failed, so failures cost the user nothing. */
  private async giveBack(uid: string, kind: "research" | "voice", plan: Map<string, number>, count: number): Promise<void> {
    const field = kind === "research" ? "researchesLeft" : "voiceLeft";
    const now = this.now();
    const batch = this.db.batch();
    for (const [id, n] of plan) batch.update(this.packsRef(uid).doc(id), { [field]: FieldValue.increment(n) });
    batch.set(this.db.doc(`users/${uid}/usage/${dayKey(now)}`), { [kind]: FieldValue.increment(-count) }, { merge: true });
    await batch.commit();
  }

  async transcribe(uid: string, req: TranscribeInput & { durationSeconds: number }): Promise<TranscribeResult & { voiceNotesUsed: number }> {
    if (!req.audioBase64 || req.audioBase64.length > MAX_AUDIO_BASE64) throw new AppError("invalid-argument", "The recording is missing or too long.");
    if (!/^audio\//.test(req.mimeType ?? "")) throw new AppError("invalid-argument", "Unsupported audio format.");
    const cfg = await this.config();
    const count = voiceNotesFor(req.durationSeconds, cfg);
    const plan = await this.take(uid, "voice", count, cfg);
    try {
      const reply = await generateWithFallback(this.ai(), cfg.voiceModels,
        [{ audio: { mimeType: req.mimeType, base64: req.audioBase64 } }, { text: transcribePrompt(req) }], { search: false });
      return { ...readTranscribe(reply), voiceNotesUsed: count };
    } catch (e) {
      await this.giveBack(uid, "voice", plan, count);
      throw new AppError("unavailable", "Transcription didn't work this time. Nothing was used; please try again.");
    }
  }

  async research(uid: string, req: ResearchInput): Promise<ResearchResult> {
    if (!req.name?.trim() && !req.company?.trim()) throw new AppError("invalid-argument", "A name or company is needed.");
    const cfg = await this.config();
    const plan = await this.take(uid, "research", 1, cfg);
    try {
      const reply = await generateWithFallback(this.ai(), cfg.researchModels, [{ text: researchPrompt(req) }], { search: true });
      return readResearch(reply, req);
    } catch (e) {
      await this.giveBack(uid, "research", plan, 1);
      throw new AppError("unavailable", "Research didn't work this time. Nothing was used; please try again.");
    }
  }

  // ---------- account, refunds, budget ----------

  /** Deletes everything stored about the user (the sign-in account itself is deleted by the caller). */
  async deleteUserData(uid: string): Promise<void> {
    await this.db.recursiveDelete(this.db.doc(`users/${uid}`));
    const orders = await this.db.collection("orders").where("uid", "==", uid).get();
    const purchases = await this.db.collection("purchases").where("uid", "==", uid).get();
    const batch = this.db.batch();
    orders.docs.forEach((d) => batch.delete(d.ref));
    // Keep the receipt record (so a receipt can't be redeemed twice) but remove who it belonged to.
    purchases.docs.forEach((d) => batch.update(d.ref, { uid: null }));
    await batch.commit();
  }

  /** Google Play says a purchase was refunded / charged back: remove what's left of it. */
  async voided(purchaseToken: string): Promise<boolean> {
    const ref = this.db.doc(`purchases/${hash(purchaseToken)}`);
    const snap = await ref.get();
    if (!snap.exists || snap.get("voided") === true) return false;
    const uid = snap.get("uid") as string | null;
    const batch = this.db.batch();
    if (uid) for (const id of (snap.get("packIds") as string[]) ?? []) {
      batch.set(this.packsRef(uid).doc(id), { researchesLeft: 0, voiceLeft: 0, voided: true }, { merge: true });
    }
    batch.update(ref, { voided: true, voidedAt: Timestamp.fromMillis(this.now()) });
    await batch.commit();
    return true;
  }

  /** Budget alert from Google Cloud Billing: pause AI while this month's cost is at or above the limit. */
  async budgetAlert(msg: { costAmount?: number; budgetAmount?: number; costIntervalStart?: string }): Promise<boolean> {
    const cfg = await this.config();
    const limit = cfg.monthlyBudget > 0 ? cfg.monthlyBudget : msg.budgetAmount ?? Infinity;
    const paused = (msg.costAmount ?? 0) >= limit;
    await this.db.doc("config/budget").set({
      paused, cost: msg.costAmount ?? 0, limit, interval: msg.costIntervalStart ?? null, updatedAt: Timestamp.fromMillis(this.now()),
    });
    return paused;
  }
}

function wrap<T>(f: () => T): T {
  try {
    return f();
  } catch (e) {
    if (e instanceof LedgerError) throw new AppError(e.code, e.message);
    throw e;
  }
}

/**
 * [quantity] is the number of packs actually paid (product size × quantity in Google Play's sheet).
 * More packs than chosen → the extra room
 * becomes voice notes; fewer → researches are kept first, up to what the packs hold.
 */
export function fitToQuantity(order: Split, quantity: number, cfg: AppConfig): Split {
  const q = Math.max(1, Math.min(quantity || 1, cfg.maxPacksPerPurchase * 10));
  if (q === order.packs) return order;
  const perPack = cfg.researchesPerPack * cfg.voicePerResearch;
  const capacity = q * perPack;
  const researches = Math.min(order.researches, Math.floor(capacity / cfg.voicePerResearch));
  return { packs: q, researches, voiceNotes: capacity - researches * cfg.voicePerResearch };
}
