/**
 * Reads the app's Remote Config template (the same parameters the app fetches), so the server's limits
 * always match what the app shows. Cached for 5 minutes; any missing or bad value uses LIMIT_DEFAULTS.
 */
import { getRemoteConfig } from "firebase-admin/remote-config";
import { logger } from "firebase-functions/v2";
import { LIMIT_DEFAULTS, Limits } from "./cardread";

type Raw = Record<string, string | undefined>;

/** Turns the console's string values into Limits, keeping the default for anything missing or invalid. */
export function limitsFrom(raw: Raw): Limits {
  const out: Limits = { ...LIMIT_DEFAULTS };
  const num = (k: keyof Limits) => {
    const v = raw[k];
    if (v === undefined || v.trim() === "") return;
    const n = Number(v);
    if (Number.isFinite(n) && n >= 0) (out as unknown as Record<string, unknown>)[k] = n;
  };
  num("free_ai_scans_first_30_days");
  num("free_ai_scans_per_month");
  num("event_pass_ai_fair_use");
  num("ai_budget_usd");
  const en = raw.ai_scan_enabled?.trim().toLowerCase();
  if (en === "true" || en === "false") out.ai_scan_enabled = en === "true";
  for (const k of ["ai_budget_start", "ai_budget_end"] as const) {
    const v = raw[k]?.trim();
    if (v && /^\d{4}-\d{2}-\d{2}$/.test(v)) out[k] = v;
  }
  return out;
}

let cache: { at: number; limits: Limits } | null = null;

export async function loadLimits(now = Date.now()): Promise<Limits> {
  if (cache && now - cache.at < 5 * 60_000) return cache.limits;
  try {
    const t = await getRemoteConfig().getTemplate();
    const raw: Raw = {};
    for (const [k, p] of Object.entries(t.parameters)) {
      const d = p.defaultValue as { value?: string } | undefined;
      if (d && typeof d.value === "string") raw[k] = d.value;
    }
    cache = { at: now, limits: limitsFrom(raw) };
  } catch (e) {
    logger.warn("Remote Config not readable, using defaults", e);
    cache = { at: now, limits: cache?.limits ?? { ...LIMIT_DEFAULTS } };
  }
  return cache.limits;
}
