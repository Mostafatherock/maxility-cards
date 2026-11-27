// Renders the icons used to train the on-device icon model as black-on-transparent PNG masks.
// Icons: Font Awesome Free (CC BY 4.0, https://fontawesome.com/license/free). Output: out/<class>/<name>.png
import { Resvg } from "@resvg/resvg-js";
import { mkdirSync, readFileSync, readdirSync, writeFileSync, rmSync } from "fs";

const FA = "node_modules/@fortawesome/fontawesome-free/svgs";
// Class → icons (style/name). The old Twitter bird counts as X.
export const CLASSES = {
  facebook: ["brands/facebook", "brands/facebook-f", "brands/facebook-square"],
  instagram: ["brands/instagram", "brands/instagram-square"],
  linkedin: ["brands/linkedin", "brands/linkedin-in"],
  x: ["brands/x-twitter", "brands/twitter", "brands/twitter-square", "brands/square-x-twitter"],
  snapchat: ["brands/snapchat", "brands/snapchat-ghost", "brands/snapchat-square"],
  tiktok: ["brands/tiktok"],
  youtube: ["brands/youtube", "brands/youtube-square"],
  telegram: ["brands/telegram", "brands/telegram-plane"],
  whatsapp: ["brands/whatsapp", "brands/whatsapp-square"],
  phone: ["solid/phone", "solid/phone-alt", "solid/phone-flip", "solid/phone-square", "solid/phone-square-alt", "solid/square-phone", "solid/square-phone-flip", "solid/phone-volume"],
  mobile: ["solid/mobile", "solid/mobile-alt", "solid/mobile-screen", "solid/mobile-screen-button", "solid/mobile-button", "solid/mobile-android", "solid/mobile-retro"],
  fax: ["solid/fax"],
};
// "None": other common card icons and shapes that must not be mistaken for the classes above.
const NONE = [
  "solid/envelope", "regular/envelope", "solid/globe", "solid/location-dot", "solid/location-pin", "solid/house", "solid/building",
  "regular/building", "solid/user", "regular/user", "solid/briefcase", "solid/star", "regular/star", "solid/circle", "regular/circle",
  "solid/square", "regular/square", "solid/check", "solid/link", "solid/at", "solid/hashtag", "solid/calendar", "regular/calendar",
  "solid/clock", "regular/clock", "solid/print", "solid/camera", "solid/heart", "regular/heart", "solid/shield", "solid/leaf",
  "solid/gear", "solid/bolt", "solid/cloud", "solid/map", "solid/flag", "solid/tag", "solid/truck", "solid/plane", "solid/car",
  "brands/apple", "brands/google", "brands/microsoft", "brands/amazon", "brands/android", "brands/github", "brands/pinterest",
  "brands/reddit", "brands/skype", "brands/spotify", "brands/viber", "brands/weixin", "brands/line", "brands/vimeo",
];

function render(style, name, out) {
  let svg;
  try { svg = readFileSync(`${FA}/${style}/${name}.svg`, "utf8"); } catch { return false; }
  svg = svg.replace("<svg ", '<svg fill="#000" ');
  const png = new Resvg(svg, { fitTo: { mode: "height", value: 96 }, background: "rgba(0,0,0,0)" }).render().asPng();
  writeFileSync(out, png);
  return true;
}

rmSync("out", { recursive: true, force: true });
let n = 0;
for (const [cls, list] of Object.entries({ ...CLASSES, none: NONE })) {
  mkdirSync(`out/${cls}`, { recursive: true });
  for (const id of list) {
    const [style, name] = id.split("/");
    if (render(style, name, `out/${cls}/${style}_${name}.png`)) n++;
    else console.warn("missing", id);
  }
}
console.log(`rendered ${n} icons`);
