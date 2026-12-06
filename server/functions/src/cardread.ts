/**
 * AI card reading (app-server-48/49/50): the photo of a business card goes to Claude Haiku, which returns
 * the contact fields. Pure rules here (limits, budget, cost; no Firestore) so they are easy to test.
 *
 * Limits come from Remote Config (the same values the app reads), see [Limits] and remoteconfig.ts.
 */
import Anthropic from "@anthropic-ai/sdk";
import { zodOutputFormat } from "@anthropic-ai/sdk/helpers/zod";
import * as z from "zod/v4";

export const CARD_MODEL = "claude-haiku-5-5";
/** US dollars per million tokens (Claude Haiku 5.5, prompts up to 100K tokens; a card photo is ~2K). */
export const PRICE_IN_PER_M = 0.10;
export const PRICE_OUT_PER_M = 0.50;
/** A photo larger than this is refused (the app sends ~1,500 px JPEGs, ~300 KB). */
export const MAX_IMAGE_BASE64 = 3_000_000;

/** Why a scan used the phone reader instead of AI (logged with every scan). */
export type FallbackReason = "limit" | "cap" | "budget" | "disabled" | "error" | "offline";

/** Remote Config parameters (names as in the console; defaults below are used when one is missing). */
export interface Limits {
  ai_scan_enabled: boolean;
  free_ai_scans_first_30_days: number;
  free_ai_scans_per_month: number;
  event_pass_ai_fair_use: number;
  /** Total AI budget (US dollars) for the period below. */
  ai_budget_usd: number;
  /** First and last day of the budget period, Dubai dates "YYYY-MM-DD" (both included). */
  ai_budget_start: string;
  ai_budget_end: string;
}

export const LIMIT_DEFAULTS: Limits = {
  ai_scan_enabled: true,
  free_ai_scans_first_30_days: 60,
  free_ai_scans_per_month: 10,
  event_pass_ai_fair_use: 300,
  ai_budget_usd: 7,
  ai_budget_start: "2026-12-07",
  ai_budget_end: "2026-12-13",
};

// ---------- Dubai dates (UTC+4, no daylight saving) ----------

const DUBAI_OFFSET_MS = 4 * 3_600_000;
const DAY_MS = 86_400_000;

/** "YYYY-MM-DD" in Dubai. */
export function dubaiDate(ms: number): string {
  return new Date(ms + DUBAI_OFFSET_MS).toISOString().slice(0, 10);
}
/** "YYYY-MM" in Dubai. */
export function dubaiMonth(ms: number): string {
  return dubaiDate(ms).slice(0, 7);
}
/** Days from date a to date b ("YYYY-MM-DD"), b − a. */
function daysBetween(a: string, b: string): number {
  return Math.round((Date.parse(`${b}T00:00:00Z`) - Date.parse(`${a}T00:00:00Z`)) / DAY_MS);
}

// ---------- budget ----------

export interface BudgetState {
  /** Spent in the whole period so far, before today. */
  spentBeforeToday: number;
  spentToday: number;
}

/**
 * Today's allowance = (budget − spent before today) ÷ days left including today, so unspent money rolls
 * over to the remaining days. Returns null when AI may run, or the reason it may not.
 */
export function budgetCheck(lim: Limits, s: BudgetState, now: number): { reason: "cap" | "budget" | null; cap: number } {
  const today = dubaiDate(now);
  if (!/^\d{4}-\d{2}-\d{2}$/.test(lim.ai_budget_start) || !/^\d{4}-\d{2}-\d{2}$/.test(lim.ai_budget_end)) return { reason: "budget", cap: 0 };
  if (today < lim.ai_budget_start || today > lim.ai_budget_end) return { reason: "budget", cap: 0 };
  const left = lim.ai_budget_usd - s.spentBeforeToday;
  if (left <= 0 || s.spentBeforeToday + s.spentToday >= lim.ai_budget_usd) return { reason: "budget", cap: 0 };
  const daysLeft = daysBetween(today, lim.ai_budget_end) + 1;
  const cap = left / daysLeft;
  return { reason: s.spentToday >= cap ? "cap" : null, cap };
}

// ---------- per-user allowance ----------

export interface UserUsage {
  /** First AI scan (ms), null before any. */
  firstAiAt: number | null;
  /** AI scans ever, and in the current Dubai month. */
  total: number;
  month: number;
  /** AI scans during the current Event Pass / promo (counted since it started). */
  pass: number;
}

