# Competitor screenshots: notes

Store screenshots shared by the user (Play Store listings of CamCard and other card-scanner apps).
Batches 1–2 (22 images). Analysis and "can we build it" to follow once all images are in.

| # | App / theme | Feature shown | Look & feel |
|---|---|---|---|
| 1 | CamCard AI – "Note and summarize each chat" | AI transcription: live recording or upload audio, transcription log, AI summary of meetings; modes: online meetings, in-person chat, record audio | Soft purple/blue gradients, big rounded tiles |
| 2 | CamCard – "Make every email an opportunity" | Email signature with digital card (photo, title, phone, email, address, homepage, social icons, "Save contact" QR); works with Outlook/Gmail/Mail | Mint-green background, clean white card |
| 3 | CamCard – "Instantly connect with your QR code" | "Share My Card": personal QR with photo, card preview, Edit card / Preview, big SHARE button | Warm peach gradient, bright blue CTA |
| 4 | CamCard – "Make a great first impression" | Digital card designer: theme colours, photo, phone/mobile/email/Instagram/website, social links picker (X, Instagram, LinkedIn, Facebook, TikTok, YouTube, Twitch, Xing) | Bold purple card with waves, colour swatches |
| 5 | BizConnect – "Export to Excel" | List: My card, Groups (5), Processing (5), Saved (25), Sort; bulk menu: Export to Excel, Add to group, Share cards, Delete, Invite | Navy background, plain Material list |
| 6 | (Wallet app) – "Share flexibly" | Share own card via Wallet, QR code or web URL; My card: Edit, Preview, Share, Add to wallet; tabs Scans / My card | Sage green, minimal, hand-drawn arrow |
| 7 | Card scanner – "Groups" | Groups & Tags screen: groups with card counts (My cards, Favourites, Business, Family, Personal, Office), tags (Clients, Favourites…), "+ Add new" | White, big black headline, blue icons |
| 8 | Card scanner – "Connections" | Card page: card image carousel, Call / WhatsApp / SMS buttons, lead stage tabs (General, Prospect, Trial, Customer, Inactive), tags (+Add tag, Client, Prospect, Trial, Lead), Facebook/LinkedIn lookup next to name | White, WhatsApp/Facebook/LinkedIn badges |
| 9 | Card scanner – "Add action" | Activity log per contact: Note / Call / Meeting / Deal, date, time, location, rich-text note | White, dark Save button |
| 10 | Card scanner – "Digital card" | Create own digital card (name, title, company, phone, email, web, address, QR) with a template | White, purple wave template |
| 11 | Card scanner – "Manage" | List with card thumbnails, name + (title – company), date, tag chips; filter by tags, sort by date/name/designation/company/tags, ascending/descending | White, blue filter/sort icons |
| 12 | (Lime-green app) – "Custom fields & team" | Custom field types: dropdown, single-line, long text, toggle, multi-select; Manage team: members, admin role, leads per member | Black + lime green, high contrast |
| 13 | Same – "Voice notes & note histories" | Card page with action icons (call, message, email, map, LinkedIn), "Research with AI", groups chips; dated note history, voice note with playback, recorder with timer (1:00 max) | Black + lime |
| 14 | Same – "Qualify leads with AI" | AI research summary of the person, LinkedIn info, key achievements, "add to profile" | Black + lime |
| 15 | Same – "Auto-sync to your CRM" | Salesforce, HubSpot, Zapier, Pipedrive, Zoho, Microsoft Dynamics 365, Gmail, Excel, Outlook ("8,000+ integrations") | Black + lime, logo wall |
| 16 | Same – "Most accurate scanner" | "Trusted by 2 million professionals"; card page with green card image, action buttons row, "Research with AI", groups | Black + lime, card collage background |
| 17 | CardScan (yellow/black) – "Filter by role, company" | Contacts list A–Z with letter avatars, name / company / title, favourite stars, alphabet side index, filter chips (favourites, tags, roles, companies), bottom nav Home / camera / Contacts | Bright yellow header + white list, big round yellow camera button |
| 18 | CardScan – "Edit contacts & sync to address book" | Edit contact: profile picture, basic info, tags typed as yellow chips (Founder ×, CEO ×), contact info with icons | Yellow, rounded white fields with icons |
| 19 | CardScan – "Automatically added to address book" | Card page: big letter avatar, name, title, company chip; Email / Call / WhatsApp / Website round buttons; business-card photo; edit, favourite, delete in header | Yellow, round icon buttons |
| 20 | CardScan – "Review the contacts you want to save" | Batch review after scanning several cards: thumbnails, name, company, email, phone, Edit, tick to select, "2 of 3 selected", Save Selected | Yellow bordered cards |
| 21 | CardScan – "Snap multiple photos super fast" | Multi-card mode: keep shooting, "2 photos captured · Continue", Multiple Cards toggle, retake, pick from gallery, flash | Camera with yellow corner frame |
| 22 | CardScan – "Scan to contact list automatically" | Home: totals (10 cards, 5 favourites), big "Scan Business Cards" button, Recent Scans with stars | Yellow + white, stat tiles |

