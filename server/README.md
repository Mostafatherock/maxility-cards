# Maxility Cards AI server

Firebase project **`maxility-cards`**, region **europe-west1 (Belgium)**. Only the paid AI features use it;
everything else in the app stays on the phone.

## What it does

| Function | Called by | What it does |
|---|---|---|
| `getBalance` | app | Researches and voice notes left, next expiry, whether AI is paused |
| `preparePurchase` | app | Checks the slider split (1 research = 5 voice notes, 30 researches per pack, max 10 packs) and returns an order id |
| `confirmPurchase` | app | Checks the AI Pack receipt with Google Play, adds the pack (12 months), consumes it so it can be bought again |
| `claimStarter` | app | 3 researches + 3 voice notes for 30 days, once per Event Pass / Pro Yearly / Lifetime purchase |
| `transcribe` | app | Voice note → transcript, summary, tags, stage, follow-up date (Gemini). Up to 2 min = 1 voice note |
| `research` | app | Lead research with Google Search (Gemini): person, company, why they matter, talking points, follow-up message, Hot/Warm/Cold, sources |
| `cardCheck` | app (free, no account) | Does the card's email domain accept mail, does the website load (catches scanning mistakes) |
| `readCard` | app (anonymous account is enough) | Card photo → name, title, company, phones, emails, websites, address (Claude Haiku). Checks the kill switch, the user's allowance, `aiUsers` overrides and the daily budget cap; otherwise tells the app to read on the phone. Logs every scan |
| `logScan` | app | Logs a scan read on the phone without the server (offline, call failed, AI switched off) |
| `deleteAccount` | app | Deletes the user's balances and sign-in account |
| `playNotifications` | Pub/Sub `play-notifications` | Refunds / chargebacks remove what's left of that purchase |
| `budgetGuard` | Pub/Sub `budget-alerts` | Pauses AI when the month's cost reaches `monthlyBudget`, resumes next month |

Safety built in: AI keys only on the server, only the real app can call (App Check), each receipt is used once,
daily limits per user, failed AI calls cost nothing, a backup model is used if the first fails or is retired.

## Settings you can change any time (no app update)

