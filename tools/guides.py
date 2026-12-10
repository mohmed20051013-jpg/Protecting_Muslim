#!/usr/bin/env python3
"""Draws the readiness diagrams once, and emits both the Android vector drawable
the app ships and a PNG preview for review, so the picture checked is the picture
the phone draws."""
import os, math
from PIL import Image, ImageDraw

W, H = 240, 140
BG     = ('#101528', 1.0)
EDGE   = ('#2B3452', 1.0)
ROW    = ('#1A2138', 1.0)
LABEL  = ('#46527A', 1.0)
TXT    = ('#C9D3F0', 1.0)
ACC    = ('#F0A63C', 1.0)
ACC_SO = ('#F0A63C', 0.22)
ACC_ED = ('#F0A63C', 0.55)

def rect(x, y, w, h, r, fill=None, stroke=None, sw=0.0):
    return dict(k='rect', x=x, y=y, w=w, h=h, r=r, fill=fill, stroke=stroke, sw=sw)

def circ(cx, cy, r, fill=None, stroke=None, sw=0.0):
    return dict(k='circ', cx=cx, cy=cy, r=r, fill=fill, stroke=stroke, sw=sw)

def line(x1, y1, x2, y2, stroke, sw=2.0):
    return dict(k='poly', pts=[(x1, y1), (x2, y2)], fill=None, stroke=stroke, sw=sw)

def poly(pts, fill=None, stroke=None, sw=0.0):
    return dict(k='poly', pts=pts, fill=fill, stroke=stroke, sw=sw)

def frame():
    return [rect(8, 8, 224, 124, 16, BG, EDGE, 1.5)]

def toggle_row(y, on, hl):
    out = []
    if hl:
        out.append(rect(18, y, 204, 28, 10, ACC_SO, ACC_ED, 2))
        out.append(rect(150, y + 11, 58, 6, 3, TXT))
        out.append(rect(30, y + 7, 44, 14, 7, ACC))
        out.append(circ(38, y + 14, 5, BG))
        out.append(circ(38, y + 14, 13, None, ACC_ED, 1.6))
    else:
        out.append(rect(18, y, 204, 28, 10, ROW))
        out.append(rect(150, y + 11, 58, 6, 3, LABEL))
        out.append(rect(30, y + 7, 44, 14, 7, ROW, LABEL, 1.4))
        out.append(circ(66, y + 14, 5, LABEL))
    return out

def rows(hl, n=3):
    out = []
    for i in range(n):
        out += toggle_row(22 + i * 34, on=(i == hl), hl=(i == hl))
    return out

def diagram_notifications():
    d = frame() + rows(0, 2)
    d += [rect(18, 92, 204, 26, 10, ROW), circ(32, 105, 5, ACC),
          rect(46, 99, 120, 6, 3, LABEL), rect(46, 109, 70, 5, 2.5, LABEL)]
    return d

def diagram_exact():
    d = frame() + rows(1, 2)
    d += [circ(46, 110, 15, None, LABEL, 1.6), line(46, 110, 46, 100, TXT, 2.2),
          line(46, 110, 54, 113, TXT, 2.2), circ(46, 110, 2, ACC)]
    return d

def diagram_fullscreen():
    return frame() + rows(2, 3)

def diagram_battery():
    d = frame()
    for i, y in enumerate((22, 56, 90)):
        hl = (i == 2)
        d.append(rect(18, y, 204, 28, 10, ACC_SO if hl else ROW,
                      ACC_ED if hl else None, 2 if hl else 0))
        if hl:
            d.append(circ(40, y + 14, 8, ACC))
            d.append(poly([(36, y + 14), (39, y + 17.5), (45, y + 10.5)], None, BG, 2.6))
            d.append(rect(60, y + 11, 130, 6, 3, TXT))
        else:
            d.append(circ(40, y + 14, 8, None, LABEL, 1.6))
            d.append(rect(60, y + 11, 130, 6, 3, LABEL))
    return d

def diagram_pinning():
    d = frame()
    d.append(circ(120, 64, 16, None, ACC_ED, 3.4))
    d.append(rect(96, 62, 48, 40, 8, ACC_SO, ACC_ED, 2))
    d.append(circ(120, 78, 5, ACC))
    d.append(rect(118, 78, 4, 12, 2, ACC))
    d.append(rect(84, 112, 72, 16, 8, ACC))
    d.append(rect(108, 118, 24, 4, 2, BG))
    return d

def diagram_key():
    d = frame()
    d.append(rect(70, 18, 100, 104, 14, ROW, EDGE, 1.5))
    for i in range(4):
        d.append(circ(93 + i * 18, 48, 6, TXT))
    for i in range(2):
        d.append(circ(93 + i * 18, 78, 6, None, LABEL, 1.6))
    d.append(rect(88, 102, 64, 8, 4, ACC))
    return d

