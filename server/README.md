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
