# Maxility Cards

Android business-card scanner (`com.maxility.cards`, Kotlin + Jetpack Compose). Works offline; only the
paid AI features (voice-note transcription, lead research) go online through a Firebase server.

## The roadmap: one place for decisions and order

**Shared roadmap:** https://claude.ai/artifact/8Wpf4MUnXhxVaVLGomnHtF

It is the single source of truth for what to build, in what order, and every decision made. Every chat uses
this one; never create another roadmap page. Read and update it with the `ArtifactData` tool
(collections `topics` and `items`; a topic has `title`, `chat`, `status` (idea | planned | in-progress | test | done | postponed), `summary`, `estimate`, `order`,
`section` (index group, e.g. "Next features"), `dependsOn` (list of topic ids), `next` (position in the "Next up" order, 0 = not queued); an item has `topic`,
`kind` = setup | task | decision | note, `text`, `done`, `answer`, `order`).

- **Before executing:** read the topic, check that every topic in `dependsOn` is `done`, then set the topic's
  `status` to `in-progress` and note the branch in its `summary`. A topic another chat has `in-progress`
  belongs to that chat: don't change its area.
- **While discussing:** write every decision into the roadmap (answer the decision item, or add a note).
  Chats can't see each other's conversations; only what's in the roadmap is shared.
- **Estimates:** keep `estimate` in the form "~0.1–0.2M" (millions of tokens); the page adds them up per section and for any selection.
- **After finishing:** tick the items (`done: true`), set `status` to `done` (or back to `planned` with what's
  left), and update `ROADMAP.md`, the text copy in the repo.
- The owner only starts building when they say **"Go"**. Discussing, proposing and planning are fine before.

## Areas per chat

- **App server chat:** `server/` (Firebase functions, Firestore rules, emulator tests) and the app's AI
  parts (`app/src/main/java/com/maxility/cards/ai/`, sign-in, AI Pack buy screen, AI buttons). Owns every
  decision about AI, the AI Pack, sign-in and the server.
- **Features chat:** everything else in `app/`, `website/`, `docs/`, `design-system/`.
- If a change needs the other chat's area, keep it to a small hook and note it in the roadmap.

## Repository

- `main` is the shared branch; work on your own branch and merge into `main` when a topic is done, so the
  next chat starts from the latest version.
- CI (`.github/workflows/android.yml`) builds the app and runs `tools/check_translations.py`; changes that
  only touch documents, `website/`, `design-system/` or `server/` skip the app build.
- Signing keys live outside the repository (`/signing`, GitHub Secrets); never commit them.
- Design guide: `design-system/README.md`.
