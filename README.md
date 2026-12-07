# Maxility Cards: business card scanner for Android

Take a photo of a business card and the app instantly:

1. **Reads the card** (front, then optionally the back: take a second photo or tap ✕ to skip) on the device (Google ML Kit OCR, bundled in the app, so it works offline and needs no upload).
   It usually takes a fraction of a second, so you can hand the card straight back.
2. **Reads any QR code** on the card (links, vCards, etc.). A vCard QR is also used to fill in missing fields.
3. **Saves everything to a local database:** name, title, company, services, up to 5 labelled phone numbers
   (Mobile, Office, Fax, WhatsApp…), emails, websites, address, QR links, all raw text, and **a copy of the photo**.
4. **Pops up a memo**: tag the lead (Hot / Warm / Cold or your own, plus the stage), record a voice note
   (only when you press Record) and/or type a note. Tap **OK** and it's saved with the card.

**Projects** work like a folder per event or exhibition: choose the active project on the camera screen
and new cards go straight into it. Move cards between projects, rename or delete projects.

Saved cards dashboard:

- **Cards view** (photo + name, title, company) or **Sheet view**: a spreadsheet with one row per card.
  Tap any cell to edit it; tap the photo to open the full card.
- Columns: Name, Title, Company, Phone 1–5, Email, Email 2, Address, Websites, Services provided, QR link,
  Memo, Scanned date. **Columns** screen: show/hide and reorder them (the order is used in exports too).
- **Select** one, several or all cards (long-press, or the checklist button) and **export** as CSV
  or as a ZIP with the CSV plus each card's photo and voice memo.
- Card page: edit everything, view the photo full-screen, record or add to the memo, call/email/open links,
  **Add to phone contacts**, share, delete.

More:

- **AI (optional, AI Pack):** transcribe voice notes, research a lead, plus a free email & website check. Runs on the
  Firebase server in `server/` (see its README); hidden when the build has no `app/google-services.json`.
- **Cloud sync:** automatic backup to the user's own Google Drive (photos, voice notes, a CSV per project).
- **Exports:** vCard, calendar (.ics), phone contacts, CRM CSVs (HubSpot, Salesforce, Zoho, Pipedrive), full backup / restore.
- **Icon recognition:** a small on-device model (`tools/icon-model/`) reads the social / phone logo next to a handle or number.

Planned features are in [ROADMAP.md](ROADMAP.md); store texts in `docs/play-store/`.

**Languages:** the app is in 28 languages (follows the phone's language). Cards in any Latin-alphabet language,
Latin-letter cards are read on the phone; Chinese is read only when a card has Chinese writing; writing the phone can't read offline (e.g. Arabic) never fills a field, and the user is told. Voice memos can be dictated in the phone's language or a chosen one.

## Install

- Download the APK from the latest run under **Actions → Build APK → Artifacts**: `maxility-cards-personal` (your own copy,
  everything unlocked) or `maxility-cards-google-play` (the store version with plans), or build it yourself (below).
- On the phone, allow "Install unknown apps" for your browser/file manager, then open the APK.
- Requires Android 8.0+.

## Two editions

| Edition | Build | What it is |
|---|---|---|
| **personal** | `./gradlew :app:assemblePersonalRelease` | Your own copy: unlimited, no payments |
| **store** | `./gradlew :app:assembleStoreRelease` | Google Play version: free plan (25 cards the first month, then 20/month), card counter, Event Pass / Pro Yearly / Lifetime, export and full sharing are paid |

### Google Play Console setup (store edition)

Create these products with exactly these IDs:

| Product ID | Type | Set up as |
|---|---|---|
| `event_pass` | Subscription | one **prepaid** base plan, 30 days (does not auto-renew), $1.99 |
| `pro_yearly` | Subscription | one auto-renewing base plan, 1 year, $9.99 |
| `lifetime` | One-time product | $19.99–24.99 |

Payments are checked with Google Play on the phone (no server needed).

## Build

```bash
./gradlew :app:assemblePersonalRelease   # app/build/outputs/apk/personal/release/
./gradlew :app:testPersonalDebugUnitTest    # card-parser tests
python3 tools/check_translations.py         # every language has every text
```

Open the folder in Android Studio to run on a device.

## How it's built

| Part | Tech |
|---|---|
| UI | Kotlin + Jetpack Compose (Material 3) |
| Camera | CameraX, in-memory low-latency capture (~3 MP) |
| OCR / QR | ML Kit Text Recognition + Barcode Scanning (bundled models), run in parallel |
| Field extraction | `CardParser`: on-device heuristics (`app/src/main/java/com/maxility/cards/scan/CardParser.kt`) |
| Database | Room (SQLite), photos and audio in app storage |
| Memo | MediaRecorder (.m4a) voice notes + typed notes |

## Notes / limits

- OCR: ML Kit (Latin letters; Chinese only when present), up to three photos per side compared (FrameVote), tilt straightened; optional Google document scanner; Gemini Nano sorts fields on phones that have it (scan/NanoReader.kt). Accuracy on made-up cards: Actions → Reader accuracy.
- Speech-to-text uses the phone's speech service; for offline use, download the language in
  *Settings → Google → Voice → Offline speech recognition*.
- The release APK is signed with a debug key, so it is fine for personal use. Use your own key before publishing.
