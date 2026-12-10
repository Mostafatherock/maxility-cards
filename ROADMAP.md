# Future plans

Ideas agreed for later. Sections marked Done / Built in the index are already in the app (updated 28 Nov 2026).

## Index

Tap a feature to jump to it. Estimates are rough token costs to build; * = rough estimate added for the index.

**Fixes (do first)**

| Feature | Status | Estimate |
|---|---|---|
| [Memo pop-up: no automatic recording; voice note or typed note](#memo) | Done (to test on phone) | ~0.03–0.06M * |
| [Better card photos: crop to card, sharper, zoom, focus mask](#card-photos) | Done (to test; optional re-crop of old cards not done) | ~0.15–0.3M |
| [Card page as a clean "view" + remove "Other info" + map thumbnail](#card-view) | Done (to test on phone) | ~0.15–0.3M |
| [Pick tags right after scanning](#tags-after-scan) | Done (to test on phone) | ~0.08–0.15M |
| [Settings: light / dark theme](#theme) | Done (to test on phone) | ~0.03–0.05M |
| [Design: apply new theme (do before the fixes), design guide, restyle screens](#design) | Done: all screens restyled (to test on phone) | ~0.35–0.65M |
| [Scan window: "now scan the back" message; NFC mode without the camera](#scan-window) | Done (to test on phone) | ~0.02–0.04M |
| [More than 5 numbers on a card](#more-phones) | To do: waiting for an example card | ~0.04–0.08M |
| Arabic / Chinese card reading | Removed 5 Dec (owner): Latin letters only | n/a |

**Next features**

| Feature | Status | Estimate |
|---|---|---|
| [Gallery view + card pictures in lists (+ screenshot protection)](#gallery-view) | Done (to test on phone) | ~0.2–0.35M |
| [More languages (10 for rich trade-show markets) + flags in the picker; store listings later](#going-global) | Done: 28 languages + flags; store names + short descriptions in docs/play-store/listings | ~0.1–0.15M; listings ~0.05–0.1M |
| [Three ways to capture: Card · QR code · NFC + gallery import](#capture-modes) | Done (to test on phone) | ~0.2–0.35M * |
| [Add to calendar](#calendar) | Done: single card + .ics export of many | ~0.1–0.2M |
| [Icon recognition (social + phone icons)](#icon-recognition) | Built (195 KB model); test on real cards | ~0.5–0.8M, +1–3 MB |
| [Cloud sync (Google Drive, then OneDrive)](#cloud-sync) | Google Drive done (to test); OneDrive needs the owner's Microsoft registration | ~0.4–0.7M * |
| [Other ideas (save photos to the Gallery)](#other-ideas) | Done (Settings → Scanning) | ~0.03M * |
| [Backup and restore: export a ZIP and import it back (also old exports and CSVs)](#backup-restore) | Done (to test on phone) | ~0.12–0.2M |
| [Fix: search as a magnifier icon that opens the search bar](#search-icon) | Done | ~0.02–0.04M |
| [Fix: My card: compact green header, photo next to the text](#mycard-header) | Done | ~0.02–0.04M |
| [My card: any brand colour (24 presets, custom hex / picker, colours from logo, accent)](#mycard-colours) | Done (to test on phone) | ~0.05–0.1M |
| [Settings in sections (Android style) + Information (About, Legal, Terms, Privacy)](#settings-sections) | Done (to test on phone) | ~0.08–0.15M |
| [Chinese + Japanese card reading built in (no checkboxes), +~8 MB](#card-languages-bundled) | Done | ~0.03–0.06M |
| [Export for Pro: CSV, separate phone contacts (+ .vcf), CRM-ready CSVs; direct CRM sync later](#pro-export) | Done; direct CRM sync later | ~0.12–0.25M (+0.3–0.6M direct CRM) |
| [PRO button + plans screen (Free / $1.99 / $9.99 / $25, AI Pack $4.99)](#pro-button) | Done | ~0.08–0.15M |
| [My card fields: address, default fields + Add field, platform icons, services text, photo size](#mycard-fields) | Done (to test on phone) | ~0.1–0.18M |
| [Cards with several sites: one contact + named Locations](#ai-multi-contact) | Done offline (to test on real cards); AI part later | ~0.15–0.25M |

**Launch & housekeeping**

| Feature | Status | Estimate |
|---|---|---|
| [Builds signed with the permanent key (GitHub Secrets)](#ci-signing) | Done; owner adds the 4 GitHub Secrets | ~0.01–0.02M |
| [Before publishing on Google Play: privacy / Data safety updates, listing, clean-up, Play App Signing](#before-publishing) | Done; Play App Signing chosen at first upload | ~0.03–0.06M |
| [Owner to-do: private repo, signing secrets, company details, translation check…](#owner-todo) | To do | no build cost |

**Later (growth features)**

| Feature | Status | Estimate |
|---|---|---|
| [Batch scanning: shoot many cards, review, save selected](#batch-scan) | To do | ~0.3–0.5M |
| [Follow-up reminders (notifications)](#reminders) | To do | ~0.1–0.2M |
| [Ready-made follow-up email / WhatsApp messages](#follow-up-messages) | To do | ~0.1–0.15M |
| [After-event report per project](#event-report) | To do | ~0.1–0.2M |
| [Activity history on each card](#activity-history) | To do | ~0.3–0.5M |
| [Custom field types (dropdown, yes / no, multi-select)](#field-types) | To do | ~0.2–0.35M |
| [Email signature from My card](#email-signature) | To do | ~0.15–0.3M |
| [Badge scanning at events](#badge-scan) | To do | ~0.15–0.3M |
| [Google Wallet pass for My card](#wallet-pass) | To do | ~0.3–0.5M |
| [Team mode (shared event projects)](#team-mode) | To do | ~1–2M |
| [iPhone version](#ios-version) | To do | ~3–5M |

**AI features (online, paid)**

| Feature | Status | Estimate |
|---|---|---|
| [AI server: Firebase (Belgium) + email sign-in (needed first)](#relay-script) | Built + tests; 7 Dec: AI card reading with Claude Haiku (readCard, limits, $7 budget 7–13 Dec, scan log) built, waiting for deploy (secret ANTHROPIC_API_KEY + FIREBASE_SERVICE_ACCOUNT, server/README.md) | ~0.8–1.2M (server + app) |
| [AI Pack $4.99 (slider: researches / voice notes) + 3 + 3 starter with each purchase](#ai-credits) | Built (with the AI server) | included in AI server |
| [AI transcription of voice notes](#ai-transcription) | Built (to test live) | ~0.2–0.4M |
| [Research this lead](#research-lead) | Built (to test live) | ~0.3–0.5M |
| [Admin access for the owner's account](#admin-access) | Built (to test live); add your user ID to `admins` | ~0.05–0.1M |
| [Card translation in the AI Pack (third slider, 5 in the default pack)](#ai-translate-card) | Planned; voice note = 1 min and (?) info sheets done; slider rate to confirm | ~0.05–0.1M |

**Already built (kept for reference)**

| Feature | Status | Estimate |
|---|---|---|
| [Tap to contact (Call, WhatsApp, SMS, email, social, country code)](#tap-to-contact) | Built | n/a |
| [My card (own digital card + QR); templates/logo/web link still to do](#my-card) | Built (basics) | web link ~0.2–0.4M |
| [Pricing: free plan, Event Pass, Yearly, Lifetime](#pricing) | Built | n/a |
| [Custom fields (Other info being removed)](#custom-fields) | Built | n/a |
| [Product features (for selling): built vs still to do](#product-features) | Overview | n/a |
| [Best offline card reader](#best-reader) | Merged 7 Dec, testing on the S20 / S24 | ~0.7–1.0M |
| [Free limits that survive reinstall (with Google Play)](#reinstall-proof-limits) | Planned (App server chat), build when on Google Play | ~0.1–0.2M |
| [Developer handbook: architecture document, notes in the code, roadmap export](#developer-handbook) | Planned, waiting for Go | ~1.0–1.4M |
| [Scan reliability: same card, same result](#scan-reliability) | Built 5 Dec; several frames and straightening done 7 Dec (best-reader) | ~0.2–0.4M |
| [Free plan: smaller card photo + "see it larger" upgrade](#free-photo-size) | Taken out again 5 Dec (owner): photo stays full size | ~0.05–0.1M |
| [AI card reading (like Covve): right the first time](#ai-card-reading) | Idea (App server chat): private test on the owner's cards first | ~0.1–0.2M |
| [Usage tracking and conversions (Analytics + Crashlytics)](#usage-analytics) | 7 Dec: screen views, anonymous sign-in, Crashlytics built; conversion events to do. Remote Config (kill switch, banner, new version) built too | ~0.05–0.1M |

<a id="gitex-build"></a>
## Owner requests 10 Dec (built, in test; round 2 built)

Built on `claude/app-build` (version 1.0.83+), roadmap topic `app-requests-10dec`:
- **Labels section in Settings** (after "List"): the user keeps their own labels (tags) and stages, each with a colour from a palette. Stored on the phone (`data/Labels.kt`, `ui/LabelsScreens.kt`).
- **Card page:** a "Stage and labels" section with "+ Add", like Activity history. Changes save straight away.
- **Scan pop-up:** two drop-down lists side by side, "Labels" and "Stage", each ending with "+ New label" / "+ New stage".
- **Personal edition:** Settings → Scanning → "Read every card with AI". When on, each scan is read by the AI and applied automatically; the "Read with AI" button is hidden in the scan window.
- **Sweep line:** it now also runs while the front of a card is read during the "scan the back" prompt (before, it only ran after the back). Same code in both editions.
- **Dashboard:** "Show dashboard" under the Home tiles. Charts: cards per day (30 days), per hour, by label, by stage, memos and voice notes. Tap a bar or row to see those cards; tap a card to open it.
- No reinstall needed. The personal API key is kept through updates (same signing key, protected file).
- **Round 2:** Settings section renamed **Tags**, with **Stages** and **Tags** lists. Tags start as **Cold**, **Warm** and **Hot** (each with a colour); both lists are editable.
- **My card → Edit layout:** drag the name, title, company and photo on the card and resize each one. "Standard layout" puts everything back. The layout shows on the card in the app; share images still use the standard layout.
- Tags could not be coloured because none existed until added in Settings; the three defaults fix that.

- Translations: new strings are in English in the 27 non-English files until translated.

## Gitex test build, v1.0.76 (7 Dec)

- **Google Play edition with a Claude key:** Settings → Scanning → AI key shows Claude only (Paste, Test key; model
  fixed to Claude Haiku, no model field). Once a key is added, Claude reads every scan; if it can't answer, Gemini
  Nano (phones that have it), then the phone's own reader. Promo codes work as before. Owner: disable the shared key
  in the Claude Console on 12 Dec.
- **Personal edition:** unchanged (Gemini / ChatGPT / Claude, Read with AI, automatic when a scan looks poor).
- **Faster reading outside Google Play:** the app no longer waits for the server AI when it wasn't installed from
  Google Play (App Check would refuse it anyway).
- **Google's document scanner removed** (v1.0.78, owner): it opened a second camera after the capture button.
- Analytics `scan_saved` with who read the card (ai / nano / phone), no card contents.

<a id="developer-handbook"></a>
## Developer handbook (planned, waiting for Go)

Owner 7 Dec: so that any developer, AI or tool can understand and change the app from this repository alone, even
if the owner's Claude account is lost.

- `ARCHITECTURE.md`: every folder and file and its job; how a scan travels (camera → reader → parser → database →
  screens); app ↔ server ↔ Firebase; the two editions; build, signing and CI; "where to change X" recipes; every
  account, service and secret by name and where it lives (never the value).
- A header note in every file, and notes inside the code explaining every screen, function and non-obvious decision
  (comments only, no behaviour change).
- The whole roadmap database exported to `docs/roadmap-export.json` and `docs/roadmap-full.md`.

<a id="reinstall-proof-limits"></a>
## Free limits that survive reinstall (with Google Play)

Owner 7 Dec: build this when the app goes on Google Play. Today the free count (25 cards in the first month, then 20
per month) is kept only on the phone, so uninstalling, clearing the app's data or moving the phone's date forward
resets it.

- **Server keeps the count** per phone and month, using Android's app ID for the phone (it stays the same after a
  reinstall and changes only on a factory reset). App Check makes sure the request comes from our real app; the
  server's clock decides the month; the first-month bonus is given once per phone.
- **App:** `ScanQuota` (billing/Monetization.kt) reads the count from the server; while offline it keeps counting on
  the phone and sends the count when back online.
- **Decided (owner 7 Dec):** scanning keeps working offline, counted on the phone and sent when back online. No
  Google Play Integrity "device recall": nobody factory-resets a phone for this (maybe 1 in 5000).
- Privacy policy and Data safety: a phone ID goes to our server only to count free cards.

<a id="best-reader"></a>

## Best offline card reader (owner Go 7 Dec)

The phone reads every card, offline and free. Server AI is off (`config/app.aiPaused = true`) until the app is on
Google Play, where App Check works; the personal edition keeps its own-key AI as before.

- **Several photos per side:** up to two more photos are taken right after the first (within 1.2 s); what they
  agree on is kept, so icon letters that change from shot to shot drop out (`scan/FrameVote.kt`).
- **Straightening:** a card tilted more than 4° is turned upright by the text's angle and read again.
- **Unreadable writing never breaks a card:** lines the reader is unsure of (Arabic, Korean, script fonts) never
  become name, title, company or address; a notice says part of the card couldn't be read offline.
- **Chinese only when present:** the Chinese reader joins only when a card has Chinese writing (two or more
  characters per line, four in all), never on English cards. Two-language cards: English in the fields, Chinese in
  Other info; Chinese-only cards: Chinese fields.
- **Google's document scanner:** added, then removed 7 Dec: it opens its own camera after the capture button.
- **Tap to fix:** in the review step, tap a line on the card photo and choose its field.
- **Gemini Nano** (phones that have it, no question to the user; others skip it): sorts the text into fields; every
  value must appear in what the phone read, so it can't invent anything. Status in Settings → Information.
- **Accuracy test:** 24 made-up cards (tilt, glare, blur, dark, Chinese, Arabic, icons) read by the real reader in an
  emulator; Actions → Reader accuracy shows per-field results for one photo and three photos.
  First run 88% of fields right; after the fixes it found (logo letter before the company, "AI" for "Al", "0" for
  "o" in emails, accents in domains, "site. com" split at the dot, Italian titles, all-Chinese cards) 100%. The
  cards are made up and the fixes were tuned on them, so real cards will score lower; the owner's cards are the test.
- Arabic offline (Tesseract) stays out: it spoiled English cards on 5 Dec.
- **Done 7 Dec (v1.0.76):** hide Gemini Nano in the app. If the phone has on-device AI, use it; if
  not, use our reader. It is never shown as an option or a status: remove the "On-device AI" line in Settings →
  Information, the Gemini Nano mention in the Information credits, and the `nano_*` strings. It stays only in the
  privacy policy and terms of use.

<a id="scan-reliability"></a>

## Scan reliability: same card, same result (owner 4–5 Dec)

Built 5 Dec (to test on the phone):

- No "This card contains …" language notice and no "X numbers detected, X not read" warnings.
- A new shot replaces the reading; two shots are never added together.
- "Card languages" removed from Settings; Arabic is always read and kept only when it is real Arabic.
- Icons in front of lines (read as random letters) are stripped; a name over two lines is joined; social
  handles on the back become Facebook / Instagram / LinkedIn; spaced-out websites are joined.
- Camera: best quality; after the shutter it waits up to 1.5 s for the phone to be still and the picture
  sharp ("Hold still…"); glare hint ("Glare on the card: tilt it a little"); the card outline turns the app
  colour when ready; a line sweeps over the photo while reading (still with "Remove animations").
- Tests from the owner's card layouts, with made-up details.
- Latin letters only (owner 5 Dec): the Arabic and Chinese card readers were removed. On English cards they
  turned icons into made-up lines (phone numbers backwards, "团") that replaced the real ones.

Still to do: read several frames, find the card's edges and flatten it, clean the picture before reading,
an outline that snaps to the card's corners. Proposal: our own edge finder on our camera, plus a "Scanner"
button for Google's Document Scanner on hard cards. App in Arabic: owner said yes (5 Dec), ~0.2–0.35M, waiting for "Go".

<a id="free-photo-size"></a>

## Free plan: smaller card photo + "see it larger" upgrade (owner 5 Dec)

Built 5 Dec, then taken out the same day: the owner wanted to see how it looks first, and no picture could be
shown, so the card photo stays full size and full resolution for every plan (free plan: screenshots blocked).

<a id="ai-card-reading"></a>

## AI card reading (like Covve): right the first time (owner 5 Dec, App server chat)

Covve read the owner's hardest card exactly on the first scan. It uses a vision AI that looks at the whole card
like a person (icon = WhatsApp, stylised word = company, two big lines = one name). Our offline reading (phone
OCR + rules) can't match that on unusual designs. Card reading only: voice notes and research stay off.

1. **Private proof first:** run Gemini on the owner's 19 card photos and show the results (needs a free Gemini
   key from Google AI Studio, given through the secure form).
2. **If good:** AI card reading on the current free Firebase plan with Firebase AI Logic (Gemini free tier, a
   daily limit for the whole project, roughly a few hundred to ~1,000 requests a day). Owner and trusted
   testers only. Offline reading stays as the backup.
3. **Before the public launch:** Gemini paid tier (the free tier may let Google use the card details), Blaze plan
   with a $10–20 monthly budget limit, privacy policy and data safety updated. About 0.1 cent or less per card.

Open decision: AI on every scan for all plans (inside the card limits), or only when the offline reading looks
poor, or paid plans only. Note: the "~1,600 researches a month" figure is the free Google Search allowance for
lead research, not credits for scanning.

<a id="usage-analytics"></a>

## Usage tracking and conversions (owner 5 Dec)

Google Analytics for Firebase (GA4 for apps, free, works on the Spark plan) plus Crashlytics, store edition
only. Active users, retention, funnels and key events (first scan → 5th card → plans viewed → promo code /
purchase), feature use, retakes and edits after a scan, crashes. Never any card contents. Settings switch
"Share usage statistics"; privacy policy and data safety updated. Owner: turn on Google Analytics for the
Firebase project.

<a id="tap-to-contact"></a>

## Next release: tap to contact

Buttons next to each detail on the card page (and on long-press in the sheet):

- **Phone:** Call, SMS, and **WhatsApp**. With several WhatsApps on the phone (WhatsApp, WhatsApp Business,
  dual/cloned apps), Android asks which one to use.
- **Email:** opens the email app with a new message (choice of app if there are several).
- **Websites / QR links:** open in the browser. **Address:** opens in Maps.
- **Social handles** (new "Social" field and column): Instagram, LinkedIn, Facebook, X, TikTok, YouTube,
  Telegram, Snapchat. Detected from links or "@handle"; opens the app if installed, otherwise the website.
- **Default country code** in Settings, added to local numbers for WhatsApp.

<a id="card-photos"></a>

## Fix: better card photos (crop, sharper, zoom)

Problem found while scanning: the whole camera picture is saved (not just the card inside the frame), at only
~3 MP (2048×1536), so the card itself is ~1,000–1,200 px wide; and the full-screen photo can't be zoomed.
Users can't check a digit or letter the scan may have missed.

- **Save only the card:** crop the saved photo to the on-screen frame plus a small margin (the app already
  computes this crop for the preview after the shot; reuse it at full resolution).
- **Sharper photo:** capture at ~8 MP and crop to the card, so the saved card is about twice as sharp.
  Text reading runs on the cropped card only, so speed should stay about the same; measure before
  fixing the final resolution.
- **Zoom in full screen:** pinch to zoom, drag to pan, double-tap to zoom in/out.
- **Focus while scanning:** darken everything outside the card frame, card area stays clear (like banking apps
  scanning an ID); it also shows exactly what will be saved. Real blur outside the frame only on Android 12+
  (optional; costs camera smoothness).
- **Optional:** re-crop cards already saved with the same frame position (tidier, not sharper).
- **Later:** automatic edge detection that crops exactly to the card's edges and straightens a tilted card.
- Estimate: ~0.15–0.3M tokens.

<a id="card-view"></a>

## Fix: card page as a clean "view", edit separately

Today the card page opens as an edit form: every field is an input box (empty ones too, e.g. "Phone 4"),
Call / WhatsApp / SMS buttons under every number, mixed button styles. Competitors show a clean contact
view like Android Contacts.

**View (default when a card is opened):**
- Header: contact photo or initials, name, title, company. A **"Business card ›"** chip opens the card photo
  full screen (zoom, swipe front/back).
- One row of round actions in one colour: Call, WhatsApp, Email, Website, Map, only those the card has.
- Grouped sections showing **only filled fields**: phones (label icon + number; tap to call; one small
  WhatsApp icon at the end of the row), emails, websites, address, social, services; then project,
  stage and tags as small chips, memo (voice player or text), date scanned.
- Top bar: back · edit (pencil) · menu (Share, Move to project, Add to contacts, Favourite, Delete).
- **Address with a map thumbnail:** a small map tile next to the address; tapping it (or the address)
  opens the phone's maps app at that address.
  - Default: a **generic map-style thumbnail** drawn in the app (offline, free, nothing sent anywhere).
  - Option later: a **real map preview** (Google Static Maps): needs internet, an API key with billing
    (small cost per preview, cached once per card) and sends the address to Google.

**Edit (pencil):** today's full form, to add or correct anything; Save returns to the view.

**"Other info" removed:**
- Stop filling it automatically (unmatched card text ends up there as noise).
- Remove it from the card page, Table view columns and exports.
- Existing values are kept in the database, just not shown.
- Raw text read from the card stays **hidden but searchable**, so searching a word printed on the card
  still finds it. Anything the scan missed can be checked on the (zoomable) card photo.
- Deleting a custom field: "Keep them (move to Other info)" becomes "Move them to the memo".
- Estimate: ~0.15–0.3M tokens.

<a id="tags-after-scan"></a>

## After scanning: pick tags before saving

- In the pop-up that appears right after a scan (with the memo), a **Tags** row so the lead is tagged
  on the spot.
- **One-tap chips** for the user's most-used tags (e.g. Hot, Warm, Cold, plus their own), faster than a
  dropdown when standing at a stand; a **"More…"** dropdown lists all tags; **"+ New tag"** to type one.
- Several tags can be selected; also the **stage** (Lead, Prospect, Customer…) as a small dropdown.
- Tags chosen are remembered as the most-used for next time; the list can be managed in Settings.
- Optional: "keep the same tags for the next scan" for when a whole stand gets the same tag.
- Estimate: ~0.08–0.15M tokens.

<a id="design"></a>

## Design: apply the new look + restyle screens

Direction chosen: **"Image-led, quiet frame"**: card photos are the hero; the app steps back on warm
neutral greys with one deep emerald colour for actions. Values are in `design-system/styles.css`
(work in progress from the design skill; only the values are reused, the design website is not finished).

1. **Apply the theme first** (so every fix after it is built in the new look):
   - Colours: emerald `#0B6E4F` + warm greys, light and dark, all checked for readability.
   - Font: IBM Plex Sans (bundled in the app); squarer corners (4–12px); compact spacing;
     shadow only under card photos. Estimate: ~0.02–0.05M tokens.
2. **Short design guide** in `design-system/README.md`: which button for what (one filled button for the
   main action, outlined for secondary, text buttons in dialogs, Delete only in menus or confirmations),
   one focus per screen, only filled info, touch areas ≥ 48dp, a layout note per main screen.
   Estimate: ~0.005–0.01M tokens.
3. **Shared building blocks first** (so every screen looks the same): section box, detail row (icon, label,
   value), round action buttons, top bar with edit / menu, settings row, status / tag chip.
4. **Restyle the other screens in one batch** with the same rules: home, camera, contact list, Table view, settings,
   My card, paywall, first-run guide. Estimate: ~0.3–0.6M tokens.
- Checked by installing the APK on the phone (no mockups first).

<a id="backup-restore"></a>

## Backup and restore (export, then import back)

- **Export a backup** (all cards or selected): a ZIP with every field, tags, stage, project, custom fields,
  memo text, card photos (front / back), contact photos and voice notes.
  - Inside, besides the readable CSV, a small **data file (JSON)** with everything exactly, so nothing is
    lost or mixed up on import, whatever the app language or column order.
- **Import** (Settings → Backup, or the camera / list menu): pick a Maxility ZIP or a CSV.
  - Projects are recreated by name; photos and voice notes are restored.
  - Duplicates (same phone / email / name + company) are detected: skip, merge or keep both.
  - **Older exports** (ZIP / CSV made before this feature, like the one already saved from the old app)
    are imported from their CSV: columns are matched by their names in any of the app's languages.
- Use cases: moving to a new phone, merging cards from colleagues, keeping a lead database, or
  importing a CSV made in Excel.
- Free plan: import is allowed (restoring your own data); export stays a paid feature.
- Estimate: ~0.12–0.2M tokens.

<a id="search-icon"></a>

## Fix: search as an icon (list screen)

- The search field squeezes the top bar. Show only a **magnifier icon**; tapping it opens a full-width
  search bar (with a back arrow / ✕ to close it), and the view buttons stay readable.
- Estimate: ~0.02–0.04M tokens.

<a id="mycard-header"></a>

## Fix: My card: compact green header

- On the My card screen (and the shared card image) the green header is much taller than its text:
  there's a large empty band under the last line (name / title / company).
- Make the header **fit its text**: its height ends a little below the last line.
- Put the **photo next to the text** (right side, vertically centred on the text block) instead of below it,
  overlapping the header edge. Cards with no photo keep the text full width.
- Long names / titles wrap without pushing the photo off; same layout in the full-screen view and the
  shared image.
- Estimate: ~0.02–0.04M tokens.

<a id="mycard-colours"></a>

## My card: any brand colour

Today My card offers only a handful of colours. Users should be able to match their own brand:
- **More ready-made colours:** about 24 curated swatches (deep and light tones across the colour wheel,
  plus black, charcoal and navy for corporate brands).
- **Custom colour:** a colour picker (hue / shade square) and a **hex code** field (e.g. `#E4002B`), so a
  brand's exact colour can be typed in.
- **From your logo:** after uploading a logo or photo, the app suggests its main colours (computed on the
  phone, offline); tap one to use it.
- **Second colour (optional):** an accent for the icons and wave shapes, picked the same way.
- **Readability is automatic:** text and icons switch between white and dark depending on how light the
  chosen colour is, so any colour stays readable.
- Recently used colours are remembered; the shared image and QR screen use the same colours.
- Estimate: ~0.05–0.1M tokens.

<a id="settings-sections"></a>

## Settings: grouped sections (Android style) + Information

Today Settings is one long page that doesn't look friendly. New layout like Android's own Settings:
a section title, then rows with an icon, a name and the current value underneath; tapping a row opens
its choice (dialog or small page).

- **Display:** Theme (Phone default / Light / Dark) · App language (flag + name) · Picture in lists.
- **Scanning:** Open the app on (Camera / Home) · "No back" button side · Default country code.
- **My card:** QR code show / hide and size.
- **Plan:** current plan, researches and voice notes left, "Upgrade" (opens the Pro screen below).
- **Information:** About us · Legal notice · Terms of use · Privacy policy.
  - Each opens a simple page in the app (works offline); Privacy can also link to the website version.
  - **Needed from the owner:** company name, address and contact for About us / Legal notice
    (a legal notice / "Impressum" is required in Germany, Austria and Switzerland). Terms of use and
    Privacy drafted by Claude from the app's real behaviour; to be reviewed before publishing.
- Estimate: ~0.08–0.15M tokens.

<a id="card-languages-bundled"></a>

## Card languages: Chinese and Japanese built in (no checkboxes)

- Today Chinese, Japanese, Korean and Hindi card reading are optional downloads switched on with checkboxes.
- **Plan:** bundle **Chinese and Japanese** readers in the app and remove those checkboxes (they are read
  automatically). Korean and Hindi stay as optional downloads (or are bundled too if the size is fine).
- **Size:** about **4 MB per language** (Google's figure for a bundled reader, per phone type).
  Through Google Play each phone downloads only its own type, so Chinese + Japanese add **~8 MB**
  (the app goes from ~10 MB to ~18 MB on Play; the test APK with both phone types grows by ~16 MB).
- **Speed:** every scan would also run the Chinese and Japanese readers. They run in parallel, but on slower
  phones reading may take a few tenths of a second longer. Measure; if needed, run them only when the
  Latin reader finds Chinese/Japanese-looking text or very little text.
- Estimate: ~0.03–0.06M tokens.

<a id="pro-export"></a>

## Export for Pro: CSV, Contacts, CRM

Bulk export of selected / all cards (paid plans):
- **CSV (Excel)**: already there; keep it, plus the ZIP with photos and voice notes.
- **Contacts:** the user chooses how:
  - **One .vcf file with all selected cards** (default): nothing is mixed into the phone's contacts until
    the user decides. The file can be kept, emailed, opened in Google Contacts / Outlook / iPhone, and
    importing it still creates one contact per card.
  - **Save to phone contacts:** each card becomes its own contact (name, title, company, phones, emails,
    websites, address, card photo as picture, memo in the notes), in the account the user picks.
    So they don't get lost among other contacts, they're also put in a **contact label / group**:
    "Maxility Cards" or the project's name (e.g. "Gitex 2026"), easy to filter in the Contacts app.
    Needs the Contacts permission once. Duplicates (same phone or email): skip / update / add anyway.
- **CRM:** in two steps:
  1. **CRM-ready CSV files** (no account needed): one tap creates a CSV in exactly the import format of
     **HubSpot, Salesforce, Zoho CRM, Pipedrive** (their column names, first/last name split, lead source =
     project / event). The user uploads it with the CRM's "Import contacts". Estimate ~0.08–0.15M tokens.
  2. **Direct sync** later: sign in to the CRM inside the app and send leads automatically (each CRM needs
     its own developer setup and login), or via **Zapier / Make** (one webhook, works with thousands of
     apps). Estimate ~0.3–0.6M tokens for the first CRM, then less for each next one.
- Estimate for CSV + Contacts + CRM-ready CSVs: ~0.12–0.25M tokens.

<a id="pro-button"></a>

## Pro button and plans screen

- A small **PRO** button (crown / star) in the top bar of Home and the card list. Tapping it opens a
  plans screen comparing what each plan includes:

| | Free | Event Pass | Pro Yearly | Lifetime |
|---|---|---|---|---|
| Price | $0 | **$1.99** (30 days, no renewal) | **$9.99** / year | **$25** once |
| New cards | 25 first month, then 20 / month | Unlimited | Unlimited | Unlimited |
| Export (CSV, Contacts, CRM) | No | Yes | Yes | Yes |
| Full card sharing | Photo + name only | Yes | Yes | Yes |
| Gallery view | Medium photos, no screenshots | Full | Full | Full |
| AI included | No | 3 researches + 3 voice notes (30 days) | 3 + 3 (30 days) | 3 + 3 (30 days) |

- **AI Pack: $4.99**, a slider splits it between researches and voice notes (no credits).
- On a paid plan the button shows the plan name / days left instead of "PRO".
- Prices shown come from Google Play in the user's currency; the table above is in US dollars.
- Estimate: ~0.08–0.15M tokens.

<a id="gallery-view"></a>

## Future: Gallery view and card pictures in lists

### Gallery view

- A third view next to **Contact view** (today's "Cards" view) and **Table view** (today's "Sheet" view).
- Card photos shown big, one at a time: **swipe left / right** to go through them, like a phone's photo gallery.
  Easier to find a card by its look or logo than opening cards one by one.
- Name and company under each photo; tap to open the card. A button flips to the back of the card, if there is one.
- A thin strip of small thumbnails at the bottom to jump quickly.
- Uses the current project, search, filter and sort, so you can swipe through only one event's cards.
- Works best after "Better card photos" (cropped to the card, sharper, zoomable).
- **Screenshot protection (free plan only):** so the gallery can't be used to screenshot cards and turn them
  into text instead of paying for export:
  - Gallery view shows a **medium-size** photo; full sharpness and zoom only when a card is **opened**.
  - **Screenshots blocked** (Android "secure" screen: screenshots and screen recordings come out black,
    preview hidden in recent apps) in Gallery view and the full-screen photo.
  - **Paid plans:** no restrictions.
  - Card page and lists are **not** blocked: they'd mostly annoy honest users, and the free scan limit
    (20 new cards/month) already caps what can be copied. A photo of the screen with another phone can't be
    blocked by any app.

### Card picture instead of the initial

- In Contact view and Table view, show a small **card photo** (card-shaped thumbnail) instead of the coloured
  first-letter circle.
- **Setting** "Picture in lists": *Card photo* (default) or *Contact photo / initials* (today's look).
- Fallbacks: no card photo → contact photo → initials.
- Estimate (both): ~0.2–0.35M tokens.

<a id="theme"></a>

## Settings: light / dark theme

- The app already has a dark theme, but it only follows the phone's setting.
- New option in Settings, **Theme**: *Phone default* (today's behaviour), *Light* or *Dark*. Applies immediately.
- Estimate: ~0.03–0.05M tokens.

<a id="capture-modes"></a>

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



<a id="icon-recognition"></a>

## Future: icon recognition (social + phone icons)

Cards often show only a logo next to a handle (Instagram logo + "@maxility"). Today that's saved as a bare
"@maxility" with no platform; the app only understands links, labels ("IG: @name") and handles.

- **Where to look:** OCR already gives each text line's position; icons sit just left of a handle, link or number,
  so only that small square is checked (fast, few false hits).
- **Colour doesn't matter:** the crop is turned black-and-white first, so brand-coloured, grey, gold or
  white-on-dark logos are all recognised; colour is only an extra hint.
- **Small offline model** (about 1–3 MB, run with ML Kit): Facebook, Instagram, LinkedIn, X, old Twitter bird (→ X),
  Snapchat, TikTok, YouTube, Telegram, or "not a logo".
- **Fills the right field:** Instagram logo + "@maxility" → instagram.com/maxility. One handle next to several logos
  is saved for each of them.
- **Phone icons too:** WhatsApp, phone, mobile and fax icons next to numbers set the phone label automatically.
- **When unsure, change nothing** (keeps today's behaviour rather than guessing wrong).
- Not possible: a row of logos with no handle next to them ("follow us"), since there's nothing to save.
- **How it's made (no cost, nothing needed from the account owner):** logo outlines from the open-licence
  Simple Icons set; thousands of generated variations (colours, sizes, blur, tilt, card backgrounds);
  trained with TensorFlow and bundled in the app. Google's own logo detector (Cloud Vision) was rejected:
  online, paid, and sends the photo off the phone.
- **Testing:** 30–50 photos of real cards with social / WhatsApp icons to measure accuracy before release.
- Estimate: ~0.5–0.8M tokens, +1–3 MB app size.

<a id="my-card"></a>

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

<a id="calendar"></a>

## Future: add to calendar

- "Add to calendar" button on a card (and on follow-up reminders): opens the phone's calendar app
  (Google Calendar, Outlook, Samsung Calendar…) with an event already filled in, e.g.
  "Follow up: Jordan Rivers – Northwind Logistics", date/time, and phone, email, project and memo in the notes.
- Works offline; the calendar app syncs it to the Google or Microsoft account the user chooses.
- Also: export one or many follow-ups as an .ics file (opens in any calendar).
- Estimate: ~0.1–0.2M tokens.

<a id="ai-features"></a>

## AI features (online, Pro)

Competitors offer AI meeting transcription/summaries and "Research with AI" (see docs/competitor-notes.md).
Everything else stays on the phone; AI only runs when the user taps it, and only what's needed is sent.

<a id="memo"></a>

### Memo: voice note or typed text (all plans)

- **Remove live speech-to-text** from the memo pop-up. On-device dictation was tested and is not accurate
  enough; wrong text makes the app look bad.
- The memo pop-up offers two choices: **record a voice note** (saved as audio) or **type a note**.
- **No automatic recording:** today the pop-up starts recording as soon as the photo is taken (if microphone
  permission was already given), which records the conversation before the user is ready. The pop-up must
  open idle; recording starts only when **Record** is pressed, and stops when pressed again.
  (Small fix, can be done on its own before the rest of this section.)
- Free plan keeps both.
- **Update texts that promise live speech-to-text** once it's removed: first-run guide screen 2
  ("Talk, don't type… it's turned into a note") in all languages, and the store listing
  ("TALK, DON'T TYPE"). New wording: record a voice note or type a note (AI transcription on paid plans).

<a id="ai-transcription"></a>

### AI transcription of voice notes (AI Pack)

- On a card's voice note: **"Transcribe"** sends the audio to the AI through our Firebase server (see
  [AI server](#relay-script)) and saves the text in the memo. Free plan sees the button with a Pro badge.
- The card's details (name, company, services) are sent along so names and products are spelled correctly.
- Same call adds a short **summary** and suggests **tags, lead stage and a follow-up date** (user confirms).
- No internet at the event: transcription waits in a queue and runs once online (WorkManager).
- Counts as **1 voice note** (up to 2 minutes; a longer note counts as 2).
- Model: **Gemini Flash** (transcript + summary in one call, ~$0.005 per note). Test ~10 real memos with the
  users' accents (noisy hall, Arabic + English mixed) before launch; OpenAI or ElevenLabs Scribe if accuracy
  needs it.
- Estimate: ~0.2–0.4M tokens.

<a id="research-lead"></a>

### Research this lead (AI Pack)

- Button on the card page: sends only **name, title, company and website** to Gemini with Google Search.
  Runs only when the user taps it (EU "profiling" rules). Counts as **1 research** (~$0.04–0.07 cost).
- **Research profile (decided):**
  1. **Person:** role, seniority, location, short public bio.
  2. **Company:** what they do, industry, size, headquarters, founded, website; funding or revenue only if
     public, marked "estimate"; recent news (last 12 months).
  3. **Why they matter to you:** based on what the user sells (written once in Settings).
  4. **3 talking points** and a **ready follow-up message** (email / WhatsApp), editable.
  5. **Suggested tag** Hot / Warm / Cold, with the reason.
  6. **Sources**, and a warning when the AI isn't sure it found the right person. LinkedIn **search** link
     (LinkedIn profiles can't be read: login wall, no scraping).
  7. **Save to card** (adds the profile to the card's notes).
- **Free for everyone (no AI):** card check (does the email's domain accept mail, does the website load:
  catches scanning mistakes) and seniority worked out from the title.
- **Not doing:** emails / phones / profile pictures from data suppliers (cost, EU privacy risk, goes against
  "private"). Maybe later as a paid "Find missing email" for badge scans.
- Estimate: ~0.3–0.5M tokens.

<a id="ai-credits"></a>

### AI Pack and starter allowance (decided)

- **No "credits".** Users buy **researches** and **voice notes**.
- **One Google Play product: AI Pack, $4.99**, one-time, buy as many as you like, **max 10 per purchase
  ($49.90)**. You receive ~$4.24 per pack after Google Play's 15%.
- **Default pack: 20 researches + 50 voice notes.**
- **Build your own:** sliders for researches (0–100) and voice notes (0–100). Rule **1 research = 5 voice
  notes**, so one pack = 30 researches, or 150 voice notes, or any mix. The price goes up in $4.99 steps;
  room left in the last pack is offered as extra voice notes.
  - One pack, any split: margin ~50% (all research, expensive lookups) to ~82% (all voice notes).
  - 100 researches + 100 voice notes = 4 packs ($19.96), AI cost ~$4.80–7.50, margin ~56–72%.
- The app tells the server the chosen split before payment; the server grants it once Google confirms the
  purchase, and removes it on a refund.
- **Expiry:** each pack expires **12 months** after purchase, oldest used first. The period is a server
  setting only the owner can change (new purchases only). Expiry shown before purchase and in the app.
- **Starter allowance:** no free AI on the free plan. Every premium purchase (Event Pass, Pro Yearly,
  Lifetime) includes **3 researches + 3 voice notes**, valid **30 days**, once per purchase (tied to the
  Google Play receipt).
- Store listing must say clearly: "Lifetime covers all offline features. AI features use the AI Pack."

<a id="relay-script"></a>

### AI server: Firebase (Belgium) with email sign-in (decided)

Owned by the **App server** chat. Everything else stays on the phone, works offline and needs no server.

- **Firebase project `maxility-cards`**, Firestore in **europe-west1 (Belgium)**.
- **Sign-in:** email accounts through Firebase Authentication, **passwordless** (type your email, tap the
  link). Google sign-in optional, never required. Only for AI; the rest of the app needs no account.
  Packs follow the account to a new phone. In-app **Delete my account** + a web deletion page (Google Play
  requires it).
- **Cloud Functions:** hold the AI keys (never in the app), check Google Play purchases, keep balances
  (researches, voice notes, expiry, starter allowance) in Firestore, call Gemini, handle refunds
  (real-time notifications), per-user daily limits.
- **Low upkeep:** budget kill-switch that pauses AI if the month's bill passes a set amount; AI model names in a
  server setting with an automatic fallback model; automatic expiry, refunds and deletion; error alerts by
  email. Still needed now and then: yearly Android target update, a redeploy every 2–3 years.
- **Costs:** Gemini + Google Search: 5,000 free searches/month for the whole project (~1,600 researches),
  then $14 per 1,000. Prices checked 27 Nov 2026, mostly third-party sources.
- **Payments:** Google Play handles payment, card fraud checks, chargebacks and sales tax/VAT. No Stripe.
  Enrol in Google Play's **15% service fee tier** (otherwise one-time purchases pay 30%).
- **Owner setup:**
  - Done 27 Nov 2026 (free Spark plan): project created, Android app added, Google sign-in on, Firestore.
  - Before the closed test (once the company billing exists): Blaze plan + budget alerts, Cloud Functions,
    Gemini on the paid tier (the free tier may use the data), App Check, signing-key SHA-1 / SHA-256.
  - Play Console: `ai_pack` product ($4.99, multi-quantity), service account for purchase checks, real-time
    notifications (Pub/Sub), 15% fee tier.
- **Work:** `server/` (functions, Firestore rules, emulator tests); app: email sign-in, buy screen with
  sliders, balances, AI buttons, research profile, card check, Delete my account; privacy policy, data
  safety, deletion page, setup guide. Built and tested on the Firebase emulator first (no billing needed).
- Estimate: ~0.8–1.2M tokens (server + app).

<a id="pricing"></a>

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
  - **Lifetime:** **$25** (decided).
- Google Play adjusts prices per country; prices can be changed later without an app update.
- **Payments handled by Google Play Billing:** the app checks plan purchases with Google Play on the phone
  (works offline). Event Pass = Google "prepaid plan" (expires by itself, no auto-renew); Yearly = subscription;
  Lifetime = one-time purchase. AI Pack purchases are checked by the [AI server](#relay-script).
- Later, if needed: plan receipts checked on the same Firebase server, or RevenueCat (best when the iPhone
  version is added).
- **"Add to contacts":** free.
- **Sharing a single card:** free plan shares the **card photo + name only**; sharing the full details as text
  (phones, emails, address, memo…) is paid. Shared cards end with a small "Scanned with Maxility Cards" line,
  which advertises the app for free.
- Why this is enough: the free limit is on scanning (20 new cards/month), so workarounds like sharing cards to
  yourself and pasting them into an AI chat can never export more than that.

<a id="going-global"></a>

## Going global

**Target markets:** countries with strong currencies and buying power **where people go to trade shows
and events**. Not targeted for now: Arabic-speaking countries and Israel (Arabic and Hebrew app interface
not planned), mainland China (no Google Play there; needs Chinese app stores and a local company).

- **Done:** app text in translation files, in-app **language picker** in Settings (also Android 13+'s own
  per-app language screen), **18 languages:** English, German, Spanish, French, Italian, Portuguese
  (Portugal + Brazil), Dutch, Danish, Swedish, Polish, Russian, Ukrainian, Turkish, Japanese, Korean,
  Chinese (Simplified + Traditional). A check in every build makes sure no language is missing a text.
- **App language:** follows the phone by default; any language can be chosen in Settings.
  The picker shows each language with a **flag next to its own name** (e.g. 🇩🇪 Deutsch, 🇧🇷 Português (Brasil)).
  The name stays next to the flag because one language covers several countries (English, Spanish, Portuguese).
- **Next languages (proposal, picked by buying power + trade-show activity):**
  - First: Norwegian, Finnish, Czech, Hungarian, Greek, Slovak, Slovenian, Croatian, Romanian, Malay (Singapore / Malaysia).
  - Maybe later (big trade shows, lower spending): Thai, Indonesian, Vietnamese, Hindi.
  - Not planned: Hebrew, Arabic interface, other right-to-left languages.
  - Translations are written by Claude; have a native speaker check the biggest markets (Japanese, German,
    Brazilian Portuguese…) before launch.
  - Estimate: ~0.1–0.15M tokens for the first group.
- **Store listings (later, before publishing to Google Play):** translate the listing into every app
  language. Google Play shows the listing in the **phone's language** (falls back to English); per-country
  listings (different screenshots / wording) are possible later. Prices are set per country by Google.
  Apple's App Store works by country first, then language. Estimate: ~0.05–0.1M tokens.
- **Reading cards:** Latin-alphabet languages already work. Chinese/Japanese/Korean/Hindi via Google's
  reader models, downloaded on demand. Multi-language keywords for titles, company types, addresses
  (GmbH, SARL, S.L., Geschäftsführer, Directeur…). International phone formatting (libphonenumber).
- **Voice memos:** AI transcription (paid) understands most languages.
- **Arabic card reading (postponed, not a priority):** options when picked up again: A) build Tesseract 5 from
  source (better accuracy, ~8–9 MB, needs explicit OK to run its build from GitHub), or B) older Tesseract 3
  from Maven Central (less accurate, ~11 MB).

<a id="custom-fields"></a>

## Custom fields

- User-created fields (e.g. "Sister company"), working like built-in columns: sheet, card page, export, reorder.
- **Label matching** (no AI, no extra size): "Sister company: ABC Trading" fills the matching custom field.
- **Other info is being removed** (see "Card page as a clean view"): unmatched text is no longer saved there,
  and Other info leaves the card page, Table view and **exports**. The raw text read from the card stays
  hidden and is used **only for search**: it is **not exported** (it never was) and not shown.
- Existing fields and data are not changed.
- An offline AI model was considered and rejected: the smallest useful ones are hundreds of MB.

<a id="product-features"></a>

## Product features (for selling)

- **Already built:** duplicate detection (merge / keep both), first-run guide, dark mode (follows the phone;
  Settings switch is a to-do), crash reports (sent only with the user's OK), privacy policy + website,
  Play data-safety answers (docs/play-store), lead tags and stages, favourites, filter & sort, ZIP export with photos.
- **Still to do (must-haves):** iOS version, cloud backup, backup/restore (import a ZIP back), CRM export
  (HubSpot, Salesforce, Zoho).
- **Still to do (differentiators):** follow-up reminders, ready-made follow-up email / WhatsApp messages,
  team mode (shared event project, leads per staff member), after-event report.
- **Later:** badge scanning, email-signature scanning (own digital card: see its own section above).

<a id="cloud-sync"></a>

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
- **Marked "Recommended":** in Settings the "Sync with Google Drive" row shows a small **Recommended** label
  with one line underneath: "Back up your cards automatically, so they aren't lost if the phone is lost or
  the app is reinstalled."
- **Reminder while sync is off** (gentle, never during scanning):
  - after the first 10 cards, then about once a month: "40 cards aren't backed up. Turn on Google Drive sync?"
    with **Turn on** / **Not now** / **Don't ask again**;
  - before uninstall isn't possible to catch on Android, so the reminder is the safeguard (and Backup and
    restore is the manual alternative).

### One-time setup needed (by the account owner)

- **Google:** a free Google Cloud project with the Drive API enabled and an Android OAuth client
  (needs the app's package name `com.maxility.cards` and the signing key's SHA-1 fingerprint).
- **OneDrive:** an app registration in Microsoft Entra (Azure) with the package name and signature hash.

### Do first: a permanent signing key

Updates only install over the existing app if they're signed with the same key, and Google/Microsoft
sign-in is tied to that key too. Create a permanent release key, keep it safe (outside the repository),
and sign every build with it.

<a id="ci-signing"></a>

## Builds signed with the permanent key (GitHub Secrets)

- Today GitHub builds are signed with a random temporary key, so every new APK conflicts with the one
  installed before ("App not installed"), and updating means uninstalling (losing the cards).
- Put the permanent signing key in GitHub's encrypted **Secrets** (the owner adds 4 secrets; never pasted
  in chat), and the build signs both editions with it. From then on every APK installs as an update.
- Keep two offline backups of the key (encrypted USB + password manager); never on the web host.
- Estimate: ~0.01–0.02M tokens.

<a id="before-publishing"></a>

## Before publishing on Google Play

- Update the **privacy policy** and **Data safety** answers for what was added since: NFC, Contacts
  (export to phone contacts), gallery import, and later the AI features (what is sent, to whom).
- Update the store listing texts (already reworded for voice / typed notes) and take new screenshots.
- Small clean-up: remove texts and code left from the old live speech-to-text.
- Turn on **Play App Signing** (Google keeps the app's signing key; a lost upload key can be replaced).
- Estimate: ~0.03–0.06M tokens.

<a id="owner-todo"></a>

## Owner to-do (no build cost)

- Make the GitHub repository **private** and rename it (e.g. `maxility-cards`).
- Add the signing key to GitHub Secrets (steps given when "Builds signed with the permanent key" is done).
- Company name, address and contact for About us / Legal notice.
- Native-speaker check of the main translations (Japanese, German, Brazilian Portuguese…).
- Google Cloud project for Drive sync (walked through when cloud sync starts).
- 30–50 photos of real cards with social / WhatsApp icons (for icon recognition testing).

<a id="more-features"></a>

## More product features (from the competitor review)

<a id="batch-scan"></a>

### Batch scanning

- Keep shooting card after card ("3 photos captured · Continue"), then review all of them on one screen
  (name, company, email, phone), untick wrong ones and **Save selected**. Faster at a busy stand.
- Estimate: ~0.3–0.5M tokens.

<a id="reminders"></a>

### Follow-up reminders

- "Remind me" on a card (tomorrow, in 3 days, next week, pick a date): a phone notification at that time
  that opens the card. A "Follow-ups" list on Home. Works offline.
- Estimate: ~0.1–0.2M tokens.

<a id="follow-up-messages"></a>

### Ready-made follow-up messages (removed 4 Dec)

- Was built 28 Nov; removed 4 Dec as the owner asked (they looked cheap). No message templates anywhere.

<a id="event-report"></a>

### After-event report

- For a project (event): number of leads, by stage and tag, hot leads first, notes; shared as a PDF / image
  or exported with the cards.
- Estimate: ~0.1–0.2M tokens.

<a id="activity-history"></a>

### Activity history

- A dated log on each card: notes, calls, meetings, deals ("Called on 3 Dec: send price list"), with
  voice notes and the follow-up reminders in the same timeline.
- Estimate: ~0.3–0.5M tokens.

<a id="field-types"></a>

### Custom field types

- Custom fields today are text only. Add dropdown (choose from a list), yes / no switch, multi-select and
  long text, usable in filters and exports.
- Estimate: ~0.2–0.35M tokens.

<a id="email-signature"></a>

### Email signature from My card

- Generate an email signature (name, title, company, phones, links, small QR) from My card, to paste into
  Gmail / Outlook.
- Estimate: ~0.15–0.3M tokens.

<a id="badge-scan"></a>

### Badge scanning

- Scan event badges (QR / barcode on the visitor badge) into a card, like the QR mode, with the badge's
  name and company when the code holds them.
- Estimate: ~0.15–0.3M tokens.

<a id="wallet-pass"></a>

### Google Wallet pass for My card

- Add My card to Google Wallet so the QR is one tap away. Needs a small server part (Google signs passes).
- Estimate: ~0.3–0.5M tokens.

<a id="team-mode"></a>

### Team mode

- A shared event project for a team: each staff member scans on their own phone, the leads come together,
  with who met whom. Needs a server (or cloud sync as the shared place).
- Estimate: ~1–2M tokens.

<a id="ios-version"></a>

### iPhone version

- The same app for iPhone (App Store). A separate app build: either rewritten in Swift or the Android code
  moved to a shared multi-platform setup. Needs a Mac and an Apple developer account ($99 / year).
- Estimate: ~3–5M tokens (rough; the biggest item by far).

<a id="other-ideas"></a>

## Other ideas

- Save a copy of each card photo to the phone's Gallery (a "Maxility" album).

<a id="scan-window"></a>

## Scan window

- After the front photo: "Now scan the back, if there is one", with the No back button.
- NFC mode: the camera is off; a large NFC symbol with pulsing rings and "Waiting for a tap".

<a id="more-phones"></a>

## More than 5 numbers on a card

Some cards list 6+ numbers; the app keeps 5 and can drop the important one (e.g. the mobile). The owner will send an example card.

<a id="mycard-fields"></a>

## My card fields

- Default fields: Name, Title, Company, Phone, Email, Website; "+ Add field" for more phones / emails, address,
  LinkedIn, Instagram, X, Facebook, YouTube, TikTok, WhatsApp, Telegram, Snapchat and other links.
- Each field shows its platform logo (Font Awesome Free, CC BY 4.0); Settings → My card → Icon colours: the card's
  colours or each platform's own colours.
- Address is on the card, the shared image and in the QR vCard; Services is a multi-line text; photo size slider.

<a id="ai-multi-contact"></a>

## Cards with several sites (Locations)

- The card stays one contact (the person); each site is a named Location with its own address, phone and fax
  (e.g. "Plastics Factory (Dubai)"). Cards with one address look as before.
- Offline reading: a block starts at a site heading (Factory, Plant, Showroom, Office, Branch, Warehouse… in 10
  languages; the city in capitals before it) and collects the address and T / F numbers until the next heading.
- Card page: Locations section; edit form: "+ Add location". vCard and phone contacts label every address and
  number with the site; CSV: Address = first site plus an "Other locations" column; search and backups include them.
- Later (App server chat): the AI card check returns the sites as structured locations for complex cards.

<a id="admin-access"></a>

## Admin access

- Server setting `config/app.admins`: Firebase user IDs (not emails). Admins use AI without packs (daily limits,
  kill switch and budget guard still apply) and the app unlocks every paid feature and shows "Admin".
- To add yourself: sign in once in the app, copy your User UID in Firebase → Authentication, add it to `admins`.

<a id="ai-translate-card"></a>

## Card translation (AI Pack)

- Decided: a third slider "Translations" in the AI Pack; the default pack includes 5 on top (20 researches +
  50 voice notes + 5 translations, $4.99); premium purchases include 3 translations with the starter.
- Suggested rate, to confirm: 1 voice note = 2 translations (1 research = 5 voice notes = 10 translations).
- Done already: a voice note is up to 1 minute (a longer one counts per started minute); (?) info sheets on the
  plans and AI Pack screens.


<a id="build-30-nov"></a>

## Build of 30 Nov (owner's personal edition)

- Batch scanning: renamed "Batch"; front + back per card; scans kept as drafts and "Keep / Discard" asked on Back.
- Scan accuracy (status: test): camera focuses before the photo; contrast boost and 90° / 270° retry when little
  text is read; look-alike fixes in common business words (Dlvision → Division); Arabic-Indic digits → 0-9;
  phone numbers checked with libphonenumber (fake numbers from the Arabic side dropped); email domain fixed from
  the website on the card; changed or doubtful fields marked ⚠ after the scan; new "Group" field read from
  "Subsidiary of / Division of / Member of / Part of". Left: count check, merge on rescan, raw-text view.
- Brands: not read offline (logos rarely have readable text); left for the AI research.
- Own AI key (personal edition only, status: test): Settings → Scanning → AI key: Google Gemini, ChatGPT or
  Claude, Test / Remove, key encrypted with Android Keystore in storage that is never backed up. "Read with AI"
  on a card (⋮) and after a scan, with old → new review; optional automatic run when a scan looks poor.
  Code in `app/.../ownkey/` (separate from the App server chat's `ai/`); hidden in the store edition.
- My card banner image (status: test): 3:1 crop, opacity, automatic white / dark text; on My card, full-screen
  QR and share images. Not in the email signature (needs the image hosted online).

<a id="work-4-dec"></a>

## Work of 4 Dec (branch claude/app-build, not built into an APK yet)

- **App colour** (status: test): Settings → General → App colour. Blue is the default; presets Emerald green,
  Teal, Purple, Red, Orange, Grey; Phone wallpaper colours (Android 12+); Custom with a colour picker. All shades
  are made from the colour, too-light colours are darkened so text stays readable; light and dark theme.
- **Pricing page** (status: test): Settings → Information → Pricing, the plans side by side with ticks and crosses;
  AI perks shown with a red X and "Coming soon". Prices come from Google Play; without Play none are shown.
  "Enter promo code" waits for the own promo codes (App server chat).
- **Launch without AI** (status: test): switch `ai.enabled` (off) checked; plans screen shows the AI perk as Coming
  soon; store listing, short descriptions in 27 languages, data safety and privacy policy written for the launch,
  AI texts kept for the AI update.
- **Scan accuracy part 2** (status: test): "Check fields against the photo" after a scan (each field editable, the
  photo zooms to where it was read, doubtful fields marked, count check "The card seems to show 3 phone numbers,
  2 were read"); "Scan again to improve" merges the next shot into the card; Greenhouse card fixes (Arabic only
  when real Arabic words are read, logo noise dropped, website fragments dropped, country lists such as
  "UAE | KSA | QATAR | OMAN" kept out of the address, address lines next to the address kept), with tests.
- **Small changes:** follow-up message templates removed; Gallery album "Business Cards"; "Default country code"
  explained (hint + Scanning help); My card QR and icon settings moved to the My card edit screen.
- **Store graphics** re-rendered in Blue with "Batch" mode; the 512 px icon now comes from the owner's design.
- **App icon** (status: test): the owner's design redrawn as vector shapes (`tools/app-icon/make_icon.py`): adaptive
  icon with a black background and the card in front, themed one-colour icon (Android 13+), Play Store 512 px icon as a
  full black square, logo with transparent corners in `website/`. No white corners anywhere.

<a id="next-release"></a>

## Public launch tonight (direct APK link), 4 Dec: built, to test

Built on `claude/app-build`, merged to `main`. Store edition only, shared as an APK on the owner's website.

- [x] Company and brand "Maxility", address "United Arab Emirates" (app pages, website/privacy.html).
- [x] Pricing page shows the same prices as the plans screen.
- [x] In-app Terms and Privacy match the launch without AI (promo codes and feedback described; AI "later update").
- [x] Promo codes live, no sign-in: anonymous Firebase account, Firestore `promoCodes/{CODE}`, Event Pass for N days,
  once per phone; security rules + emulator tests. Enter in Settings → Plan, plans screen, Pricing page, upgrade offer.
- [x] Plan buttons say "Coming soon" (no payments until the licence); "Enter promo code" is the main button.
  Payments switch: build with `-Ppayments.enabled=true`.
- [x] Feedback form (Settings → Information → Send feedback): message + optional email, saved to Firestore `feedback`.
- [x] Version number goes up with every CI build (1.0.<run number>).
- [ ] Owner: Firebase console setup (enable Anonymous sign-in, publish `server/firestore.rules`, create codes):
  steps in `server/README.md` → "Promo codes and feedback".
- [ ] Owner: test on the phone.
- Note: small hook in the App server chat's area: `ai/AiService.kt` ignores the anonymous account.
