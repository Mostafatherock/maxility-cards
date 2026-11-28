/**
 * Settings the owner can change without an app update, kept in Firestore at config/app
 * (edit them in the Firebase console → Firestore → config → app). Missing fields use these defaults.
 */
export interface AppConfig {
  /** How long a bought AI Pack lasts (months). Applies to packs bought after a change. */
  expiryMonths: number;
  /** How long the premium starter allowance lasts (days). */
  starterDays: number;
  starterResearches: number;
  starterVoiceNotes: number;
  /** One pack = this many researches (or the same value in voice notes, see voicePerResearch). */
  researchesPerPack: number;
  /** Slider rule: 1 research = this many voice notes. */
  voicePerResearch: number;
  maxPacksPerPurchase: number;
  /** A voice note is up to this many seconds; a longer one counts as more notes. */
  voiceNoteSeconds: number;
  /** Per user per day, so one person can't run up the bill. */
  dailyResearchLimit: number;
  dailyVoiceLimit: number;
  /** Models tried in order; if one fails or is retired the next is used. */
  voiceModels: string[];
  researchModels: string[];
  /** Kill switch: true pauses all AI (set by hand or by the budget guard). */
  aiPaused: boolean;
  /** Budget guard pauses AI when the month's Google Cloud cost reaches this (in the billing currency). */
  monthlyBudget: number;
  /**
   * Google Play products for 1–10 packs are named prefix + count ("ai_pack_1" … "ai_pack_10"), each priced
   * at count × $4.99, so the user pays for exactly the packs chosen with the sliders.
   */
  aiPackProductPrefix: string;
  /** Plans that come with the starter allowance. */
  starterProducts: string[];
  /**
   * Admin accounts (Firebase Authentication user IDs, not emails): AI is not taken from packs and the app
   * unlocks every paid feature. The daily limits, the kill switch and the budget guard still apply.
   */
  admins: string[];
}

export const DEFAULTS: AppConfig = {
  expiryMonths: 12,
  starterDays: 30,
  starterResearches: 3,
  starterVoiceNotes: 3,
  researchesPerPack: 30,
  voicePerResearch: 5,
  maxPacksPerPurchase: 10,
  voiceNoteSeconds: 60,
  dailyResearchLimit: 40,
  dailyVoiceLimit: 120,
  voiceModels: ["gemini-2.5-flash", "gemini-2.5-flash-lite"],
  researchModels: ["gemini-2.5-flash", "gemini-2.5-flash-lite"],
  aiPaused: false,
  monthlyBudget: 50,
  aiPackProductPrefix: "ai_pack_",
  starterProducts: ["event_pass", "pro_yearly", "lifetime"],
  admins: [],
};

export const PACKAGE_NAME = "com.maxility.cards";
export const REGION = "europe-west1";

export function withDefaults(stored: Partial<AppConfig> | undefined): AppConfig {
  const c = { ...DEFAULTS, ...(stored ?? {}) } as AppConfig;
  // Guard against typos in the console: never let a bad value give AI away or block it entirely.
  if (!(c.expiryMonths >= 1 && c.expiryMonths <= 60)) c.expiryMonths = DEFAULTS.expiryMonths;
  if (!(c.researchesPerPack >= 1)) c.researchesPerPack = DEFAULTS.researchesPerPack;
  if (!(c.voicePerResearch >= 1)) c.voicePerResearch = DEFAULTS.voicePerResearch;
  if (!(c.maxPacksPerPurchase >= 1)) c.maxPacksPerPurchase = DEFAULTS.maxPacksPerPurchase;
  if (!(c.voiceNoteSeconds >= 30)) c.voiceNoteSeconds = DEFAULTS.voiceNoteSeconds;
  if (!Array.isArray(c.admins)) c.admins = [];
  if (!Array.isArray(c.voiceModels) || c.voiceModels.length === 0) c.voiceModels = DEFAULTS.voiceModels;
  if (!Array.isArray(c.researchModels) || c.researchModels.length === 0) c.researchModels = DEFAULTS.researchModels;
  return c;
}
