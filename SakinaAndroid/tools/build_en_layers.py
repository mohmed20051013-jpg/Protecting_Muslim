#!/usr/bin/env python3
"""Generate app/src/main/assets/dhikr/en.json from the OpenDua Hisn al-Muslim set.

The mapping rule is written down in docs/opendua-mapping.md and is implemented
once, here, so the pairing can be re-checked instead of reconstructed:

  * a dhikr pairs with an OpenDua entry only when the two Arabic texts are the
    same after both are reduced to their letters (marks, tatweel, spacing,
    brackets and punctuation removed; ا/أ/إ/آ/ٱ folded, ى folded to ي);
  * one extra step is allowed and only this one: a bracketed note that is an
    instruction for the reader rather than part of the dhikr, carried by our own
    source, is dropped before comparing: a repeat count such as (ثلاث مرات), or
    when to say it such as (إذا أصبح). No word of the dhikr itself is ever
    dropped, and a near miss never fits;
  * anything that still differs is left absent. Nothing is sourced elsewhere.

The transliteration and the meaning are copied exactly as OpenDua gives them.

Usage:
    # fetch the entries first (the API rate-limits, so keep it slow)
    python3 tools/build_en_layers.py --fetch /tmp/opendua
    python3 tools/build_en_layers.py --entries /tmp/opendua
    python3 tools/build_en_layers.py --entries /tmp/opendua --check   # verify, write nothing
"""
import argparse
import glob
import json
import pathlib
import re
import subprocess
import sys
import time

ROOT = pathlib.Path(__file__).resolve().parent.parent
MANIFEST = ROOT / "app/src/main/assets/dhikr/manifest-ar.json"
OUT = ROOT / "app/src/main/assets/dhikr/en.json"
API = "https://api.opendua.org/v2"
COLLECTION = "hisn-al-muslim"

NOTE = re.compile(r"\(+\s*([^()]{1,40}?)\s*\)+")
REPEAT_WORDS = (
    "مرة", "مرات", "ثلاث", "مرتين", "أربع", "خمس", "سبع", "عشر", "مائة", "مئة",
    "بعد كل صلاة", "بعد السلام", "قبل النوم", "دبر كل صلاة", "في اليوم والليلة",
    "صباحا ومساء", "إذا أصبح", "إذا أمسى",
)
DROP = set("()[]{}«»﴿﴾.،,؛;:!?ـ\"'’‘“”*")


def strip_repeat_notes(text):
    dropped = []

    def repl(m):
        inner = m.group(1)
        if any(word in inner for word in REPEAT_WORDS):
            dropped.append(inner)
            return ""
        return m.group(0)

    return NOTE.sub(repl, text), dropped


def norm(text):
    out = []
    for ch in text:
        code = ord(ch)
        if 0x0610 <= code <= 0x061A or 0x064B <= code <= 0x065F or code == 0x0670:
            continue
        if 0x06D6 <= code <= 0x06ED or 0x08D3 <= code <= 0x08FF:
            continue
        if code in (0x06E5, 0x06E6, 0x06E1, 0x06E2, 0x06E3, 0x06E4, 0x06E7, 0x06E8, 0x06EA, 0x06EB, 0x06EC):
            continue
        if code == 0x0640 or ch.isspace() or ch in DROP:
            continue
        if code in (0x0622, 0x0623, 0x0625, 0x0671):
            ch = "ا"
        elif code == 0x0649:
            ch = "ي"
        out.append(ch)
    return "".join(out)


def fetch(target):
    target = pathlib.Path(target)
    target.mkdir(parents=True, exist_ok=True)
    listing = target / "entries.json"
    if not listing.exists():
        subprocess.run(["curl", "-s", "-m", "60", "-o", str(listing),
                        f"{API}/collections/{COLLECTION}/entries"], check=True)
        time.sleep(2)
    entries = json.loads(listing.read_text(encoding="utf-8"))["items"]
    for entry in entries:
        path = target / f"{entry['id']}.json"
        if path.exists():
            try:
                if "error" not in json.loads(path.read_text(encoding="utf-8")):
                    continue
            except Exception:
                pass
        for attempt in range(4):
            subprocess.run(["curl", "-s", "-m", "30", "-o", str(path),
                            f"{API}/entries/{entry['id']}"])
            try:
                if "error" not in json.loads(path.read_text(encoding="utf-8")):
                    break
            except Exception:
                pass
            time.sleep(4 + attempt * 3)
        time.sleep(0.6)
    print(f"fetched {len(entries)} entries into {target}")


def load_entries(directory):
    duas = {}
    for path in sorted(glob.glob(str(pathlib.Path(directory) / "entry-*.json"))):
        entry = json.loads(pathlib.Path(path).read_text(encoding="utf-8"))
        if "error" in entry:
            raise SystemExit(f"incomplete download: {path}")
        for variation in entry.get("variations", []):
            for step in variation.get("steps", []):
                if step.get("type") != "recitation":
                    continue
                for item in step.get("items", []):
                    dua = item.get("dua") or {}
                    arabic = (dua.get("arabic") or "").strip()
                    if not arabic:
                        continue
                    duas.setdefault(norm(arabic), {
                        "transliteration": (dua.get("transliteration") or "").strip(),
                        "translation": (dua.get("translation") or "").strip(),
                        "entry": entry["id"],
                    })
    return duas


def build(directory):
    duas = load_entries(directory)
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    layers, exact, noted, missing = {}, [], [], []
    for row in manifest["dhikr"]:
        found = duas.get(norm(row["arabic"]))
        if found:
            exact.append(row["id"])
        else:
            stripped, dropped = strip_repeat_notes(row["arabic"])
            found = duas.get(norm(stripped))
            if found:
                noted.append((row["id"], dropped))
        if found and found["transliteration"] and found["translation"]:
            layers[row["id"]] = {
                "pronunciation": found["transliteration"],
                "meaning": found["translation"],
                "source": "OpenDua · https://opendua.org · CC BY 4.0",
                "opendua_entry": found["entry"],
            }
        else:
            missing.append(row["id"])
    return layers, exact, noted, missing


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--fetch")
    parser.add_argument("--entries")
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    if args.fetch:
        fetch(args.fetch)
        return 0
    if not args.entries:
        parser.error("give --fetch DIR once, then --entries DIR")
    layers, exact, noted, missing = build(args.entries)
    text = json.dumps(layers, ensure_ascii=False, indent=1, sort_keys=True) + "\n"
    print(f"exact {len(exact)}, after dropping a repeat note {len(noted)}, absent {len(missing)}")
    for entry_id, dropped in noted:
        print(f"  note dropped for {entry_id}: {' + '.join(dropped)}")
    if args.check:
        current = OUT.read_text(encoding="utf-8") if OUT.exists() else ""
        if current != text:
            print("en.json is out of date with the rule; run without --check", file=sys.stderr)
            return 1
        print("en.json matches the rule")
        return 0
    OUT.write_text(text, encoding="utf-8")
    print(f"wrote {OUT.relative_to(ROOT)} ({len(layers)} dhikr)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
