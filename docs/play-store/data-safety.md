# Play Console answers: data safety, permissions, content

Draft answers based on how the app works (updated 27 Nov 2026: AI features, cloud sync, contacts export,
NFC, icon recognition). Double-check each against Google's current forms (they change) and against the
data disclosure pages of Google ML Kit and Firebase before submitting.

## Launch version (AI switched off): use these answers first

The launch build has `ai.enabled=false`: no sign-in, no AI Pack, no Research / Transcribe, no email & website
check. Cards are never sent to us; only promo codes and the feedback form go to Firebase (see below).

- **Data collected (since 4 Dec 2026: promo codes and feedback, Firebase, EU):**
  - *Device or other IDs:* anonymous Firebase ID and the Android ID for this app (promo codes: once per phone).
    Purpose: app functionality, fraud prevention. Not linked to identity.
  - *App activity → Other user-generated content:* feedback messages. Purpose: developer communications. Optional.
  - *Personal info → Email address:* only if the user types one in the feedback form. Optional. Purpose: developer communications.
  - *App info and performance → Other:* app version, Android version, phone model, language with feedback / promo codes.
  - Encrypted in transit: yes. Deletion: on request to support@maxility.com.
  Plus Google Play purchases (handled by Google) and the ML Kit / Firebase SDK diagnostics noted below.
  - *Photos* (since 7 Dec 2026, AI card reading): the card photo is sent to our server and Anthropic (Claude) to read
    the fields, then discarded. Purpose: app functionality. Processed ephemerally: yes. Not optional while online
    (the phone reader is used offline).
  - *App activity → App interactions:* screen views (Google Analytics for Firebase). Purpose: analytics.
  - *App info and performance → Crash logs:* Firebase Crashlytics. Purpose: analytics (stability).
  - *Device or other IDs:* the anonymous Firebase ID also ties scans (time, reader used, cost), analytics and crash reports.
- **Data shared:** none (Firebase, Google Analytics, Crashlytics and Anthropic act as our processors).
- **Google Drive sync** goes to the user's own Drive; we receive nothing.
- **Account deletion URL:** not needed (no accounts) until the AI update.
- **App access:** everything works without login.
- **AI-generated content:** none at launch.
- **In-app products:** only `event_pass`, `pro_yearly` and `lifetime`; create `ai_pack_*` only for the AI update.
- `INTERNET` / `ACCESS_NETWORK_STATE`: purchases, Drive sync, language model downloads.

When the AI update ships, switch to the full answers below.

## Data safety (AI update)

### Collected (sent off the phone to us / our processors)
Only when the user uses the optional AI features or the email & website check.

| Data type (Play's names) | When | Purpose | Shared? | Optional? |
|---|---|---|---|---|
| **Email address** | AI account sign-in | Account management, app functionality | No (Firebase = our processor) | Yes |
| **User IDs** | AI account | Account management | No | Yes |
| **Purchase history** | AI Pack / plan receipts checked on the server | App functionality | No | Yes |
| **Voice or sound recordings** | "Transcribe" on a voice note | App functionality | No (Gemini = our processor, paid tier) | Yes |
| **Name, other info (company, title, website of the contact)** | "Research this lead", "Transcribe" | App functionality | No | Yes |
| **Other user-generated content** (email domain, website address) | "Check email & website" | App functionality | No | Yes |
| **Diagnostics** | Google ML Kit / Firebase SDK metrics | Analytics of performance | Check ML Kit / Firebase pages | — |

- **Processed ephemerally:** voice notes, research inputs and checked addresses are not stored on the server
  after the answer is returned. Play's form has a "processed ephemerally" option: tick it for these.
- **Encrypted in transit:** yes (HTTPS).
- **Deletion:** users can delete their AI account in the app (Settings → AI account → Delete my AI account) and on
  the web: `https://[YOUR-DOMAIN]/delete-account.html` (Play requires this URL).

### Not collected
- Cards, notes, voice notes and everything else stay on the phone (card photos are read by AI, see above, and not kept).
- **Google Drive sync** uploads to the user's own Drive (app has access only to its own files); we receive
  nothing, so it isn't "collected" by us. Mention it in the privacy policy (done).
- **Crash reports:** Crashlytics (collected, see above); the phone's own report is only sent by the user by email.

## Permissions declared
- `CAMERA`: scan business cards.
- `RECORD_AUDIO`: voice notes, only when the user taps Record.
- `NFC`: read NFC business cards / phones on the NFC capture screen.
- `READ_CONTACTS` / `WRITE_CONTACTS`: only for "Save to phone contacts" in export (asked when used).
  Play may ask for a short justification: "Users choose to save scanned business cards as phone contacts,
  in a label of their choice; the app checks for existing contacts to avoid duplicates."
- `INTERNET` / `ACCESS_NETWORK_STATE`: purchases, AI features, card check, Drive sync, language model downloads.

## Other forms
- **Ads:** No ads.
- **App access:** All offline features work without login. AI features need a free account: give reviewers a
  test email (sign-in link) and license-tester access for purchases if asked.
- **Content rating:** Business / productivity; no user-generated public content.
- **Target audience:** 18+ (business users); not designed for children.
- **Financial features / health / news:** None.
- **Government app:** No.
- **AI-generated content:** the app shows AI summaries and research; there's no public sharing, and users
  can report problems to the support email.

## In-app products (Monetization → Products)
| ID | Type | Setup |
|---|---|---|
| `event_pass` | Subscription | one **prepaid** base plan, 30 days, $1.99 |
| `pro_yearly` | Subscription | auto-renewing base plan, 1 year, $9.99, marked best value in the app |
| `lifetime` | One-time product | $25 |
| `ai_pack_1` … `ai_pack_10` | One-time, **consumable** | 1–10 packs: $4.99, $9.98, … $49.90 |

Also: enrol in the **15% service fee tier** (Play Console → Setup → Service fee).
