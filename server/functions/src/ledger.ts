/**
 * Pure rules for AI Packs (no Firestore, easy to test):
 * - a pack holds `researchesPerPack` research-equivalents; 1 research = `voicePerResearch` voice notes
 * - a purchase is a whole number of packs; room left in the last pack becomes extra voice notes
 * - usage takes from the pack that expires first
 */
import { AppConfig } from "./config";

export interface Split {
  packs: number;
  researches: number;
  voiceNotes: number;
}

export class LedgerError extends Error {
  constructor(public code: "invalid-argument" | "resource-exhausted" | "failed-precondition", message: string) {
    super(message);
  }
}

/**
 * Validates the slider choice and fills the room left in the last pack with voice notes.
 * `packs` may be more than needed (the user chose more packs); it may not be less.
 */
export function planPurchase(requested: { researches: number; voiceNotes: number; packs?: number }, cfg: AppConfig): Split {
  const r = requested.researches;
  const v = requested.voiceNotes;
  if (!Number.isInteger(r) || !Number.isInteger(v) || r < 0 || v < 0) {
    throw new LedgerError("invalid-argument", "Researches and voice notes must be whole numbers, 0 or more.");
  }
  if (r === 0 && v === 0) throw new LedgerError("invalid-argument", "Choose at least one research or voice note.");
  const perPack = cfg.researchesPerPack * cfg.voicePerResearch; // in voice-note units
  const units = r * cfg.voicePerResearch + v;
  const needed = Math.max(1, Math.ceil(units / perPack));
  const packs = requested.packs ?? needed;
  if (!Number.isInteger(packs) || packs < needed) {
    throw new LedgerError("invalid-argument", `This choice needs ${needed} pack(s).`);
  }
  if (packs > cfg.maxPacksPerPurchase) {
    throw new LedgerError("invalid-argument", `At most ${cfg.maxPacksPerPurchase} packs per purchase.`);
  }
  const room = packs * perPack - units;
  return { packs, researches: r, voiceNotes: v + room };
}

/** Voice notes charged for a recording: one per started `voiceNoteSeconds`, at least one. */
export function voiceNotesFor(durationSeconds: number, cfg: AppConfig): number {
  if (!(durationSeconds > 0)) return 1;
  return Math.max(1, Math.ceil(durationSeconds / cfg.voiceNoteSeconds));
}

export interface PackBalance {
  id: string;
  researchesLeft: number;
  voiceLeft: number;
  /** Milliseconds since epoch. */
  expiresAt: number;
}

export interface Totals {
  researches: number;
  voiceNotes: number;
  /** When the next research / voice note expires, if any. */
  nextExpiry: number | null;
}

export function totals(packs: PackBalance[], now: number): Totals {
  const live = packs.filter((p) => p.expiresAt > now);
  const withUnits = live.filter((p) => p.researchesLeft > 0 || p.voiceLeft > 0);
  return {
    researches: live.reduce((a, p) => a + p.researchesLeft, 0),
    voiceNotes: live.reduce((a, p) => a + p.voiceLeft, 0),
    nextExpiry: withUnits.length ? Math.min(...withUnits.map((p) => p.expiresAt)) : null,
  };
}

/**
 * Which packs to take `count` researches or voice notes from: soonest expiry first.
 * Returns the per-pack amounts, or throws if there aren't enough.
 */
export function planDeduction(packs: PackBalance[], kind: "research" | "voice", count: number, now: number): Map<string, number> {
  const field = kind === "research" ? "researchesLeft" : "voiceLeft";
  const live = packs.filter((p) => p.expiresAt > now && p[field] > 0).sort((a, b) => a.expiresAt - b.expiresAt);
  const out = new Map<string, number>();
  let left = count;
  for (const p of live) {
    if (left <= 0) break;
    const take = Math.min(left, p[field]);
    out.set(p.id, take);
    left -= take;
  }
  if (left > 0) {
    throw new LedgerError(
      "resource-exhausted",
      kind === "research" ? "No researches left. Buy an AI Pack to continue." : "No voice notes left. Buy an AI Pack to continue.",
    );
  }
  return out;
}

/** Adds months the calendar way (31 Jan + 1 month = 28/29 Feb). */
export function addMonths(ms: number, months: number): number {
  const d = new Date(ms);
  const day = d.getUTCDate();
  d.setUTCDate(1);
  d.setUTCMonth(d.getUTCMonth() + months);
  const last = new Date(Date.UTC(d.getUTCFullYear(), d.getUTCMonth() + 1, 0)).getUTCDate();
  d.setUTCDate(Math.min(day, last));
  return d.getTime();
}

export function dayKey(ms: number): string {
  return new Date(ms).toISOString().slice(0, 10).replace(/-/g, "");
}
