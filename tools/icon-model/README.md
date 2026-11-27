# Icon model (logos and phone icons next to text on cards)

The app reads the small icon just left of a handle or number and turns it into a label the card parser
understands: Instagram logo + "@maxility" → instagram.com/maxility, WhatsApp logo + "+971 …" → WhatsApp.
Classes: none, facebook, instagram, linkedin, x (also the old Twitter bird), snapchat, tiktok, youtube,
telegram, whatsapp, phone, mobile, fax. Model: small CNN, 48×48 grayscale, ~195 KB, runs offline.

## Rebuild

```bash
cd tools/icon-model && npm install && node render.mjs
```

```bash
python3 -m venv .venv && .venv/bin/pip install tensorflow-cpu==2.20.0 pillow numpy && .venv/bin/python train.py
```

`train.py` writes `app/src/main/assets/icons.tflite` and `icons_labels.txt`.

## Results (27 Nov 2026, generated test set)

Validation accuracy 99.1%; at the app's 0.85 confidence threshold it answers 97% of samples and is
confidently wrong on 0.1%. These are synthetic images: measure on 30–50 photos of real cards before release,
and add any missed icon styles to `render.mjs` / the augmentation in `train.py`.

## Licence

Icons: Font Awesome Free by Fonticons, Inc., CC BY 4.0 (https://fontawesome.com/license/free). The
attribution is shown on the app's About page. Brand logos remain trademarks of their owners and are only
used to recognise them.
