/** Firestore rules: a user reads only their own balances and can never change them. */
import { readFileSync } from "fs";
import { afterAll, beforeAll, describe, it } from "vitest";
import { assertFails, assertSucceeds, initializeTestEnvironment, RulesTestEnvironment } from "@firebase/rules-unit-testing";

let env: RulesTestEnvironment;
beforeAll(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-maxility-rules",
    firestore: { rules: readFileSync(__dirname + "/../../firestore.rules", "utf8"), host: "127.0.0.1", port: 8080 },
  });
  await env.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc("users/alice/packs/p1").set({ researchesLeft: 3 });
    await ctx.firestore().doc("users/bob/packs/p1").set({ researchesLeft: 3 });
    await ctx.firestore().doc("config/app").set({ aiPaused: false });
  });
});
afterAll(async () => { await env.cleanup(); });

describe("firestore.rules", () => {
  it("a user reads their own packs", async () => {
    await assertSucceeds(env.authenticatedContext("alice").firestore().doc("users/alice/packs/p1").get());
  });
  it("but not someone else's, and not while signed out", async () => {
    await assertFails(env.authenticatedContext("alice").firestore().doc("users/bob/packs/p1").get());
    await assertFails(env.unauthenticatedContext().firestore().doc("users/alice/packs/p1").get());
  });
  it("nobody can change balances or settings from the app", async () => {
    await assertFails(env.authenticatedContext("alice").firestore().doc("users/alice/packs/p1").update({ researchesLeft: 999 }));
    await assertFails(env.authenticatedContext("alice").firestore().doc("users/alice/packs/p2").set({ researchesLeft: 999 }));
    await assertFails(env.authenticatedContext("alice").firestore().doc("config/app").set({ aiPaused: true }));
    await assertFails(env.authenticatedContext("alice").firestore().doc("config/app").get());
  });
});
