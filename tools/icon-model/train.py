#!/usr/bin/env python3
"""Trains the on-device icon model (social logos and phone icons next to text on business cards).

1. node render.mjs           -> out/<class>/*.png  (Font Awesome Free icons, CC BY 4.0)
2. python train.py           -> ../../app/src/main/assets/icons.tflite + icons_labels.txt

Synthetic training data: every icon in many looks seen on printed cards: dark on light, light on a
coloured circle / square, outlined, inverted, small and blurry, slightly rotated, on paper textures.
Input to the model: 48x48 grayscale, contrast-stretched to 0..1 (the app does exactly the same).
"""
import os, random, sys, glob
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

SIZE = 48
HERE = os.path.dirname(os.path.abspath(__file__))
OUT_DIR = os.path.join(HERE, "..", "..", "app", "src", "main", "assets")
CLASSES = ["none", "facebook", "instagram", "linkedin", "x", "snapchat", "tiktok", "youtube", "telegram", "whatsapp", "phone", "mobile", "fax"]
PER_CLASS = int(os.environ.get("PER_CLASS", "2200"))
random.seed(7); np.random.seed(7)

def load_masks():
    masks = {}
    for c in CLASSES:
        files = sorted(glob.glob(os.path.join(HERE, "out", c, "*.png")))
        if not files: sys.exit(f"no icons for {c}: run node render.mjs first")
        masks[c] = [Image.open(f).getchannel("A") for f in files]
    return masks

FONTS = [f for f in glob.glob("/usr/share/fonts/**/*.ttf", recursive=True)][:20]

def text_mask():
    """Letters / digits / punctuation: what sits next to icons and must stay "none"."""
    img = Image.new("L", (96, 96), 0)
    d = ImageDraw.Draw(img)
    s = random.choice(["@", "+", "M", "T", "E", "W", "in", "f", "a", "9", "7", "0", "|", "/", "&", "Tel", "Mob", "www", ":", "#", "e", "R", "©", "®"])
    try:
        font = ImageFont.truetype(random.choice(FONTS), random.randint(40, 80)) if FONTS else ImageFont.load_default()
    except Exception:
        font = ImageFont.load_default()
    d.text((random.randint(0, 20), random.randint(0, 15)), s, fill=255, font=font)
    return img

def paper(level):
    bg = np.full((SIZE, SIZE), level, np.float32)
    bg += np.random.normal(0, random.uniform(0, 8), (SIZE, SIZE))
    if random.random() < 0.3:  # gentle gradient / shadow
        g = np.linspace(-random.uniform(0, 25), random.uniform(0, 25), SIZE)
        bg += g[None, :] if random.random() < 0.5 else g[:, None]
    return bg

def compose(mask):
    """Places one glyph mask on a card-like background in a random print style."""
    m = mask.copy()
    if random.random() < 0.7: m = m.rotate(random.uniform(-10, 10), resample=Image.BILINEAR, expand=True)
    scale = random.uniform(0.45, 0.85)
    side = int(SIZE * scale)
    w, h = m.size
    r = side / max(w, h)
    m = m.resize((max(1, int(w * r)), max(1, int(h * r))), Image.LANCZOS)
    glyph = Image.new("L", (SIZE, SIZE), 0)
    ox = (SIZE - m.size[0]) // 2 + random.randint(-5, 5)
    oy = (SIZE - m.size[1]) // 2 + random.randint(-5, 5)
    glyph.paste(m, (ox, oy))
    g = np.asarray(glyph, np.float32) / 255.0

    style = random.random()
    light = random.uniform(190, 255); dark = random.uniform(0, 110)
    if style < 0.45:      # dark glyph on light paper
        img = paper(light) * (1 - g) + dark * g
    elif style < 0.75:    # light glyph on a dark circle / rounded square badge
        badge = Image.new("L", (SIZE, SIZE), 0)
        d = ImageDraw.Draw(badge)
        pad = random.randint(0, 5)
        box = [pad, pad, SIZE - 1 - pad, SIZE - 1 - pad]
        if random.random() < 0.5: d.ellipse(box, fill=255)
        else: d.rounded_rectangle(box, radius=random.randint(0, 14), fill=255)
        b = np.asarray(badge, np.float32) / 255.0
        inner = g * b
        img = paper(light) * (1 - b) + dark * b
        img = img * (1 - inner) + light * inner
    elif style < 0.88:    # outlined circle with the glyph inside
        img = paper(light) * (1 - g) + dark * g
        o = Image.new("L", (SIZE, SIZE), 0)
        ImageDraw.Draw(o).ellipse([1, 1, SIZE - 2, SIZE - 2], outline=255, width=random.randint(1, 3))
        ob = np.asarray(o, np.float32) / 255.0
        img = img * (1 - ob) + dark * ob
    else:                 # light glyph on a dark card
        img = paper(dark) * (1 - g) + light * g
    out = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))
    if random.random() < 0.5:  # small printed icon, read from a phone photo
        small = random.randint(14, 32)
        out = out.resize((small, small), Image.BILINEAR).resize((SIZE, SIZE), Image.BILINEAR)
    if random.random() < 0.5: out = out.filter(ImageFilter.GaussianBlur(random.uniform(0.2, 1.3)))
    return np.asarray(out, np.float32)

