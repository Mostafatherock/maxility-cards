/**
 * Maxility Cards AI server (Firebase Cloud Functions, region europe-west1).
 * Every function needs a signed-in user (email link or Google; readCard/logScan accept the anonymous account) and, when deployed, App Check
 * (only the real app can call). See server/README.md for setup and deployment.
 */
import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore } from "firebase-admin/firestore";
import { setGlobalOptions } from "firebase-functions/v2/options";
import { CallableRequest, HttpsError, onCall } from "firebase-functions/v2/https";
import { onMessagePublished } from "firebase-functions/v2/pubsub";
import { defineSecret } from "firebase-functions/params";
import { logger } from "firebase-functions/v2";
import { REGION } from "./config";
import { AppError, Server } from "./handlers";
import { GooglePlayVerifier } from "./play";
import { GeminiClient } from "./gemini";
import { checkCard } from "./cardcheck";
import { ClaudeCardReader } from "./cardread";
import { loadLimits } from "./remoteconfig";
import { ScanService, ReadCardRequest, LogScanRequest } from "./scans";

initializeApp();
setGlobalOptions({ region: REGION, maxInstances: 10 });

/**
 * transcribe and research need GEMINI_API_KEY in Secret Manager. The Firebase CLI asks for every secret the code
 * declares, even with --only, so a deploy that leaves those two out sets SKIP_GEMINI=1 (server-deploy.yml) and the
 * secret isn't declared. Deployed functions always run without SKIP_GEMINI, so nothing changes at run time.
 */
const GEMINI_API_KEY = process.env.SKIP_GEMINI === "1" ? null : defineSecret("GEMINI_API_KEY");
/** Claude key (Anthropic "Public beta" workspace), in Google Cloud Secret Manager. Never in the app. */
const ANTHROPIC_API_KEY = defineSecret("ANTHROPIC_API_KEY");
/** In production only the real app (App Check) may call; the local emulator skips the check. */
const ENFORCE_APP_CHECK = process.env.FUNCTIONS_EMULATOR !== "true";

let server: Server | null = null;
function srv(): Server {
  if (!server) server = new Server(getFirestore(), new GooglePlayVerifier(), () => new GeminiClient(GEMINI_API_KEY?.value() ?? ""));
  return server;
}

let scans: ScanService | null = null;
function scanSrv(): ScanService {
  if (!scans) scans = new ScanService(getFirestore(), () => new ClaudeCardReader(ANTHROPIC_API_KEY.value()), () => loadLimits());
  return scans;
}

function uidOf(req: CallableRequest<unknown>): string {
  const uid = req.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Please sign in to use AI features.");
  return uid;
}

/** Turns our errors into the error codes the app understands; hides everything else. */
async function run<T>(name: string, f: () => Promise<T>): Promise<T> {
  try {
    return await f();
  } catch (e) {
    if (e instanceof HttpsError) throw e;
    if (e instanceof AppError) throw new HttpsError(e.code, e.message);
    logger.error(`${name} failed`, e);
    throw new HttpsError("internal", "Something went wrong. Please try again.");
  }
}

const callable = { enforceAppCheck: ENFORCE_APP_CHECK, secrets: GEMINI_API_KEY ? [GEMINI_API_KEY] : [] };
const light = { enforceAppCheck: ENFORCE_APP_CHECK };

export const getBalance = onCall(light, (req) => run("getBalance", () => srv().balance(uidOf(req))));

export const preparePurchase = onCall(light, (req) =>
  run("preparePurchase", () => srv().preparePurchase(uidOf(req), req.data as { researches: number; voiceNotes: number; packs?: number })));

export const confirmPurchase = onCall(light, (req) =>
  run("confirmPurchase", () => srv().confirmPurchase(uidOf(req), req.data as { orderId: string; purchaseToken: string })));

export const claimStarter = onCall(light, (req) =>
  run("claimStarter", () => srv().claimStarter(uidOf(req), req.data as { productId: string; purchaseToken: string })));

export const transcribe = onCall({ ...callable, timeoutSeconds: 120, memory: "512MiB" }, (req) =>
  run("transcribe", () => srv().transcribe(uidOf(req), req.data as Parameters<Server["transcribe"]>[1])));

export const research = onCall({ ...callable, timeoutSeconds: 120 }, (req) =>
  run("research", () => srv().research(uidOf(req), req.data as Parameters<Server["research"]>[1])));

/** Free for everyone, no account needed (App Check still applies): email domain and website check. */
export const cardCheck = onCall({ ...light, timeoutSeconds: 20 }, (req) =>
  run("cardCheck", () => checkCard(req.data as { email?: string; website?: string })));

/**
 * Reads a business card photo with AI (anonymous sign-in is enough). When AI can't be used (limit, daily cap,
 * budget, switched off, error) it says so and the app reads the card on the phone; every scan is logged.
 */
export const readCard = onCall({ ...light, secrets: [ANTHROPIC_API_KEY], timeoutSeconds: 40, memory: "512MiB" }, (req) =>
  run("readCard", () => scanSrv().readCard(uidOf(req), req.data as ReadCardRequest)));

/** Logs a scan the app read on the phone without the server (no internet, the call failed, AI switched off). */
export const logScan = onCall(light, (req) =>
  run("logScan", () => scanSrv().logScan(uidOf(req), req.data as LogScanRequest)));

export const deleteAccount = onCall(light, (req) =>
  run("deleteAccount", async () => {
    const uid = uidOf(req);
    await srv().deleteUserData(uid);
    await scanSrv().deleteUser(uid);
    await getAuth().deleteUser(uid);
    return { deleted: true };
  }));

/**
 * Google Play real-time developer notifications (Pub/Sub topic "play-notifications"):
 * refunds and chargebacks remove what's left of that purchase.
 */
export const playNotifications = onMessagePublished("play-notifications", async (event) => {
  const msg = event.data.message.json as { voidedPurchaseNotification?: { purchaseToken?: string } } | undefined;
  const token = msg?.voidedPurchaseNotification?.purchaseToken;
  if (token) {
    const done = await srv().voided(token);
    logger.info("voided purchase", { handled: done });
  }
});

/**
 * Budget alerts from Google Cloud Billing (Pub/Sub topic "budget-alerts"): pauses AI when the month's
 * cost reaches config/app.monthlyBudget, and resumes when a new month starts below it.
 */
export const budgetGuard = onMessagePublished("budget-alerts", async (event) => {
  const msg = event.data.message.json as { costAmount?: number; budgetAmount?: number; costIntervalStart?: string } | undefined;
  if (msg) {
    const paused = await srv().budgetAlert(msg);
    if (paused) logger.warn("AI paused by the budget guard", msg);
  }
});
