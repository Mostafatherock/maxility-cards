#!/usr/bin/env python3
"""
Made-up business cards for the reader accuracy test (roadmap best-reader-07).

Every name, number, email and company here is invented. Each card is drawn three times with small differences
(shift, blur, noise, light), like three photos taken in a row, so the test can compare one photo with three
(FrameVote). Writes JPEGs and cards.json (the expected fields) to the output folder, normally
app/src/androidTest/assets/cards (not committed; the workflow makes them before the test).

Needs Pillow with libraqm (Arabic shaping) and the fonts below (Ubuntu: fonts-dejavu fonts-liberation
fonts-noto-core fonts-wqy-microhei).

    python3 tools/reader-test/make_cards.py app/src/androidTest/assets/cards
"""
import json
import math
import os
import random
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H = 2000, 1143  # 1.75:1, about what the app keeps from a photo

FONTS = {
    "sans": "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
    "sans-bold": "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
    "serif": "/usr/share/fonts/truetype/noto/NotoSerif-Regular.ttf",
    "serif-italic": "/usr/share/fonts/truetype/noto/NotoSerif-Italic.ttf",
    "lib": "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
    "lib-bold": "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
    "cjk": "/usr/share/fonts/truetype/wqy/wqy-microhei.ttc",
    "arabic": "/usr/share/fonts/truetype/noto/NotoSansArabic-Regular.ttf",
    "arabic-bold": "/usr/share/fonts/truetype/noto/NotoSansArabic-Bold.ttf",
}
ICONS = {"phone": "☎", "mobile": "✆", "mail": "✉", "web": "⌂", "pin": "⌖"}

