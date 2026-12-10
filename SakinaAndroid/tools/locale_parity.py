#!/usr/bin/env python3
"""Refuse a build whose locales are missing strings.

The base file (res/values/strings.xml) is the contract: every other locale must
carry every key in it. A missing key does not fail loudly at runtime, it silently
falls back to the base language, so a Russian reader gets an Arabic line in the
middle of a Russian screen. This check turns that into a build error instead.

Usage:  python3 tools/locale_parity.py [--base DIR] [--allow PARTIAL_LOCALE ...]
Exit:   0 when every locale is complete, 1 with the missing keys listed.
"""
import argparse
import glob
import os
import re
import sys

# Plurals are keys too: a missing plural falls back to the base language just as
# silently as a missing string, and a plural with no "other" cannot be shown at all.
KEY = re.compile(r'<(?:string|plurals) name="([^"]+)"')
PLURAL = re.compile(r'<plurals name="([^"]+)">(.*?)</plurals>', re.S)

def keys_of(path):
    with open(path, encoding="utf-8") as handle:
        return set(KEY.findall(handle.read()))

def plurals_without_other(path):
    with open(path, encoding="utf-8") as handle:
        text = handle.read()
    return sorted(
        name for name, body in PLURAL.findall(text)
        if 'quantity="other"' not in body
    )

LANG_KT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "java", "com", "sakina", "app", "Lang.kt")
ENTRY = re.compile(r'^\s*([A-Z][A-Z0-9_]*)\("([a-zA-Z-]+)"', re.M)
OFFERED = re.compile(r'val offered[^=]*=\s*listOf\(([^)]*)\)')

def folder_for(tag):
    """values-ar for ar, values-ar-rEG for ar-EG: what Android needs to resolve a tag."""
    parts = tag.split("-")
    if len(parts) == 1:
        return "values-" + parts[0].lower()
    return "values-" + parts[0].lower() + "-r" + parts[1].upper()

def offered_locales():
    """The languages the picker offers, read from Lang.kt: (tag, folder) pairs."""
    with open(LANG_KT, encoding="utf-8") as handle:
        text = handle.read()
    tags = {name: tag for name, tag in ENTRY.findall(text)}
    match = OFFERED.search(text)
    if not match:
        return None
    names = [n.strip() for n in match.group(1).split(",") if n.strip()]
    return [(tags.get(n, "?"), folder_for(tags[n])) for n in names if n in tags]

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--res", default=os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res"))
    parser.add_argument("--base", default="values")
    parser.add_argument("--allow", nargs="*", default=[],
                        help="locale folders allowed to be partial (they fall back to the base on purpose)")
    args = parser.parse_args()

    base_file = os.path.join(args.res, args.base, "strings.xml")
    if not os.path.exists(base_file):
        print(f"locale parity: no base file at {base_file}", file=sys.stderr)
        return 1
    base = keys_of(base_file)
    problems = 0
    for folder in sorted(glob.glob(os.path.join(args.res, "values-*"))):
        name = os.path.basename(folder)
        # values-v31 and friends are API variants, not languages
        if re.fullmatch(r"values-v\d+", name) or name in {f"values-{a}" for a in args.allow}:
            continue
        file = os.path.join(folder, "strings.xml")
        if not os.path.exists(file):
            continue
        missing = sorted(base - keys_of(file))
        extra = sorted(keys_of(file) - base)
        no_other = plurals_without_other(file)
        if no_other:
            print(f"{name}: plural with no \"other\" quantity")
            for key in no_other:
                print(f"  no other  {key}")
            problems += 1
        if missing or extra:
            problems += 1
            print(f"{name}: {len(missing)} missing, {len(extra)} unknown")
            for key in missing:
                print(f"  missing  {key}")
            for key in extra:
                print(f"  unknown  {key}")
    if problems:
        print(f"locale parity: {problems} locale(s) incomplete", file=sys.stderr)
        return 1
    # A language in the picker with no folder of its own silently serves another
    # language: فصحى was reading مصري because values-ar did not exist.
    offered = offered_locales()
    if offered is None:
        print("locale parity: could not read the offered languages from Lang.kt", file=sys.stderr)
        return 1
    for tag, folder in offered:
        if not os.path.isdir(os.path.join(args.res, folder)):
            print(f"locale parity: {tag} is offered in the picker but {folder}/ does not exist", file=sys.stderr)
            problems += 1
    if problems:
        return 1
    print(f"locale parity: ok ({len(base)} strings, every locale complete, {len(offered)} offered: "
          + ", ".join(tag for tag, _ in offered) + ")")
    return 0

if __name__ == "__main__":
    sys.exit(main())