def normalize(a):
    lo, hi = np.percentile(a, 2), np.percentile(a, 98)
    return np.clip((a - lo) / max(hi - lo, 1.0), 0, 1)

def noise_patch():
    """Background bits that aren't icons: paper, lines, edges of the card or a photo."""
    img = paper(random.uniform(30, 255))
    if random.random() < 0.6:
        im = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))
        d = ImageDraw.Draw(im)
        for _ in range(random.randint(1, 4)):
            d.line([tuple(np.random.randint(0, SIZE, 2)), tuple(np.random.randint(0, SIZE, 2))], fill=random.randint(0, 255), width=random.randint(1, 4))
        img = np.asarray(im, np.float32)
    return img

def build(masks):
    X, Y = [], []
    for ci, c in enumerate(CLASSES):
        n = PER_CLASS * (2 if c == "none" else 1)
        for i in range(n):
            if c == "none":
                k = random.random()
                a = compose(random.choice(masks["none"])) if k < 0.45 else compose(text_mask()) if k < 0.8 else noise_patch()
            else:
                a = compose(random.choice(masks[c]))
            X.append(normalize(a)); Y.append(ci)
    X = np.stack(X)[..., None].astype(np.float32); Y = np.array(Y)
    idx = np.random.permutation(len(X))
    return X[idx], Y[idx]

def main():
    import tensorflow as tf
    masks = load_masks()
    X, Y = build(masks)
    split = int(len(X) * 0.9)
    model = tf.keras.Sequential([
        tf.keras.layers.Input((SIZE, SIZE, 1)),
        tf.keras.layers.Conv2D(24, 3, padding="same", activation="relu"), tf.keras.layers.MaxPooling2D(),
        tf.keras.layers.Conv2D(48, 3, padding="same", activation="relu"), tf.keras.layers.MaxPooling2D(),
        tf.keras.layers.Conv2D(64, 3, padding="same", activation="relu"), tf.keras.layers.MaxPooling2D(),
        tf.keras.layers.Conv2D(96, 3, padding="same", activation="relu"), tf.keras.layers.GlobalAveragePooling2D(),
        tf.keras.layers.Dropout(0.3),
        tf.keras.layers.Dense(len(CLASSES), activation="softmax"),
    ])
    model.compile(optimizer=tf.keras.optimizers.Adam(2e-3), loss="sparse_categorical_crossentropy", metrics=["accuracy"])
    model.fit(X[:split], Y[:split], validation_data=(X[split:], Y[split:]), epochs=int(os.environ.get("EPOCHS", "14")), batch_size=128, verbose=2,
              callbacks=[tf.keras.callbacks.ReduceLROnPlateau(patience=2, factor=0.5)])
    loss, acc = model.evaluate(X[split:], Y[split:], verbose=0)
    pred = model.predict(X[split:], verbose=0)
    conf = pred.max(1); cls = pred.argmax(1); truth = Y[split:]
    sure = conf >= 0.85
    wrong_sure = np.mean((cls != truth) & sure & (cls != 0))
    print(f"validation accuracy {acc:.3f}; answered at >=0.85 confidence: {sure.mean():.3f}; confident wrong non-none: {wrong_sure:.4f}")
    conv = tf.lite.TFLiteConverter.from_keras_model(model)
    conv.optimizations = [tf.lite.Optimize.DEFAULT]
    conv.target_spec.supported_types = [tf.float16]
    os.makedirs(OUT_DIR, exist_ok=True)
    open(os.path.join(OUT_DIR, "icons.tflite"), "wb").write(conv.convert())
    open(os.path.join(OUT_DIR, "icons_labels.txt"), "w").write("\n".join(CLASSES) + "\n")
    print("wrote", os.path.join(OUT_DIR, "icons.tflite"))

if __name__ == "__main__":
    main()