DIAGRAMS = {
    'guide_notifications': diagram_notifications,
    'guide_exact': diagram_exact,
    'guide_fullscreen': diagram_fullscreen,
    'guide_battery': diagram_battery,
    'guide_pinning': diagram_pinning,
    'guide_key': diagram_key,
}

def acol(c):
    hexv, a = c
    return '#%02X%s' % (int(round(a * 255)), hexv[1:].upper())

def round_path(x, y, w, h, r):
    r = min(r, w / 2, h / 2)
    x2, y2 = x + w, y + h
    return (f'M{x + r:.2f},{y:.2f} L{x2 - r:.2f},{y:.2f} '
            f'A{r:.2f},{r:.2f} 0 0 1 {x2:.2f},{y + r:.2f} L{x2:.2f},{y2 - r:.2f} '
            f'A{r:.2f},{r:.2f} 0 0 1 {x2 - r:.2f},{y2:.2f} L{x + r:.2f},{y2:.2f} '
            f'A{r:.2f},{r:.2f} 0 0 1 {x:.2f},{y2 - r:.2f} L{x:.2f},{y + r:.2f} '
            f'A{r:.2f},{r:.2f} 0 0 1 {x + r:.2f},{y:.2f} Z')

def circ_path(cx, cy, r):
    return (f'M{cx - r:.2f},{cy:.2f} a{r:.2f},{r:.2f} 0 1 0 {2 * r:.2f},0 '
            f'a{r:.2f},{r:.2f} 0 1 0 {-2 * r:.2f},0 Z')

def to_xml(name, prims):
    body = []
    for p in prims:
        if p['k'] == 'rect':
            d = round_path(p['x'], p['y'], p['w'], p['h'], p['r'])
        elif p['k'] == 'circ':
            d = circ_path(p['cx'], p['cy'], p['r'])
        else:
            pts = p['pts']
            d = 'M' + ' L'.join(f'{x:.2f},{y:.2f}' for x, y in pts)
        attrs = [f'android:pathData="{d}"']
        if p['fill']:
            attrs.append(f'android:fillColor="{acol(p["fill"])}"')
        else:
            attrs.append('android:fillColor="#00000000"')
        if p['stroke']:
            attrs.append(f'android:strokeColor="{acol(p["stroke"])}"')
            attrs.append(f'android:strokeWidth="{p["sw"]}"')
            attrs.append('android:strokeLineCap="round"')
            attrs.append('android:strokeLineJoin="round"')
        body.append('        <path ' + ' '.join(attrs) + ' />')
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="240dp" android:height="140dp"\n'
            f'    android:viewportWidth="{W}" android:viewportHeight="{H}">\n'
            + '\n'.join(body) + '\n</vector>\n')

def to_png(prims, path, scale=4):
    img = Image.new('RGBA', (W * scale, H * scale), (0, 0, 0, 0))
    dr = ImageDraw.Draw(img)
    def rgba(c):
        hexv, a = c
        return (int(hexv[1:3], 16), int(hexv[3:5], 16), int(hexv[5:7], 16), int(round(a * 255)))
    for p in prims:
        if p['k'] == 'rect':
            box = [p['x'] * scale, p['y'] * scale, (p['x'] + p['w']) * scale, (p['y'] + p['h']) * scale]
            r = p['r'] * scale
            if p['fill']:
                dr.rounded_rectangle(box, radius=r, fill=rgba(p['fill']))
            if p['stroke']:
                dr.rounded_rectangle(box, radius=r, outline=rgba(p['stroke']), width=max(1, int(round(p['sw'] * scale))))
        elif p['k'] == 'circ':
            box = [(p['cx'] - p['r']) * scale, (p['cy'] - p['r']) * scale,
                   (p['cx'] + p['r']) * scale, (p['cy'] + p['r']) * scale]
            if p['fill']:
                dr.ellipse(box, fill=rgba(p['fill']))
            if p['stroke']:
                dr.ellipse(box, outline=rgba(p['stroke']), width=max(1, int(round(p['sw'] * scale))))
        else:
            pts = [(x * scale, y * scale) for x, y in p['pts']]
            if p['fill']:
                dr.polygon(pts, fill=rgba(p['fill']))
            if p['stroke']:
                dr.line(pts, fill=rgba(p['stroke']), width=max(1, int(round(p['sw'] * scale))), joint='curve')
    img = img.resize((W * 2, H * 2), Image.LANCZOS)
    flat = Image.new('RGB', img.size, (10, 13, 30))
    flat.paste(img, (0, 0), img)
    flat.save(path)

if __name__ == '__main__':
    res = os.path.join(os.path.dirname(__file__), '..', 'SakinaAndroid', 'app', 'src', 'main', 'res', 'drawable')
    out = '/downloads/sakina-guides'
    os.makedirs(res, exist_ok=True)
    os.makedirs(out, exist_ok=True)
    for name, fn in DIAGRAMS.items():
        prims = fn()
        with open(os.path.join(res, name + '.xml'), 'w') as f:
            f.write(to_xml(name, prims))
        to_png(prims, os.path.join(out, name + '.png'))
        print('wrote', name)
