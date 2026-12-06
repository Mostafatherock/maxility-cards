/**
 * AI card reading with limits and a log of every scan (app-server-48/49/50).
 *
 * Firestore (only the server writes; nobody reads from the app):
 *   scans/{id}          { uid, at, reader: ai|phone, reason?, cost, ms, inputTokens, outputTokens, model, app }
 *   aiUsage/{uid}       { firstAiAt, lastAt, total, monthKey, month, passId, pass, phone, cost }
 *   aiUsers/{uid}       set by the owner in the console: { aiDisabled: true } or { aiLimit: 25 }
 *   aiBudget/{start}    { spent, days: { "YYYY-MM-DD": dollars } } for the budget period starting {start}
 */
import { Firestore, FieldValue, Timestamp } from "firebase-admin/firestore";
import { withDefaults, AppConfig } from "./config";
import {
  allowed, budgetCheck, CardFields, CardReaderAi, dubaiDate, dubaiMonth, FallbackReason, Limits, MAX_IMAGE_BASE64,
  UserOverride, UserPlan, UserUsage,
} from "./cardread";
import { AppError } from "./handlers";

export interface ReadCardRequest {
  imageBase64: string;
  mediaType?: string;
  /** App version, for the log. */
  app?: string;
}

export type ReadCardResponse =
  | { reader: "ai"; scanId: string; fields: CardFields }
  | { reader: "phone"; scanId: string; reason: FallbackReason };

export interface LogScanRequest {
  reason: string;
  ms?: number;
  app?: string;
}

const APP_REASONS = new Set<FallbackReason>(["offline", "error", "disabled"]);
const DAY_MS = 86_400_000;

export class ScanService {
  constructor(
    private db: Firestore,
    private ai: () => CardReaderAi,
    private limits: () => Promise<Limits>,
    private now: () => number = Date.now,
  ) {}

  private async appConfig(): Promise<{ cfg: AppConfig; paused: boolean }> {
    const [c, b] = await Promise.all([this.db.doc("config/app").get(), this.db.doc("config/budget").get()]);
    const cfg = withDefaults(c.exists ? (c.data() as Partial<AppConfig>) : undefined);
    return { cfg, paused: cfg.aiPaused || (b.exists && b.get("paused") === true) };
  }

  /** An Event Pass bought (in the last 30 days) or a promo code (e.g. GITEX26) still running. */
  async planOf(uid: string): Promise<UserPlan> {
    const now = this.now();
    let best: { id: string; since: number; until: number } | null = null;
    const redemptions = await this.db.collection("promoRedemptions").where("uid", "==", uid).get();
    for (const r of redemptions.docs) {
      const code = r.get("code") as string | undefined;
      const at = (r.get("at") as Timestamp | undefined)?.toMillis();
      if (!code || !at) continue;
      const c = await this.db.doc(`promoCodes/${code}`).get();
      const days = Number(c.get("days") ?? 0);
      const until = at + days * DAY_MS;
      if (until > now && (!best || until > best.until)) best = { id: r.id, since: at, until };
    }
    const purchases = await this.db.collection("purchases").where("uid", "==", uid).get();
    for (const p of purchases.docs) {
      if (p.get("productId") !== "event_pass" || p.get("voided") === true) continue;
      const at = (p.get("createdAt") as Timestamp | undefined)?.toMillis();
      if (!at) continue;
      const until = at + 30 * DAY_MS;
      if (until > now && (!best || until > best.until)) best = { id: p.id, since: at, until };
    }
    return { pass: best ? { id: best.id, since: best.since } : null };
  }

  private async usageOf(uid: string, plan: UserPlan): Promise<UserUsage> {
    const s = await this.db.doc(`aiUsage/${uid}`).get();
    const month = dubaiMonth(this.now());
    return {
      firstAiAt: (s.get("firstAiAt") as Timestamp | undefined)?.toMillis() ?? null,
      total: s.get("total") ?? 0,
      month: s.get("monthKey") === month ? s.get("month") ?? 0 : 0,
      pass: plan.pass && s.get("passId") === plan.pass.id ? s.get("pass") ?? 0 : 0,
    };
  }

  private async budgetState(lim: Limits) {
    const s = await this.db.doc(`aiBudget/${lim.ai_budget_start}`).get();
    const today = dubaiDate(this.now());
    const spent = (s.get("spent") as number | undefined) ?? 0;
    const spentToday = (s.get(`days.${today}`) as number | undefined) ?? 0;
    return { spentBeforeToday: spent - spentToday, spentToday };
  }

