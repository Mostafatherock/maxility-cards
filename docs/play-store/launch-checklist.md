# Launch checklist (Google Play)

1. **Accounts**
   - [ ] Google Play developer account ($25 once): personal, or organisation with a D-U-N-S number
   - [ ] Payments profile + bank account (to receive money); tax info
2. **Your details** (send to Claude to fill in, or edit yourself)
   - [ ] Real support email (replace `support@maxility.com` in `website/*`, `docs/play-store/*`, `app/build.gradle.kts` → `SUPPORT_EMAIL`)
   - [x] Your name or company name and address in `website/privacy.html`, `website/delete-account.html` and `app/build.gradle.kts` → `COMPANY_NAME` / `COMPANY_ADDRESS`
   - [ ] Brand colour + logo / app icon (512×512)
3. **Website** (needs a public URL for the privacy policy)
   - [ ] Upload the `website/` folder to your hosting (e.g. maxility.com/cards/) or GitHub Pages
4. **AI server** (steps in `server/README.md`)
   - [ ] Blaze plan + budget alert, Gemini API key saved as the `GEMINI_API_KEY` secret (never paste it in a chat)
   - [ ] Email-link sign-in on, Google sign-in on, App Check (Play Integrity) registered
   - [ ] `app/google-services.json` with the upload and Play signing SHA-256 fingerprints; as the `GOOGLE_SERVICES_JSON` GitHub Secret for CI
   - [ ] Play service account linked (purchase checks) + Pub/Sub topic for refunds
   - [ ] `firebase deploy` from `server/`
5. **Build**: `./gradlew :app:bundleStoreRelease` → `app/build/outputs/bundle/storeRelease/app-store-release.aab`
   (signed with the upload key in `signing/`; keep the keys safe). Enroll in **Play App Signing** when uploading.
   - [ ] For CI builds: GitHub Secrets `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`
6. **Play Console**
   - [ ] Create app → listing texts from `docs/play-store/listing.md` (translations in `docs/play-store/listings/`), screenshots, feature graphic, icon
   - [ ] Products from `docs/play-store/data-safety.md` (IDs must match exactly, incl. `ai_pack_1`…`ai_pack_10`); join the 15% fee tier
   - [ ] Account deletion URL (`delete-account.html`) and the contacts-permission declaration
   - [ ] Data safety, content rating, target audience, ads = no
   - [ ] **Closed test** with ≥12 testers for 14 days (personal accounts); add yourself as license tester
   - [ ] Apply for production → publish
7. **After launch**
   - [ ] Watch crash-report emails and reviews; send screenshots of anything odd for fixes
   - [ ] Test icon recognition on real cards (Instagram / WhatsApp logos next to handles)
   - [ ] Check the Gemini spend against the monthly budget in the server settings
