# Play Console answers: data safety, permissions, content

Draft answers based on how the app works today. Double-check each against Google's current forms
(they change) and against Google ML Kit's own data disclosure page before submitting.

## Data safety
- **Does the app collect or share user data?** The app stores data **on the device only**; the developer receives nothing.
  Google's definition of "collected" means data sent off the device. Points to consider:
  - **Google ML Kit** (on-device text/QR reading) may send *diagnostics / app performance* data to Google.
    Check ML Kit's "data disclosure" page and declare what it lists (usually: Diagnostics, not shared, not linked to user).
  - **Google Play Billing**: purchase handling is done by Google Play.
  - **Crash reports**: only sent if the user chooses to, by email. Optional, user-initiated.
  - **Speech-to-text** uses the phone's speech service (a system app such as Google). The app itself doesn't send audio.
- **Is data encrypted in transit?** Nothing is sent by the app itself; Google SDK traffic uses HTTPS. Answer accordingly.
- **Can users request deletion?** Yes: delete cards/projects in the app, or uninstall.

## Permissions declared
- `CAMERA`: scan business cards.
- `RECORD_AUDIO`: voice memos / dictation, only when the user taps the mic.
- `INTERNET` (added by Google libraries): billing, optional language model downloads.
- No contacts permission is needed: "Add to contacts" opens the system contacts app.

## Other forms
- **Ads:** No ads.
- **App access:** All features available without login. In the store edition, the paid features unlock via
  Google Play purchases; give reviewers license-tester access if asked.
- **Content rating:** Business / productivity; no user-generated public content.
- **Target audience:** 18+ (business users); not designed for children.
- **Financial features / health / news:** None.
- **Government app:** No.

## In-app products (Monetization → Products)
| ID | Type | Setup |
|---|---|---|
| `event_pass` | Subscription | one **prepaid** base plan, 30 days, $1.99 |
| `pro_yearly` | Subscription | auto-renewing base plan, 1 year, $9.99, marked best value in the app |
| `lifetime` | One-time product | $19.99–24.99 |
