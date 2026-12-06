/** Pure rules for AI card reading: Dubai dates, rolling daily cap, per-user allowance, cost. */
import { describe, expect, it } from "vitest";
import { allowed, budgetCheck, costOf, dubaiDate, LIMIT_DEFAULTS } from "../src/cardread";
import { limitsFrom } from "../src/remoteconfig";

const L = LIMIT_DEFAULTS;
const at = (iso: string) => Date.parse(iso);
const DAY = 86_400_000;

describe("Dubai dates", () => {
  it("21:00 UTC is already the next day in Dubai", () => {
    expect(dubaiDate(at("2026-12-06T19:59:00Z"))).toBe("2026-12-06");
    expect(dubaiDate(at("2026-12-06T20:00:00Z"))).toBe("2026-12-07");
  });
});

describe("rolling daily cap ($7 over 7–13 Dec)", () => {
  it("first day: $1 a day", () => {
    const b = budgetCheck(L, { spentBeforeToday: 0, spentToday: 0.5 }, at("2026-12-07T08:00:00Z"));
    expect(b.cap).toBeCloseTo(1);
    expect(b.reason).toBeNull();
  });
  it("money not spent rolls over to the days left", () => {
    // 10 Dec: $1 spent so far, 4 days left → $1.50 a day
    const b = budgetCheck(L, { spentBeforeToday: 1, spentToday: 0 }, at("2026-12-10T08:00:00Z"));
    expect(b.cap).toBeCloseTo(1.5);
  });
  it("stops for the day at the cap", () => {
    expect(budgetCheck(L, { spentBeforeToday: 0, spentToday: 1 }, at("2026-12-07T08:00:00Z")).reason).toBe("cap");
  });
  it("stops when the budget is used up, and outside the dates", () => {
    expect(budgetCheck(L, { spentBeforeToday: 7, spentToday: 0 }, at("2026-12-12T08:00:00Z")).reason).toBe("budget");
    expect(budgetCheck(L, { spentBeforeToday: 0, spentToday: 0 }, at("2026-12-06T08:00:00Z")).reason).toBe("budget");
    expect(budgetCheck(L, { spentBeforeToday: 0, spentToday: 0 }, at("2026-12-13T21:00:00Z")).reason).toBe("budget");
  });
  it("last day gets everything left", () => {
    expect(budgetCheck(L, { spentBeforeToday: 3, spentToday: 0 }, at("2026-12-13T08:00:00Z")).cap).toBeCloseTo(4);
  });
});

describe("per-user allowance", () => {
  const now = at("2026-12-08T08:00:00Z");
  const free = { pass: null };
  it("free: 60 in the first 30 days", () => {
    expect(allowed(L, { firstAiAt: now - DAY, total: 59, month: 59, pass: 0 }, free, {}, now)).toBe(true);
    expect(allowed(L, { firstAiAt: now - DAY, total: 60, month: 60, pass: 0 }, free, {}, now)).toBe(false);
  });
  it("free: then 10 a month", () => {
    expect(allowed(L, { firstAiAt: now - 31 * DAY, total: 80, month: 9, pass: 0 }, free, {}, now)).toBe(true);
    expect(allowed(L, { firstAiAt: now - 31 * DAY, total: 80, month: 10, pass: 0 }, free, {}, now)).toBe(false);
  });
  it("Event Pass / promo: 300 during the pass", () => {
    const plan = { pass: { id: "GITEX26_x", since: now - DAY } };
    expect(allowed(L, { firstAiAt: now, total: 299, month: 0, pass: 299 }, plan, {}, now)).toBe(true);
    expect(allowed(L, { firstAiAt: now, total: 300, month: 0, pass: 300 }, plan, {}, now)).toBe(false);
  });
  it("the owner's aiLimit replaces the allowance", () => {
    expect(allowed(L, { firstAiAt: now, total: 5, month: 5, pass: 0 }, free, { aiLimit: 5 }, now)).toBe(false);
    expect(allowed(L, { firstAiAt: now, total: 100, month: 100, pass: 0 }, free, { aiLimit: 500 }, now)).toBe(true);
  });
});

describe("cost and Remote Config", () => {
  it("prices Haiku tokens", () => {
    expect(costOf({ input_tokens: 2000, output_tokens: 400 })).toBeCloseTo(0.0004);
  });
  it("reads console values and keeps defaults for bad ones", () => {
    const l = limitsFrom({ free_ai_scans_per_month: "20", event_pass_ai_fair_use: "abc", ai_scan_enabled: "false", ai_budget_end: "13 Dec" });
    expect(l.free_ai_scans_per_month).toBe(20);
    expect(l.event_pass_ai_fair_use).toBe(300);
    expect(l.ai_scan_enabled).toBe(false);
    expect(l.ai_budget_end).toBe("2026-12-13");
  });
});
