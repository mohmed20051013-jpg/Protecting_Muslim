#!/usr/bin/env python3
"""Renders the readiness guide pictures: phone-settings screenshots, drawn by us.

Why drawn and not generated or borrowed: a generated page invents Arabic glyphs,
and a screenshot from another phone teaches the reader to look for a row that is
not on their device. Every pixel here is produced by this script.

EVERY STRING THAT APPEARS IN A PICTURE IS IN `S` BELOW, in one place, split into
what is grounded and what is not. When a real screenshot of his phone arrives,
correct the line in `S`, re-run this script, rebuild the app.

  python3 tools/guides2/render_guides.py --out app/src/main/res/drawable-nodpi

Needs google-chrome (headless screenshot) and a Noto Arabic font.
"""
import argparse
import os
import subprocess

CSS_W, CSS_H, SCALE = 720, 1600, 1.5

S = {
    # VERIFIED: the app's own wording, or read off the real Xiaomi screenshot he
    # sent. The picture therefore matches what the card tells him to look for.
    "v_title_notifications": "الإشعارات",
    "v_title_exact": "التنبيهات والتذكيرات",
    "v_title_battery": "موفر البطارية",
    "v_title_pinning": "قفل المهام (تثبيت الشاشة)",
    "v_title_settings": "الإعدادات",
    "v_row_notifications": "الإشعارات",
    "v_row_exact": "السماح بالتنبيهات الدقيقة",
    "v_row_reminders": "التذكيرات",
    "v_row_popup": "الإشعارات المنبثقة",
    "v_row_lockscreen": "إظهار الإشعارات على شاشة القفل",
    "v_row_priority": "الأولوية",
    "v_row_norestrict": "بدون قيود",
    "v_row_recommended": "موصى به",
    "v_row_saver": "توفير البطارية",
    "v_row_autostart": "التشغيل التلقائي",
    "v_row_tasklock": "قفل المهام",
    "v_key_title": "المفتاح السري",
    "v_key_sub": "لا يوجد مفتاح بعد. حدده الآن، ولن تبدأ الحماية قبله.",
    "v_key_label": "مفتاح جديد",
    "v_key_help": "من 4 إلى 8 أرقام. لا يمكن قراءته بعد الحفظ.",
    "v_key_button": "حفظ المفتاح",

    # UNVERIFIED: our reconstruction of the system's own wording. Grey and quiet
    # on purpose, and never the control he is told to tap.
    "u_sub_notifications": "السماح لسكينة بإرسال إشعارات",
    "u_sub_exact": "حتّى تصل مواقيت الصلاة في وقتها",
    "u_sub_popup": "تظهر شاشة سكينة فوق التطبيقات الأخرى",
    "u_sub_norestrict": "لا يوقف النظام سكينة في الخلفية",
    "u_sub_tasklock": "تثبيت تطبيق واحد على الشاشة حتّى تخرج منه بنفسك",
    "u_sec_general": "عام",
    "u_sec_alerts": "التنبيهات",
    "u_sec_saver": "وضع توفير الطاقة",
    "u_sec_auto": "التشغيل التلقائي",
    "u_sec_security": "الأمان",
    "u_sec_popup": "الإشعارات المنبثقة",
    "u_row_dnd": "السماح بتجاوز وضع عدم الإزعاج",
    "u_value_priority": "عالية",

    # ours: the instruction that tells him to turn the second row on too
    "i_also": "شغّلها كمان عشان شاشة سكينة تظهر فوق أي تطبيق",
}

