# Maxility Cards: business card scanner for Android

Take a photo of a business card and the app instantly:

1. **Reads the card** on the device (Google ML Kit OCR, bundled in the app, so it works offline and needs no upload).
   It usually takes a fraction of a second, so you can hand the card straight back.
2. **Reads any QR code** on the card (links, vCards, etc.). A vCard QR is also used to fill in missing fields.
3. **Saves everything to a local database:** name, title, company, up to 5 labelled phone numbers
   (Mobile, Office, Fax, WhatsApp…), emails, websites, address, QR links, all raw text, and **a copy of the photo**.
4. **Pops up a memo**: talk and it's converted to text live, or switch to **Voice recording** to keep the audio.
   Tap **OK** and the memo is saved with the card.

Other features: search, edit any field, call/email/open links, **Add to phone contacts**, share a card,
and **export all cards to CSV** (opens in Excel / Google Sheets).

## Install

- Download the APK from the latest run under **Actions → Build APK → Artifacts**, or build it yourself (below).
- On the phone, allow "Install unknown apps" for your browser/file manager, then open the APK.
- Requires Android 8.0+.

## Build

```bash
./gradlew :app:assembleRelease      # app/build/outputs/apk/release/app-release.apk
./gradlew :app:testDebugUnitTest    # card-parser tests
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
| Memo | Android SpeechRecognizer (continuous dictation) or MediaRecorder (.m4a) |

## Notes / limits

- OCR supports Latin-script cards (English, French, etc.). Arabic text is not read by this model yet.
- Speech-to-text uses the phone's speech service; for offline use, download the language in
  *Settings → Google → Voice → Offline speech recognition*.
- The release APK is signed with a debug key, so it is fine for personal use. Use your own key before publishing.
