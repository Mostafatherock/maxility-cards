/** Firestore rules for promo codes (once per phone, limited uses, end date) and the feedback form. */
import { readFileSync } from "fs";
import { afterAll, beforeAll, describe, it } from "vitest";
import { assertFails, assertSucceeds, initializeTestEnvironment, RulesTestEnvironment } from "@firebase/rules-unit-testing";
import { doc, getDoc, runTransaction, serverTimestamp, addDoc, collection, Timestamp, Firestore } from "firebase/firestore";

let env: RulesTestEnvironment;
beforeAll(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-maxility-promo",
    firestore: { rules: readFileSync(__dirname + "/../../firestore.rules", "utf8"), host: "127.0.0.1", port: 8080 },
  });
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc("promoCodes/LAUNCH").set({ days: 30, maxUses: 2, uses: 0, active: true });
    await db.doc("promoCodes/OFF").set({ days: 30, maxUses: 5, uses: 0, active: false });
    await db.doc("promoCodes/OLD").set({ days: 30, maxUses: 5, uses: 0, active: true, endsAt: Timestamp.fromMillis(Date.now() - 86400000) });
  });
});
afterAll(async () => { await env.cleanup(); });

/** What the app does (billing/Promo.kt). */
function redeem(db: Firestore, uid: string, code: string, phone: string, extra: Record<string, unknown> = {}) {
  const codeRef = doc(db, "promoCodes", code);
  const id = code + "_" + phone;
  const red = doc(db, "promoRedemptions", id);
  return runTransaction(db, async (tx) => {
    const c = await tx.get(codeRef);
    tx.update(codeRef, { uses: (c.data()?.uses ?? 0) + 1, last: id, ...extra });
    tx.set(red, { code, uid, at: serverTimestamp(), app: "1.0.1", model: "Pixel" });
  });
}

describe("promo codes", () => {
  it("a phone reads a code by name, but can't list them", async () => {
    const db = env.authenticatedContext("anon1").firestore();
    await assertSucceeds(getDoc(doc(db as any, "promoCodes/LAUNCH")));
    await assertFails((db as any).collection("promoCodes").get());
    await assertFails(env.unauthenticatedContext().firestore().doc("promoCodes/LAUNCH").get());
  });
  it("redeems once per phone", async () => {
    const db = env.authenticatedContext("anon1").firestore() as any;
    await assertSucceeds(redeem(db, "anon1", "LAUNCH", "aaaa1111"));
    await assertFails(redeem(db, "anon1", "LAUNCH", "aaaa1111"));
    // a new anonymous account on the same phone (reinstall) still can't
    const db2 = env.authenticatedContext("anon2").firestore() as any;
    await assertFails(redeem(db2, "anon2", "LAUNCH", "aaaa1111"));
  });
  it("stops at maxUses", async () => {
    const db = env.authenticatedContext("anon3").firestore() as any;
    await assertSucceeds(redeem(db, "anon3", "LAUNCH", "bbbb2222"));
    await assertFails(redeem(db, "anon3", "LAUNCH", "cccc3333"));
  });
  it("refuses switched-off and expired codes", async () => {
    const db = env.authenticatedContext("anon4").firestore() as any;
    await assertFails(redeem(db, "anon4", "OFF", "dddd4444"));
    await assertFails(redeem(db, "anon4", "OLD", "dddd4444"));
  });
  it("can't change days or uses any other way", async () => {
    const db = env.authenticatedContext("anon5").firestore() as any;
    await assertFails(redeem(db, "anon5", "OFF", "eeee5555", { active: true }));
    await assertFails(db.doc("promoCodes/OFF").update({ uses: 0 }));
    await assertFails(db.doc("promoCodes/NEW").set({ days: 999, maxUses: 999, uses: 0, active: true }));
    await assertFails(db.doc("promoRedemptions/OFF_eeee5555").set({ code: "OFF", uid: "anon5", at: serverTimestamp(), app: "1", model: "x" }));
  });
});

describe("feedback", () => {
  it("anyone with the anonymous account can send, nobody can read", async () => {
    const db = env.authenticatedContext("anon6").firestore() as any;
    await assertSucceeds(addDoc(collection(db, "feedback"), {
      message: "Great app", email: "", uid: "anon6", at: serverTimestamp(), app: "1.0.1", edition: "store", android: "15", model: "Pixel", language: "en",
    }));
    await assertFails(addDoc(collection(db, "feedback"), { message: "", email: "", uid: "anon6", at: serverTimestamp() }));
    await assertFails(addDoc(collection(db, "feedback"), { message: "hi", email: "", uid: "someone-else", at: serverTimestamp() }));
    await assertFails(db.collection("feedback").get());
    await assertFails(addDoc(collection(env.unauthenticatedContext().firestore() as any, "feedback"), { message: "hi", email: "", uid: "x", at: serverTimestamp() }));
  });
});