export interface UserPlan {
  /** An Event Pass or promo code (e.g. GITEX26) running now: its id and when it started. */
  pass: { id: string; since: number } | null;
}

export interface UserOverride {
  aiDisabled?: boolean;
  /** Replaces this user's allowance (counted the same way as the allowance it replaces). */
  aiLimit?: number;
}

/** True when this user may have one more AI scan. */
export function allowed(lim: Limits, u: UserUsage, plan: UserPlan, o: UserOverride, now: number): boolean {
  const custom = typeof o.aiLimit === "number" && o.aiLimit >= 0 ? o.aiLimit : null;
  if (plan.pass) return u.pass < (custom ?? lim.event_pass_ai_fair_use);
  const inFirst30 = u.firstAiAt === null || now - u.firstAiAt < 30 * DAY_MS;
  if (inFirst30) return u.total < (custom ?? lim.free_ai_scans_first_30_days);
  return u.month < (custom ?? lim.free_ai_scans_per_month);
}

export function costOf(usage: { input_tokens: number; output_tokens: number }): number {
  return (usage.input_tokens * PRICE_IN_PER_M + usage.output_tokens * PRICE_OUT_PER_M) / 1_000_000;
}

// ---------- the Claude call ----------

export const CardFields = z.object({
  name: z.string(),
  title: z.string(),
  company: z.string(),
  phones: z.array(z.object({ number: z.string(), label: z.enum(["Mobile", "WhatsApp", "Office", "Direct", "Fax", "Phone", "Home", "Toll-free"]) })),
  emails: z.array(z.string()),
  websites: z.array(z.string()),
  address: z.string(),
  social: z.array(z.string()),
  services: z.string(),
  otherInfo: z.string(),
});
export type CardFields = z.infer<typeof CardFields>;

export const CARD_PROMPT = `This is a photo of a business card. Read it and fill in the fields exactly as printed.
- name: the person's full name (not the company, not a slogan). title: their job title.
- company: the company name; if it only appears in a logo, use the spelling from the email domain or website.
- phones: every phone number with its country code if printed; label from its printed label or icon (Mobile, WhatsApp, Office, Direct, Fax, Home, Toll-free; Phone when unknown).
- emails, websites: every one, without "mailto:" or labels. social: profile links or @handles, with the platform if known (e.g. "instagram.com/name").
- address: the full postal address on one line. services: what the company does, if listed.
- otherInfo: any remaining text that doesn't fit a field (not the fields above repeated).
Use an empty string or empty list when a field isn't on the card. Don't guess or invent anything.`;

export interface CardReadResult {
  fields: CardFields;
  inputTokens: number;
  outputTokens: number;
  cost: number;
  model: string;
}

/** Reads one card photo. Throws when the model fails or declines; the caller falls back to the phone reader. */
export interface CardReaderAi {
  read(imageBase64: string, mediaType: "image/jpeg" | "image/png"): Promise<CardReadResult>;
}

export class ClaudeCardReader implements CardReaderAi {
  private client: Anthropic;
  constructor(apiKey: string) {
    this.client = new Anthropic({ apiKey, timeout: 25_000, maxRetries: 1 });
  }

  async read(imageBase64: string, mediaType: "image/jpeg" | "image/png"): Promise<CardReadResult> {
    const msg = await this.client.messages.parse({
      model: CARD_MODEL,
      max_tokens: 2048,
      // Reading a card is simple: no thinking, lowest effort, cheapest and fastest.
      thinking: { type: "disabled" },
      output_config: { effort: "low", format: zodOutputFormat(CardFields) },
      messages: [{
        role: "user",
        content: [
          { type: "image", source: { type: "base64", media_type: mediaType, data: imageBase64 } },
          { type: "text", text: CARD_PROMPT },
        ],
      }],
    });
    if (msg.stop_reason === "refusal") throw new Error("declined");
    if (msg.stop_reason === "max_tokens") throw new Error("cut off");
    const fields = msg.parsed_output;
    if (!fields) throw new Error("no fields");
    return {
      fields,
      inputTokens: msg.usage.input_tokens,
      outputTokens: msg.usage.output_tokens,
      cost: costOf(msg.usage),
      model: msg.model,
    };
  }
}
