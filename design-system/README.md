# Maxility Cards: design guide

Direction: **"Image-led, quiet frame"**. Card photos are the hero; the app steps back on warm neutral
greys with **one** deep emerald colour for actions. In the app the values live in
`app/src/main/java/com/maxility/cards/ui/Theme.kt`; `styles.css` holds the same values (work in progress).

## Foundations
- **Colours:** use theme roles, never raw hex. `primary` (emerald) = actions only. Greys (`surface*`) for
  everything else. `error` for destructive things. Stage / tag colours carry meaning, never decoration.
  Every text/background pair was checked for contrast (≥ 4.5:1) in light and dark.
- **Font:** IBM Plex Sans, Material 3 type scale. Titles `titleMedium`/`headlineSmall`, body `bodyLarge`,
  labels above values `labelMedium` in `onSurfaceVariant`.
- **Shape:** squarer: 4px (small), 6–8px (cards, buttons), 12px (sheets, dialogs, grouped sections).
- **Depth:** flat. Surfaces are separated by tone (`surfaceContainerLowest` on `surface`), not shadows.
  The only shadow is under card photos.
- **Spacing:** 4dp grid; 16dp screen edges; 8dp between related items, 16–24dp between groups.
- **Touch:** every tappable thing is at least 48×48dp.

## Buttons: which one for what
| Use | Component |
|---|---|
| The ONE main action on a screen (Scan, Save, OK) | Filled button (primary) |
| Secondary action next to it | Outlined or text button |
| Actions in dialogs | Text buttons (confirm on the right) |
| Quick contact actions (call, WhatsApp, email, web, map) | Round filled icon buttons, one row, small label under |
| Less common actions (share, add to contacts, move, photo, delete) | Top-bar ⋮ menu |
| Delete | Only in a menu, always with a confirmation, in `error` colour |

## Screen rules
1. One focus and one main action per screen.
2. Show only filled information; empty fields appear only in edit forms.
3. View first, edit behind a pencil.
4. Group related details in rounded sections with dividers between rows, icon on the left, small label
   above the value.
5. No gradients, no decorative colour blocks; colour is for actions and meaning.
6. The same thing looks the same everywhere (one chip style, one button family).

## Main screens
- **Home:** calm header (app name, My card, Settings), stat tiles, one big Scan button, recent scans.
- **Camera:** dark mask outside the card frame; only the card area is saved; shutter is the only big control.
- **After-scan pop-up:** what was read, tags + stage, voice note (idle until Record), typed note, OK.
- **Card view:** avatar, name, title, company, "Business card" chip, one action row, details sections,
  memo, project + date. Pencil = edit; ⋮ = everything else.
- **Lists / table / gallery:** card photo thumbnails (planned), tags and stage as small chips.