  /** Why AI can't read this scan, or null when it can. */
  async fallbackReason(uid: string, lim: Limits, plan: UserPlan): Promise<FallbackReason | null> {
    const { cfg, paused } = await this.appConfig();
    if (!lim.ai_scan_enabled || paused) return "disabled";
    const o = await this.db.doc(`aiUsers/${uid}`).get();
    const override: UserOverride = o.exists ? (o.data() as UserOverride) : {};
    if (override.aiDisabled === true) return "disabled";
    if (!cfg.admins.includes(uid)) {
      const usage = await this.usageOf(uid, plan);
      if (!allowed(lim, usage, plan, override, this.now())) return "limit";
    }
    const b = budgetCheck(lim, await this.budgetState(lim), this.now());
    return b.reason;
  }

  async readCard(uid: string, req: ReadCardRequest): Promise<ReadCardResponse> {
    const image = req?.imageBase64;
    if (typeof image !== "string" || image.length < 100 || image.length > MAX_IMAGE_BASE64) {
      throw new AppError("invalid-argument", "The photo is missing or too large.");
    }
    const mediaType = req.mediaType === "image/png" ? "image/png" : "image/jpeg";
    const app = typeof req.app === "string" ? req.app.slice(0, 40) : "";
    const lim = await this.limits();
    const plan = await this.planOf(uid);
    const reason = await this.fallbackReason(uid, lim, plan);
    if (reason) return { reader: "phone", reason, scanId: await this.logPhone(uid, reason, 0, app) };

    const started = this.now();
    let result;
    try {
      result = await this.ai().read(image, mediaType);
    } catch {
      return { reader: "phone", reason: "error", scanId: await this.logPhone(uid, "error", this.now() - started, app) };
    }
    const ms = this.now() - started;
    const now = this.now();
    const scanRef = this.db.collection("scans").doc();
    const month = dubaiMonth(now);
    const usageRef = this.db.doc(`aiUsage/${uid}`);
    await this.db.runTransaction(async (tx) => {
      const u = await tx.get(usageRef);
      const sameMonth = u.get("monthKey") === month;
      const samePass = plan.pass !== null && u.get("passId") === plan.pass.id;
      tx.set(usageRef, {
        firstAiAt: u.get("firstAiAt") ?? Timestamp.fromMillis(now),
        lastAt: Timestamp.fromMillis(now),
        total: FieldValue.increment(1),
        monthKey: month,
        month: sameMonth ? FieldValue.increment(1) : 1,
        passId: plan.pass?.id ?? null,
        pass: plan.pass ? (samePass ? FieldValue.increment(1) : 1) : 0,
        cost: FieldValue.increment(result.cost),
      }, { merge: true });
      tx.set(scanRef, {
        uid, at: Timestamp.fromMillis(now), reader: "ai", cost: result.cost, ms,
        inputTokens: result.inputTokens, outputTokens: result.outputTokens, model: result.model, app,
      });
      tx.set(this.db.doc(`aiBudget/${lim.ai_budget_start}`), {
        spent: FieldValue.increment(result.cost),
        days: { [dubaiDate(now)]: FieldValue.increment(result.cost) },
        end: lim.ai_budget_end, budget: lim.ai_budget_usd,
      }, { merge: true });
    });
    return { reader: "ai", scanId: scanRef.id, fields: result.fields };
  }

  /** A scan the app read on the phone without asking the server (no internet, the call failed, AI switched off). */
  async logScan(uid: string, req: LogScanRequest): Promise<{ scanId: string }> {
    const reason = req?.reason as FallbackReason;
    if (!APP_REASONS.has(reason)) throw new AppError("invalid-argument", "Unknown reason.");
    const ms = Number.isFinite(req.ms) ? Math.max(0, Math.min(Number(req.ms), 600_000)) : 0;
    const app = typeof req.app === "string" ? req.app.slice(0, 40) : "";
    return { scanId: await this.logPhone(uid, reason, ms, app, true) };
  }

  private async logPhone(uid: string, reason: FallbackReason, ms: number, app: string, fromApp = false): Promise<string> {
    const now = Timestamp.fromMillis(this.now());
    const ref = this.db.collection("scans").doc();
    const batch = this.db.batch();
    batch.set(ref, { uid, at: now, reader: "phone", reason, cost: 0, ms, app, ...(fromApp ? { reportedByApp: true } : {}) });
    batch.set(this.db.doc(`aiUsage/${uid}`), { phone: FieldValue.increment(1), lastAt: now }, { merge: true });
    await batch.commit();
    return ref.id;
  }

  /** Account deletion: remove the counters and the owner's setting; keep scans for totals but without the user. */
  async deleteUser(uid: string): Promise<void> {
    const scans = await this.db.collection("scans").where("uid", "==", uid).get();
    const writer = this.db.bulkWriter();
    scans.docs.forEach((d) => writer.update(d.ref, { uid: null }));
    writer.delete(this.db.doc(`aiUsage/${uid}`));
    await writer.close();
  }
}
