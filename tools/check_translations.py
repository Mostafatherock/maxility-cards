#!/usr/bin/env python3
"""Checks every app translation against the English strings.

For each res/values-*/strings.xml: every translatable English string must be present,
no unknown keys, and the same placeholders (%1$s, %2$d, \\n…) as English.
Run: python3 tools/check_translations.py   (exit code 1 on problems)
"""
import re, sys, glob, os
import xml.etree.ElementTree as ET

RES = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
PH = re.compile(r"%\d+\$[sd]|%[sd]")

def load(path):
    out = {}
    for s in ET.parse(path).getroot().iter("string"):
        out[s.get("name")] = (s.text or "", s.get("translatable") != "false")
    return out

def main():
    en = {k: v for k, (v, tr) in load(os.path.join(RES, "values", "strings.xml")).items() if tr}
    bad = 0
    files = sorted(glob.glob(os.path.join(RES, "values-*", "strings.xml")))
    for f in files:
        lang = os.path.basename(os.path.dirname(f))[7:]
        tr = {k: v for k, (v, _) in load(f).items()}
        problems = []
        problems += [f"missing: {k}" for k in en if k not in tr]
        problems += [f"unknown: {k}" for k in tr if k not in en]
        for k, v in tr.items():
            if k in en:
                if sorted(PH.findall(v)) != sorted(PH.findall(en[k])):
                    problems.append(f"placeholders differ: {k}")
                if en[k].count("\\n") != v.count("\\n"):
                    problems.append(f"line breaks differ: {k}")
                if re.search(r"(?<!\\)'", v):
                    problems.append(f"unescaped apostrophe: {k}")
        if problems:
            bad += 1
            print(f"{lang}:"); [print("   ", p) for p in problems]
    print(f"{len(files)} translations checked, {bad} with problems")
    sys.exit(1 if bad else 0)

main()