# (id, region, layout, theme, extras, fields)
# fields: name, title, company, phones [(label, number)], emails, websites, address,
#         plus optional lines drawn but not expected in a field: "slogan", "cn"/"ar" lines.
CARDS = [
    ("01", "AE", "left", "light", {}, dict(name="Karim Haddad", title="General Manager", company="Brightline Media LLC",
        phones=[("M", "+971 58 111 2222"), ("T", "+971 4 333 4444")], emails=["karim@brightlinemedia.ae"],
        websites=["www.brightlinemedia.ae"], address="Office 1204, Bay Square, Business Bay, Dubai")),
    ("02", "AE", "center", "light", {}, dict(name="Sara Al Mansoori", title="Marketing Director", company="Gulf Pearl Trading",
        phones=[("Mobile", "+971 50 765 4321")], emails=["sara.m@gulfpearl.com"], websites=["gulfpearl.com"],
        address="Al Quoz Industrial Area 3, Dubai")),
    ("03", "GB", "right", "light", {"icons": True}, dict(name="Oliver Bennett", title="Senior Architect", company="Stonebridge Design Ltd",
        phones=[("", "+44 20 7946 0321"), ("", "+44 7700 900456")], emails=["o.bennett@stonebridge-design.co.uk"],
        websites=["www.stonebridge-design.co.uk"], address="14 Hatton Garden, London EC1N 8AT")),
    ("04", "US", "logo", "light", {"slogan": "Building tomorrow, today"}, dict(name="Emily Carter", title="Sales Manager", company="Northwind Solutions Inc.",
        phones=[("Office", "+1 415 555 0142"), ("Cell", "+1 415 555 0199")], emails=["emily.carter@northwind-solutions.com"],
        websites=["northwind-solutions.com"], address="500 Market Street, San Francisco, CA 94105")),
    ("05", "AE", "left", "dark", {"icons": True}, dict(name="Rahul Menon", title="Operations Manager", company="Falcon Logistics FZE",
        phones=[("", "+971 55 222 8899")], emails=["rahul@falconlogistics.ae"], websites=["www.falconlogistics.ae"],
        address="Jebel Ali Free Zone, Dubai")),
    ("06", "DE", "center", "light", {"font": "serif"}, dict(name="Lukas Schneider", title="Vertriebsleiter", company="Rheinmetall Werkzeuge GmbH",
        phones=[("Tel", "+49 211 5550 1234"), ("Mobil", "+49 151 2345 6789")], emails=["l.schneider@rmw-werkzeuge.de"],
        websites=["www.rmw-werkzeuge.de"], address="Königsallee 22, 40212 Düsseldorf")),
    ("07", "FR", "right", "light", {"font": "serif-italic"}, dict(name="Camille Dubois", title="Directrice Commerciale", company="Lumière Cosmétiques",
        phones=[("", "+33 1 42 68 53 00")], emails=["camille.dubois@lumiere-cosmetiques.fr"], websites=["lumiere-cosmetiques.fr"],
        address="18 rue de Rivoli, 75004 Paris")),
    ("08", "AE", "logo", "dark", {"icons": True}, dict(name="Fatima Khan", title="Account Executive", company="Desert Rose Events",
        phones=[("", "+971 52 444 1188")], emails=["fatima@desertroseevents.com"], websites=["www.desertroseevents.com"],
        address="Dubai Media City, Building 7")),
    ("09", "SG", "left", "light", {"tilt": 6}, dict(name="Daniel Tan", title="Business Development Manager", company="Merlion Tech Pte Ltd",
        phones=[("", "+65 6789 1234"), ("", "+65 9123 4567")], emails=["daniel.tan@merliontech.sg"], websites=["merliontech.sg"],
        address="1 Raffles Place, Singapore 048616")),
    ("10", "AE", "center", "light", {"tilt": -8, "glare": True}, dict(name="Ahmed Youssef", title="Chief Executive Officer", company="Nile Star Contracting",
        phones=[("M", "+971 56 789 0123")], emails=["ahmed@nilestar.ae"], websites=["www.nilestar.ae"],
        address="Mussafah M-14, Abu Dhabi")),
    ("11", "CN", "left", "light", {"cn_above": True}, dict(name="David Wang", title="Sales Manager", company="Guangming Technology Co., Ltd.",
        phones=[("", "+86 138 0013 8000")], emails=["david.wang@gmkj.cn"], websites=["www.gmkj.cn"],
        address="Nanshan District, Shenzhen", cn_lines=["王小明", "销售经理", "深圳光明科技有限公司"])),
    ("12", "CN", "center", "light", {"cn_only": True}, dict(name="李华", title="总经理", company="上海华彩印刷有限公司",
        phones=[("", "+86 21 6234 5678"), ("", "+86 139 1234 5678")], emails=["lihua@huacai-print.cn"], websites=["www.huacai-print.cn"],
        address="")),
    ("13", "AE", "left", "light", {"ar_above": True}, dict(name="Omar Saleh", title="Sales Manager", company="Gulf Star Trading LLC",
        phones=[("", "+971 50 123 4567")], emails=["omar@gulfstar.ae"], websites=["www.gulfstar.ae"],
        address="Deira, Dubai", ar_lines=["عمر صالح", "مدير المبيعات", "شركة نجمة الخليج للتجارة"])),
    ("14", "SA", "right", "light", {"ar_above": True, "icons": True}, dict(name="Noura Al Qahtani", title="HR Director", company="Riyadh Medical Group",
        phones=[("", "+966 11 465 2200"), ("", "+966 55 321 7788")], emails=["n.alqahtani@rmg.com.sa"], websites=["www.rmg.com.sa"],
        address="King Fahd Road, Riyadh", ar_lines=["نورة القحطاني", "مديرة الموارد البشرية"])),
    ("15", "IN", "logo", "light", {"blur": 1.6}, dict(name="Priya Sharma", title="Product Designer", company="Lotus Digital Studio",
        phones=[("", "+91 98765 43210")], emails=["priya@lotusdigital.in"], websites=["lotusdigital.in"],
        address="Koramangala, Bengaluru 560034")),
    ("16", "AE", "center", "dark", {"low_contrast": True}, dict(name="James Whitfield", title="Partner", company="Whitfield & Cole Legal Consultants",
        phones=[("T", "+971 4 555 0909")], emails=["james@whitfieldcole.com"], websites=["whitfieldcole.com"],
        address="DIFC, Gate Village 4, Dubai")),
    ("17", "ES", "left", "light", {"font": "lib"}, dict(name="Lucía Fernández", title="Gerente de Ventas", company="Olivares del Sur S.A.",
        phones=[("", "+34 954 22 33 44")], emails=["lucia.fernandez@olivaresdelsur.es"], websites=["www.olivaresdelsur.es"],
        address="Calle Sierpes 45, Sevilla")),
    ("18", "TR", "right", "light", {"icons": True, "tilt": 4}, dict(name="Emre Yılmaz", title="Export Manager", company="Anadolu Tekstil A.Ş.",
        phones=[("", "+90 212 555 7788")], emails=["emre@anadolutekstil.com.tr"], websites=["anadolutekstil.com.tr"],
        address="Merter, İstanbul")),
    ("19", "AE", "logo", "light", {"slogan": "Freight • Customs • Warehousing", "icons": True}, dict(name="Vikram Patel", title="Branch Manager", company="Swift Cargo Services",
        phones=[("", "+971 4 887 6655"), ("", "+971 50 998 1122")], emails=["vikram@swiftcargo.ae"], websites=["www.swiftcargo.ae"],
        address="Al Garhoud, Dubai")),
    ("20", "AE", "left", "light", {"perspective": True}, dict(name="Hannah Müller", title="Event Coordinator", company="Expo Partners FZ-LLC",
        phones=[("", "+971 54 333 2211")], emails=["hannah@expopartners.ae"], websites=["expopartners.ae"],
        address="Dubai World Trade Centre")),
    ("21", "US", "center", "light", {"noise": 18}, dict(name="Michael Brooks", title="VP Engineering", company="Cobalt Robotics",
        phones=[("", "+1 646 555 0187")], emails=["mbrooks@cobaltrobotics.io"], websites=["cobaltrobotics.io"],
        address="225 Park Avenue South, New York")),
    ("22", "AE", "right", "dark", {"icons": True, "glare": True}, dict(name="Layla Hassan", title="Interior Designer", company="Oasis Living Interiors",
        phones=[("", "+971 58 765 4433")], emails=["layla@oasisliving.ae"], websites=["www.oasisliving.ae"],
        address="Jumeirah Lake Towers, Cluster X")),
    ("23", "IT", "left", "light", {"font": "serif"}, dict(name="Marco Rossi", title="Responsabile Acquisti", company="Ferrara Alimentari S.r.l.",
        phones=[("", "+39 02 8765 4321")], emails=["m.rossi@ferrara-alimentari.it"], websites=["ferrara-alimentari.it"],
        address="Via Torino 12, Milano")),
    ("24", "AE", "logo", "light", {"tilt": -5, "blur": 1.2, "icons": True}, dict(name="Yousef Darwish", title="Project Engineer", company="Emirates Steel Structures",
        phones=[("", "+971 2 555 1212"), ("", "+971 50 444 7878")], emails=["y.darwish@emsteel.ae"], websites=["www.emsteel.ae"],
        address="ICAD 2, Abu Dhabi")),
]