Firebase console → Firestore → collection `config` → document `app` (create it if it isn't there).
Any field you leave out uses the default.

| Field | Default | Meaning |
|---|---|---|
| `expiryMonths` | 12 | How long new AI Packs last |
| `starterDays` / `starterResearches` / `starterVoiceNotes` | 30 / 3 / 3 | Premium starter allowance |
| `researchesPerPack` / `voicePerResearch` | 30 / 5 | Pack size and slider rule |
| `maxPacksPerPurchase` | 10 | Limit per purchase |
| `voiceNoteSeconds` | 60 | Length of one voice note (a longer recording counts one note per started minute) |
| `dailyResearchLimit` / `dailyVoiceLimit` | 40 / 120 | Per user per day |
| `voiceModels` / `researchModels` | `["gemini-2.5-flash", "gemini-2.5-flash-lite"]` | Tried in order |
| `aiPaused` | false | Kill switch: `true` pauses all AI |
| `monthlyBudget` | 50 | Budget guard limit (billing currency) |
| `aiPackProductPrefix` | `ai_pack_` | Google Play products `ai_pack_1` … `ai_pack_10` |
| `admins` | `[]` | Admin accounts (user IDs): AI without packs, all paid features unlocked in the app; daily limits and the budget guard still apply |

**Making yourself admin:** sign in once in the app with your email. Then Firebase console → Authentication →
Users, copy the **User UID** next to your email, and add it to `admins` (type *array*, one *string* per admin).
Reopen the app (or Settings) and it shows **Admin**. To remove someone, delete their UID from the list.

## One-time setup (owner)

Done 27 Nov 2026 on the free plan: project, Android app, Google sign-in, Firestore in Belgium.

Before the closed test, once the company billing account exists:

1. **Blaze plan** (Firebase console → Upgrade) with budget alerts.
2. **Sign-in by email:** Authentication → Sign-in method → **Email/Password** → enable **Email link (passwordless sign-in)**.
   Google stays on as an option.
3. **Gemini key:** create an API key in Google AI Studio (https://aistudio.google.com) on the paid tier of this project.
   You'll store it with step 3 of "Deploy" below. Never paste it into a chat or the code.
4. **App Check:** Build → App Check → register the Android app with **Play Integrity** (needs the SHA-256 of the signing key).
5. **Google Play Console:**
   - In-app products **`ai_pack_1` … `ai_pack_10`** (one-time, consumable), priced 1 × to 10 × $4.99
     ($4.99, $9.98 … $49.90). The app buys the one matching the packs chosen with the sliders.
   - Users and permissions → invite the functions service account
     (`maxility-cards@appspot.gserviceaccount.com`) with *View financial data* and *Manage orders and subscriptions*.
   - Monetization setup → real-time notifications → topic `projects/maxility-cards/topics/play-notifications`.
     In Google Cloud → Pub/Sub, give `google-play-developer-notifications@system.gserviceaccount.com` the *Publisher* role on that topic.
6. **Budget guard:** Google Cloud → Billing → Budgets → your budget → *Connect a Pub/Sub topic* → `budget-alerts`.

## App side

- Download **`google-services.json`** (Firebase console → Project settings → Your apps → Android) and put it in
  `app/`. Without it the app builds and works, but the AI buttons stay hidden.
- Add the **SHA-1 and SHA-256** of the signing key(s) in Project settings → Your apps (needed for Google sign-in,
  the email sign-in link opening the app, and App Check).
- Email-link sign-in opens the app through `https://maxility-cards.firebaseapp.com/__/auth/links`; Firebase
  Hosting serves the file that lets Android open the app. Test it once on a phone after setting the SHA-256.

## Deploy (on your computer)

```bash
npm install -g firebase-tools
```

```bash
firebase login
```

```bash
cd server/functions && npm install
```

```bash
firebase functions:secrets:set GEMINI_API_KEY
```

```bash
firebase deploy --only functions,firestore
```

## Test locally (no billing needed)

```bash
cd server/functions && npm install && npm test
```

```bash
npm run test:emulator
```

The second command starts the Firestore emulator (needs Java) and runs the full flow tests with fake Google Play
and Gemini answers.

## Promo codes and feedback (launch, no sign-in)

The app signs in **anonymously** (no account for the user) only to use a promo code or send feedback.

**One-time setup (owner, Firebase console, project `maxility-cards`):**

1. **Authentication → Sign-in method → Anonymous → Enable → Save.**
2. **Firestore Database → Rules:** paste the whole of `server/firestore.rules` from this repository → **Publish**.

**Create a promo code:** Firestore Database → **Start collection** `promoCodes` (first time) → **Add document**:

| Field | Type | Example | Meaning |
|---|---|---|---|
| Document ID | | `LAUNCH30` | The code, **in capitals**, letters/digits/`-`/`_` only. Users can type it in any case, spaces are ignored. |
| `days` | number | `30` | Days of Event Pass features it gives |
| `maxUses` | number | `100` | How many phones can use it |
| `uses` | number | `0` | Counter (the app adds 1 per use; start at 0) |
| `active` | boolean | `true` | Set to `false` to switch the code off |
| `endsAt` | timestamp | 31 Jan 2027 | Optional: last moment the code can be entered |

Each code works once per phone (also after reinstalling). Who used a code: collection `promoRedemptions`
(one document per phone, `CODE_phoneid`). To give someone more uses, raise `maxUses`.

**Read feedback:** Firestore Database → collection `feedback` (message, reply email if given, app version, phone model,
language, time). Nobody can read it from the app.


## AI card reading (7 Dec 2026)

**Claude key:** Google Cloud console (console.cloud.google.com), project **maxility-cards** → menu → **Security → Secret Manager**
→ **+ Create secret** → Name **`ANTHROPIC_API_KEY`** → Secret value: the key from the Anthropic Console ("Public beta" workspace)
→ **Create secret**. It is read only by the server; it is never in the app or the repository.

**Limits (Remote Config, Firebase console → Run → Remote Config):** the app and the server read the same parameters.

| Parameter | Default | Meaning |
|---|---|---|
| `ai_scan_enabled` | true | Kill switch: false = every scan is read on the phone |
| `free_ai_scans_first_30_days` | 60 | Free users, first 30 days after their first AI scan |
| `free_ai_scans_per_month` | 10 | Free users after that, per Dubai calendar month |
| `event_pass_ai_fair_use` | 300 | During an Event Pass or promo code (e.g. GITEX26) |
| `ai_budget_usd` | 7 | Total AI budget for the period below (US dollars) |
| `ai_budget_start` / `ai_budget_end` | 2026-12-07 / 2026-12-13 | Budget period, Dubai dates, both included. Outside it, scans are read on the phone |
| `promo_codes_enabled` | true | Shows "Enter promo code" in the app |
| `banner_message` | (empty) | Message at the top of the home screen |
| `latest_version_code` / `update_url` | 0 / (empty) | Above the installed version: "New version available" with a Download button to `update_url` (https) |
| `feedback_url` | (empty) | When set (https), Send feedback opens this page instead of the form |

Daily cap = (budget − spent before today) ÷ days left including today, so unspent money rolls over.

**One user:** Firestore → collection `aiUsers` → document = the user's ID → `aiDisabled` (boolean) true switches AI off for
them; `aiLimit` (number) replaces their allowance. User IDs are in `scans` and `aiUsage`.

**Logs:** `scans/{id}` one per scan (uid, time, reader `ai`/`phone`, reason, cost in dollars, ms, tokens); `aiUsage/{uid}` per
user totals; `aiBudget/{start}` spend per day.

## AI on/off switch

Until launch, AI is **off** on the server (6 Dec 2026): `config/app.aiPaused = true` in Firestore. Every AI call
(card reading, voice notes, lead research) is refused for everyone, admins included; card scans are read on the
phone and logged with reason `disabled`. To switch it: GitHub → **Actions → AI on/off switch → Run workflow** →
choose `on` or `off`, or change `aiPaused` by hand in the Firebase console (Firestore → `config` → `app`).

## Deploy from GitHub

One-time: Google Cloud console → **IAM & Admin → Service accounts** → **+ Create service account** (name `github-deploy`) →
roles **Firebase Admin**, **Cloud Functions Admin**, **Service Account User**, **Secret Manager Admin**, **Editor** → Done →
open it → **Keys → Add key → JSON**. In GitHub: repository **Settings → Secrets and variables → Actions → New repository secret**,
name **`FIREBASE_SERVICE_ACCOUNT`**, paste the whole file, then delete the file from your computer.
Then **Actions → AI server deploy → Run workflow** (tests run first).
