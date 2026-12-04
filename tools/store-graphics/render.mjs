// Renders the Google Play graphics from graphics.html into docs/play-store/graphics/.
// Run from the repo root: node tools/store-graphics/render.mjs
import { createRequire } from "module";
const { chromium } = createRequire(import.meta.url)("playwright");
import { fileURLToPath } from "url";
import path from "path";

const here = path.dirname(fileURLToPath(import.meta.url));
const out = path.join(here, "..", "..", "docs", "play-store", "graphics");
const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 1200, height: 2000 }, deviceScaleFactor: 1 });
await page.goto("file://" + path.join(here, "graphics.html"));
// ONLY=feature,shot1 renders just those (e.g. to keep the icon while the owner's own icon design is pending).
const only = (process.env.ONLY || "").split(",").filter(Boolean);
for (const [id, name] of [["icon", "icon-512.png"], ["feature", "feature-1024x500.png"], ["shot1", "screenshot-1-scan.png"], ["shot2", "screenshot-2-leads.png"], ["shot3", "screenshot-3-my-card.png"]]) {
  if (only.length && !only.includes(id)) continue;
  await page.locator("#" + id).screenshot({ path: path.join(out, name) });
  console.log("wrote", name);
}
await browser.close();
