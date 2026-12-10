#!/usr/bin/env python3
"""Puts our marker on a real screenshot from his phone, and changes nothing else.

His preference, in his words: real screens, not drawings. So where a real
screenshot exists, the picture the app ships is his own screen with a ring and a
pointing hand over the control to tap. Nothing in the screenshot is redrawn,
retyped or moved, so there is no invented label that can be wrong.

  python3 tools/guides2/mark_shot.py --image /downloads/shot.jpg \
      --box 0.055,0.200,0.215,0.263 --out app/src/main/res/drawable-nodpi/guide_x.png

--box is x0,y0,x1,y1 as fractions of the picture, around the control to mark.
The ring and the hand are the same ones the rendered guides use, drawn by the
same browser, so every picture in the set is marked the same way.
"""
import argparse
import os
import subprocess

HAND_PATH = ('M62 8 c-9 0 -15 7 -15 16 v56 l-7 -9 c-6 -8 -18 -9 -24 -2 -5 6 -4 14 2 21 '
             'l30 37 c7 9 17 14 28 14 h18 c17 0 30 -13 30 -30 v-45 c0 -9 -7 -16 -16 -16 '
             '-8 0 -14 6 -15 13 -1 -8 -7 -14 -15 -14 -8 0 -14 6 -15 13 -1 -7 -6 -12 -13 -12 '
             '-8 0 -14 6 -14 14 V24 c0 -9 -7 -16 -16 -16 z')


def build_html(image, box, w, h):
    x0, y0, x1, y1 = [float(v) for v in box.split(',')]
    left, top = x0 * w, y0 * h
    bw, bh = (x1 - x0) * w, (y1 - y0) * h
    pad = max(bw, bh) * 0.20
    ring = max(3, int(w * 0.0045))
    hand_h = max(26, int(h * 0.055))
    hand_w = int(hand_h * 0.86)
    hx = left - pad * 0.55 - hand_w * 0.30
    hy = top + bh * 0.62
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>
*{{margin:0;padding:0}} html,body{{width:{w}px;height:{h}px;overflow:hidden}}
img.shot{{position:absolute;left:0;top:0;width:{w}px;height:{h}px}}
.ring{{position:absolute;left:{left - pad}px;top:{top - pad}px;width:{bw + 2 * pad}px;height:{bh + 2 * pad}px;
 border:{ring}px solid #3482FF;border-radius:999px;
 box-shadow:0 0 0 {int(ring * 2.4)}px rgba(52,130,255,.18)}}
.hand{{position:absolute;left:{hx}px;top:{hy}px}}
</style></head><body>
<img class="shot" src="file://{os.path.abspath(image)}">
<div class="ring"></div>
<div class="hand"><svg width="{hand_w}" height="{hand_h}" viewBox="0 0 150 176">
<g transform="rotate(-14 75 88)"><path d="{HAND_PATH}" fill="#fff" stroke="#1B1E24"
 stroke-width="7" stroke-linejoin="round"/></g></svg></div>
</body></html>"""


def mark(image, box, out):
    from PIL import Image
    w, h = Image.open(image).size
    tmp = '/tmp/guides2/marked.html'
    os.makedirs(os.path.dirname(tmp), exist_ok=True)
    open(tmp, 'w', encoding='utf-8').write(build_html(image, box, w, h))
    subprocess.run(['google-chrome', '--headless=new', '--disable-gpu', '--hide-scrollbars',
                    '--no-sandbox', '--force-device-scale-factor=1',
                    f'--window-size={w},{h}', f'--screenshot={out}', 'file://' + tmp],
                   capture_output=True, text=True)
    return Image.open(out).size


if __name__ == '__main__':
    ap = argparse.ArgumentParser()
    ap.add_argument('--image', required=True)
    ap.add_argument('--box', required=True)
    ap.add_argument('--out', required=True)
    a = ap.parse_args()
    print(a.out, mark(a.image, a.box, a.out))