CSS = """
*{margin:0;padding:0;box-sizing:border-box}
html,body{width:720px;height:1600px;overflow:hidden}
body{font-family:'Noto Sans Arabic UI','Noto Sans Arabic',sans-serif;background:#F4F5F7;direction:rtl}
.status{height:52px;display:flex;align-items:center;justify-content:space-between;padding:0 32px;direction:ltr}
.status .l{display:flex;align-items:center;gap:12px}
.status .r{display:flex;align-items:center;gap:12px}
.status .t{font-size:26px;font-weight:700;color:#111}
.appbar{padding:8px 40px 0}
.appbar .backrow{height:56px;display:flex;align-items:center}
.appbar h1{font-size:46px;font-weight:700;color:#0E1013;padding:4px 0 24px}
.wrap{padding:0 16px}
.section{font-size:26px;color:#8A8F96;padding:24px 16px 10px}
.card{background:#fff;border-radius:32px}
.row{display:flex;align-items:center;padding:22px 28px;position:relative;min-height:112px}
.row+.row{border-top:1px solid #EDEEF0}
.row .text{flex:1;padding-left:12px}
.row .label{font-size:32px;color:#0E1013}
.row .desc{font-size:24px;color:#9AA0A6;margin-top:6px;line-height:1.45}
.ctl{position:relative;flex:0 0 auto}
.switch{width:92px;height:54px;border-radius:27px;background:#D6D8DC;position:relative}
.switch.on{background:#3482FF}
.switch .knob{position:absolute;top:5px;width:44px;height:44px;border-radius:50%;background:#fff;
 box-shadow:0 2px 6px rgba(0,0,0,.25)}
.switch.off .knob{right:5px}
.switch.on .knob{left:5px}
.ring{position:absolute;inset:-12px;border:5px solid #3482FF;border-radius:999px;
 box-shadow:0 0 0 10px rgba(52,130,255,.16)}
.ring2{position:absolute;inset:-12px;border:5px dashed #E8971B;border-radius:999px}
.desc2{font-size:24px;color:#B4740E;font-weight:700;margin-top:6px;line-height:1.45}
.radio{width:46px;height:46px;border-radius:50%;border:4px solid #C3C6CC;position:relative}
.radio.sel{border-color:#3482FF}
.radio.sel:after{content:'';position:absolute;inset:9px;border-radius:50%;background:#3482FF}
.chev{width:18px;height:18px;border-left:3.6px solid #C3C6CC;border-bottom:3.6px solid #C3C6CC;
 transform:rotate(45deg)}
.nav{position:absolute;bottom:0;left:0;right:0;height:52px;display:flex;align-items:center;justify-content:center}
.nav .pill{width:260px;height:8px;border-radius:4px;background:#B7BAC0}
.hand{position:absolute}
.app{background:linear-gradient(180deg,#1B2158 0%,#111538 55%,#090C1E 100%);color:#EEF2FF}
.app .t{color:#EEF2FF}
.app .head{padding:12px 36px 8px;display:flex;align-items:center;gap:20px}
.app .card2{background:rgba(35,43,98,.62);border:1px solid rgba(155,123,240,.38);border-radius:44px;
 padding:32px;display:flex;flex-direction:column;gap:18px;margin:0 28px}
.app .title{font-size:28px;font-weight:700;color:#9FE8DE}
.app .sub{font-size:24px;color:#FFB65C;line-height:1.5}
.field{border:1.6px solid rgba(238,242,255,.45);border-radius:24px;padding:18px 24px;position:relative}
.field .lab{font-size:22px;color:#A6B4DC}
.field .val{font-size:34px;letter-spacing:6px;margin-top:4px}
.field .help{font-size:21px;color:#A6B4DC;margin-top:10px}
.btn{background:#35C4B5;border-radius:36px;height:96px;display:flex;align-items:center;
 justify-content:center;font-size:30px;font-weight:700;color:#062B27;margin-top:6px}
.pad{position:absolute;left:0;right:0;bottom:0;background:#0B1024;padding:16px 8px 20px;direction:ltr;
 display:grid;grid-template-columns:repeat(3,1fr);gap:12px;border-top:1px solid rgba(255,255,255,.08)}
.key{height:88px;border-radius:16px;display:flex;align-items:center;justify-content:center;
 font-size:40px;background:rgba(255,255,255,.06)}
.key.fn{background:transparent;color:#A6B4DC;font-size:30px}
"""

