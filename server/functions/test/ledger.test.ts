import { describe, expect, it } from "vitest";
import { DEFAULTS, withDefaults } from "../src/config";
import { addMonths, planDeduction, planPurchase, totals, voiceNotesFor } from "../src/ledger";
import { fitToQuantity } from "../src/handlers";

const cfg = DEFAULTS;

describe("planPurchase (slider rule 1 research = 5 voice notes, 30 researches per pack)", () => {
  it("default pack: 20 researches + 50 voice notes fits one pack exactly", () => {
    expect(planPurchase({ researches: 20, voiceNotes: 50 }, cfg)).toEqual({ packs: 1, researches: 20, voiceNotes: 50 });
  });
  it("all research: 30 researches is one pack", () => {
    expect(planPurchase({ researches: 30, voiceNotes: 0 }, cfg)).toEqual({ packs: 1, researches: 30, voiceNotes: 0 });
  });
  it("all voice: 150 voice notes is one pack", () => {
    expect(planPurchase({ researches: 0, voiceNotes: 150 }, cfg)).toEqual({ packs: 1, researches: 0, voiceNotes: 150 });
  });
  it("room left in the last pack becomes voice notes (40 R + 20 V needs 2 packs, adds 80 V)", () => {
    expect(planPurchase({ researches: 40, voiceNotes: 20 }, cfg)).toEqual({ packs: 2, researches: 40, voiceNotes: 100 });
  });
  it("100 researches + 100 voice notes = 4 packs", () => {
    const s = planPurchase({ researches: 100, voiceNotes: 100 }, cfg);
    expect(s.packs).toBe(4);
    expect(s.researches).toBe(100);
    expect(s.voiceNotes).toBe(4 * 150 - 100 * 5);
  });
  it("more packs than needed is allowed; fewer is not", () => {
    expect(planPurchase({ researches: 10, voiceNotes: 0, packs: 3 }, cfg).voiceNotes).toBe(3 * 150 - 50);
    expect(() => planPurchase({ researches: 31, voiceNotes: 0, packs: 1 }, cfg)).toThrow(/needs 2/);
  });
  it("at most 10 packs per purchase", () => {
    expect(() => planPurchase({ researches: 301, voiceNotes: 0 }, cfg)).toThrow(/At most 10/);
  });
  it("rejects empty, negative and fractional choices", () => {
    expect(() => planPurchase({ researches: 0, voiceNotes: 0 }, cfg)).toThrow();
    expect(() => planPurchase({ researches: -1, voiceNotes: 10 }, cfg)).toThrow();
    expect(() => planPurchase({ researches: 1.5, voiceNotes: 0 }, cfg)).toThrow();
  });
});

describe("fitToQuantity (user changed the quantity in Google Play's sheet)", () => {
  it("same quantity keeps the choice", () => {
    expect(fitToQuantity({ packs: 2, researches: 40, voiceNotes: 100 }, 2, cfg)).toEqual({ packs: 2, researches: 40, voiceNotes: 100 });
  });
  it("more packs: extra room becomes voice notes", () => {
    expect(fitToQuantity({ packs: 1, researches: 20, voiceNotes: 50 }, 2, cfg)).toEqual({ packs: 2, researches: 20, voiceNotes: 200 });
  });
  it("fewer packs: researches first, up to capacity", () => {
    expect(fitToQuantity({ packs: 3, researches: 80, voiceNotes: 50 }, 2, cfg)).toEqual({ packs: 2, researches: 60, voiceNotes: 0 });
  });
});

describe("voice notes per recording", () => {
  it("up to 1 minute is one note; each started minute counts as one more", () => {
    expect(voiceNotesFor(30, cfg)).toBe(1);
    expect(voiceNotesFor(60, cfg)).toBe(1);
    expect(voiceNotesFor(61, cfg)).toBe(2);
    expect(voiceNotesFor(150, cfg)).toBe(3);
    expect(voiceNotesFor(0, cfg)).toBe(1);
  });
});

describe("deduction and totals", () => {
  const now = Date.UTC(2026, 10, 27);
  const packs = [
    { id: "late", researchesLeft: 10, voiceLeft: 10, expiresAt: now + 300 * 86_400_000 },
    { id: "soon", researchesLeft: 2, voiceLeft: 0, expiresAt: now + 10 * 86_400_000 },
    { id: "gone", researchesLeft: 50, voiceLeft: 50, expiresAt: now - 1 },
  ];
  it("uses the pack that expires first, and ignores expired packs", () => {
    expect([...planDeduction(packs, "research", 3, now)]).toEqual([["soon", 2], ["late", 1]]);
  });
  it("throws when there isn't enough", () => {
    expect(() => planDeduction(packs, "research", 13, now)).toThrow(/No researches left/);
    expect(() => planDeduction(packs, "voice", 11, now)).toThrow(/No voice notes left/);
  });
  it("totals skip expired packs and report the next expiry", () => {
    expect(totals(packs, now)).toEqual({ researches: 12, voiceNotes: 10, nextExpiry: now + 10 * 86_400_000 });
  });
});

describe("dates and config", () => {
  it("adds calendar months, clamping to the month's last day", () => {
    expect(new Date(addMonths(Date.UTC(2026, 0, 31), 1)).toISOString().slice(0, 10)).toBe("2026-02-28");
    expect(new Date(addMonths(Date.UTC(2026, 10, 27), 12)).toISOString().slice(0, 10)).toBe("2027-11-27");
  });
  it("bad values typed in the console fall back to safe defaults", () => {
    const c = withDefaults({ expiryMonths: 0, voiceModels: [], researchesPerPack: -3 } as never);
    expect(c.expiryMonths).toBe(12);
    expect(c.voiceModels.length).toBeGreaterThan(0);
    expect(c.researchesPerPack).toBe(30);
  });
});
