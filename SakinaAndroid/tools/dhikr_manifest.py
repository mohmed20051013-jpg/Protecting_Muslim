#!/usr/bin/env python3
"""Write the list of every dhikr with the id its sourced layers are keyed by.

The app never writes a pronunciation or a meaning. It looks them up in
assets/dhikr/<language>.json by the id of the Arabic text (SourcedText.kt,
DhikrText.id). This script prints that list so the sourced text can be filled in
against the exact ids the app will look for, and fails if the two ever drift.

    python3 tools/dhikr_manifest.py            # write app/src/main/assets/dhikr/manifest-ar.json
    python3 tools/dhikr_manifest.py --check     # verify every dhikr has an id and the file is current
"""
import hashlib
import json
import pathlib
import re
import sys
import unicodedata

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = ROOT / "app/src/main/java/com/sakina/app"
OUT = ROOT / "app/src/main/assets/dhikr/manifest-ar.json"

DHIKR = re.compile(r'(?:Dhikr|Entry)\(\s*text\s*=\s*"((?:[^"\\]|\\.)*)"\s*,\s*repeat\s*=\s*(\d+)', re.S)
CATEGORY = re.compile(r'Category\(\s*title\s*=\s*"((?:[^"\\]|\\.)*)"')


def normalize(arabic: str) -> str:
    out = []
    for ch in arabic:
        code = ord(ch)
        if 0x0610 <= code <= 0x061A:
            continue
        if 0x064B <= code <= 0x065F:
            continue
        if code == 0x0670 or 0x06D6 <= code <= 0x06ED:
            continue
        if code == 0x0640:
            continue
        if ch.isspace():
            continue
        out.append(ch)
    return "".join(out)


def dhikr_id(arabic: str) -> str:
    return hashlib.sha1(normalize(arabic).encode("utf-8")).hexdigest()[:12]


def collect():
    rows = []
    for path in (SRC / "Adhkar.kt", SRC / "AdhkarEvening.kt"):
        if not path.exists():
            continue
        text = path.read_text(encoding="utf-8")
        # Walk the file in order so each dhikr keeps the category above it.
        events = [(m.start(), "cat", m.group(1)) for m in CATEGORY.finditer(text)]
        events += [(m.start(), "dhikr", m) for m in DHIKR.finditer(text)]
        events.sort(key=lambda e: e[0])
        title = ""
        for _, kind, payload in events:
            if kind == "cat":
                title = payload
            else:
                # Kotlin escapes are few in this data; unescape what can appear so the
                # id is taken from the string the app actually holds.
                body = payload.group(1).replace('\\"', '"').replace("\\n", "\n").replace("\\\\", "\\")
                rows.append({
                    "id": dhikr_id(body),
                    "collection": path.stem,
                    "category": title or ("أذكار المساء" if path.stem == "AdhkarEvening" else path.stem),
                    "repeat": int(payload.group(2)),
                    "arabic": body,
                })
    return rows


def main():
    rows = collect()
    if not rows:
        print("dhikr manifest: no dhikr found", file=sys.stderr)
        return 1
    # The same words can appear in more than one section. They are one dhikr for
    # sourcing purposes: one pronunciation and one meaning serve every place it
    # is used, so they collapse to a single entry that names where it appears.
    merged = {}
    for row in rows:
        seen = merged.get(row["id"])
        if seen is None:
            row["appears_in"] = [row["category"]]
            merged[row["id"]] = row
        else:
            if row["category"] not in seen["appears_in"]:
                seen["appears_in"].append(row["category"])
            seen["repeat"] = max(seen["repeat"], row["repeat"])
    rows = list(merged.values())
    payload = {
        "note": "Arabic text is the source's own. Fill pronunciation and meaning per language in <lang>.json under the same ids. A dhikr with no entry shows only its Arabic.",
        "count": len(rows),
        "dhikr": rows,
    }
    text = json.dumps(payload, ensure_ascii=False, indent=1) + "\n"
    if "--check" in sys.argv:
        current = OUT.read_text(encoding="utf-8") if OUT.exists() else ""
        if current != text:
            print("dhikr manifest: out of date, run tools/dhikr_manifest.py", file=sys.stderr)
            return 1
        print("dhikr manifest: ok (%d dhikr)" % len(rows))
        return 0
    OUT.write_text(text, encoding="utf-8")
    print("dhikr manifest: %d dhikr, %d collections -> %s" % (len(rows), len({r["collection"] for r in rows}), OUT.relative_to(ROOT)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
