# Future plans

Ideas agreed for later. Not built yet.

## Next release: tap to contact

Buttons next to each detail on the card page (and on long-press in the sheet):

- **Phone:** Call, SMS, and **WhatsApp**. With several WhatsApps on the phone (WhatsApp, WhatsApp Business,
  dual/cloned apps), Android asks which one to use.
- **Email:** opens the email app with a new message (choice of app if there are several).
- **Websites / QR links:** open in the browser. **Address:** opens in Maps.
- **Social handles** (new "Social" field and column): Instagram, LinkedIn, Facebook, X, TikTok, YouTube,
  Telegram, Snapchat. Detected from links or "@handle"; opens the app if installed, otherwise the website.
- **Default country code** in Settings, added to local numbers for WhatsApp.

## Future: three ways to capture a contact

On the camera screen, a **mode switch just below the card frame** (pill-shaped, like the reference screenshot):
**Card · QR code · NFC**. The selected mode is highlighted in white; NFC only appears on phones that have NFC.
A **gallery button** to the left of the shutter imports an existing card photo.

- **Card photo** (current): photograph the card, read the text and any QR code.
- **QR only:** scan a QR code directly, no card needed (e.g. a digital business card on someone's phone or badge).
  vCard / MeCard QR codes fill name, title, company, phones, emails, website and address exactly;
  link-only QR codes (e.g. a digital-card page) are saved in the QR link field.
- **NFC:** tap an NFC business card, tag or phone. vCard records fill the contact fields; URL records are saved
  as links. Shown only on phones that have NFC.
- Whatever is scanned is saved as a normal card (same fields, project, memo pop-up, export).



## Future: my own digital business card (QR)

- **"My card"** screen: the user fills in their own details (photo, name, title, company, phones, emails,
  website, address, social links) or **creates it from a scanned card** of their own.
- **Design:** a few templates and theme colours, company logo.
- **QR code to share:** shown full-screen; the other person scans it with any phone camera and gets a
  "save contact" (vCard), with no app needed on their side. Works offline.
- **Share** as an image or vCard file via WhatsApp, email, etc.; optional **web link** page (hosting) and
  **email signature** later.
- Several cards possible (e.g. personal and company).
- Estimate: ~0.3–0.5M tokens (QR + vCard + design); web link ~0.2–0.4M extra.

## Future: add to calendar

- "Add to calendar" button on a card (and on follow-up reminders): opens the phone's calendar app
  (Google Calendar, Outlook, Samsung Calendar…) with an event already filled in, e.g.
  "Follow up: Jordan Rivers – Northwind Logistics", date/time, and phone, email, project and memo in the notes.
- Works offline; the calendar app syncs it to the Google or Microsoft account the user chooses.
- Also: export one or many follow-ups as an .ics file (opens in any calendar).
- Estimate: ~0.1–0.2M tokens.

## Pricing (Google Play)

Positioning: the fastest, private (on-device) way to capture and follow up on leads at events.
Competitors are cloud-based and cost roughly $30–90/year.

- **Free plan**
  - 25 new cards in the first month, then **20 new cards per month** (resets monthly).
  - Everything else works, and all saved cards can always be **viewed**. **Export is a paid feature.**
  - **Card counter** always visible. From about 15–16 cards used it turns **red** with a small "running low" icon
    and a "Get Event Pass – $1.99" link.
  - **Never block a scan mid-conversation:** the card being scanned is always saved; the upgrade offer appears
    after the memo step.
  - When the user creates a new project, gently offer the Event Pass so they're not interrupted at the event.
- **Paid options** (all unlock unlimited cards + export):
  - **Event Pass:** **$1.99**, 30 days, one-time, **does not auto-renew**.
  - **Pro Yearly:** **$9.99/year**, marked "Best value".
  - **Lifetime:** **$19.99–24.99** (final price to decide).
- Google Play adjusts prices per country; prices can be changed later without an app update.
- **Payments handled by Google Play Billing, no own server at launch:** the app checks purchases with Google Play
  (works offline). Event Pass = Google "prepaid plan" (expires by itself, no auto-renew); Yearly = subscription;
  Lifetime = one-time purchase.
- Later, if needed: server-side receipt check (small PHP script on the existing shared hosting) or RevenueCat
  (best when the iPhone version is added).
- **"Add to contacts":** free.
- **Sharing a single card:** free plan shares the **card photo + name only**; sharing the full details as text
  (phones, emails, address, memo…) is paid. Shared cards end with a small "Scanned with Maxility Cards" line,
  which advertises the app for free.
- Why this is enough: the free limit is on scanning (20 new cards/month), so workarounds like sharing cards to
  yourself and pasting them into an AI chat can never export more than that.

## App server (AI credits)

**Why:** AI features (voice-memo summaries, lead research) cost money per use, so they need a small server.
Everything else stays on the phone, works offline and needs no server.

### What the server does

1. **Keeps the AI keys safe:** the app asks the server, the server calls Gemini. Keys never go into the app.
2. **Checks purchases with Google Play** before adding credits (a hacked app can't fake a purchase).
3. **Keeps each user's credit balance** on the server: it can't be reset by reinstalling, and follows the user
   to a new phone.
4. **Sign-in (decided 27 Nov 2026):** email accounts through Firebase Authentication, **passwordless** (the user
   types their email and taps the link they receive); Google sign-in offered as an option, never required.
   Only needed for AI features; the rest of the app stays offline with no account. Packs follow the account to a
   new phone. In-app "Delete my account" + a web deletion page (required by Google Play).
5. **Usage limits:** per lookup and per day, so one user can't run up the bill or use up the free searches.
6. **Refunds:** Google Play notifies the server of refunds and cancellations, and the credits are removed.

**Later, on the same server:** team mode (shared event leads), Google Wallet pass for "My card",
purchase checks across Google Play and the App Store (iPhone version, or RevenueCat).
The "My card" web page only needs simple hosting (existing shared host).

**No server needed for:** Drive/OneDrive backup, non-AI Premium features (checked by Google Play on the phone),
add to calendar, contacts, sharing, friends-and-family promo codes.

### How it's built

- **Firebase:** Cloud Functions (small functions Google runs, no machine to manage), Firestore database for
  credit balances, Firebase Authentication, App Check (only the real app can call it). Same Google account and
  bill as Gemini; little or no cost at early size.
- **AI models:**
  - Voice memos: **Gemini Flash**, transcript + summary in one call (~$0.003 per minute).
    Flash-Lite as a cheaper option.
  - Lead research: **Gemini Flash + Google Search grounding**, ~3 searches per lead (~$0.04 per lead).
    5,000 free searches/month for the whole app, then $14 per 1,000. Perplexity Sonar (~$0.006–0.015 per lead)
    if usage grows.
  - Alternatives tested if accuracy needs it: OpenAI transcription, ElevenLabs Scribe.
  - Free offline option: Whisper on the phone (less accurate), e.g. as a free-plan fallback.
- **Before choosing:** test ~10 real memos with the users' accents (noisy event hall, Arabic + English mixed).
- Prices checked on 27 Nov 2026 (mostly third-party sources); check the official pages before launch.

### AI packs (decided 27 Nov 2026)

- Sold as **researches** and **voice notes**, never as "credits" (users find credits confusing).
  A voice note is up to 2 minutes; a longer one counts as 2.
- **One Google Play product: AI Pack, $4.99, one-time, buy as many as you like** (you receive ~$4.24 after
  Google Play's 15%).
- **Default pack: 20 researches + 50 voice notes.**
- **Build your own:** sliders for researches (0–100) and voice notes (0–100). Exchange rule
  **1 research = 5 voice notes**, so one pack = 30 researches, or 150 voice notes, or any mix.
  The price goes up in $4.99 steps (number of packs); room left in the last pack is offered as extra
  voice notes, so nothing is wasted.
  - Example: 100 researches + 100 voice notes = 4 packs ($19.96), AI cost ~$4.80–7.50, margin ~56–72%.
  - One pack, any split: margin ~50% (all research, expensive lookups) to ~82% (all voice notes).
- The app tells the server the chosen split before payment; the server grants it once Google confirms the
  purchase, and removes it on a refund.
- **Expiry:** each pack expires **12 months** after purchase; oldest used first. The period is a server-side
  setting only the owner can change; a change applies to new purchases only. Expiry shown before purchase
  and in the app.
- **Free trial:** no free AI for free-plan users. **Premium users (Event Pass, Yearly, Lifetime) get a small
  one-time trial: 3 researches + 3 voice notes, valid 30 days**, once per premium purchase. It mostly fits inside
  Google's 5,000 free searches a month (~1,600 researches across all users, on the owner's Google project).

### Research profile (decided 27 Nov 2026)

1. **Person:** role, seniority, location, short public bio.
2. **Company:** what they do, industry, size, headquarters, founded, website; funding or revenue only if public,
   marked "estimate"; recent news (last 12 months).
3. **Why they matter to you:** based on what the user sells (written once in Settings).
4. **3 talking points** and a **ready follow-up message** (email / WhatsApp), editable.
5. **Suggested tag** Hot / Warm / Cold, with the reason.
6. **Sources**, and a warning when the AI isn't sure it found the right person. LinkedIn **search** link
   (no scraping).
7. **Save to card** (adds the profile to the card's notes).

- **Free for everyone, outside research:** card check (does the email's domain accept mail, does the website
  load: catches scanning mistakes) and seniority worked out from the title.
- **Not doing:** finding emails / phones / profile pictures through data suppliers (cost, EU privacy risk,
  goes against "private"). Maybe later as a paid "Find missing email" for badge scans.
- Research limits: LinkedIn profiles can't be read (login wall); run research only when the user taps it
  (EU "profiling" rules); mention it in the privacy policy.

### Payments to Google

- Turn on **billing (Blaze plan)** from day one: on the free tier Google may use the data sent to improve its
  products, which isn't acceptable for users' contacts. The 5,000 free searches still apply on the paid tier.
- Google bills the card monthly; new Google Cloud accounts often get a welcome credit (check it covers Gemini).
- The free allowance can change at any time: prices must stay profitable without it.
- Set **budget alerts** (e.g. $10 / $25 / $50). Default limit: 1,500 searches per day per project.

### One-time setup (by the account owner)

1. **Firebase project** (or reuse the Drive sync Google Cloud project), upgraded to **Blaze**, budget alerts on.
2. **Register the Android app** in Firebase: package `com.maxility.cards`, SHA-1 of the signing key and of
   Google Play's app-signing key → `google-services.json`.
3. **Switch on:** Google sign-in, Firestore, Cloud Functions, App Check, Gemini API.
4. **Play Console:** create the credit product (e.g. `credits_100`, $4.99), link a service account for purchase
   checks, turn on real-time notifications (refunds).

### Decisions still open

- **AI at launch** (decided 27 Nov 2026), built for little upkeep: budget kill-switch that pauses AI if the monthly
  bill passes a set amount, AI model names in a server setting with an automatic fallback model, automatic expiry,
  refunds and account deletion.
- Decided: one-time packs, 12-month expiry, researches + voice notes instead of credits, research profile,
  server location **EU – Belgium (europe-west1)**, Firebase project ID `maxility-cards`, premium trial
  3 researches + 3 voice notes for 30 days, **maximum 10 packs per purchase ($49.90)**.
- **Payments:** Google Play handles the payment, card fraud checks, chargebacks and sales tax/VAT in most
  countries. No Stripe or other gateway needed. Enrol in Google Play's **15% service fee tier** in Play Console
  (otherwise one-time purchases pay 30%).

### Work

- `server/` folder: functions for voice-memo AI, research, credit balance, purchase check, refunds;
  database rules so users can't edit their own credits; tests on the Firebase emulator.
- App: Google sign-in for AI, credit balance, buy credits, AI buttons, friendly "out of credits" messages.
- Update privacy policy, Play data-safety answers, setup guide.
- Deploy: the owner runs one deploy command on their computer (exact commands provided).
- Estimate: ~0.6–1M tokens (server + app).

## Going global

- **App interface in several languages:** move all on-screen text to translation files, then add
  English, German, Spanish, French, Portuguese, Italian; later Japanese, Chinese, Korean.
  Translate the Play Store listing too.
- **Reading cards:** Latin-alphabet languages already work. Chinese/Japanese/Korean/Hindi via Google's
  reader models, downloaded on demand. Multi-language keywords for titles, company types, addresses
  (GmbH, SARL, S.L., Geschäftsführer, Directeur…). International phone formatting (libphonenumber).
- **Voice memos:** language picker lists the user's own languages.
- **Arabic (postponed):** options when picked up again: A) build Tesseract 5 from source (better accuracy, ~8–9 MB,
  needs explicit OK to run its build from GitHub), or B) older Tesseract 3 from Maven Central (less accurate, ~11 MB).
  Original note: offline Arabic reading with Tesseract (about 5–10 MB, slower, less accurate
  than English), separate "(Arabic)" columns for name, title, company, address.

## Custom fields and "Other info"

- User-created fields (e.g. "Sister company"), working like built-in columns: sheet, card page, export, reorder.
- **Other info** field: any card text that doesn't fit a field goes there, so nothing is lost.
- **Label matching** (no AI, no extra size): "Sister company: ABC Trading" fills the matching custom field;
  unlabeled text goes to Other info.
- Existing fields and data are not changed.
- An offline AI model was considered and rejected: the smallest useful ones are hundreds of MB.

## Product features (for selling)

- **Must-haves:** iOS version, cloud backup, duplicate detection ("merge?"), CRM export (HubSpot, Salesforce, Zoho),
  first-run guide, dark mode, backup/restore, crash reporting, privacy policy, Play data-safety form.
- **Differentiators:** lead tags (Hot / Warm / Cold, interests), follow-up reminders, ready-made follow-up
  email / WhatsApp messages, team mode (shared event project, leads per staff member), after-event report.
- **Later:** badge scanning, email-signature scanning (own digital card: see its own section above).

## Cloud sync (Google Drive, then OneDrive)

**Goal:** turn sync on in Settings, sign in once, and every new or edited card is backed up automatically.

- **Direction:** one-way, phone → cloud. The phone stays the main copy; the cloud is a live backup.
  Two-way sync (edits in Drive flowing back into the app) only if it turns out to be needed.
- **What gets uploaded,** into a `Maxility Cards` folder, with one sub-folder per project (event):
  - card photos (front and back)
  - voice memos
  - a spreadsheet of the cards, using the user's column order, kept up to date
- **Network choice is up to the user** (exhibitions often have no Wi-Fi):
  - *Wi-Fi or mobile data* (default)
  - *Wi-Fi only*
- **Offline:** changes queue up and upload as soon as the chosen network is available (Android WorkManager).
- **Privacy:** Google Drive access limited to files the app creates (`drive.file` scope), not the rest of the Drive.
- **Status in the app:** last synced time, number of cards waiting, "Sync now" button.

### One-time setup needed (by the account owner)

- **Google:** a free Google Cloud project with the Drive API enabled and an Android OAuth client
  (needs the app's package name `com.maxility.cards` and the signing key's SHA-1 fingerprint).
- **OneDrive:** an app registration in Microsoft Entra (Azure) with the package name and signature hash.

### Do first: a permanent signing key

Updates only install over the existing app if they're signed with the same key, and Google/Microsoft
sign-in is tied to that key too. Create a permanent release key, keep it safe (outside the repository),
and sign every build with it.

## Other ideas

- Save a copy of each card photo to the phone's Gallery (a "Maxility" album).