## Already in Maxility Cards
- Call / WhatsApp / SMS / email / map / social buttons (8, 13, 16), custom fields (12, text only), projects ≈ groups (7),
  voice memo + speech-to-text (13, partly 1), export to Excel/CSV (5), duplicate detection, multi-language.

## Not yet (candidates)
- Own digital card + share via QR / link / Wallet (2, 3, 4, 6, 10)
- Tags + lead stages (Prospect / Customer…) (7, 8, 11)
- Filter & sort panel (11, 17), A–Z index, favourites/stars (17, 19, 22)
- Batch scanning: snap many cards in a row, then review & save selected (20, 21); import card photo from gallery (21)
- Home dashboard with totals and recent scans (22); bottom navigation with central camera button (17, 22)
- Profile picture / letter avatars (17–19)
- Note history / activity log (Note, Call, Meeting, Deal) (9, 13)
- Custom field types (dropdown, toggle, multi-select) (12)
- Team management (12)
- CRM sync / Zapier (15)
- AI research & meeting summaries (1, 14): planned as opt-in paid features (ROADMAP "AI features")
- Visual polish: colourful onboarding / store screenshots, card-image carousel on the card page

## Analysis (all 22 screenshots)

| # | Feature (screens) | Offline? | Buildable? | Tokens (rough) |
|---|---|---|---|---|
| 1 | Design refresh: brand colour, bottom bar with central camera, round icon buttons, letter avatars (2–4, 17–22) | yes | yes | 0.3–0.6M |
| 2 | Home dashboard: totals, favourites, recent scans, big Scan button (22) | yes | yes | 0.1–0.2M |
| 3 | Favourites / stars (17, 19, 22) | yes | yes | 0.05–0.1M |
| 4 | Contact photo or letter avatar (17–19) | yes | yes | 0.1–0.15M |
| 5 | Tags as chips + lead stages (7, 8, 18) | yes | yes | 0.2–0.4M |
| 6 | Filter & sort, A–Z index (11, 17) | yes | yes | 0.2–0.35M |
| 7 | Custom field types: dropdown, toggle, multi-select, long text (12) | yes | yes | 0.2–0.35M |
| 8 | Batch scanning + review & save selected (20, 21) | yes | yes | 0.3–0.5M |
| 9 | Import card photo from gallery (21) | yes | yes | 0.05–0.1M |
| 10 | Activity history (note/call/meeting/deal) + reminders (9, 13) | yes | yes | 0.3–0.5M |
| 11 | Auto-save to phone contacts (18, 19) | yes | yes | 0.1–0.2M |
| 12 | Own digital card + design + QR share (3, 4, 6, 10) | yes | yes | 0.3–0.5M |
| 13 | Web link page for own card (6) | needs hosting | yes (existing shared host) | 0.2–0.4M |
| 14 | Email signature generator (2) | yes | yes | 0.15–0.3M |
| 15 | Google Wallet pass (6) | needs server | later | 0.3–0.5M |
| 16 | CRM sync: Zapier first, then direct CRMs (15) | online | yes | 0.15–2M |
| 17 | Team management (12) | server (or offline merge) | yes | 0.3–0.6M / 1–2M |
| 19 | Add to calendar (Google / Microsoft): follow-up or meeting event pre-filled with name, company, phone, email, memo; via the phone's calendar app (Google Calendar, Outlook) or an .ics file (user request) | yes | yes | 0.1–0.2M |
| 18 | AI transcription/summary, AI person research (1, 14) | online AI only | yes, as opt-in paid features via our own relay + AI credits (see ROADMAP "AI features") | 0.8–1.4M + running costs |

Offline set (1–12, 14, 19): ~2.6–4.7M tokens.
Suggested order: (1–4) design refresh → (5–6) tags & filters → (8–9) batch scan → (12, 14) own card → (10, 11, 7).
