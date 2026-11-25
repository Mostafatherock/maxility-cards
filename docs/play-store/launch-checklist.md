# Launch checklist (Google Play)

1. **Accounts**
   - [ ] Google Play developer account ($25 once): personal, or organisation with a D-U-N-S number
   - [ ] Payments profile + bank account (to receive money); tax info
2. **Your details** (send to Claude to fill in, or edit yourself)
   - [ ] Real support email (replace `support@maxility.com` in `website/*`, `docs/play-store/*`, `app/build.gradle.kts` → `SUPPORT_EMAIL`)
   - [ ] Your name or company name in `website/privacy.html`
   - [ ] Brand colour + logo / app icon (512×512)
3. **Website** (needs a public URL for the privacy policy)
   - [ ] Upload the `website/` folder to your hosting (e.g. maxility.com/cards/) or GitHub Pages
4. **Build**: `./gradlew :app:bundleStoreRelease` → `app/build/outputs/bundle/storeRelease/app-store-release.aab`
   (signed with the upload key in `signing/`; keep the keys safe). Enroll in **Play App Signing** when uploading.
5. **Play Console**
   - [ ] Create app → listing texts from `docs/play-store/listing.md`, screenshots, feature graphic, icon
   - [ ] Products from `docs/play-store/data-safety.md` (IDs must match exactly)
   - [ ] Data safety, content rating, target audience, ads = no
   - [ ] **Closed test** with ≥12 testers for 14 days (personal accounts); add yourself as license tester
   - [ ] Apply for production → publish
6. **After launch**
   - [ ] Watch crash-report emails and reviews; send screenshots of anything odd for fixes