def font(kind, size):
    return ImageFont.truetype(FONTS[kind], size, layout_engine=ImageFont.Layout.RAQM)


def draw_card(spec, variant, rng):
    cid, region, layout, theme, ex, f = spec
    bg, fg, accent = ((247, 245, 240), (25, 25, 30), (180, 40, 40)) if theme == "light" else ((22, 30, 45), (240, 240, 240), (230, 180, 60))
    if ex.get("low_contrast"):
        fg = (150, 160, 175)
    img = Image.new("RGB", (W, H), bg)
    d = ImageDraw.Draw(img)
    base = ex.get("font", "sans")
    bold = {"sans": "sans-bold", "serif": "serif", "serif-italic": "serif-italic", "lib": "lib-bold"}[base]
    cjk = ex.get("cn_only")

    blocks = []  # (text, font, color, icon)
    if ex.get("cn_above"):
        blocks.append((f["cn_lines"][0], font("cjk", 74), fg, None))
    if ex.get("ar_above"):
        for i, t in enumerate(f["ar_lines"]):
            blocks.append((t, font("arabic-bold" if i == 0 else "arabic", 64 if i == 0 else 46), fg, None))
    blocks.append((f["name"], font("cjk" if cjk else bold, 92 if not cjk else 96), fg, None))
    blocks.append((f["title"], font("cjk" if cjk else base, 48), accent, None))
    if ex.get("cn_above"):
        blocks.append((f["cn_lines"][1], font("cjk", 44), accent, None))
    company_block = (f["company"], font("cjk" if cjk else bold, 58), fg, None)
    if layout != "logo":
        blocks.append(company_block)
        if ex.get("cn_above"):
            blocks.append((f["cn_lines"][2], font("cjk", 46), fg, None))
    contact = []
    icons = ex.get("icons")
    for label, number in f["phones"]:
        icon = ICONS["mobile" if label in ("M", "Mobile", "Cell", "Mobil") else "phone"] if icons else None
        contact.append(((label + " " if label and not icons else "") + number, font(base, 44), fg, icon))
    for e in f["emails"]:
        contact.append((e, font(base, 44), fg, ICONS["mail"] if icons else None))
    for w in f["websites"]:
        contact.append((w, font(base, 44), fg, ICONS["web"] if icons else None))
    if f["address"]:
        contact.append((f["address"], font(base, 40), fg, ICONS["pin"] if icons else None))

    def put(x, y, text, fnt, color, icon, anchor="la"):
        if icon:
            ifnt = ImageFont.truetype(FONTS["sans"], int(fnt.size * 1.1))
            if anchor == "ra":
                d.text((x, y), text, font=fnt, fill=color, anchor=anchor)
                tw = d.textlength(text, font=fnt)
                d.text((x - tw - fnt.size * 1.5, y), icon, font=ifnt, fill=accent, anchor="la")
                return
            d.text((x, y), icon, font=ifnt, fill=accent)
            x += int(fnt.size * 1.5)
        d.text((x, y), text, font=fnt, fill=color, anchor=anchor)

    if layout == "left":
        y = 110
        for t, fnt, c, ic in blocks:
            put(120, y, t, fnt, c, ic); y += int(fnt.size * 1.35)
        y = max(y + 40, 600)
        for t, fnt, c, ic in contact:
            put(120, y, t, fnt, c, ic); y += int(fnt.size * 1.45)
    elif layout == "center":
        y = 110
        for t, fnt, c, ic in blocks + [("", font(base, 30), fg, None)] + contact:
            if t:
                put(W // 2, y, t, fnt, c, None, anchor="ma")
            y += int(fnt.size * 1.38)
    elif layout == "right":
        y = 110
        for t, fnt, c, ic in blocks:
            put(W - 120, y, t, fnt, c, None, anchor="ra"); y += int(fnt.size * 1.35)
        d.line([(120, 560), (W - 120, 560)], fill=accent, width=4)
        y = 610
        for t, fnt, c, ic in contact:
            put(W - 120, y, t, fnt, c, ic, anchor="ra"); y += int(fnt.size * 1.45)
    else:  # logo: company big at the top left with a mark, person lower right, contacts bottom left
        d.ellipse([110, 100, 250, 240], fill=accent)
        d.text((180, 170), f["company"][0], font=font(bold, 90), fill=bg, anchor="mm")
        put(290, 120, company_block[0], font(bold, 70), fg, None)
        if ex.get("slogan"):
            put(290, 215, ex["slogan"], font("serif-italic", 36), accent, None)
        y = 360
        for t, fnt, c, ic in blocks:
            put(W - 120, y, t, fnt, c, None, anchor="ra"); y += int(fnt.size * 1.35)
        y = 640
        for t, fnt, c, ic in contact:
            put(120, y, t, fnt, c, ic); y += int(fnt.size * 1.45)
    if ex.get("slogan") and layout != "logo":
        put(120, H - 90, ex["slogan"], font("serif-italic", 34), accent, None)

    # --- the "photo": a little different each time -------------------------------------------------
    pad = 140
    photo = Image.new("RGB", (W + 2 * pad, H + 2 * pad), (90, 85, 80))
    dx, dy = rng.randint(-12, 12), rng.randint(-10, 10)
    photo.paste(img, (pad + dx, pad + dy))
    tilt = ex.get("tilt", 0) + rng.uniform(-0.6, 0.6)
    if tilt:
        photo = photo.rotate(tilt, resample=Image.BICUBIC, fillcolor=(90, 85, 80))
    if ex.get("perspective"):
        k = 70
        photo = photo.transform(photo.size, Image.QUAD, (k, 0, 0, photo.height, photo.width, photo.height - k // 2, photo.width - k, k // 3), Image.BICUBIC)
    photo = photo.crop((pad // 2, pad // 2, photo.width - pad // 2, photo.height - pad // 2))
    if ex.get("glare"):
        g = Image.new("L", photo.size, 0)
        gd = ImageDraw.Draw(g)
        cx, cy = int(photo.width * (0.6 + rng.uniform(-0.05, 0.05))), int(photo.height * 0.35)
        gd.ellipse([cx - 260, cy - 120, cx + 260, cy + 120], fill=200)
        g = g.filter(ImageFilter.GaussianBlur(70))
        photo = Image.composite(Image.new("RGB", photo.size, (255, 255, 255)), photo, g)
    blur = ex.get("blur", 0) + rng.uniform(0, 0.7)
    if blur:
        photo = photo.filter(ImageFilter.GaussianBlur(blur))
    noise = ex.get("noise", 6)
    if noise:
        n = Image.effect_noise(photo.size, noise).convert("RGB")
        photo = Image.blend(photo, n, 0.08)
    light = rng.uniform(0.9, 1.08)
    photo = photo.point(lambda v: max(0, min(255, int(v * light))))
    return photo


def expected(spec):
    cid, region, layout, theme, ex, f = spec
    return {
        "id": cid, "region": region, "layout": layout, "notes": sorted(k for k in ex if k not in ("font",)),
        "name": f["name"], "title": f["title"], "company": f["company"],
        "phones": [n for _, n in f["phones"]], "emails": f["emails"], "websites": f["websites"], "address": f["address"],
    }


def main(out):
    os.makedirs(out, exist_ok=True)
    rng = random.Random(7)
    for spec in CARDS:
        for v in "abc":
            draw_card(spec, v, rng).save(os.path.join(out, f"{spec[0]}_{v}.jpg"), quality=88)
    with open(os.path.join(out, "cards.json"), "w", encoding="utf-8") as fh:
        json.dump([expected(s) for s in CARDS], fh, ensure_ascii=False, indent=1)
    print(f"{len(CARDS)} cards x 3 photos -> {out}")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "app/src/androidTest/assets/cards")
