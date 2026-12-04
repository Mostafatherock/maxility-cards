// Renders the logo and Play Store icon PNGs from the SVGs made by make_icon.py.
// Run from the repo root: node tools/app-icon/render.mjs
import { createRequire } from "module";
const { chromium } = createRequire(import.meta.url)("playwright");
import { fileURLToPath } from "url";
import path from "path";
import fs from "fs";

const here = path.dirname(fileURLToPath(import.meta.url));
const root = path.join(here, "..", "..");
const browser = await chromium.launch();
for (const [svg, out, size] of [
  ["play-icon.svg", "docs/play-store/graphics/icon-512.png", 512],
  ["logo.svg", "website/logo-512.png", 512],
  ["logo.svg", "tools/app-icon/logo-1024.png", 1024],
]) {
  const page = await browser.newPage({ viewport: { width: size, height: size } });
  const data = fs.readFileSync(path.join(here, svg), "utf8").replace('width="1254" height="1254"', `width="${size}" height="${size}"`);
  await page.setContent(`<html><body style="margin:0;background:transparent">${data}</body></html>`);
  await page.locator("svg").screenshot({ path: path.join(root, out), omitBackground: true });
  console.log("wrote", out);
  await page.close();
}
await browser.close();