STATUS_ICONS = """
<div class="l">
<svg width="46" height="30" viewBox="0 0 46 30"><rect x="1" y="1" width="44" height="28" rx="9"
 fill="#EDEEF0" stroke="#D7D9DD" stroke-width="1.5"/><circle cx="14" cy="15" r="6" fill="#E4574C"/>
 <rect x="25" y="11" width="13" height="3.4" rx="1.7" fill="#9AA0A6"/>
 <rect x="25" y="17" width="9" height="3.4" rx="1.7" fill="#9AA0A6"/></svg>
<svg width="32" height="26" viewBox="0 0 32 26"><path d="M16 24 L30 9 A20 20 0 0 0 2 9 Z" fill="#111"/></svg>
<svg width="32" height="26" viewBox="0 0 32 26"><g fill="#111"><rect x="0" y="16" width="6" height="10" rx="2"/>
 <rect x="9" y="12" width="6" height="14" rx="2"/><rect x="18" y="7" width="6" height="19" rx="2"/>
 <rect x="27" y="2" width="6" height="24" rx="2"/></g></svg>
<svg width="28" height="28" viewBox="0 0 28 28"><path d="M22 17 A11 11 0 1 1 11 6 A8.6 8.6 0 0 0 22 17 Z" fill="#111"/></svg>
</div>
<div class="r">
<svg width="34" height="10" viewBox="0 0 34 10"><g fill="#111"><circle cx="5" cy="5" r="3.2"/>
 <circle cx="17" cy="5" r="3.2"/><circle cx="29" cy="5" r="3.2"/></g></svg>
<div class="t">6:48</div></div>"""

STATUS_ICONS_DARK = (STATUS_ICONS.replace('fill="#111"', 'fill="#EEF2FF"')
                     .replace('fill="#EDEEF0"', 'fill="rgba(255,255,255,.12)"'))

HAND_PATH = ('M62 8 c-9 0 -15 7 -15 16 v56 l-7 -9 c-6 -8 -18 -9 -24 -2 -5 6 -4 14 2 21 '
             'l30 37 c7 9 17 14 28 14 h18 c17 0 30 -13 30 -30 v-45 c0 -9 -7 -16 -16 -16 '
             '-8 0 -14 6 -15 13 -1 -8 -7 -14 -15 -14 -8 0 -14 6 -15 13 -1 -7 -6 -12 -13 -12 '
             '-8 0 -14 6 -14 14 V24 c0 -9 -7 -16 -16 -16 z')


def hand(w, h):
    return (f'<svg width="{w}" height="{h}" viewBox="0 0 150 176"><g transform="rotate(-14 75 88)">'
            f'<path d="{HAND_PATH}" fill="#fff" stroke="#1B1E24" stroke-width="7" stroke-linejoin="round"/>'
            '</g></svg>')


def back(color):
    return (f'<svg width="42" height="42" viewBox="0 0 34 34" style="transform:scaleX(-1)">'
            f'<path d="M22 5 L11 17 L22 29" fill="none" stroke="{color}" stroke-width="3.8" '
            f'stroke-linecap="round" stroke-linejoin="round"/>'
            f'<path d="M12 17 H26" stroke="{color}" stroke-width="3.8" stroke-linecap="round"/></svg>')


def row(label, control='chev', desc=None, ring=False, point=False, mark=False):
    d = f'<div class="desc">{desc}</div>' if desc else ''
    c = {'switch-on': '<div class="switch on"><div class="knob"></div></div>',
         'switch-off': '<div class="switch off"><div class="knob"></div></div>',
         'radio-sel': '<div class="radio sel"></div>',
         'radio': '<div class="radio"></div>'}.get(control, '<div class="chev"></div>')
    extra = '<div class="ring"></div>' if ring else ''
    if mark:
        extra += '<div class="ring2"></div>'
        d = f'<div class="desc2">{desc}</div>' if desc else ''
    if point:
        extra += f'<div class="hand" style="left:-22px;top:42px;">{hand(68, 80)}</div>'
    return (f'<div class="row"><div class="text"><div class="label">{label}</div>{d}</div>'
            f'<div class="ctl">{extra}{c}</div></div>')


def page(title, body, dark=False):
    icons = STATUS_ICONS_DARK if dark else STATUS_ICONS
    ink = '#EEF2FF' if dark else '#111'
    return (f'<!doctype html><html dir="rtl"><head><meta charset="utf-8"><style>{CSS}</style></head>'
            f'<body class="{"app" if dark else ""}"><div class="status">{icons}</div>'
            f'<div class="appbar"><div class="backrow">{back(ink)}</div><h1>{title}</h1></div>'
            f'{body}<div class="nav"><div class="pill"></div></div></body></html>')


