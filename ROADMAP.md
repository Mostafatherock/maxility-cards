# Future plans

Ideas agreed for later. Not built yet.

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