def screens():
    out = {}
    # One screen, both switches he needs on it: the master toggle he taps first,
    # ringed and pointed at, and the pop-up toggle he must also turn on, marked
    # differently so the two markers are never confused.
    out['guide_notifications'] = page(S['v_title_notifications'], f"""<div class="wrap">
<div class="section">{S['u_sec_general']}</div>
<div class="card">
{row(S['v_row_notifications'], 'switch-on', desc=S['u_sub_notifications'], ring=True, point=True)}
{row(S['v_row_lockscreen'], 'switch-on')}
{row(S['v_row_popup'], 'switch-on', desc=S['i_also'], mark=True)}
</div></div>""")

    out['guide_exact'] = page(S['v_title_exact'], f"""<div class="wrap">
<div class="section">{S['u_sec_alerts']}</div>
<div class="card">
{row(S['v_row_exact'], 'switch-on', desc=S['u_sub_exact'], ring=True, point=True)}
{row(S['v_row_reminders'], 'switch-on')}
{row(S['u_row_dnd'], 'switch-off')}
</div></div>""")

    out['guide_battery'] = page(S['v_title_battery'], f"""<div class="wrap">
<div class="section">{S['u_sec_saver']}</div>
<div class="card">
{row(S['v_row_norestrict'], 'radio-sel', desc=S['u_sub_norestrict'], ring=True, point=True)}
{row(S['v_row_recommended'], 'radio')}
{row(S['v_row_saver'], 'radio')}
</div>
<div class="section">{S['u_sec_auto']}</div>
<div class="card">
{row(S['v_row_autostart'], 'switch-on')}
</div></div>""")

    out['guide_pinning'] = page(S['v_title_pinning'], f"""<div class="wrap">
<div class="section">{S['u_sec_security']}</div>
<div class="card">
{row(S['v_row_tasklock'], 'switch-on', desc=S['u_sub_tasklock'], ring=True, point=True)}
</div></div>""")

    keys = ''.join(f'<div class="key">{k}</div>' for k in '123456789')
    keys += '<div class="key fn">.</div><div class="key">0</div><div class="key fn">⌫</div>'
    out['guide_key'] = page(S['v_title_settings'], f"""
<div class="card2" style="margin-top:28px">
<div class="title">{S['v_key_title']}</div>
<div class="sub">{S['v_key_sub']}</div>
<div class="field"><div class="lab">{S['v_key_label']}</div><div class="val">••••</div>
<div class="help">{S['v_key_help']}</div>
<div class="ring" style="border-color:#35C4B5;box-shadow:0 0 0 10px rgba(53,196,181,.18)"></div>
<div class="hand" style="left:-18px;bottom:-28px;">{hand(60, 70)}</div></div>
<div class="btn">{S['v_key_button']}</div>
</div>
<div class="pad">{keys}</div>""", dark=True)
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--out', default='/tmp/guides2/out')
    ap.add_argument('--keep-full', action='store_true')
    args = ap.parse_args()
    os.makedirs(args.out, exist_ok=True)
    tmp = '/tmp/guides2/html'
    os.makedirs(tmp, exist_ok=True)
    from PIL import Image
    for name, html in screens().items():
        p = os.path.join(tmp, name + '.html')
        open(p, 'w', encoding='utf-8').write(html)
        png = os.path.join(args.out, name + '.png')
        subprocess.run(['google-chrome', '--headless=new', '--disable-gpu', '--hide-scrollbars',
                        '--no-sandbox', f'--force-device-scale-factor={SCALE}',
                        f'--window-size={CSS_W},{CSS_H}', f'--screenshot={png}', 'file://' + p],
                       capture_output=True, text=True)
        im = Image.open(png)
        if not args.keep_full:
            im = im.resize((720, 1600), Image.LANCZOS)
            im.save(png, optimize=True)
        print(name, Image.open(png).size, os.path.getsize(png), 'bytes')


if __name__ == '__main__':
    main()
